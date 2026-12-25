# Architecture

The reasoning behind each choice is in [decisions/](decisions/). This page describes the shape.

## System

```
 Expo app (iOS, Android)
   │  HTTPS, /api/v1, generated client
   ▼
 Cloudflare tunnel → Traefik → Spring Boot API (k3s)  ──►  PostgreSQL (k3s, PVC)
   │                                   │
   │  presigned upload / signed read   │  presign, ffprobe, lifecycle
   └────────────────────────────────►  Cloudflare R2 (images, video)
```

One backend deployable, one database, one object store. Media never travels through the API.
Beside it on the cluster: Prometheus, Alertmanager, Grafana and Loki, which every app there
shares, a nightly backup of the database, and GlitchTip for crash reports
([operations.md](operations.md)).

## Repository

```
backend/      Spring Boot API (Gradle, Java 25)
mobile/       Expo React Native app (TypeScript)
site/         the landing page (static files, an image of its own)
docs/         this folder
.github/      CI workflows
api/          openapi.json, the API contract generated from the backend
docker-compose.yml   local PostgreSQL, Mailpit to catch email, S3Mock in place of R2
```

The manifests the cluster runs are not here: they are in `erikssonjames/k3s-config`
(`apps/heroweight`, `apps/glitchtip`, `infra/observability`).

## Backend

A modular monolith. Each module is a top-level package under `com.heroweight`; Spring Modulith verifies
in a test that modules only touch each other's public API.

| Module | Owns |
|---|---|
| `platform` | Request context, logging, error format, scheduled-job plumbing, build/version info, the privacy policy and the terms as pages, the words nobody may post |
| `identity` | Users, credentials, social logins, auth sessions, roles, the user's time zone, that the user is old enough and agreed to the terms, the body weight they chose to tell, and refusing a banned account |
| `training` | Exercise catalog (with the skill each exercise trains and the bounds of a set), workout plans, workouts, sets |
| `progression` | The rules of the game as data, XP ledger, levels, skills, ranks, the day's limit |
| `integrity` | Plausibility rules as data, the assessment of every workout, flags, XP holds, trust score, revoking a paid workout |
| `moderation` | The review queue, sanctions, appeals |
| `quests` | Quests and badges as data, which quests a day and a week have, what counts towards them, claims, videos handed in for skill quests |
| `media` | Videos: upload in parts, the check, how long each is kept |
| `records` | The best set of every exercise of every workout, personal records and the training analysis worked out from them, leaderboards with their standards, videos handed in for a place on one, the division a player competes in |
| `social` | Who follows whom, private accounts and blocks, the feed with its reactions and comments, what players report, and a player's profile put together from what progression, quests and records hand out |
| `notifications` | What players are told, which of it is pushed, the phones it is pushed to |
| `recap` | The weekly report: one stored per player and week, written on the Monday after and again when a session of the week changes |
| `membership` | HeroWeight Plus: who has which tier, and until when. Knows nothing about what is in it |
| `cosmetics` | Which avatars and card styles there are, and who may wear them: free, earned by level, or with Plus |
| `coach` | Workouts built with AI: who may ask and how often, that they agreed to it, what the AI is told, and the check of what it answers |
| `operations` | How the service itself is doing: the data health checks, how the jobs last fared, the numbers the alerts are made of. Reads every module's tables and writes to none of them. For the same reason, the export of a player's data |

Modules communicate through domain events stored in the Modulith event publication registry, which
acts as a transactional outbox in Postgres ([decision 15](decisions/0015-events-between-modules-use-the-outbox.md)).
A listener is an `@ApplicationModuleListener` method and has to cope with seeing an event twice.
One that failed is handed its event again every minute for a day
([decision 18](decisions/0018-failed-listeners-are-retried.md)). The chain a workout sets off is `WorkoutFinished → integrity assesses → WorkoutAssessed → progression awards or holds
the XP → LevelReached`. `WorkoutReviewed` follows a hold when an admin has decided it, and
`WorkoutDeleted` goes to both: integrity takes the workout out of the player's history, progression
reverses the XP ([decision 19](decisions/0019-a-workout-is-assessed-before-it-is-paid.md)).

Whatever needs a person to decide it waits in one queue, in `moderation`, which sits below the
modules that use it and knows nothing about what they hand it
([decision 21](decisions/0021-one-review-queue-that-other-modules-ask.md)):

```
integrity holds a workout → ReviewRequested → moderation queues it
reviewer decides → ReviewDecided → integrity → WorkoutReviewed → progression pays, or closes

reviewer sanctions → SanctionImposed → integrity revokes → WorkoutRevoked → progression reverses
sanction lifted    → SanctionLifted  → integrity restores → WorkoutReinstated → progression gives back
```

Quests hang off the same chain, next to progression
([decision 24](decisions/0024-quests-count-workouts-and-are-claimed.md)):

```
WorkoutAssessed → quests takes the workout in → a badge tier is reached → RewardEarned → progression pays
player claims a finished quest → RewardEarned → progression pays
WorkoutDeleted, WorkoutRevoked → quests stops counting it → RewardWithdrawn → progression takes back

player hands in a video → ReviewRequested (QUEST_VIDEO) → moderation queues it, media keeps the video
reviewer decides → ReviewDecided → quests: the skill quest can be claimed, or another video handed in
```

Quests store what a workout was (its day, its sets per exercise) and what was paid. Where a player
stands in a quest is counted from those rows each time it is asked.

Records hang off the same chain, and are the one module that listens to training and to integrity
about the same workout ([decision 26](decisions/0026-a-record-is-counted-and-a-leaderboard-takes-a-video.md)):

```
WorkoutFinished → records keeps the best set of each exercise (integrity passes no weights on)
WorkoutAssessed → records: the workout counts, or waits for a reviewer
WorkoutDeleted, WorkoutRevoked → records stops counting it; a video of it that still waits leaves the queue

player hands in a video of a set → ReviewRequested (RECORD_VIDEO) → moderation queues it, media keeps the video
reviewer decides → ReviewDecided → records: the set is on its leaderboard, or another video can be handed in
```

A personal record and a ranking are both worked out when they are read: the best set among the
workouts that count, and the best accepted set of every player. A leaderboard asks
`moderation.LeaderboardExclusions` who is left out, every time.

The feed and the notifications sit at the end of every chain, and nothing depends on either
([decision 28](decisions/0028-milestones-post-themselves-and-a-workout-is-shared.md),
[decision 29](decisions/0029-a-notification-is-a-row-and-a-push-on-top.md)):

```
LevelReached, RewardEarned, RecordsBroken, LeaderboardEntered → social posts a milestone
player shares a finished session → social asks training what it was, and posts it
WorkoutDeleted, WorkoutRevoked, RewardWithdrawn → social writes down that the thing no longer holds

player reports a post, a comment or a player → ReviewRequested (REPORT) → moderation queues it
reviewer decides → ReviewDecided → social removes what was reported, or leaves it
    → ReportAnswered (to whoever reported it), ContentRemoved (to whoever it was taken from)

FollowStarted, FollowRequested, PostReacted, PostCommented, ReportAnswered, ContentRemoved,
RewardEarned (a badge's tier), ReviewDecided, SanctionImposed, SanctionLifted
    → notifications writes a row in the player's list → a push to the phones that are signed in
```

A feed is put together when it is read: the posts of the people a player follows, without what
is withheld, as far as `social.graph.Graph` says the reader may read them
([decision 27](decisions/0027-following-is-one-way-and-an-account-can-be-private.md)). Nothing is
copied to a follower.

`membership` sits low, on `identity` alone, so that any module can ask it. One with something only
members get calls `Memberships.require` when the thing is asked for, or `tierOf` where the tiers differ, and
the app shows Plus when it is refused ([decision 46](decisions/0046-plus-sells-tools-and-looks-never-the-game.md)).
`identity` lies below it, so for avatars and card styles it declares what it asks (`AppearancePolicy`) and
`cosmetics` answers. [membership.md](membership.md) lists what there is to ask.

`recap` sits on top of `records`, `progression` and `quests`, and only `notifications` depends on it, through
its event. It keeps one row of `weekly_report` per player and week, with the numbers of the week as JSON. Each of
the three modules counts its own part for a week when asked (`records.TrainingWeeks`, `progression.XpWeeks`,
`quests.RewardWeeks`) ([decision 53](decisions/0053-a-weekly-report-is-written-once-and-kept-true.md)):

```
WorkoutAssessed → recap: the session's week will have a report, due the Monday after at 08:00 the player's time
WorkoutReviewed, WorkoutRevoked, WorkoutReinstated, WorkoutDeleted → recap: that week and the later ones are due again
the job weekly-reports writes what is due → WeeklyReportReady (once, for the week that just ended) → notifications
```

`coach` sits on top of `training` and `membership`, and nothing depends on it. It asks training for the
catalog and for what was trained lately, asks Claude, and keeps a proposal. Saving it as a plan is an
ordinary request from the app to training
([decision 48](decisions/0048-the-ai-proposes-a-workout-and-is-told-little.md)):

```
app puts a draft with an id of its own → WORKING, answered at once
    → after the transaction: Claude is asked → the answer is checked → READY, or FAILED and no try used
app asks for the draft every two seconds → shows the proposal → the plan editor → saved as any plan
```

A ban is the one effect between modules that is a call and not an event: `moderation` calls
`identity.AccountAccess`, because identity is what every module builds on and cannot listen to any
of them ([decision 22](decisions/0022-sanctions-and-the-one-appeal.md)).

### Rules every module follows

- **Ids for phone-created data come from the phone** (UUIDv7) and writes are idempotent. Offline
  logging and safe retries depend on it.
- **XP is an append-only ledger.** Totals are kept next to `xp_event` and change in the same
  transaction as the row that explains them. A hold, a release or a reversal is a new row, never an
  update. Held XP is not part of the totals until its release row.
- **Self-reported data is paid on integrity's word.** A workout is assessed before it is paid.
  What cannot be true is refused at input (the catalog's bounds); what is unlikely is flagged, and
  held for a person when it is severe.
  A level is not stored: it is worked out from the XP with the rules in force
  ([decision 16](decisions/0016-skills-levels-and-the-first-numbers.md)), and only the backend does
  that.
- **Game rules are versioned data**: exercise catalog, XP rules, the level curve, ranks, caps,
  plausibility thresholds, quest definitions. Changing a number must not need an app release. The
  progression rules are rows of `progression_rules`, and every ledger row names the version that set
  its amount. The plausibility thresholds are rows of `integrity_rules`, named by every assessment.
  A quest is a row of `quest` and a badge a row of `badge`; neither is edited once players have
  been paid on it, so new numbers are a new row under a new id.
- **A day is the player's own where the game counts in days.** The account has a time zone, which
  the app keeps up to date. Quests and the streak use it. The day's limit on workout XP does not:
  it stays on the UTC day.
- **Schema changes go through Flyway and follow expand/contract**, because old app versions stay
  installed on phones.
- **Anything that changes XP or a moderation state writes an audit row.** For XP the ledger row is
  that record.

### Auth

Short-lived JWT access token plus a rotating opaque refresh token, stored hashed in `auth_session`
(device, app version, last seen, revoked). That row is the session: the clean-up job prunes it and
logs are keyed on it. For Google and Apple the app obtains an ID token natively, the backend verifies
it and issues its own tokens.

- **The access token** (15 minutes) names the user, the auth session and the roles, so a request is
  authorised without a database lookup. Controllers in any module take the caller as
  `@AuthenticationPrincipal CurrentUser`. A role change or a revoked session takes effect when the
  token is next renewed.
- **The refresh token** is replaced every time it is used. The one it replaced keeps working for two
  minutes, because a phone with poor reception can lose the reply and has only the old token to retry
  with. An old token arriving later than that means it was copied, and ends the session.
- **Everything needs a token** except `/api/v1/meta`, `/api/v1/auth/**`, health, the API document
  and the pages under `/legal`.
  `/api/v1/admin/**` also needs the `ADMIN` role, and so does the rest of `/actuator`. A module
  keeps its admin endpoints itself (`/api/v1/admin/users`, `/api/v1/admin/integrity`,
  `/api/v1/admin/reviews`, `/api/v1/admin/sanctions`, `/api/v1/admin/operations`). Other players are under `/api/v1/players`, `/api/v1/feed` and
  `/api/v1/social`, and are not under `/api/v1/me` on purpose: a banned account reaches none of
  them. The first admins are the accounts whose address is in
  `ADMIN_EMAILS`; after that admins grant the role.
- **A banned account** still signs in, and its access token says `banned`. With such a token only
  `/api/v1/me/**` and `/api/v1/sanctions/**` answer; everything else is refused with
  `account_banned`. Like a role change, a ban reaches a device when its token is next renewed.
- **An account is for somebody of 16 or older who agreed to the terms**
  ([decision 34](decisions/0034-sixteen-or-older-and-the-terms-are-agreed-to.md)). Sign-up asks
  for the date of birth, checks it and does not keep it, and names the version of the terms it
  was shown. An account that has not done both, because it is older than the question or the
  terms have changed, is asked by the app before anything else.
- **An account is created only after its address is proven.** Signing up emails a six-digit code;
  the account exists once that code comes back with the password. Until then the sign-up is a row in
  `pending_sign_up`. So every address on an account belongs to its owner, and there is no
  "unverified" state. Password reset uses the same kind of code.
- **Joining accounts.** A Google or Apple sign-in whose email the provider vouches for signs in to the
  account with that address, if there is one. An address the provider does not vouch for is not stored.
- **The app** keeps the tokens in the keychain / keystore (`expo-secure-store`), renews the access
  token just before it expires, and repeats a request once if the token is rejected anyway.

### Scheduled jobs

`@Scheduled` methods guarded by ShedLock (a lock table in Postgres), so two replicas never run the
same job at once. Running: session clean-up, account clean-up (erases accounts whose deletion
grace period is over, removes expired email codes), abandoned-workout clean-up (removes workouts
that were started and never finished), the retry of failed events, the check of uploaded videos
(every few seconds, for the ones whose check did not run when the upload ended), video
clean-up (hourly: uploads that were given up, videos nothing was made of, rejected ones that were
kept long enough), and push receipts (every five minutes: asks Expo what became of the pushes
sent a quarter of an hour ago, and forgets phones that are gone). The data health checks run every hour, and a heartbeat every five minutes says that the scheduler is alive. Quests need none: a day's quests are drawn when the day is first asked about,
and the streak is counted from the workouts
([decision 25](decisions/0025-the-streak-counts-weeks-in-the-players-own-time.md)). Records need none either:
nothing about a record is stored that a job would have to keep right.

Every job runs its body through `platform.jobs.JobRunner`, which tags the log lines, catches and
logs a failure, and writes down in `job_run` how the run went. A job that fails, or that has
stopped running, shows on the admin's Operations screen and in an alert.

### The service checks its own data

Once an hour the job `data-health` runs the data health checks
([decision 31](decisions/0031-the-service-checks-its-own-data.md)). A check is a query for rows
that should not exist, and most of them look for the gap a lost event leaves between two
modules: a finished workout integrity never assessed, an assessed one the ledger, quests or
records never heard of, a claimed quest that was never paid, a decision that did not reach the
module that asked, something left of an erased account. Two are about one module's own books:
the ledger adds up to the totals kept next to it, and no event has outlived its day in the
outbox.

They live in `operations`, the one module that reads the tables of all the others, because a
gap between two modules can only be seen from outside both. It writes to none of them. A finding
is kept with its first few rows as sentences, shown, counted in a metric and alerted on. It is
never repaired by the service: a person decides.

### A player's data

The privacy policy, the terms, how to delete an account and where to ask for help are pages the
backend serves under `/legal`, from plain HTML in `src/main/resources/legal`. The stores link to
them, the app opens them, and `/api/v1/meta` names the versions in force.

A player takes a copy of everything kept about them with `GET /api/v1/me/export`
([decision 37](decisions/0037-a-players-copy-of-their-data-and-how-erasure-stands.md)). It is
built in `operations`, from one list of queries (`export.ExportPlan`), and a test compares that
list with every column of the schema that names an account. Erasing an account is the event
`AccountPurged`, which every module answers by erasing what it holds; the data health check
`erased-accounts-forgotten` is the proof that all of them did.

Body weight is the one thing kept by consent
([decision 35](decisions/0035-body-weight-is-the-players-to-tell.md)): optional, on the account,
erased when the consent is taken back, and given to other modules only through
`identity.UserDirectory.bodyweightOf`.

What one player writes for others to read is checked against a list of words before it is
stored (`platform.Wording`), can be reported, and is then a reviewer's to decide
([decision 36](decisions/0036-what-players-post-is-filtered-reported-and-answered-within-a-day.md)).

### API

REST under `/api/v1`. Errors are RFC 9457 problem details. Besides `requestId`, a problem the app
reacts to carries a `code` (`email_taken`, `invalid_code`, …; throw `platform.ApiException`), and a
failed validation lists the offending fields in `errors`. A field without a value is left out of a
response, not sent as `null`. The OpenAPI document is generated from the code and the mobile client is
generated from that document.

## Mobile

Expo with Expo Router. Signed in, the app is four tabs (Train, Workouts, Feed, Profile) inside a
stack, so a screen such as Account opens over the tab bar. TanStack Query holds server state; the answers the app needs without a connection (account,
catalog, plans, history, levels) are also kept on the phone and restored at launch
(`src/api/persistence.ts`). TanStack Form handles forms.

Workouts are the one thing the phone owns ([decision 14](decisions/0014-a-workout-syncs-as-a-whole.md)).
The workout being logged, and finished ones the backend has not confirmed, live in
`src/training/store.ts`, written to the phone's storage on every change and keyed by user.
`src/training/sync.ts` sends each as a whole whenever it changed, and again every 15 seconds while
something is waiting. Lists show such a workout at once, marked `Not synced`. A planned workout
is the backend's, but one that is saved or deleted while the backend cannot be reached waits in
the same store and goes out with the same sync; `usePlans` lays what waits over what the backend
has.

XP is the backend's. The app shows the levels it is sent (`src/progression`) and asks again a
moment after it sent a finished workout or deleted one, because the payout follows the request
through the outbox. What the backend noted about a workout comes the same way (`src/integrity`):
the session's screen shows the sentences it is sent and decides nothing itself. The one check the
phone does make is the catalog's bounds, when a set is logged. The level-up screen is the phone's own business: it remembers the highest level
it has shown and comes up when the backend reports a higher one. The other moments are remembered
the same way: the tier of every badge the phone has shown (`src/quests/tier-moment.ts`), and
which workouts finished on it still have an earned moment to play (`uncelebrated` in the store).

The design system has three layers: tokens in `mobile/src/global.css`, base components from
gluestack-ui in `mobile/src/ui`, and game components on top (level card, quest card, XP chip). Classes
are Tailwind CSS 4, turned into styles by Uniwind. The app follows the device's light or dark setting.
Icons are Lucide, drawn with `react-native-svg` and named by meaning. [design-system.md](design-system.md)
maps the design system to the code. Admin screens are part of the app, gated by role: the review
queue (`/admin/reviews`), what was decided in it (`/admin/decided`), a player's page
(`/admin/player/[id]`) and how the service itself is doing (`/admin/operations`).

Moderation is the backend's too (`src/moderation`). A player reads the sanctions on their account
and appeals under `Account standing`, which Profile only shows to somebody who has one. A banned
account sees one screen and nothing else. A request that is refused because the token says
"banned" is tried once more with a new token, so a lifted ban is over at once.

A video is sent to the object store in parts by `src/media/upload.ts`, which asks the backend
where each part goes and where to go on after an interruption. A player uploads one on the screen
of a skill quest; `/video-trial`, in development builds, sends one through the pipeline without
handing it in.

Quests are the backend's (`src/quests`). The app shows the board it is sent: the streak and
today's quests on Train, every quest with its claim on `/quests`, a skill quest with its video on
`/quests/[id]`, the badges on the profile. It asks again a moment after a workout was sent or a quest
claimed, as it does for XP. The one thing the phone keeps itself is a video picked for a skill
quest or a leaderboard and not handed in yet (`src/media/video-drafts.ts`): the ids it will be sent
under and where the file is, so an upload that was cut off goes on where it stopped. The app also tells the
backend the phone's time zone when it differs from the one on the account.

Records are the backend's (`src/records`). A session's screen lists the personal records the
session set, `/records` the player's best in every exercise, `/leaderboards` the boards and the
division the player competes in, and `/leaderboards/[id]` one board: its standard, the player's
best set with the video hand-in, and the ranking in either division. Getting a video and handing
it in is one component for skill quests and leaderboards (`src/media/video-proof.tsx`).

`/records/[id]` is the history of one exercise: a line chart for each measure (`src/ui/line-chart.tsx`),
of the last 90 days or with HeroWeight Plus of all time, and every session with it. The backend makes the
cut and works the rest out when it is asked, from the same workouts as the records.

The training analysis is for members of HeroWeight Plus ([decision 52](decisions/0052-training-analysis-counts-and-does-not-judge.md)):
`/analysis` for all of the training in a period next to another one, `/analysis/[id]` for one exercise and
`/analysis/muscles/[muscle]` for every set that trained a muscle. In the backend it is `records.analysis`, which takes the
sets and what each exercise trains from `training` when it is asked and keeps nothing. The days somebody picked
travel between the three screens in their addresses (`src/records/period.ts`), and the answers are not kept on
the phone. The body is drawn from `src/ui/art/body.ts`.

`/reports` is the archive of weekly reports and `/reports/[id]` one report (`src/reports`): what the week came
to, and for members what it is compared with. Every number is the backend's; `words.ts` names them, and
`share.tsx` makes a picture of the ones the player ticks, on the phone.

`/plan/build` has a workout built by AI (`src/coach`). The backend says whether it is offered, whether the
player agreed to it and how many tries are left. The screen asks for a draft under an id of its own, asks
again every two seconds until it is done, and opens the proposal in the plan editor through `plan-draft.ts`
without saving it. `Your data` takes the agreement back.

Other players are the backend's (`src/social`). The Feed tab shows the posts it is sent, each in
the backend's own sentences, with the reader's reaction and the way to the comments. A player's
profile (`social/player-profile.tsx`) is the same screen at `/players/[id]` and on the Profile tab, where
the player's own settings are behind a gear (`/settings`): their level card, the follow button, and
`Progress` (skills, streak, badges, latest records, from `GET /api/v1/players/{id}/progress`; on the player's
own, also held XP and the ways to records, weekly reports, analysis and leaderboards) or `Posts`
([decision 54](decisions/0054-a-profile-shows-the-game-to-everybody.md)); a post
with its comments is `/posts/[id]`. None of it is kept on the phone. Who sees what is decided by
the backend on every request, so the app never hides anything itself.

Notifications are a list the backend keeps (`src/notifications`). The bell on Feed shows whether
something is unread, asked for once a minute. On a phone, `push.ts` asks for permission, gets a
token from Expo and registers the phone under a name it gives itself; a push that is tapped opens
the screen its notification leads to. In the browser there is no push (`push.web.ts`). Signing
out takes the phone off the list first.

## Media

Private R2 bucket; S3Mock stands in for it locally and in tests. The app asks the API where to send
a video and uploads it directly, in parts, to signed addresses. The backend keeps the books: it
asks the store which parts arrived and joins them
([decision 23](decisions/0023-videos-go-to-the-object-store-in-parts.md)). A video moves through
`uploading → uploaded → checking → ready` (or `failed`), and after a review to `approved` or
`rejected`. The check copies the file out, validates it with ffprobe and takes a poster frame with
ffmpeg. Playback uses signed addresses that work for fifteen minutes. Media shows a video to its owner
and to reviewers; the one video anybody else watches, that of a set on a leaderboard, is handed
out by records, which asks media for the address
([decision 27](decisions/0027-following-is-one-way-and-an-account-can-be-private.md)). A video is only kept while
it is evidence for something: one that nothing is made of is removed after a day, a rejected one
after thirty.

## Observability

Logs are JSON. Every line written while handling a request carries:

| Key | Meaning | Source |
|---|---|---|
| `requestId` | One HTTP request | `X-Request-Id` header, generated if absent |
| `clientSessionId` | One launch of the app | `X-Client-Session-Id` header |
| `sessionId` | The auth session (`auth_session` row) | access token (from section 1) |
| `userId` | The signed-in user | access token (from section 1) |
| `appVersion`, `platform` | The client build | `X-App-Version`, `X-Platform` headers |
| `service.version` | The backend build | build info |

The response echoes `X-Request-Id`, and the app tags its own error reports with the same ids, so one
person's session can be followed across phone and server.

**Errors** are reported to GlitchTip on the cluster, through Sentry's SDKs
([decision 33](decisions/0033-crash-reports-go-to-glitchtip.md)). In the backend every line
logged at ERROR is a report, with the log keys as tags. In the app an error nothing caught
reports itself, and a screen that fails to draw is caught by the router's error boundary
(`src/app/_layout.tsx`), which reports it and shows `CrashScreen` with the id of this launch.
`src/lib/reporting.ts` is the one place the app talks to the SDK. Only errors are sent, and
nothing at all without `SENTRY_DSN` or `EXPO_PUBLIC_SENTRY_DSN`.

**Metrics** are served at `/actuator/prometheus`: what Spring Boot measures (requests by
endpoint and status, the JVM, the connection pool) and the service's own numbers
(`operations.status.OperationsMetrics`: findings per data check, each job's last success,
unhandled events by age, the review queue, the database's size). In production health and
metrics are on a port of their own (`MANAGEMENT_SERVER_PORT`) that the ingress does not route,
and only there are the metrics given out without a token. Prometheus reads them, its rules make
the alerts, and Alertmanager mails them. [operations.md](operations.md) lists every alert and
what to do about it.

## Versioning and deployment

- The backend version is the Gradle project version; the commit is injected at build time. Both are
  served by `GET /api/v1/meta` and `/actuator/info`.
- CI pushes an image tagged `main-<unix ts>-<sha7>` on every commit to `main`, which is the convention
  Flux image automation on the cluster expects. Release tags (`vX.Y.Z`) additionally push a semver tag.
- `/api/v1/meta` also returns the minimum supported app version, so old clients can be told to update.
- The app is built with EAS Build. A merge to `main` with a new `version` in `app.json` builds it and sends it to
  App Store Connect ([decision 56](decisions/0056-a-merge-to-main-releases-the-app.md)); work on a version is done
  on its branch, `version/<version>`. A fix that is only JavaScript can be sent to installed builds of the same
  version with `pnpm ota`, over EAS Update ([decision 55](decisions/0055-fixes-reach-the-app-over-the-air.md)).
  [beta.md](beta.md) says how.
