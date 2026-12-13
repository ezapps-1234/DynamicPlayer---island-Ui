#!/bin/bash
# 手作業ビルド: aapt2 -> javac -> d8 -> zipalign -> apksigner（Gradle/AndroidX不使用）
set -e
cd "$(dirname "$0")"
export JAVA_HOME="$PWD/toolchain/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="$PWD/toolchain/sdk"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
OUT="$PWD/build"
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

# リソースコンパイル＆リンク（minSdk26 / targetSdk34）
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml --java "$OUT/gen" \
  --min-sdk-version 26 --target-sdk-version 34 "$OUT/res.zip"

# Javaコンパイル
find src "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" \
  -d "$OUT/classes" @"$OUT/sources.txt" 2>&1

# dex化
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

# classes.dexをAPKへ追加
cd "$OUT/dex" && zip -q "$OUT/unsigned.apk" classes.dex && cd "$OLDPWD"

# zipalign
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

# デバッグ署名（無ければ生成）
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
mkdir -p ~/workspace/your_files
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android \
  --out ~/workspace/your_files/DynamicPlayer-v1.1.apk "$OUT/aligned.apk"
"$BT/apksigner" verify ~/workspace/your_files/DynamicPlayer-v1.1.apk
ls -la ~/workspace/your_files/DynamicPlayer-v1.1.apk
