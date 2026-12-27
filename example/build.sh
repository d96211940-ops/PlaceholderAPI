#!/usr/bin/env bash
set -eu
core=$(realpath "$1")
out=$(realpath -m "$2")
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -proc:none --release 21 -encoding UTF-8 -cp "$core:dist/PlaceholderAPI-2.0.0.jar" -d "$tmp" example/Welcome.java
jar cfm "$out" example/MANIFEST.MF -C "$tmp" .
