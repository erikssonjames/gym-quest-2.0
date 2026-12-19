# 33. Crash reports go to GlitchTip on the cluster, through Sentry's SDKs

The roadmap asked section 11 to choose between Sentry and a self-hosted GlitchTip for the app's
crash reports. Until now an error in the app was seen by whoever held the phone, and one in the
backend was a line in Loki that somebody had to go looking for.

**Decision.**

- **GlitchTip runs on the cluster** (`apps/glitchtip` in `k3s-config`,
  `https://glitchtip.jameseriksson.com`): one process and its own PostgreSQL. Nobody can sign up.
- **The app and the backend use Sentry's SDKs** (`@sentry/react-native`, `sentry-spring-boot-4`).
  GlitchTip speaks Sentry's protocol, so the address a build reports to is the only thing that
  says which of the two it is.
- **Only errors are sent.** No sessions, no tracing, no replays, no profiling, no screenshots, no
  request bodies, nothing the SDK counts as personal. The sample rates stay unset, because a
  number, even 0, switches that machinery on.
- **A report carries the ids the logs carry.** From the app: `clientSessionId`, the version, the
  platform and the account's id. From the backend: every log key, so a report names the
  `requestId` whose lines are in Loki. The account's id is the only thing about a person.
- **In the backend every line logged at ERROR is a report:** an exception no handler expected, a
  job that failed. A refused request (4xx) is not an error and is not logged as one.
- **In the app, an error nothing caught reports itself.** A screen that fails to draw is caught
  by the router's error boundary, which reports it and shows a plain screen with `Try again` and
  the id of this launch as a reference.
- **Without an address nothing is started and nothing is sent** (`EXPO_PUBLIC_SENTRY_DSN`,
  `SENTRY_DSN`). That is how a developer machine and the tests run.

**Why.**

- The two differ in who holds the reports. With GlitchTip no third party gets device data, so
  there is no processor to name in section 12's privacy policy, and no quota. The node has the
  room: GlitchTip and its database took about 250 MB when tried.
- Hosted Sentry would be nothing to run. Because the SDK is the same, moving there later is a
  changed address in two places.
- The backend already logs every error with the request's ids. Sending the same lines on gives
  them grouping and a count, and makes "an error was logged" something to be told about.

**Consequence.**

- GlitchTip runs on the node it reports about. While the node is down a phone keeps its reports
  and sends them later; a browser does not.
- **Reports from a release build of the app will show minified code** until source maps are
  uploaded with each build. That is set up with the first EAS build: automatic upload is
  switched off in `app.json` (`disableAutoUpload`) until there is a token to upload with. The
  Metro configuration that gives a bundle its id (`getSentryExpoConfig`) is in place since step
  12.1.
- `@sentry/react-native` is the version Expo SDK 58 pins (8.28). Later versions fix things for
  React Native 0.88 that matter on a phone; take what Expo pins when the SDK is next raised.
- Nothing native has run. In Expo Go and in the browser the SDK sends errors from JavaScript,
  which is what was tried. A crash in native code needs a development build to be seen.
- The keys of the two projects are in GlitchTip's database. Losing it would leave installed
  builds reporting to keys that no longer exist, so that database is dumped every night too.
- GlitchTip keeps a report for 90 days. Section 12's privacy policy says so, or changes it.
- GlitchTip can send an email about a new issue once somebody has a login and switches it on for
  a project. Until then the backend's errors are alerted on through Prometheus, and the app's
  are only seen by looking.
