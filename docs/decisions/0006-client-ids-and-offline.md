# 6. The phone creates ids, and writes are idempotent

**Decision.** Anything created on the phone (workouts, sets) gets a UUIDv7 generated on the phone.
The API accepts the same write more than once and treats repeats as no-ops.

**Why.** Gyms often have poor reception. A workout has to be loggable offline and synced later, and a
request that timed out has to be safe to retry. Both only work if the phone can name a record before
the server has seen it.

**Consequence.** The app keeps the in-progress workout locally and syncs through a queue. Server-side
timestamps record when data arrived; client timestamps record when the set was done, and the integrity
module compares the two.
