#!/bin/sh
# build.sh -- compile everything under src/ (and test/ if given --tests) into bin/.
set -eu
cd "$(dirname "$0")"

JUNIT="$HOME/.local/share/java/junit-platform-console-standalone.jar"

rm -rf bin
mkdir -p bin
find src -name '*.java' > bin/sources.txt
if [ "${1:-}" = "--tests" ]; then
    find test -name '*.java' >> bin/sources.txt
fi

javac -Xlint:all -d bin -cp "$JUNIT" @bin/sources.txt
