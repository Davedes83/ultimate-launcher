#!/usr/bin/env bash
# A quick debug build for the emulator. It reuses earlier Kotlin output, so never give this build to anyone.
source "$(dirname "$0")/env.sh"; cd "$R"
./gradlew --console=plain --max-workers="${WORKERS:-6}" assembleBaseWithQuickstepUltimateDebug -Pkotlin.incremental=true > "$OUT/debug.log" 2>&1 < /dev/null
grep -E "^e: |error: |BUILD|FAILED|Execution failed|What went wrong" -A1 "$OUT/debug.log" | grep -v '^--' | head -60
