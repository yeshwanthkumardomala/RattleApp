#!/bin/bash
# Compile Rattle+ (Java 8 source) -> out/dex/classes.dex
set -e
cd "$(dirname "$0")"
R=/c/Users/sarik/Downloads/Rattle
export JAVA_HOME="$R/tools/jdk/jdk-21.0.13.1+2"; export PATH="$JAVA_HOME/bin:$PATH"
AJ="$(cygpath -w $R/tools/android-sdk/platforms/android-36/android.jar)"
BT="$R/tools/android-sdk/build-tools/36.1.0"
LIBS=""; for j in libs/*.jar; do [ -f "$j" ] && LIBS="$LIBS;$(cygpath -w "$PWD/$j")"; done
rm -rf out && mkdir -p out/stubs out/classes out/dex
javac -nowarn -encoding UTF-8 --release 8 -cp "$AJ" -d out/stubs $(find stubs -name '*.java')
javac -Xlint:none -encoding UTF-8 --release 8 -cp "$AJ;$(cygpath -w $PWD/out/stubs)$LIBS" -d out/classes $(find src -name '*.java') > out/javac.log 2>&1 || { grep -v "^warning" out/javac.log; echo "COMPILE FAILED"; exit 1; }
find out/classes -name '*.class' > out/list.txt
cmd //c "$(cygpath -w $BT/d8.bat) --release --min-api 23 --lib $AJ $LIBS_D8 --output $(cygpath -w $PWD/out/dex) $(for j in libs/*.jar; do [ -f "$j" ] && cygpath -w "$PWD/$j"; done | tr '
' ' ') $(cat out/list.txt | xargs -I{} cygpath -w {} | tr '\n' ' ')"
ls -la out/dex
