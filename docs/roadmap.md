# Roadmap

GymQuest is built in sections. Each section gets its own detailed plan when it is started; this file
tracks the order, what each one delivers, and the questions that must be answered when it begins.

Status values: `not started`, `in progress`, `done`.

| # | Section | Delivers | Needs | Status |
|---|---|---|---|---|
| 0 | Foundation / walking skeleton | Monorepo, backend + app skeleton, keyed logging, versioning, CI, local stack, first deploy | — | done, except a run on a real phone (no emulator on the dev machine) |
| 1 | Identity & accounts | Sign-up/in (email, Google, Apple), sessions, profile, roles, account deletion | 0 | in progress: see below |
| 2 | Design system & app shell | Tokens, base components, navigation, game components, icon pipeline | 0 | not started |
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
email verification and password reset by code, profile, roles, account deletion with a grace period,
clean-up jobs), and in the app: sign-up, sign-in, password reset, choosing a username, confirming the
email, and the account screen (profile, password, signed-in devices, sign out, delete).

Left before the section is done:

- **Google and Apple buttons in the app.** The backend endpoints exist. The app side needs OAuth client
  ids from Google Cloud, Sign in with Apple enabled for the bundle id, the native libraries
  (`expo-apple-authentication`, a Google sign-in library) and a development build on a phone to test on.
  Set `GOOGLE_CLIENT_IDS` / `APPLE_CLIENT_IDS` on the backend at the same time.
- **A first real email.** The production configuration is in `apps/gymquest2` in `k3s-config`
  (`AUTH_TOKEN_SECRET`, the Resend SMTP settings, `MAIL_FROM`, `ADMIN_EMAILS`) and Resend accepts the
  key. What has not happened yet is a sign-up against production that delivers its code, which also
  proves the sender domain is verified.
- **Changing the email address** of an account. Nothing needs it yet.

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
  ([decision 11](decisions/0011-account-deletion-grace-period.md)).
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
