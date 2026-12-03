#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="${TMPDIR:-/tmp}/asr-clock-parser-benchmark"
mkdir -p "$out"
sources=()
while IFS= read -r file; do sources+=("$file"); done < <(find src/main/java -name '*.java' \
  ! -path '*/htmltext/*' ! -name AsrTextHandler.java ! -name AsrParserResult.java ! -name TextRenderHandler.java)
javac -encoding UTF-8 -source 8 -target 8 -d "$out" "${sources[@]}" src/benchmark/java/com/smartian/v2/ParserBenchmark.java
java -Xms256m -Xmx256m -cp "$out" com.smartian.v2.ParserBenchmark
