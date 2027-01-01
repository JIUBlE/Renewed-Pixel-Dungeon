#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
cargo build --release --locked --manifest-path seed-search/Cargo.toml --lib
out="${1:-seed-search/target/native-linux}"
mkdir -p "$out"
cc -O2 -fPIC -shared -I"${JAVA_HOME:?}/include" -I"$JAVA_HOME/include/linux" \
  seed-search/native/renewed_jni.c seed-search/target/release/librenewed_seed_search.a \
  -ldl -lpthread -lm -lrt -lutil -Wl,--gc-sections -o "$out/librenewed_seed_search.so"
