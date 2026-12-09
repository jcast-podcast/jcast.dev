#!/bin/sh
# UC-007 step 6 and A2: every expected image is in the build, in every width, or the publication stops.
set -eu

repo_root="$(CDPATH='' cd -- "$(dirname -- "$0")/.." && pwd)"
cd "$repo_root"

out="${OUTPUT_DIR:-target/roq}"

if [ ! -f "$out/index.html" ]; then
  echo "$out/ is missing; generate the site first (./mvnw package quarkus:run -Dquarkus.roq.generator.batch=true)" >&2
  exit 1
fi

sh scripts/export-legacy-images.sh

require_file() {
  if [ ! -f "$1" ]; then
    echo "missing expected file: $1" >&2
    exit 1
  fi
}

require_grep() {
  pattern="$1"
  file="$2"
  if ! grep -Eq "$pattern" "$file"; then
    echo "missing expected pattern in $file: $pattern" >&2
    exit 1
  fi
}

reject_grep() {
  pattern="$1"
  file="$2"
  if grep -Eq "$pattern" "$file"; then
    echo "unexpected pattern in $file: $pattern" >&2
    exit 1
  fi
}

require_file "$out/images/thumbnails/s01e01.webp"
require_file "$out/images/blog/logo.png"
require_file "$out/images/avatars/maarten-casteels-avatar.webp"
require_file "$out/images/logo-without-bg.png"
require_file "$out/images/logo-240.webp"

# Every episode in the build has its thumbnail in every width, WebP and JPEG (UC-007 BR-007, BR-011).
# The redirect page at an alias (BR-012) is no episode and has no images.
episodes=0
for page in "$out"/episodes/*/index.html; do
  [ -f "$page" ] || continue
  if grep -q 'http-equiv="refresh"' "$page"; then
    continue
  fi
  bundle="$(dirname -- "$page")"
  episodes=$((episodes + 1))
  for width in 320 640 1024; do
    require_file "$bundle/thumbnail-${width}w.webp"
    require_file "$bundle/thumbnail-${width}w.jpg"
  done
done
if [ "$episodes" -eq 0 ]; then
  echo "missing expected files: no episode pages in $out/episodes/" >&2
  exit 1
fi

require_grep 'src="/episodes/s01e01-professional-developer-what/thumbnail-640w\.jpg"' "$out/episodes/s01e01-professional-developer-what/index.html"
require_grep 'srcset="/episodes/s01e01-professional-developer-what/thumbnail-320w\.webp 320w, [^"]*thumbnail-1024w\.webp 1024w"' "$out/episodes/s01e01-professional-developer-what/index.html"
require_file "$out/episodes/s01e01-professional-developer-what/thumbnail-1024w.webp"
require_grep 'src="/blog/2026-05-08-genereren-van-afbeeldingen/thumbnail-640w\.jpg"' "$out/blog/2026-05-08-genereren-van-afbeeldingen/index.html"
require_grep 'srcset="/images/avatars/maarten-casteels-avatar-96w\.webp 96w, [^"]*-320w\.webp 320w"' "$out/blog/2026-05-08-genereren-van-afbeeldingen/index.html"
require_file "$out/images/avatars/maarten-casteels-avatar-192w.jpg"
require_grep 'srcset="/blog/2026-01-25-jcast-merch/full_color-320w\.webp' "$out/blog/2026-01-25-jcast-merch/index.html"
require_grep 'src="/images/logo-240\.webp"' "$out/index.html"
require_grep 'width="[0-9]+"' "$out/about/index.html"
require_grep 'height="[0-9]+"' "$out/about/index.html"
require_grep 'og:image" content="https://jcast.dev/episodes/s01e01-professional-developer-what/social.png"' "$out/episodes/s01e01-professional-developer-what/index.html"
require_grep 'og:image" content="https://jcast.dev/images/blog/logo.png"' "$out/blog/2026-05-08-genereren-van-afbeeldingen/index.html"
reject_grep 'og:image" content="https://jcast.dev/images/thumbnails/social.png"' "$out/episodes/s01e01-professional-developer-what/index.html"
require_grep '"image":"https://jcast.dev/images/thumbnails/s01e01.webp"' "$out/episodes/s01e01-professional-developer-what/index.html"

reject_grep 'og:image" content=""' "$out/blog/index.html"
reject_grep 'twitter:image" content=""' "$out/blog/index.html"

if find "$out" \( -name '*.mp3' -o -name 'transcript.*' -o -name 'background.png' -o -name 'thumbnail-3000.*' -o -name 'instagram*' \) | grep -q .; then
  echo "bronbestanden (mp3, transcript, background, instagram) staan in $out/" >&2
  exit 1
fi

echo "image output verification passed"
