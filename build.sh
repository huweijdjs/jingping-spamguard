#!/usr/bin/env bash
# 无 Gradle 手动构建脚本：aapt2 link → javac → d8 → zip → zipalign → apksigner
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_SDK:-/home/user/android-sdk}"
BT="$SDK/build-tools/35.0.0"
PLATFORM="$SDK/platforms/android-35/android.jar"
JDK="${JAVA_HOME:-/home/user/jdk17}"
JAVAC="$JDK/bin/javac"
KEYTOOL="$JDK/bin/keytool"

BUILD="$PROJ/build"
DIST="$PROJ/dist"
rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/dex" "$DIST"

echo "[1/7] aapt2 link ..."
"$BT/aapt2" link -o "$BUILD/app.unsigned.apk" -I "$PLATFORM" \
    --manifest "$PROJ/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 35

echo "[2/7] javac ..."
find "$PROJ/src" -name '*.java' > "$BUILD/sources.txt"
"$JAVAC" -encoding UTF-8 -source 8 -target 8 -Xlint:-options -classpath "$PLATFORM" \
    -d "$BUILD/classes" @"$BUILD/sources.txt"

echo "[3/7] d8 ..."
"$BT/d8" --lib "$PLATFORM" --min-api 26 --output "$BUILD/dex" \
    $(find "$BUILD/classes" -name '*.class')

echo "[4/7] pack classes.dex ..."
( cd "$BUILD/dex" && zip -q -j "$BUILD/app.unsigned.apk" classes.dex )

echo "[5/7] zipalign ..."
"$BT/zipalign" -f -p 4 "$BUILD/app.unsigned.apk" "$BUILD/app.aligned.apk"

echo "[6/7] keystore ..."
KS="$PROJ/debug.keystore"
if [ ! -f "$KS" ]; then
    "$KEYTOOL" -genkeypair -keystore "$KS" -alias jingping \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass android -keypass android \
        -dname "CN=JingPing, O=Local, C=CN" >/dev/null 2>&1
fi

echo "[7/7] apksigner ..."
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
    --out "$DIST/净屏-v1.7.apk" "$BUILD/app.aligned.apk"
"$BT/apksigner" verify --print-certs "$DIST/净屏-v1.7.apk" | head -4
echo "OK -> $DIST/净屏-v1.7.apk"
ls -la "$DIST/净屏-v1.7.apk"
