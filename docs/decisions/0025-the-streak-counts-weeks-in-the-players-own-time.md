# 25. The streak counts weeks, and a day is the player's own

[Decision 20](0020-what-a-day-pays-and-what-effort-is.md) kept the day's limit on the UTC day and
left the player's own day to the streak. The design system shows a streak in days. This settles
both.

**Decision.**

- **The account has a time zone.** `app_user.time_zone` holds an IANA name such as
  `Europe/Stockholm`. The app reads the phone's zone when it opens and sends it with
  `PATCH /api/v1/me` when it is not the one on the account. Other modules ask
  `identity.UserDirectory.timeZoneOf`. Until a phone has said, the zone is UTC.
- **A day of quests begins at the player's midnight, a week on their Monday.** The board works out
  today from the zone on the account at the moment it is asked.
- **A workout belongs to one day for good.** When quests take in a workout they note the player's
  own day its end falls on, by the zone the account has then. Changing the zone later moves no
  workout.
- **The streak counts weeks.** A week counts when the player trained on at least
  `streak.daysPerWeek` days of it, which is 1 in version 1 of `quest_rules`. The streak is the
  number of such weeks in a row up to this one. A week that is still running counts as soon as it
  has its days, and does not break the streak before it is over.
- **The streak is worked out, not stored.** Like quest progress, it is counted from the workouts
  that count, every time it is asked for. No job evaluates it.
- **The `StreakChip` takes `weeks`.** The stat on Progress reads `Week streak`.
- **The day's limit stays on the UTC day.**

**Why.**

*Weeks, not days.* Strength training needs rest days. A streak of days would either break every
time a player rests as they should, or teach them to log something every day to keep a number
alive. A week is the unit a training plan is written in.

*One day is enough.* The streak is there to keep somebody from dropping out, and a week with one
session is still a week of training. Asking for more would break the streak of the casual player
the first time a week goes wrong. Training more often is what the weekly quests pay for
(`Train on 3 days this week`). The number is data and can go up.

*On the account, not on the workout.* The board has to know what "today" is when there is no
workout at all, so the zone has to be known apart from workouts. Sending it with every workout as
well would be a second source for the same fact.

*Fixed when the workout is taken in.* If a workout's day followed the account's zone, flying east
could move last Sunday's session into Monday and change two weeks of quests after they were
claimed.

*The limit stays where it is.* It guards against a day of typed-in workouts, and
[decision 20](0020-what-a-day-pays-and-what-effort-is.md) found the UTC day good enough for that.
Moving it to the player's day would let a changed time zone open a second day.

**Consequence.**

- The time zone is the phone's word. Somebody who changes it can stretch a day by a few hours.
  What that gains is one more draw of three daily quests, which the claim window gives anyway.
- A player who travels gets a short or a long day once. Their claimed quests are unaffected.
- A zone name the backend's JVM does not know is refused (`unknown_time_zone`), and the account
  keeps the zone it had. The app tries again the next time it opens.
- A workout that reaches the backend before the phone has said its zone is counted on the UTC day.
  The app sends the zone as soon as the account is loaded, which is before any workout can be
  finished.
- The design system's artifact still shows the streak in days. `docs/design-system.md` says where
  the code differs.
- The architecture had planned jobs for quest rotation and streak evaluation. Neither is needed:
  the rotation is drawn when it is first asked for, and the streak is counted.
