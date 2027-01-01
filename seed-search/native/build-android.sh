#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
ndk="${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to Android NDK r28+}"
toolchain="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
# Four matching game ABIs. Rust staticlib + small JNI shim; no Java generator.
for pair in 'aarch64-linux-android:arm64-v8a:aarch64-linux-android' 'armv7-linux-androideabi:armeabi-v7a:armv7a-linux-androideabi' 'i686-linux-android:x86:i686-linux-android' 'x86_64-linux-android:x86_64:x86_64-linux-android'; do
  IFS=: read -r target abi clang <<< "$pair"
  rustup target add "$target"
  export "CARGO_TARGET_$(echo "$target" | tr '[:lower:]-' '[:upper:]_')_LINKER=$toolchain/${clang}21-clang"
  cargo build --release --locked --manifest-path seed-search/Cargo.toml --target "$target" --lib
  mkdir -p "android/libs/$abi"
  "$toolchain/${clang}21-clang" -O2 -fPIC -shared seed-search/native/renewed_jni.c \
    "seed-search/target/$target/release/librenewed_seed_search.a" -ldl -llog -lm \
    -Wl,--gc-sections -Wl,-z,max-page-size=16384 -o "android/libs/$abi/librenewed_seed_search.so"
done
