#!/usr/bin/env bash
set -euo pipefail

echo "[tests/unit] Running bootstrap unit test checks"

if [[ -f "$(dirname "${BASH_SOURCE[0]}")/README.md" ]]; then
  echo "[tests/unit] Resource check passed"
else
  echo "[tests/unit] Missing tests/unit/README.md"
  exit 1
fi
