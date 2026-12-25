#!/usr/bin/env bash
# Builds the patch bundle, patches a Gboard XAPK with it and installs the result over ADB.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEV_PKG="${DEV_PKG:-dev.coloros17.gboard.dev}"
DEV_NAME="${DEV_NAME:-Gboard ColorOS17}"
BASE_XAPK="$ROOT/tools/base/gboard-18.8.3.xapk"
MORPHE_JAR="$ROOT/tools/morphe-desktop.jar"
KEYSTORE="$ROOT/tools/dev.keystore"
OUT_APK="$ROOT/build/gboard-coloros17.apk"

mkdir -p "$ROOT/build"

echo "==> [1/3] Building the patch bundle (.mpp)..."
(cd "$ROOT" && ./gradlew :patches:buildAndroid)

OUR_MPP="$(ls -t "$ROOT"/patches/build/libs/*.mpp | head -n 1)"
echo "    Built: $OUR_MPP"

echo "==> [2/3] Patching Gboard..."
java -jar "$MORPHE_JAR" patch \
  -p "$OUR_MPP" \
    -e "ColorOS 17 UI + Rambler" \
      -O "package_name=$DEV_PKG" \
      -O "app_display_name=$DEV_NAME" \
  --keystore "$KEYSTORE" \
  --keystore-password coloros17dev \
  --keystore-entry-alias coloros17 \
  --keystore-entry-password coloros17dev \
  --out "$OUT_APK" \
  "$BASE_XAPK"

echo "==> [3/3] Installing to connected device via ADB..."
adb install -r "$OUT_APK"
echo "==> Done! Installed $OUT_APK ($DEV_PKG)"
