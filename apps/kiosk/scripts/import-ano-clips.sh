#!/usr/bin/env bash
# Imports Ano's room clips (Kling 4.0, 724 x 1284, 24 fps, 5 s; r04-post-to-D, Nihi's
# D-to-r21, r21-to-r22 and r22-to-r23, and the night's D-night-to-r17b are 10 s) from the
# anohini-docs repo
# into apps/kiosk/src/main/res/raw, re-encoded without audio and with faststart, and
# tracks the grey picture of the wall frame where it moves in the video.
# Rerun it whenever clips are added or replaced: no code change is needed for a clip whose
# name is in the lists below (the app finds raw clips by name and plays only those present).
#
# The top 48 px (of 1284) are cropped away: every clip has a wooden ceiling trim there
# that would show as a stripe across the wall the kiosk extends above the video.
# Output is 724 x 1236 (ROOM_CLIP_WIDTH / ROOM_CLIP_HEIGHT in RoomVideoFrame.kt).
#
# Usage: apps/kiosk/scripts/import-ano-clips.sh [path/to/anohini-docs]
# The docs repo defaults to the sibling checkout ../anohini-docs. Requires ffmpeg, and
# python3 with Pillow for the tracking.
#
# Names map to raw resource names (lowercase a-z0-9_):
#   idle.mp4 -> ano_idle.mp4, D-to-r04.mp4 -> ano_d_to_r04.mp4, r04-hold.mp4 -> ano_r04_hold.mp4
# except the night clip: D-night-to-r17b.mp4 -> ano_dnight_to_r17.mp4 (its name in ClipGraph.kt).
# The night clip in res/raw is the owner-approved encode of the same take (2026-11-29); a
# rerun replaces it with this script's encode of the docs repo's clip (same crop and frames).
#
# - The room is motion-2 (images/ano/motion-2/clips): no window, a nail on the wall, the
#   family photo in a frame. A listed clip missing from the docs repo is skipped (it is
#   still being made); a raw clip no longer listed is removed.
# - The frame clips (the frame is in the video) are tracked in wall-frame mode (the whole
#   frame searched, no dissolves, pieces of grey split by Ano joined; see
#   track-photo-quads.py) into src/main/assets/ano_wall_frame_quads.csv.
# - The photo-show clips of motion-1 (r16a / r16b, Ano holding up a print) are debug-only
#   test material for the photo composite: src/debug/res/raw and
#   src/debug/assets/ano_photo_quads.csv.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../../.." && pwd)"
DOCS_REPO="${1:-${REPO_ROOT}/../anohini-docs}"
MOTION1_DIR="${DOCS_REPO}/images/ano/motion-1/clips/kling40"
MOTION2_DIR="${DOCS_REPO}/images/ano/motion-2/clips"
TARGET_DIR="${SCRIPT_DIR}/../src/main/res/raw"
DEBUG_TARGET_DIR="${SCRIPT_DIR}/../src/debug/res/raw"
WALL_FRAME_QUADS_FILE="${SCRIPT_DIR}/../src/main/assets/ano_wall_frame_quads.csv"
DEBUG_QUADS_FILE="${SCRIPT_DIR}/../src/debug/assets/ano_photo_quads.csv"

# Motion-2 clips without the frame (the app draws the hung frame over them). Must match
# the clip graph in ClipGraph.kt (Motion2Clips).
MOTION2_CLIPS=(
  idle
  D-to-r04 r04-hold r04-to-D r04-post-to-D
  D-to-r06 r06-to-D
  D-to-r08 r08-hold r08-to-D
  D-to-r09 r09-hold r09-to-D
  D-to-r10 r10-hold r10-to-D
  D-to-r14 r14-hold r14-to-D
  D-night-to-r17b
  D-to-r09b
  D-to-r21 r21-to-r22 r22-to-r23 r23-to-D
)
# Motion-2 clips with the frame in the video: hanging, taking down, looking at the photo.
MOTION2_FRAME_CLIPS=(r09b-to-r18c r18c-to-r19 r19-to-r18c r18c-to-r09b r19-to-r20 r20-hold r20-to-r19)
# Debug-only clips (motion-1 test material for the photo composite), in play order.
DEBUG_CLIPS=(D-to-r16a r16a-hold r16a-to-D D-to-r16b r16b-hold r16b-to-D)

raw_name() {
  case "$1" in
    D-night-to-r17b) echo "ano_dnight_to_r17" ;;
    *) echo "ano_$(echo "$1" | tr '[:upper:]' '[:lower:]' | tr '-' '_')" ;;
  esac
}

encode_clip() {
  ffmpeg -nostdin -loglevel error -y -i "$1" \
    -an -vf "crop=724:1236:0:48" -c:v libx264 -crf 24 -preset slow -pix_fmt yuv420p -movflags +faststart \
    "$2"
}

# Encodes the listed clips from $1 into $2, appending each imported raw path to the file $3.
# A clip not in the docs repo yet is noted in MISSING (its old raw file is removed at the
# end, with the unlisted ones). An ffmpeg failure stops the script (set -e).
MISSING=()
import_clips() {
  local source_dir="$1" target_dir="$2" list_file="$3"
  shift 3
  local base source name
  for base in "$@"; do
    source="${source_dir}/${base}.mp4"
    name="$(raw_name "${base}")"
    if [[ ! -f "${source}" ]]; then
      MISSING+=("${target_dir}/${name}.mp4")
      echo "Not yet available: ${base}" >&2
      continue
    fi
    encode_clip "${source}" "${target_dir}/${name}.mp4"
    echo "${base}.mp4 -> ${target_dir#"${SCRIPT_DIR}/../"}/${name}.mp4" >&2
    echo "${target_dir}/${name}.mp4" >> "${list_file}"
  done
}

if ! command -v ffmpeg >/dev/null 2>&1; then
  echo "ffmpeg not found on PATH" >&2
  exit 1
fi
for dir in "${MOTION1_DIR}" "${MOTION2_DIR}"; do
  if [[ ! -d "${dir}" ]]; then
    echo "Clip directory not found: ${dir}" >&2
    exit 1
  fi
done
mkdir -p "${TARGET_DIR}" "${DEBUG_TARGET_DIR}" "$(dirname "${WALL_FRAME_QUADS_FILE}")" "$(dirname "${DEBUG_QUADS_FILE}")"

WORK_DIR="$(mktemp -d)"
trap 'rm -rf "${WORK_DIR}"' EXIT
: > "${WORK_DIR}/main.txt"
: > "${WORK_DIR}/frame.txt"
: > "${WORK_DIR}/debug.txt"
import_clips "${MOTION2_DIR}" "${TARGET_DIR}" "${WORK_DIR}/main.txt" "${MOTION2_CLIPS[@]}"
import_clips "${MOTION2_DIR}" "${TARGET_DIR}" "${WORK_DIR}/frame.txt" "${MOTION2_FRAME_CLIPS[@]}"
import_clips "${MOTION1_DIR}" "${DEBUG_TARGET_DIR}" "${WORK_DIR}/debug.txt" "${DEBUG_CLIPS[@]}"
frame_clips=()
while IFS= read -r path; do frame_clips+=("${path}"); done < "${WORK_DIR}/frame.txt"
debug_clips=()
while IFS= read -r path; do debug_clips+=("${path}"); done < "${WORK_DIR}/debug.txt"

# Only now that every import succeeded: no stale clip from an earlier room may stand in for
# one not delivered yet, and raw clips no longer listed (motion-1 leftovers, dropped poses) go.
for stale in "${MISSING[@]+"${MISSING[@]}"}"; do
  if [[ -e "${stale}" ]]; then
    rm "${stale}"
    echo "Removed $(basename "${stale}") (not delivered yet)" >&2
  fi
done
listed=()
for base in "${MOTION2_CLIPS[@]}" "${MOTION2_FRAME_CLIPS[@]}"; do listed+=("$(raw_name "${base}").mp4"); done
for existing in "${TARGET_DIR}"/ano_*.mp4; do
  [[ -e "${existing}" ]] || continue
  file="$(basename "${existing}")"
  if [[ ! " ${listed[*]} " == *" ${file} "* ]]; then
    rm "${existing}"
    echo "Removed ${file} (no longer listed)" >&2
  fi
done

if (( ${#frame_clips[@]} > 0 )); then
  python3 "${SCRIPT_DIR}/track-photo-quads.py" --wall-frame "${WALL_FRAME_QUADS_FILE}" "${frame_clips[@]}"
  echo "Wall frame quads written to ${WALL_FRAME_QUADS_FILE}" >&2
fi
if (( ${#debug_clips[@]} > 0 )); then
  python3 "${SCRIPT_DIR}/track-photo-quads.py" "${DEBUG_QUADS_FILE}" "${debug_clips[@]}"
  echo "Photo quads written to ${DEBUG_QUADS_FILE}" >&2
fi
