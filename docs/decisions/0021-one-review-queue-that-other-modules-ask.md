# 21. One review queue, in a module the others ask with an event

Section 5 gave held XP a list and a decision of its own, inside `integrity`. Section 6 adds appeals
to decide, and sections 7 and 8 will add videos of lifts. This is where all of that waits.

**Decision.**

- **A module of its own, `moderation`.** It keeps the review queue, the sanctions and the appeals.
  The architecture had called it `admin`; it was renamed because players use it too (they read
  their sanctions and appeal), and because other modules now name its events.
- **It sits below the modules that use it.** `moderation` depends on `identity` and nothing else.
  A module that needs something decided publishes `moderation.ReviewRequested`, and hears the
  decision as `moderation.ReviewDecided`. If the thing goes away first it publishes
  `ReviewWithdrawn`. All three go through the outbox.

  ```
  WorkoutFinished → integrity assesses, holds → ReviewRequested → moderation queues it
        reviewer decides → ReviewDecided → integrity → WorkoutReviewed → progression pays, or closes
  ```

- **A review is described in sentences.** The request carries a kind, the id of the thing, the
  player, when it happened, one sentence that says what it is, a few that say what is known about
  it, and a video id if there is one. The queue shows exactly that. It never looks the thing up.
- **One review per thing.** `(kind, subject)` is unique, which is what makes asking twice harmless.
  A withdrawal that arrives before its request leaves a row that keeps the request from opening
  anything.
- **A decision is final and is kept twice:** with the review (who, when, their note), and wherever
  the asking module keeps it. For held XP that is still the workout's assessment.
- **The API.** `GET /api/v1/admin/reviews` lists what is open, the oldest first.
  `PUT …/reviews/{id}/decision` decides one. The same decision again is fine; another one, or a
  review that was withdrawn, answers `review_closed`. `/api/v1/admin/integrity/holds` is gone.
- **Appeals are reviews too**, of kind `APPEAL`. They are the one kind moderation asks itself for,
  and their decision is applied in the same transaction (a plain `@EventListener`), so a granted
  appeal and its lifted sanction are never out of step.
- **A reviewer reads a player in two places.** `GET /api/v1/admin/integrity/players/{id}` gives the
  trust score and the latest workouts with what was noted; `GET /api/v1/admin/sanctions?userId=`
  what was done about them. `GET /api/v1/admin/users?username=` finds a player by the start of
  their name. Each module still keeps its own admin endpoints.

**Why.**

*Below, not above.* Spring Modulith refuses cycles between modules. A queue that sat above the
others and called into them to list and decide things could not also tell them anything with an
event, because listening is a dependency too. Below them, the queue needs to know nothing: the
kinds of review are an enum, and everything else is a sentence. Adding a kind in section 7 or 8 is
one enum value and one listener in the module that asked.

*Sentences, not ids to look up.* The backend already writes what it noted about a workout as
English sentences ([decision 19](0019-a-workout-is-assessed-before-it-is-paid.md)). A queue that
shows sentences can show a held workout, an appeal and a video of a deadlift on one screen without
a screen per kind.

*Events both ways, though it is slower.* Deciding held XP used to be one call. It is now two hops
through the outbox before integrity knows, and a third before the XP is paid. That is still well
under a second, and the app already asks for the XP again a moment later.

**Consequence.**

- The reviewer no longer hears at once that a hold was already closed. A decision about a workout
  the player deleted a moment ago is recorded on the review; integrity finds no open hold and does
  nothing. The withdrawal usually gets there first, and then the answer is `review_closed`.
- The trust score in the queue is the score when the workout was held, as a sentence. The live
  score is on the player's page.
- Held XP that was waiting when this was deployed is moved into the queue by the migration.
- A reviewer can decide a review about their own account. With one admin, who is also the one
  trying things out, forbidding it would only get in the way. The decision still names them.
- `identity.UserDirectory` gained `exists`, and identity an admin lookup of players that never
  gives out an email address.
