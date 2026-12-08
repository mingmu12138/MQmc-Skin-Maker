#!/usr/bin/env bash
# 打包脚本：aapt2 + javac + d8 + zipalign + apksigner（不依赖 gradle）
set -e

SDK="${SDK:-/home/user/android-sdk}"
JDK="${JDK:-/home/user/jdk17}"
BT="$SDK/build-tools/34.0.0"
JAR="$SDK/platforms/android-34/android.jar"
OUT_NAME="${OUT_NAME:-MCSkin_v1.1.0.apk}"
VCODE="${VCODE:-2}"
VNAME="${VNAME:-1.1.0}"

rm -rf build && mkdir -p build/gen build/classes build/dex

"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$JAR" \
    --manifest AndroidManifest.xml -R build/res.zip \
    --java build/gen --min-sdk-version 24 --target-sdk-version 34 \
    --version-code $VCODE --version-name $VNAME --auto-add-overlay

"$JDK/bin/javac" -encoding UTF-8 --release 8 -classpath "$JAR" \
    -d build/classes src/com/flint/skinmaker/*.java build/gen/com/flint/skinmaker/R.java

"$BT/d8" --lib "$JAR" --min-api 24 --release --output build/dex \
    $(find build/classes -name '*.class' | tr '\n' ' ')

cp build/base.apk build/unsigned.apk
(cd build && zip -q -j unsigned.apk dex/classes.dex)

"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk

if [ ! -f flint.jks ]; then
    "$JDK/bin/keytool" -genkeypair -keystore flint.jks -alias flint \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass flint2026 -keypass flint2026 \
        -dname "CN=Flint, OU=Skin, O=Flint, L=Qingdao, ST=SD, C=CN" >/dev/null 2>&1
fi

"$BT/apksigner" sign --ks flint.jks --ks-pass pass:flint2026 \
    --key-pass pass:flint2026 --out "$OUT_NAME" build/aligned.apk

"$BT/apksigner" verify "$OUT_NAME"
echo "--- 产物 ---"
ls -lh "$OUT_NAME"
