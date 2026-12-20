# 52. The training analysis counts, and does not judge

The exercise history was all of it for members, and nothing for anybody else. Section 3 of the
[plan for Plus](../plus-roadmap.md) asks for two things: charts of the last months for everybody, and for
Plus an answer to "is this working" instead of more lines to look at.

**Decision.**

- **Everybody has the charts of the last 90 days,** and a list of every session before them, each of which
  opens as it always did. Plus has charts from the first session on. When Plus ends the charts are as long as
  everybody's again, and no session is gone.
- **Plus has the training analysis:** any two periods next to each other, the days that were trained, the
  muscles, where an exercise is going, and when each record was set. Every tier has it, as each had the history.
- **The backend works all of it out when it is asked,** in `records`, from the workouts that count for records
  ([decision 26](0026-a-record-is-counted-and-a-leaderboard-takes-a-video.md)). Nothing of it is stored, so a deleted workout
  is out of every number at the next look, and no XP, quest or record changes.
- **It says what was done and never whether it was enough.** Nothing about recovery, injury or what to do next.

**What the numbers mean.**

| Number | How it is counted |
|---|---|
| Volume | Weight × reps of every set |
| Average working weight | The weight of the average rep: volume ÷ reps, over the working sets. A set below 60% of the session's heaviest of that exercise is a warm-up |
| Estimated one-rep max | As for records: weight × (1 + reps ÷ 30), from sets of 12 reps or fewer |
| Usual session length | The median, by the phone's word for when a session began and ended |
| Direct and indirect sets | One direct set for every muscle the exercise is done for, one indirect set for every muscle that works along. Never added up. Warm-ups count |
| Where it is going | The slope of the straight line closest to the sessions of the period, per 30 days. It takes 4 sessions over 14 days. Less than 1% a month is `About the same` |
| No new best | 4 sessions over 21 days since the last best. Only sessions count: a break is not a plateau |
| Times body weight | The best estimate of the period ÷ what the player weighs today, and only if they told ([decision 35](0035-body-weight-is-the-players-to-tell.md)) |

- **Nothing done is 0. Nothing measured is no data.** A period without sessions has 0 sets and no average. A
  change needs both numbers, and a share also needs the older one to be more than zero.
- **The days are the player's own,** as for quests. Today is one of the 90.

**Why.**

- **Why the muscles are written by hand.** Each of the exercises in the catalog names one or two muscles it is
  done for and those that work along. It is a convention and not a measurement, which is also why an indirect
  set is not half a direct one: no number here knows what share of a bench press the triceps do.
- **Why a straight line.** It can be explained in a sentence and drawn by hand. With how many sessions it is
  made of next to it, a player can judge how much it says.
- **Why the thresholds are data.** They are guesses that will be changed. They are in `record_rules`, so new ones
  are a new version, and the charts' 90 days with them.
- **Why one screen in the app and not a dashboard of charts.** Each number stands next to what it was. The
  charts stay with the exercise, where a point opens the session it is from.

**Consequence.**

- A new exercise has to name its muscles (`exercise.primary_muscles`, `secondary_muscles`): the table refuses
  one that does not.
- A new muscle is a value of `training.Muscle`, a shape in `mobile/src/ui/art/body.ts` and a name in
  `mobile/src/records/analysis.ts`. A test in the app compares the last two.
- The app writes out the 90 days, the 60% and the thresholds. Tests compare them with the rules.
- HeroWeight logs in kg only, and a finished workout can be deleted but not changed
  ([decision 14](0014-a-workout-syncs-as-a-whole.md)). So there are no units to convert and no edits
  to follow. Whoever adds either has to look at this again.
- Reading a year of one player's sets is one query for the workouts and one for the sets. If that gets slow it is
  the place to look, and not a reason to store totals.
