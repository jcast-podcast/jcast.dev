#!/bin/bash
# UC-007 step 9: tells the Search Engine which pages changed and which are new.
# Submits only the URLs affected by real content changes to IndexNow, instead
# of re-submitting the entire sitemap on every push. Follows IndexNow's own
# automation guidance: detect meaningful changes (not cosmetic/layout-only
# ones), debounce repeat submissions of the same URL, and log every attempt
# with its HTTP response code.
#
# How it works:
#   1. Compares this build's sitemap with PREVIOUS_SITEMAP (the live sitemap,
#      fetched before the sync). A page whose lastmod differs changed for its
#      readers: lastmod only moves with a change a reader sees (UC-007
#      BR-009), so a key only the build reads, a renamed folder or a layout
#      tweak notifies nothing, and an overview or topic page is notified when
#      the newest item it shows changed. A page the live sitemap lacks is new
#      (a post whose date came, the content of a deploy that was skipped). An
#      address that left the sitemap moved, and is now the redirect of an
#      alias (UC-007 BR-012).
#   2. Without a usable live sitemap: diffs `content/` between BEFORE_SHA and
#      AFTER_SHA (the commit the live site was built from and the current one)
#      and maps each changed content file to the page Roq rendered for it in
#      `target/roq/`. A content file without output (draft, future-dated) is
#      skipped.
#   3. Filters out URLs already submitted in the last DEBOUNCE_SECONDS,
#      tracked in a small state file (.indexnow-state.json) that the CI
#      workflow caches between runs.
#   4. Submits the remaining URLs in a single batch request and logs the
#      response.
#
# Env vars:
#   BEFORE_SHA          Previous commit SHA to diff from (CI sets this from
#                        the last successful deploy), used only when there is
#                        no live sitemap to compare with.
#   AFTER_SHA            Commit SHA to diff to. Defaults to HEAD.
#   INDEXNOW_FULL         Optional. Set to "true" to fall back to the old
#                        behavior (submit every URL in sitemap.xml) - useful
#                        for a one-off bootstrap/recovery submission, run
#                        manually, not from CI.
#   PREVIOUS_SITEMAP     Optional. The live sitemap.xml from before this deploy.
#                        An empty or missing file is ignored, never read as
#                        "every page is new".
#   DEBOUNCE_SECONDS     Optional. Minimum time between two submissions of the
#                        same URL. Defaults to 300 (5 minutes).
#   STATE_FILE           Optional. Defaults to .indexnow-state.json.
#   DRY_RUN              Optional. "true" compares and reports as usual, but
#                        sends nothing to IndexNow and records nothing: what a
#                        deploy of this build would share.
#   GITHUB_STEP_SUMMARY  Set by GitHub Actions: the run's summary page, where
#                        the script reports every address it shared with
#                        IndexNow and why, what it skipped, and the answer.

set -euo pipefail

KEY="e84f00293ef64def8fe98ebc539f3ae7"
HOST="jcast.dev"
BASE_URL="https://${HOST}"
SITEMAP_URL="${BASE_URL}/sitemap.xml"
OUTPUT_DIR="${OUTPUT_DIR:-target/roq}"

AFTER_SHA="${AFTER_SHA:-HEAD}"
INDEXNOW_FULL="${INDEXNOW_FULL:-false}"
DEBOUNCE_SECONDS="${DEBOUNCE_SECONDS:-300}"
DRY_RUN="${DRY_RUN:-false}"
STATE_FILE="${STATE_FILE:-.indexnow-state.json}"

JQ_BIN="${JQ_BIN:-jq}"
CURL_BIN="${CURL_BIN:-curl}"

log() { printf '%s\n' "$*"; }

# --- Report on the run's summary page (GitHub Actions) ----------------------
# Lines of "address<TAB>why": what was shared, what was not.
REASONS=""
SKIPPED=""
SUBMITTED=""
SOURCE=""
RESULT=""
TAB="$(printf '\t')"

reason_of() {
  printf '%s\n' "$REASONS" | awk -F'\t' -v u="$1" '$1 == u { print $2; exit }'
}

# shellcheck disable=SC2329 # called by write_summary, which the EXIT trap runs
table() {
  printf '| Address | Why |\n| --- | --- |\n'
  printf '%s\n' "$1" | sed '/^$/d' | sed 's/|/\\|/g' | awk -F'\t' '{ printf "| %s | %s |\n", $1, $2 }'
}

# shellcheck disable=SC2329 # run by the EXIT trap below
write_summary() {
  if [ -z "${GITHUB_STEP_SUMMARY:-}" ]; then
    return 0
  fi
  {
    if [ "$DRY_RUN" = "true" ]; then
      printf '### IndexNow (dry run: nothing sent)\n\n'
    else
      printf '### IndexNow\n\n'
    fi
    if [ -n "$SOURCE" ]; then
      printf 'Compared with %s.\n\n' "$SOURCE"
    fi
    printf '%s\n\n' "${RESULT:-The run stopped before anything was submitted.}"
    if [ -n "$SUBMITTED" ]; then
      table "$SUBMITTED"
      printf '\n'
    fi
    if [ -n "$SKIPPED" ]; then
      printf 'Not submitted:\n\n'
      table "$SKIPPED"
      printf '\n'
    fi
  } >> "$GITHUB_STEP_SUMMARY"
  return 0
}
trap write_summary EXIT

submit_urls() {
  # $1 = newline-separated URL list
  local urls="$1"
  local count
  count=$(printf '%s\n' "$urls" | sed '/^$/d' | wc -l | tr -d ' ')

  if [ "$count" -eq 0 ]; then
    log "Nothing to submit."
    return 0
  fi

  local url_list_json
  url_list_json=$(printf '%s\n' "$urls" | sed '/^$/d' | python3 -c "
import sys, json
urls = [line.strip() for line in sys.stdin if line.strip()]
print(json.dumps(urls))
")

  if [ "$DRY_RUN" = "true" ]; then
    log "Dry run - would submit ${count} URL(s) to IndexNow:"
    printf '%s\n' "$urls" | sed '/^$/d' | sed 's/^/  - /'
    return 0
  fi

  log "Submitting ${count} URL(s) to IndexNow:"
  printf '%s\n' "$urls" | sed '/^$/d' | sed 's/^/  - /'

  local response
  response=$("$CURL_BIN" -s -o /tmp/indexnow_response.txt -w "%{http_code}" -X POST "https://api.indexnow.org/indexnow" \
    -H "Content-Type: application/json; charset=utf-8" \
    -d "{
      \"host\": \"${HOST}\",
      \"key\": \"${KEY}\",
      \"keyLocation\": \"https://${HOST}/${KEY}.txt\",
      \"urlList\": ${url_list_json}
    }")

  log "IndexNow response code: ${response}"
  RESPONSE="$response"
  cat /tmp/indexnow_response.txt 2>/dev/null || true
  echo

  # 200 = OK, 202 = Accepted
  if [ "$response" = "200" ] || [ "$response" = "202" ]; then
    log "✅ Submitted successfully."
    return 0
  fi

  log "⚠️  Unexpected response code. Check key file is reachable at https://${HOST}/${KEY}.txt"
  return 1
}

# --- Full-sitemap fallback (manual/bootstrap use only): UC-007 A8 ------------
if [ "$INDEXNOW_FULL" = "true" ]; then
  log "INDEXNOW_FULL=true - submitting every URL from ${SITEMAP_URL} (bypasses change detection and debounce)."
  SOURCE="nothing: every address of the live sitemap was asked for (INDEXNOW_FULL)"
  URLS=$("$CURL_BIN" -fsSL "$SITEMAP_URL" | grep -o '<loc>[^<]*' | sed 's/^<loc>//' || true)
  if [ -z "$URLS" ]; then
    log "No URLs found in sitemap, aborting."
    RESULT="Nothing submitted: the live sitemap lists no address."
    exit 1
  fi
  SUBMITTED=$(printf '%s\n' "$URLS" | sed '/^$/d' | sed "s/\$/${TAB}every page (INDEXNOW_FULL)/")
  if [ "$DRY_RUN" = "true" ]; then
    submit_urls "$URLS"
    RESULT="Would submit $(printf '%s\n' "$URLS" | sed '/^$/d' | wc -l | tr -d ' ') address(es)."
    exit 0
  fi
  if submit_urls "$URLS"; then
    RESULT="Submitted $(printf '%s\n' "$URLS" | sed '/^$/d' | wc -l | tr -d ' ') address(es); IndexNow answered ${RESPONSE}."
    exit 0
  fi
  RESULT="Submitting failed: IndexNow answered ${RESPONSE:-nothing}."
  exit 1
fi

# --- Change detection (default, used by CI): UC-007 step 9, A3 -------------
# With the live sitemap: the sitemaps say it all. A page whose lastmod moved is
# a page whose readers see something new (BR-009: a change only the build
# reads leaves lastmod alone); a page the live sitemap lacks is new; an address
# that left the sitemap moved and is now the redirect of an alias (BR-012). A
# layout change moves no lastmod, so it notifies nothing (A3).
CANDIDATE_URLS=""
if [ -n "${PREVIOUS_SITEMAP:-}" ] && [ -s "$PREVIOUS_SITEMAP" ] && [ -f "${OUTPUT_DIR}/sitemap.xml" ]; then
  CHANGES=$(python3 - "$PREVIOUS_SITEMAP" "${OUTPUT_DIR}/sitemap.xml" "$OUTPUT_DIR" "$BASE_URL" <<'PY'
import os, re, sys
def read(path):
    xml = open(path, encoding="utf-8").read()
    return {m.group(1).strip(): (m.group(2) or "").strip() for m in re.finditer(
        r"<url>\s*<loc>([^<]+)</loc>(?:\s*<lastmod>([^<]+)</lastmod>)?", xml)}
live, build = read(sys.argv[1]), read(sys.argv[2])
def moved(before, after):
    # the day, or the whole moment when both fall on the same day
    if before[:10] == after[:10] and before:
        return before + " -> " + after
    return (before[:10] or "none") + " -> " + (after[:10] or "none")
for url in sorted(build):
    if url not in live:
        print("new\t" + url + "\tnew: not in the live sitemap")
    elif build[url] != live[url]:
        print("changed\t" + url + "\tchanged for its readers: lastmod " + moved(live[url], build[url]))
for url in sorted(set(live) - set(build)):
    # moved only when the build answers the old address with the redirect of an alias
    page = os.path.join(sys.argv[3], url[len(sys.argv[4]):].strip("/"), "index.html")
    redirect = os.path.isfile(page) and 'http-equiv="refresh"' in open(page, encoding="utf-8").read()
    if redirect:
        print("moved\t" + url + "\tmoved: now a redirect to its new address")
    else:
        print("left\t" + url + "\tleft the sitemap and is no redirect")
PY
)
  SOURCE="the live sitemap, fetched before the sync"
  REASONS=$(printf '%s\n' "$CHANGES" | awk -F'\t' '$1 != "left" && $2 != "" { print $2 "\t" $3 }')
  SKIPPED=$(printf '%s\n' "$CHANGES" | awk -F'\t' '$1 == "left" { print $2 "\t" $3 }')
  LEFT=$(printf '%s\n' "$CHANGES" | awk -F'\t' '$1 == "left" { print $2 }')
  if [ -n "$LEFT" ]; then
    log "Pages that left the sitemap but are no redirect (not notified):"
    printf '%s\n' "$LEFT" | sed 's/^/  - /'
  fi
  for kind in changed new moved; do
    URLS=$(printf '%s\n' "$CHANGES" | awk -F'\t' -v k="$kind" '$1 == k { print $2 }')
    [ -n "$URLS" ] || continue
    case "$kind" in
      changed) log "Pages whose last visible change is newer than the live sitemap says:" ;;
      new) log "Pages new since the live sitemap:" ;;
      moved) log "Pages that left the sitemap (moved, now a redirect):" ;;
    esac
    printf '%s\n' "$URLS" | sed 's/^/  - /'
    CANDIDATE_URLS="${CANDIDATE_URLS}${URLS}
"
  done
else
  # Without the live sitemap: the content files changed since the commit the
  # live site was built from, each mapped to the page Roq rendered for it.
  log "No live sitemap to compare with; changed pages are found through changed content."
  SOURCE="nothing: the live sitemap could not be read, so the content files changed since ${BEFORE_SHA:0:7} were used"
  CHANGED_FILES=""
  if [ -z "${BEFORE_SHA:-}" ] || [ "$BEFORE_SHA" = "0000000000000000000000000000000000000000" ]; then
    log "No previous commit to diff against either; no changed page can be found."
  elif ! git cat-file -e "${BEFORE_SHA}^{commit}" 2>/dev/null; then
    log "BEFORE_SHA (${BEFORE_SHA}) is not available locally - checkout probably used a shallow clone."
    log "No changed page can be found, rather than guessing what changed."
  else
    CHANGED_FILES=$(git diff --name-only "$BEFORE_SHA" "$AFTER_SHA" -- content/ || true)
    if [ -z "$CHANGED_FILES" ]; then
      log "No changes under content/ since ${BEFORE_SHA:0:7}."
      log "(Layout, CSS, and other non-content changes are intentionally ignored.)"
    else
      log "Changed content files (${BEFORE_SHA:0:7}..${AFTER_SHA:0:7}):"
      printf '%s\n' "$CHANGED_FILES" | sed 's/^/  - /'
    fi
  fi

  CANDIDATE_URLS=""
  while IFS= read -r file; do
    [ -n "$file" ] || continue

    dir="$(dirname "$file")"
    base="$(basename "$file")"

    case "$base" in
      _index.md|index.md)
        url_path="$dir"
        [ "$url_path" = "content" ] && url_path=""
        url_path="${url_path#content/}"
        ;;
      index.html)
        url_path=""
        ;;
      *.md|*.html)
        slug="${base%.*}"
        url_path="${dir#content/}"
        [ "$url_path" = "content" ] && url_path=""
        if [ -n "$url_path" ]; then
          url_path="${url_path}/${slug}"
        else
          url_path="$slug"
        fi
        ;;
      *)
        # Non-markdown file inside a page bundle (image, etc.) - the bundle's
        # own index.md change (if any) already covers it; nothing to derive here.
        continue
        ;;
    esac

    # Roq lowercases episode addresses (s02e02-...-Frankrijk -> ...-frankrijk).
    url_path="$(printf '%s' "$url_path" | tr '[:upper:]' '[:lower:]')"
    public_index="${OUTPUT_DIR}/${url_path}/index.html"
    [ -z "$url_path" ] && public_index="${OUTPUT_DIR}/index.html"

    if [ -f "$public_index" ]; then
      CANDIDATE_URLS="${CANDIDATE_URLS}${BASE_URL}/${url_path:+${url_path}/}
"
      REASONS="${REASONS}${BASE_URL}/${url_path:+${url_path}/}${TAB}changed file: ${file}
"
    else
      log "  (skipping ${file}: no rendered output at ${public_index} - draft, future-dated, or deleted)"
    fi
  done <<< "$CHANGED_FILES"
fi

# Dedupe (a page bundle can have multiple changed files, e.g. index.md + image)
CANDIDATE_URLS=$(printf '%s\n' "$CANDIDATE_URLS" | sed '/^$/d' | sort -u)

if [ -z "$CANDIDATE_URLS" ]; then
  log "No changed or new page - nothing to submit."
  RESULT="Nothing submitted: no page changed for its readers."
  exit 0
fi

# --- Debounce: skip URLs submitted within DEBOUNCE_SECONDS: UC-007 BR-003, A4
if [ ! -f "$STATE_FILE" ]; then
  # a dry run records nothing, not even an empty state
  [ "$DRY_RUN" = "true" ] && STATE_FILE="$(mktemp)"
  echo '{}' > "$STATE_FILE"
fi

NOW_EPOCH=$(date +%s)
FINAL_URLS=""
while IFS= read -r url; do
  [ -n "$url" ] || continue
  # shellcheck disable=SC2016 # $u is a jq variable
  last_submitted=$("$JQ_BIN" -r --arg u "$url" '.[$u] // empty' "$STATE_FILE")
  if [ -n "$last_submitted" ]; then
    elapsed=$(( NOW_EPOCH - last_submitted ))
    if [ "$elapsed" -lt "$DEBOUNCE_SECONDS" ]; then
      log "  (debounced: ${url} was submitted ${elapsed}s ago, < ${DEBOUNCE_SECONDS}s)"
      SKIPPED="${SKIPPED}
${url}${TAB}submitted ${elapsed}s ago, less than ${DEBOUNCE_SECONDS}s ($(reason_of "$url"))"
      continue
    fi
  fi
  FINAL_URLS="${FINAL_URLS}${url}
"
done <<< "$CANDIDATE_URLS"

FINAL_URLS=$(printf '%s\n' "$FINAL_URLS" | sed '/^$/d')

if [ -z "$FINAL_URLS" ]; then
  log "All changed URLs were debounced (submitted too recently) - nothing to submit."
  RESULT="Nothing submitted: every changed page was submitted less than ${DEBOUNCE_SECONDS}s ago."
  exit 0
fi

while IFS= read -r url; do
  SUBMITTED="${SUBMITTED}${url}${TAB}$(reason_of "$url")
"
done <<< "$FINAL_URLS"
COUNT=$(printf '%s\n' "$FINAL_URLS" | wc -l | tr -d ' ')

if [ "$DRY_RUN" = "true" ]; then
  submit_urls "$FINAL_URLS"
  RESULT="Would submit ${COUNT} address(es)."
  exit 0
fi

if submit_urls "$FINAL_URLS"; then
  RESULT="Submitted ${COUNT} address(es); IndexNow answered ${RESPONSE}."
  # Record successful submissions so we can debounce future runs.
  # shellcheck disable=SC2016 # $state, $now and $urls are jq variables
  UPDATED_STATE="$("$JQ_BIN" -n --slurpfile state "$STATE_FILE" --arg now "$NOW_EPOCH" --rawfile urls <(printf '%s\n' "$FINAL_URLS") '
    ($urls | split("\n") | map(select(length > 0))) as $submitted
    | $state[0] + (reduce $submitted[] as $u ({}; . + {($u): ($now | tonumber)}))
  ')"
  printf '%s\n' "$UPDATED_STATE" > "$STATE_FILE"
  exit 0
else
  RESULT="Submitting ${COUNT} address(es) failed: IndexNow answered ${RESPONSE:-nothing}. Nothing was recorded, so the next run tries them again."
  exit 1
fi
