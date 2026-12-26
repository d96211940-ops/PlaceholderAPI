#!/usr/bin/env bash
set -eu
core=$(realpath "$1")
out=$(realpath "$2")
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -proc:none --release 21 -encoding UTF-8 -cp "$core:dist/PlaceholderAPI-1.0.0.jar" -d "$tmp" tests/Probe.java
jar cf "$out" -C "$tmp" . -C tests plugin.yml
