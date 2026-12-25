#!/usr/bin/env bash
# Rebuilds the offline speech libraries shipped with the patch bundle.
#   ANDROID_NDK_HOME=/path/to/ndk native/offline-rambler/build.sh
# Set SPEECH_CPP_DIR to reuse a checkout; otherwise the pinned revision is fetched.
set -euo pipefail

SPEECH_CPP_URL="https://github.com/tetherto/qvac-fabric-speech.cpp.git"
SPEECH_CPP_REF="931b63be72e825671e3adc996139dd3a755d39a6"

here="$(cd "$(dirname "$0")" && pwd)"
out="$here/../../patches/src/main/resources/offline-rambler"
work="${WORK_DIR:-$here/build}"
: "${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME}"
mkdir -p "$work" "$out"

if [ -z "${SPEECH_CPP_DIR:-}" ]; then
    SPEECH_CPP_DIR="$work/speech.cpp"
    if [ ! -d "$SPEECH_CPP_DIR/.git" ]; then
        git init -q "$SPEECH_CPP_DIR"
        git -C "$SPEECH_CPP_DIR" remote add origin "$SPEECH_CPP_URL"
    fi
    git -C "$SPEECH_CPP_DIR" fetch --depth 1 origin "$SPEECH_CPP_REF"
    git -C "$SPEECH_CPP_DIR" checkout -q --detach FETCH_HEAD
    bash "$SPEECH_CPP_DIR/engines/parakeet/scripts/setup-ggml.sh"
fi

# Keep local build paths out of the published libraries.
path_map="-ffile-prefix-map=$SPEECH_CPP_DIR=speech.cpp -ffile-prefix-map=$here=offline-rambler"

# One library per CPU level; OfflineSpeechEngine picks the best one the phone supports.
build() { # <library name> <-march value>
    cmake -G Ninja -S "$here" -B "$work/$1" \
        -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
        -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 -DANDROID_STL=c++_static \
        -DCMAKE_BUILD_TYPE=Release \
        -DCMAKE_C_FLAGS="$path_map" -DCMAKE_CXX_FLAGS="$path_map" -DGGML_CPU_ARM_ARCH="$2" \
        -DSPEECH_CPP_DIR="$SPEECH_CPP_DIR" -DLIBRARY_NAME="$1"
    cmake --build "$work/$1" --target offline -j "${JOBS:-3}"
    cp "$work/$1/lib$1.so" "$out/lib$1.so"
}
build coloros17_offline_v80 armv8-a
build coloros17_offline_v82 armv8.2-a+dotprod+fp16
ls -l "$out"
