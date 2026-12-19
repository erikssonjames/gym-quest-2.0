# 18. An event whose listener failed is handed to it again, for a day

**Decision.** `FailedEventsJob` runs about once a minute and resubmits the events in
`event_publication` whose listener failed, through Spring Modulith's `FailedEventPublications`. An
event counts as failed when its listener threw, or when it was stored but not finished within five
minutes (`spring.modulith.events.staleness`), which is what a service that stopped half-way leaves
behind. A failed event is retried once it is a minute old (`heroweight.events.retry-after`) and on
every run after that, until it is a day old (`heroweight.events.give-up-after`). After that it stays
in the table, untouched.

**Why.** [Decision 15](0015-events-between-modules-use-the-outbox.md) left a failed listener waiting
for the next restart, which was acceptable while the only listener erased the data of a purged
account. From section 4 on a listener pays XP: a payout that failed once, because the database was
busy for a moment, would leave a finished workout unpaid for days.

**Consequence.**

- A listener can see an event more often than before, so being safe to repeat matters more, not
  less.
- A listener that fails every time is tried about 1,400 times in its day and logs each failure.
  That is loud on purpose. Section 11's health checks watch for rows that outlive the day; nothing
  abandons or deletes them automatically.
- Events are still handed out again at start-up as well.
- The job takes a ShedLock lock like every other job, so two replicas do not resubmit the same
  event at once.
- Spring Modulith 2.2 marks `IncompleteEventPublications`, which older examples use for this, for
  removal. Failed publications plus the staleness times are its replacement.
