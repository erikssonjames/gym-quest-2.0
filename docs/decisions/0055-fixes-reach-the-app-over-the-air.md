# 55. Fixes reach the app over the air, by hand, for the version they were made for

Every change to the app, a wrong word included, needed a new build, an upload and Apple's review. James
asked for over-the-air updates before the first release, because only a build that contains `expo-updates`
can ever receive one.

**Decision.**

- **`expo-updates`, served by EAS Update.** A build listens to the channel its profile in `eas.json` names:
  `development`, `preview` or `production`.
- **An update is for one version of the app.** The runtime version is `version` in `app.json` (the `appVersion`
  policy). So `version` is raised for every build that goes to the store, and always when something native
  changes: a package with native code, a plugin, a permission, the Expo SDK.
- **It is sent by hand, with `pnpm ota`,** from committed code. No update is sent by a merge to `main`; a new version is built by
  one ([decision 56](0056-a-merge-to-main-releases-the-app.md)).
- **It is downloaded while the app is open and used from the next start.** The app never restarts itself.
- **Settings names the update that runs,** and so does every crash report (`appUpdate`).
- **What the phone kept is kept.** The cache of answers is emptied by a new version, and by an update only when
  it raises `KEPT_FORMAT` (`mobile/src/api/persistence.ts`).

**Why.**

*The app's version, not a fingerprint of the native code.* A fingerprint notices a native change by itself.
But `MIN_APP_VERSION` compares versions, and an app that got an update made for a later version would
report that version. Tied to the version, both always agree. The cost is a rule somebody has to keep: a native
change without a new version sends JavaScript to phones that lack what it calls.

*A script of our own.* `eas update` takes its variables from EAS's website and not from `eas.json`. Nothing is
set there, so the update would look for the backend on the phone. The script makes the bundle with the
profile's variables and refuses to send one that does not contain them, the backend's address above all.

*By hand.* A merge deploys the backend, which can be put back in a minute. A phone takes an update when it
is next opened, and drops it as slowly.

*No restart.* Somebody may be in the middle of a set.

**Consequence.**

- Builds made before this one never receive an update. The three of 2026-12-25 are such builds.
- An update takes two starts to be seen, and nobody can be made to take it. What everybody must have is still
  a new version and `MIN_APP_VERSION`.
- Apple allows this for fixes, not for turning the app into something other than what was reviewed. New features go
  through the store.
- Expo is asked for an update at every start, and sees the phone's IP address and a random number of the
  installation. The privacy policy and `docs/store-listing.md` say so.
- Updates are not signed by a key of ours. Whoever gets into the Expo account can send code to every phone, so that
  account needs a second factor.
- No update has reached a phone yet. That needs a new build.
