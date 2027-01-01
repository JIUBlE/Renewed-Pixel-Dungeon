#!/usr/bin/env sh
# Standalone tests: do not need Gradle, game assets, Android SDK or external dependencies.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
BUILD=$(mktemp -d "$ROOT/.chronoflow-test.XXXXXX")
trap 'rm -rf "$BUILD"' EXIT HUP INT TERM
SRC="$ROOT/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/items/artifacts/chronoflow"
UTIL="$ROOT/SPD-classes/src/main/java/com/watabou/utils"
TEST="$ROOT/tools/chronoflow-tests"
compile() {
    if command -v javac >/dev/null 2>&1; then
        javac --release 11 -d "$BUILD" "$@"
    else
        java -m jdk.compiler/com.sun.tools.javac.Main -source 11 -target 11 -d "$BUILD" "$@"
    fi
}
compile "$SRC/ChronoflowReplayTiming.java" "$TEST/ChronoflowReplayTimingTest.java" "$SRC/ChronoflowRules.java" "$SRC/ChronoflowFragmentPlan.java" "$SRC/ChronoflowRecording.java" \
    "$SRC/ChronoflowHistory.java" "$SRC/ChronoflowCurseLedger.java" "$SRC/ChronoflowTransaction.java" "$SRC/ChronoflowManualRecord.java" \
    "$UTIL/SnapshotRandom.java" "$UTIL/Random.java" "$TEST/stubs/com/watabou/noosa/Game.java" \
    "$TEST/ChronoflowRulesTest.java" "$TEST/ChronoflowHistoryTest.java" "$TEST/ChronoflowRandomTest.java" "$TEST/ChronoflowManualRecordTest.java" "$TEST/ChronoflowCurseLedgerTest.java" "$TEST/ChronoflowFragmentPlanTest.java"
java -cp "$BUILD" ChronoflowRulesTest
java -cp "$BUILD" ChronoflowHistoryTest
java -cp "$BUILD" com.watabou.utils.ChronoflowRandomTest
java -cp "$BUILD" ChronoflowManualRecordTest
java -cp "$BUILD" ChronoflowCurseLedgerTest
java -cp "$BUILD" ChronoflowFragmentPlanTest
java -cp "$BUILD" ChronoflowReplayTimingTest
