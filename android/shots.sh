#!/bin/bash
# Installs the demo build on the emulator and screenshots each screen (light and dark).
PKG=com.rtl.spendly.demo
adb install -r android/app/build/outputs/apk/demo/app-demo.apk
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
# Quiet, clean device for store screenshots: no system error dialogs, fixed status bar.
adb shell settings put global hide_error_dialogs 1
adb shell settings put secure anr_show_background 0
sleep 45
adb shell input keyevent KEYCODE_HOME
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4
adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile show -e datatype none -e level 4
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
mkdir -p shots
shot() { # mode screen [scroll]
  adb shell am force-stop $PKG
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null 2>&1
  adb shell am start -n $PKG/com.rtl.spendly.MainActivity --es screen "$2" > /dev/null
  sleep 12
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null 2>&1
  sleep 1
  adb exec-out screencap -p > "shots/$1-$2.png"
  if [ -n "$3" ]; then
    adb shell input swipe 540 1900 540 700 400; sleep 2
    adb exec-out screencap -p > "shots/$1-$2-2.png"
    adb shell input swipe 540 1900 540 700 400; sleep 2
    adb exec-out screencap -p > "shots/$1-$2-3.png"
  fi
}
adb shell cmd uimode night no
for s in welcome signin home spending plan insights you add editor ask categories; do
  case $s in home|insights) shot light $s scroll ;; *) shot light $s ;; esac
done
adb shell cmd uimode night yes
for s in home spending insights you; do shot dark $s; done
shot dark plan
adb logcat -d -s AndroidRuntime:E > shots/crashes.txt
