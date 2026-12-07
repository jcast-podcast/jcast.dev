#!/usr/bin/env bash
# Waits until the live site serves this build: UC-007 step 9, A11.
#
# After the sync to S3, CloudFront can serve the previous version of a page for
# as long as its cache keeps it. Search engines are told about the changes only
# once readers get them, so this script asks the live site for every page of
# the build's sitemap, the sitemap itself, the feed and the text files at the
# root (robots.txt and the IndexNow key), and compares each answer byte for
# byte with the file in the build. It asks again until all of them match, or
# fails when they still do not after TIMEOUT_SECONDS.
#
# Usage: bash scripts/verify-live.sh
#
# Environment:
#   OUTPUT_DIR           Optional. The built site. Defaults to target/roq.
#   BASE_URL             Optional. Where the live site is asked. Defaults to
#                        https://jcast.dev; the tests point it at a local server.
#   TIMEOUT_SECONDS      Optional. Defaults to 300.
#   INTERVAL_SECONDS     Optional. Between two rounds. Defaults to 15.
#   CURL_BIN             Optional. Defaults to curl.
#   GITHUB_STEP_SUMMARY  Set by GitHub Actions: the run's summary page, where
#                        the script reports what it compared and the outcome.

set -euo pipefail

SITE_URL="https://jcast.dev"
OUTPUT_DIR="${OUTPUT_DIR:-target/roq}"
BASE_URL="${BASE_URL:-$SITE_URL}"
TIMEOUT_SECONDS="${TIMEOUT_SECONDS:-300}"
INTERVAL_SECONDS="${INTERVAL_SECONDS:-15}"
CURL_BIN="${CURL_BIN:-curl}"

log() { printf '%s\n' "$*"; }

summary() {
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    printf '%s\n' "$@" >> "$GITHUB_STEP_SUMMARY"
  fi
}

if [ ! -f "${OUTPUT_DIR}/sitemap.xml" ]; then
  log "No sitemap at ${OUTPUT_DIR}/sitemap.xml: there is no build to compare with."
  summary "### Live site" "" "No build to compare with: ${OUTPUT_DIR}/sitemap.xml is missing."
  exit 1
fi

# The address of each page, from the sitemap, and the files at the root.
PATHS=$(
  {
    grep -o '<loc>[^<]*' "${OUTPUT_DIR}/sitemap.xml" | sed 's/^<loc>//' | sed "s#^${SITE_URL}##"
    printf '%s\n' /sitemap.xml /index.xml
    for file in "${OUTPUT_DIR}"/*.txt; do
      [ -f "$file" ] && printf '/%s\n' "$(basename "$file")"
    done
  } | sed '/^$/d' | sort -u
)
COUNT=$(printf '%s\n' "$PATHS" | wc -l | tr -d ' ')

# The file of the build that answers an address.
built() {
  case "$1" in
    */) printf '%s%sindex.html' "$OUTPUT_DIR" "$1" ;;
    *) printf '%s%s' "$OUTPUT_DIR" "$1" ;;
  esac
}

ANSWER="$(mktemp)"
trap 'rm -f "$ANSWER"' EXIT

START=$(date +%s)
log "Comparing ${COUNT} addresses of ${BASE_URL} with ${OUTPUT_DIR}."
while :; do
  DIFFERENT=""
  while IFS= read -r path; do
    file="$(built "$path")"
    if [ ! -f "$file" ]; then
      DIFFERENT="${DIFFERENT}${path} (not in the build)
"
    elif ! "$CURL_BIN" -fsS --max-time 20 -o "$ANSWER" "${BASE_URL}${path}" 2>/dev/null; then
      DIFFERENT="${DIFFERENT}${path} (no answer)
"
    elif ! cmp -s "$ANSWER" "$file"; then
      DIFFERENT="${DIFFERENT}${path} (still the previous version)
"
    fi
  done <<< "$PATHS"
  DIFFERENT=$(printf '%s' "$DIFFERENT" | sed '/^$/d')
  ELAPSED=$(( $(date +%s) - START ))

  if [ -z "$DIFFERENT" ]; then
    log "✅ ${BASE_URL} serves this build: ${COUNT} addresses match, after ${ELAPSED}s."
    summary "### Live site" "" "${BASE_URL} serves this build: all ${COUNT} addresses match the build, after ${ELAPSED}s."
    exit 0
  fi

  if [ "$ELAPSED" -ge "$TIMEOUT_SECONDS" ]; then
    WRONG=$(printf '%s\n' "$DIFFERENT" | wc -l | tr -d ' ')
    log "❌ After ${ELAPSED}s, ${WRONG} of ${COUNT} addresses still differ from the build:"
    printf '%s\n' "$DIFFERENT" | sed 's/^/  - /'
    summary "### Live site" "" \
      "After ${ELAPSED}s, ${WRONG} of ${COUNT} addresses of ${BASE_URL} still differ from the build, so search engines are not told:" "" \
      "$(printf '%s\n' "$DIFFERENT" | sed 's/^/- /')"
    exit 1
  fi

  log "$(printf '%s\n' "$DIFFERENT" | wc -l | tr -d ' ') of ${COUNT} addresses differ after ${ELAPSED}s; asking again in ${INTERVAL_SECONDS}s."
  sleep "$INTERVAL_SECONDS"
done
