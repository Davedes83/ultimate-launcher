#!/usr/bin/env bash
# Measures the launcher in the emulator. Each part takes a minute or less:
#   ultimate/test/speed.sh start [times]   how long a cold start takes
#   ultimate/test/speed.sh frames          how long the launcher works on a frame of the app drawer, without the drawing itself
#   ultimate/test/speed.sh idle [seconds]  how much it works while nothing happens, by thread
#   ultimate/test/speed.sh memory
# It measures the release app, or the one in P. The numbers of an emulator only say something in comparison with those of
# another build on the same computer.
P="${P:-app.ultimatelauncher}"
source "$(dirname "$0")/env.sh"
home="$P/app.lawnchair.LawnchairLauncher"
sh(){ $A shell "$@" < /dev/null | tr -d '\r'; }
summary(){ sort -n | awk -v name="$1" '{a[NR]=$1} END {if (NR) print name ": median " a[int((NR+1)/2)] ", 90 % below " a[int(NR*0.9+0.5)] " ms (" NR " times)"}'; }
pid(){ sh pidof "$P" | awk '{print $1}'; }

case "$1" in
start)
    # The process is gone, as after a restart of the phone
    sh cmd package set-home-activity "$home" > /dev/null
    sh "for i in $(seq -s' ' "${2:-7}"); do
        am start -W -a android.settings.SETTINGS > /dev/null 2>&1; am force-stop $P; sleep 1.5
        am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n $home | grep TotalTime; sleep 3
        echo Work: \$(cat /proc/\$(pidof $P)/task/\$(pidof $P)/stat | cut -d' ' -f14,15)
    done" > "$OUT/starts.tmp"
    awk '/TotalTime/ {print $2}' "$OUT/starts.tmp" | summary "Cold start until the first picture"
    awk '/Work/ {print ($2 + $3) * 10}' "$OUT/starts.tmp" | summary "Work of the main thread for it"
    ;;
frames)
    sh dumpsys gfxinfo "$P" reset > /dev/null
    for _ in 1 2 3 4; do
        sh "input swipe 860 1560 860 700 180; sleep 1.2; input swipe 540 1500 540 600 150; sleep 1"
        # Android only keeps the last 120 frames
        sh dumpsys gfxinfo "$P" framestats reset | grep -E '^[0-9]+,[0-9]+,[0-9]+,' >> "$OUT/frames.tmp"
        sh "input keyevent BACK; sleep 1"
    done
    # Columns: https://developer.android.com/training/testing/performance#framestats
    awk -F, '$1 == 0 && $14 > $6 {print int(($14 - $6) / 100000) / 10}' "$OUT/frames.tmp" | summary "Work on a frame"
    rm "$OUT/frames.tmp"
    ;;
idle)
    p=$(pid)
    threads(){ sh "cat /proc/$p/task/*/stat" | sed -E 's/^([0-9]+) \((.*)\) /\1|\2|/' | awk -F'|' '{split($3, f, " "); print $1 "|" $2 "|" f[12] + f[13]}'; }
    threads > "$OUT/idle1"; sleep "${2:-40}"; threads > "$OUT/idle2"
    awk -F'|' 'NR == FNR {a[$1] = $3; next} {d = ($3 - a[$1]) * 10; all += d; if (d > 10) print "  " $2 ": " d " ms"} END {print "Work while idle: " all " ms"}' "$OUT/idle1" "$OUT/idle2" | sort -t: -k2 -n
    ;;
memory) sh dumpsys meminfo "$P" | grep -E "TOTAL PSS:|Java Heap:|Native Heap:|Code:" | sed -E 's/^ *([A-Za-z ]+:) +([0-9]+).*/\1\2/' | awk -F: '{print $1 ": " int($2 / 1024) " MB"}' ;;
*) sed -n '2,8p' "$0"; exit 2 ;;
esac
