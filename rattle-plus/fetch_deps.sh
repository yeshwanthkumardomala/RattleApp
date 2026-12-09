#!/bin/bash
# Downloads the binary dependencies that are not stored in git:
#  - LiteRT 1.4.0 runtime (Apache 2.0) -> rattle-plus/libs/*.jar and ../wake/jni/<abi>/libtensorflowlite_jni.so
#  - openWakeWord v0.5.1 models (CC BY-NC-SA 4.0) -> ../wake/*.tflite
# Run from the rattle-plus folder (copied to work/ext). Then: bash build.sh && python -I ../integrate.py full
set -e
cd "$(dirname "$0")"
W=../wake; mkdir -p libs $W
M=https://dl.google.com/dl/android/maven2/com/google/ai/edge/litert
curl -sfL -o $W/litert.aar "$M/litert/1.4.0/litert-1.4.0.aar"
curl -sfL -o $W/litert-api.aar "$M/litert-api/1.4.0/litert-api-1.4.0.aar"
for m in melspectrogram embedding_model hey_jarvis_v0.1; do
  curl -sfL -o $W/$m.tflite "https://github.com/dscripka/openWakeWord/releases/download/v0.5.1/$m.tflite"
done
python -I - "$W" <<'PY'
import os, sys, zipfile
w = sys.argv[1]
zipfile.ZipFile(os.path.join(w, "litert.aar")).extract("classes.jar", w); os.replace(os.path.join(w, "classes.jar"), "libs/litert.jar")
zipfile.ZipFile(os.path.join(w, "litert-api.aar")).extract("classes.jar", w); os.replace(os.path.join(w, "classes.jar"), "libs/litert-api.jar")
z = zipfile.ZipFile(os.path.join(w, "litert.aar"))
for abi in ("arm64-v8a", "armeabi-v7a", "x86_64", "x86"):
    os.makedirs(os.path.join(w, "jni", abi), exist_ok=True)
    open(os.path.join(w, "jni", abi, "libtensorflowlite_jni.so"), "wb").write(z.read("jni/%s/libtensorflowlite_jni.so" % abi))
print("deps ready")
PY
