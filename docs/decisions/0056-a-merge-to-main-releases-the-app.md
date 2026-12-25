# 56. A merge to main releases the app, and work happens on the branch of a version

A merge to `main` already deployed the backend, while the app was built and sent to Apple by hand from
whatever was on a developer's machine. The first store build was made from changes nobody had committed.
James asked for a version to be built and published when it is merged, and to work on version branches until then.

**Decision.**

- **`main` is what is deployed.** The next version is worked on in `version/<version>` and merged when it is ready.
- **The version is `version` in `mobile/app.json`,** and nowhere else. The sign-in screen and Settings show it.
- **A merge with a version that has no tag builds the app** on EAS and sends it to App Store Connect
  (`.github/workflows/release-app.yml`). Then the commit gets the tag `app-v<version>`.
- **A merge without a new version builds nothing.** A change to the backend or the landing page needs no app.
- **Submitting to Apple's review stays a person's step,** in App Store Connect, after a look at the build in TestFlight.

**Why.**

*By the version and not by every merge.* A build takes minutes and one of the account's builds, and Apple takes a
version once. The tag is also what an over-the-air fix starts from
([decision 55](0055-fixes-reach-the-app-over-the-air.md)).

*GitHub Actions and not Expo's own workflows,* because everything else that happens on a merge is there. It costs one
secret.

*Not into review by itself.* The upload ends in TestFlight, which is the only place a store build can be tried before
players have it.

**Consequence.**

- The backend of a version is live before its app: days, when Apple takes days. It has to work with the app before it,
  which was the rule already.
- A backend fix that cannot wait goes to `main` on a branch of its own and is then merged into the version branch.
- Nothing on GitHub stops a push to `main` that skips all this. Branch protection would.
