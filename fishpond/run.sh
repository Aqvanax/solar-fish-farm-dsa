#!/bin/sh
# run.sh -- compile src/ and start the app.
set -eu
cd "$(dirname "$0")"

./build.sh
java -cp bin fishpond.App "$@"
