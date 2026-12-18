#!/bin/bash
# World FM 构建脚本（开源版）
# 依赖：JDK 11+、Android SDK Build-Tools、LuaJ 3.0.1 jar（放在 libs/）
# 签名密钥库与口令通过环境变量传入，不要写进脚本：
#   APK_KEYSTORE / APK_KEYSTORE_PASS / APK_KEY_ALIAS / APK_KEY_PASS
set -e

: "${JAVA_HOME:?请设置 JAVA_HOME}"
: "${ANDROID_JAR:?请设置 ANDROID_JAR 指向 android.jar}"
: "${BUILD_TOOLS_DIR:?请设置 BUILD_TOOLS_DIR}"

PROJ="$(cd "$(dirname "$0")" && pwd)"
APP="$PROJ/app"
OUT="$PROJ/build"
LUAJ="$PROJ/libs/luaj-jse-3.0.1.jar"
NAME="WorldFM.apk"

rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex" "$APP/assets"

echo "[0/7] 同步 Lua"
cp "$APP/src/lua/main.lua" "$APP/assets/game.lua"

echo "[1/7] 编译资源"
"$BUILD_TOOLS_DIR/aapt2" compile --dir "$APP/res" -o "$OUT/res.zip"

echo "[2/7] 链接清单"
"$BUILD_TOOLS_DIR/aapt2" link \
  -o "$OUT/base.apk" -I "$ANDROID_JAR" \
  --manifest "$APP/AndroidManifest.xml" \
  -R "$OUT/res.zip" --auto-add-overlay --java "$OUT/gen" \
  --min-sdk-version 21 --target-sdk-version 34 -A "$APP/assets"

echo "[3/7] 编译 Java"
find "$APP/src" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
"$JAVA_HOME/bin/javac" --release 11 -encoding UTF-8 -nowarn \
  -classpath "$ANDROID_JAR:$LUAJ" -d "$OUT/classes" @"$OUT/sources.txt"

echo "[4/7] 转 dex（含 LuaJ）"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$BUILD_TOOLS_DIR/d8" --release --min-api 21 --lib "$ANDROID_JAR" \
  --output "$OUT/dex" @"$OUT/classes.txt" "$LUAJ"

echo "[5/7] 打包"
( cd "$OUT/dex" && zip -q -X "$OUT/base.apk" classes.dex )
"$BUILD_TOOLS_DIR/zipalign" -f -p 4 "$OUT/base.apk" "$OUT/aligned.apk"

echo "[6/7] 签名（使用你自己的密钥库）"
"$BUILD_TOOLS_DIR/apksigner" sign \
  --ks "$APK_KEYSTORE" --ks-pass "pass:$APK_KEYSTORE_PASS" \
  --key-pass "pass:$APK_KEY_PASS" --ks-key-alias "$APK_KEY_ALIAS" \
  --out "$PROJ/$NAME" "$OUT/aligned.apk"

echo "[7/7] 完成：$PROJ/$NAME"
