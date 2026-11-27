#!/bin/sh
# bench.sh -- compile src/ and run the report experiments (writes results/).
set -eu
cd "$(dirname "$0")"

./build.sh
java -Xmx2g -cp bin fishpond.bench.Experiments "$@"
