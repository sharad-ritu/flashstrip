#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
formatter=".tools/ktfmt-0.65.jar"
if [[ ! -f "$formatter" ]]; then
    mkdir -p .tools
    curl -fL --retry 2 https://github.com/facebook/ktfmt/releases/download/v0.65/ktfmt-0.65-with-dependencies.jar -o "$formatter.tmp"
    mv "$formatter.tmp" "$formatter"
fi
mapfile -t sources < <(git ls-files --cached --others --exclude-standard '*.kt' '*.kts' | sort -u)
java -Xmx512m -jar "$formatter" --kotlinlang-style "$@" "${sources[@]}"
