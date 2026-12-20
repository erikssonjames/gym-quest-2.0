# 53. A weekly report is written once a week and kept true

Section 4 of the [plan for Plus](../plus-roadmap.md) asks for a report of every week: what was done for
everybody, and for Plus the week next to the ones before it. The training analysis
([decision 52](0052-training-analysis-counts-and-does-not-judge.md)) is worked out whenever it is read. A report
is different: it is something the player is told about on a Monday, keeps in an archive and shares, so it has
to be the same every time it is opened.

**Decision.**

- **A week with a session that counts gets a report; a week without one gets nothing.** No report, no
  notification and no line about a missed week.
- **The report is written by the backend and stored,** one row of `weekly_report` per player and week, in a
  new module `recap`. It holds the numbers as JSON (`recap.weekly.Contents`), never sentences, so the app can
  word them and a later version of the app can word them better. The sentences of records are the exception:
  `records` writes them, as for the feed.
- **It is written on the Monday after the week, at 08:00 the player's time** (`heroweight.recap.ready-at`), by a
  job that runs every minute and writes what is due. The first session of a week puts the row there, due on
  that Monday.
- **It is kept true.** When a session of the week is assessed, reviewed, revoked, reinstated or deleted, that
  week's report and every later one are due again 30 seconds later (`settle`), so that the other modules have
  heard of it too. A report whose sessions are all gone keeps its row, so a correction can bring it back, and
  answers `report_not_found` until then.
- **A player is told once,** when the report of the week that just ended is first written. A week written
  again after a correction is not told again. The push can be switched off (`notification_settings.reports`);
  the row in the list stays, as for every notification
  ([decision 29](0029-a-notification-is-a-row-and-a-push-on-top.md)).
- **Everybody gets what the week came to:** sessions, days, sets, volume and time, the sessions themselves,
  the XP and where it came from, levels and skill levels reached, records, quests claimed and badge tiers.
- **Plus gets the week next to the ones before:** last week and the average of four, the strongest
  improvements, sets per muscle with the usual week, the days trained in each of the last eight weeks,
  exercises without a new best, and what is closest (the next level, the skill closest to its next level, two
  badge tiers). These numbers are written for everybody and cut off when the report is read by somebody who
  is not a member ([decision 46](0046-plus-sells-tools-and-looks-never-the-game.md)). So the reports go back to the basic
  ones when Plus ends, and the old weeks are compared too when it starts.
- **Every line opens what it is from:** a session, a record's session, an improvement's best session, a
  plateau's best session, a muscle's sets of the week.
- **No AI.** Every number is counted and every sentence is written by code. The plan allows AI wording if it
  keeps the facts; nothing here needs it, and a report is useful without it.
- **Sharing is a picture the phone makes,** of the statistics the player ticks one by one. It has no name and no
  picture of the player, and the backend is not asked.

**What the numbers mean.**

| Number | How it is counted |
|---|---|
| The week | Monday 00:00 to the next Monday 00:00, the player's time when the report is written. A week next to one already written starts where that one ended, so a change of time zone loses no session and counts none twice. A week with a change to or from summer time is 167 or 169 hours |
| Sessions, sets, volume, time | As in the analysis: the workouts that count for records, by when they ended |
| XP | What the ledger paid in the week: workouts, quests and badges, reversals subtracted. Held XP counts in the week it is released |
| Last week | Missing in the first week. 0 when nothing was done, which is not the same as missing |
| Average | The four weeks before, weeks without training as 0. Only once there are four weeks since the first session; until then the report says from which Monday |
| Strongest improvement | An exercise of the week: its best in the last four weeks next to its best in the four before, by the estimated one-rep max, reps or seconds. It needs 4 sessions in the eight weeks and 1% or more. Three at most |
| No new best | As in the analysis: 4 sessions over 21 days since the last best. Three at most |
| Muscles | Direct and indirect sets of the week apart, and the average of direct sets of the four weeks before |

The 4, the 8 and the 3 are `record_rules` (`week`), version 3.

**Why.**

- **Why store it.** A report that is read on Monday, shared on Tuesday and opened again in a year has to say
  the same. Working it out when read would change last week's report every time an older session was
  deleted, without anybody being told; storing it makes the change a write that can be watched (the data
  check `weekly-reports-written`).
- **Why numbers and not sentences.** The words are the app's everywhere else, and a stored sentence could
  never be improved.
- **Why later weeks are written again too.** Their "last week", averages and improvements include the week that
  changed.
- **Why no report of a week without training.** A report of nothing is a reminder of not training, which is
  guilt by another name.
- **Why nothing about whether it was enough.** The same as for the analysis: the backend does not know the
  player's goals, sleep or injuries.

**Consequence.**

- Reports start with the weeks after this is deployed. No old weeks are written.
- A new number in a report is a new field of `Contents`; reports written before have no value for it, and the
  app leaves it out. `ContentsTests` reads a report written by the first version.
- `weekly_report` is an account's table: erased on `AccountPurged`, in the export, and in the privacy policy.
- The job writes 500 reports a minute at most. A Monday with more players than that takes several minutes,
  and the data check counts a report as late after an hour.
