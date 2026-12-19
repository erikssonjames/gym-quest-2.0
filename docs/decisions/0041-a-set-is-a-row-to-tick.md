# 41. A set is a row to tick, filled in with the last time

Logging was one form per exercise, sent once for every set. It did not show what was left to do or
what was done the last time, and a mistake was removed and logged again, at the end of the list and
with a new time.

**Decision.**

- **Every set is a row, done or not.** A plan's exercise starts with its target sets, one that is
  added starts with as many as the last time. Ticking a row logs the set.
- **The rows are the phone's own.** They are kept with the workout on the phone
  (`SessionExercise.rows`), with what was typed into them. The backend is only ever sent the sets
  that are ticked, so nothing changes for it, and typing into a row sends nothing.
- **A logged set can be changed in place.** It keeps its id and the time it was done. Taking the tick
  away removes the set and leaves its row under a new id: ticked again it is another set, done at
  another time.
- **A row starts from the same set of the last time.** Where the weight stayed the same from one set
  to the next that time, it follows the set before it today, so a heavier weight is typed once. The
  first time, it starts from the plan's target.
- **`GET /api/v1/workouts/last-sets` answers for every exercise at once.** The app keeps the answer, so
  it is there without a connection, and lays the workouts it has not got through yet over it. It is
  worked out when it is read, from the player's finished workouts, whether or not they were paid:
  it is the player's own note of what they did.

**Consequence.**

- Rows make it easy to tick everything at the end, and such a workout counts as typed in afterwards
  ([decision 19](0019-a-workout-is-assessed-before-it-is-paid.md)). The screen says so while the
  player can still do something about it. When it speaks up is the app's own guess
  (`tickedAtOnce`), not the rule: the rule stays data on the backend.
- Finishing with rows that are not ticked asks first, and leaves them out.
- A workout stored on the phone by an older build gets its rows when it is read.

**Why not** XP on the row as it is ticked: it is integrity that decides whether a workout is paid, after
it is finished. The screen only shows what is certain, which is how far today's best set is over the
last time's.
