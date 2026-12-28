#!/usr/bin/env bash
# Copies the KEY=value lines of .github/app.env into $GITHUB_ENV, so later
# steps (and ${{ env.X }}) see them. Used as the first step of every workflow.
set -euo pipefail
f=.github/app.env
[ -f "$f" ] || { echo "::error::$f is missing. See .github/PIPELINES.md"; exit 1; }
grep -E '^[A-Z][A-Z0-9_]*=' "$f" | tee -a "${GITHUB_ENV:-/dev/null}"
