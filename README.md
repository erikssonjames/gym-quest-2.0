# HeroWeight

A strength-training log turned into a game.

You plan a workout, log it set by set, and finish it to earn XP. XP makes you level up, and along the
way you complete quests and unlock badges. The point is to make showing up and training consistently
feel rewarding, the way progress in a game does.

## Status

Twelve of the thirteen sections of the roadmap are built: accounts, the exercise catalog, workout
logging that works offline, XP in four skills with levels and ranks, the checks that keep it
honest and the reviewers behind them, quests and badges, personal records and leaderboards with
a video as proof, following, a feed and notifications, the game's own art, what it takes to run
it (health checks on its own data, alerts, backups and crash reports), and what a launch asks for:
the privacy policy, the export of a player's data and the texts for the stores. What is left
before a release is section 13, a walk through every flow by hand
([docs/user-test.md](docs/user-test.md)), and the beta, which needs the store accounts
([docs/beta.md](docs/beta.md)). Nothing has run on a real phone yet. [docs/roadmap.md](docs/roadmap.md) says where each section stands and
[docs/architecture.md](docs/architecture.md) describes how it fits together.

## Run it locally

You need Docker, JDK 25, Node 22 and pnpm. To have uploaded videos checked you also need `ffprobe`
and `ffmpeg` on the path (on Windows: `winget install Gyan.FFmpeg`); everything else runs without.

```
docker compose up -d                 # PostgreSQL on :5433, Mailpit (email) on :8025, S3Mock (videos) on :9090
cd backend && ./gradlew bootRun      # API on http://localhost:8080
cd mobile && pnpm install && pnpm web
```

`pnpm web` opens the app in a browser. To run it on a phone, install Expo Go, copy `mobile/.env.example`
to `mobile/.env`, set `EXPO_PUBLIC_API_URL` to your computer's address on the local network, and run
`pnpm start`.

Emails the backend sends in development (sign-up and password-reset codes) are not delivered
anywhere: read them in Mailpit at <http://localhost:8025>.

Once signed in, the home screen shows the app's version and the backend's. Every request it makes is logged by the
backend as one JSON line tagged with the request id, the app launch id, the app version and the platform.

### With prepared players and HeroWeight Plus

Run these commands in PowerShell from the repository root with Docker Desktop running.
Preparing players replaces the local user-test database and test videos. Sign out first if
you used it before. Everyday development data is separate.

```powershell
docker compose up -d --wait
if ($LASTEXITCODE -ne 0) { throw "Local services failed to start" }
.\backend\gradlew.bat -p backend preparePlayers
if ($LASTEXITCODE -ne 0) { throw "Player preparation failed" }
docker compose --profile user-test up -d --build
Set-Location mobile
pnpm install --frozen-lockfile
$env:EXPO_PUBLIC_API_URL = "http://localhost:8090"
pnpm exec expo start --web --port 8084
```

On macOS or Linux, use `./backend/gradlew -p backend preparePlayers` and
`export EXPO_PUBLIC_API_URL=http://localhost:8090` in place of the Windows equivalents,
and `cd mobile` to change folders. The prepared backend runs on port 8090.

Open [the web app](http://localhost:8084) and sign in as `plus@quest.test` with the password
printed by the task, including spaces. This player has a year of Plus with Inferno and Molten
equipped. No store purchase is needed. See [the user test](docs/user-test.md) for all accounts.

For later sessions, start the existing services with
`docker compose --profile user-test up -d` from the root, then start Expo with the same API URL.
Skip preparation to keep your changes.

## Deployment

The backend runs on the home k3s cluster at <https://heroweight-api.jameseriksson.com>
(`/api/v1/meta` shows the deployed version and commit).

- **How updates flow.** A push to `main` that touches the backend builds
  `ghcr.io/erikssonjames/heroweight-api:main-<unix ts>-<sha7>`. Flux on the cluster picks up the newest
  tag within a few minutes and rolls it out. A `vX.Y.Z` git tag also publishes an `X.Y.Z` image.
- **Where it is defined.** `apps/heroweight/` in `erikssonjames/k3s-config` (namespace `heroweight`).
  The landing page (`site/`) is the image `heroweight-site` in the same folder, published by a push
  to `main` that touches it, at <https://heroweight.jameseriksson.com>.
- **Where data lives.** PostgreSQL 18 in the same namespace, on the 20 Gi volume `heroweight-postgres`.
  Removing the app from `k3s-config` deletes that volume.
- **Secrets.** Encrypted in `k3s-config` with SOPS + age (`apps/heroweight/secrets.sops.yaml`); see
  `infra/SECRETS.md` in that repo. Besides the database password the backend needs `AUTH_TOKEN_SECRET`
  (it does not start without it) and the SMTP settings for email; `application.yaml` lists them all.
- **Videos** go to a Cloudflare R2 bucket (`MEDIA_S3_ENDPOINT`, `MEDIA_S3_BUCKET`,
  `MEDIA_S3_ACCESS_KEY`, `MEDIA_S3_SECRET_KEY`). It is not set up yet, so handing in a video for
  a skill quest or a leaderboard ends in an error in production.
- **Logs.** `kubectl -n heroweight logs deploy/heroweight-api`, or Grafana (Loki) on the cluster. Lines are
  JSON, so filter on `requestId`, `clientSessionId`, `userId` or `sessionId`.
- **Watching it.** The database is dumped every night and the dump restored every week, alerts
  come by email, crash reports go to GlitchTip on the cluster, and admins have an Operations
  screen in the app. [docs/operations.md](docs/operations.md) is the runbook: what each alert
  means, how to restore, how to run the load check.

## Checks

```
cd backend && ./gradlew check
cd mobile && pnpm lint && pnpm typecheck && pnpm test
```
