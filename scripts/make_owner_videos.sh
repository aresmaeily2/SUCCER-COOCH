#!/bin/bash
# Owner-review video assembly (see README-owner.md and acceptance/OwnerVideoBase.kt).
#
# The Or*VideoTest suites render the real production UI frame-by-frame into
# app/build/video-frames/<scene>/frame_*.png (100 ms per frame — the Compose
# clock is stepped in fixed slices, so 10 fps plays at true natural speed).
# This script assembles each scene directory into an MP4 with ffmpeg.
#
# Usage:  bash scripts/make_owner_videos.sh [frames-dir] [out-dir]
set -euo pipefail

FRAMES="${1:-app/build/video-frames}"
OUT="${2:-owner-videos}"

if ! command -v ffmpeg >/dev/null 2>&1; then
  echo "ERROR: ffmpeg not found. Install it (e.g. 'sudo apt install ffmpeg') and re-run." >&2
  exit 1
fi
if [ ! -d "$FRAMES" ]; then
  echo "ERROR: frames directory '$FRAMES' not found." >&2
  echo "Run first: ./gradlew testDebugUnitTest -PownerVideos=true" >&2
  exit 1
fi

mkdir -p "$OUT"
total=0
for dir in "$FRAMES"/*/; do
  scene="$(basename "$dir")"
  frames=$(ls "$dir"frame_*.png 2>/dev/null | wc -l || true)
  if [ "$frames" -eq 0 ]; then
    echo "SKIP  $scene (no frames)"
    continue
  fi
  # -r 10 : each captured frame represents 100 ms of real app time
  ffmpeg -y -loglevel error -framerate 10 -i "$dir/frame_%04d.png" \
    -c:v libx264 -pix_fmt yuv420p -movflags +faststart "$OUT/$scene.mp4"
  echo "OK    $scene  ($frames frames -> $OUT/$scene.mp4)"
  total=$((total + 1))
done

echo
echo "Assembled $total video(s) in '$OUT'."
