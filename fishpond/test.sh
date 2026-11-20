#!/bin/sh
# test.sh -- compile src/ + test/ and run every JUnit 5 test.
set -eu
cd "$(dirname "$0")"

JUNIT="$HOME/.local/share/java/junit-platform-console-standalone.jar"

./build.sh --tests
java -jar "$JUNIT" execute --class-path bin --scan-class-path --disable-banner
