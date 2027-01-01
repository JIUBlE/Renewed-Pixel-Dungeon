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
  "$ROOT/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/levels/generation/FloorContentPlan.java" \
  "$ROOT/tools/loot-tests/NaturalLootPlanTest.java" \
  "$ROOT/tools/loot-tests/FloorContentPlanTest.java" \
  "$ROOT/tools/loot-tests/ContentStreamVectors.java" \
  "$ROOT/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/items/RunDeck.java" \
  "$ROOT/tools/loot-tests/RunDeckTest.java" \
  "$ROOT/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/items/ArtifactReservations.java" \
  "$ROOT/tools/loot-tests/ArtifactReservationsTest.java" \
  "$ROOT/tools/loot-tests/FirstFloorVectors.java"
if [ "${1:-}" = "--first-floor-vectors" ]; then
  java -cp "$BUILD" FirstFloorVectors
  exit 0
fi
if [ "${1:-}" != "--deck-vectors" ]; then
  java -cp "$BUILD" NaturalLootPlanTest
  java -cp "$BUILD" FloorContentPlanTest
  java -cp "$BUILD" ArtifactReservationsTest
fi
if [ "${1:-}" = "--vectors" ]; then java -cp "$BUILD" ContentStreamVectors; fi
if [ "${1:-}" = "--deck-vectors" ]; then
  java -cp "$BUILD" RunDeckTest "$ROOT/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/items/Generator.java" --deck-vectors
else
  java -cp "$BUILD" RunDeckTest "$ROOT/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/items/Generator.java"
fi
