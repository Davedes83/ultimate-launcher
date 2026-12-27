#!/usr/bin/env bash
# Records which code the launcher needs, so that Android can prepare it when it installs the app (baseline profile), and so
# that the build puts the code of the start together (startup profile). Run it again when much of the code has changed:
#   ./gradlew assembleBaseWithQuickstepUltimateNonMinifiedRelease
#   ultimate/test/profile.sh install       (the build keeps the names of all classes, unlike a normal release)
#   ultimate/test/profile.sh start         records the start, about a minute
#   ultimate/test/profile.sh use           records how it's used, about two minutes
#   ultimate/test/profile.sh write         puts both lists into the project
# It replaces the release app in the emulator, and needs one with root (Google APIs, not Google Play).
P=app.ultimatelauncher
source "$(dirname "$0")/env.sh"
lists="$R/src/main/generated/baselineProfiles"
sh(){ $A shell "$@" < /dev/null; }
t(){ P=$P bash "$R/ultimate/test/t.sh" "$1" < /dev/null; }
cold(){ sh "am start -W -a android.settings.SETTINGS >/dev/null 2>&1; am force-stop $P; sleep 1; am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n $P/app.lawnchair.LawnchairLauncher >/dev/null; sleep ${1:-7}"; }
forget(){ sh "cmd package compile --reset $P; cmd package art-clear-app-profiles $P" > /dev/null; }
# Android only writes down what it knows from time to time, or when it gets this signal
keep(){ sh "kill -USR1 \$(pidof $P); sleep 2; cmd package dump-profiles --dump-classes-and-methods $P >/dev/null"; $A pull -q /data/misc/profman/$P-primary.prof.txt "$OUT/$1" > /dev/null; wc -l "$OUT/$1"; }

$A root > /dev/null < /dev/null; $A wait-for-device
case "$1" in
install)
    $A install -r "$(ls -t "$R"/build/outputs/apk/baseWithQuickstepUltimate/nonMinifiedRelease/*.apk | head -1)" < /dev/null | tail -1
    sh cmd package set-home-activity $P/app.lawnchair.LawnchairLauncher
    # On its first start, the app hands over the lists that it contains, and those would end up in the new ones
    cold 12; cold 3 ;;
start) forget; for _ in 1 2 3 4; do cold 6; done; keep start.txt ;;
use)
    # Goes on with what "start" has recorded
    cold 8
    t 'for i in 1 2 3; do fingers 1 860 1560 0 -500 0 0 120; sleep 1; fingers 1 540 1700 0 -900 0 0 150; sleep 1; fingers 1 540 900 0 900 0 0 150; sleep 1; key BACK; done >/dev/null 2>&1
       fingers 1 800 1300 -500 0 0 0 150 >/dev/null; sleep 1; fingers 1 300 1300 500 0 0 0 150 >/dev/null; sleep 1
       search; typed clock 2; key BACK; key BACK; key BACK
       hold 860 1500; key BACK; home'
    t 'link "" 4; for i in 1 2; do fingers 1 540 1900 0 -1200 0 0 300 >/dev/null; sleep 1; done; for p in look dock app-drawer themes quick-setup gestures; do link $p 3; fingers 1 540 1900 0 -1200 0 0 300 >/dev/null; sleep 1; done; home'
    keep use.txt ;;
write)
    mkdir -p "$lists"
    # The start is a part of the whole
    LC_ALL=C sort -u "$OUT/use.txt" > "$lists/baseline-prof.txt"
    LC_ALL=C sort -u "$OUT/start.txt" > "$lists/startup-prof.txt"
    wc -l "$lists"/*.txt ;;
*) sed -n '2,10p' "$0"; exit 2 ;;
esac
