# Roadmap

GymQuest is built in sections. Each section gets its own detailed plan when it is started; this file
tracks the order, what each one delivers, and the questions that must be answered when it begins.

Status values: `not started`, `in progress`, `done`.

| # | Section | Delivers | Needs | Status |
|---|---|---|---|---|
| 0 | Foundation / walking skeleton | Monorepo, backend + app skeleton, keyed logging, versioning, CI, local stack, first deploy | — | done |
| 1 | Identity & accounts | Sign-up/in (email, Google, Apple), sessions, profile, roles, account deletion | 0 | in progress: see below |
| 1.1 | Design system foundations | The GymQuest design system in code: tokens for light and dark, gluestack-ui components, the code input, polished sign-in screens | 1 | done, except a run on a real phone |
| 1.2 | Email that arrives and looks right | A designed HTML email, a sender that is not `no-reply`, sending from a subdomain | 1 | in progress: the code is done, the sender switch is not (see below) |
| 2 | App shell & game components | Navigation and tab bar, game components (level card, quest card, XP chip, reward moments), app icon and splash | 1.1 | not started |
| 3 | Exercise catalog & workout logging | Catalog (weights, bodyweight, holds), plan a workout, log set by set offline-first, history | 1, 2 | not started |
| 4 | Progression: XP, levels, ranks | XP ledger, uncapped RuneScape-style curve, rank tiers, level-up moments, balancing simulator | 3 | not started |
| 5 | Integrity | Hard bounds, daily cap, plausibility rules, flags, XP holds, trust score | 4 (built alongside) | not started |
| 6 | Media & review | R2 upload pipeline, video processing, admin review queue, sanctions | 1 | not started |
| 7 | Quests & badges | Quest engine (daily, weekly, milestone, streak, skill, quest lines), rewards, video-verified quests | 4, 5, 6 | not started |
| 8 | PRs | Automatic personal PRs; global PR submissions with video, leaderboards | 3, 6 | not started |
| 9 | Social | Follow, privacy, feed, reactions, comments, push, report/block | 4, 7, 8 | not started |
| 10 | Art: ranks & quest icons | Custom SVG set for ranks, quest categories and badges (parallel track from section 2) | 2 | not started |
| 11 | Operations hardening | Full job set, health-check dashboard, alerting, backups and restore drill, load check | all | not started |
| 12 | Launch readiness | Privacy policy, GDPR export/delete, store listings, UGC compliance, beta rollout | all | not started |

## Section 1: where it stands

Done and tested: the whole backend (email and password, Google and Apple ID tokens, rotating sessions,
sign-up and password reset by emailed code, profile, roles, account deletion with a grace period,
clean-up jobs), and in the app: sign-up with the emailed code, sign-in, password reset, choosing a
username, and the account screen (profile, password, signed-in devices, sign out, delete). It runs in
production, and a sign-up there has delivered its code through Resend.

Left before the section is done:

- **Email that arrives.** Mail is delivered, but to spam. That is step 1.2.
- **Google and Apple buttons in the app.** The backend endpoints exist. The app side needs OAuth client
  ids from Google Cloud, Sign in with Apple enabled for the bundle id, the native libraries
  (`expo-apple-authentication`, a Google sign-in library) and a development build on a phone to test on.
  Set `GOOGLE_CLIENT_IDS` / `APPLE_CLIENT_IDS` on the backend at the same time.
- **Changing the email address** of an account. Nothing needs it yet.

## Step 1.1: what it covered

Section 2 was to deliver the design system. Its foundations were pulled forward because the first
screens already needed them: the tokens of the GymQuest design system for both themes, the base
components on gluestack-ui ([decision 13](decisions/0013-gluestack-on-uniwind.md)), the six-box code
input, and the sign-in, sign-up, password and account screens rebuilt on them.
[design-system.md](design-system.md) says where each part lives. Section 2 keeps the app shell and the
game components. Not yet done: a run on a real phone, which is the first test of gluestack and Uniwind
outside the browser.

## Step 1.2: what it must do

Sign-up and password-reset emails land in spam and are plain text. Resend's own checks flag two things:
the sender is `no-reply@`, and mail goes out from the root domain.

Done in code:

- Every email is a designed HTML email with a plain-text alternative that says the same, built from
  one `EmailContent` (`backend/.../platform/EmailContent.java`), in the design system's light colours,
  with the code set large.
- The default sender is `GymQuest <hello@mail.jameseriksson.com>`, and a `Reply-To` can be configured
  (`MAIL_REPLY_TO`).

Left, in this order:

1. Add `mail.jameseriksson.com` as a domain in Resend and create the DNS records it shows in
   Cloudflare. Add a DMARC record for it too: a TXT record named `_dmarc.mail` with the value
   `v=DMARC1; p=none;`.
2. Once Resend shows the domain as verified, change `MAIL_FROM` in `apps/gymquest2/api.yaml` in
   `k3s-config` to `GymQuest <hello@mail.jameseriksson.com>`. Until then production keeps sending from
   the root domain, because that value is set there explicitly. Switching before the domain is
   verified would make every email fail.
3. Decide which mailbox receives replies and set `MAIL_REPLY_TO` to it.
4. Sign up against production and check that the email lands in the inbox. A new sending domain has
   no reputation yet, so the first emails can still be filtered; marking one as "not spam" helps.

## Notes that shape specific sections

**4 — Levels.** RuneScape's curve:

```
xp(L) = floor( 1/4 * Σ(n = 1 .. L-1) floor(n + 300 * 2^(n/7)) )
```

XP roughly doubles every 7 levels, so level 92 is half of 99. The formula continues past 99, which gives
"no cap" for free. The three constants (300, 7, 1/4) stay tunable. The section starts with a simulator
that plays personas (casual, consistent, obsessive) through the curve before any number is fixed.

**7 — Quests.** Definitions are data. An objective is a declarative criterion (metric, exercise filter,
threshold, time window) evaluated against training events. Prerequisites make quest lines possible.

**9 — Feed.** Read-time fan-out (query by followed ids, cursor paging) is enough at this scale. The
event model allows write-time fan-out later.

## Open questions, by the section that must answer them

- **1** — Settled. Email goes through Resend over SMTP and carries a code, not a link
  ([decision 10](decisions/0010-email-codes-over-smtp.md)). Aggregates are persisted with JPA
  ([decision 9](decisions/0009-jpa-for-persistence.md)). Account deletion has a 30-day grace period
  ([decision 11](decisions/0011-account-deletion-grace-period.md)). An account is only created once its
  email address is proven ([decision 12](decisions/0012-sign-up-needs-the-emailed-code.md)).
- **3 / 4** — The first cross-module event adds the outbox table (Spring Modulith event publication registry).
- **4** — One overall level, or RuneScape-style skills (Push, Pull, Legs, Core, Balance…) plus a total
  level? Leaning towards skills + total, because it gives quests natural prerequisites.
- **4 / 5** — Does the absolute daily cap cover everything, or only self-reported workout XP, with
  verified long-quest payouts outside it? Leaning towards the latter; otherwise a quest that takes months
  cannot pay out on the day it completes.
- **6** — How long rejected videos are kept. In-app recording only, or gallery uploads too. Which
  S3-compatible server stands in for R2 in local development.
- **8** — Global leaderboard categories (bodyweight class, sex, age) and per-exercise form standards.
- **9** — Asymmetric follow with optional private accounts, or mutual friends only. Which events post
  automatically and which ask first.
- **11** — Whether a staging environment on the single-node cluster is worth its resources. Crash
  reporting for the app (Sentry or self-hosted GlitchTip). Log aggregation is settled: the cluster
  already runs Loki + Grafana, and the backend's JSON logs can be filtered there by the log keys.
- **12** — Minimum age. Whether bodyweight is collected (health-adjacent data under GDPR).
