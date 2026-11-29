#!/usr/bin/env bash
# Copies the felt material from the Android design system (shared/designsystem, the source
# of truth both Android apps use) into the git-ignored LetterFamily/Resources/Android/,
# which the synchronized LetterFamily folder bundles into the app: the felt face
# (res/font/*.ttf, Zen Maru Gothic), the felt textures and the route patches
# (res/drawable-nodpi/*), and the font's licence (assets/licenses/*.txt). Run it after a
# fresh checkout and whenever the Android material changes:
#
#   apps/ios-family/scripts/sync-android-assets.sh
#
# The folder is replaced as a whole, so a file removed on Android goes here too.
set -euo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ios_root="$(cd "${script_dir}/.." && pwd)"
android_main="$(cd "${ios_root}/../../shared/designsystem/src/main" && pwd)"
target="${ios_root}/LetterFamily/Resources/Android"

drawables_dir="${android_main}/res/drawable-nodpi"
fonts_dir="${android_main}/res/font"
licenses_dir="${android_main}/assets/licenses"

for dir in "${drawables_dir}" "${fonts_dir}" "${licenses_dir}"; do
    [[ -d "${dir}" ]] || { echo "Missing Android folder: ${dir}" >&2; exit 1; }
done

shopt -s nullglob
drawables=("${drawables_dir}"/*)
fonts=("${fonts_dir}"/*.ttf)
licenses=("${licenses_dir}"/*.txt)
shopt -u nullglob

if (( ${#drawables[@]} == 0 || ${#fonts[@]} == 0 || ${#licenses[@]} == 0 )); then
    echo "Nothing to copy: ${#drawables[@]} drawables, ${#fonts[@]} fonts, ${#licenses[@]} licences" >&2
    exit 1
fi
expected=$(( ${#drawables[@]} + ${#fonts[@]} + ${#licenses[@]} ))

staging="$(mktemp -d)"
trap 'rm -rf "${staging}"' EXIT
cp "${drawables[@]}" "${fonts[@]}" "${licenses[@]}" "${staging}/"

copied=$(find "${staging}" -type f | wc -l | tr -d ' ')
if [[ "${copied}" != "${expected}" ]]; then
    echo "File count check failed: expected ${expected}, copied ${copied} (a name clash?)" >&2
    exit 1
fi

rm -rf "${target}"
mkdir -p "$(dirname "${target}")"
mv "${staging}" "${target}"
chmod 755 "${target}"
trap - EXIT
echo "Synced ${copied} files into ${target#"${ios_root}/"}: ${#drawables[@]} drawables, ${#fonts[@]} fonts, ${#licenses[@]} licences"
