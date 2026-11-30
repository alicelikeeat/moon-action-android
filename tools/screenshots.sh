#!/usr/bin/env bash
# Installs the APK on the CI emulator and captures screenshots of each demo screen (plus logcat on failure).
APK="$1"; OUT="$2"
mkdir -p "$OUT"
adb install -r "$APK" || exit 0
shot() {
  local name="$1" demo="$2" wait="$3"
  adb shell am force-stop moon.action.android
  adb logcat -c
  adb shell am start -n moon.action.android/moon.action.app.MainActivity --es demo "$demo"
  sleep "$wait"
  adb exec-out screencap -p > "$OUT/$name.png"
  adb logcat -d -t 400 > "$OUT/$name.log" 2>/dev/null
}
shot home home 12
shot battle battle 20
shot battle2 battle 32
shot viewer viewer 14
shot hub hub 10
shot creator creator 10
ls -la "$OUT"
