#!/usr/bin/env bash
# Сборка «Финансы»: aapt2 -> javac -> d8 -> zip -> zipalign -> apksigner
set -euo pipefail

PROJ="$(cd "$(dirname "$0")" && pwd)"
BT="$PREFIX/extensions/android-buildtools"
LIB="$BT/lib"
ANDROID_JAR="$HOME/android.jar"
OUT="$PROJ/build"
DEX_OUT="$PROJ/build/dex"

rm -rf "$OUT"
mkdir -p "$OUT/flat" "$OUT/gen" "$OUT/classes" "$DEX_OUT"

echo "[1/6] aapt2 compile"
LD_LIBRARY_PATH="$LIB" "$BT/bin/aapt2" compile \
    --dir "$PROJ/res" -o "$OUT/flat/res.zip"

echo "[2/6] aapt2 link"
LD_LIBRARY_PATH="$LIB" "$BT/bin/aapt2" link \
    -o "$OUT/base.apk" \
    -I /system/framework/framework-res.apk \
    --manifest "$PROJ/AndroidManifest.xml" \
    --java "$OUT/gen" \
    --min-sdk-version 26 --target-sdk-version 34 \
    "$OUT/flat/res.zip"

echo "[3/6] javac"
# -bootclasspath заменяем на -classpath: в android.jar нет LambdaMetafactory,
# а JDK-платформа даёт его для десугаринга лямбд (d8 сам десугарит).
if ! javac -nowarn -source 8 -target 8 -encoding UTF-8 \
        -classpath "$ANDROID_JAR" \
        -d "$OUT/classes" \
        $(find "$PROJ/src" "$OUT/gen" -name '*.java') 2> "$OUT/javac.log"; then
    grep -v 'bootstrap class path' "$OUT/javac.log" || true
    echo "javac FAILED"
    exit 1
fi
grep -v -e 'bootstrap class path' -e '^Note:' "$OUT/javac.log" || true

echo "[4/6] d8"
java -cp "$BT/share/java/d8.jar" com.android.tools.r8.D8 \
    --release --min-api 26 --lib "$ANDROID_JAR" \
    --output "$DEX_OUT" \
    $(find "$OUT/classes" -name '*.class')

echo "[5/6] package"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
# zip в toybox нет — добавляем classes.dex через aapt (тот же zip-формат)
(cd "$DEX_OUT" && LD_LIBRARY_PATH="$LIB" "$BT/bin/aapt" add "$OUT/unsigned.apk" classes.dex)

LD_LIBRARY_PATH="$LIB" "$BT/bin/zipalign" -f 4 \
    "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "[6/6] sign"
# apksigner — java -jar напрямую: его шелл-обёртка требует libreadline из $BT/lib
java -jar "$BT/share/java/apksigner.jar" sign \
    --ks "$PROJ/ks.jks" --ks-pass pass:pass123 --key-pass pass:pass123 \
    --ks-key-alias k \
    --out "$PROJ/Finance.apk" "$OUT/aligned.apk"

java -jar "$BT/share/java/apksigner.jar" verify "$PROJ/Finance.apk"

echo
echo "OK -> $PROJ/Finance.apk"
ls -lh "$PROJ/Finance.apk"
