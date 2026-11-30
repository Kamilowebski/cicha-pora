#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"
sdk="${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
platform="$sdk/platforms/android-35/android.jar"
tools="$sdk/build-tools/35.0.1"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/classes" "$work/dex" build

javac --release 8 -encoding UTF-8 -classpath "$platform" -d "$work/classes" src/pl/offline/cisza/*.java
jar cf "$work/classes.jar" -C "$work/classes" .
"$tools/d8" --lib "$platform" --min-api 26 --output "$work/dex" "$work/classes.jar"
"$tools/aapt2" link -A assets -0 ogg --manifest AndroidManifest.xml -I "$platform" -o "$work/base.apk"
zip -qj "$work/base.apk" "$work/dex/classes.dex"
"$tools/zipalign" -f 4 "$work/base.apk" build/Cicha-pora-unsigned.apk
