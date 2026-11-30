#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"
sdk="${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
platform="$sdk/platforms/android-35/android.jar"
tools="$sdk/build-tools/35.0.1"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes" "$work/dex" build

"$tools/aapt2" compile --dir res -o "$work/resources.zip"
mkdir -p "$work/generated"
"$tools/aapt2" link -A assets -0 ogg --manifest AndroidManifest.xml -I "$platform" \
    --java "$work/generated" -o "$work/base.apk" "$work/resources.zip"
javac --release 8 -encoding UTF-8 -classpath "$platform" -d "$work/classes" src/pl/offline/cisza/*.java "$work/generated/pl/offline/cisza/R.java"
jar cf "$work/classes.jar" -C "$work/classes" .
"$tools/d8" --lib "$platform" --min-api 26 --output "$work/dex" "$work/classes.jar"
zip -qj "$work/base.apk" "$work/dex/classes.dex"
"$tools/zipalign" -f 4 "$work/base.apk" build/Cicha-pora-unsigned.apk
