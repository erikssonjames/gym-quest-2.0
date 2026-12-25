# The beta

How HeroWeight gets from "runs in the browser on a developer machine" to "in the stores", in three
steps that each have a way in and a way out. The first iPhone builds for the store were made on 2026-12-25.

## iPhone first

Decided on 2026-12-19: the app goes to the App Store first, and to Google Play later or not at all.

- **Google wants an organization behind a health app.** Its
  [Play Console requirements](https://support.google.com/googleplay/android-developer/answer/10788890)
  say health apps register as an organization, with a D-U-N-S number, and its
  [list of categories](https://support.google.com/googleplay/android-developer/answer/13996367)
  counts fitness trackers as health apps. The examples it gives for the rule are medical apps, so
  it may be read more kindly, but a refusal would come after the work. There is no business behind
  HeroWeight.
- **Apple takes a private person.** Their legal name is shown as the seller.

Android stays supported in the code. What is said about Google Play below waits until there is a
business to publish under, or an answer from Google that a personal account will do.

## What it runs against

Production. There is no staging environment
([decision 32](decisions/0032-no-staging-a-restore-drill-instead.md)), and the beta is not a
reason for one: testers are players, and their data is real from their first set. That has two
consequences.

- **The test data goes first.** Production holds test accounts from building the app. They are
  deleted before the first tester signs up, and from then on the database is treated as real:
  no clearing it, and every migration has to work with the app versions testers have installed.
- **The beta is the release, with fewer people.** Whatever must be true for the public must be
  true for the first tester: backups off the node, alerts that reach somebody, a policy that
  says what happens.

## Before the first build

Things only the owner of the accounts can do, each needed by something a section left open:

- [ ] **An Apple Developer account,** as an individual. 99 USD a year.
- [ ] *Later:* **a Google Play developer account,** as an organization (see above). Should a personal
      one do after all: one made since November 2023 has to run a closed test with at least 12
      testers for 14 days before it may publish to production.
- [ ] **Whether you are a trader,** which Apple asks before an app can be sold or given away in the
      EU. A trader's address, phone number and email are shown on the App Store.
- [x] **The EAS project made anew** as `@erikssonjames/heroweight`, on 2026-12-25. Its id is in `app.json`
      (`extra.eas.projectId`). Should `eas init` be run again: it also writes settings of the plugins into
      `app.json` (`android.permissions`, `extra.router`). Take them out, because they are worked out at
      every build.
- [ ] **Push credentials** from `eas credentials`: an APNs key, and for Android later an FCM key
      and `google-services.json`. Then `PUSH_ENABLED=true` in `apps/heroweight`.
- [ ] **Two R2 buckets:** one for videos (sections 6 to 8: `MEDIA_S3_*`, and CORS on the bucket),
      one private for backups (section 11). Videos stop at 8 GB, so that both stay within the 10 GB
      that are free ([decision 42](decisions/0042-the-videos-have-a-limit-of-their-own.md)).
- [ ] **A login to GlitchTip,** with its email switched on (`docs/operations.md`).
- [ ] **Source maps** uploaded by the build, so a crash report from a release build is readable.
      Metro already gives a bundle its id. What is left: an auth token for GlitchTip as the EAS
      secret `SENTRY_AUTH_TOKEN`, and `disableAutoUpload` taken out of `app.json`. Without the
      token the upload fails the build, which is why it is still switched off.
- [ ] **The name** searched in the trademark registers of the EU, Sweden and the USA, and reserved in
      App Store Connect ([decision 45](decisions/0045-the-app-is-called-heroweight.md)).
- [ ] **A mailbox that is read** behind `heroweight@jameseriksson.com`, or `MAIL_REPLY_TO` and
      `LEGAL_CONTACT_EMAIL` pointing at one. The policy, the terms and the stores all send
      people there.
- [ ] **A sending subdomain for email** (step 1.2 of the roadmap), so the first real sign-up
      codes do not land in spam.
- [x] **The alert for reports that wait:** `HeroWeightReportWaiting` in `k3s-config`, on
      `heroweight_reports_oldest_open_timestamp_seconds`, at 12 hours
      ([decision 36](decisions/0036-what-players-post-is-filtered-reported-and-answered-within-a-day.md)).
- [ ] **The user test** (section 13), so that what it finds is fixed before strangers find it.
      The script is [user-test.md](user-test.md), and what it found
      [user-test-findings.md](user-test-findings.md).

## Building

`mobile/eas.json` has three profiles. Only `production` has been run:

- `development`: a development build, the one that replaces Expo Go. It is what push and the
  native half of the crash reporter are tried on. `expo-dev-client` is installed for it, so
  `pnpm start` now expects such a build on the phone; `pnpm start --go` is Expo Go as before.
- `preview`: an installable build for a few phones, without the stores.
- `production`: the build that goes to TestFlight and to Google Play.

All three talk to `https://heroweight-api.jameseriksson.com`.

```
npx eas-cli@latest device:create                                   # once for each iPhone, before the first two
npx eas-cli@latest build --profile development --platform ios
npx eas-cli@latest build --profile preview --platform ios
npx eas-cli@latest build --profile production --platform ios
npx eas-cli@latest submit --profile production --platform ios       # to TestFlight
```

## Releasing a version

`main` is what is deployed. Work on the next version happens on a branch of its own
([decision 56](decisions/0056-a-merge-to-main-releases-the-app.md)):

1. `git switch -c version/1.1.0` from `main`, and `version` in `mobile/app.json` set to `1.1.0`.
2. Work there. Larger pieces get a branch and a pull request of their own, into the version branch.
3. A pull request from the version branch to `main`. The check fails when `app.json` does not say the version of
   the branch, or says one that is released already.
4. Merge it. The backend is deployed within minutes. The workflow `Release app` builds the app, sends it to
   App Store Connect and puts the tag `app-v1.1.0` on the commit.
5. Try the build in TestFlight. Then, in App Store Connect, make the version, choose the build and submit it for review.

Players have the old app until Apple is done and they update, so the backend of the new version has to
work with it. A build that Apple turned down is made again with `Run workflow` on `Release app`, under the same version.

The workflow needs one secret: an access token from <https://expo.dev/settings/access-tokens>, saved with
`gh secret set EXPO_TOKEN`. The key it sends the build to Apple with is kept by EAS already.

## Updates over the air

A fix that is only JavaScript or pictures can go to phones that already have the app, without a build and
without the store ([decision 55](decisions/0055-fixes-reach-the-app-over-the-air.md)). From `mobile/`, with
everything committed:

```
pnpm ota "What it fixes" --dry-run             # makes the bundle and checks it, sends nothing
pnpm ota "What it fixes" --channel preview     # to the preview builds, to try it
pnpm ota "What it fixes"                       # to everybody
```

- **Only builds with the same `version` get it.** If `main` has moved on to the next version, make the fix
  on a branch from the tag of the released one (`app-v1.0.0`).
- **Never for something native:** a package with native code, a plugin or a permission in `app.json`, a new Expo
  SDK. That is a new version and a build. Neither for a new feature, which Apple wants to review.
- **The backend first,** when the fix needs a change there.
- **It is there after two starts:** the first downloads it, the second runs it. Settings, About then says
  `Version 1.0.0 · update` and the start of its id.
- **If it changes what the app reads from the answers it kept,** raise `KEPT_FORMAT` in
  `src/api/persistence.ts`.
- **Variables come from `eas.json`,** not from EAS's website. One that a build needs goes there, or updates lack it.

The first build is also the first run on a real phone, which every section of the roadmap left
open. Walk through those lists before inviting anybody.

## The three steps

**1. Internal: one to five people who know it is unfinished.** TestFlight's internal testers
and Google Play's internal testing track. No store review. This is where the lists of "a run on
a real phone" are worked off, push is seen to arrive, and a video goes to the real bucket.

Out when: sign-up, a logged session offline and online, a quest claimed, a video handed in and
reviewed, a push received and the export downloaded have all been done on an iPhone, and the data
health checks are clean.

**2. Closed: twenty to fifty invited people.** TestFlight's external testers (Apple reviews the
first build), 14 days at least. With Google Play, a closed track and 12 testers or more. This
is the first time strangers post comments and hand in videos, so it is the first test of the
review queue as a daily job.

Out when, over two weeks: no crash that affects more than one tester is open, every report in
the queue was answered within a day, the alerts fired for nothing that was not real, a restore
drill passed each Sunday, and the numbers of the game look as the simulator said they would
(nobody at rank five in a week).

**3. Open: the stores.** The listing from [store-listing.md](store-listing.md), in the EU and
EEA first.

## What a tester is told

- It is a beta: things break, and numbers of the game may be rebalanced. XP already earned is
  not taken away by a rebalance, because the ledger keeps what was paid.
- Where to say what is wrong: `Write to us` under Profile, Settings, Your data, with the reference an
  error shows.
- The privacy policy and the terms apply as they are. A tester's data is a player's data.

## Going back

- **A bad build:** stop the rollout in the store, and raise `MIN_APP_VERSION` once a fixed build
  is out, so the bad one is told to update. If the fault is in JavaScript, send the fix over the air
  as well: it is there sooner than a review.
- **A bad update:** `npx eas-cli@latest update:rollback`, from `mobile/`, goes back to the update before it or to what came
  with the build. Phones follow after two starts, like any update.
- **A bad backend deploy:** Flux runs the image the repository names; put the previous tag back
  in `k3s-config`. A migration that already ran is not undone by that, which is why migrations
  only ever add.
- **Bad data:** the restore in `docs/operations.md`. Read what it says about accounts erased
  since the backup.

## What the beta has to answer

- Whether the review queue is one person's job at fifty players, and what it is at five hundred.
- Whether anybody under 16 gets in, and how it is noticed.
- Whether the weekly streak, the day's limit and the quests feel fair to people who did not
  design them.
- Whether bodyweight classes are wanted, now that the weight can be told
  ([decision 35](decisions/0035-body-weight-is-the-players-to-tell.md)).
