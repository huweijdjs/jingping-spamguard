#!/usr/bin/env bash
# 无 Gradle 手动构建脚本：aapt2 compile/link → javac → d8 → zip → zipalign → apksigner
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_SDK:-${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/home/user/android-sdk}}}"
BT="$SDK/build-tools/35.0.0"
PLATFORM="$SDK/platforms/android-35/android.jar"
JDK="${JAVA_HOME:-/home/user/jdk17}"
JAVAC="$JDK/bin/javac"
KEYTOOL="$JDK/bin/keytool"

BUILD="$PROJ/build"
DIST="$PROJ/dist"
rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/dex" "$DIST"

echo "[1/8] aapt2 compile res ..."
"$BT/aapt2" compile --dir "$PROJ/res" -o "$BUILD/res.zip"

echo "[2/8] aapt2 link ..."
"$BT/aapt2" link -o "$BUILD/app.unsigned.apk" -I "$PLATFORM" \
    --manifest "$PROJ/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 35 \
    "$BUILD/res.zip"

echo "[3/8] javac ..."
find "$PROJ/src" -name '*.java' > "$BUILD/sources.txt"
"$JAVAC" -encoding UTF-8 -source 8 -target 8 -Xlint:-options -classpath "$PLATFORM" \
    -d "$BUILD/classes" @"$BUILD/sources.txt"

echo "[4/8] d8 ..."
"$BT/d8" --lib "$PLATFORM" --min-api 26 --output "$BUILD/dex" \
    $(find "$BUILD/classes" -name '*.class')

echo "[5/8] pack classes.dex ..."
( cd "$BUILD/dex" && zip -q -j "$BUILD/app.unsigned.apk" classes.dex )

echo "[6/8] zipalign ..."
"$BT/zipalign" -f -p 4 "$BUILD/app.unsigned.apk" "$BUILD/app.aligned.apk"

echo "[7/8] keystore ..."
KS="$PROJ/debug.keystore"
if [ ! -f "$KS" ] && [ -n "${KEYSTORE_B64:-}" ]; then
    # 可选：CI 环境用仓库 Secret（KEYSTORE_B64 = base64 -w0 debug.keystore）还原同一签名密钥
    printf '%s' "$KEYSTORE_B64" | base64 -d > "$KS" || rm -f "$KS"
fi
if [ ! -f "$KS" ] && [ -f "$PROJ/signing/debug.keystore.b64" ]; then
    # 仓库内置的调试签名密钥（与本地 v1.1–v1.8 同一证书），保证 CI 产出的 APK 可直接覆盖安装
    base64 -d "$PROJ/signing/debug.keystore.b64" > "$KS"
fi
if [ ! -f "$KS" ]; then
    "$KEYTOOL" -genkeypair -keystore "$KS" -alias jingping \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass android -keypass android \
        -dname "CN=JingPing, O=Local, C=CN" >/dev/null 2>&1
fi

echo "[8/8] apksigner ..."
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
    --out "$DIST/净屏-v1.8.apk" "$BUILD/app.aligned.apk"
"$BT/apksigner" verify --print-certs "$DIST/净屏-v1.8.apk" | head -4
echo "OK -> $DIST/净屏-v1.8.apk"
ls -la "$DIST/净屏-v1.8.apk"
