#!/usr/bin/env bash
# Runs on the CI emulator: install, open every screen, screenshot it, fail on a crash.
set -euo pipefail
trap 'echo "Failure on line $LINENO"; adb logcat -d -b crash > screens/crash.txt || true' ERR
adb wait-for-device
mkdir -p screens
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant app.admatai android.permission.POST_NOTIFICATIONS || true
adb logcat -c
for screen in chooser settings home running near released; do
  adb shell am force-stop app.admatai
  adb shell am start -W -n app.admatai/.MainActivity --es demo "$screen"
  sleep 6
  adb exec-out screencap -p > "screens/android-$screen.png"
done

# A short recording of the app in motion.
adb shell am force-stop app.admatai
adb shell am start -W -n app.admatai/.MainActivity --es demo chooser
adb shell screenrecord --time-limit 24 --bit-rate 6000000 /sdcard/app.mp4 &
recording=$!
sleep 3
adb shell am force-stop app.admatai
adb shell am start -W -n app.admatai/.MainActivity --es demo home
sleep 6
adb shell input tap 540 2070   # "finished meat"
sleep 4
adb shell input swipe 180 1640 870 1970 550   # move the water
sleep 2
adb shell input tap 540 915
sleep 3
adb shell am start -W -n app.admatai/.MainActivity --es demo running
sleep 2
adb shell input swipe 175 1510 900 1650 460
sleep 1
adb shell am start -W -n app.admatai/.MainActivity --es demo released
wait $recording || true
adb pull /sdcard/app.mp4 screens/android-app.mp4 || true

# The widget on the real home screen: pin it, tap it, watch it count.
tap() { # tap the first element whose text matches the pattern
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null || adb shell uiautomator dump /sdcard/ui.xml >/dev/null || true
  local xy
  xy=$(adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep -iE "text=\"($1)" | head -1 |
    sed -nE 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/p' |
    awk '{ print int(($1+$3)/2), int(($2+$4)/2) }' || true)
  [ -n "$xy" ] && adb shell input tap $xy
}
adb shell am force-stop app.admatai
adb shell am start -W -n app.admatai/.MainActivity --es demo pin
sleep 5
adb exec-out screencap -p > screens/android-widget-add.png
# uiautomator needs an idle screen and the app behind the dialog never is; fall back to the
# button's place on the pixel_6 profile.
if tap "add automatically|add to home|add$" || adb shell input tap 805 2190; then
  adb shell input keyevent KEYCODE_HOME
  sleep 6
  adb exec-out screencap -p > screens/android-widget-idle.png
  adb shell dumpsys appwidget | grep -A3 "app.admatai" > screens/widget.txt || true
  # A widget tap is a root click: find the widget by its bounds in the launcher and tap its center.
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null || adb shell uiautomator dump /sdcard/ui.xml >/dev/null || true
  xy=$(adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep 'resource-id="app.admatai:id/scene"' | head -1 |
    sed -nE 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/p' |
    awk '{ print int(($1+$3)/2), int(($2+$4)/2) }' || true)
  if [ -n "$xy" ]; then
    adb shell input tap $xy
    sleep 1.5
    adb exec-out screencap -p > screens/android-widget-popup.png
    sleep 6
    adb exec-out screencap -p > screens/android-widget-running.png
    adb shell am start -W -n app.admatai/.MainActivity --es demo running
    sleep 2
    adb shell input keyevent KEYCODE_HOME
    sleep 2
    adb exec-out screencap -p > screens/android-widget-water.png
    sleep 0.93
    adb exec-out screencap -p > screens/android-widget-wave.png
    adb shell screenrecord --size 720x1560 --time-limit 6 /sdcard/widget.mp4 || true
    adb pull /sdcard/widget.mp4 screens/widget.mp4 || true
    adb shell cmd statusbar expand-notifications
    sleep 2
    adb exec-out screencap -p > screens/android-notification.png
    adb shell cmd statusbar collapse
  fi
else
  echo "Could not find the launcher's add button" >&2
fi
adb logcat -d -b crash > screens/crash.txt
if grep -q "app.admatai" screens/crash.txt; then cat screens/crash.txt; exit 1; fi
