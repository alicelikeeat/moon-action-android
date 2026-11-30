#!/usr/bin/env bash
# Installs the APK on the CI emulator and captures screenshots of each demo screen, with logcat + diagnostics.
APK="$1"; OUT="$2"
mkdir -p "$OUT"
adb install -r "$APK" 2>&1 | tee "$OUT/install.txt"
shot() {
  local name="$1" demo="$2" wait="$3" extra="$4"
  adb shell am force-stop moon.action.android
  adb logcat -c 2>/dev/null || true
  adb logcat -b crash -c 2>/dev/null || true
  adb shell am start -W -n moon.action.android/moon.action.app.MainActivity --es demo "$demo" $extra 2>&1
  sleep "$wait"
  adb exec-out screencap -p > "$OUT/$name.png"
  {
    echo "== pid: $(adb shell pidof moon.action.android)"
    echo "== focus:"; adb shell dumpsys window 2>/dev/null | grep -E 'mCurrentFocus|mFocusedApp'
    echo "== crash buffer:"; adb logcat -b crash -d 2>&1
    local pid; pid=$(adb shell pidof moon.action.android | tr -d '\r')
    echo "== app log (pid $pid):"
    if [ -n "$pid" ]; then adb logcat -d --pid="$pid" 2>&1 | grep -vE "CCodec|ReflectedParam|Codec2|MediaCodec|BufferPool|C2" | tail -300; else adb logcat -d 2>&1 | grep -iE 'moon|filament|AndroidRuntime|FATAL' | tail -200; fi
  } > "$OUT/$name.log" 2>&1
  echo "--- $name"; grep -E "Filament|MoonAction|FATAL|AndroidRuntime|E/|W/" "$OUT/$name.log" | grep -v "^== " | head -60
}
shot home home 12
shot battle battle 20
shot battle2 battle 32
shot viewer viewer 14
shot hub hub 10
shot creator creator 10
shot home_warm home 12
ls -la "$OUT"
