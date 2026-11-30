# 32. No staging environment: production is backed up every night and the backup is restored every week

The roadmap asked section 11 whether a staging environment on the single-node cluster is worth
its resources. When the section began, production's database had no backup of any kind, and
Alertmanager on the cluster had no receiver, so no alert reached anybody.

**Decision.**

- **No staging environment for now.** One API, one database, one namespace.
- **The database is dumped every night** by a CronJob in the namespace (`pg_dump`, PostgreSQL's
  own format), onto a volume of its own, fourteen days kept. The dump is taken from a snapshot
  that the same job then counts, so next to every dump is a short list of what it holds.
- **Every dump is also copied to an S3 bucket,** once one is configured. Until then the job says
  in its log that the backup is on the node only.
- **Once a week the newest dump is restored,** by a second CronJob, into an empty PostgreSQL that
  it starts inside its own pod. It compares what the restored database holds with what the backup
  wrote down, checks that the restored ledger adds up, and fails if anything differs. A backup
  nobody has restored is a hope, not a backup.
- **Alerts go out by email,** through Resend, for every app on the cluster: Alertmanager's first
  receiver. An alert says when the last backup is older than a day and when no drill has passed
  for a week.
- **The load check runs on a developer machine,** against the built image with production's
  memory limit, never against production.

**Why.**

- The node has room for a staging namespace (about a third of its memory was in use). Resources
  were never the cost. Upkeep is: a second database, a second set of secrets, a mail sender and a
  bucket, all of which drift from production unless somebody keeps them in step.
- Before release, production holds only test data and is itself where each section is proven.
  There is nobody to protect from a bad deploy yet.
- What staging is really for, finding out that a migration fails on real data before production
  does, needs real data. The restore drill has it every week: the newest backup in a scratch
  database. Trying a migration against it is one more step in that job when it is wanted.
- Email needed no new account: the cluster already had a Resend key and a verified domain.

**Consequence.**

- A deploy goes straight to production, as before. The tests and the API contract check are what
  stand before it.
- **The backup volume is on the same disk as the database.** It survives a dropped table, a bad
  migration or a mistake in `psql`. It does not survive the node's disk. That needs the bucket:
  a private Cloudflare R2 bucket and four values in the namespace's secrets
  (`docs/operations.md`). Production's videos need an R2 bucket too, so the account is the same.
- A dump holds email addresses and password hashes. In the bucket it is protected by the bucket
  being private, not by encryption of its own.
- Alertmanager runs on the node it watches. When the node is down, or its connection, nothing is
  sent. Something outside would have to notice that, and nothing outside exists yet.
- Videos are not backed up by any of this. They are in the object store, which keeps them itself.
- Revisit staging at the beta rollout in section 12, when phones carry installed versions of the
  app and a schema change has to work with all of them.
