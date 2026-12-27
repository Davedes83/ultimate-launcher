#!/usr/bin/env bash
# Starts the emulator without a window and stays in the foreground. Stop it with: adb -e emu kill
source "$(dirname "$0")/env.sh"
exec "$ANDROID_HOME/emulator/emulator" -avd ultimate -no-window -no-audio -no-boot-anim -no-snapshot -memory 3072 -cores 4 -gpu "${GPU:-swiftshader_indirect}" > "$OUT/emulator.log" 2>&1
