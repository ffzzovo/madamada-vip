#!/usr/bin/env bash
# 编译 → dex → 链接 → 组装对齐 APK → 签名
#
# 依赖环境变量：
#   BT          Android build-tools 目录（需含 d8、apksigner、lib/apksigner.jar）
#   ANDROID_JAR platforms/android-XX/android.jar
#   XP_API      Xposed API 82 的 jar（de/robv/android/xposed/...）
# 可选：
#   AAPT2       默认 PATH 里的 aapt2
#   KEYSTORE    签名库，默认首次运行自动生成 debug.keystore
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
MOD="$ROOT/module"
OUT="$ROOT/.build"
DIST="$ROOT/dist"

: "${BT:?需要设置 BT 指向 build-tools}"
: "${ANDROID_JAR:?需要设置 ANDROID_JAR}"
: "${XP_API:?需要设置 XP_API}"
AAPT2="${AAPT2:-aapt2}"
VER="$(grep -oP 'android:versionName="\K[^"]+' "$MOD/AndroidManifest.xml")"

rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/flat" "$OUT/stage" "$DIST"

echo "== javac =="
javac -source 8 -target 8 -nowarn \
      -cp "$XP_API:$ANDROID_JAR" \
      -d "$OUT/classes" \
      $(find "$MOD/src" -name '*.java')

echo "== d8 =="
"$BT/d8" --min-api 26 --lib "$ANDROID_JAR" --output "$OUT/dex" \
      $(find "$OUT/classes" -name '*.class')

echo "== aapt2 link =="
"$AAPT2" compile --dir "$MOD/res" -o "$OUT/flat"
"$AAPT2" link -o "$OUT/base.apk" \
      -I "$ANDROID_JAR" \
      --manifest "$MOD/AndroidManifest.xml" \
      --min-sdk-version 26 --target-sdk-version 34 \
      "$OUT"/flat/*.flat

echo "== stage =="
( cd "$OUT/stage" && unzip -o -q ../base.apk )
cp "$OUT/dex/classes.dex" "$OUT/stage/classes.dex"
mkdir -p "$OUT/stage/assets"
cp "$MOD/assets/xposed_init" "$OUT/stage/assets/xposed_init"

echo "== package (resources.arsc stored + 4-byte aligned) =="
python3 "$ROOT/scripts/package_apk.py" "$OUT/stage" "$OUT/unsigned.apk"

echo "== sign =="
KS="${KEYSTORE:-$ROOT/debug.keystore}"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -alias module -keyalg RSA -keysize 2048 \
          -validity 10000 -storepass android -keypass android \
          -dname "CN=EntitlementRedirect" >/dev/null 2>&1
fi
java -jar "$BT/lib/apksigner.jar" sign \
     --ks "$KS" --ks-pass pass:android --key-pass pass:android --ks-key-alias module \
     --min-sdk-version 26 \
     --out "$DIST/entitlement-redirect-$VER.apk" "$OUT/unsigned.apk"

java -jar "$BT/lib/apksigner.jar" verify --verbose "$DIST/entitlement-redirect-$VER.apk" | head -5
ls -l "$DIST"
