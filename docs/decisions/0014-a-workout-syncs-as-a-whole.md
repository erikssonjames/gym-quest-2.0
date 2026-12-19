# 14. The phone owns a workout until it is finished, and sends it as a whole

**Decision.** The workout being logged lives in the phone's own storage, per user, and every change
is written there first. The phone then sends the whole workout, `PUT /api/v1/workouts/{id}` with all
its sets, and the backend makes its copy match: new sets are added, known ones updated, missing ones
removed. A workout sent with `finishedAt` is final; any later write of it is answered with the stored
workout and changes nothing. A workout that is not finished can be thrown away with `DELETE`.

The app does this with a small sync loop of its own (`mobile/src/training/sync.ts`) and not with
TanStack Query's paused mutations. Answers from the backend (account, catalog, plans, history) are
kept on the phone by TanStack Query's persisted cache, so the app opens and reads without a
connection.

**Why.** [Decision 6](0006-client-ids-and-offline.md) asks for logging that works offline and
requests that are safe to repeat. Sending single changes (add set, remove set, finish) would need a
queue that replays them in order, and one lost or refused step would block or corrupt the rest. A
workout is small, at most a few dozen sets, so sending all of it costs nothing and only its latest
state matters: there is no order to keep, and a retry is the same request again.

**Consequence.**

- The backend stores the workout while it is being logged, not only at the end. Each set keeps
  `received_at`, the moment the backend first saw it, next to the phone's `performed_at`. That is
  the signal section 5 needs to tell live logging from a workout typed in afterwards.
- A workout that was started and then abandoned (the app was removed mid-session) stays unfinished
  on the backend. A nightly job removes those after `heroweight.training.abandoned-workout-retention`.
  A phone that still has one sends it again.
- A planned workout is not the phone's: with a connection it is saved by an ordinary request.
  Since step 12.1 one that cannot be sent waits on the phone and goes out as a whole with the
  same sync, the latest change to it only.
- A finished workout cannot be edited. Since section 4 it can be deleted, which reverses the XP it
  paid ([decision 17](0017-a-finished-workout-can-be-deleted-not-edited.md)).
- Two writes of the same id can arrive together when the phone retries. The backend takes a
  per-id advisory lock (`platform.IdLocks`) so they take turns.
- A finished workout the backend refuses for good (a 4xx) stays on the phone with the reason, and
  its screen offers to try again or delete it. Nothing is dropped silently.
- Planned workouts are different: they are saved with an ordinary request and need a connection.
  They are still readable, and can be started, offline.
