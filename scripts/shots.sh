#!/usr/bin/env bash
# Runs inside the CI emulator. Installs the debug APK, shows each screen with demo data
# (MainActivity --es shot <name>, debug builds only) and saves a screenshot of it.
# Also keeps the crash log for every screen, so a crash shows up as text and not a blank picture,
# and the frame times, so a scene that is too heavy shows up as a number.
# Usage: shots.sh main|fight|tablet. CI runs the parts side by side.
set -u
PART="${1:-main}"
PKG=com.screenless.app
OUT=shots
mkdir -p "$OUT"

# The emulator draws in software, so any call can crawl. None of them may hold up the rest.
adb() { timeout 40 "$(type -P adb)" "$@"; }

timeout 180 "$(type -P adb)" install -r apk/app-debug.apk || { echo "install failed" > "$OUT/INSTALL_FAILED_$PART.txt"; exit 0; }
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION || true
adb shell appops set $PKG GET_USAGE_STATS allow || true
adb shell wm size > "$OUT/device.txt" || true
# The emulator's own "isn't responding" pop-ups would cover the app and swallow every touch.
adb shell settings put global hide_error_dialogs 1 || true
# One that is already up stays up, so stop the launcher that raised it.
adb shell am force-stop com.google.android.apps.nexuslauncher || true

log() {
  adb logcat -d | grep -E "AndroidRuntime|FATAL EXCEPTION|com\.screenless" | tail -n 80 > "$OUT/log_$1.txt" || true
  adb shell dumpsys gfxinfo $PKG | grep -E "Total frames|percentile:|Number " | tr -s ' \n' ' ' | sed "s/^/$1: /" >> "$OUT/frames_$PART.txt" || true
  echo >> "$OUT/frames_$PART.txt"
}

# shot <name> <seconds to wait> [file name]
shot() {
  adb shell am force-stop $PKG
  adb logcat -c
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null || true
  adb shell am start -W -n $PKG/.MainActivity --es shot "$1" > /dev/null
  sleep "$2"
  adb exec-out screencap -p > "$OUT/${3:-$1}.png"
  log "${3:-$1}"
  echo "$(date +%T) ${3:-$1}"
  # Without this, a dead emulator would be asked forty more questions, each waiting for its time to run out.
  if [ "$(adb shell echo ok | tr -d '\r')" != ok ]; then
    echo "The emulator stopped answering after ${3:-$1}" | tee "$OUT/STOPPED_$PART.txt"
    exit 0
  fi
}

snap() { adb exec-out screencap -p > "$OUT/$1.png"; }
# Positions in the main part are for a 1080x2400 screen. NUM/DEN turns them into real pixels.
NUM=1; DEN=1
px() { echo $(($1 * NUM / DEN)); }
tap() { adb shell input tap "$(px "$1")" "$(px "$2")"; sleep "$3"; }
swipe() { adb shell input swipe "$(px "$1")" "$(px "$2")" "$(px "$3")" "$(px "$4")" "$5"; }

# The emulator draws in software and crashes when a scene animates on a tall phone screen. Still screens are fine
# at two thirds of the pixels (same layout), and the moving ones use a small, short phone, which has never crashed.
# That is also the tightest screen the app has to fit.
if [ "$PART" = main ]; then
  adb shell wm size 720x1600; adb shell wm density 280
  NUM=2; DEN=3
else
  adb shell wm size 720x1280; adb shell wm density 320
fi
sleep 4

if [ "$PART" = main ]; then
  shot onboard 6
  tap 540 2240 2; snap onboard_how
  tap 540 2240 2; snap onboard_baseline
  tap 540 2240 2; snap onboard_perms
  shot auth 6
  tap 540 1785 2; snap auth_error
  shot back 8
  shot journal 6
  shot pets 6; adb shell input swipe 360 1050 360 250 500; sleep 2; snap pets_more
  shot cards 6
  tap 198 1215 2; snap cards_sheet
  shot apps 14
  tap 540 1170 2; snap apps_sheet
  shot league 6
  tap 788 400 2; snap friends
  shot you 6
  tap 540 298 2; snap you_avatars
  shot you 5 you_top
  swipe 540 1900 540 200 300; sleep 1; swipe 540 1900 540 700 400; sleep 2; snap you_settings
fi

if [ "$PART" = fight ]; then
  shot mission 7
  shot night 7
  # Poke Moss, then the boss.
  shot home 7; tap 156 540 1; snap poke_moss
  tap 519 455 1; snap poke_boss
  # The fight, caught halfway and at the end, then the send-off.
  shot raid 4; sleep 10; snap raid_end
  shot ko 18; snap ko_restored
  shot hatch 5; tap 360 700 1; tap 360 700 1; tap 360 700 5; snap hatch_open
  shot grow 8
  shot crate 6; tap 360 640 1; tap 360 640 1; snap crate_up
  tap 360 640 1; tap 360 640 3; snap crate_open
  shot launch 6
  # The pack ceremony: drag across the top to tear it, then flip the first cards.
  shot pack 7
  # It closes again when let go too early, so the picture is taken while the finger is still moving.
  swipe 260 735 620 735 4000 & sleep 2; snap pack_half; wait
  swipe 120 560 620 560 600; sleep 3; snap pack_card_back
  tap 360 560 3; snap pack_card_front
  tap 360 560 1; tap 360 560 3; snap pack_card2
  log pack_flow
fi

if [ "$PART" = tablet ]; then
  # All of Home from top to bottom on the small phone.
  shot debt 8
  shot home 8 home_1
  for i in 2 3 4 5 6; do swipe 360 1000 360 250 700; sleep 4; snap home_$i; done
  # The same app on a tablet, both ways round.
  adb shell wm size 1200x1920; adb shell wm density 240; sleep 6
  shot home 8 tablet_home
  shot raid 12 tablet_raid
  adb shell wm size 1920x1200; sleep 6
  shot home 8 tablet_wide_home
  shot raid 12 tablet_wide_raid
  shot league 6 tablet_wide_league
  shot launch 6 tablet_wide_launch
  adb shell wm size reset; adb shell wm density reset
fi

cat "$OUT/frames_$PART.txt"
ls -la "$OUT"
