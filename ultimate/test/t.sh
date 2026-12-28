#!/usr/bin/env bash
# Runs commands with the helpers below: ultimate/test/t.sh 'home; shot a; sheet a; crash'
# P is the app to test: app.ultimatelauncher.debug unless P=app.ultimatelauncher is set.
source "$(dirname "$0")/env.sh"
inst(){ $A install -r "$(ls -t "$R"/build/outputs/apk/baseWithQuickstepUltimate/debug/*.apk | head -1)" 2>&1 | tail -1; }
# Waits until the emulator is ready
boot(){ timeout 100 $A wait-for-device; local n; for n in $(seq 50); do [ "$($A shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 1; done; sleep 3; $A shell "svc power stayon true; input keyevent WAKEUP; wm dismiss-keyguard"; }
link(){ $A shell am start -n $P/app.ultimatelauncher.settings.SettingsActivity -a android.intent.action.VIEW -d "ultimatelauncher://settings/$1" -f 0x10008000 >/dev/null 2>&1; sleep ${2:-4}; }
# HOME on the home screen opens the search, so leave the launcher first
home(){ $A shell am start -a android.settings.SETTINGS >/dev/null 2>&1; sleep 1.5; $A shell input keyevent HOME; sleep 1.5; }
# The search opens from the bottom edge, the app drawer from anywhere else
# Both not with "input swipe", whose flicks are too slow at the end and often do nothing
search(){ home; fingers 1 540 2395 0 -900 0 0 150 >/dev/null; sleep 3; }
drawer(){ home; fingers 1 540 1600 0 -500 0 0 120 >/dev/null; sleep 2; }
typed(){ $A shell input text "$(echo "$1" | sed 's/ /%s/g')"; sleep ${2:-2}; }
key(){ $A shell input keyevent "$1"; sleep ${2:-1}; }
tap(){ $A shell input tap "$1" "$2"; sleep ${3:-1}; }
hold(){ $A shell input swipe "$1" "$2" "$1" "$2" 1100; sleep 1; }
# drag x1 y1 x2 y2: hold, move in steps, wait and let go
drag(){ $A shell "cmd input motionevent DOWN $1 $2; sleep 0.9; $(for k in 1 2 3 4 5 6 7 8 9 10; do echo "cmd input motionevent MOVE $(($1+($3-$1)*k/10)) $(($2+($4-$2)*k/10)); "; done) sleep 0.6; cmd input motionevent MOVE $3 $4; sleep 0.4; cmd input motionevent UP $3 $4"; sleep 2; }
# fingers count x y dx dy startRadius endRadius millis [taps]
fingers(){ local d="$OUT/touch"; if [ ! -f "$d/touch.jar" ]; then mkdir -p "$d"; (cp "$R/ultimate/test/Touch.java" "$d"; cd "$d"; javac -source 11 -target 11 -cp "$(ls -d $ANDROID_HOME/platforms/android-*/android.jar | tail -1)" Touch.java 2>/dev/null; "$(ls $ANDROID_HOME/build-tools/*/d8 | tail -1)" --output touch.jar Touch.class); fi
 $A push "$d/touch.jar" /data/local/tmp/ >/dev/null; $A shell "CLASSPATH=/data/local/tmp/touch.jar app_process / Touch $1 $2 $3 $4 $5 $6 $7 $8 ${9:-1}"; }
shot(){ $A exec-out screencap -p > "$OUT/$1.png"; }
# sheet a b c: puts screenshots side by side in sheet.png
sheet(){ local a=() f="" l="" i=0 x; for x in "$@"; do a+=(-i "$OUT/$x.png"); f+="[$i:v]scale=${W:-432}:-1[v$i];"; l+="[v$i]"; i=$((i+1)); done
 if [ $i = 1 ]; then ffmpeg -loglevel error -y -i "$OUT/$1.png" -vf scale=${W:-432}:-1 -frames:v 1 "$OUT/sheet.png"; else ffmpeg -loglevel error -y "${a[@]}" -filter_complex "$f${l}hstack=inputs=$i" -frames:v 1 "$OUT/sheet.png"; fi; }
dump(){ $A shell "uiautomator dump /sdcard/u.xml >/dev/null 2>&1; cat /sdcard/u.xml"; }
texts(){ dump | grep -oE 'text="[^"]+"' | sed 's/text=//' | tr '\n' ' '; echo; }
bounds(){ dump | grep -oE "(text|content-desc)=\"$1\"[^>]*bounds=\"[^\"]*\"" | head -1 | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | tr -c '0-9\n' ' '; }
middle(){ set -- $1; echo $((($1+$3)/2)) $((($2+$4)/2)); }
# tapn taps a text that is on the screen, tapt also scrolls down to find it (not above a keyboard, that types)
tapn(){ local b n; for n in 1 2 3; do b=$(bounds "$1"); if [ -n "$b" ]; then $A shell input tap $(middle "$b"); sleep 1; return 0; fi; sleep 1; done; echo "NOT FOUND: $1"; return 1; }
tapt(){ local now last=; while :; do now=$(dump); [ "$now" = "$last" ] && break; last=$now
  if grep -qE "(text|content-desc)=\"$1\"" <<< "$now"; then tapn "$1"; return; fi
  $A shell input swipe 540 1500 540 700 250; sleep 0.8; done; echo "NOT FOUND: $1"; return 1; }
focus(){ $A shell dumpsys window | grep -E "mCurrentFocus" | sed "s/.*u0 //"; }
pin(){ $A shell input text 1234; $A shell input keyevent ENTER; sleep 3; }
# sql database query: reads a copy, because a query on the file itself makes a running app lose its latest changes
sql(){ $A shell "run-as $P sh -c 'mkdir -p cache/q; cp databases/$1* cache/q/; sqlite3 cache/q/$1 \"$2\"; rm -r cache/q'"; }
db(){ sql launcher_6_5_5.db "select screen,cellX,cellY,spanX,spanY,title,appWidgetId from favorites where container=-100 order by screen,cellY,cellX" | tr '\n' ';'; echo; }
# Fails if there was no crash, so a chain of commands can go on only after one
crash(){ $A logcat -d -b crash | grep -A25 "Process: app.ultimatelauncher"; }
eval "$1"
