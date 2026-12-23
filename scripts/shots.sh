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
shot mission 6
shot home 7
adb shell input swipe 540 1900 540 700 400; sleep 2; snap home_2
adb shell input swipe 540 1900 540 500 400; sleep 2; snap home_3
# Poke Moss, then the boss.
shot home 5; tap 200 780 1; snap poke_moss
tap 760 720 1; snap poke_boss
# The fight, caught halfway and at the end, then the send-off.
shot raid 3; sleep 6; snap raid_end
shot ko 9; tap 540 1200 3; snap ko_restored
shot crate 5; tap 540 1200 1; tap 540 1200 1; snap crate_up
tap 540 1200 1; tap 540 1200 3; snap crate_open
shot launch 6
shot debt 6
shot night 6
shot back 8
shot journal 6
shot cards 6
tap 198 1215 2; snap cards_sheet
shot apps 14
tap 540 1170 2; snap apps_sheet
shot league 6
adb shell input swipe 540 1900 540 300 400; sleep 2; snap friends
shot you 6
tap 153 290 2; snap you_avatars
shot you 5; adb shell input swipe 540 1900 540 200 300; sleep 1; adb shell input swipe 540 1900 540 700 400; sleep 2; snap you_settings

# The pack ceremony: drag across the top to tear it, then flip the first cards.
shot pack 6
adb shell input swipe 250 1090 540 1090 500; sleep 1; snap pack_half
adb shell input swipe 200 1090 900 1090 600
sleep 3; snap pack_card_back
tap 540 1100 3; snap pack_card_front
tap 540 1100 1; tap 540 1100 3; snap pack_card2
adb logcat -d | grep -E "AndroidRuntime|FATAL EXCEPTION|com\.screenless" | tail -n 80 > "$OUT/log_pack_flow.txt" || true

# The same app on a tablet, both ways round.
for f in home raid league launch; do cp "$OUT/$f.png" "$OUT/phone_$f.png"; done
adb shell wm size 1600x2560; adb shell wm density 320; sleep 4
shot home 8; mv "$OUT/home.png" "$OUT/tablet_home.png"
shot raid 9; mv "$OUT/raid.png" "$OUT/tablet_raid.png"
adb shell wm size 2560x1600; sleep 4
shot home 8; mv "$OUT/home.png" "$OUT/tablet_wide_home.png"
shot league 6; mv "$OUT/league.png" "$OUT/tablet_wide_league.png"
shot launch 6; mv "$OUT/launch.png" "$OUT/tablet_wide_launch.png"
adb shell wm size reset; adb shell wm density reset

ls -la "$OUT"
