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

## Checks

```
cd backend && ./gradlew check
cd mobile && pnpm lint && pnpm typecheck && pnpm test
```
