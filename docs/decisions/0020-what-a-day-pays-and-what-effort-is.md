# 20. A day of workouts pays 4,500 XP at most, light sets pay less, and a workout typed in afterwards pays half

Version 2 of the progression rules. It answers the three questions the roadmap left for section 5.

**Decision.**

- **The day's limit covers workouts only.** The XP that the workouts of one day earn is laid end to
  end: the first 3,000 pays in full, the next 3,000 at half, and anything beyond pays nothing. A
  day of workouts therefore pays 4,500 XP at most. XP from any other source is neither counted nor
  limited, so a quest that took months can pay out in full on the day it completes.
- **XP follows the player's own baseline downwards only.** From the third workout with an exercise
  (when integrity has a baseline for it, [decision 19](0019-a-workout-is-assessed-before-it-is-paid.md)),
  a set at 60% of the baseline or more pays in full. Below that it pays in proportion, never less
  than a quarter. A set above the baseline pays exactly what a set at the baseline pays.
- **The limit is not there to slow anyone who really trains.** The obsessive player still reaches
  level 99 after about a year.
- **Logging afterwards pays half, too late pays nothing.** A workout that integrity reports as
  logged afterwards keeps half of what its sets earn; one that arrived more than a week late keeps
  none.
- **The day is the UTC day** of the moment the workout counts as done.
- All of it is `workout.effort`, `workout.afterwardsShare` and `day` in version 2 of
  `progression_rules`. Curves, ranks and the XP of a set are unchanged from version 1.

**Why.**

*Workouts only.* The limit exists because a workout is typed in by the player and ten of them can
be typed in on one day. A quest reward is paid for something the backend counted over weeks, and a
video-verified one was looked at by a person. Putting those under the same limit would mean a
milestone pays nothing because the player also trained that day.

*Downwards only.* [Decision 7](0007-trust-model.md) asked for XP that follows effort relative to
the player's own baseline. The baseline is whatever the player typed. If beating it paid more, the
game would pay for typing bigger numbers, which is the one thing
[decision 16](0016-skills-levels-and-the-first-numbers.md) was careful not to do. Paying less for
sets far below it has no such problem: nobody gains by lying, and thirty sets with an empty bar no
longer pay like thirty working sets. Progress itself is rewarded where it can be checked: PRs
(section 8) and quests (section 7).

60% is low on purpose. Measured the way integrity measures it, a working set of five at 80% of a
one-rep maximum comes out at 93% of the baseline, an easy set of ten at 65% comes out at 87%, and a
deload week at 60% for eight at 76%. All of those pay in full. What falls under the line is a real
warm-up: ten reps at 40% come out at 53%.

*Not a brake.* A limit low enough to slow the player who trains six long sessions a week would
start below 3,000 XP, which is one long session. It would cut the honest long workout to get at the
dishonest second and third. What paces the obsessive player is what
[decision 16](0016-skills-levels-and-the-first-numbers.md) already set: the diminishing returns
inside a workout. The balancing simulator, with the limit in place:

| Player | A day earns | A day pays | Overall 99 after |
|---|---|---|---|
| Casual (2 a week, 12 sets) | 1,175 | 1,175 | not within 6 years |
| Consistent (3-4 a week, 18 sets) | 1,675 | 1,675 | 3.0 years |
| Obsessive (6 a week, 32 sets) | 2,975 | 2,975 | 1.0 years |
| Two-a-day (6 days, two sessions of 22 sets) | 4,350 | 3,675 | 0.8 years |
| Grinder (every day, three sessions of 32 sets) | 8,925 | 4,500 | 0.6 years |

The first three are the players of decision 16 and are where they were, give or take the warm-up
set that now opens their sessions. The fourth is the honest edge: somebody who trains twice a day
loses a sixth. The fifth does not exist; it is what a modified client could claim. The limit holds
it to one and a half times the most that honest training earns.

*UTC.* The backend does not know the player's time zone. A limit against abuse does not need the
player's own midnight; the streaks of section 7 will, and can bring the time zone with them.

**Consequence.**

- What a day pays depends on how much was earned in it, not on how that was split into workouts or
  in which order they arrived. A ledger row keeps what the limit took off it (`limited_by`), and
  the session's screen says so.
- Held XP takes its place in the day like paid XP, or a hold would be a way around the limit.
- A workout that is deleted frees its place for workouts still to come. Workouts that were already
  paid less because of it are not paid again.
- A player in a time zone far from UTC can fit two days of training between two UTC midnights, or
  have one evening split over two. Both are rare and neither is worth much.
- Warm-up sets pay less, which is a small reason not to log them. They still pay at least a
  quarter, and the first two workouts with an exercise pay in full.
- A player coming back after a long break is measured against the last twelve weeks only, so an old
  best does not hold them down for long.
- New numbers are version 3: a migration, and the same JSON in
  `backend/src/test/resources/progression/rules.json`.
