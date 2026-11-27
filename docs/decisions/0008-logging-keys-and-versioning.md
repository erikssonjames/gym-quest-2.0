# 8. Logs are keyed on session and user; every build is identifiable

**Decision.** The backend logs JSON. A filter puts `requestId`, `clientSessionId`, `sessionId`,
`userId`, `appVersion` and `platform` into the logging context for each request, and the same keys are
set for jobs and event handlers. The app sends the client-side keys as headers on every call.

Every backend build carries a version and a commit, served by `/api/v1/meta` and `/actuator/info` and
written on every log line. Images are tagged `main-<unix ts>-<sha7>` for Flux, plus `vX.Y.Z` on
releases. `/api/v1/meta` also returns the minimum app version the backend still supports.

**Why.** "What happened to this user in this session" should be one filter in the log viewer. And with
app versions living on phones for months, any log line or bug report must say exactly which backend
and which app build produced it.

**Consequence.** New entry points (a job, a consumer) must set the context keys. API changes stay
backward compatible until the minimum app version moves past the clients that need the old shape.
