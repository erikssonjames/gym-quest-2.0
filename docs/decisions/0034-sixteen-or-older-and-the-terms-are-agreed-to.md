# 34. Sixteen or older, said once and not kept; the terms are agreed to

The roadmap asked section 12 for the minimum age. Until now anybody with an email address had an
account, and nothing was agreed to.

**Decision.**

- **A person has to be 16 to have an account** (`heroweight.legal.minimum-age`).
- **The date of birth is asked for, checked and thrown away.** Sign-up sends it with the first
  request, so somebody too young is refused (`too_young`) before a code is mailed, and again with
  the code. The account keeps `age_confirmed_at` and nothing else. No column holds the date.
- **The terms are agreed to, by version.** A sign-up names the version it was shown
  (`/api/v1/meta` says which is in force); any other is refused with `terms_changed`. The account
  keeps the version and the moment. `platform.LegalDocuments` holds the versions, and a version
  is the day its document last changed in a way a player should know about.
- **An account that has not done both is asked on its way in.** `Me` says `ageConfirmed` and
  `termsAccepted`; while either is false the app shows one screen and nothing else
  (`POST /api/v1/me/consent`). That is every account from before this section, and every account
  whenever `TERMS_VERSION` changes. Somebody who then turns out to be too young is refused, the
  account stays unusable, and the screen offers to delete it.
- **Signing in with Google or Apple is a sign-up the first time**, and needs the same two things
  in the request: without them a new person gets `sign_up_details_required`.
- **The privacy policy is not agreed to.** It is information. Its version is printed on it.
- **The documents are web pages the backend serves** (`/legal/privacy`, `/legal/terms`,
  `/legal/delete-account`, `/legal/support`), public and outside the API document. The stores
  need addresses, somebody without the app has to be able to read them, and the app opens the
  same pages, so there is one text. What is a setting and not a sentence (the contact address,
  the minimum age, the version) is filled in.

**Why.**

- **Why 16.** Under the GDPR a child can agree to their own data being used from an age each
  country sets between 13 and 16. At 16 no parent has to be asked anywhere in the EU, so there is
  no parental-consent flow to build and none to get wrong. 13 would have needed one in half of
  Europe. 18 would have shut out teenage lifters for nothing the law asks.
- **Why the date is not kept.** The game needs to know one thing, that the person was old
  enough. A stored birth date is a piece of identity to protect, export and erase, and nothing
  uses it. It also settles what section 8 left open: **leaderboards get no age groups.**
- **Why asked twice at sign-up.** The first time spares somebody too young the wait for an email
  and us an address we have no reason to know. The second is the one that counts, because the
  account is made there.
- **Why a version and not a tick.** "Agreed" has to say to what. With the version on the account,
  new terms are put in front of everybody by changing one constant.
- **Why the gate is in the app and not in a filter.** A ban is enforced on every request, because
  a banned player wants in. An account from before the questions has no reason to dodge them, and
  every account made from now on has answered at creation. The backend still refuses the consent
  itself to somebody too young.

**Consequence.**

- Self-declared age is all there is: somebody who lies gets in. That is what the stores and the
  law expect of an app like this; an account found to belong to a child is erased by an admin at
  once (`docs/decisions/0037`).
- Section 9 asked whether the youngest players should be private by default. With nobody under
  16, no: an account starts public, as before.
- A change to the grace period, a retention time or a processor is a change to the privacy
  policy. `LegalPagesTests` compares the numbers on the pages with the settings.
- The texts were written with care and not by a lawyer. They should be read by one before the
  app is offered to the public.
