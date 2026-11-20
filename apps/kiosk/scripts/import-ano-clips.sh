#!/usr/bin/env bash
# Imports Ano's room clips (motion-1, Kling 4.0) from the anohini-docs repo into
# apps/kiosk/src/main/res/raw, re-encoded without audio and with faststart.
# The top 48 px (of 1284) are cropped away: every clip has a wooden ceiling trim there
# that would show as a stripe across the wall the kiosk extends above the video.
# Output is 724 x 1236 (ROOM_CLIP_WIDTH / ROOM_CLIP_HEIGHT in RoomVideoFrame.kt).
#
# Usage: apps/kiosk/scripts/import-ano-clips.sh [path/to/anohini-docs]
# The docs repo defaults to the sibling checkout ../anohini-docs. Requires ffmpeg.
#
# Names map to raw resource names (lowercase a-z0-9_):
#   idle.mp4 -> ano_idle.mp4, D-to-r04.mp4 -> ano_d_to_r04.mp4, r04-hold.mp4 -> ano_r04_hold.mp4
#
# The photo-show clips (r16a / r16b, Ano holding up a print with a flat grey picture) are
# debug-only test material for the photo composite: they go to src/debug/res/raw, and
# track-photo-quads.py then writes their per-frame picture quads to
# src/debug/assets/ano_photo_quads.csv. Requires python3 with Pillow for that step.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../../.." && pwd)"
DOCS_REPO="${1:-${REPO_ROOT}/../anohini-docs}"
SOURCE_DIR="${DOCS_REPO}/images/ano/motion-1/clips/kling40"
TARGET_DIR="${SCRIPT_DIR}/../src/main/res/raw"
DEBUG_TARGET_DIR="${SCRIPT_DIR}/../src/debug/res/raw"
QUADS_FILE="${SCRIPT_DIR}/../src/debug/assets/ano_photo_quads.csv"
# Debug-only clips (test material for the photo composite), in play order.
DEBUG_CLIPS=(D-to-r16a r16a-hold r16a-to-D D-to-r16b r16b-hold r16b-to-D)

# Clips not imported yet: the wall-frame clips will be redone (the frame is too small).
SKIPPED_CLIPS=(r09-to-r18 r18-to-r19 r19-to-r18 r18-to-r09)

is_skipped_clip() {
  local candidate
  for candidate in "${SKIPPED_CLIPS[@]}"; do
    [[ "${candidate}" == "$1" ]] && return 0
  done
  return 1
}

is_debug_clip() {
  local candidate
  for candidate in "${DEBUG_CLIPS[@]}"; do
    [[ "${candidate}" == "$1" ]] && return 0
  done
  return 1
}

if ! command -v ffmpeg >/dev/null 2>&1; then
  echo "ffmpeg not found on PATH" >&2
  exit 1
fi
if [[ ! -d "${SOURCE_DIR}" ]]; then
  echo "Clip directory not found: ${SOURCE_DIR}" >&2
  exit 1
fi

mkdir -p "${TARGET_DIR}" "${DEBUG_TARGET_DIR}"
count=0
for source in "${SOURCE_DIR}"/*.mp4; do
  base="$(basename "${source}" .mp4)"
  name="ano_$(echo "${base}" | tr '[:upper:]' '[:lower:]' | tr '-' '_')"
  if [[ ! "${name}" =~ ^[a-z][a-z0-9_]*$ ]]; then
    echo "Skipping ${base}: not a valid raw resource name (${name})" >&2
    continue
  fi
  if is_skipped_clip "${base}"; then
    echo "Skipping ${base}: not imported yet"
    continue
  fi
  target="${TARGET_DIR}"
  if is_debug_clip "${base}"; then target="${DEBUG_TARGET_DIR}"; fi
  ffmpeg -nostdin -loglevel error -y -i "${source}" \
    -an -vf "crop=724:1236:0:48" -c:v libx264 -crf 24 -preset slow -pix_fmt yuv420p -movflags +faststart \
    "${target}/${name}.mp4"
  echo "${base}.mp4 -> ${target#"${SCRIPT_DIR}/../"}/${name}.mp4"
  count=$((count + 1))
done
echo "Imported ${count} clips"

debug_clips=()
for base in "${DEBUG_CLIPS[@]}"; do
  debug_clips+=("${DEBUG_TARGET_DIR}/ano_$(echo "${base}" | tr '[:upper:]' '[:lower:]' | tr '-' '_').mp4")
done
mkdir -p "$(dirname "${QUADS_FILE}")"
python3 "${SCRIPT_DIR}/track-photo-quads.py" "${QUADS_FILE}" "${debug_clips[@]}"
echo "Photo quads written to ${QUADS_FILE}"
