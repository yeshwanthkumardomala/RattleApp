#!/bin/bash
# Cloud (Linux) build of Rattle v2.7 from the v2.6.0 base APK. Used by .github/workflows/build-apk.yml.
# Base APK: rattle-plus/base/Rattle_v2.6.0.apk in the repo, or a download link in $BASE_APK_URL.
set -euo pipefail
cd "$(dirname "$0")/../.."
ROOT="$PWD"; T="$ROOT/.ci"; mkdir -p "$T" "$ROOT/dist"
APKTOOL_VER=2.11.1; SIGNER_VER=1.3.0; API=36; BT=36.0.0

: "${ANDROID_HOME:=${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
SDKM="$(ls "$ANDROID_HOME"/cmdline-tools/*/bin/sdkmanager | head -1)"
[ -f "$ANDROID_HOME/platforms/android-$API/android.jar" ] && [ -x "$ANDROID_HOME/build-tools/$BT/d8" ] || yes | "$SDKM" "platforms;android-$API" "build-tools;$BT" >/dev/null
AJ="$ANDROID_HOME/platforms/android-$API/android.jar"; D8="$ANDROID_HOME/build-tools/$BT/d8"

echo "== tools"
[ -s "$T/apktool.jar" ] || curl -fsSL -o "$T/apktool.jar" "https://github.com/iBotPeaches/Apktool/releases/download/v$APKTOOL_VER/apktool_$APKTOOL_VER.jar"
[ -s "$T/signer.jar" ]  || curl -fsSL -o "$T/signer.jar"  "https://github.com/patrickfav/uber-apk-signer/releases/download/v$SIGNER_VER/uber-apk-signer-$SIGNER_VER.jar"

echo "== base APK"
BASE="$ROOT/rattle-plus/base/Rattle_v2.6.0.apk"
if [ ! -s "$BASE" ]; then
  [ -n "${BASE_APK_URL:-}" ] || { echo "::error::No base APK. Add rattle-plus/base/Rattle_v2.6.0.apk or set the BASE_APK_URL secret."; exit 1; }
  BASE="$T/Rattle_v2.6.0.apk"; curl -fsSL -o "$BASE" "$BASE_APK_URL"
fi
MD5=$(md5sum "$BASE" | cut -c1-6); echo "base md5 starts $MD5 (audit: bf8351)"
[ "$MD5" = "bf8351" ] || echo "::warning::Base APK md5 differs from the audited v2.6.0 file"

echo "== Rattle+ -> classes.dex"
P="$ROOT/rattle-plus"; O="$P/ext/out"; rm -rf "$O"; mkdir -p "$O/stubs" "$O/classes" "$O/dex"
javac -nowarn -encoding UTF-8 --release 8 -cp "$AJ" -d "$O/stubs" $(find "$P/stubs" -name '*.java')
javac -Xlint:none -encoding UTF-8 --release 8 -cp "$AJ:$O/stubs" -d "$O/classes" $(find "$P/src" -name '*.java')
"$D8" --release --min-api 23 --lib "$AJ" --output "$O/dex" $(find "$O/classes" -name '*.class')
ls -la "$O/dex"

echo "== decode + v2.6.1 fixes"
export RATTLE_JAVA=java RATTLE_APKTOOL="$T/apktool.jar" RATTLE_SIGNER="$T/signer.jar" \
       RATTLE_WORK="$P" RATTLE_BASE="$T/patch_v261" RATTLE_DEX="$O/dex/classes.dex" \
       RATTLE_RES_ADD="$P/res_add" RATTLE_OUT="$ROOT/dist" RATTLE_HOME="$T"
python3 -I "$P/make_base.py" "$BASE"

for flavor in ${FLAVORS:-full play}; do
  echo "== build $flavor"
  python3 -I "$P/integrate.py" "$flavor"
done
cd "$ROOT/dist" && sha256sum *.apk | tee SHA256SUMS.txt
