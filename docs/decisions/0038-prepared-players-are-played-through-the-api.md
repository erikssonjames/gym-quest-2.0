# 38. Prepared players are played through the API, on a clock that can be set

The user test (section 13) needs players who are already somewhere: a few sets short of a rank, at
the day's limit, with a streak, banned. XP is ledger rows, quests, records and baselines are
counted from workouts, and a workout that arrives late pays nothing. So such a player is one with
the weeks behind them, in every module, and those weeks cannot be sent in on the day.

**Decision.**

- **A command plays the players' past.** `./gradlew preparePlayers` starts the real service with a
  clock that can be set (`com.heroweight.usertest.MovableClock`), and sends every sign-up, workout,
  claim, video and review through the HTTP API at the moment it is to have happened. It waits for
  the events between the modules after each. About five months of 34 accounts take a minute.
- **It lives among the tests,** so it is not in the production build, and neither is a way to
  set the clock.
- **The players get a database and a bucket of their own** (`heroweight_user_test`,
  `heroweight-user-test`) next to those of everyday development. They are made in a new database that
  takes the old one's place at the end: a preparation that fails changes nothing. The command
  only knows the database of docker compose on this computer, and has no setting for another.
- **Each player comes with a promise** of the state they are for, checked when the preparation
  ends, and so are the data health checks. `PreparedPlayersTests` does the same on every build,
  so a change to the rules or to the API that spoils a player fails there and not in a sitting.
- **SQL is used for three things no API can do:** the two accounts from before the terms were
  asked about or changed, and dating the migrations back, because the health checks follow a
  workout only from the moment a module's migration ran.
- **The sitting runs on the container image,** as the docker compose profile `user-test`, because
  that image has the ffmpeg that checks videos. In the browser first, and on a phone once there is
  a development build.
- **The script and the findings are files in `docs/`,** next to what they are about. The test runs
  before the beta ([beta.md](../beta.md)).

**Why not the others.**

- **A seeder that writes the rows of every module** would have to repeat what eleven modules do
  with a workout, and be kept in step with them by hand. What it got wrong would look like a bug
  in the app.
- **A ledger source for test XP** reaches a level, and no quest, streak, record, baseline or
  badge. It would also be a way to hand out XP in the production code.
- **Production or a staging environment:** preparing replaces the whole database, and there is no
  staging ([decision 32](0032-no-staging-a-restore-drill-instead.md)).

**Consequence.**

- Everything in the backend that asks for the time has to ask the `Clock` bean. One that asks the
  system instead would give the players a wrong past.
- The players are made for the day they are prepared on. The command is run before every sitting.
- It refuses to run in the first hour after midnight, here and in UTC: some players have trained
  "today".
- Ids carry the real time, not the played one. Feed and notifications are ordered by id, so the
  steps of all players are played in one order of time.
