# 15. Events between modules are stored before they are handled

**Decision.** A module reacts to another module's event in a method annotated
`@ApplicationModuleListener`. Spring Modulith's event publication registry, backed by JDBC, writes
the event to the `event_publication` table in the transaction that publishes it. The listener runs
after that transaction has committed, on another thread, in a transaction of its own, and the row is
deleted when it finishes. Events left over when the service stops are handed out again at the next
start.

The first such listener is training erasing a user's workouts and plans on `AccountPurged`.

**Why.** The roadmap left this open until a module first needed another module's event. A plain
`@EventListener` would run inside the publisher's transaction and tie the two modules together; an
`@Async` one without the registry loses the event if the service stops at the wrong moment, and an
account would be purged while its workouts stayed.

**Consequence.**

- A listener can see the same event twice (after a restart), so it must give the same result the
  second time. Erasing is naturally like that; awarding XP in section 4 has to be made so, by
  keying the ledger row on the event's source.
- A row that stays in `event_publication` is an event nobody finished handling. Section 11's health
  checks watch for those. Nothing retried a failing listener except a restart, until
  [decision 18](0018-failed-listeners-are-retried.md) added a job that does.
- Flyway creates the table (`V4`); Modulith's own schema initialisation is switched off.
- An event with no listener in another module, such as `LevelReached` today, is published and
  simply not stored.
