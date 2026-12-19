# 11. Deleting an account takes effect after a grace period

**Decision.** When a user deletes their account they are signed out on every device at once, and the
account is erased 30 days later by a nightly job. Signing in during those 30 days cancels the deletion.

**Why.** An immediate, permanent delete cannot be undone after a mistake, and a stolen phone or session
could destroy years of training history in one tap. The grace period costs little: the data is erased
on a date the user is told.

**Consequence.**

- The date of erasure (`purge_after`) is written on the account when deletion is requested and stated
  in the email sent at that moment. Changing the grace period (`heroweight.identity.account-deletion-grace`)
  affects later requests only.
- Three events tell other modules what to do: `AccountDeletionRequested` (hide this user from others),
  `AccountRestored` (show them again) and `AccountPurged` (erase or anonymise what you hold). Each module
  that stores per-user data must handle `AccountPurged` when it is built.
- An access token issued before the request stays valid until it expires, but every endpoint that
  loads the account treats it as signed out.
- Section 12 (GDPR export and delete) builds on this; whether 30 days satisfies "without undue delay"
  for an explicit erasure request is checked there.
