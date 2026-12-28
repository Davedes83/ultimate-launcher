#!/usr/bin/env bash
# Tests backups, imports, earlier home screens, modes and themes in the debug app on the running emulator.
#   ultimate/test/tests.sh build   builds the app and the tests (stop the emulator first if there's little memory)
#   ultimate/test/tests.sh         runs all tests (about a minute)
#   ultimate/test/tests.sh ModesDatabaseTest   runs one class
# The home screen and settings of the debug app are the same afterwards.
source "$(dirname "$0")/env.sh"; cd "$R"
T=$P.test/androidx.test.runner.AndroidJUnitRunner tests=app.ultimatelauncher restart=$tests.backup.RestartTest
if [ "${1:-}" = build ]; then
    ./gradlew --console=plain --max-workers="${WORKERS:-6}" assembleBaseWithQuickstepUltimateDebug assembleBaseWithQuickstepUltimateDebugAndroidTest \
        -Pkotlin.incremental=true > "$OUT/tests.log" 2>&1 < /dev/null
    grep -E "^e: |error: |BUILD|FAILED|Execution failed|What went wrong" -A1 "$OUT/tests.log" | grep -v '^--' | head -40
    exit
fi
as() { $A shell "su 0 sh -c '$1'" < /dev/null; }
run() { $A shell am instrument -w "$@" "$T" < /dev/null | tr -d '\r' | grep -vE '^(Time:|$|INSTRUMENTATION_CODE)|^\s+at (java|android|androidx|org.junit|dalvik|kotlin|com.android.internal)\.' | sed '/^There w.* failure/,/^FAILURES/d' | tee -a "$OUT/tests.out"; }
: > "$OUT/tests.out"
$A install -r -t "$(ls -t build/outputs/apk/baseWithQuickstepUltimate/debug/*.apk | head -1)" < /dev/null | grep -v Performing
$A install -r -t "$(ls -t build/outputs/apk/androidTest/baseWithQuickstepUltimate/debug/*.apk | head -1)" < /dev/null | grep -v Performing

# The launcher must not change its home screen by itself in the meantime
home=$($A shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN < /dev/null | tail -1 | tr -d '\r')
$A shell cmd package set-home-activity com.google.android.apps.nexuslauncher/.NexusLauncherActivity > /dev/null < /dev/null
$A shell am force-stop "$P" < /dev/null
# Names of apps are compared in the language of the emulator
$A shell "cmd locale set-app-locales $P --user 0 --locales ''" > /dev/null 2>&1 < /dev/null
# The tests start with a new app. Its old data waits in another folder, where the data of the tests goes afterwards
data=/data/data/$P keep=/data/local/tmp/ultimate-tests/$(date +%m%d-%H%M%S) folders="files databases shared_prefs"
as "mkdir -p $keep/old $keep/tests && cd $data && mv $folders $keep/old/" || { echo "FAILED: can't keep the data of the app"; exit 1; }
trap '$A shell am force-stop $P < /dev/null
    as "cd $data && for f in $folders; do [ ! -e \$f ] || mv \$f $keep/tests/; done; mv $keep/old/* $data/ && restorecon -R $data 2> /dev/null"
    $A shell cmd package set-home-activity "$home" > /dev/null < /dev/null' EXIT

if [ -n "${1:-}" ]; then
    run -e class "$(grep -rl "class $1\b" ultimate/androidTest | head -1 | sed -e 's|ultimate/androidTest/||' -e 's|/|.|g' -e 's|\.kt$||')"
else
    run -e notClass "$restart"
    for step in $(grep -oE 'step[0-9]_[A-Za-z]+' "ultimate/androidTest/${restart//.//}.kt"); do echo "$step"; run -e class "$restart#$step"; done
fi
if grep -qE "^Error|Failures:|failed|crashed" "$OUT/tests.out" || ! grep -q "^OK" "$OUT/tests.out"; then echo "FAILED"; exit 1; fi
echo "All tests passed: $(grep -oE '^OK \([0-9]+' "$OUT/tests.out" | grep -oE '[0-9]+' | paste -sd+ | sed 's/^/echo $((/; s/$/))/' | bash)"
