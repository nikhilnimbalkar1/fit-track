#!/usr/bin/env bash
# Ships a version to GitHub Releases:
#   tools/release.sh 2.3 app/build/outputs/apk/release/app-release.apk notes.md [commit]
# Makes a commit on top of [commit] (default HEAD) that adds dist/FitTrack-<version>.apk and
# dist/notes-<version>.md, tags it v<version> and pushes only the tag. The Release workflow
# (.github/workflows/release.yml) then publishes the release with the APK. main never holds APKs.
# OLDER=1 publishes a past version without making it the newest.
set -euo pipefail
ver=$1; apk=$2; notes=$3; base=${4:-HEAD}
root=$(git rev-parse --show-toplevel)
tmp=$(mktemp -d)
trap 'git -C "$root" worktree remove --force "$tmp"' EXIT
git -C "$root" worktree add -q --detach "$tmp" "$base"
mkdir -p "$tmp/dist" "$tmp/.github/workflows"
cp "$apk" "$tmp/dist/FitTrack-$ver.apk"
cp "$notes" "$tmp/dist/notes-$ver.md"
# Older versions predate the workflow, and a tag only runs the workflow it holds.
cp "$root/.github/workflows/release.yml" "$tmp/.github/workflows/release.yml"
if [ -n "${OLDER:-}" ]; then touch "$tmp/dist/older"; fi
who=$(git -C "$root" log -1 --format='%an' "$base"); mail=$(git -C "$root" log -1 --format='%ae' "$base")
git -C "$tmp" add -f dist .github
git -C "$tmp" -c user.name="$who" -c user.email="$mail" commit -q -m "Release $ver"
git -C "$root" tag "v$ver" "$(git -C "$tmp" rev-parse HEAD)"
git -C "$root" push -q origin "v$ver"
echo "Pushed v$ver: https://github.com/nikhilnimbalkar1/fit-track/releases/tag/v$ver"
