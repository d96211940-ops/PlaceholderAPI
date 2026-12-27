#!/usr/bin/env bash
set -euo pipefail
core=$(realpath "${1:?bash build.sh /path/MOT-Performance.jar}")
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p dist
javac -proc:none --release 21 -encoding UTF-8 -cp "$core" -d "$tmp" src/ru/mot/papi/*.java
jar --create --date=2026-12-27T00:00:00Z --file dist/PlaceholderAPI-2.0.0.jar -C "$tmp" . -C resources .
javac -proc:none --release 21 -encoding UTF-8 -cp "$tmp:$core" -d "$tmp" tests/ParserTest.java tests/SkillsTest.java
java -ea -cp "$tmp" ru.mot.papi.ParserTest
java -ea -cp "$tmp:$core" ru.mot.papi.SkillsTest
(cd dist && sha256sum PlaceholderAPI-2.0.0.jar > SHA256SUMS)
