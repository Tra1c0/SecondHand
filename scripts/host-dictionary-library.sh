#!/bin/bash
# Builds the keyboard's native suggestion engine for the computer this runs on, so that unit tests can use the real engine
# with the shipped dictionaries (tests in app/src/test/java/helium314/keyboard/engine, RealEngine.kt). Not part of the app.
#
#   scripts/host-dictionary-library.sh <folder>      -> <folder>/libjni_latinime.so
#   ./gradlew :app:testDebugUnitTest -PhostDictionaryLibrary=<folder>/libjni_latinime.so --tests helium314.keyboard.engine.EngineExamplesTest
#
# Needs clang++ (or g++, CXX=g++) and a JDK (JAVA_HOME) for jni.h; takes about a minute.
set -euo pipefail
[ $# -eq 1 ] || { sed -n '2,8p' "$0"; exit 2; }
mkdir -p "$1/obj" "$1/include/android"
OUT=$(cd "$1" && pwd)
CXX=${CXX:-$(command -v clang++ || command -v g++)}
JNI="$JAVA_HOME/include"
cd "$(dirname "$0")/../app/src/main/jni"
# the only Android header the engine includes
cat > "$OUT/include/android/log.h" <<'H'
#pragma once
#include <cstdio>
#define ANDROID_LOG_ERROR 6
#define ANDROID_LOG_DEBUG 3
#define __android_log_print(prio, tag, fmt, ...) ((void)0)
H
SOURCES=$(make -s -f - <<'M'
LATIN_IME_CORE_SRC_FILES :=
include NativeFileList.mk
all:
	@echo $(LATIN_IME_JNI_SRC_FILES) $(addprefix src/,$(LATIN_IME_CORE_SRC_FILES))
M
)
export CXX OUT JNI
echo "$SOURCES" | tr ' ' '\n' | grep . | xargs -P"$(nproc)" -I{} bash -c \
    '"$CXX" -std=c++17 -O2 -fPIC -w -I"$OUT/include" -I. -Isrc -I"$JNI" -I"$JNI/linux" -c "{}" -o "$OUT/obj/$(echo "{}" | tr / _).o"'
"$CXX" -shared -o "$OUT/libjni_latinime.so" "$OUT"/obj/*.o
echo "$OUT/libjni_latinime.so"
