#!/usr/bin/env bash
# Runs inside the CI emulator. Installs the debug APK, shows each screen with demo data
# (MainActivity --es shot <name>, debug builds only) and saves a screenshot of it.
# Also keeps the crash log for every screen, so a crash shows up as text and not a blank picture.
set -u
PKG=com.screenless.app
OUT=shots
mkdir -p "$OUT"

adb install -r apk/app-debug.apk || { echo "install failed" > "$OUT/INSTALL_FAILED.txt"; exit 0; }
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell appops set $PKG GET_USAGE_STATS allow || true
adb shell wm size > "$OUT/device.txt" || true

shot() {
  local name="$1" wait="$2"
  adb shell am force-stop $PKG
  adb logcat -c
  adb shell am start -n $PKG/.MainActivity --es shot "$name" > /dev/null
  sleep "$wait"
  adb exec-out screencap -p > "$OUT/$name.png"
  adb logcat -d | grep -E "AndroidRuntime|FATAL EXCEPTION|com\.screenless" | tail -n 80 > "$OUT/log_$name.txt" || true
}

snap() { adb exec-out screencap -p > "$OUT/$1.png"; }
tap() { adb shell input tap "$1" "$2"; sleep "$3"; }

shot onboard 6
tap 540 2240 2; snap onboard_how
tap 540 2240 2; snap onboard_baseline
tap 540 2240 2; snap onboard_perms
shot auth 6
tap 540 1855 2; snap auth_error
shot home 7
shot debt 6
shot night 6
shot back 8
shot journal 6
shot cards 6
tap 198 1215 2; snap cards_sheet
shot apps 14
tap 540 1170 2; snap apps_sheet
shot league 6
shot you 6
tap 153 290 2; snap you_avatars

# The pack ceremony: show the pack, hold it to rip, then flip the first card.
shot pack 6
adb shell input swipe 540 1150 540 1150 2600
sleep 3
adb exec-out screencap -p > "$OUT/pack_card_back.png"
adb shell input tap 540 1100
sleep 2
adb exec-out screencap -p > "$OUT/pack_card_front.png"
adb shell input tap 540 1100
sleep 1
adb shell input tap 540 1100
sleep 2
adb exec-out screencap -p > "$OUT/pack_card2.png"
adb logcat -d | grep -E "AndroidRuntime|FATAL EXCEPTION|com\.screenless" | tail -n 80 > "$OUT/log_pack_flow.txt" || true

ls -la "$OUT"
