#!/usr/bin/env bash
# Puts a new build in dist/ for download, with its notes:
#   tools/release.sh app/build/outputs/apk/release/app-release.apk notes.md
# Commit and push it; then Actions, Release, Run workflow on GitHub publishes it as a release.
set -euo pipefail
root=$(git rev-parse --show-toplevel)
mkdir -p "$root/dist"
cp "$1" "$root/dist/FitTrack.apk"
cp "$2" "$root/dist/notes.md"
