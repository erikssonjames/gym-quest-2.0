# 19. A workout is assessed before it is paid, and unlikely numbers wait for a person

[Decision 7](0007-trust-model.md) said that self-reported data is trusted in layers. This is how the
first layers are built.

**Decision.**

- **The chain.** Progression no longer pays a workout for being finished. `WorkoutFinished` goes to
  `integrity`, which assesses the workout once and publishes `WorkoutAssessed`; progression pays on
  that. Both hops go through the outbox.

  ```
  WorkoutFinished → integrity assesses → WorkoutAssessed → progression pays, or holds
                                         WorkoutReviewed → progression releases, or closes
  ```

- **Hard bounds are facts of the catalog.** Every exercise says the most one set of it can be:
  `max_weight_kg`, and `max_reps` or `max_seconds` (`exercise` table, set by migration, served with
  the catalog). The app refuses a set beyond them when it is logged; the backend refuses the write
  (`out_of_bounds`). They sit well above the records.
- **Plausibility rules** (`integrity.assessment.Plausibility`) look at a finished workout next to
  what is known of its player and raise flags. A flag has a rule, a severity and a sentence.

  | Rule | Says | Severity |
  |---|---|---|
  | `HURRIED` | five or more sets, logged less than 20 seconds apart (the median gap) | note |
  | `LATE` | received more than 48 hours after it ended | note |
  | `TOO_LATE` | received more than 7 days after it ended | note |
  | `CLOCK_AHEAD` | ends later than the backend's clock allows | note |
  | `LOAD_JUMP` | a set works out more than 30% and 20 kg above the player's baseline | warning; severe above 75% |
  | `VOLUME_SPIKE` | more than three times the player's biggest workout | warning |

- **What a flag does.** A note only says how the workout was counted: `HURRIED` and `LATE` make it
  count as logged afterwards, `TOO_LATE` as too late, and progression decides what those pay
  ([decision 20](0020-what-a-day-pays-and-what-effort-is.md)). A severe flag holds the workout's XP.
  A warning is paid all the same, unless the player's trust score is below 30.
- **The baseline.** `exercise_record` keeps the heaviest set of each exercise in each workout, as
  the weight it works out at for a single rep (Epley's formula, counting at most twelve reps). A
  player's baseline for an exercise is the best of the last twelve weeks, once two earlier workouts
  had the exercise. Only exercises logged with weight and reps have one. A held or rejected
  workout does not count towards it, and a deleted one is taken out.
- **Held XP is a row of the ledger.** A held workout gets `HOLD` rows with the amounts it would
  have been paid. They are not part of the player's totals. A reviewer's approval adds `RELEASE`
  rows that pay them; a refusal closes the workout with a `REVERSAL` of nothing.
- **Review.** `GET /api/v1/admin/integrity/holds` lists the open holds, and
  `PUT …/holds/{workoutId}/decision` decides one. The decision is final, and the assessment keeps
  who made it, when, and their note. The app has a plain screen for it (`/admin/holds`, linked from
  Profile for admins).
- **The trust score** is a number from 0 to 100 that starts at 50: +1 for a workout with nothing
  worse than a note, −5 for a warning, −15 while a hold is open, +10 when it is approved, −25 when
  it is rejected. It is not stored. It is worked out from the player's assessments with the rules
  in force.
- **The thresholds are data.** Every number above is in `integrity_rules`, one JSON document per
  version, and an assessment names the version it was made with.
- **The player is told.** `GET /api/v1/integrity/workouts/{id}` returns the status and the flags'
  sentences, and the session's screen shows them under "How it was counted".

**Why.**

*The bounds are training's, not integrity's.* [The architecture](../architecture.md) had listed
input bounds under `integrity`. But a finished workout cannot be edited
([decision 17](0017-a-finished-workout-can-be-deleted-not-edited.md)), so a set that the backend
would refuse has to be stopped on the phone, before it is logged and without a connection. The phone
already keeps the catalog, so the bounds travel with it. It also keeps the modules in a line:
integrity listens to training's events, and training asking integrity about every set would close
a circle.

*Integrity states facts, progression prices them.* The event says "logged afterwards" and "this set
was at 45% of the player's baseline", not "pays half". What XP is worth stays in one module and
one set of rules, and the balancing simulator can play it.

*A hold instead of a refusal.* None of the rules proves anything. A set far above the player's
history is usually a typing mistake, sometimes a lie, and now and then a real day. Refusing it would
be wrong for the third, and paying it would make the second worth trying. Held XP costs an honest
player a wait and a liar the point of lying.

*A warning that does nothing by itself.* A beginner's numbers jump. If every jump held XP, the
first weeks would be spent waiting for reviews. The trust score lets the same jump pass for someone
with a clean history and hold for someone whose last hold was rejected.

*The assessment outlives the workout.* Otherwise deleting a flagged workout would delete the flag
with it.

**Consequence.**

- XP arrives two hops after the workout instead of one. It is still well under a second; the app
  already asks again a moment later.
- The times of a workout are the phone's word. Only `receivedAt` is the backend's own. Somebody
  with a modified client can make typed-in sets look live. What they gain is bounded by the day's
  limit ([decision 20](0020-what-a-day-pays-and-what-effort-is.md)).
- An honest player who logs a whole workout after the fact is paid as "logged afterwards", and is
  told why. So is one whose phone was offline for more than two days. Logging without a connection
  is otherwise unaffected: what counts is when the sets were done, by the phone's clock, and that
  the workout arrives within 48 hours of its end.
- A new player, and a new exercise, have no baseline. Until then only the hard bounds apply to the
  weight. That is acceptable because the weight earns nothing
  ([decision 16](0016-skills-levels-and-the-first-numbers.md)); it matters again with PRs, which
  need a video.
- There is no rule against bodyweight ratios, because bodyweight is not collected (section 12
  decides whether it ever is).
- A catalog on a phone can be older than a bound. The set is then logged and the backend refuses
  the workout; the app fetches the catalog again on that refusal.
- A hold has two ways out and no appeal. The sanction ladder above it (leaderboard exclusion, ban)
  and a proper review queue belong to section 6. The hold screen is the smallest thing that makes
  held XP decidable.
- Messages are English sentences made by the backend and shown as they are, like the `detail` of a
  problem document.
- A test that finishes a workout has to give it a recent end and sets that are minutes apart, or
  the workout is paid as typed in afterwards.
- Workouts from before this section have no assessment. The app shows nothing about how they were
  counted.
- `identity.UserDirectory` gives other modules a user's public name. It is the first lookup into
  identity; it never gives out an email address.
