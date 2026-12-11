#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Set ANDROID_HOME to Android SDK}"
TOOLS="$ANDROID_HOME/build-tools/35.0.0"
JAR="$ANDROID_HOME/platforms/android-35/android.jar"
export LC_ALL=C TZ=UTC
BUILD=build
# Only build-generated paths are cleaned; user data, source, and release/signing files are untouched.
rm -rf "$BUILD/generated" "$BUILD/classes" "$BUILD/dex"
mkdir -p "$BUILD/generated" "$BUILD/classes" "$BUILD/dex"
"$TOOLS/aapt2" compile --dir app/src/main/res -o "$BUILD/resources.zip"
"$TOOLS/aapt2" link -o "$BUILD/base.apk" -I "$JAR" --manifest app/src/main/AndroidManifest.xml --java "$BUILD/generated" --min-sdk-version 26 --target-sdk-version 35 --version-code 25 --version-name 0.11.14-compact-home-lab "$BUILD/resources.zip"
mapfile -d '' sources < <(find app/src/main/java "$BUILD/generated" -name '*.java' -print0 | sort -z)
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -classpath "$JAR" -d "$BUILD/classes" "${sources[@]}"
java -m jdk.jartool/sun.tools.jar.Main --create --date=2020-01-01T00:00:00Z --file "$BUILD/classes.jar" -C "$BUILD/classes" .
"$TOOLS/d8" --lib "$JAR" --min-api 26 --output "$BUILD/dex" "$BUILD/classes.jar"
cp "$BUILD/base.apk" "$BUILD/un-aligned.apk"
# Canonical ZIP entry time and no host-specific extra fields.
touch -t 202001010000.00 "$BUILD/dex/classes.dex"
(cd "$BUILD/dex" && zip -X -q ../un-aligned.apk classes.dex)
"$TOOLS/zipalign" -f 4 "$BUILD/un-aligned.apk" "$BUILD/SafeBridge-unsigned.apk"
