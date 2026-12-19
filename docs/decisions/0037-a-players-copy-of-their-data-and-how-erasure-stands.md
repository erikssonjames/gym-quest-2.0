# 37. A player's copy of their data, and how erasure stands

The GDPR gives a person the right to a copy of what is kept about them, in a form they can take
elsewhere, and the right to have it erased. Erasure was built with section 1
([decision 11](0011-account-deletion-grace-period.md)), which left one question for this
section: whether thirty days of grace is "without undue delay".

**Decision: the export.**

- **One document, on request, at once** (`GET /api/v1/me/export`, in the app under Profile, Your
  data): a JSON file with one list of rows per kind of thing HeroWeight keeps about the account.
- **It lives in `operations`.** That is the one module that reads every module's tables, and the
  export has to read them all. It reads and changes nothing.
- **It hands out whole rows** (`operations.export.ExportPlan`), so a column added later is in it
  without anybody remembering. What a part leaves out is named: a secret (the hash of a password
  or a token), the service's own bookkeeping, the id of a reviewer.
- **Three things about the account are not in it,** each because it is about what somebody else
  did: who blocked the player, what others reported about them, and the lines about them in other
  players' notifications. What came of a report is in it.
- **Every column that names an account is either exported or listed with its reason.**
  `DataExportTests` finds them in the schema, starting from the list the health check for erased
  accounts uses, and fails for one that is neither.
- **Videos are listed with an address each** that works for a few minutes
  (`media.OwnVideos`). The files are not put in the document.
- **A banned account can export.** It is under `/api/v1/me`, like the rest of its own account.

**Decision: erasure.**

- **The thirty days stay.** They are the player's own, offered when they ask and ended by signing
  in: the protection decision 11 gave them against a mistake or a stolen phone. The player is
  signed out and hidden from others at once, and told the date.
- **Somebody who wants it sooner, or cannot use the app, writes to us.** An admin starts the
  deletion from the player's page (`POST /api/v1/admin/users/{id}/deletion`): with the same grace
  and the same email, or with `immediately`, which erases at the next nightly run and is also
  what is done about an account that should not exist, such as one of a child.
- **Backups are said out loud.** An erased account is still in the nightly dumps taken before it
  was erased, for up to 30 days. The policy and the deletion page say so.
- **A page says how to delete an account without the app** (`/legal/delete-account`), which
  Google Play asks for.

**Why.**

- **Why not build the export from each module's own API.** Thirty-odd tables in eleven modules
  would mean eleven things to keep in step, and the one question that matters, "is anything
  missing", could not be asked in one place. Here it is one list and one test.
- **Why whole rows and not a designed format.** The right is to the data that is kept. A curated
  view has to be kept current by hand and can quietly fall behind the schema.
- **Why the grace period is not undue delay.** The law gives a month to act on a request. The
  thirty days are not us taking our time: the account is out of use and out of sight from the
  first second, the wait is stated before the player confirms, and it ends early for anybody who
  asks.

**Consequence.**

- The export is as readable as a database is: column names, ids, UTC. It says so at its top.
- It is built while the player waits. At today's sizes that is milliseconds; a player with years
  of training will make it a job that mails a link.
- After a restore from a backup, an account erased since the dump is back. One whose grace period
  had begun before the dump is erased again by the nightly job, because its date is in the row.
  One erased "immediately" by an admin is not, and has to be erased again by hand: the runbook
  says how to find them.
- Nothing stops a player from asking for the export again and again. It is their data, and it
  is cheap.
