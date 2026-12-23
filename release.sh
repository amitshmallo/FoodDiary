#!/usr/bin/env bash
# Build a new installer (APK) for her phone.
#
#   ./release.sh            -> bump patch  (1.0.0 -> 1.0.1)
#   ./release.sh minor      -> bump minor  (1.0.1 -> 1.1.0)
#   ./release.sh major      -> bump major  (1.1.0 -> 2.0.0)
#   ./release.sh current    -> rebuild the current version, no bump
#
# Output: releases/FoodDiary-<version>.apk, plus a git commit + tag v<version>.
set -euo pipefail
cd "$(dirname "$0")"

export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}"
export ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"

if [[ ! -f keystore.properties ]]; then
  echo "ERROR: keystore.properties not found. Without the original signing key, updates can't install over her app." >&2
  exit 1
fi
if [[ -n "$(git status --porcelain)" ]]; then
  echo "ERROR: commit your changes first, so the release matches what's in git." >&2
  exit 1
fi

bump="${1:-patch}"
code=$(grep '^versionCode=' version.properties | cut -d= -f2)
name=$(grep '^versionName=' version.properties | cut -d= -f2)
IFS=. read -r MA MI PA <<<"$name"
case "$bump" in
  major) MA=$((MA + 1)); MI=0; PA=0 ;;
  minor) MI=$((MI + 1)); PA=0 ;;
  patch) PA=$((PA + 1)) ;;
  current) ;;
  *) echo "usage: $0 [patch|minor|major|current]" >&2; exit 1 ;;
esac
if [[ "$bump" != current ]]; then
  code=$((code + 1))
  name="$MA.$MI.$PA"
  printf 'versionCode=%s\nversionName=%s\n' "$code" "$name" > version.properties
fi

echo "Building Food Diary $name (versionCode $code)..."
./gradlew -q assembleRelease

mkdir -p releases
out="releases/FoodDiary-$name.apk"
cp app/build/outputs/apk/release/app-release.apk "$out"

if [[ "$bump" != current ]]; then
  git add version.properties
  git commit -q -m "Release $name"
fi
git tag -f -a "v$name" -m "Food Diary $name" >/dev/null

echo
echo "Done: $out"
echo "Next: git push --follow-tags, then send her the APK (WhatsApp as a document, Google Drive, or email)."
