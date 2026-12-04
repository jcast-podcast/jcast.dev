#!/bin/bash
# Releases the prepared episode onto trunk: the work of auto-release-episode.yml
# (UC-008), kept in a script so it can be run, and tested, on any clone.
#
# How it works:
#   1. Guard: a scheduled run only goes on from 08:00 Europe/Brussels on the
#      first Monday of the month (the only Monday with a day of the month from
#      1 to 7). A manual run (GITHUB_EVENT_NAME=workflow_dispatch) skips this.
#   2. Finds the one branch feat/sXXeXX or feature/sXXeXX on the remote.
#      None: ends quietly when a release happened in the last 12 hours (the
#      tag released/<branch>), otherwise fails. Several: fails, never guesses.
#   3. Rebases the branch onto trunk and runs the front matter check. Any
#      failure leaves trunk and the branch on the remote as they were.
#   4. Pushes the result to trunk (a fast-forward, never a merge commit), tags
#      the release released/<branch> and deletes the branch, in one atomic push.
#
# Run it from the root of a clone with the full history, with a remote that
# holds trunk and the episode branch.
#
# Env vars (the defaults are what the workflow uses):
#   RELEASE_NOW         Optional. The moment "now" for the guard and for the
#                       12-hour check, as an ISO time in UTC, for example
#                       2026-12-07T07:00:00Z. Defaults to the real clock.
#   GITHUB_EVENT_NAME   Optional. "workflow_dispatch" marks a manual run.
#   RELEASE_REMOTE      Optional. The remote name. Defaults to origin.
#   FRONTMATTER_CHECK   Optional. The front matter check command. Defaults to
#                       "jbang scripts/validate/Frontmatter.java".
#   GITHUB_OUTPUT       Optional. When set, receives before_sha (trunk before
#                       the release, for the deploy) and released=true.

set -uo pipefail

REMOTE="${RELEASE_REMOTE:-origin}"
FRONTMATTER_CHECK="${FRONTMATTER_CHECK:-jbang scripts/validate/Frontmatter.java}"
OUTPUT="${GITHUB_OUTPUT:-/dev/null}"

# The epoch of "now": GNU date reads the ISO time with -d, BSD date with -j -f.
if [ -n "${RELEASE_NOW:-}" ]; then
  NOW=$(date -u -d "$RELEASE_NOW" +%s 2>/dev/null \
    || date -j -u -f '%Y-%m-%dT%H:%M:%SZ' "$RELEASE_NOW" +%s)
else
  NOW=$(date +%s)
fi

# A date part of the epoch, in Brussels time (GNU: -d @epoch, BSD: -r epoch).
brussels() { TZ=Europe/Brussels date -d "@$NOW" "+$1" 2>/dev/null || TZ=Europe/Brussels date -r "$NOW" "+$1"; }

if [ "${GITHUB_EVENT_NAME:-}" = "workflow_dispatch" ]; then
  echo "Manual run - bypassing date/time guard"
else
  HOUR=$(brussels %H)
  DOW=$(brussels %u)   # 1 = Monday
  DOM=$(brussels %d)   # 01-31, zero-padded

  # First Monday = the only Monday whose day-of-month is between 1 and 7.
  if [ "$((10#$HOUR))" -ge 8 ] && [ "$DOW" = "1" ] && [ "$((10#$DOM))" -ge 1 ] && [ "$((10#$DOM))" -le 7 ]; then
    echo "First Monday, 08:00 Europe/Brussels or later - running job"
  else
    echo "Not the first Monday after 08:00 Europe/Brussels (hour=$HOUR dow=$DOW dom=$DOM) - skipping"
    exit 0
  fi
fi

git config user.name >/dev/null || git config user.name "github-actions[bot]"
git config user.email >/dev/null || git config user.email "github-actions[bot]@users.noreply.github.com"

git fetch --all --tags || exit 1

# Accept feature/sXXeXX and feat/sXXeXX. S02E07 lived on feat/s02e07,
# was never matched and the job stayed green without releasing.
MATCHES=$(git branch -r | sed 's/^ *//' | grep -E "^$REMOTE/(feat|feature)/s[0-9]{2}e[0-9]{2}\$" || true)
COUNT=$(printf '%s' "$MATCHES" | grep -c . || true)

if [ "$COUNT" -eq 0 ]; then
  # Two cron runs can pass the guard (summer: 06 and 07 UTC) or a late
  # run can follow an earlier one; the second must not fail.
  # Each release leaves a tag released/<branch>; trunk has no merge commit to look for.
  SINCE=$(( NOW - 43200 ))
  if git for-each-ref --format='%(creatordate:unix)' 'refs/tags/released/' | awk -v since="$SINCE" '$1 >= since { found = 1 } END { exit !found }'; then
    echo "Already released in the last 12 hours - nothing to do"
    exit 0
  fi
  echo "::error::No episode branch found matching (feat|feature)/sXXeXX"
  exit 1
fi
if [ "$COUNT" -gt 1 ]; then
  echo "::error::Multiple episode branches found, refusing to guess:"
  echo "$MATCHES"
  exit 1
fi
EPISODE_BRANCH="$MATCHES"

BRANCH_NAME=${EPISODE_BRANCH#"$REMOTE"/}
echo "Found episode branch: $BRANCH_NAME"
echo "before_sha=$(git rev-parse "$REMOTE/trunk")" >> "$OUTPUT"

# trunk requires a linear history: the branch is rebased onto trunk and
# trunk fast-forwards to it, never a merge commit. A branch that does not
# rebase cleanly stays open and nothing is released.
git checkout -q -B release "$EPISODE_BRANCH"
if ! git rebase "$REMOTE/trunk"; then
  git rebase --abort
  echo "::error::$BRANCH_NAME does not rebase cleanly onto trunk; not released"
  exit 1
fi

# The branch reaches trunk without a pull request, so check what will
# land: a branch that fails stays open and nothing is released.
if ! $FRONTMATTER_CHECK; then
  echo "::error::$BRANCH_NAME breaks the front matter check; not released"
  exit 1
fi

# Annotated: its date is the release, which the 12-hour check above reads.
git tag -a -m "Released $BRANCH_NAME" "released/$BRANCH_NAME" || exit 1
# One atomic push: trunk moves, the tag appears and the branch goes, or none of
# them happens. A half release (trunk moved, branch still there) would make
# the next run release the same episode again or report it missing.
if ! git push --atomic "$REMOTE" HEAD:trunk "refs/tags/released/$BRANCH_NAME" ":refs/heads/$BRANCH_NAME"; then
  git tag -d "released/$BRANCH_NAME" >/dev/null
  echo "::error::$BRANCH_NAME could not be pushed; trunk and the branch are unchanged"
  exit 1
fi

echo "released=true" >> "$OUTPUT"
echo "Released $BRANCH_NAME onto trunk and deleted the branch"
