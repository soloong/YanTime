#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="${TMPDIR:-/tmp}/asr-clock-parser-tests"
mkdir -p "$out"
sources=()
while IFS= read -r file; do sources+=("$file"); done < <(find src/main/java -name '*.java' \
  ! -path '*/htmltext/*' ! -name AsrTextHandler.java ! -name AsrParserResult.java ! -name TextRenderHandler.java)
javac -encoding UTF-8 -source 8 -target 8 -d "$out" "${sources[@]}" src/test/java/com/smartian/v2/*.java
java -ea -cp "$out" com.smartian.v2.ParserRegressionTest
