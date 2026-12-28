#!/usr/bin/env bash
# Opens every settings page, saves what a screen reader finds there and a picture, and lists what it can't use.
#   ultimate/test/access.sh [text size, 1 is normal] [part] [parts]
# Tests the debug app unless P=app.ultimatelauncher is set. The emulator has to run, without an accessibility service.
source "$(dirname "$0")/env.sh"
scale=${1:-1}
folder="$OUT/access"; mkdir -p "$folder"
pages=$(grep -oE '^ +"[a-z-]+" to ' "$R/ultimate/src/app/ultimatelauncher/settings/Route.kt" | cut -d'"' -f2 | sort -u | awk -v p="${2:-1}" -v n="${3:-1}" 'NR % n == p % n')
sh(){ $A shell "$@" < /dev/null; }
sh "settings put system font_scale $scale; mkdir -p /sdcard/access; sleep 2
    for page in $(echo $pages); do
        am start -W -n $P/app.ultimatelauncher.settings.SettingsActivity -a android.intent.action.VIEW -d ultimatelauncher://settings/\$page -f 0x10008000 >/dev/null 2>&1
        sleep 1.5
        uiautomator dump /sdcard/access/\$page.xml >/dev/null 2>&1; screencap -p /sdcard/access/\$page.png
        input swipe 540 1900 540 500 300; sleep 0.7
        uiautomator dump /sdcard/access/\$page-2.xml >/dev/null 2>&1; screencap -p /sdcard/access/\$page-2.png
    done; settings put system font_scale 1.0"
$A pull -q /sdcard/access/. "$folder" < /dev/null > /dev/null
python3 "$(dirname "$0")/access.py" "$(sh wm density | grep -oE '[0-9]+' | tail -1)" $(for page in $pages; do echo "$folder/$page.xml" "$folder/$page-2.xml"; done)
