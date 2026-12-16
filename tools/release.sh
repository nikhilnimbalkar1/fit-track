#!/usr/bin/env bash
# Publishes a GitHub release with the APK attached.
#   tools/release.sh 2.3 app/build/outputs/apk/release/app-release.apk notes.md [commit]
# The APK is attached as FitTrack-<version>.apk. The newest release also gets FitTrack.apk, so
# https://github.com/nikhilnimbalkar1/fit-track/releases/latest/download/FitTrack.apk is always the newest.
# LATEST=false publishes an older version without making it the newest.
set -euo pipefail
ver=$1; apk=$2; notes=$3; commit=${4:-$(git rev-parse HEAD)}; latest=${LATEST:-true}
repo=nikhilnimbalkar1/fit-track
id=$(gh api "repos/$repo/releases" -f tag_name="v$ver" -f target_commitish="$commit" -f name="FitTrack $ver" \
  -F body=@"$notes" -f make_latest="$latest" --jq .id)
upload() {
  gh api --method POST -H "Content-Type: application/vnd.android.package-archive" \
    "https://uploads.github.com/repos/$repo/releases/$id/assets?name=$2" --input "$1" --jq .browser_download_url
}
upload "$apk" "FitTrack-$ver.apk"
if [ "$latest" = true ]; then
  # Only one release may hold the fixed name: take it off the one before.
  for old in $(gh api "repos/$repo/releases" --jq ".[] | select(.id != $id) | .assets[] | select(.name == \"FitTrack.apk\") | .id"); do
    gh api --method DELETE "repos/$repo/releases/assets/$old"
  done
  upload "$apk" "FitTrack.apk"
fi
