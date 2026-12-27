#!/usr/bin/env bash
# Opens every settings page that has a link and scrolls through it, and fails if one of them crashes.
#   ultimate/test/pages.sh [part] [of how many parts]
# Tests the debug app unless P=app.ultimatelauncher is set. The emulator has to run already.
source "$(dirname "$0")/env.sh"
part=${1:-1} parts=${2:-1}
routes="$R/ultimate/src/app/ultimatelauncher/settings/Route.kt"
pages=$(grep -oE '^ +"[a-z-]+" to ' "$routes" | cut -d'"' -f2 | sort -u | awk "NR % $parts == $part % $parts")
[ -n "$pages" ] || { echo "FAILED: no pages found" >&2; exit 1; }
result=$($A shell "
    logcat -b crash -c
    for page in $(echo $pages); do
        am start -W -n $P/app.ultimatelauncher.settings.SettingsActivity -a android.intent.action.VIEW -d ultimatelauncher://settings/\$page -f 0x10008000 >/dev/null 2>&1
        sleep 1.5
        for i in 1 2 3 4; do input swipe 540 1900 540 400 120; done
        sleep 0.5
        if logcat -d -b crash | grep -q 'Process: $P'; then
            echo \"CRASHED: \$page\"
            logcat -d -b crash | grep -A3 'Process: $P'
            logcat -b crash -c
        else
            for i in 1 2 3; do dumpsys window | grep mCurrentFocus | grep -q $P/ && continue 2; sleep 1; done
            echo \"NOT OPEN: \$page\"
        fi
    done" < /dev/null)
echo "$(wc -w <<< "$pages") pages"
[ -z "$result" ] || { echo "$result"; exit 1; }
echo "OK: no crashes"
