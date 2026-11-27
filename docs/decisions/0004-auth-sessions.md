# 4. Our own tokens, with sessions stored in Postgres

**Decision.** Sign-in is email/password, Google or Apple. Whatever the method, the backend issues its
own short-lived JWT access token and a rotating opaque refresh token. Refresh tokens are stored hashed
in `auth_session`, one row per signed-in device.

**Why.** A stored session can be listed, revoked and cleaned up, and gives logs a stable `sessionId`.
Keeping sessions in the database also means a rollout does not sign everyone out. Apple requires Sign
in with Apple whenever another social login is offered on iOS, so the three methods come as a set.

**Consequence.** The backend verifies Google and Apple ID tokens itself. A scheduled job removes
expired and revoked sessions.
