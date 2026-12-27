#!/bin/bash
# 手工打包（无 Gradle）：aapt2 → javac → d8 → zipalign → apksigner
set -e
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
ANDROID_HOME="${ANDROID_HOME:-$HOME/tools/android-sdk}"
BT=$(ls -d "$ANDROID_HOME"/build-tools/*/ 2>/dev/null | sort -V | tail -1)
BT="${BT%/}"
AJAR="$ANDROID_HOME/platforms/android-34/android.jar"
rm -rf build && mkdir -p build/classes build/dex
"$BT/aapt2" compile --dir res -o build/compiled.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$AJAR" \
  --manifest AndroidManifest.xml -A assets build/compiled.zip
"$JAVA_HOME/bin/javac" --release 11 -encoding UTF-8 -cp "$AJAR" -d build/classes \
  src/com/snowtoggle/app/MainActivity.java
"$BT/d8" --lib "$AJAR" --output build/dex build/classes/com/snowtoggle/app/*.class
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
if [ ! -f debug.keystore ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore debug.keystore -storepass android \
    -keypass android -alias debug -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Snow Toggle,O=Qinghe,C=CN" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android \
  --key-pass pass:android --out snow-toggle.apk build/aligned.apk
"$BT/apksigner" verify snow-toggle.apk && echo SIGN-OK
ls -lh snow-toggle.apk
