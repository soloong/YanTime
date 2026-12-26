#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="$(mktemp -d "${TMPDIR:-/tmp}/yantime.XXXXXXXX")"
trap 'rm -rf "$out"' EXIT
sources=()
while IFS= read -r file; do sources+=("$file"); done < <(find src/main/java -name '*.java')
javac -encoding UTF-8 -source 8 -target 8 -d "$out" "${sources[@]}" src/benchmark/java/com/smartian/v2/ParserBenchmark.java
java -Xms256m -Xmx256m -cp "$out" com.smartian.v2.ParserBenchmark
