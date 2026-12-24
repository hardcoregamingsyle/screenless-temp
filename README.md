# Screenless

**Make yourself Screenless.**
An Android game you play by not looking at your phone. Lock it and Moss the sloth goes off to fight the eight tricks that feeds use to keep you scrolling. Unlock it and watch what he did.

Kotlin + Compose. Android 9 (API 28) and up, phones and tablets, with a companion app for Windows and Mac. Other devices: [docs/devices.md](docs/devices.md).

## The rules (all numbers live in `engine/Rules.kt`)

| What you are doing | Charge |
|---|---|
| Phone locked or off | **+1 / min** |
| Phone on but calm (home, lock screen, an allowed app) | **+0.5 / min** |
| Looking at Screenless itself | nothing |
| In a distracting app | **-2 / min** |
| ...for more than 15 seconds | **Slip:** charge wipes to 0, tiers gone, and if you had little or none you drop at least **-30** into debt. Your streak resets. |
| Sleep Shield: 10 PM until your first pick-up at or after 4 AM | Locked phone earns nothing. Phone on costs **-2 / min** (allowed or idle) or **-4 / min** (distracting app). |

* **Packs:** 45 charge = Basic. Every +30 upgrades it: Rare (75), Epic (105), Mythic (135). Charge is capped at 135. Debt floors at -120.
* **Hourly streak:** grows every full hour without a slip. Milestones pay gems. The streak sets an XP multiplier (up to x2).
* **The raid:** every locked minute hits the current boss: 1 a minute, 1.5 after half an hour, 2 after an hour. Your three strongest cards add damage. Each of the 8 bosses is one real trick (random buzzes, autoplay, endless scroll...) and beating it brings a piece of the valley back in colour. Bosses never heal and nothing expires.
* **The fight is yours to throw:** when you unlock, every tap throws a hit and the last one is about timing. That part is for show: the damage was settled by how long the phone was locked, and left alone the fight plays by itself.
* **The egg:** there is always one in the valley, and only locked minutes warm it (10 for the first, then 30, 60, 90 and 120; a phone-free night adds 30). Its colour gives away the power. What is inside was settled when it was laid, so it can't be re-rolled, and the odds are printed. It hatches into a pet that lives in the valley, grows up after 3 more locked hours and turns golden after 15. Pets never get hungry, sad or cold, and give no advantage.
* **Call it:** say how long you will be gone before you lock. Make it and hits land 25% harder. Miss it and nothing is lost. Only calls that fit in before 10 PM are offered, and one cut a few minutes short by bedtime still counts.
* **First evening:** the first mission is 60 seconds and always wins a Rare or better card. The next three trips only need 5 minutes.
* **Trips and crates:** an unbroken lock of 15, 30, 60 or 120 minutes takes Moss that far, and he drags home a wood, silver, gold or crystal crate. The crate depends on time alone. Inside are gems, shards, sometimes a card, and a page for the travel journal (16 places). Past 2 hours the reward keeps growing until 4, and bedtime (10 PM) ends the trip.
* **Daily flame:** one unbroken lock of your chosen length (30, 45, 60 or 90 minutes) lights the day. 2 rest days a week are used for you. A harder goal starts now, an easier one tomorrow.
* **Trail card:** 7 stamps a week, 2 free. 5 flame days fill it for a guaranteed Epic card.
* **Comeback:** after a slip, 30 locked minutes within 6 hours returns half the lost charge and your streak. Once a day.
* **Night:** leave the phone alone through the Sleep Shield (5 minutes of screen time allowed) and Moss brings a dream.
* **Moss steps in (optional):** with Android's "display over other apps" permission, Moss covers a scroll app as it opens and asks if you meant to. Turning back hits the boss, up to 3 times a day. "Carry on" always works.
* **Rescue countdown:** when a distracting app opens, a notification counts down the grace time with a GO HOME button.
* **Quiet on purpose:** pack upgrades and streak milestones don't buzz. Finished quests are paid at midnight even if you never tap them. Why: [docs/habit-research.md](docs/habit-research.md) and [docs/brain-research.md](docs/brain-research.md).
* **Cards:** 63 creatures across 7 powers (Solar, Wind, Hydro, Terra, Flora, Volt, Lunar), 4 rarities, 3 finishes (Standard, Foil, Holo). Rare and up carry a serial number. Own 3 / 6 / 9 of a power to unlock its perk.
* **App checker:** every launcher app is checked automatically, on the phone, with nothing uploaded. **Every app is either Allowed or Blocked. There is no "not sure".** It works in three steps:
  1. *Known by name.* Banks, UPI apps, Spotify, YouTube Music, AI assistants, messengers, browsers and food/grocery apps are allowed. YouTube, Instagram, TikTok, games, shopping, trading, news and Discord-style communities are blocked.
  2. *Read the app.* Its declared category, the words in its name and its screen titles ("Transfer money"), the permissions it asks for, whether it has a lock-screen media player, a game engine, ad networks. Each clue votes. A plain "feed" or chat screen is **not** held against an app.
  3. *Close call or no clues? Read the code.* The checker opens the app's own `classes.dex` files and lists the kits inside: game engines, UPI and bank-security kits, maps, video players plus ad networks. If it is still too close, the side with clearly stronger evidence wins and a **tie goes to Allowed**, because blocking a tool wipes a player's charge while allowing an app costs little. An app with no clues and no red flags is treated as a plain tool.
  The player can flip any app in one tap in the Apps tab. It is a rule-based reader, **not** an AI model. A real AI step would need the `INTERNET` permission, a server holding an API key, and would send app names off the phone, so it is not built in.
* **League:** weekly XP race against characters (not real people). Real online leagues need a server.
* **Friends:** real people, on their own board. Everyone sends a short code with their week in it. No server, no accounts.
* **Laptop:** focus blocks on the computer hit the boss at half strength, carried over by a code.
* **Feel:** 31 sounds (made by `design/make_sounds.py`), vibration in three grades depending on the phone's motor, and switches for sound, vibration, motion and the step-in in the You tab.
* **Shop:** Streak Freeze, Charge Guard, hats for Moss. No real money anywhere. Packs can only be earned.
* **Moss** is the app's mascot (a sloth). The player's own profile picture is one of 12 separate characters.

## Accounts

* **Email:** sign up and log in work now. The account lives **on this phone only** (the password is stored as a salted PBKDF2 hash, never in plain text). There is no server, so it does not sync to a second phone.
* **Google:** built on Android's Credential Manager, but it stays switched off until the owner adds a Google Cloud client. Four steps:
  1. In Google Cloud Console, make a project and an **OAuth consent screen**.
  2. Create an OAuth client of type **Android**: package `com.screenless.app`, SHA-1 `D1:A6:73:68:C9:38:F2:65:27:06:49:01:56:AA:76:AE:E2:CA:61:BB` (the committed debug key in `app/debug.keystore`, so every build has the same one).
  3. Create a second OAuth client of type **Web application**. Copy its client ID.
  4. Give that ID to the build: a GitHub repository **variable** named `GOOGLE_WEB_CLIENT_ID`, or `-PGOOGLE_WEB_CLIENT_ID=...` locally.

  The Google ID token is trusted on the phone. Nothing verifies it on a server, because there is no server yet.

## How tracking works

Android keeps its own log of screen on/off, lock screen and which app is in front (needs the **Usage Access** permission). Screenless replays that log, so it stays correct even if the phone kills the app. A foreground service checks every 3 s while the screen is on, so a slip is caught at 15 s; it sleeps while the screen is off. A 15-minute worker and inexact alarms are the backup.

The Sleep Shield uses the phone's timezone and cross-checks it against a rough last-known longitude (coarse location permission, optional), so changing the phone's timezone can't dodge it.

## Build

Open this folder in Android Studio and press Run, or from a terminal with Gradle 8.9 and JDK 17:

```
gradle :app:testDebugUnitTest :app:assembleDebug
gradle :desktop:run
```

The APK lands in `app/build/outputs/apk/debug/`. The debug build includes a **Test Lab** (You tab) to add charge, gems and shards without waiting. Release builds don't.

GitHub Actions (`.github/workflows/build.yml`) runs the tests, builds the APK, then starts a virtual phone and saves a screenshot of every screen on a phone, a small phone and a tablet (the `screenshots-*` artifacts). It also draws the big scenes without a phone (`scenes`) and builds the laptop app (`screenless-windows`, `screenless-macos`). A debug build started with `--es shot <name>` shows demo data for one screen; the names are in `scripts/shots.sh`.

## Art

All art is vector, drawn in code, with no image files and no emoji. The sources are in `design/` (Moss, 8 bosses, the valley, 64 icons, 63 creatures, 12 avatars). `node design/emit.js` turns them into `shared/.../ui/ArtData.kt`; `node design/emit_res.js` rebuilds the launcher icon.

## Layout

```
shared/     used by the phone and the laptop, nothing from Android in it
  src/.../engine/  the rules: Rules, Engine, Raid, Nest, Adventures, Packs, League, Quests, Actions, Codes
  src/.../data/    models and the card catalog
  src/.../ui/      Moss, bosses, the valley, eggs and pets, the fight, the send-off, particles, sound and touch
  res/raw/         the sounds
app/src/main/java/com/screenless/app/
  engine/   the app checker: AppKnowledge, Gatekeeper, DexReader
  data/     the JSON store
  track/    usage log reader, service, worker, alarms, notifications, automatic app scan
  auth/     email accounts, Google sign-in
  ui/       the screens, card art, pack opening, homecoming, the pet book, step-in
app/src/test/  unit tests for the engine, raid, codes, packs, app checker and accounts
desktop/   the laptop app
design/    the art sources
```

## Not done yet

* Real online leagues, and accounts that sync between phones (all need a server).
* Card battles. The cards have Might and Calm stats, ready for it.
* iPhone and iPad. See [docs/devices.md](docs/devices.md) for what stands in the way.
* A home-screen widget.
* Play Store listing assets and a release signing key.
