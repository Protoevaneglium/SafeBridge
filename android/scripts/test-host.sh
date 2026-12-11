#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Set ANDROID_HOME to Android SDK}"
JAR="$ANDROID_HOME/platforms/android-35/android.jar"
if [ ! -d build/classes ]; then bash scripts/build.sh; fi
mkdir -p build/host-tests
java -m jdk.compiler/com.sun.tools.javac.Main -classpath "build/classes:$JAR" -d build/host-tests tests/*.java
python3 scripts/checks.py
python3 tests/PreparedReplacementSourceCheck.py
python3 tests/PrivacyHandoffSourceCheck.py
python3 tests/ActionFirstSourceCheck.py
for f in tests/*Test.java; do
 name=$(basename "$f" .java)
 package=$(sed -n 's/^package \([^;]*\);.*/\1/p' "$f")
 java -cp "build/classes:build/host-tests:$JAR" "${package:+$package.}$name"
done
