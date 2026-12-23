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

log() {
  adb logcat -d | grep -E "AndroidRuntime|FATAL EXCEPTION|com\.screenless" | tail -n 80 > "$OUT/log_$1.txt" || true
  adb shell dumpsys gfxinfo $PKG | grep -E "Total frames|percentile:|Number " | tr -s ' \n' ' ' | sed "s/^/$1: /" >> "$OUT/frames_$PART.txt" || true
  echo >> "$OUT/frames_$PART.txt"
}

# shot <name> <seconds to wait> [file name]
shot() {
  adb shell am force-stop $PKG
  adb logcat -c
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
tap() { adb shell input tap "$1" "$2"; sleep "$3"; }

# At its exact native size the emulator locks up for good as soon as an app animates without a pause.
# Two pixels narrower makes it take another path for drawing, and the layout is the same.
if [ "$PART" != tablet ]; then adb shell wm size 1078x2400; sleep 4; fi

if [ "$PART" = main ]; then
  shot onboard 6
  tap 540 2240 2; snap onboard_how
  tap 540 2240 2; snap onboard_baseline
  tap 540 2240 2; snap onboard_perms
  shot auth 6
  tap 540 1855 2; snap auth_error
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
  shot you 5 you_top
  adb shell input swipe 540 1900 540 200 300; sleep 1; adb shell input swipe 540 1900 540 700 400; sleep 2; snap you_settings
  # Last, because scrolling the busiest screen is what the emulator copes with worst.
  shot debt 6
  shot home 7
  adb shell input swipe 540 1900 540 700 400; sleep 4; snap home_2
  adb shell input swipe 540 1900 540 500 400; sleep 4; snap home_3
fi

if [ "$PART" = fight ]; then
  shot mission 6
  shot night 6
  # Poke Moss, then the boss.
  shot home 5 poke; tap 200 780 1; snap poke_moss
  tap 760 720 1; snap poke_boss
  # The fight, caught halfway and at the end, then the send-off.
  shot raid 3; sleep 6; snap raid_end
  shot ko 9; tap 540 1200 3; snap ko_restored
  shot crate 5; tap 540 1200 1; tap 540 1200 1; snap crate_up
  tap 540 1200 1; tap 540 1200 3; snap crate_open
  shot launch 6
  # The pack ceremony: drag across the top to tear it, then flip the first cards.
  shot pack 6
  adb shell input swipe 250 1090 540 1090 500; sleep 1; snap pack_half
  adb shell input swipe 200 1090 900 1090 600
  sleep 3; snap pack_card_back
  tap 540 1100 3; snap pack_card_front
  tap 540 1100 1; tap 540 1100 3; snap pack_card2
  log pack_flow
fi

if [ "$PART" = tablet ]; then
  # A small, short phone first: the tightest screen the app has to fit.
  adb shell wm size 720x1280; adb shell wm density 320; sleep 4
  shot home 8 small_home
  adb shell input swipe 360 1000 360 300 400; sleep 4; snap small_home_2
  adb shell input swipe 360 1000 360 300 400; sleep 4; snap small_home_3
  shot raid 9 small_raid
  shot ko 9 small_ko; tap 360 640 3; snap small_ko_restored
  shot pack 6 small_pack
  adb shell input swipe 120 560 620 560 600; sleep 3; snap small_pack_back
  tap 360 560 3; snap small_pack_front
  # The same app on a tablet, both ways round.
  adb shell wm size 1600x2560; sleep 4
  shot home 8 tablet_home
  shot raid 9 tablet_raid
  adb shell wm size 2560x1600; sleep 4
  shot home 8 tablet_wide_home
  shot raid 9 tablet_wide_raid
  shot league 6 tablet_wide_league
  shot launch 6 tablet_wide_launch
  adb shell wm size reset; adb shell wm density reset
fi

cat "$OUT/frames_$PART.txt"
ls -la "$OUT"
