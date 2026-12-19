# 31. The service checks its own data, in one module that reads every table and repairs nothing

Decisions [15](0015-events-between-modules-use-the-outbox.md) and
[18](0018-failed-listeners-are-retried.md) left two things to section 11: a row that stays in
`event_publication` is an event nobody handled, and after a day nobody tries again. Every section
since added a module that keeps its own copy of what it heard. So the one thing that can go wrong
without anybody noticing is a gap between two modules: a workout integrity never assessed, a
claimed quest the ledger never paid, something left of an erased account.

**Decision.**

- **A data health check is a query for rows that should not exist.** It has a name, a sentence
  that says what holds while it finds nothing, and SQL that returns one sentence per finding.
  `operations.checks.DataChecks` is the catalogue, eleven to begin with.
- **The checks live in one module, `operations`, which reads the tables of every module.** This
  bends the rule that a module only touches its own tables, on purpose and in one place. A gap
  between two modules can only be seen from outside both, and a check that asked each module
  through its public API would trust the code it is there to check. The module has no Java
  dependency on any other but `platform`, and no module depends on it.
- **A check reports. It never repairs.** A finding is logged, kept in `data_check_result` with its
  first few rows as sentences, shown on the admin's Operations screen, and alerted on. A person
  decides what to do. Nothing in `operations` writes to another module's table.
- **A gap counts once it is an hour old** (`heroweight.operations.settle-after`). An event is
  handled in seconds and a failed one retried every minute, so an hour is long past "still on its
  way", and a day before the outbox gives up.
- **A check follows a workout only from the moment the later module existed in this database.**
  Nothing goes back over workouts from before integrity, quests or records were added, so those
  would be findings for ever. The moment is read from Flyway's own history.
- **The checks run once an hour,** each in a read-only transaction with thirty seconds to finish.
  One that takes longer says so and keeps its last findings.
- **Every scheduled job writes down how its run went** (`platform.jobs.JobRunner`, `job_run`): one
  row per job with its last success, its last failure and how often it is meant to run. A job
  that throws is logged with its name and counted, and the exception stops there.
- **The same numbers are metrics** at `/actuator/prometheus`: findings per check, each job's last
  success, unhandled events by age, the review queue, the database's size. Prometheus on the
  cluster reads them and its rules make the alerts. In production the metrics are on a port of
  their own that the ingress does not route, and only there are they given out without a token.

**Why.**

- Section 4's ledger check ("the ledger adds up to the kept total") could have lived in
  progression, and a few others in their own modules. Most cannot: they compare two modules'
  tables. One place and one form for all of them is easier to read, to extend and to run by hand
  in `psql` when something is wrong, which is exactly when they are read.
- Repairing automatically would mean `operations` knowing how every module makes its rows. The
  gaps are rare, each is different, and the repair is usually to hand the event in again or to
  decide that the data is test data.
- An alert that is always firing is not read. The floor for old workouts and the hour of grace
  are there so that a finding means something.

**Consequence.**

- A check is tied to the columns it reads. A migration that renames one breaks the check, and
  `OperationsApiTests` runs every check against the migrated schema, so the build fails first.
- A check scans whole tables. At today's size that is milliseconds. One that grows past thirty
  seconds reports itself as broken, which is the time to give it an index or make it look at
  what changed since its last run.
- An account that is erased leaves rows for a few seconds while every module hears of it. The
  alert waits for two runs in a row, so that is not news.
- `job_run` and `data_check_result` are written with plain SQL, not JPA
  ([decision 9](0009-jpa-for-persistence.md)): they hold the latest state under a name, written by
  an upsert, and are nobody's aggregate.
- A job that runs every few seconds writes its row once a minute at most.
- A new module that listens to a workout, or keeps rows about an account, adds its table to the
  catalogue. A new job goes through `JobRunner` and needs nothing else.
