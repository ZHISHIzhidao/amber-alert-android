#!/usr/bin/env bash
# 安珀警报 Android 构建脚本（不依赖 Gradle / AndroidX，只使用 Android SDK build-tools + JDK）
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/home/user/android-sdk}}"
if [ -n "${BUILD_TOOLS:-}" ]; then
  BT="$BUILD_TOOLS"
elif [ -d "$SDK/build-tools/34.0.0" ]; then
  BT="$SDK/build-tools/34.0.0"
else
  BT="$(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V | tail -1)"
fi
if [ -n "${PLATFORM:-}" ]; then
  :
elif [ -f "$SDK/platforms/android-34/android.jar" ]; then
  PLATFORM="$SDK/platforms/android-34/android.jar"
else
  PLATFORM="$(ls "$SDK"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -1)"
fi
OUT="$ROOT/build"
APP="$ROOT/app/src/main"

VERSION_CODE=3
VERSION_NAME=1.2.0

echo "==> 清理 build 目录"
rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

if [ ! -f "$APP/res/raw/amber_alert.ogg" ] && [ ! -f "$APP/res/raw/amber_alert.wav" ]; then
  echo "==> 生成自带安珀警报音"
  python3 "$ROOT/tools/gen_alert_sound.py" "$APP/res/raw/amber_alert.wav"
fi

echo "==> aapt2 compile"
"$BT/aapt2" compile --dir "$APP/res" -o "$OUT/res.zip"

echo "==> aapt2 link"
"$BT/aapt2" link \
  -o "$OUT/base.apk" \
  -I "$PLATFORM" \
  --manifest "$APP/AndroidManifest.xml" \
  -R "$OUT/res.zip" \
  --java "$OUT/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 34 \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION_NAME" \
  --auto-add-overlay

echo "==> 编译 Java"
find "$APP/java" "$OUT/gen" -name "*.java" > "$OUT/sources.txt"
if command -v javac >/dev/null 2>&1; then
  # 以 JDK 8 标准库 API 为编译目标（--release 8），android.jar 仅作为 classpath
  javac -encoding UTF-8 --release 8 -Xlint:-options \
    -classpath "$PLATFORM" \
    -d "$OUT/classes" @"$OUT/sources.txt"
else
  # 没有 JDK 时退回 Eclipse 编译器 ECJ（仅需 JRE，可放任意位置，用 ECJ_JAR 指定）
  ECJ_JAR="${ECJ_JAR:-/home/user/tools/ecj.jar}"
  java -jar "$ECJ_JAR" --release 8 -nowarn -proc:none -encoding UTF-8 \
    -classpath "$PLATFORM" \
    -d "$OUT/classes" @"$OUT/sources.txt"
fi

echo "==> d8 (dex)"
find "$OUT/classes" -name "*.class" > "$OUT/classes.txt"
"$BT/d8" --release --lib "$PLATFORM" --min-api 26 \
  --output "$OUT/dex" @"$OUT/classes.txt"

echo "==> 打包 classes.dex"
(cd "$OUT/dex" && zip -q -u "$OUT/base.apk" classes.dex)

echo "==> zipalign"
"$BT/zipalign" -f -p 4 "$OUT/base.apk" "$OUT/aligned.apk"

KS="$ROOT/keystore/amber-release.jks"
if [ ! -f "$KS" ] && [ -f "$KS.base64" ]; then
  echo "==> 从 Base64 还原签名密钥"
  base64 -d "$KS.base64" > "$KS" 2>/dev/null || base64 --decode "$KS.base64" > "$KS"
fi
if [ ! -f "$KS" ]; then
  echo "==> 生成签名密钥"
  keytool -genkeypair -v -keystore "$KS" -alias amber -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass amberalert2026 -keypass amberalert2026 \
    -dname "CN=AmberAlert CN, OU=Personal, O=Personal, L=Xingtai, ST=Hebei, C=CN" >/dev/null
fi

OUTPUT="$ROOT/AmberAlert-v${VERSION_NAME}.apk"
echo "==> apksigner sign"
"$BT/apksigner" sign --ks "$KS" --ks-key-alias amber \
  --ks-pass pass:amberalert2026 --key-pass pass:amberalert2026 \
  --v4-signing-enabled false \
  --out "$OUTPUT" "$OUT/aligned.apk"

echo "==> 校验"
"$BT/apksigner" verify --print-certs "$OUTPUT" | head -5
"$BT/zipalign" -c 4 "$OUTPUT"
ls -lh "$OUTPUT"
echo "构建完成: $OUTPUT"
