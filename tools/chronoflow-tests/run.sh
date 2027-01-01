#!/usr/bin/env sh
# Standalone tests: do not need Gradle, game assets, Android SDK or external dependencies.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/../.." && pwd)
BUILD=$(mktemp -d "$ROOT/.chronoflow-test.XXXXXX")
trap 'rm -rf "$BUILD"' EXIT HUP INT TERM
SRC="$ROOT/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/items/artifacts/chronoflow"
if command -v javac >/dev/null 2>&1; then
    javac --release 11 -d "$BUILD" "$SRC/ChronoflowRules.java" "$SRC/ChronoflowRecording.java" "$ROOT/tools/chronoflow-tests/ChronoflowRulesTest.java"
else
    java -m jdk.compiler/com.sun.tools.javac.Main -source 11 -target 11 -d "$BUILD" "$SRC/ChronoflowRules.java" "$SRC/ChronoflowRecording.java" "$ROOT/tools/chronoflow-tests/ChronoflowRulesTest.java"
fi
java -cp "$BUILD" ChronoflowRulesTest
