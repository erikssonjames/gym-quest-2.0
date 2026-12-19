# 10. Email goes out over SMTP through Resend, and carries a code instead of a link

**Decision.** Sign-up and password-reset emails contain a six-digit code that the user types into
the app. The backend sends mail over SMTP; in production the SMTP server is Resend, in development it
is a Mailpit container that catches everything (inbox at <http://localhost:8025>).

**Why a code.** A link in an email has to find its way back into the app, which needs universal links
and a web page for the cases where they fail. A code needs neither, and works when the email is read
on another device.

**Why SMTP.** Every provider speaks it, so the provider is configuration (`SPRING_MAIL_HOST`, `_PORT`,
`_USERNAME`, `_PASSWORD`, and `MAIL_FROM`), not code. Resend was picked for its simple setup and a free
allowance that covers a beta; switching later means changing those five values.

**Consequence.**

- A six-digit code can be guessed, so it is short-lived (30 minutes to finish a sign-up, 15 to reset a
  password), stops working after five wrong attempts, and a new one can be requested once a minute.
  Only a hash of the code is stored. These numbers are settings under `heroweight.identity`.
- Mail is sent after the transaction commits, off the request thread. A failed send is logged and the
  user asks for a new code; the request that triggered it has already succeeded.
- Without a configured SMTP server the backend sends nothing and logs a warning per email, without the
  message text, because that text holds the code.
- The sender address must be on a domain verified with the provider, and a verified root domain does
  not cover its subdomains. Mail goes out from `heroweight@jameseriksson.com`: an address people can
  answer, not `no-reply`. Moving to a subdomain used only for this app, so its reputation is separate
  from other mail on the root domain, is left for before launch.
- Every email has an HTML part and a plain-text part with the same words, built from one
  `platform.EmailContent`. A module writes the parts (paragraph, code, fine print); the layout and
  colours are in that class.
