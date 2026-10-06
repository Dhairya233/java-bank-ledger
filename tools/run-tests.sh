#!/usr/bin/env bash
# Compiles the project into a temporary directory and runs the test suite.
# Exits non-zero if compilation fails or any check fails.
set -euo pipefail

cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT

javac -Xlint:all -d "$out" $(find src -name '*.java')
java -cp "$out" dev.dhairya.ledger.TestMain
