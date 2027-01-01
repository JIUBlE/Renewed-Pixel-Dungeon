#!/usr/bin/env sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
BUILD=$(mktemp -d "$ROOT/.loot-test.XXXXXX")
trap 'rm -rf "$BUILD"' EXIT HUP INT TERM
UTIL="$ROOT/SPD-classes/src/main/java/com/watabou/utils"
compile() {
    if command -v javac >/dev/null 2>&1; then
        javac --release 11 -d "$BUILD" "$@"
    else
        java -m jdk.compiler/com.sun.tools.javac.Main -source 11 -target 11 -d "$BUILD" "$@"
    fi
}
compile "$UTIL/Random.java" "$UTIL/SnapshotRandom.java" \
  "$ROOT/tools/chronoflow-tests/stubs/com/watabou/noosa/Game.java" \
  "$ROOT/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/levels/generation/NaturalLootPlan.java" \
  "$ROOT/tools/loot-tests/NaturalLootPlanTest.java"
java -cp "$BUILD" NaturalLootPlanTest
