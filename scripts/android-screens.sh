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
sleep 1
adb shell input tap 845 667
sleep 1
adb shell input tap 848 925
sleep 1
adb shell input keyevent KEYCODE_BACK
sleep 1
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
# This workflow always runs a fresh Pixel 6 at 1080x2400. Animated widgets
# keep UIAutomator busy, so use the launcher's known button and first slot.
adb shell am force-stop app.admatai
adb shell am start -W -n app.admatai/.MainActivity --es demo pin
sleep 5
adb exec-out screencap -p > screens/android-widget-add.png
adb shell input tap 804 2195
sleep 3
adb shell input keyevent KEYCODE_HOME
sleep 5
adb exec-out screencap -p > screens/android-widget-idle.png
adb shell dumpsys appwidget > screens/widget.txt
grep -q 'provider=ProviderId.*app.admatai' screens/widget.txt
adb shell input tap 216 524
sleep 1.5
adb exec-out screencap -p > screens/android-widget-popup.png
sleep 4
adb exec-out screencap -p > screens/android-widget-running.png
adb shell run-as app.admatai cat shared_prefs/state.xml | grep -Eq 'name="start" value="[1-9]'
prefs=$(adb shell run-as app.admatai cat shared_prefs/state.xml)
start=$(echo "$prefs" | sed -nE 's/.*name="start" value="([0-9]+)".*/\1/p')
end=$(echo "$prefs" | sed -nE 's/.*name="end" value="([0-9]+)".*/\1/p')
test "$((end-start))" = 21600000
adb shell am start -W -n app.admatai/.MainActivity --es demo running
sleep 2
adb shell input keyevent KEYCODE_HOME
sleep 3
adb exec-out screencap -p > screens/android-widget-water.png
sleep 0.93
adb exec-out screencap -p > screens/android-widget-wave.png
adb shell screenrecord --size 720x1560 --time-limit 6 /sdcard/widget.mp4 || true
adb pull /sdcard/widget.mp4 screens/widget.mp4 || true
adb shell cmd statusbar expand-notifications
sleep 2
adb exec-out screencap -p > screens/android-notification.png
adb shell cmd statusbar collapse
adb logcat -d -b crash > screens/crash.txt
if grep -q "app.admatai" screens/crash.txt; then cat screens/crash.txt; exit 1; fi
