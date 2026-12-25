# Operations

How HeroWeight is watched in production, what each alert means, and what to do when something is
wrong. The reasoning is in decisions [31](decisions/0031-the-service-checks-its-own-data.md),
[32](decisions/0032-no-staging-a-restore-drill-instead.md) and
[33](decisions/0033-crash-reports-go-to-glitchtip.md). The cluster itself is described in
`erikssonjames/k3s-config`; this app is `apps/heroweight` there, and GlitchTip `apps/glitchtip`.

## Where to look

| What | Where |
|---|---|
| Is the data in order, did the jobs run, is anything waiting | The app: Profile, Settings, Admin, **Operations** (`/admin/operations`). The same as JSON: `GET /api/v1/admin/operations` |
| An alert | Your inbox. Alertmanager mails every `warning` and `critical` alert of the cluster |
| Traffic, response times, memory, backups | Grafana, dashboard **HeroWeight** (`https://grafana.jameseriksson.com`) |
| The exception behind an error | GlitchTip, `https://glitchtip.jameseriksson.com`, projects `heroweight-api` and `heroweight-app` |
| The log lines of one request or one launch of the app | Grafana, Explore, Loki: `{namespace="heroweight"} \| json \| requestId="..."`, or `clientSessionId`, `userId`, `jobName` |
| The deployed build | `https://heroweight-api.jameseriksson.com/api/v1/meta` |

Health and metrics are on port 8081 inside the cluster (`MANAGEMENT_SERVER_PORT`), which the
ingress does not route: `/actuator/health` is not reachable from outside, on purpose.

## The data health checks

Eleven checks, each a query for rows that should not exist, run once an hour (the job
`data-health`) and on demand with `Run the checks now`. A check that finds something shows its
first five findings as sentences. **Nothing is repaired automatically.**

| Check | What it means when it finds something | What to do |
|---|---|---|
| `events-handled` | An event between modules was not handled within a day and is no longer retried. What it was about did not happen: a workout not paid, an account not erased somewhere | Read the listener's error in GlitchTip or in Loki (`jobName="failed-events"`, or the listener's class). Fix the cause, then hand the event in again: set its `publication_date` to now in `event_publication`, and `FailedEventsJob` retries it within a minute |
| `ledger-adds-up` | A player's kept XP total differs from the sum of their ledger rows. This should be impossible: both change in one transaction | Do not edit the total. Find what wrote to `player_progress` or `skill_progress` outside `Ledger`. The ledger is the truth; the total is corrected to it by hand once the cause is known |
| `workouts-assessed` | A finished workout has no assessment after an hour: integrity never heard `WorkoutFinished` | Look for the event in `event_publication` (see `events-handled`). If it is gone, the workout can be deleted by its player and logged again, or the event published again by hand |
| `workouts-settled` | An assessed workout is missing from the ledger, from quests or from records | As above, for `WorkoutAssessed` and the module named in the finding |
| `deleted-workouts-forgotten` | A workout is gone and a module still counts it: `WorkoutDeleted` did not arrive there | As above, for `WorkoutDeleted` |
| `rewards-paid` | A claimed quest or a badge tier has no ledger row, or a withdrawn one was never taken back | As above, for `RewardEarned` or `RewardWithdrawn` and progression |
| `reviews-asked-and-answered` | Something waits for a reviewer and is not in the queue, or a decision did not reach the module that asked | As above, for `ReviewRequested` or `ReviewDecided` |
| `leaderboard-places-rest-on-workouts` | An accepted leaderboard video names a workout records do not know | Should be impossible. The place is not shown (a ranking only lists workouts that count); find how the row went |
| `erased-accounts-forgotten` | A module still has rows of an account that no longer exists: `AccountPurged` did not arrive there. **This is personal data that should be gone** | As above, for `AccountPurged` and the table named. Treat it as urgent |
| `videos-move-on` | A video has waited more than an hour for its check, or is kept hours past its time | Look at the jobs `video-check` and `video-cleanup` on the Operations screen, and at whether the object store answers |
| `push-receipts-asked` | Expo was not asked what became of a push within a day | Look at the job `push-receipts` |
| `weekly-reports-written` | A weekly report has been due for over an hour: it was not written on its Monday, or not again after a session of its week changed | Look at the job `weekly-reports` on the Operations screen, and in GlitchTip for `weekly report could not be written` with the report's player. A report that fails is tried again an hour later |

A check with the status `ERROR` could not run: it took longer than thirty seconds, or a
migration changed a column it reads. Until it runs again nothing watches what it watched.

To see every row a check finds, not only the first five, run its query from
`backend/src/main/java/com/heroweight/operations/checks/DataChecks.java` in `psql`, replacing
`:settled` with `now() - interval '1 hour'`.

## The jobs

Every job writes down how its last run went (`job_run`). The Operations screen lists them.

| Job | How often | Does |
|---|---|---|
| `heartbeat` | 5 minutes | Nothing. While it runs, the scheduler is alive |
| `failed-events` | 1 minute | Hands events whose listener failed to it again, for a day |
| `data-health` | 1 hour | Runs the data health checks |
| `video-check` | 15 seconds | Checks uploaded videos whose check did not run |
| `video-cleanup` | 1 hour | Removes videos whose time is up |
| `push-receipts` | 5 minutes | Asks Expo what became of the pushes it took |
| `weekly-reports` | 1 minute | Writes the weekly reports that are due: on Monday morning, the player's time, for the week before, and again when a session of a week changes. 500 a run at most |
| `coach-clean-up` | 5 minutes | Gives up AI workouts that were lost when the service stopped, and removes the text of those older than 30 days |
| `session-cleanup` | daily, 03:10 UTC | Removes ended sign-in sessions |
| `account-cleanup` | daily, 03:20 UTC | Erases accounts whose grace period is over, and expired email codes |
| `abandoned-workout-cleanup` | daily, 03:40 UTC | Removes workouts that were started and never finished |

Outside the service, as CronJobs in the namespace: `postgres-backup` (02:30 Stockholm time,
nightly) and `restore-drill` (Sunday 04:30).

## The alerts

Rules: `apps/heroweight/monitoring.yaml` in `k3s-config`. Mail: `infra/observability` there. A
group of alerts is mailed a minute after it starts, once a day while it lasts, and when it ends.

| Alert | Severity | Means |
|---|---|---|
| `HeroWeightApiDown` | critical | Prometheus has not reached the API for five minutes. `kubectl -n heroweight get pods`, then the pod's log |
| `PublicEndpointDown` (cluster-wide) | critical | The API does not answer from outside. If the pod is well, it is the tunnel, Traefik or the certificate |
| `HeroWeightEventsAbandoned` | critical | See `events-handled` above |
| `HeroWeightBackupMissing` | critical | No backup succeeded for 26 hours. `kubectl -n heroweight get jobs`, then `kubectl -n heroweight logs job/<name> -c dump` |
| `HeroWeightDataCheckFailing` | warning | A check has found something for two runs in a row. The Operations screen says what |
| `HeroWeightDataCheckBroken`, `HeroWeightDataChecksStale` | warning | A check cannot run, or none has run for three hours |
| `HeroWeightEventsLate` | warning | Events have waited over an hour and are still retried: a listener keeps failing. GlitchTip has the exception |
| `HeroWeightJobOverdue`, `HeroWeightJobFailing` | warning | A job has not succeeded in twice its interval, or failed three times in a row |
| `HeroWeightServerErrors`, `HeroWeightErrorsLogged` | warning | Requests end in 5xx, or a line was logged at ERROR. GlitchTip has each one |
| `HeroWeightSlow` | warning | 95% of requests take over a second for fifteen minutes |
| `HeroWeightDatabaseConnectionsWaiting`, `HeroWeightHeapNearlyFull` | warning | The connection pool or the memory limit is the bottleneck |
| `HeroWeightReviewsWaiting` | warning | Something has waited in the review queue for three days |
| `HeroWeightRestoreDrillMissing` | warning | No backup was proven to restore for eight days. `kubectl -n heroweight logs job/<name>` of the last `restore-drill` |
| `HeroWeightDatabaseLarge` | warning | The database passed 14 GB of a 20 GiB volume that cannot be resized: time to move it |

Alertmanager, Prometheus and Grafana run on the node they watch. When the node or its
connection is down, nothing is sent.

## The AI that builds workouts

The backend asks Claude with the key in `ANTHROPIC_API_KEY`
([decision 48](decisions/0048-the-ai-proposes-a-workout-and-is-told-little.md)). To switch it on: make a
key in the Claude Console in a workspace of its own, set a spend limit on that workspace, and add the key
to `apps/heroweight/secrets.sops.yaml`. To switch it off, empty it: the app stops offering it, and
nothing else notices.

What it costs is in the metrics `heroweight_coach_drafts_total` (by `outcome`: `ready`, `declined`,
`no_answer`) and `heroweight_coach_tokens_total` (by `direction`), and per draft in the table
`coach_draft`. These lines are logged at ERROR, so each one is a mail:

| Line | Means |
|---|---|
| `workout not built`, with a status of 400 to 499 | Claude refuses us, not this player: the key, the spend limit or the request. Nobody gets a workout until it is fixed |
| `workout not built`, the answer did not fit | `heroweight.coach.claude.max-tokens` is too low for the model and the effort |
| `the daily ceiling for workouts built with AI is reached` | Everybody is told to come back tomorrow. Look in `coach_draft` at who asked: growth, or somebody playing. `COACH_DAILY_CEILING` raises it |

## Backup and restore

**What is backed up.** The whole `heroweight` database, every night, as
`/backups/heroweight-<UTC time>.dump` on the volume `heroweight-backups`, with a `.manifest` next
to it that lists what the dump holds. Fourteen days are kept, and never fewer than three dumps.
Videos are not in it: they are in the object store.

**The backup is on the node's own disk** until a bucket is configured. To add one: create a
private R2 bucket and an API token that can read and write it, then on the server

```
sops apps/heroweight/secrets.sops.yaml
```

and add `BACKUP_S3_ENDPOINT` (`https://<account id>.r2.cloudflarestorage.com`, or
`https://<account id>.eu.r2.cloudflarestorage.com` for a bucket in the EU jurisdiction),
`BACKUP_S3_BUCKET`, `BACKUP_S3_ACCESS_KEY` and `BACKUP_S3_SECRET_KEY`. Commit and push. The next
backup copies every dump it has to `heroweight/` in the bucket and keeps thirty days there. Its
log says so; until then it says `No copy off the node`.

**What the buckets may hold.** R2 is free up to 10 GB and has no limit of its own. The backend refuses
new videos at 8 GB (`MEDIA_MAX_STORED`, [decision 42](decisions/0042-the-videos-have-a-limit-of-their-own.md));
the log then says `a video was refused because the store is full`. The backups are not counted in it.

**A backup now:**

```
kubectl -n heroweight create job --from=cronjob/postgres-backup backup-$(date +%s)
```

**The restore drill** runs every Sunday and can be run at any time:

```
kubectl -n heroweight create job --from=cronjob/restore-drill drill-$(date +%s)
kubectl -n heroweight logs -f job/drill-<the number>
```

It starts an empty PostgreSQL inside its own pod, restores the newest dump, and compares what
it holds with the manifest. It touches nothing else. `Restore drill passed.` is its last line.

**Restoring production for real.** Decide first which dump (`kubectl -n heroweight exec` into a
pod that mounts the volume, or read the backup jobs' logs). Then, on the server:

```
# 1. Stop the API, so that nothing writes.
kubectl -n heroweight scale deployment/heroweight-api --replicas=0

# 2. Keep what is there now, whatever state it is in.
kubectl -n heroweight create job --from=cronjob/postgres-backup before-restore-$(date +%s)

# 3. Restore into a fresh database, from a pod that has the volume.
kubectl -n heroweight run restore --rm -it --restart=Never --image=postgres:18-alpine \
  --overrides='{"spec":{"containers":[{"name":"restore","image":"postgres:18-alpine","stdin":true,"tty":true,
    "command":["sh"],"env":[{"name":"PGPASSWORD","valueFrom":{"secretKeyRef":{"name":"heroweight-secrets","key":"POSTGRES_PASSWORD"}}}],
    "volumeMounts":[{"name":"b","mountPath":"/backups"}]}],
    "volumes":[{"name":"b","persistentVolumeClaim":{"claimName":"heroweight-backups"}}]}}'
#    and in that shell:
psql -h postgres -U heroweight -d postgres -c 'DROP DATABASE heroweight' -c 'CREATE DATABASE heroweight'
pg_restore -h postgres -U heroweight -d heroweight --no-owner --exit-on-error /backups/heroweight-<time>.dump
cat /backups/heroweight-<time>.manifest                       # what the dump held ...
psql -h postgres -U heroweight -d heroweight -Atc 'select count(*) from app_user' -c 'select count(*) from workout'   # ... and what is there now

# 4. Start the API. Flyway finds the schema at the version the dump had and migrates from there.
kubectl -n heroweight scale deployment/heroweight-api --replicas=1
```

Everything written between the dump and the restore is lost, and the phones do not know: a
workout that was synced in that time is on its phone as synced. Tell the players, or accept it.

**An account that was erased after the dump is back after the restore,** and has to go again
([decision 37](decisions/0037-a-players-copy-of-their-data-and-how-erasure-stands.md)). One whose
thirty days had begun before the dump carries its date in the row, and the nightly
`account-cleanup` erases it again by itself. One an admin erased at once does not: find those in
Loki, `{namespace="heroweight"} | json | message="account deletion started by an admin"`, and
start each again from the player's page. Loki keeps seven days. For a dump older than that, go
by the emails in which people asked.

**What the drills showed.**

| When | Database | Dump | Restore | Result |
|---|---|---|---|---|
| 2026-11-30, the first, by hand | 10 MB, 1 account, test data | 100 kB, under a second | under a second | passed: the restored database held what the manifest listed |

The numbers say little while production is nearly empty. Read them again from the job's log
once there is data: the restore time is how long production would be down.

## People and their data

What the privacy policy promises, and what to do when somebody writes in
(`heroweight@jameseriksson.com`, or wherever `LEGAL_CONTACT_EMAIL` points). The law gives a month
to answer; none of these takes more than minutes.

| Somebody asks | Do |
|---|---|
| For a copy of their data | Point them to Profile, Settings, Your data, `Download your data`. A banned account can do it too. For somebody who cannot sign in: reset the password with them first; do not mail a file to an address that is not the account's |
| To delete their account, and cannot use the app | Check the mail comes from the account's address. Find them under Profile, Settings, Admin, Players, and `Delete in 30 days`: they get the same email with the date as if they had done it themselves |
| To have it erased at once | The same, with `Erase now`. It is gone after that night's `account-cleanup` (03:20 UTC) |
| To correct something | Names are theirs to change in the app. A finished workout cannot be changed, only deleted, by them |
| To stop a use they object to | Body weight: Profile, Settings, Your data, `Remove`. Pushes: Privacy and notifications. Anything else is a question to answer in writing |

**An account of somebody under 16** is erased at once, whoever reports it: the player's page,
`Erase now`. No sanction, no appeal: it is not a ban.

**A report of a post, a comment or a player** is promised an answer within 24 hours
([decision 36](decisions/0036-what-players-post-is-filtered-reported-and-answered-within-a-day.md)).
The Operations screen shows a line of its own while one waits, and `HeroWeightReportWaiting`
fires when one has waited twelve hours (on `heroweight_reports_oldest_open_timestamp_seconds`),
which leaves the other twelve to answer it. Whoever reported it is told the answer by the app,
so deciding the review is all there is to do. `HeroWeightReviewsWaiting` is the slower alert for
everything else in the queue, after three days.

**A word that should not be postable** goes into
`backend/src/main/resources/wording/refused.txt` and takes effect with the next deploy. It does
nothing about what was written before: remove that through a report or from the player's page.

**Changing the terms or the policy.** Edit the page under
`backend/src/main/resources/legal/` and set its version in `platform.LegalDocuments` to the day.
A new `TERMS_VERSION` makes the app ask every player to agree again the next time they open it,
so only change it for something they should be asked about. `LegalPagesTests` fails when a
number on a page and its setting no longer agree.

## Crash reports

GlitchTip takes the reports of the backend (`SENTRY_DSN` on the API's deployment) and of the
app (`EXPO_PUBLIC_SENTRY_DSN`, which `mobile/eas.json` gives to `preview` and `production` builds and to
updates over the air). The organization `heroweight` and the two
projects were made from GlitchTip's Django shell, since nobody can sign up:

```
kubectl -n glitchtip exec -i deploy/glitchtip -- ./manage.py shell   # Organization, Project, ProjectKey
```

- `heroweight-api`: `https://cfb808e79e0147f899b25754e49cd659@glitchtip.jameseriksson.com/1`
- `heroweight-app`: `https://e2697f95ec844852bd11498bc79ddc06@glitchtip.jameseriksson.com/2`

An address like these is not a secret: every build of the app carries its own. The API's
deployment uses the first with GlitchTip's address inside the cluster
(`glitchtip.glitchtip.svc.cluster.local`), so its reports do not leave and come back in.

**A login**, to read the reports in the browser. It asks for an email address and a password,
and then joins every such login to the organization:

```
kubectl -n glitchtip exec -it deploy/glitchtip -- ./manage.py createsuperuser
kubectl -n glitchtip exec -i deploy/glitchtip -- ./manage.py shell -c "
from apps.organizations_ext.constants import OrganizationUserRole
from apps.organizations_ext.models import Organization
from apps.users.models import User
org = Organization.objects.get(slug='heroweight')
for user in User.objects.filter(is_superuser=True):
    org.users.filter(pk=user.pk).exists() or org.add_user(user, role=OrganizationUserRole.OWNER)
"
```

**Trying it.** In a development build of the app, Profile, Settings, Development, `Crash trial` fails on
purpose in two ways. With `EXPO_PUBLIC_SENTRY_DSN` set, both show up in `heroweight-app` within
seconds, tagged with the reference the crash screen showed.

**What a report holds:** the error and its stack, the build, the platform and device model, the
account's id, and the ids that find the matching log lines. No name, no email address, no IP
address, no request body. GlitchTip keeps it for 90 days.

## The landing page

`https://heroweight.jameseriksson.com` is the image `heroweight-site` (`site/` in this repository),
defined in `apps/heroweight/site.yaml` in `k3s-config`. It has no data, no secrets and no link to the
API: when one of the two is down, the other is not affected. The uptime probe named `heroweight`
watches it and raises `PublicEndpointDown`. It writes no access log, by intention
([decision 44](decisions/0044-the-landing-page-is-static-and-keeps-nothing.md)). Going back to the page before is putting its previous image tag back in
`k3s-config`.

## The load check

`backend/load/training-day.js` plays made-up players with [k6](https://k6.io): each signs up,
opens the app, logs a workout of nine sets the way the app sends it (the whole workout after
every set), waits for the XP, and looks at quests, records, the feed and a leaderboard. One
round is about thirty requests in fourteen seconds.

**Never against production.** It signs up accounts by reading the codes from Mailpit, so it
needs a backend whose mail goes there. Against the built image, with production's memory limit:

```
docker build -t heroweight-api:load backend
docker exec heroweight-postgres-1 psql -U heroweight -d postgres -c "create database heroweight_load"
docker run -d --name hw-load-api --memory=768m --cpus=2 -p 8080:8080 \
  --add-host=host.docker.internal:host-gateway -e SPRING_PROFILES_ACTIVE=local -e APP_ENV=local \
  -e DATABASE_URL=jdbc:postgresql://host.docker.internal:5433/heroweight_load \
  -e MEDIA_S3_ENDPOINT=http://host.docker.internal:9090 -e SPRING_MAIL_HOST=host.docker.internal \
  heroweight-api:load
docker run --rm -i --add-host=host.docker.internal:host-gateway -e PLAYERS=50 -e HOLD=3m \
  grafana/k6 run - < backend/load/training-day.js
```

Afterwards remove the container, the image and the database, and empty Mailpit.

**What it showed** (2026-11-30, on a developer machine: the API in a container with two
processors and 768 MB, PostgreSQL and k6 next to it on the same machine).

| Players at once | Requests a second | 95% of reads within | 95% of writes within | Failed | XP shown after finishing |
|---|---|---|---|---|---|
| 50 | 85 | 19 ms | 29 ms | none of 23,120 | 0.5 s, the first time the script asks |
| 300, after a warm-up | 331 | 549 ms | 581 ms | 3 of 75,511 | 0.7 s for half, 1.7 s for 95% |

Fifty players logging at the same moment is what several thousand players a day look like, and
the service has a wide margin there: memory at 475 of 768 MB, no errors, nothing waiting, a
request holding a database connection for about fifteen milliseconds.

Three hundred at once is where it bends, at about 330 requests a second. Nothing breaks: the
backend logged no error, and the few failed requests were the load generator's own connections
timing out. What gives is time. A request then waits 157 ms on average for one of the ten
database connections, while the processor is at 80%.

**What was tried and left.** Twenty connections instead of ten, same run: 360 requests a second
and half the requests twice as fast, but the slowest 5% a little slower, every connection held
twice as long, and 110 MB more memory (710 of 768 MB). The pool is the first queue, not the
limit; the two processors and PostgreSQL next to them are. So the pool stays at ten
(`DATABASE_POOL_SIZE` changes it), and more capacity means more processor for the API.

**What to take from it for production.**

- A JVM that has just started is much slower under this load than one that has run for a few
  minutes (1.4 s for 95% of requests, against 0.55 s), and uses all of its memory: a run against
  a fresh container sat at 767 of 768 MB. Nothing was killed, but there is no room. The
  deployment's memory limit is raised to 1 GiB for that reason: with 1 GiB the same 300 players
  got 369 requests a second, 95% within about half a second, none failed, at 604 MB.
- The numbers are from a laptop where the database and the load generator share the processors
  with the API. They say where the service bends and what bends first, not what the node does.
- The script's own limits show first at 300 players: sign-up codes arrive late in Mailpit, and
  Docker's network drops a few connections.
- The health checks were run on the database such a run leaves behind (thousands of workouts
  that went through the whole chain), with no hour of grace: 350 accounts, 3,182 workouts and
  9,916 ledger rows, every check clean, all eleven in 0.3 seconds, and no event left in the
  outbox.

## Adding to this

- **A check:** add a `DataCheck` to `DataChecks`, with a test in `OperationsApiTests` that breaks
  the data the way the check should notice and puts it right again. Its name is in alerts and
  dashboards from then on: never reuse one.
- **A job:** run its body through `JobRunner.run(name, how often, body)`. It shows on the
  Operations screen and in the alerts after its first run.
- **A table that keeps rows about an account:** add it to `ACCOUNT_COLUMNS` in `DataChecks`,
  and to `operations.export.ExportPlan`: as a part of the export, or with the reason it is not.
  A test fails until it is in both. If it is a new kind of data, the privacy policy has a table
  to add it to.
- **An alert:** a rule in `apps/heroweight/monitoring.yaml`, and a row in the table above.
