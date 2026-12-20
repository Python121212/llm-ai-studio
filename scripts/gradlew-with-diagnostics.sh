#!/usr/bin/env bash
set -uo pipefail

# Keep the complete log in the runner, and surface the most useful Gradle
# diagnostics as check annotations when the raw Actions log is unavailable.
log_file="${RUNNER_TEMP:-/tmp}/llm-ai-studio-gradle.log"
"$@" --console=plain 2>&1 | tee "$log_file"
status=${PIPESTATUS[0]}

if [[ $status -ne 0 ]]; then
    echo "::error::Gradle build failed with exit code $status"
    grep -E -i -C 2 '(^e: |error:|FAILURE:|What went wrong|Compilation error|Could not|Exception)' "$log_file" \
        | head -n 120 \
        | while IFS= read -r line; do
            echo "::error::$line"
        done || true
fi

exit "$status"
