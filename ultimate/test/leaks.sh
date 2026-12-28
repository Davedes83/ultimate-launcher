#!/usr/bin/env bash
# Finds home screens that stay in memory after the launcher has started again, as with each new theme. Android gives
# their window to the next one, so whatever still listens to it keeps the old one.
#   ultimate/test/leaks.sh count [times]   switches the dark mode, and counts the home screens before and after
#   ultimate/test/leaks.sh who             says what holds them. Only for a debug build
# It measures the release app, or the one in P. One or two home screens are right, whatever the number of switches.
P="${P:-app.ultimatelauncher}"
source "$(dirname "$0")/env.sh"
sh(){ $A shell "$@" < /dev/null | tr -d '\r'; }
count(){
    # Asks the app to clean up its memory first
    sh "su 0 kill -10 \$(pidof $P)"; sleep 4
    sh dumpsys meminfo "$P" | awk -v name="$1" '/Activities:/ {n=$4} /TOTAL PSS:/ {m=$3} END {print name ": " n " screens, " int(m/1024) " MB"}'
}

case "$1" in
count)
    sh cmd package set-home-activity "$P/app.lawnchair.LawnchairLauncher" > /dev/null
    sh am start -a android.settings.SETTINGS > /dev/null; sleep 2; sh input keyevent HOME; sleep 12
    count Before
    for _ in $(seq "${2:-5}"); do
        for night in yes no; do sh cmd uimode night $night > /dev/null; sleep 7; done
    done
    count After
    ;;
who)
    sh "am dumpheap -g $P /data/local/tmp/leaks.hprof" > /dev/null; sleep 8
    $A pull /data/local/tmp/leaks.hprof "$OUT/leaks.hprof" < /dev/null > /dev/null
    python3 -I "$R/ultimate/test/leaks.py" "$OUT/leaks.hprof" app.ultimatelauncher.home.HomeActivity
    ;;
*) sed -n '2,7s/^# \{0,1\}//p' "$0" ;;
esac
