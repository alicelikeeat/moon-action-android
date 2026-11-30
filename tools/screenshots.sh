#!/usr/bin/env bash
# Installs the APK on the CI emulator and captures screenshots of each demo screen, with logcat + diagnostics.
APK="$1"; OUT="$2"
mkdir -p "$OUT"
adb install -r "$APK" 2>&1 | tee "$OUT/install.txt"
shot() {
  local name="$1" demo="$2" wait="$3"
  adb shell am force-stop moon.action.android
  adb logcat -c 2>/dev/null || true
  adb logcat -b crash -c 2>/dev/null || true
  adb shell am start -W -n moon.action.android/moon.action.app.MainActivity --es demo "$demo" 2>&1
  sleep "$wait"
  adb exec-out screencap -p > "$OUT/$name.png"
  {
    echo "== pid: $(adb shell pidof moon.action.android)"
    echo "== focus:"; adb shell dumpsys window 2>/dev/null | grep -E 'mCurrentFocus|mFocusedApp'
    echo "== crash buffer:"; adb logcat -b crash -d 2>&1
    echo "== app log:"; adb logcat -d 2>&1 | grep -iE 'moon|filament|AndroidRuntime|FATAL|DEBUG|libc|gltfio|Choreographer|ActivityManager|ActivityTaskManager' | tail -400
  } > "$OUT/$name.log" 2>&1
  echo "--- $name"; head -c 3000 "$OUT/$name.log"
}
shot home home 12
shot battle battle 20
shot battle2 battle 32
shot viewer viewer 14
shot hub hub 10
shot creator creator 10
ls -la "$OUT"
