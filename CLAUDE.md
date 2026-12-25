# HeroWeight

A mobile app that turns gym training into a quest game. Spring Boot backend, Expo React Native app.

The project is built in sections. **Read `docs/roadmap.md` first**: it says which section is in progress
and lists the open questions each section must settle before work starts. `docs/architecture.md`
describes the system; `docs/decisions/` holds the reasoning; `docs/operations.md` is the runbook:
what is watched in production, what each alert means, how to restore. `docs/store-listing.md` is
what the stores are told, and `docs/beta.md` how the app gets to them. `docs/user-test.md` is the
script every flow is walked through by, and `docs/user-test-findings.md` what that found.

## Layout

- `backend/` — Spring Boot API (Java 25, Gradle). One module per top-level package under `com.heroweight`.
  `backend/load/` holds the load check, a k6 script.
- `mobile/` — Expo app (TypeScript, Expo Router, gluestack-ui on Uniwind, TanStack Query and Form).
- `site/` — the landing page on heroweight.jameseriksson.com: static files and the ad images
  (`site/README.md`). Built from the app's own art and the ranks.
- `api/openapi.json` — the API contract. Generated from the backend, consumed by the app.
- `docker-compose.yml` — local PostgreSQL on port 5433, Mailpit, which catches the emails the
  backend sends in development (inbox on http://localhost:8025), and S3Mock on port 9090, which
  stands in for the R2 bucket videos are kept in.

## Commands

Backend, from `backend/` (Docker must be running; tests start their own PostgreSQL and S3Mock):

```
./gradlew check                    # tests, module-boundary check, API contract check
./gradlew test -PupdateOpenApi     # rewrite api/openapi.json after changing the API
./gradlew bootRun                  # run on :8080 against docker compose (run `docker compose up -d` first)
./gradlew simulateProgression      # play made-up players through the XP rules and the level curve
./gradlew coachTrial               # send the written requests to Claude, compare models (costs money)
./gradlew preparePlayers           # put the players of the user test into heroweight_user_test
```

The load check runs with k6 against the built image, never against production:
`docs/operations.md` has the commands.

Mobile, from `mobile/` (use pnpm; add Expo packages with `pnpm expo install <name>`):

```
pnpm api:generate                  # regenerate src/api/schema.d.ts from api/openapi.json
pnpm lint && pnpm typecheck && pnpm test
pnpm start                         # dev server; `pnpm web` for the browser
pnpm brand                         # redraw the app icon, splash and favicon from scripts/render-brand.mjs
pnpm ota "What it fixes"           # send JavaScript to installed apps of this version (--dry-run sends nothing)
pnpm art                           # draw every emblem and icon to art-preview/, to look at
```

Changing the API is always three steps: change the backend, `./gradlew test -PupdateOpenApi`,
`pnpm api:generate`. CI fails if either generated file is stale.

## Rules that hold everywhere

- A module only uses another module's public API (types in its base package). Cross-module effects go
  through domain events. `ModularityTests` enforces this.
- Data created on the phone gets its id on the phone (UUIDv7), and the write is idempotent.
- XP is only ever changed by adding a row to the ledger (`progression.ledger.Ledger`). Never update
  a total directly. Undoing XP is a reversal row, not a delete. Held XP is a `HOLD` row, and not
  part of the totals until a `RELEASE` row pays it.
- A workout is paid on integrity's word (`integrity.WorkoutAssessed`), never for being finished
  (`docs/decisions/0019`). Anything new that pays for self-reported data listens to that event.
- A quest or a badge is paid by publishing `quests.RewardEarned`, never by touching the ledger from
  `quests`. What earned a reward can go away again (a deleted workout), so whatever pays one also
  publishes `RewardWithdrawn` when it no longer holds (`docs/decisions/0024`).
- Quest progress is counted from `quest_activity` every time, never stored or incremented. A quest
  and a badge are rows added by migration and never edited: new numbers are a new row with a new id.
- A personal record and a leaderboard's ranking are worked out when they are read, never stored:
  the best set among the workouts that count (`record_workout`), and the best accepted set of
  every player. Records take the sets from `training.WorkoutFinished`, because integrity passes no
  weights on, and still count a workout only on integrity's word. Records pay no XP
  (`docs/decisions/0026`).
- The training analysis (`records.analysis`) is worked out when it is read, from the workouts that count for
  records. Direct and indirect sets are never added up, nothing done is 0 and nothing measured is missing,
  and it says what was done, never whether it was enough (`docs/decisions/0052`). An exercise added to the catalog
  names its muscles in the same migration.
- A weekly report is the exception: `recap` stores one per player and week, as numbers and never sentences,
  and writes it again when a session of the week changes. A week without a session has no report, and nothing
  in one praises or scolds. What only members see is stored for everybody and left out when it is read
  (`docs/decisions/0053`). A new number is a new field of `recap.weekly.Contents`, which reports already
  written do not have.
- A leaderboard is a row of `record_board` with its standard, added by migration. Whatever
  compares players asks `moderation.LeaderboardExclusions` who is left out.
- Where the game counts in days or weeks it is the player's own, by
  `identity.UserDirectory.timeZoneOf`. The streak counts weeks (`docs/decisions/0025`). The day's
  limit on workout XP is the exception and stays on the UTC day.
- Whatever needs a person to decide it goes into the one review queue: publish
  `moderation.ReviewRequested`, describe the thing in sentences, and act on
  `moderation.ReviewDecided` (`docs/decisions/0021`). `moderation` depends on `identity` only;
  never make it depend on the module that asks.
- A video is asked for where it is evidence (a global record, a verified quest or badge), never
  as a routine part of logging. It goes to the object store in parts through `media`, and is kept
  only while it is evidence (`docs/decisions/0023`).
- Who may see whom is asked when something is read, from `social.graph.Graph`: never copy a post
  to a follower or cache what a reader may read (`docs/decisions/0027`). Privacy covers the feed
  and the lists of followers; names, levels and leaderboards are everybody's, and so is the game side of a
  profile (`social.profile.Profiles`: skills, streak, badges, latest records), which each module hands out
  through a public service of its own and never with held XP or body weight (`docs/decisions/0054`).
- Something gets onto the feed by an event of the module that owns it, which says in words what
  happened; `social.feed.Posting` keeps the sentence. What stops holding is a row of
  `feed_withheld`, never a deleted post (`docs/decisions/0028`).
- A player is told something by `notifications` listening to an event. Nothing calls
  `notifications`, and nothing depends on a push arriving: the row in the list is the record
  (`docs/decisions/0029`).
- Game numbers (XP rules, caps, thresholds, quest definitions) are versioned data, not constants.
  The progression rules are rows of `progression_rules`: new numbers are a new version in a new
  migration, and the same JSON in `backend/src/test/resources/progression/rules.json`. The
  plausibility thresholds are rows of `integrity_rules` in the same way, what quests run on
  besides the quests themselves is `quest_rules` (`backend/src/test/resources/quests/rules.json`),
  and what records run on is `record_rules` (`backend/src/test/resources/records/rules.json`).
- What a set can be at most (`max_weight_kg`, `max_reps`, `max_seconds`) is a fact of the exercise
  catalog. The app checks it when a set is logged, the backend when the workout is stored.
- A level is worked out by the backend from XP and the rules in force. It is not stored, and the
  app never computes one (`docs/decisions/0016`).
- Schema changes are Flyway migrations and must work with app versions already installed on phones.
- The time comes from the `Clock` bean, never from the system: the players of the user test get their
  past by setting it (`docs/decisions/0038`). A new or changed flow in the app is also a change to
  `docs/user-test.md`, and a new state worth starting from a player in `usertest.Cast`.
- Every entry point sets the log keys in `com.heroweight.platform.LogKeys` that it knows: the HTTP filter
  does it for requests, `JobRunner` for jobs.
- A scheduled job runs its body through `platform.jobs.JobRunner.run(name, how often, body)`,
  which logs a failure with the job's name and writes down how the run went. That row is what
  the Operations screen and the alerts read.
- `operations` is the one module that reads other modules' tables, and it only reads. A data
  health check (`operations.checks.DataChecks`) is a query for rows that should not exist; it
  reports and never repairs (`docs/decisions/0031`). No other module looks into another's tables.
- A table that keeps rows about an account, without a foreign key to it, is listed in
  `DataChecks.ACCOUNT_COLUMNS`, and its module erases those rows on `identity.AccountPurged`. A
  test finds the columns in the schema and fails for one that is missing.
- Whatever is kept about an account is in the export of a player's data
  (`operations.export.ExportPlan`), or listed there with why not: only what tells on another
  player is left out (`docs/decisions/0037`). A test fails for a column that is neither. New
  kinds of data also go into the privacy policy (`backend/src/main/resources/legal/privacy.html`)
  and `docs/store-listing.md`.
- What the landing page claims is what the store listing says (`docs/store-listing.md`): change both.
  It keeps no data and loads nothing from another host (`docs/decisions/0044`).
- An account is for somebody of 16 or older who agreed to the terms in force
  (`identity.account.Consents`, `docs/decisions/0034`). The date of birth is checked and never
  stored. Anything that creates an account goes through `Consents.record`.
- Data about the body is kept only by consent and shown to nobody else: body weight is the one
  such thing, read through `identity.UserDirectory.bodyweightOf` (`docs/decisions/0035`).
- Text one player writes for others to read goes through `platform.Wording.check` before it is
  stored (`docs/decisions/0036`). A post is not such text: the backend writes it.
- HeroWeight Plus sells new tools and looks, never anything the game is decided by, and nothing that was
  free before (`docs/decisions/0046`). Only Plus is offered, next to Free (`docs/decisions/0051`); the backend keeps
  three tiers (`docs/decisions/0049`): `membership` knows which
  one somebody has, and the module that has the thing decides what each tier gets. What only members get asks `membership.Memberships` when it
  is asked for; being a member is worked out from dates and never stored or copied. The app
  unlocks nothing by itself. `MEMBERSHIP_ENABLED` keeps Plus out of sight until it is on offer. `docs/membership.md` says what to ask
  for each thing, the looks included.
- The AI proposes and never saves, and what it answers is checked before anybody sees it
  (`docs/decisions/0048`). What it is told is `coach.ai.Brief` and nothing else: no name, no id, no weights.
  Anything new that is sent to it goes into the consent in the app, the privacy policy and the store listing.
- A line is logged at ERROR only when a person should look at it: each one is a report in
  GlitchTip and an alert (`docs/decisions/0033`). A request that was refused is not an error.
- Work happens on the branch of the next version, `version/<version>`, whose `mobile/app.json` says the same version.
  `main` is what is deployed: a merge there deploys the backend, and builds the app and sends it to App Store Connect
  if its version is new (`docs/decisions/0056`). So merge to `main` only when asked to release.
- An over-the-air update reaches the builds with the same `version` in `app.json`, so anything native (a package with
  native code, a plugin, a permission, the SDK) raises it. Send one only with `pnpm ota`, never with `eas update`,
  which leaves out the variables of `eas.json` (`docs/decisions/0055`).
- The app talks to the crash reporter in one place, `mobile/src/lib/reporting.ts`. Only errors
  are sent, with the account's id and nothing else about a person.
- Errors leave the API as problem documents carrying `requestId`. The app shows that id to the user.
  A failure the app reacts to is thrown as `platform.ApiException` with a `code`.
- A module reacts to another module's event in an `@ApplicationModuleListener` method. The event is
  stored in the outbox first and can arrive twice, so the listener must be safe to repeat
  (`docs/decisions/0015`). Events can also arrive out of order, and a failed listener is retried
  for a day (`docs/decisions/0018`).
- A write of a phone-created id starts with `platform.IdLocks.lock(id)`, so a retry that arrives
  together with the original waits its turn.
- Persistence is JPA with ids assigned up front (`platform.AssignedIdEntity`). Entities refer to other
  aggregates by id, never by association, and do not leave their transaction (`docs/decisions/0009`).
- Everything under `/api` needs an access token unless `identity.session.SecurityConfig` lists it as
  public. Controllers get the caller with `@AuthenticationPrincipal CurrentUser`.
- In the app, components come from `mobile/src/ui` and colours from the tokens in `src/global.css`.
  No raw colour values in screens, and text only through `Text` with a `variant`. The app has a light
  and a dark theme; check both. `docs/design-system.md` has the rules and the token names.
- A workout belongs to the phone until it is finished: screens change it through
  `mobile/src/training/store.ts`, never with a request of their own, and `sync.ts` sends it as a whole
  (`docs/decisions/0014`). A finished workout is final on the backend: it can be deleted, not
  changed. Every set of a session is a row (`SessionExercise.rows`), and it is logged once `sets` has
  one with the row's id: only ticked sets are sent (`docs/decisions/0041`). A plan that cannot be saved because the backend cannot be reached waits in the same
  store; screens read plans through `usePlans`, which lays what waits over what the backend has.
- A moment plays once. What the phone has shown is the phone's to remember, per user: the level
  (`progression/level-up.tsx`), the tier of every badge (`quests/tier-moment.ts`), and the
  workouts whose earned moment is still owed (`uncelebrated` in the training store).
- What is unread is a mark on the phone too (`mobile/src/unread`): a screen calls `useSeeing` with
  what is on it, and the tab bar compares that with what is there now.
- The tab bar is two files: the system's own on an iPhone (`(tabs)/_layout.ios.tsx`, glass from iOS 26)
  and the app's everywhere else (`(tabs)/_layout.tsx`). What is on it is in
  `mobile/src/navigation/tabs.ts`. The iPhone's draws all four tabs at the start, so what a tab does
  on being looked at asks `useIsFocused` (`docs/decisions/0043`).
- A player is shown by `PlayerAvatar`, never by a letter or an icon. A picture is drawn again by the
  backend before it is kept, and can be read by anybody who has its id (`docs/decisions/0039`).
- The game's art (rank emblems, rank cards, badge emblems, avatars, HeroWeight's own icons) is data in
  `mobile/src/ui/art`, drawn by the app and never an image file. It imports neither React nor
  React Native, so `pnpm art` can run it. A rank or a badge is found by the `id` the backend
  sends, and one the app has no drawing for still gets one (`docs/decisions/0030`).
- Game components (`mobile/src/ui/game`) take plain values and are shown with made-up data on the
  development-only `/gallery` screen. Made-up data stays there: a real screen shows what the API
  returns, and leaves out what it has no data for.

## Things that are easy to get wrong

- Expo and Spring Boot both move fast and the versions here (Expo SDK 58, Spring Boot 4.2) are newer
  than most examples online. Check the versioned docs before using an API from memory.
  `mobile/AGENTS.md` has the Expo specifics.
- Components are gluestack-ui v5 on Uniwind (Tailwind CSS 4), not shadcn, NativeWind or Tailwind 3:
  there is no `tailwind.config.js`. gluestack's installer stalls on Windows; `docs/design-system.md` says
  how to copy a component in by hand.
- `pnpm typecheck` checks links against the routes the Expo dev server last wrote to `.expo/types`.
  After adding or renaming a screen, start the dev server once before trusting it.
- A list screen with detail screens under it is `quests.tsx` next to `quests/[id].tsx`, not
  `quests/index.tsx`. The typed routes spell an index file in a folder `/quests/index`, so a link
  to `/quests` fails `pnpm typecheck` on a developer machine. CI has no route types and passes
  either way.
- A rank's emblem has colours of its own, written in `art/ranks.ts`. Everything else, a badge's
  emblem included, is coloured by tokens. A new rank in the rules needs an emblem: a test in the
  app compares `art/ranks.ts` with `backend/src/test/resources/progression/rules.json`.
- JPA writes rows in the order they were saved, not in the order foreign keys need: save the parent
  (`workout`) before its children (`workout_set`) when they are separate entities.
- Stop the Expo dev server before installing or removing packages. On Windows Metro holds files in
  `node_modules` open and the install fails part-way.
- Deployment goes through the `k3s-home-deploy` skill and the shared `k3s-config` repo. This app is
  `apps/heroweight` there (namespace `heroweight`, hosts `heroweight-api.jameseriksson.com` and, for the landing page,
  `heroweight.jameseriksson.com`). The old browser app that had the second host is gone.
- `@Transactional` rolls back on `ApiException`. Where a failure must still be recorded (a wrong
  password or code is counted, a reused refresh token ends its session) the method says
  `noRollbackFor = ApiException.class`, and must throw before it changes anything else.
- Tests that need the code from an email read it from `RecordingMailer`; Google and Apple are played by
  `TestIdentityProvider`. Both are wired in by `@ApiIntegrationTest`.
- A test video is a file whose first line says what the check is to find
  (`ScriptedVideoInspector.header`), so tests need no ffmpeg. `bootRun` does: without `ffprobe`
  and `ffmpeg` on the path every uploaded video fails its check. The container image has both.
- Tests have the AI played by `ScriptedCoach`, which fails or waits by what the wish says. A developer's machine has
  `StandInCoach` (`heroweight.coach.stand-in`, only in `application-local.yaml`) unless `ANTHROPIC_API_KEY` is set.
- The app offers to build with AI only when the backend has a key or the stand-in, and the player is shown Plus.
- S3Mock does not check the signature of a signed address, so an upload that works locally can
  still be refused by R2.
- A Spring bean is named after its class, across all modules. Two classes called `AccountErasure`
  in different packages stop the service from starting; a `@Bean` method named like a component
  does the same in tests.
- Moderation's events reach the other modules a moment later, like XP does. A test waits for the
  review to appear in the queue, and for what a decision or a sanction causes.
- XP is paid a moment after a workout is stored, by two listeners on other threads (integrity
  assesses, progression pays). A test waits for it (`await`), and the app asks again shortly after
  (`refreshProgressionSoon`); neither can read the XP from the answer to the request that caused it.
- A workout in a test must have ended recently and have its sets minutes apart. Sets that share one
  timestamp count as typed in afterwards and pay half; a fixed date in the past ends up too late
  to pay at all. A test that compares workouts waits for each to be paid before sending the next.
- Which quests today has depends on the date. A test reads the board and works with what is on
  it (the first of today's quests is always done by five sets of eight reps), and gives its player
  a time zone in which it is midday, so that no test runs across a midnight.
- A leaderboard is everybody's, and the tests share one database. A test that reads a ranking
  takes a board no other test puts players on, and gives its players a username to be listed by.
- Records order workouts by when they ended. A test that sets a record finishes each workout
  later than the one before, and one player uploads four videos a day at most in tests.
- A badge tier or a quest claim reaches the XP a moment later, through progression's listener. A
  test waits for the total, as for a workout.
- The Browser pane can already be signed in to somebody's local account. Leave it: seed an account
  of your own and open the app with the `mobile-web-local-backend-second-account` launch
  configuration, which is another origin and so another sign-in.
- The feed is by post id, and a post's id is made by the backend when it is written. A test that
  makes several posts must not expect them in the order it made them when they can share a
  millisecond; it asks for them by what they say.
- A push leaves after the notification's transaction, on another thread. A test reads it from
  `RecordingPushSender`, which waits for it; a token that contains `refused` or `lapsed` plays a
  phone that is gone.
- Publishing another module's event in a test needs a transaction around it
  (`TransactionTemplate`), or the outbox never hands it to the listeners.
- Push needs the EAS project id, which is in `app.json`, and credentials, which do not exist yet.
  Without them no push arrives, and the backend's `PUSH_ENABLED` stays off.
- `expo-dev-client` is installed, so `pnpm start` expects a development build on a phone;
  `pnpm start --go` is Expo Go. The browser (`pnpm web`) is the same either way.
- The day's limit on workout XP is quickly reached when players are prepared by script. A
  workout past it pays nothing, and so gets no earned moment: use another player, or wait for
  the UTC day to end.
- The privacy policy and the terms are pages the backend serves (`/legal/**`, public). A number
  on them that is a setting (the grace period, how long a video is kept) is compared with the
  setting by `LegalPagesTests`: change both. A new `LegalDocuments.TERMS_VERSION` makes every
  player agree again, so it is not for fixing a typo.
- A test that signs up sends a date of birth and the terms' version (`TestApi.requestSignUp`,
  `TestApi.confirmSignUp`); a new account through Google or Apple needs both as well.
- The prepared players are made through the API, so a change to the XP rules, the quests or the
  integrity thresholds can leave one of them short of their state. `PreparedPlayersTests` says which
  promise broke; the numbers are in `usertest.Cast`. It also fails for a player the script never
  names.
- The export hands out whole rows. A new column with a secret in it (a hash, a token) has to be
  named as hidden in `ExportPlan`, or the export gives it out.
- Cluster secrets use SOPS + age (`infra/SECRETS.md` in `k3s-config`), not Azure Key Vault, whatever
  older docs say. New secrets go into `apps/heroweight/secrets.sops.yaml`.
- In production health and metrics are on port 8081 (`MANAGEMENT_SERVER_PORT` in `k3s-config`),
  which the ingress does not route: `/actuator/health` answers 404 from outside, and
  `/api/v1/meta` is what to ask instead. Do not give `management.server.port` a default in
  `application.yaml`: with the random ports of the tests it puts health on a port of its own for
  every test. On the API's own port everything under `/actuator` but health and info needs an
  admin's token.
- A metric's label must not be called `job` or `instance`: Prometheus keeps those for the thing
  it scrapes and renames yours. The jobs are labelled `job_name`.
- A data health check only counts a gap that is an hour old, and only follows a workout from the
  moment the later module's migration ran in that database. A test that wants a check to find
  something makes the row old by hand, and `OperationsApiTests` makes the migrations a day old.
- The alerts' rules, the backup CronJobs and GlitchTip are in `k3s-config` (`apps/heroweight`,
  `apps/glitchtip`, `infra/observability`), not in this repository. Alertmanager's routes are in
  an encrypted Secret there, because it holds the address the mail goes to.
- Under heavy load the first thing requests wait for is a database connection (ten,
  `DATABASE_POOL_SIZE`). More of them is not the fix: the load check tried twenty, and the
  processor and the memory limit were the next thing in the way (`docs/operations.md`).
