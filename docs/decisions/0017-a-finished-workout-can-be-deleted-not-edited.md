# 17. A finished workout can be deleted, not edited, and its XP is paid and taken back in the ledger

**Decision.** A finished workout still cannot be changed ([decision 14](0014-a-workout-syncs-as-a-whole.md)),
but its owner can delete it: `DELETE /api/v1/workouts/{id}` now removes a finished workout as well as
one that is being logged.

XP follows through events. `WorkoutFinished` carries the workout's sets, and progression pays it:
one `AWARD` row in `xp_event` per skill the workout trained. `WorkoutDeleted` makes progression write
one `REVERSAL` row per award, with the amount negated. Nothing is removed from the ledger. The
player's totals change in the same transaction as the rows.

**Why.** A workout logged by mistake has to be removable, or the history and the XP are wrong for
good. Editing would do the same job but needs a second scoring of a workout that was already paid, an
adjustment row for the difference, and gives section 5 an edit history to police. Deleting and
logging it again is clumsier for the player and much simpler to keep honest.

**Consequence.**

- A level can go down. The app follows it down quietly, and reaching the level again shows the
  level-up screen again.
- Paying and reversing are safe to repeat. The ledger has a unique key on source, kind and skill,
  and both start by looking for the rows of that workout.
- The two events travel through the outbox on threads of their own, so a deletion can be handled
  before the payout it undoes. Progression then writes a reversal of nothing for the workout, and
  the payout that arrives later finds the workout closed and pays nothing.
- The event carries the sets because the workout may be gone by the time it is handled, and so
  that progression never has to call back into training.
- Changes to one player's XP take turns: both start with `IdLocks.lock(userId)`.
- XP is paid a moment after the workout is stored, not in the same request. The app asks for the
  player's progression again shortly after a finished workout was sent or one was deleted.
- Deleting a finished workout is an ordinary request and needs a connection, like saving a plan.
- A deleted workout is gone from `workout`; what remains of it is its ledger rows.
- Erasing an account removes its ledger rows too (`AccountPurged`). That is the one case where
  rows leave the ledger.
