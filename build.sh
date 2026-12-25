#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
BT=${BT:-../android-15}
J=${J:-../android-35/android.jar}
mkdir -p out/{classes,dex,dependencies} lib
(
    cd out/dependencies
    for part in api provider aidl shared; do
        if [ ! -f "$part.aar" ]; then
            curl -fsSL --retry 2 "https://repo.maven.apache.org/maven2/dev/rikka/shizuku/$part/13.1.5/$part-13.1.5.aar" -o "$part.aar.tmp"
            mv "$part.aar.tmp" "$part.aar"
        fi
    done
    sha256sum -c ../../shizuku.sha256
    for part in api provider aidl shared; do
        unzip -p "$part.aar" classes.jar > "../../lib/$part.jar"
    done
)
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -I "$J" --manifest AndroidManifest.xml -o out/base.apk out/res.zip
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -bootclasspath "$J:$BT/core-lambda-stubs.jar" -cp 'lib/api.jar:lib/aidl.jar:lib/provider.jar:lib/shared.jar' -d out/classes src/dev/seventeen/wheel/*.java
(cd out/classes && zip -qr ../app.jar .)
"$BT/d8" --min-api 26 --lib "$J" --output out/dex out/app.jar lib/*.jar
(cd out/dex && zip -q ../base.apk classes.dex)
"$BT/zipalign" -f -P 16 4 out/base.apk out/aligned.apk
if [[ "${UNSIGNED_ONLY:-0}" == 1 ]]; then exit 0; fi
if [ ! -f signing.jks ]; then keytool -genkeypair -keystore signing.jks -storepass android -keypass android -alias wheel -keyalg RSA -keysize 3072 -validity 9000 -dname "CN=Wheel Local Test"; fi
"$BT/apksigner" sign --ks signing.jks --ks-pass pass:android --out out/Wheel-0.1.apk out/aligned.apk
"$BT/apksigner" verify --verbose out/Wheel-0.1.apk
