# Screenless on other devices

What works where, what is planned, and what stands in the way. Written December 2026.

| Device | State | What it does |
|---|---|---|
| Android phone | Works | The full game |
| Android tablet, foldable | Works, checked on an emulator only | The same app. Turns freely and uses two columns when it is wide enough |
| Windows laptop | First version, unsigned | Focus blocks, a tray icon, spots distracting apps and sites, gives a code for the phone |
| Mac | Builds, never run on a real Mac | The same app, but it can only recognise apps, not websites inside a browser |
| iPhone, iPad | Not started | Needs a different core rule and a paid Apple account held by an adult |

## The laptop

The phone app has no internet permission, on purpose: it is the simplest proof that nothing is uploaded. Without it, a phone cannot talk to a laptop over Wi-Fi either. So the two pass a **short code**, typed in once a day.

* You pick 15, 25, 50 or 90 minutes and start a block. A finished block keeps every minute. A broken one keeps half.
* A distracting app or site in front for 15 seconds ends the block. Moss pops up first and asks. A quick wrong click is fine.
* Each focus minute is worth half a locked phone minute, up to 180 a day. A day with at least 30 focus minutes and no more than 30 distracted ones pays 5 extra gems.
* The code holds the day, the minutes, the number of slips and a number from 1 to 31 that tells laptops apart. The same minutes are never paid twice, two laptops on one day both count, and yesterday's code stays up for one more day. It is not cheat-proof, and does not try to be.
* Only one copy runs at a time, so two windows cannot overwrite each other's minutes.
* It reads the name of the window in front, compares it to a short list and forgets it. Only totals are saved.

Limits: the laptop sees a page title, not what the page is about, so it cannot tell a lesson on YouTube from a gaming video. Any distraction can be switched off for that reason. The app is not signed, so Windows shows a warning the first time.

Possible later: an automatic link over Bluetooth, which needs no internet permission but does need testing on real hardware.

## Tablets

From Android 16, apps can no longer force portrait on screens 600dp and wider, so the layout has to work both ways. It does: at 700dp and up there is a side rail and a two-column Home. Phones stay upright.

Publishing on Google Play also needs the target raised to Android 16 (API 36). That is not done yet, because the app is installed directly for now.

## iPhone and iPad

Three facts decide this:

1. **An iPhone app cannot tell when the phone is locked.** "Locked minutes charge the game" cannot be copied.
2. **An iPhone app cannot read how long you used another app.** Apple keeps those numbers in a sealed box. An app can put a shield over other apps, and can be told when a limit is reached.
3. **It takes a paid account.** 99 US dollars a year, the holder must be an adult, and Apple has to approve the screen-time permission by hand.

So the iPhone version needs its own rule: **a sealed session**. You press start, the scroll apps you picked are shielded, and Moss fights until you break the seal. Damage is worked out from the start and end time.

What is ready: the rules, art, sounds and big scenes live in `shared/`, with nothing from Android in them, and already run on two platforms. The toolkit they are written in also runs on iPhone and iPad.

The order to do it in:

1. A parent opens the Apple developer account and asks for the Family Controls permission.
2. A tiny test app: pick apps, shield them, unshield them, on a real iPhone. Check that it works on a teenager's Apple account, which is not confirmed.
3. Only if that works, move the game over. The iPad gets the same app with the tablet layout.

## Sources

* [Android 16 large-screen changes](https://developer.android.com/about/versions/16/behavior-changes-16)
* [Android local network permission](https://developer.android.com/privacy-and-security/local-network-permission)
* [Google Play target API rules](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en)
* [Apple: no public way to read the lock state](https://developer.apple.com/forums/thread/69333)
* [Apple: Family Controls for individuals](https://developer.apple.com/videos/play/wwdc2022/110336/)
* [Apple: developer programme enrolment](https://developer.apple.com/support/enrollment/)
* [Compose Multiplatform supported platforms](https://kotlinlang.org/docs/multiplatform/supported-platforms.html)
