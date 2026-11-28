# Roadmap

GymQuest is built in sections. Each section gets its own detailed plan when it is started; this file
tracks the order, what each one delivers, and the questions that must be answered when it begins.

Status values: `not started`, `in progress`, `done`.

| # | Section | Delivers | Needs | Status |
|---|---|---|---|---|
| 0 | Foundation / walking skeleton | Monorepo, backend + app skeleton, keyed logging, versioning, CI, local stack, first deploy | — | done |
| 1 | Identity & accounts | Sign-up/in (email, Google, Apple), sessions, profile, roles, account deletion | 0 | in progress: see below |
| 1.1 | Design system foundations | The GymQuest design system in code: tokens for light and dark, gluestack-ui components, the code input, polished sign-in screens | 1 | done, except a run on a real phone |
| 1.2 | Email that arrives and looks right | A designed HTML email and a sender that is not `no-reply` | 1 | done, except where it lands (see below) |
| 2 | App shell & game components | Navigation and tab bar, game components (level card, quest card, XP chip, reward moments), app icon and splash | 1.1 | done, except a run on a real phone (see below) |
| 3 | Exercise catalog & workout logging | Catalog (weights, bodyweight, holds), plan a workout, log set by set offline-first, history | 1, 2 | done, except a run on a real phone (see below) |
| 4 | Progression: XP, levels, ranks | XP ledger, uncapped RuneScape-style curve, skills, rank tiers, level-up moments, balancing simulator | 3 | done, except a run on a real phone (see below) |
| 5 | Integrity | Hard bounds, daily cap, plausibility rules, flags, XP holds, trust score | 4 (built alongside) | not started |
| 6 | Media & review | R2 upload pipeline, video processing, admin review queue, sanctions | 1 | not started |
| 7 | Quests & badges | Quest engine (daily, weekly, milestone, streak, skill, quest lines), rewards, video-verified quests | 4, 5, 6 | not started |
| 8 | PRs | Automatic personal PRs; global PR submissions with video, leaderboards | 3, 6 | not started |
| 9 | Social | Follow, privacy, feed, reactions, comments, push, report/block | 4, 7, 8 | not started |
| 10 | Art: ranks & quest icons | Custom SVG set for ranks, quest categories and badges (parallel track from section 2) | 2 | not started |
| 11 | Operations hardening | Full job set, health-check dashboard, alerting, backups and restore drill, load check | all | not started |
| 12 | Launch readiness | Privacy policy, GDPR export/delete, store listings, UGC compliance, beta rollout | all | not started |

## Section 1: where it stands

Done and tested: the whole backend (email and password, Google and Apple ID tokens, rotating sessions,
sign-up and password reset by emailed code, profile, roles, account deletion with a grace period,
clean-up jobs), and in the app: sign-up with the emailed code, sign-in, password reset, choosing a
username, and the account screen (profile, password, signed-in devices, sign out, delete). It runs in
production, and a sign-up there has delivered its code through Resend.

Left before the section is done:

- **Email that arrives.** Mail is delivered, but to spam. That is step 1.2.
- **Google and Apple buttons in the app.** The backend endpoints exist. The app side needs OAuth client
  ids from Google Cloud, Sign in with Apple enabled for the bundle id, the native libraries
  (`expo-apple-authentication`, a Google sign-in library) and a development build on a phone to test on.
  Set `GOOGLE_CLIENT_IDS` / `APPLE_CLIENT_IDS` on the backend at the same time.
- **Changing the email address** of an account. Nothing needs it yet.

## Step 1.1: what it covered

Section 2 was to deliver the design system. Its foundations were pulled forward because the first
screens already needed them: the tokens of the GymQuest design system for both themes, the base
components on gluestack-ui ([decision 13](decisions/0013-gluestack-on-uniwind.md)), the six-box code
input, and the sign-in, sign-up, password and account screens rebuilt on them.
[design-system.md](design-system.md) says where each part lives. Section 2 keeps the app shell and the
game components. Not yet done: a run on a real phone, which is the first test of gluestack and Uniwind
outside the browser.

## Step 1.2: what it must do

Sign-up and password-reset emails land in spam and are plain text. Resend's own checks flag two things:
the sender is `no-reply@`, and mail goes out from the root domain.

Done in code:

- Every email is a designed HTML email with a plain-text alternative that says the same, built from
  one `EmailContent` (`backend/.../platform/EmailContent.java`), in the design system's light colours,
  with the code set large.
- The sender is `GymQuest <gymquest@jameseriksson.com>`, here and in `k3s-config`. A `Reply-To` can be
  configured (`MAIL_REPLY_TO`).

Left:

- **See where it lands.** Sign up against production and check the inbox. The sender has little
  reputation yet, so the first emails can still be filtered; marking one as "not spam" helps.
- **A mailbox for replies.** `gymquest@jameseriksson.com` is the sender; if nothing reads it, set
  `MAIL_REPLY_TO` to a mailbox that is read.
- **A subdomain for sending, before launch.** Resend lists it as a possible improvement: mail from
  `something.jameseriksson.com` keeps this app's reputation apart from other mail on the root domain.
  It needs its own domain in Resend (a verified root does not cover subdomains), DNS records at
  GoDaddy, and then a change of `MAIL_FROM`. `mail.jameseriksson.com` is already used by the root
  domain's own Resend setup, so pick another name. Not needed before there is real volume.

## Section 2: where it stands

Done, and checked in the browser in both themes:

- **The app shell.** Four tabs, `Train`, `Workouts`, `Progress` and `Profile`
  (`mobile/src/app/(app)/(tabs)`), with the account screens opening over them. The tabs hold only what
  works today: `Start workout` is disabled, lists show their empty state, and the level card, the
  streak and the quests are left out until sections 3, 4 and 7 have something to put in them. The
  build information moved to `Profile`. A build older than the backend's minimum is stopped at an
  "Update GymQuest" screen.
- **The game components** (`mobile/src/ui/game`): level card, quest card and quest row, the XP, held,
  tier and streak chips, session and badge rows, the reward layer (halo, sparkles, counting amount,
  shine), the earned moment and the level-up screen. They take plain values, not API types; the
  section that brings the data maps it. With reduce motion on, nothing moves.
- **A gallery** at `/gallery`, in development builds only, showing every one of them with made-up
  data and a theme switch. It is linked from `Profile`.
- **The mark, the app icon and the splash.** A dumbbell tilted upwards with two sparkles, white on
  `primary`. `mobile/scripts/render-brand.mjs` (`pnpm brand`) draws every image from one description.

Left:

- **A run on a real phone**, shared with step 1.1. New here and unseen outside the browser: the tab
  bar above the home indicator, the glow (a `boxShadow`), the haptic, and the icon and splash, which
  need a build (`ios.icon` is an Icon Composer document written by hand).
- **The game components a player sees so far** are the session rows on `Train`, since section 3.
  Section 4 brings the level card and the level-up screen, section 7 quests and badges.

## Section 3: where it stands

Done, tested on the backend and checked in the browser in both themes:

- **The exercise catalog.** 72 exercises of three kinds: weights (weight and reps), bodyweight
  (reps, with added weight if any) and holds (seconds). It is data in the `exercise` table, seeded
  and changed by migrations, served by `GET /api/v1/exercises` and kept on the phone.
- **Planned workouts.** A name and a list of exercises with target sets and reps or seconds, made
  and edited on the `Workouts` tab. The phone names them (UUIDv7) and saving is a repeatable `PUT`.
- **Logging.** `Start workout` on `Train` starts a freestyle session, a plan starts one with its
  exercises lined up. Sets are logged one by one, each field starting from the set before. The
  workout lives on the phone and is sent to the backend as a whole after every change
  ([decision 14](decisions/0014-a-workout-syncs-as-a-whole.md)), so it can be logged and finished
  without a connection and catches up by itself.
- **History.** `Train` shows the latest sessions, `All sessions` the rest a page at a time, and a
  session opens to its totals and sets. A session the backend does not have yet is listed at once,
  marked `Not synced`.
- **The app opens offline.** The account, the catalog, the plans and the history are kept on the
  phone (TanStack Query's persisted cache).
- **The outbox.** Training erases a purged account's data on `AccountPurged`, the first event
  handled across modules ([decision 15](decisions/0015-events-between-modules-use-the-outbox.md)).
  `WorkoutFinished` is published for section 4 to listen to.

Left, or left out on purpose:

- **A run on a real phone**, shared with sections 1.1 and 2. New here: AsyncStorage outside the
  browser, the number keyboards on the set fields, and logging with the phone really offline (in the
  browser it was tried by stopping the backend).
- **A finished workout cannot be edited.** It is final on the backend. Since section 4 it can be
  deleted, which takes back the XP it paid.
- **Saving a plan needs a connection.** Plans can be read and started offline, not changed.
- **No exercises of the player's own, and no admin screen for the catalog.** The catalog changes by
  migration. Custom exercises raise questions for integrity (bounds) and records (comparability).
- **Only kilograms.** Pounds are a display setting for later; the backend stores kg.
- **Per-exercise bounds** are section 5's. The API only refuses nonsense (more than 1,000 reps,
  1,000 kg or a day).
- **Exercises in a plan cannot be reordered**, only removed and added again.

## Section 4: where it stands

Done, tested on the backend and checked in the browser in both themes:

- **The rules are data.** What a workout pays, what a level costs and where the ranks begin are one
  JSON document per version in `progression_rules`. `./gradlew simulateProgression` plays a casual,
  a consistent and an obsessive player through a set of rules; the first numbers were chosen with
  it ([decision 16](decisions/0016-skills-levels-and-the-first-numbers.md)).
- **The ledger.** A finished workout is paid through the outbox: one row in `xp_event` per skill it
  trained, 100 XP for a full set, less for short sets and for very many of them. Paying is safe to
  repeat. The player's totals are kept next to the ledger; levels are worked out from them.
- **Four skills, an overall level, a total level and ranks.** Every exercise trains Push, Pull, Legs
  or Core. `GET /api/v1/progression` serves the lot, `GET /api/v1/progression/workouts` what single
  workouts paid.
- **Deleting a finished workout** takes its XP back with reversal rows
  ([decision 17](decisions/0017-a-finished-workout-can-be-deleted-not-edited.md)).
- **A failed listener is retried** every minute for a day
  ([decision 18](decisions/0018-failed-listeners-are-retried.md)).
- **In the app.** The level card on `Train` and `Progress`, the rank, the total level and the four
  skills on `Progress`, the XP on every paid session row, the earned moment on the screen of a
  workout that was just finished, the level-up screen over whatever screen is open, and
  `Delete session` on a session's screen. The levels are kept on the phone for opening offline.

Left, or left out on purpose:

- **A run on a real phone**, shared with the sections before. New here: the earned moment and the
  level-up screen as a player meets them, with the haptic.
- **Workouts finished before this section are not paid.** Nothing goes back over old workouts.
  Production holds only test data, so nothing was lost; a backfill would be a job that publishes
  `WorkoutFinished` again for workouts without ledger rows.
- **No limit across workouts.** A workout stops paying after 45 sets, but ten workouts in a day pay
  ten times. The daily cap is section 5's.
- **XP does not follow the weight or the player's own baseline.** A full set pays the same whatever
  was on the bar. Decision 7's "effort relative to the user's own baseline" needs the history
  section 5 builds for plausibility, and belongs with it.
- **Held XP.** The ledger has awards and reversals. Holds, and the `XP held` chip, come with
  section 5.
- **The earned moment only plays on the session's own screen.** A workout finished offline and
  paid later shows its XP in the lists without a moment; the level-up screen still comes.
- **Ranks have names, no art.** The rank is a word on `Progress`. The artwork is section 10's, and
  finds a rank by its `id`.
- **Nothing listens to `LevelReached` yet.** The feed and push notifications will (section 9).
- **The ledger health check** (ledger sum equals the kept total) is still section 11's.

## Notes that shape specific sections

**4 — Levels.** RuneScape's curve, with the three constants taken from the rules:

```
xp(L) = floor( 1/divisor * Σ(n = 1 .. L-1) floor(n + base * 2^(n/doubling)) )
```

RuneScape itself uses 300, 7 and 4. The game runs on 1400, 14 and 4 for the overall level, because
with a doubling every 7 levels the first week of training already reaches level 45. The formula
continues past 99, which gives "no cap" for free.

**5 — What section 4 leaves it.** `WorkoutFinished` carries the sets, and progression pays on it
directly. When integrity scores a workout first, it sits between the two: progression then pays on
integrity's verdict instead of on the workout itself. The ledger keeps the source of every row, so
a cap can count workout XP apart from quest payouts.

**7 — Quests.** Definitions are data. An objective is a declarative criterion (metric, exercise filter,
threshold, time window) evaluated against training events. Prerequisites make quest lines possible.

**9 — Feed.** Read-time fan-out (query by followed ids, cursor paging) is enough at this scale. The
event model allows write-time fan-out later.

## Open questions, by the section that must answer them

- **1** — Settled. Email goes through Resend over SMTP and carries a code, not a link
  ([decision 10](decisions/0010-email-codes-over-smtp.md)). Aggregates are persisted with JPA
  ([decision 9](decisions/0009-jpa-for-persistence.md)). Account deletion has a 30-day grace period
  ([decision 11](decisions/0011-account-deletion-grace-period.md)). An account is only created once its
  email address is proven ([decision 12](decisions/0012-sign-up-needs-the-emailed-code.md)).
- **3** — Settled. Events between modules go through the outbox
  ([decision 15](decisions/0015-events-between-modules-use-the-outbox.md)). A workout belongs to the
  phone until it is finished and is sent as a whole
  ([decision 14](decisions/0014-a-workout-syncs-as-a-whole.md)).
- **4** — Settled. Four skills, an overall level on all XP and a total level, on a curve that doubles
  every 14 levels ([decision 16](decisions/0016-skills-levels-and-the-first-numbers.md)). A finished
  workout can be deleted but not edited, and its XP is reversed in the ledger
  ([decision 17](decisions/0017-a-finished-workout-can-be-deleted-not-edited.md)). A listener that
  fails is retried for a day ([decision 18](decisions/0018-failed-listeners-are-retried.md)).
- **5** — Does the absolute daily cap cover everything, or only self-reported workout XP, with
  verified long-quest payouts outside it? Leaning towards the latter; otherwise a quest that takes months
  cannot pay out on the day it completes. Where XP starts to follow the player's own baseline, and
  whether the obsessive player's year to level 99 should be slowed by the cap.
- **6** — How long rejected videos are kept. In-app recording only, or gallery uploads too. Which
  S3-compatible server stands in for R2 in local development.
- **8** — Global leaderboard categories (bodyweight class, sex, age) and per-exercise form standards.
- **9** — Asymmetric follow with optional private accounts, or mutual friends only. Which events post
  automatically and which ask first.
- **11** — Whether a staging environment on the single-node cluster is worth its resources. Crash
  reporting for the app (Sentry or self-hosted GlitchTip). Log aggregation is settled: the cluster
  already runs Loki + Grafana, and the backend's JSON logs can be filtered there by the log keys.
- **12** — Minimum age. Whether bodyweight is collected (health-adjacent data under GDPR).
