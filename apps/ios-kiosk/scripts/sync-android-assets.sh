#!/usr/bin/env bash
# Copies the room's material from the Android kiosk (the source of truth) into the
# git-ignored LetterHome/Resources/Android/, which the synchronized LetterHome folder
# bundles into the app: Ano's clips (res/raw/*.mp4), the wall-frame overlays and felt
# pictures (res/drawable-nodpi/*), the fonts (res/font/*.ttf) and the tracked wall-frame
# quads (assets/ano_wall_frame_quads.csv). Run it after a fresh checkout and whenever
# the Android material changes:
#
#   apps/ios-kiosk/scripts/sync-android-assets.sh
#
# The folder is replaced as a whole, so a file removed on Android goes here too.
set -euo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ios_root="$(cd "${script_dir}/.." && pwd)"
android_main="$(cd "${ios_root}/../kiosk/src/main" && pwd)"
target="${ios_root}/LetterHome/Resources/Android"

clips_dir="${android_main}/res/raw"
drawables_dir="${android_main}/res/drawable-nodpi"
fonts_dir="${android_main}/res/font"
quads_file="${android_main}/assets/ano_wall_frame_quads.csv"

for dir in "${clips_dir}" "${drawables_dir}" "${fonts_dir}"; do
    [[ -d "${dir}" ]] || { echo "Missing Android folder: ${dir}" >&2; exit 1; }
done
[[ -f "${quads_file}" ]] || { echo "Missing Android file: ${quads_file}" >&2; exit 1; }

shopt -s nullglob
clips=("${clips_dir}"/*.mp4)
drawables=("${drawables_dir}"/*)
fonts=("${fonts_dir}"/*.ttf)
shopt -u nullglob

expected=$(( ${#clips[@]} + ${#drawables[@]} + ${#fonts[@]} + 1 ))
if (( ${#clips[@]} == 0 || ${#drawables[@]} == 0 || ${#fonts[@]} == 0 )); then
    echo "Nothing to copy: ${#clips[@]} clips, ${#drawables[@]} drawables, ${#fonts[@]} fonts" >&2
    exit 1
fi

staging="$(mktemp -d)"
trap 'rm -rf "${staging}"' EXIT
cp "${clips[@]}" "${drawables[@]}" "${fonts[@]}" "${quads_file}" "${staging}/"

copied=$(find "${staging}" -type f | wc -l | tr -d ' ')
if [[ "${copied}" != "${expected}" ]]; then
    echo "File count check failed: expected ${expected}, copied ${copied} (a name clash?)" >&2
    exit 1
fi

rm -rf "${target}"
mv "${staging}" "${target}"
trap - EXIT
echo "Synced ${copied} files into ${target#"${ios_root}/"}: ${#clips[@]} clips, ${#drawables[@]} drawables, ${#fonts[@]} fonts, 1 quads table"
