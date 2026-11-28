# 16. Four skills, an overall level and a total level, on a curve that doubles every 14 levels

**Decision.**

- **Skills.** Every exercise in the catalog belongs to one of four skills: Push, Pull, Legs, Core
  (`exercise.skill`). The XP of a set is earned in the skill of its exercise, and each skill has its
  own level.
- **Overall level.** All XP a player has, from any source, also counts towards one overall level.
  It is the level on the level card, and ranks are named stretches of it (Novice from 1, Bronze
  from 10, … Legend from 99).
- **Total level.** The four skill levels added up, as in RuneScape. It costs nothing to keep and is
  shown on Progress.
- **The curve** is RuneScape's formula with other constants. Overall: `base 1400, doubling 14,
  divisor 4`. Skills: `base 470`, the same doubling and divisor, so a skill level costs a third of
  an overall level.
- **What a workout pays.** A set is worth 100 XP from 6 reps or 30 seconds, a share of that when it
  is shorter, never less than a quarter. The first 6 sets of an exercise and the first 30 of a
  workout pay in full, the next 4 and 15 half, further sets nothing. The weight on the bar does not
  count.
- All of these numbers are version 1 of `progression_rules`, one JSON document per version. A
  ledger row names the version that set its amount.
- **Levels are not stored.** The backend keeps XP totals and works a level out from the XP with the
  rules in force.

**Why.** Skills give quests their natural prerequisites ("Legs 30") and show a player what they
neglect. Four of them, not one per muscle group, so that each still moves after an ordinary session.
An overall level on top is needed anyway: XP that belongs to no skill (quest rewards, from section 7)
has to count somewhere, and the level card needs one number.

The constants came from the balancing simulator (`./gradlew simulateProgression`), which plays three
kinds of player through a set of rules. The target was a player who trains three or four times a week
reaching overall 99 after about three years.

RuneScape's own constants (300, 7, 4) cannot do that for a gym. In RuneScape the XP earned per hour
grows enormously with level; in a gym a session is worth about the same in year three as in week
one. With a doubling every 7 levels and XP scaled to reach 99 in about three years, the first workout
lands on level 35, the first week on level 45 and the third month on level 73, and the other two
years and nine months are spent on the last 26 levels. Doubling every 14 levels spreads the levels
over the years:

| After | Casual (2 a week) | Consistent (3-4 a week) | Obsessive (6 a week) |
|---|---|---|---|
| The first session | level 4 | level 5 | level 7 |
| 1 week | 6 | 11 | 26 |
| 1 month | 17 | 30 | 49 |
| 3 months | 31 | 50 | 71 |
| 6 months | 42 | 63 | 85 |
| 1 year | 55 | 77 | 99 |
| 2 years | 68 | 91 | 113 |
| 3 years | 76 | 99 | 121 |

The consistent player's skills are at 93 when the overall level reaches 99, and the first skill
reaches 99 after 3.9 years: a skill 99 is the longer goal. Their total level after three years is
370 of the 396 that four 99s make.

Levels are not stored because they are a function of XP and the curve. A stored level would have to
be rewritten for every player whenever the curve is tuned, and would be wrong until it was.

**Consequence.**

- Level 92 is 71% of the way to 99 in XP, not half as in RuneScape. That property belongs to the
  doubling of 7 and was given up for the pacing.
- The obsessive player reaches 99 after a year. Nothing in section 4 slows them down except the
  diminishing returns inside a workout; a day of several workouts pays for each. The daily cap is
  section 5's.
- XP does not follow the weight lifted or the player's own baseline yet, as
  [decision 7](0007-trust-model.md) asks. That needs the per-player history section 5 builds for its
  plausibility rules, and belongs with them. Until then a set of 6 reps pays the same whatever was
  on the bar, which also means typing in a bigger number earns nothing.
- New numbers are a new row in `progression_rules`, added by a migration, and the same JSON in
  `backend/src/test/resources/progression/rules.json`, which is what the simulator plays. A test
  fails when the two differ. Rules already in the table are never edited.
- XP earned under old rules keeps its amount. A changed curve moves everybody's level at once,
  up or down, the moment the new rules are in force.
- `training` owns which skill an exercise trains, because it is a fact of the catalog. Moving an
  exercise to another skill is a migration and does not move XP already earned.
- The app never computes a level. It shows `level`, `xpIntoLevel` and `xpForLevel` as the backend
  sends them.
