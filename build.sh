#!/usr/bin/env bash
# Builds and signs the app without Gradle.
#
#   ./build.sh          app.apk  (sideload)
#   ./build.sh bundle   app.apk and app.aab  (Google Play)
#
# Needs: a JDK 11 or later, Android SDK build-tools and one SDK platform.
# Configuration (environment, or a local.env file next to this script; local.env wins):
#   ANDROID_HOME   Android SDK directory (required)
#   JAVA_HOME      JDK directory (optional if javac is on PATH)
#   KEYSTORE       signing keystore (default: ~/.android/hide-keyboard.jks, made on first build)
#   KS_PASS        keystore password (default: android; use your own for a key that you share)
#   KS_ALIAS       key alias in the keystore (default: hidekb)
#   APP_ID         application id, if it must differ from the manifest package
#   BUNDLETOOL     path to bundletool-all.jar (only for "bundle")
set -euo pipefail
cd "$(dirname "$0")"
if [ -f local.env ]; then
    # shellcheck disable=SC1091
    . ./local.env
fi

MODE=${1:-apk}
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
if [ -n "${JAVA_HOME:-}" ]; then
    export PATH="$JAVA_HOME/bin:$PATH"
fi
BT=$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)
BT=${BT%/}
JAR=$(ls "$ANDROID_HOME"/platforms/*/android.jar | sort -V | tail -1)
KS=${KEYSTORE:-$HOME/.android/hide-keyboard.jks}
export KS_PASS=${KS_PASS:-android}
KS_ALIAS=${KS_ALIAS:-hidekb}
for f in "$BT/aapt" "$BT/aapt2" "$BT/d8" "$BT/zipalign" "$BT/apksigner" "$JAR"; do
    [ -e "$f" ] || { echo "missing: $f" >&2; exit 1; }
done
command -v javac >/dev/null || { echo "missing: javac (set JAVA_HOME)" >&2; exit 1; }

LINK_ARGS=(-I "$JAR" --manifest AndroidManifest.xml)
if [ -n "${APP_ID:-}" ]; then
    LINK_ARGS+=(--rename-manifest-package "$APP_ID")
fi

rm -rf build && mkdir -p build/classes build/dex

"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk "${LINK_ARGS[@]}" --java build/gen build/res.zip

find src build/gen -name '*.java' -print0 | xargs -0 javac --release 11 -classpath "$JAR" -d build/classes
find build/classes -name '*.class' -print0 | xargs -0 "$BT/d8" --release --min-api 30 --lib "$JAR" --output build/dex
(cd build/dex && "$BT/aapt" add ../unsigned.apk classes.dex >/dev/null)

"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk

if [ ! -f "$KS" ]; then
    mkdir -p "$(dirname "$KS")"
    keytool -genkeypair -keystore "$KS" -storepass "$KS_PASS" -keypass "$KS_PASS" \
        -alias "$KS_ALIAS" -keyalg RSA -keysize 3072 -validity 36500 \
        -dname "CN=Hide Keyboard"
fi
chmod 600 "$KS" 2>/dev/null || true
"$BT/apksigner" sign --ks "$KS" --ks-pass env:KS_PASS --v4-signing-enabled false --ks-key-alias "$KS_ALIAS" \
    --out app.apk build/aligned.apk
"$BT/apksigner" verify --print-certs app.apk
echo "Built $(pwd)/app.apk"

if [ "$MODE" = bundle ]; then
    : "${BUNDLETOOL:?Set BUNDLETOOL to the path of bundletool-all.jar}"
    # A bundle module holds the same content as the APK, with resources in protobuf form.
    "$BT/aapt2" link --proto-format -o build/proto.apk "${LINK_ARGS[@]}" build/res.zip
    mkdir -p build/module/manifest build/module/dex
    (cd build/module && jar xf ../proto.apk && mv AndroidManifest.xml manifest/)
    cp build/dex/classes.dex build/module/dex/
    (cd build/module && jar cMf ../base.zip .)
    rm -f build/unsigned.aab
    java -jar "$BUNDLETOOL" build-bundle --modules=build/base.zip --output=build/unsigned.aab
    cp build/unsigned.aab app.aab
    jarsigner -keystore "$KS" -storepass:env KS_PASS -sigalg SHA256withRSA -digestalg SHA-256 \
        app.aab "$KS_ALIAS" >/dev/null
    # jarsigner exits 0 for an unsigned file, so read its answer.
    jarsigner -verify app.aab | grep -q "jar verified" || { echo "app.aab: signature check failed" >&2; exit 1; }
    java -jar "$BUNDLETOOL" validate --bundle=app.aab >/dev/null
    echo "Built $(pwd)/app.aab"
fi
