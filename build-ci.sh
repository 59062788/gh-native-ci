#!/bin/bash
set -e
# 用法: ./build-ci.sh <host> <out.apk>
HOST=${1:-gh.aijwq.com}
OUT=${2:-dist/GH-Native.apk}
BT=$ANDROID_HOME/build-tools/33.0.2
AJ=$ANDROID_HOME/platforms/android-33/android.jar
rm -rf build && mkdir -p build/obj dist
# 把 API 域名注入（正式包 gh，测试包 gh-copy）
sed -i "s#HOST = \"https://[a-z0-9.\-]*\"#HOST = \"https://$HOST\"#" src/com/aijwq/ghnative/Api.java
$BT/aapt2 compile --dir res -o build/res.zip
$BT/aapt2 link -o build/base.apk -I $AJ --manifest AndroidManifest.xml build/res.zip --auto-add-overlay
javac -nowarn -source 1.8 -target 1.8 -classpath $AJ -d build/obj $(find src -name '*.java') 2>&1 | grep -v "warning:" || true
test -f build/obj/com/aijwq/ghnative/MainActivity.class || { echo "javac 失败"; exit 1; }
$BT/d8 --release --min-api 24 --lib $AJ --output build/ $(find build/obj -name '*.class')
cd build && cp base.apk unsigned.apk && zip -q -j unsigned.apk classes.dex && $BT/zipalign -f 4 unsigned.apk aligned.apk
keytool -genkeypair -keystore ci.keystore -alias ci -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass ci123456 -keypass ci123456 -dname "CN=GH CI, O=AIJWQ, C=CN" >/dev/null 2>&1 || true
$BT/apksigner sign --ks ci.keystore --ks-pass pass:ci123456 --key-pass pass:ci123456 --out ../$OUT aligned.apk
ls -l ../$OUT
