# Roadmap

HeroWeight is built in sections. Each section gets its own detailed plan when it is started; this file
tracks the order, what each one delivers, and the questions that must be answered when it begins.

Status values: `not started`, `in progress`, `done`.

| # | Section | Delivers | Needs | Status |
|---|---|---|---|---|
| 0 | Foundation / walking skeleton | Monorepo, backend + app skeleton, keyed logging, versioning, CI, local stack, first deploy | — | done |
| 1 | Identity & accounts | Sign-up/in (email, Google, Apple), sessions, profile, roles, account deletion | 0 | in progress: see below |
| 1.1 | Design system foundations | The HeroWeight design system in code: tokens for light and dark, gluestack-ui components, the code input, polished sign-in screens | 1 | done, except a run on a real phone |
| 1.2 | Email that arrives and looks right | A designed HTML email and a sender that is not `no-reply` | 1 | done, except where it lands (see below) |
| 2 | App shell & game components | Navigation and tab bar, game components (level card, quest card, XP chip, reward moments), app icon and splash | 1.1 | done, except a run on a real phone (see below) |
| 3 | Exercise catalog & workout logging | Catalog (weights, bodyweight, holds), plan a workout, log set by set offline-first, history | 1, 2 | done, except a run on a real phone (see below) |
| 4 | Progression: XP, levels, ranks | XP ledger, uncapped RuneScape-style curve, skills, rank tiers, level-up moments, balancing simulator | 3 | done, except a run on a real phone (see below) |
| 5 | Integrity | Hard bounds, daily cap, plausibility rules, flags, XP holds, trust score | 4 (built alongside) | done, except a run on a real phone (see below) |
| 6 | Media & review | R2 upload pipeline, video processing, admin review queue, sanctions | 1 | done, except the real bucket and a run on a real phone (see below) |
| 7 | Quests & badges | Quest engine (daily, weekly, milestone, streak, skill, quest lines), rewards, video-verified quests | 4, 5, 6 | done, except a run on a real phone (see below) |
| 8 | PRs | Automatic personal PRs; global PR submissions with video, leaderboards | 3, 6 | done, except a run on a real phone (see below) |
| 9 | Social | Follow, privacy, feed, reactions, comments, push, report/block | 4, 7, 8 | done, except push on a real phone (see below) |
| 10 | Art: ranks & quest icons | Custom SVG set for ranks, quest categories and badges (parallel track from section 2) | 2 | done, except a run on a real phone (see below) |
| 11 | Operations hardening | Full job set, health-check dashboard, alerting, backups and restore drill, load check | all | done, except a bucket for the backups and a build with source maps (see below) |
| 12 | Launch readiness | Privacy policy, GDPR export/delete, store listings, UGC compliance, beta rollout | all | done, except what needs the store accounts and a lawyer's reading (see below) |
| 12.1 | Closing what was left open | The gaps sections 1 to 12 listed that need neither an account nor a phone: a plan saved without a connection and put in order, the earned moment for a workout paid later, a moment for a badge's tier, held XP in one number, a report answered to whoever made it, comments a stretch at a time, a switch for the posts that make themselves, the decided reviews, a development build profile, the alert for a report that waits | 12 | done, except what needs the accounts (see below) |
| 12.2 | Landing page | `heroweight.jameseriksson.com` as an ad for the app, in place of the old browser app, and images to advertise with ([decision 44](decisions/0044-the-landing-page-is-static-and-keeps-nothing.md), [site/README.md](../site/README.md)) | 10 | done, except pictures from a real phone and the App Store button |
| 13 | User test | Every user flow written down as a script to walk through, prepared players in the state each flow starts from, a way to put them there again, and the list of what the test found | all | in progress: everything is prepared, James walks through it (see below) |
| 14 | HeroWeight Plus | A subscription for new tools and looks: workouts built with AI, exercise history, supporter looks, paid through the App Store | 3, 8, 12 | Storefront built. Billing and launch pending |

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
  Set `GOOGLE_CLIENT_IDS` / `APPLE_CLIENT_IDS` on the backend at the same time. Since section 12 a
  first sign-in this way is a sign-up: the backend answers `sign_up_details_required` until the
  request carries a date of birth and the terms' version, so the buttons need the same two
  questions the sign-up screen asks. Apple asks for its own button wherever Google's is offered.
- **Changing the email address** of an account. Nothing needs it yet.

## Step 1.1: what it covered

Section 2 was to deliver the design system. Its foundations were pulled forward because the first
screens already needed them: the tokens of the HeroWeight design system for both themes, the base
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
- The sender is `HeroWeight <heroweight@jameseriksson.com>`, here and in `k3s-config`. A `Reply-To` can be
  configured (`MAIL_REPLY_TO`).

Left:

- **See where it lands.** Sign up against production and check the inbox. The sender has little
  reputation yet, so the first emails can still be filtered; marking one as "not spam" helps.
- **A mailbox for replies.** `heroweight@jameseriksson.com` is the sender; if nothing reads it, set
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
  "Update HeroWeight" screen.
- **The game components** (`mobile/src/ui/game`): level card, quest card and quest row, the XP, held,
  tier and streak chips, session and badge rows, the reward layer (halo, sparkles, counting amount,
  shine), the earned moment and the level-up screen. They take plain values, not API types; the
  section that brings the data maps it. With reduce motion on, nothing moves.
- **A gallery** at `/gallery`, in development builds only, showing every one of them with made-up
  data and a theme switch. It is linked from `Profile`.
- **The mark, the app icon and the splash.** A dumbbell tilted upwards with two sparkles, white on
  `primary`. `mobile/scripts/render-brand.mjs` (`pnpm brand`) draws every image from one description.

Left:

- **A run on a real phone**, shared with step 1.1. New here and unseen outside the browser: the
  iPhone's own tab bar ([decision 43](decisions/0043-the-iphone-draws-its-own-tab-bar.md), flow B1c of
  the user test), the glow (a `boxShadow`), the haptic, and the icon and splash, which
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
  exercises lined up. Every set is a row to tick, filled in with what it was the last time
  ([decision 41](decisions/0041-a-set-is-a-row-to-tick.md)). The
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
- **Saving a plan needed a connection.** Since step 12.1 a plan that cannot be sent is kept on
  the phone and sent later, like a workout.
- **No exercises of the player's own, and no admin screen for the catalog.** The catalog changes by
  migration. Custom exercises raise questions for integrity (bounds) and records (comparability).
- **Only kilograms.** Pounds are a display setting for later; the backend stores kg.
- **Exercises in a plan could not be reordered.** Step 12.1 gave each line a way up and down.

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
- **The earned moment only plays on the session's own screen.** Since step 12.1 the phone
  remembers that it owes one: a workout finished offline and paid later gets its moment the
  first time its screen is opened after that.
- **Ranks had names, no art.** Section 10 drew them.
- **Nothing listens to `LevelReached` yet.** The feed and push notifications will (section 9).
- **The ledger health check** (ledger sum equals the kept total) came with section 11.

## Section 5: where it stands

Done, tested on the backend and checked in the browser in both themes:

- **Hard bounds.** Every exercise says the most one set of it can be (weight, and reps or seconds).
  They are part of the catalog, so the app refuses such a set when it is logged, with or without a
  connection, and the backend refuses the write.
- **Every workout is assessed before it is paid.** `integrity` sits between training and
  progression ([decision 19](decisions/0019-a-workout-is-assessed-before-it-is-paid.md)). Its
  rules tell a workout logged live from one typed in afterwards or received late, measure every set
  against the player's own baseline, and flag a jump in weight or in volume. The thresholds are
  rows of `integrity_rules`.
- **Held XP.** A severe flag, or a warning for a player with little trust, holds the workout's XP:
  `HOLD` rows in the ledger that are not part of the totals until a reviewer releases them. Admins
  decide holds, since section 6 in the review queue; who decided is kept.
- **The trust score**, 0 to 100, worked out from how a player's workouts fared. So far it does one
  thing: below 30, a warning is enough to hold XP.
- **The XP economy, version 2 of the rules**
  ([decision 20](decisions/0020-what-a-day-pays-and-what-effort-is.md)). The workouts of one day
  pay 4,500 XP at most; a set far below the player's own baseline pays less; a workout logged
  afterwards pays half and one that arrives after a week nothing. The simulator plays the day's
  limit, with two more players to show what it does.
- **In the app.** The set fields refuse a set beyond the bounds. A held session shows the
  `XP held` chip in the lists and a held row on its screen, with no earned moment. The session's
  screen says how it was counted whenever there is something to say: what was noted, where a
  review stands, what the day's limit took. Admins decide held XP from Profile, since section 6
  in the review queue: each hold with what was noted and the player's trust, to pay or to turn down.

Left, or left out on purpose:

- **A run on a real phone**, shared with the sections before. New here: nothing that only a phone
  has, but logging offline and syncing a day later is what the late rules judge.
- **No bodyweight ratios.** Since section 12 a player can tell their body weight, and no rule
  uses it yet. A new player's first weights are only checked against the hard bounds.
- **The day is the UTC day**, not the player's own. Streaks (section 7) need the player's time
  zone and can bring it.
- **A turned-down hold is final.** Section 6 brought the sanctions above a hold and an appeal
  against those, and took the hold screen into its review queue.
- **There was no held total on Progress.** Step 12.1 added it: one line under the level card
  while anything is held.
- **A phone can have a catalog older than a bound.** It then logs the set, the backend refuses the
  workout, and the app fetches the catalog again. The session's screen shows the refusal; the
  finished workout can be deleted, not corrected.
- **Workouts from before this section** have no assessment, and count for no baseline.

## Section 6: where it stands

Done, tested on the backend and checked in the browser in both themes:

- **One review queue** (`moderation`, [decision 21](decisions/0021-one-review-queue-that-other-modules-ask.md)).
  A module that needs a person to decide something asks with an event and hears the decision the
  same way. Held XP moved into it, and section 5's hold endpoints and screen are gone. The app has
  `Review queue` on Profile for admins: every item in the backend's own sentences, with its video
  when it has one.
- **Sanctions** ([decision 22](decisions/0022-sanctions-and-the-one-appeal.md)). A reviewer takes
  back the XP of a paid workout, leaves a player out of leaderboards, or bans an account, each with
  a reason the player reads, and lifts any of it again. XP that comes back is a ledger source of
  its own (`RESTORATION`). A banned account can sign in, read why, appeal, and nothing else.
- **The appeal.** One per sanction, as text. It waits in the same queue; granting it lifts the
  sanction.
- **A player's page for reviewers** (`Players` on Profile, or a tap on a name in the queue): trust
  score, sanctions, and the latest sessions with what was noted, each with `Take back XP`.
- **In the app for the player.** `Account standing` on Profile, only for somebody who has an
  entry. A session whose XP was taken back says so. A banned account gets one screen.
- **The video pipeline** ([decision 23](decisions/0023-videos-go-to-the-object-store-in-parts.md)).
  Upload in parts straight to the object store, resumed from the last part that arrived; a check
  with ffprobe and a poster frame; playback from a signed address; and a rule for how long each
  video is kept. S3Mock stands in for R2 in docker compose and in tests.

Left, or left out on purpose:

- **No player uploads a video yet.** A video is evidence for a global record or a verified quest or
  badge, and those are sections 7 and 8. Until then the upload is reachable from `/video-trial`, a
  development-only screen linked from Profile.
- **The real bucket.** Production has no R2 bucket yet. It needs the bucket, an API token
  (`MEDIA_S3_ENDPOINT`, `MEDIA_S3_BUCKET`, `MEDIA_S3_ACCESS_KEY`, `MEDIA_S3_SECRET_KEY` in
  `apps/heroweight`), and CORS on the bucket allowing `PUT`, `GET` and `HEAD` from the web app's
  origin with the `Content-Type` header. S3Mock does not check signatures, so the first upload
  against R2 is the test of them.
- **A run on a real phone**, shared with the sections before. New here and unseen outside the
  browser: the system picker and camera, reading a file in parts with `expo-file-system`, and
  `expo-video`.
- **ffmpeg on a developer machine.** The container image has it. `bootRun` on a machine without
  `ffprobe` and `ffmpeg` on the path gives every video up after three failed checks.
- **A video is not transcoded.** An iPhone's HEVC may not play in every browser.
- **An interrupted upload is only resumed while the app stays open.** The feature that asks for a
  video has to remember the id and the file across a restart.
- **A turned-down hold has no appeal.** Appeals are against sanctions.
- **No email or push about a sanction or an answered appeal.** Push is section 9's.
- **A banned player can delete the account and sign up again.** See decision 22.
- **There was no history of decided reviews in the app.** Step 12.1 added it for admins:
  `Decided reviews`, from the review queue.

## Section 7: where it stands

Done, tested on the backend and checked in the browser in both themes:

- **Quests are data, and progress is counted** ([decision 24](decisions/0024-quests-count-workouts-and-are-claimed.md)).
  A quest is a row: a metric, which sets count, a target, a reward. Where a player stands is
  counted from the workouts integrity assessed, every time it is asked; only what was paid is
  stored. 17 daily, 13 weekly, 8 journey and 9 skill quests, and 8 badges, to begin with.
- **Today's and this week's quests.** Three each, one per slot from easy to long, the same for
  every player, drawn from the date when the period is first asked about.
- **The journey.** One quest line of eight steps; a step shows up when the one before was claimed.
- **Claiming.** A finished quest waits for the player to claim it, also for a week after its day
  or week ended. The reward is paid through the ledger, outside the day's limit, into a skill when
  the quest names one.
- **Badges.** Eight of them, each counting one thing for as long as the player plays, with four to
  seven tiers. A tier pays by itself when a workout reaches it.
- **What a workout earned goes when the workout goes.** Deleting a workout, or a reviewer taking
  its XP back, withdraws the claims and tiers that no longer hold without it.
- **Skill quests, proven with a video.** Pull-ups, push-ups, a handstand, a pistol squat, a plank,
  an L-sit, in three short lines. The player picks or records a video, looks at it and hands it in;
  it waits in the review queue with the standard it has to meet; accepted, the quest is claimed,
  turned down, the player reads why and can try again. This is the first place a player uploads a
  video.
- **The streak, in weeks, and the player's own day**
  ([decision 25](decisions/0025-the-streak-counts-weeks-in-the-players-own-time.md)). The account
  has a time zone, which the app keeps up to date. A day of quests begins at the player's midnight.
- **In the app.** The streak chip and today's quests on Train, the quests screen (`/quests`) with
  the claim and its earned moment, a screen per skill quest with the video (`/quests/[id]`), the
  streak and the badges on Progress, and videos for skill quests in the review queue.

Left, or left out on purpose:

- **A run on a real phone**, shared with the sections before. New here: recording and picking a
  video for a quest, and an upload going on after the app was closed (the phone keeps the file; a
  browser loses it on reload).
- **The real bucket**, shared with section 6. Until production has one, handing in a video there
  ends in an error.
- **The simulator does not play quests.** What quests add was worked out by hand: about a fifth
  more XP for somebody who trains three or four times a week.
- **Workouts from before this section count for nothing** in quests and badges.
- **No quest counts kilograms**, and no skill quest is a lift. Records are section 8's.
- **An accepted video cannot be taken back.** A reviewer who finds out later has the sanctions.
- **A badge tier came without a moment.** Section 9 announces it on the feed and in the
  notifications; since step 12.1 Progress plays the earned moment for a tier the phone has not
  shown yet.
- **Nothing listens to `RewardEarned` but progression.** The feed will (section 9).
- **No admin screen for quests.** Quests and badges change by migration.
- **Ranks and badges had names, no art.** Section 10 drew them.

## Section 8: where it stands

Done, tested on the backend and checked in the browser in both themes:

- **Personal records, worked out** ([decision 26](decisions/0026-a-record-is-counted-and-a-leaderboard-takes-a-video.md)).
  Records keep the best set of every exercise of every finished workout. A player's record is the
  best among the workouts that count: a lift's heaviest set and an estimated one-rep max, a
  bodyweight exercise's most reps and most weight added, a hold's longest. Nothing is stored as
  "the record", so a deleted workout takes its records with it.
- **New records on a session.** A workout's sets that beat everything before them are listed on
  its screen. The first time an exercise is done sets none.
- **Twelve leaderboards**, each with a written standard: the four barbell lifts by the heaviest
  single, pull-up, chin-up, push-up and dip by reps, plank, dead hang, L-sit and handstand hold by
  time. They are rows of `record_board`.
- **A set gets on a board with a video.** The player hands in a video of their best set, it waits
  in the review queue with the standard and the set as logged, and a reviewer accepts it or turns
  it down with a note. A place stands for as long as its workout counts.
- **Open and Women.** Every board exists in both divisions. The player says which they compete in.
- **Sanctions reach the boards.** A player left out of leaderboards, or banned, is on none.
- **In the app.** `New records` on a session's screen, `Personal records` and `Leaderboards` from
  Progress (`/records`, `/leaderboards`, `/leaderboards/[id]`), the video hand-in on a board's
  screen, and leaderboard videos in the review queue. The video hand-in is shared with the skill
  quests (`mobile/src/media/video-proof.tsx`).

Left, or left out on purpose:

- **A run on a real phone**, shared with the sections before. New here: nothing a phone alone has.
- **The real bucket**, shared with sections 6 and 7. Until production has one, handing in a video
  there ends in an error.
- **A hold longer than a video can be.** A video is three minutes at most, so a longer hold cannot
  be handed in, and the plank board ends there. `heroweight.media.max-video-duration` raises it.
- **No bodyweight classes and no age groups.** Section 12 decided: a birth date is not kept, so
  no age groups; body weight can be told, so classes can come once there are players to fill them.
- **Records pay no XP,** and no quest counts them.
- **Workouts from before this section have no records.**
- **Nobody else can watch the video of a record.** That is section 9's question of privacy.
- **A record has no moment of its own.** It is listed on the session's screen, and since step
  12.1 the session's earned moment says how many it set. Section 9's feed and notifications
  tell what a reviewer decided. A record pays no XP, so nothing glows for it alone.
- **No history of an exercise.** The records screen shows the best, not the way there.
- **Kilograms only**, as everywhere.

## Section 9: where it stands

Done, tested on the backend and checked in the browser in both themes:

- **Following, one-way, with private accounts** ([decision 27](decisions/0027-following-is-one-way-and-an-account-can-be-private.md)).
  A public account is followed at once, a private one is asked and its owner accepts or turns the
  request down. Who may read whom is asked every time something is read.
- **Blocks.** Neither player sees the other from then on, and the follows between them end.
- **The feed** ([decision 28](decisions/0028-milestones-post-themselves-and-a-workout-is-shared.md)).
  Milestones post themselves: a rank or a round level, a badge tier, a journey step or skill quest,
  the personal records a workout set, a place on a leaderboard. A session is only on the feed when
  its player shares it. A post leaves the feed with the workout or the reward it rests on, and its
  owner can take any post off.
- **Reactions and comments.** Three reactions, one per player and post. A comment is named by the
  phone and never edited; whoever wrote it or owns the post can remove it.
- **Reports.** A post, a comment or a player can be reported. Reports wait in the review queue as a
  fifth kind; upholding one removes the post or the comment.
- **A leaderboard's videos are public.** Each place on a board opens the video it rests on, for
  everybody who reads the board.
- **Notifications** ([decision 29](decisions/0029-a-notification-is-a-row-and-a-push-on-top.md)).
  A list of what the player was told: followers and requests, reactions, comments, a badge tier,
  what a reviewer decided, a sanction imposed or lifted. Each is told once and opens what it is
  about. This is where sections 6, 7 and 8 said their news would be announced.
- **Push, built and not yet run.** Phones register an Expo push token, the backend sends through
  Expo's push service to phones that are still signed in, asks for the receipts and forgets phones
  that are gone, and five groups can be switched off. Tested against a sender that records.
- **In the app.** A fifth tab, `Feed`, with the bell for notifications and the way to find
  players; a player's page (`/players/[id]`) with follow, report and block; a post with its
  comments (`/posts/[id]`); follow requests; `Privacy and notifications` from Profile;
  `Share to the feed` on a session's screen; and reports in the review queue.

Left, or left out on purpose:

- **Push on a real phone.** Nothing has been pushed to a phone. The EAS project exists (its id is
  in `app.json` under `extra.eas.projectId`). It still needs push credentials from `eas credentials` (an APNs key,
  an FCM key and `google-services.json`), a development build, and `PUSH_ENABLED=true` in
  `apps/heroweight`. `ExpoPushSender` follows Expo's documentation and has never talked to Expo.
  On that first run, also look at when the app asks for permission to notify: today it is when a
  signed-in player first opens the app.
- **A run on a real phone**, shared with the sections before. New here besides push: nothing that
  only a phone has.
- **A leaderboard video had not been played in the browser.** Step 12.1 played one, as another
  player than its owner, against the backend's container image.
- **There was no switch for the automatic posts.** Step 12.1 added one, under `Privacy and
  notifications`. A session is shared by hand either way.
- **No leaderboard of the people one follows.** It is the same ranking over a list of players.
- **No feed ranking, no mentions, no sharing outside the app, no profile picture or bio.** A
  player's page is their name, level, rank and posts.
- **A streak has no post of its own, and needs none.** The badge Consistent Lifter counts the
  longest streak, and its tiers (2, 4, 8, 12, 26 and 52 weeks) post themselves like any badge's.
  A second post for the same weeks would say it twice.
- **A reporter was not told how a report went,** and neither was a player whose post was
  removed. Since step 12.1 both are, in their notifications.
- **No email for a notification.**
- **The comments of a post were its latest 200.** Since step 12.1 they are read fifty at a
  time, back to the first.

## Section 10: where it stands

Done, tested and checked in the browser in both themes:

- **The art is data** ([decision 30](decisions/0030-the-art-is-drawn-from-numbers-in-the-app.md)).
  Every drawing is worked out from a few numbers in `mobile/src/ui/art` and drawn by the app
  itself. `pnpm art` draws the whole set on a sheet, on the light and the dark card, to look at.
- **Eleven rank emblems.** One shield in the material the rank is named after, with more on it the
  higher the rank: chevrons, the star, wings, a cut stone, a crown, rays. A rank is found by its
  `id`; one this build has never seen gets the plain shield.
- **Badge emblems.** A ring with an arc for every tier, filled for the tiers reached, around the
  icon of what the badge counts. The four specialists lead with their skill.
- **Seven icons of HeroWeight's own,** drawn like the Lucide icons next to them: sets, reps, the
  skills trained, and one for each skill: a barbell pressed away, a bar pulled down, a pair of
  legs and a waist. A skill
  quest leads with its skill.
- **Every rank, from the API.** `GET /api/v1/progression` lists the ranks of the rules in force.
- **In the app.** The emblem of the player's rank on Progress, which opens the ranks from the
  first to the last (`/ranks`); the emblem on a player's page, in every list of players and on a
  post about a level; the level-up screen shows the rank when the level reached one; the badges
  on Progress; and the new icons wherever a quest, a badge or a skill is shown.

Left, or left out on purpose:

- **A run on a real phone**, shared with the sections before. New here: `react-native-svg`
  drawing forty shapes in a list of players, which a browser does without effort.
- **The design system artifact has none of it yet.** `docs/design-system.md` describes the art;
  the artifact still says that icons are Lucide and that a badge leads with an icon tile.
  `pnpm art` writes the SVG files it would take.
- **Flat shapes.** Two tones and an edge, no gradients. The emblems can be redrawn without
  touching a screen.
- **Four icons for nine skill quests.** A handstand leads with the barbell of its skill.
- **No emblem on a leaderboard, a comment or a notification.** A place on a leaderboard leads with
  the place.
- **A rank reached comes with the level-up screen and a post, not with a push.**
- **No art for the quest lines or for single quests.** A quest leads with what it counts.

## Step 12.1: what it covered

Every section left a list of what it had not done. Before the user test, this step went through
those lists and closed what could be closed from a developer machine: without a store account, a
bucket or a phone. GitHub had no open issues; those lists were the open items.

Done, tested, and walked through in the browser in the dark theme. Of the light theme only
`Decided reviews` and `Privacy and notifications` were looked at; the rest is built from the same
tokens and is for the user test to see. Not seen on a screen: a plan the backend
refuses and a plan deleted without a connection (both have tests), and the line about new records
in the moment (which has none).

- **A plan is saved without a connection.** With one, the backend answers at once and what it
  refuses shows in the editor. Without one, the plan is kept on the phone next to the workouts
  (`training/store.ts`), listed as `Not synced`, can be started, and is sent by the same sync
  that sends workouts. A deletion waits the same way. Only the latest change to a plan is sent.
- **The exercises of a plan can be put in order,** a place up or down at a time.
- **An earned moment is owed until it has played.** The phone remembers which of the workouts
  finished on it have not had theirs. One that is paid while its screen is closed plays it the
  first time the screen opens afterwards, once. The moment names the personal records the
  workout set.
- **A badge's tier has a moment.** Progress plays it for a tier the phone has not shown yet,
  one badge at a time, and only while the screen is in front. `GET /api/v1/badges` says what
  the tier a player holds paid (`tierXp`).
- **What is held, in one number.** `GET /api/v1/progression` carries `heldXp`, counted from the
  ledger when it is asked for, and Progress shows it under the level card while there is any.
- **A report is answered.** Whoever reported something reads what the reviewer made of it, and
  whoever lost a post or a comment over a report reads that it is gone and what it said. Social
  publishes `ReportAnswered` and `ContentRemoved`; notifications listens, as it does to
  everything else.
- **Comments are read a stretch at a time:** the latest fifty first, the ones before them on
  `Show earlier comments`.
- **A switch for the posts that make themselves** (`social_player.posts_milestones`), under
  `Privacy and notifications`. Off, nothing is posted for the player; what they reach meanwhile
  is not posted afterwards.
- **The decided reviews,** for admins: `GET /api/v1/admin/reviews/decided` and `Decided reviews`
  in the app, the latest decision first, with who decided and what they wrote.
- **The build is prepared as far as it can be without an account.** `eas.json` has a
  `development` profile and `expo-dev-client` is installed, and Metro gives bundles the id a
  source map is found by.
- **The alert for a report that waits twelve hours** is on the cluster.
- **Two checks earlier sections had left:** a leaderboard's video was played in the browser by
  another player, and the download of a player's data was pressed.

Left, because only the owner of the accounts can do it. [beta.md](beta.md) has each as a box to
tick:

- **The developer accounts, the EAS project and the push credentials.** Everything "a run on a
  real phone" waits for these, and so does push.
- **The Google and Apple buttons.** They need client ids and a development build to try them
  on, and were not written blind: the backend's side has been there since section 1.
- **The two R2 buckets,** for videos and for backups.
- **A login to GlitchTip,** a mailbox that is read, a sending subdomain, a lawyer's reading.
- **Production's test data** stays until the user test has said where it runs.

Left out on purpose, as the sections before had decided: pounds, exercises of the player's own,
changing the email address, a history of an exercise, a leaderboard of the people one follows,
transcoding, the simulator playing quests. None of them stands between the app and its test.

## Section 13: where it stands

Ready to be walked through ([decision 38](decisions/0038-prepared-players-are-played-through-the-api.md)):

- **The script** ([user-test.md](user-test.md)): the flows by area, each with its player, the steps
  and what must be seen. Every screen of a real build is in a flow.
- **36 prepared players,** and `./gradlew preparePlayers`, which puts them there again in about a
  minute, in a database of their own. A test prepares them on every build.
- **A backend for the sittings,** the docker compose profile `user-test`.
- **The list of findings** ([user-test-findings.md](user-test-findings.md)), with two that were seen
  while the script was written.
- **The first walk** found nine things, all about how the app looks and what it makes visible. They
  are fixed: teal in place of orange, pictures and avatars
  ([decision 39](decisions/0039-a-player-is-shown-by-a-picture-or-an-avatar.md)), a feed that shows
  a session in figures ([decision 40](decisions/0040-a-shared-session-is-kept-in-numbers-too.md)),
  marks for what is unread, and a level card that is made of its rank.

Left:

- **The test itself.** James walks through the script by hand. The section is done when every flow
  was walked and what it found is written down.
- **A sitting on a phone,** which needs a development build for push and the camera.
- **The stores' reviewer account and the screenshots.** The reviewer needs an account in
  production, which the command does not make.

## Section 13: what it must do

Every section so far was checked by whoever built it, one screen at a time, in the browser. Nobody
has yet used the app from the first screen to the last as a player would. In this section James
does, by hand, along a written script. The section is done when every flow has been walked through
and what was found is written down; fixing what was found is work of its own.

It delivers three things:

- **The script.** Every flow a player, a reviewer or an admin can take through the app, each with
  where it starts (which prepared player, which screen), the steps, and what must be seen at the
  end. The areas below are the first inventory, taken from "where it stands" of every section; the
  script is written against the screens as they are when the section starts, and a screen no flow
  passes through is a finding.
- **Prepared players.** Accounts that are already in the state a flow starts from, so that a
  quest can be finished or a rank reached in one sitting instead of after weeks of training.
- **A way to put them there, again.** Most of these states are used up by the flow they are for
  (a rank is reached once) or go stale by themselves (today's quests are tomorrow's), so preparing
  them has to be a command that can be run before every sitting, not a state made once.

**The flows to cover**, by area:

- **Account.** Sign up with the emailed code, a wrong and an expired code, choosing a username,
  signing in, a wrong password, resetting the password, the profile, changing the password, the
  signed-in devices and signing one of them out, signing out, deleting the account and coming back
  within the grace period.
- **The shell.** Every tab, in the light and the dark theme and with reduce motion on, and the app
  opened without a connection.
- **Training.** The catalog, making and changing a plan, a freestyle session and one from a plan,
  a set of each kind (weight, bodyweight, hold), a set beyond the bounds, finishing, logging
  without a connection and catching up, the history a page at a time, a session's screen, and
  deleting a session.
- **Progression.** The earned moment, a level reached, a rank reached, the skills and the ranks on
  Progress, the day's limit, and a workout typed in afterwards.
- **Integrity and standing.** A workout whose XP is held, what its screen says while it waits and
  after it was paid or turned down, `Account standing`, the one appeal, and the screen a banned
  account gets.
- **Quests and badges.** Today's and the week's quests, finishing one, claiming it, claiming one
  from a day that has ended, a journey step that brings the next, a badge tier, the streak, a
  skill quest handed in with a video, accepted, and turned down and tried again, and a deleted
  workout taking a claim with it.
- **Records and leaderboards.** New records on a session, the personal records, the boards in
  both divisions, choosing a division, handing in a video, a place on a board and its video, a
  hand-in turned down, and a player who is left out.
- **Social.** Finding a player, following a public account, asking a private one, accepting and
  turning down a request, unfollowing, blocking, the feed with what posts itself, sharing a
  session, taking a post off, reacting, commenting and removing a comment, reporting a post, a
  comment and a player, the notifications and what each opens, and `Privacy and notifications`.
- **Reviewing, as an admin.** The queue with one item of each of its five kinds (held XP, a skill
  quest's video, a leaderboard's video, an appeal, a report), deciding each both ways, a player's
  page, taking XP back, leaving a player out of leaderboards, a ban, and lifting each of them.
- **Whatever sections 11 and 12 have added by then**: the operations screen and the crash screen,
  the export of a player's data, the privacy policy.

**The prepared players**, each named by the state it is in when a sitting starts. Several states
can share one account where they do not get in each other's way:

- an email address with no account, and an account that has no username yet;
- a player who has never trained;
- a player one set short of today's first quest, one with a finished quest not yet claimed, and
  one with a finished quest from yesterday;
- a player one workout short of the next level, and one a workout short of the next rank;
- a player at the day's limit;
- a player with a streak of several weeks that this week has not yet kept;
- a player one workout short of a badge tier, and one with a journey step to claim;
- a player with enough history for a baseline, so that one heavy set gets the workout held, and a
  player with trust below 30;
- a player with a best set good enough for a board and no video handed in, and boards that
  already list several players in both divisions;
- a player with a skill quest's video waiting, and one whose video was turned down;
- a player with each sanction in place (XP taken back, left out of leaderboards, banned), and one
  whose appeal is used up;
- a private account, a public one with followers and posts, two players who follow each other,
  and a list of notifications with one of every kind;
- an account in its grace period after deletion;
- a player with enough sessions to page through;
- an admin, with a queue that holds one item of each kind.

**What the game's own rules make hard.** The rules that hold everywhere are what stands between a
script and a prepared player, and the plan has to say how each state is reached without breaking
them:

- **A total cannot be set.** XP is ledger rows, a level is worked out from them, quest progress is
  counted from `quest_activity`, a record from `record_workout`, a baseline from assessed
  workouts. A player "a workout short of a rank" is a player with the workouts behind it, in every
  module that counts them.
- **History cannot be sent in afterwards.** A workout pays in full only when it ended recently
  with its sets minutes apart; typed in afterwards it pays half, after a week nothing, and one UTC
  day pays 4,500 XP at most. A streak needs workouts in weeks that are over. None of this can be
  made in a day through the API.
- **Prepared state is shared.** A leaderboard and the feed are everybody's, so prepared players
  show up for every other account in the same database.
- **Prepared state must still be sound.** Section 11's health checks (the ledger's sum equals the
  kept total, every record has its workout) must pass on a database that holds prepared players.

**What this test cannot reach, as things stand:**

- **Video against the real bucket.** Production has none (section 6). Locally the backend must
  run from the container image, or with `ffprobe` and `ffmpeg` on the path.
- **Push.** It needs the EAS project and credentials (section 9).
- **The Google and Apple buttons.** They are not in the app (section 1).
- **Everything "left: a run on a real phone"**, unless the test is run on one. Those lists, one
  per section above, say what has never been seen outside the browser; a sitting on a phone
  should take them into the script.

## Section 14: where it stands

See the [HeroWeight Plus proposal](plus-roadmap.md) for the suggested launch offer, premium artwork
acceptance tests and phased delivery plan. The table below tracks the current implementation.

HeroWeight Plus sells new tools and looks, and never the game itself
([decision 46](decisions/0046-plus-sells-tools-and-looks-never-the-game.md)). It is built in steps, and
stays out of sight in production until the last one:

| Step | Delivers | Status |
|---|---|---|
| 14.1 | Membership without money: who has Plus, an admin who can give it, the Plus screen | done |
| 14.2 | Exercise history: charts of each exercise | done |
| 14.3 | Workouts built with AI, after the player agrees to it. Three tries for everybody | done: tried with Claude, see below. The key goes on the cluster with step 14.7 |
| 14.4 | Three tiers instead of one: which one somebody has, and what each gives ([decision 49](decisions/0049-plus-comes-in-three-tiers.md)) | done |
| 14.4.1 | A simpler offer: Free and Plus. 15 workouts built with AI every 30 days ([decision 51](decisions/0051-only-plus-is-offered.md), [membership.md](membership.md)) | done, except asking testers. A workout costs about a cent and a half (below) |
| 14.4.2 | Training analysis: charts of the last 90 days for everybody, and for Plus charts of all time, periods compared, muscles, where an exercise is going ([decision 52](decisions/0052-training-analysis-counts-and-does-not-judge.md)) | built and checked in the browser; a look on a real phone is left |
| 14.4.3 | Weekly reports: what each week came to for everybody, and for Plus next to the weeks before, kept true when sessions change ([decision 53](decisions/0053-a-weekly-report-is-written-once-and-kept-true.md)) | built; a look on a real phone is left |
| 14.5 | Phase 2 — [player looks](player-looks.md), animated portraits, matching frames and illustrated level cards | done |
| 14.5.1 | Phase 6 — Plus previews, tools, comparison and localized price display | implemented, live prices need store configuration |
| 14.6 | Buying it: RevenueCat on top of Apple's in-app purchase, and restoring a purchase | not started |
| 14.7 | Going live: the terms, the privacy policy, the store listing and the landing page, then `MEMBERSHIP_ENABLED=true` | not started |

**Workouts built with Claude, tried on 2026-12-21.** `./gradlew coachTrial` sends the twenty written
requests of `backend/src/test/resources/coach/trial-requests.json` the way the service does, once to each
model, and writes a report to `backend/build/coach-trial` (it costs money: `ANTHROPIC_API_KEY`, with a spend
limit). At effort `low`:

| | `claude-opus-5-5` | `claude-sonnet-5-5` |
|---|---|---|
| Answered as expected | 20 of 20 | 20 of 20 |
| Longer than the time asked for (more than five minutes over, by the rule the AI is given) | none | 8 of 20, up to twice as long |
| Seconds, median | 4.7 | 2.2 |
| Tokens read and written, mean | 2,239 and 307 | 2,239 and 272 |
| Dollars a workout, mean and most | 0.015 and 0.027 | 0.007 and 0.011 |

- **The service stays on Opus at effort `low`.** Sonnet costs half and also does what is asked, but
  overruns the minutes, which is the one thing a player asks for every time. Half a cent a workout does
  not pay for that.
- **What it declines, it declines in words:** an injury to rehabilitate, food, pregnancy, and a poem
  instead of a workout each came back as no exercises with a sentence pointing to a doctor or midwife, or
  back to training. None came back as a refusal of the model's own, and none was answered by another model.
- **Weights named in a wish** were never repeated in what came back. **A wish in Swedish** got a name and
  a reason in Swedish, and the exercises of the catalog.
- **A name the player asks for is used, swearing included.** The wording check only stops the words of
  [decision 36](decisions/0036-what-players-post-is-filtered-reported-and-answered-within-a-day.md); a player could type
  the same name into a plan of their own.
- **What it costs:** Plus is 15 workouts in 30 days, so a member who uses all of them costs about
  25 cents a month, and 40 at the most. The daily ceiling of 200 workouts is three to five dollars on a
  bad day.

Steps 14.1 to 14.5 need no account with anybody but Anthropic. Step 14.6 needs the Apple Developer
account with the Paid Apps Agreement, and a RevenueCat project.

## Section 11: where it stands

Done, tested on the backend, checked in the browser in both themes, and running on the cluster:

- **The service checks its own data** ([decision 31](decisions/0031-the-service-checks-its-own-data.md)).
  Eleven data health checks, each a query for rows that should not exist: XP that does not add
  up, a workout one module knows and the next never heard of, a reward never paid, a decision
  that did not arrive, something left of an erased account. They run once an hour in a module of
  their own, `operations`, which reads every table and repairs nothing.
- **Every job writes down how it went.** All nine jobs run through one place, which logs a
  failure with the job's name and keeps each job's last success and last failure. The full set:
  the eight there were, and the data health checks.
- **An Operations screen for admins** (`/admin/operations`, from Profile): the checks with what
  each found, the jobs, the events still waiting between modules, the review queue, the size of
  the database, and a button to run the checks now.
- **Metrics and alerts.** The API serves its numbers to Prometheus on a port the ingress does not
  route. Seventeen rules turn them into alerts, and Alertmanager, which had no receiver until
  now, mails them through Resend, for every app on the cluster. A Grafana dashboard shows
  traffic, response times, memory, the checks, the jobs and the backups.
- **A backup every night, and a restore every week**
  ([decision 32](decisions/0032-no-staging-a-restore-drill-instead.md)). The database is dumped
  to a volume of its own, and on Sundays the newest dump is restored into a scratch PostgreSQL
  and compared with what was dumped. Both ran on the cluster on the day they were built.
- **Crash reports** ([decision 33](decisions/0033-crash-reports-go-to-glitchtip.md)). GlitchTip
  runs on the cluster. The backend reports every line it logs at ERROR, the app every error
  nothing caught, each with the ids that find the matching log lines. A screen that fails to draw
  shows a plain screen with `Try again` and a reference.
- **A load check** (`backend/load/training-day.js`, with k6): made-up players who sign up, log a
  workout set by set and look at what it earned, against the built image under production's
  memory limit. [operations.md](operations.md) has the numbers.
- **A runbook**, [operations.md](operations.md): where to look, what each check and each alert
  means and what to do, how to restore.

Left, or left out on purpose:

- **The backups are on the node's own disk.** They survive a dropped table, not the disk. The
  job copies every dump to an S3 bucket once it has one: a private R2 bucket and four values in
  the namespace's secrets ([operations.md](operations.md)). The same Cloudflare account that
  sections 6 to 8 still need a bucket from for videos.
- **Nobody has a login to GlitchTip yet.** One command on the server makes one, with a password
  only its owner types ([operations.md](operations.md)). Until then reports arrive and are kept,
  and GlitchTip mails nobody about a new one.
- **No source maps.** A report from a release build of the app shows minified code until a build
  uploads them. Since step 12.1 Metro gives every bundle its id; the upload itself still waits
  for the first EAS build and a token for GlitchTip ([beta.md](beta.md)).
- **A run on a real phone**, shared with the sections before. New here: the Sentry SDK's native
  half, which no build has contained yet. In Expo Go and in the browser only JavaScript errors
  are reported.
- **No staging environment.** See decision 32, and section 12's beta rollout.
- **Nothing outside the node watches the node.** Prometheus, Alertmanager and GlitchTip run on
  it. When it is down, or its connection, nothing is sent.
- **A check repairs nothing,** and the screen offers no way to. A finding is acted on with
  `psql` and the runbook.
- **The checks scan whole tables.** At today's size that takes milliseconds. One that outgrows
  its thirty seconds reports itself as broken.
- **The load check does not play videos, quests' claims or other players' feeds,** and it ran on
  a developer machine, not on the node.
- **Workouts from before integrity, quests or records existed** are left alone by the checks, as
  they are by everything else.

## Section 12: where it stands

Done, tested on the backend and checked in the browser in both themes:

- **Sixteen or older, and the terms agreed to**
  ([decision 34](decisions/0034-sixteen-or-older-and-the-terms-are-agreed-to.md)). Sign-up asks
  for the date of birth, checks it and does not keep it, and takes the person's agreement to the
  terms by version. An account from before the question, and every account when the terms
  change, is asked by one screen before anything else.
- **The privacy policy, the terms, how to delete an account, and help**, as pages the backend
  serves under `/legal`, for the stores, for people without the app, and opened by the app. They
  name James Eriksson in Sweden as the one who answers for the data.
- **A player's copy of their data**
  ([decision 37](decisions/0037-a-players-copy-of-their-data-and-how-erasure-stands.md)): one
  file with every row kept about the account, from Profile, `Your data`. A test compares what it
  reads with every column of the schema that names an account.
- **Erasure, checked.** The thirty days of grace stay. An admin can start a deletion for
  somebody who asked by email, or erase an account at once, from the player's page. The pages
  say what stays in backups and for how long.
- **Body weight, for a player who chooses to tell it**
  ([decision 35](decisions/0035-body-weight-is-the-players-to-tell.md)): kept by consent, erased
  when the consent is taken back, shown to nobody else. Personal records say how many times the
  player's weight a lift is.
- **What players post**
  ([decision 36](decisions/0036-what-players-post-is-filtered-reported-and-answered-within-a-day.md)):
  the terms forbid objectionable content, names and comments are checked against a list of words
  nobody may post, and a report is promised an answer within a day, with a number and a line on
  the Operations screen for how long one has waited.
- **The store listings**, as a document: the words, the age rating, the privacy answers of both
  stores, what a reviewer is told ([store-listing.md](store-listing.md)).
- **The beta**, as a plan: three steps with a way in and out of each, against production, and
  the list of what has to exist before the first build ([beta.md](beta.md)). `mobile/eas.json`
  has the two build profiles.
- **In the app.** The date of birth and the agreement on the sign-up screen, the screen that
  asks an older account, `Your data` on Profile (the download, the body weight, the documents,
  `Write to us`), the body-weight multiple on Personal records, deleting an account on a
  player's page for admins, and the waiting reports on Operations.

Left, or left out on purpose:

- **Nothing has been submitted or built.** There is no Apple or Google developer account behind
  the app. [beta.md](beta.md) lists what only their owner can do; the build
  profiles have never run.
- **The texts were not read by a lawyer.** They say what the service does, and
  `LegalPagesTests` keeps their numbers honest. Whether they say it the way the law wants is a
  lawyer's to judge, before the open beta.
- **The alert for a report that waits** came with step 12.1: `HeroWeightReportWaiting` in
  `k3s-config`, after twelve hours.
- **A mailbox that is read.** The policy, the terms and the stores send people to
  `heroweight@jameseriksson.com`.
- **Screenshots and the reviewer's account** wait for section 13's prepared players and a build.
- **Production's test data** is to be deleted before the first tester signs up
  ([beta.md](beta.md)). Until then the accounts there are asked the two questions like any other.
- **The share sheet has never opened.** Step 12.1 pressed `Download your data` in the browser
  and read the file the page handed over. On a phone the file goes through `expo-sharing`,
  which no build has contained yet.
- **No age groups, ever, and no bodyweight classes yet.** The first because the birth date is
  not kept. The second waits for enough players to fill a class.
- **No ratio rules in integrity.** A lift compared with the lifter's weight can only be one more
  signal, and must not count against a player who has not told theirs.
- **The age is what the person says it is.** Nothing checks a document.
- **The word list is short and English.** The rest is for reports.
- **No in-app browser.** The documents open in the phone's browser.
- **The export is built while the player waits,** and is as readable as a database is.
- **Only the EU and EEA.** The policy is written for the GDPR.

## Notes that shape specific sections

**13 — What step 12.1 leaves it.** New flows for the script: a plan made, reordered and saved
without a connection, and synced afterwards; a workout finished without a connection whose
moment plays later; a badge tier's moment on Progress; the held total; a report answered to
both sides; a post with more than fifty comments; the switch for automatic posts; and, for the
admin, `Decided reviews`. A prepared player "a workout short of a badge tier" has to have opened
Progress on that phone once before, or the phone takes the tier as where it starts from. The
day's limit is easy to reach while preparing players: a workout past it pays nothing and gets no
moment.

**13 — What section 12 leaves it.** A prepared player needs what every account needs since:
`age_confirmed_at` and the terms' version on the account, or the first screen of every flow is
the one that asks. New flows for the script: signing up too young, an older account being asked
the two questions (null the three columns to make one), the terms changing (set an account's
`terms_version` back), `Your data` with the download and the body weight, the documents opening,
a name or a comment with a refused word, and an admin deleting an account both ways. One of the
prepared players is the stores' reviewer account ([store-listing.md](store-listing.md)), and the
screenshots are taken from the others. Whether the user test runs before the beta is answered
by [beta.md](beta.md): before.

**4 — Levels.** RuneScape's curve, with the three constants taken from the rules:

```
xp(L) = floor( 1/divisor * Σ(n = 1 .. L-1) floor(n + base * 2^(n/doubling)) )
```

RuneScape itself uses 300, 7 and 4. The game runs on 1400, 14 and 4 for the overall level, because
with a doubling every 7 levels the first week of training already reaches level 45. The formula
continues past 99, which gives "no cap" for free.

**7 and 8 — What section 6 leaves them.** To have something verified, upload the video with
`mobile/src/media` (`pickVideo` or `recordVideo`, then `uploadVideo`), keep the video's id with
the claim, and publish `moderation.ReviewRequested` with that `videoId` and a new `ReviewKind`.
The queue shows it with the video, media keeps the file until the decision, and
`ReviewDecided` comes back with the same ids. Check that the video is the player's and `READY`
before asking: media ignores a request that names any other, and needs a public query for that
check, which it does not have yet. Remember the id and the file on the phone until the upload is
done, as `training/store.ts` does for workouts. Section 8's leaderboards leave out players with a
`LEADERBOARD_EXCLUSION` in place; moderation needs a public query for that too.

**8 and 9 — What section 7 leaves them.** A record that needs a video goes the way a skill quest
does: `quests.play.Quests.submit` is the pattern (check `media.VideoEvidence`, keep the video's id,
publish `ReviewRequested` with a new `ReviewKind`), and `mobile/src/media/video-drafts.ts`
remembers the picked file until it is handed in. The player's own day is
`identity.UserDirectory.timeZoneOf`. The feed can listen to `quests.RewardEarned`: it names the
quest or the badge tier in words. A quest that counts something new (a record set, a friend
followed) needs that thing as a row quests can count, the way `quest_activity` holds workouts.

**9 and 11 — What section 8 leaves them.** The feed can post a record:
`records.personal.PersonalRecords.brokenBy` says what a workout set, and the place to publish an
event for it is `RecordBook`, where a workout starts counting. A place on a leaderboard begins
when `Leaderboards.decide` accepts a video. Whether other players may watch that video is for
section 9 to settle with the rest of privacy; media only shows a video to its owner and to
reviewers. A leaderboard of the people one follows is the same ranking over a list of players.
The health check "PR rows match their source sets" has become: every `record_workout` that counts
has a finished workout in training, and every accepted `record_submission` a `record_workout`.

**11 and 12 — What section 9 leaves them.** Health checks that belong to it: every `feed_post`
has an account behind it, every `push_ticket` is younger than a day, and no `notification` names
an actor who is gone. The export of a player's data (section 12) has six more tables to read:
`social_follow`, `social_block`, `feed_post`, `feed_comment`, `feed_reaction` and `notification`.
Report and block are what the stores ask of an app with content made by its users; the review
queue is where reports are answered, and nothing yet promises how fast. A minimum age, once
decided, is also a question for private accounts as the default for the youngest players.

**11 and 12 — What section 10 leaves them.** A new rank is a new version of the progression
rules and an entry in `mobile/src/ui/art/ranks.ts`; until an app with the entry is installed the
rank shows the plain shield. A test in the app compares the emblems with the ranks in
`backend/src/test/resources/progression/rules.json`, so the two change together. The store
listings (section 12) can take their pictures from `pnpm art`.

**12 — What section 11 leaves it.** The privacy policy has two more things to say: crash
reports (the error, the device's model and system, the account's id; kept 90 days on our own
server, with no third party), and backups (the whole database, fourteen days on the server and
thirty in the bucket, which is what "deleted" has to wait out: an erased account is still in the
dumps taken before it was erased). The export of a player's data reads tables; the list of every
table that keeps rows about an account is `ACCOUNT_COLUMNS` in
`operations.checks.DataChecks`, which a test keeps honest. The check
`erased-accounts-forgotten` is the proof that deletion reached every module. Before the beta:
the bucket for backups, a login for GlitchTip with its email switched on, source maps with the
first build, and the staging question again.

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
- **5** — Settled. The daily limit covers workout XP only, XP follows the player's own baseline
  downwards and never upwards, and the limit is not there to slow the obsessive player
  ([decision 20](decisions/0020-what-a-day-pays-and-what-effort-is.md)). A workout is assessed
  before it is paid, hard bounds belong to the catalog, and unlikely numbers hold the XP for a
  reviewer ([decision 19](decisions/0019-a-workout-is-assessed-before-it-is-paid.md)).
- **6** — Settled. A rejected video is kept 30 days, a video can be recorded or picked from the
  phone, and only where it is evidence for something; S3Mock stands in for R2
  ([decision 23](decisions/0023-videos-go-to-the-object-store-in-parts.md)). Reviews wait in one
  queue that other modules ask with an event
  ([decision 21](decisions/0021-one-review-queue-that-other-modules-ask.md)). The sanctions above
  a hold are an XP reversal, leaderboard exclusion and a ban, each with one appeal
  ([decision 22](decisions/0022-sanctions-and-the-one-appeal.md)).
- **7** — Settled, though the roadmap had listed no question. A quest is claimed and a badge pays by
  itself, progress is counted from assessed workouts and not stored, a reward goes when the workout
  that earned it goes, and skill quests are feats with the body's own weight, proven with a video
  ([decision 24](decisions/0024-quests-count-workouts-and-are-claimed.md)). The streak counts
  weeks, and a day is the player's own, by a time zone kept on the account
  ([decision 25](decisions/0025-the-streak-counts-weeks-in-the-players-own-time.md)).
- **8** — Settled. A leaderboard exists in two divisions, Open and Women; bodyweight classes and
  age groups are left out until section 12 has decided what is collected. Twelve exercises have a
  leaderboard, each with a written standard that a reviewer checks the video against
  ([decision 26](decisions/0026-a-record-is-counted-and-a-leaderboard-takes-a-video.md)).
- **9** — Settled. Following is one-way and an account can be private; a block cuts both ways; a
  report goes into the review queue; the video of a set on a leaderboard can be watched by
  everybody who reads the board
  ([decision 27](decisions/0027-following-is-one-way-and-an-account-can-be-private.md)).
  Milestones post themselves and a workout is only posted when its player shares it
  ([decision 28](decisions/0028-milestones-post-themselves-and-a-workout-is-shared.md)). A
  notification is a row in a list, and a push through Expo on top of it
  ([decision 29](decisions/0029-a-notification-is-a-row-and-a-push-on-top.md)).
- **10** — Settled, though the roadmap had listed no question. A drawing is data in the app and
  is drawn by it; a rank is one shield that gains something, in its own colours; a badge is a
  ring of its tiers; a quest leads with what it counts, in an icon of HeroWeight's own where no
  icon set has one
  ([decision 30](decisions/0030-the-art-is-drawn-from-numbers-in-the-app.md)).
- **11** — Settled. No staging environment: the node has the room, but before release
  production is where a section is proven, and a weekly restore of the nightly backup gives what
  staging would be wanted for
  ([decision 32](decisions/0032-no-staging-a-restore-drill-instead.md)). Crash reports go to a
  self-hosted GlitchTip through Sentry's SDKs, so no third party holds them
  ([decision 33](decisions/0033-crash-reports-go-to-glitchtip.md)). The data health checks live
  in one module that reads every table and repairs nothing
  ([decision 31](decisions/0031-the-service-checks-its-own-data.md)). Logs were settled before:
  Loki and Grafana on the cluster, filtered by the log keys.
- **12** — Settled. The minimum age is 16; the date of birth is asked, checked and not kept, so
  leaderboards get no age groups, and the terms are agreed to by version
  ([decision 34](decisions/0034-sixteen-or-older-and-the-terms-are-agreed-to.md)). Body weight is
  collected from a player who chooses to tell it, by consent
  ([decision 35](decisions/0035-body-weight-is-the-players-to-tell.md)). Two it had not been
  asked: what is done about content from players, and by when
  ([decision 36](decisions/0036-what-players-post-is-filtered-reported-and-answered-within-a-day.md));
  and that the export lives in `operations` while the thirty days of grace stay
  ([decision 37](decisions/0037-a-players-copy-of-their-data-and-how-erasure-stands.md)). The
  staging question, asked again by section 11: still no, the beta runs against production.
- **13** — Settled ([decision 38](decisions/0038-prepared-players-are-played-through-the-api.md)).
  The players' past is played through the API on a clock that can be set, by a command among the
  tests, so it is in no production build. The test runs on a local stack with a database of its
  own, in the browser first and on a phone once there is a development build. The script and the
  findings are files in `docs/`. It runs before the beta.
