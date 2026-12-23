# What makes a screen-time game hard to put down (and what makes people quit it)

Research notes, December 2026. A second pass tried to disprove the main claims; rows marked * were not re-checked.
"Company" means the number was reported by the company itself and nobody outside checked it.

## The one rule

Success is **less time on the phone**, not more time in this app. So every hook has to pay out while the phone is
locked, and opening the app must never be worth anything by itself.

## What the evidence says

| Finding | Strength | Source |
|---|---|---|
| Short, repeated "checking" habits form when a reward is quick to get. In a 4-week study, reminders got people repeating an action but slowed it becoming automatic; cues tied to real events helped. | Moderate | Oulasvirta et al. 2012, doi:10.1007/s00779-011-0412-2; Stawarz, Cox, Blandford, CHI 2015 |
| Notifications delivered 3 times a day instead of all the time: less stress, more sense of control, fewer unlocks (37 vs 57 a day; the overall test was marginal; adult online workers in India). Removing them completely raised anxiety. | Moderate | Fitz et al. 2019, randomised trial, 237 people |
| A pause with a one-tap "back out" before a distracting app cut openings by 57% over 6 weeks. No control group for that figure, only completers counted, and one author made the app. | Moderate | Gruning, Riedel, Lorenz-Spreen 2023, PNAS |
| "When X happens, I will do Y" plans help people follow through (d = 0.65 in 2006; 0.27 to 0.66 across 642 tests in 2024). | Strong | Gollwitzer and Sheeran 2006; Sheeran et al. 2024 |
| Goals with built-in slack (7 days with 2 free misses) kept people going after a miss better than strict goals. | Moderate | Sharif and Shu 2017 and 2019 |
| A broken streak on display lowers later effort; less so when it can be repaired. | Moderate | Silverman and Barasch 2023, 7 studies |
| Of 54 gym programmes (61,293 people), the best one rewarded people for coming back after a miss. | Moderate | Milkman et al. 2021, Nature |
| * A 10-stamp card with 2 stamps already filled was finished more than an 8-stamp empty card (34% vs 19%). | Moderate | Nunes and Dreze 2006 |
| * Habits take about two months on average (range 18 to 254 days), not 21 days. Missing one day did not matter much. | Moderate | Lally et al. 2010; Singh et al. 2024 |
| Self-chosen limits cut targeted app use by 22 minutes a day over 12 weeks. | Strong | Allcott, Gentzkow, Song 2022 |
| Expected rewards can crowd out a person's own reasons; specific, honest praise helps. | Strong | Deci, Koestner, Ryan 1999, 128 experiments |
| Separating the streak from the daily goal (one lesson keeps it) raised day-14 retention by 3.3%. | Company | Duolingo blog |
| * Guilt and neediness from a companion buy attention now and make people want to quit. | Moderate | De Freitas et al. 2025 working paper on AI companion farewells; not tested on game mascots |

## What we built from it

| Feature | Why |
|---|---|
| Moss goes on trips while the phone is locked; you find out what he brought when you unlock | Curiosity that only staying away can satisfy. Longer locks pay more than several short ones |
| Travel journal of 16 places | A long collection goal with blanks to fill |
| Daily flame with a goal you choose, and 2 rest days a week | Streak with slack |
| Weekly trail card, 2 of 7 stamps free | Head start and a fresh start every Monday |
| Comeback lock after a slip | Gives a reason to return to the lock instead of giving up |
| Countdown with a "Go home" button before a slip | A chance to back out while it still counts |
| Lock plan (homework, meals, bedtime) | If-then plan |
| A dream in the morning after a phone-free night | Rewards sleep instead of only punishing night use |
| Time-got-back total and daily phone-on chart | Visible progress that never goes down |
| No pings for pack upgrades or streaks; Screenless itself earns nothing | Stops the app pulling the phone back out |
| Pack odds and pity counters on screen | Honest about chance |

## Left out on purpose

* Daily login rewards: they pay for opening the app.
* Paid packs, timed offers, expiring cards: gambling-like and pressure designs, poor fit for teenagers and for
  Play Store policy.
* Guilt or "I miss you" messages from Moss.

## Open questions

* **Should a slip still delete a ready pack?** Research on broken streaks suggests keeping earned packs would lose
  fewer players. It would also weaken the stakes. Not changed.
* Nobody has tested card rewards against screen time in teenagers. The measure that matters is phone-on time per day,
  which the app now charts.
* A home-screen widget is the next likely win (Duolingo says it helps but publishes no number).
