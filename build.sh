#!/usr/bin/env bash
# Build the standalone AlbumQrLogin LSPosed module (libxposed api 102).
#
# No Gradle/Android Studio: javac + d8 + aapt2 + apksigner, same manual
# route, no Gradle.
#
# Required environment (defaults shown):
#   JAVA_HOME=$HOME/tools/jdk17
#   ANDROID_HOME=$HOME/Android/Sdk   (platform android-35, build-tools 34.0.0)
#   LIBXPOSED_DIR=$HOME/tools/libxposed   (api-classes.jar, api 102)
#
# Output: AlbumQrLogin-v<version>.apk in the project root, signed with
# the release keystore given by KEYSTORE / KEYSTORE_PASS_FILE below.
# Builds from 1.1.0 on use the release signature and cannot install
# over the debug-signed 1.0.0/1.0.1 - uninstall the old build first.
set -euo pipefail

PROJ="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk17}"
ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
LIBXPOSED_DIR="${LIBXPOSED_DIR:-$HOME/tools/libxposed}"
BUILD_TOOLS="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_HOME/platforms/android-35/android.jar"
OUT="$PROJ/build"
RELEASE_KEYSTORE="${KEYSTORE:-}"
RELEASE_PASS_FILE="${KEYSTORE_PASS_FILE:-}"

VERSION="$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$PROJ/AndroidManifest.xml")"

export PATH="$JAVA_HOME/bin:$PATH"
for f in "$ANDROID_JAR" "$BUILD_TOOLS/aapt2" "$BUILD_TOOLS/d8" "$LIBXPOSED_DIR/api-classes.jar"; do
    [ -e "$f" ] || { echo "missing: $f" >&2; exit 1; }
done

rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex"

echo "== 1. Compile + link resources (generates R.java) =="
"$BUILD_TOOLS/aapt2" compile --dir "$PROJ/res" -o "$OUT/compiled-res.zip"
mkdir -p "$OUT/r"
"$BUILD_TOOLS/aapt2" link -o "$OUT/base.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$PROJ/AndroidManifest.xml" \
    --min-sdk-version 26 --target-sdk-version 34 \
    --java "$OUT/r" \
    "$OUT/compiled-res.zip"

echo "== 2. Compile Java (libxposed api = compileOnly) =="
{ find "$PROJ/src" -name '*.java'; find "$OUT/r" -name '*.java'; } > "$OUT/sources.txt"
javac -encoding UTF-8 --release 11 -Xlint:-options \
    -classpath "$ANDROID_JAR:$LIBXPOSED_DIR/api-classes.jar" \
    -d "$OUT/classes" \
    @"$OUT/sources.txt"

echo "== 3. Dex =="
(cd "$OUT/classes" && jar cf "$OUT/app-classes.jar" .)
"$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --min-api 26 \
    --output "$OUT/dex" \
    "$OUT/app-classes.jar"

echo "== 4. Assemble APK: dex + META-INF/xposed metadata =="
python3 - "$OUT/base.apk" "$OUT/unsigned.apk" "$OUT/dex/classes.dex" "$PROJ/META-INF/xposed" << 'PY'
import sys, zipfile, pathlib
base, out, dex, meta = sys.argv[1:5]
with zipfile.ZipFile(base) as zin, zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as zout:
    for item in zin.infolist():
        zout.writestr(item, zin.read(item.filename))
    zout.write(dex, 'classes.dex')
    for p in sorted(pathlib.Path(meta).iterdir()):
        zout.write(p, f'META-INF/xposed/{p.name}')
PY

echo "== 5. Zipalign + sign with the release key =="
"$BUILD_TOOLS/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
[ -f "$RELEASE_KEYSTORE" ] || { echo "set KEYSTORE to your release keystore path" >&2; exit 1; }
[ -f "$RELEASE_PASS_FILE" ] || { echo "set KEYSTORE_PASS_FILE to a file containing the keystore password" >&2; exit 1; }
RELEASE_PASS="$(tr -d '\r\n' < "$RELEASE_PASS_FILE")"
"$BUILD_TOOLS/apksigner" sign --ks "$RELEASE_KEYSTORE" \
    --ks-pass "pass:$RELEASE_PASS" --key-pass "pass:$RELEASE_PASS" \
    --ks-key-alias pddlg \
    --out "$PROJ/AlbumQrLogin-v$VERSION.apk" "$OUT/aligned.apk"
unset RELEASE_PASS
"$BUILD_TOOLS/apksigner" verify --verbose "$PROJ/AlbumQrLogin-v$VERSION.apk"
ls -lh "$PROJ/AlbumQrLogin-v$VERSION.apk"
echo "Built: $PROJ/AlbumQrLogin-v$VERSION.apk"
