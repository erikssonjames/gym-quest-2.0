# GymQuest

A strength-training log turned into a game.

You plan a workout, log it set by set, and finish it to earn XP. XP makes you level up, and along the
way you complete quests and unlock badges. The point is to make showing up and training consistently
feel rewarding, the way progress in a game does.

## Status

The foundation is in place: a Spring Boot backend and an Expo app that talk to each other, with
logging, versioning, tests and CI. No game features exist yet. [docs/roadmap.md](docs/roadmap.md) lists
the sections that follow and [docs/architecture.md](docs/architecture.md) describes how it fits together.

## Run it locally

You need Docker, JDK 25, Node 22 and pnpm.

```
docker compose up -d                 # PostgreSQL on localhost:5433
cd backend && ./gradlew bootRun      # API on http://localhost:8080
cd mobile && pnpm install && pnpm web
```

`pnpm web` opens the app in a browser. To run it on a phone, install Expo Go, copy `mobile/.env.example`
to `mobile/.env`, set `EXPO_PUBLIC_API_URL` to your computer's address on the local network, and run
`pnpm start`.

The app's first screen shows its own version and the backend's. Every request it makes is logged by the
backend as one JSON line tagged with the request id, the app launch id, the app version and the platform.

## Deployment

The backend runs on the home k3s cluster at <https://gymquest-api.jameseriksson.com>
(`/api/v1/meta` shows the deployed version and commit).

- **How updates flow.** A push to `main` that touches the backend builds
  `ghcr.io/erikssonjames/gymquest-api:main-<unix ts>-<sha7>`. Flux on the cluster picks up the newest
  tag within a few minutes and rolls it out. A `vX.Y.Z` git tag also publishes an `X.Y.Z` image.
- **Where it is defined.** `apps/gymquest2/` in `erikssonjames/k3s-config` (namespace `gymquest2`).
  The older `apps/gym-quest` there is the previous app and is unrelated.
- **Where data lives.** PostgreSQL 18 in the same namespace, on the 20 Gi volume `gymquest2-postgres`.
  Removing the app from `k3s-config` deletes that volume.
- **Secrets.** Encrypted in `k3s-config` with SOPS + age (`apps/gymquest2/secrets.sops.yaml`); see
  `infra/SECRETS.md` in that repo.
- **Logs.** `kubectl -n gymquest2 logs deploy/gymquest-api`, or Grafana (Loki) on the cluster. Lines are
  JSON, so filter on `requestId`, `clientSessionId`, `userId` or `sessionId`.

## Checks

```
cd backend && ./gradlew check
cd mobile && pnpm lint && pnpm typecheck && pnpm test
```
