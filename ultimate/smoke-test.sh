#!/usr/bin/env bash
# Open a build on the running emulator, as an update over an older build, and fail if it crashes.
#   ultimate/smoke-test.sh old.apk new.apk
#   P=app.ultimatelauncher.test ultimate/smoke-test.sh old.apk new.apk   for "Ultimate Test"
# Start the emulator first:
#   ANDROID_AVD_HOME=~/Android/avd ~/Android/Sdk/emulator/emulator -avd ultimate -no-window -no-audio
# It wipes the launcher's data, so this only ever uses an emulator, never a real phone.
set -euo pipefail
old="$1" new="$2" app="${P:-app.ultimatelauncher}"
adb=("${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb" -e)

# Behind the lock screen nothing would be drawn, and the test would pass without having tested anything
"${adb[@]}" shell "svc power stayon true; input keyevent WAKEUP; wm dismiss-keyguard"
sleep 2
if "${adb[@]}" shell dumpsys window | grep -q "mCurrentFocus=.*NotificationShade"; then
    echo "FAILED: the emulator is locked. Remove its PIN first" >&2
    exit 1
fi

"${adb[@]}" uninstall "$app" >/dev/null 2>&1 || true
"${adb[@]}" install "$old"
"${adb[@]}" shell cmd package set-home-activity "$app/app.lawnchair.LawnchairLauncher"
"${adb[@]}" shell input keyevent HOME
sleep 15
"${adb[@]}" logcat -b all -c
"${adb[@]}" install -r "$new"
"${adb[@]}" shell input keyevent HOME
sleep 15
"${adb[@]}" shell input swipe 540 1900 540 500 250 # app drawer
sleep 3
"${adb[@]}" shell input keyevent HOME
sleep 2
"${adb[@]}" shell input swipe 540 2399 540 1300 220 # search
sleep 4
"${adb[@]}" shell input keyevent HOME
sleep 2
"${adb[@]}" shell am start -n "$app/app.ultimatelauncher.settings.SettingsActivity" >/dev/null
sleep 5

if "${adb[@]}" logcat -d -b crash | grep -A12 "Process: $app"; then
    echo "FAILED: the launcher crashed" >&2
    exit 1
fi
"${adb[@]}" shell pidof "$app" >/dev/null || { echo "FAILED: the launcher isn't running" >&2; exit 1; }
echo "OK: no crashes"
