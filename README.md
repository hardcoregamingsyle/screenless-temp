# Screenless

**Make yourself Screenless.**
An Android game that turns your off-screen time into card packs. Lock your phone to charge a pack. Open a scroll app and you lose it.

Native Android, Kotlin + Jetpack Compose. Minimum Android 9 (API 28).

## The rules (all numbers live in `engine/Rules.kt`)

| What you are doing | Charge |
|---|---|
| Phone locked or off | **+1 / min** |
| Phone on but calm (home, lock screen, a whitelisted app) | **+0.5 / min** |
| In a non-whitelisted app | **−2 / min** |
| ...for more than 15 seconds | **Slip:** charge wipes to 0, tiers gone, and if you had little or none you drop at least **−30** into debt. Your streak resets. |
| Sleep Shield: 10 PM until your first pick-up at or after 4 AM | Locked phone earns nothing. Phone on costs **−2 / min** (whitelisted or idle) or **−4 / min** (non-whitelisted app). |

* **Packs:** 45 charge = Basic. Every +30 upgrades it: Rare (75), Epic (105), Mythic (135). Charge is capped at 135. Debt floors at −120.
* **Hourly streak:** grows every full hour without a slip. Milestones pay gems. The streak sets an XP multiplier (up to ×2).
* **Cards:** 63 cards across 7 powers (Solar, Wind, Hydro, Terra, Flora, Volt, Lunar), 4 rarities, 3 finishes (Standard, Foil, Holo). Rare and up carry a serial number. Own 3 / 6 / 9 of a power to unlock its perk.
* **Gatekeeper:** reads an installed app's APK on the phone and whitelists it if it looks like a tool, not a time sink. It is a rule-based scorer, not a neural network, and nothing is uploaded.
* **League:** weekly XP race against NPC rivals. Real online leagues need a server (not built yet).
* **Shop:** Streak Freeze, Charge Guard, hats for Tuft. No real money anywhere. Packs can only be earned.

## How tracking works

Android keeps its own log of screen on/off, lock screen and which app is in front (needs the **Usage Access** permission). Screenless replays that log, so it stays correct even if the phone kills the app. A foreground service checks every 3 s while the screen is on, so a slip is caught at 15 s; it sleeps while the screen is off. A 15-minute worker and inexact alarms are the backup.

The Sleep Shield uses the phone's timezone and cross-checks it against a rough last-known longitude (coarse location permission, optional), so changing the phone's timezone can't dodge it.

## Build

Open this folder in Android Studio and press Run, or from a terminal with Gradle 8.9 and JDK 17:

```
gradle testDebugUnitTest assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. The debug build includes a **Test Lab** (You tab) to add charge, gems and shards without waiting. Release builds don't.

GitHub Actions (`.github/workflows/build.yml`) runs the tests and builds the APK on every push.

## Layout

```
app/src/main/java/com/screenless/app/
  engine/   pure game logic (no Android): Rules, Engine, Packs, League, Quests, Actions, Gatekeeper
  data/     models, card catalog, JSON store
  track/    usage log reader, service, worker, alarms, notifications
  ui/       Compose screens, mascot, card art, pack opening, haptics
app/src/test/  unit tests for the engine, packs and Gatekeeper
```

## Not done yet

* Real online leagues and friends (needs a server).
* Card battles. The cards have Might and Calm stats, ready for it.
* Sounds.
* Play Store listing assets and a release signing key.
