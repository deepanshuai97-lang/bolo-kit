#!/usr/bin/env bash
# Installs the demo on a running phone simulator (or a real phone over USB),
# opens it, and saves how long the Hindi model took to load and how much memory the app used.
set -euo pipefail
APK=demo/build/outputs/apk/debug/demo-debug.apk
OUT=${1:-phone-test-results.txt}

adb wait-for-device
echo "Phone memory: $(adb shell cat /proc/meminfo | head -1)" | tee "$OUT"
echo "Android version: $(adb shell getprop ro.build.version.release)" | tee -a "$OUT"
adb install -r "$APK"
adb logcat -c
adb shell am start -W -n dev.bolokit.demo/.MainActivity | tee -a "$OUT"

# Wait up to 3 minutes for the model to be unpacked and loaded.
for _ in $(seq 1 90); do
  if adb logcat -d -s BoloKit:I | grep -q "model ready"; then break; fi
  sleep 2
done
adb logcat -d -s BoloKit:* AndroidRuntime:E | tee -a "$OUT"
adb shell dumpsys meminfo dev.bolokit.demo | grep -E "TOTAL|Native Heap" | tee -a "$OUT"
grep -q "model ready" "$OUT" || { echo "Model did not load"; exit 1; }
