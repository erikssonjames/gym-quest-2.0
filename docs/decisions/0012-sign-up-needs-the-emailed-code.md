# 12. An account is created only after its email address is proven

**Decision.** Signing up with an email address takes two requests. The first only emails a six-digit
code to the address. The second sends that code back together with the password, and that is when the
account is created. There are no unverified accounts: an address stored on an account is one its owner
has proven, by the code or because Google or Apple vouches for it.

**Why.** The first version created the account at once and asked for the code afterwards. Anyone could
then create an account under an address they do not own, and it stayed there, with their password,
until someone noticed. Proving the address first removes that whole state, and with it the special
rules it needed (an "unverified" flag in the API, taking over a squatted account on social sign-in).

**Consequence.**

- The password travels with the code, not with the first request. Whoever holds the code chooses the
  password, so asking for a sign-up with someone else's address gains nothing.
- A sign-up that is waiting for its code is a row in `pending_sign_up`, not an account. It holds a hash
  of the code and nothing else, and the nightly clean-up removes it once expired.
- The database enforces the rule: `app_user` has a check that an account with an email has
  `email_verified_at` set.
- A Google or Apple sign-in whose email the provider does not vouch for creates an account without an
  email address.
- Finishing a sign-up is safe to retry: once the account exists, the same email and password sign in.
- The codes follow the rules of [decision 10](0010-email-codes-over-smtp.md): short-lived, five
  attempts, one request a minute.
- Changing an account's email address, when it is built, must prove the new address the same way before
  storing it.
