#!/usr/bin/env bash
# Runs on the CI emulator: install, open every screen, screenshot it, fail on a crash.
set -euo pipefail
mkdir -p screens
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant app.admatai android.permission.POST_NOTIFICATIONS || true
adb logcat -c
for screen in chooser home running released; do
  adb shell am force-stop app.admatai
  adb shell am start -W -n app.admatai/.MainActivity --es demo "$screen"
  sleep 6
  adb exec-out screencap -p > "screens/android-$screen.png"
done
adb shell cmd statusbar expand-notifications
adb shell am start -W -n app.admatai/.MainActivity --es demo running
adb shell cmd statusbar expand-notifications
sleep 3
adb exec-out screencap -p > screens/android-notification.png
adb logcat -d -b crash > screens/crash.txt
if grep -q "app.admatai" screens/crash.txt; then cat screens/crash.txt; exit 1; fi
