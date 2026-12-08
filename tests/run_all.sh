#!/bin/bash
# Runs every test that needs no emulator. Works on Linux/macOS and Git Bash on Windows.
# Needs: JDK 17+, Node 18+, Python 3 with openpyxl (pip install openpyxl).
# android.jar (API 34 for compiling, API 26 for the Android 8 check) is downloaded once into tests/.cache.
set -e
cd "$(dirname "$0")/.."
ROOT="$PWD"; C="$ROOT/tests/.cache"; O="$C/build"; mkdir -p "$C"
SEP=":"; case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=";";; esac
for api in 34 26; do
  [ -s "$C/android-$api.jar" ] || curl -fsSL -o "$C/android-$api.jar" "https://raw.githubusercontent.com/Sable/android-platforms/master/android-$api/android.jar"
done
AJ="$C/android-34.jar"
rm -rf "$O" && mkdir -p "$O/stubs" "$O/classes" "$O/test" "$O/exports"
cd rattle-plus
echo "== compile Rattle+ against Android API 34"
javac -nowarn -encoding UTF-8 --release 8 -cp "$AJ" -d "$O/stubs" $(find stubs -name '*.java') 2>&1 | grep -v "warning\|Picked up" || true
javac -Xlint:none -encoding UTF-8 --release 8 -cp "$AJ$SEP$O/stubs" -d "$O/classes" $(find src -name '*.java') 2>&1 | grep -v "Picked up\|^Note:" || true
[ -f "$O/classes/com/rattle/ext/Ext.class" ] || { echo "COMPILE FAILED"; exit 1; }
javac -nowarn -encoding UTF-8 -cp "$O/classes$SEP$AJ" -d "$O/test" test/*.java 2>&1 | grep -v "Picked up" || true
CP="$O/test$SEP$O/classes$SEP$O/stubs$SEP$AJ"
fail=0
echo "== Java unit tests";            java -cp "$CP" Tests 2>&1 | grep -v "Picked up" || fail=1
echo "== CSV/Excel exports";          java -cp "$CP" ExportFiles "$O/exports" 2>&1 | grep -v "Picked up" || true
python3 -W ignore "$ROOT/tests/check_exports.py" "$O/exports" || fail=1
cd "$ROOT"
echo "== Google Sheets script";       node tests/sheets_script.test.js || fail=1
echo "== Phone <-> PC encryption";    RATTLE_TEST_CP="$CP" node tests/web_crypto_compat.test.js || fail=1
echo "== PC web app sync merge";      node tests/web_merge.test.js || fail=1
echo "== Android 8 API guards";       python3 tests/api_level_check.py "$C/android-26.jar" | tail -1 || fail=1
[ $fail = 0 ] && echo "ALL GREEN" || { echo "SOME TESTS FAILED"; exit 1; }
