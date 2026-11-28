# 23. A video goes to the object store in parts, is checked, and is kept only while it is evidence

[Decision 2](0002-hosting-and-media.md) put media in Cloudflare R2 and left three questions for
section 6: how long a rejected video is kept, where a video may come from, and what stands in for
R2 on a developer machine.

**Decision.**

- **A video is asked for where it is evidence, and nowhere else.** That is global records
  (section 8) and quests and badges that need verification (section 7). It is not something a
  player adds to a set or a workout as a matter of course. So this section builds the pipeline and
  the reviewer's side, and no screen where a player uploads one. The module that asks for a video
  names it in its `ReviewRequested` ([decision 21](0021-one-review-queue-that-other-modules-ask.md)).
- **Recorded or picked, through the system's own screens** (`expo-image-picker`). The phone says
  which it was (`CAMERA` or `LIBRARY`), and the check reads the date the file carries. A reviewer
  is shown both, as what they are: the phone's word.
- **The upload is S3 multipart, with the backend doing the bookkeeping.**

  ```
  PUT  /api/v1/media/videos/{id}             → the parts still missing, each with an address
  PUT  <address>  (the phone, straight to R2, one part at a time)
  POST /api/v1/media/videos/{id}/completion  → the backend lists the parts and joins them
  GET  /api/v1/media/videos/{id}             → status, and an address to play it from
  ```

  The phone names the video (UUIDv7). Asking to upload it again lists what is missing, so an
  interrupted upload goes on from the last part that arrived. Parts are 8 MB. The phone never
  handles an ETag: the backend asks the store which parts it has.
- **Every video is checked before anybody is asked to watch it.** The backend copies the file out
  of the store, runs `ffprobe` on it, and takes one frame with `ffmpeg` as a poster. Not a video,
  or longer than three minutes, and it is `FAILED` with a sentence for the player. The check runs
  right after the upload and is retried by a job; after three failures of its own the video is
  given up.
- **How long a video is kept** is one column, `delete_after`:

  | State | Kept |
  |---|---|
  | Upload not finished | 24 hours |
  | Checked, and nothing made of it | 24 hours |
  | Handed in for a review | until the decision |
  | Approved | for good |
  | Rejected | 30 days |

  An hourly job removes what is due, file and row. The decision itself stays with the review.
- **Limits**, all in `application.yaml`: 400 MB, three minutes, ten videos a day per player,
  `video/mp4`, `video/quicktime` and `video/webm`.
- **Playback** is a signed address that works for fifteen minutes, given to the owner and to
  admins.
- **Locally and in tests the store is Adobe S3Mock**, in docker compose and through Testcontainers.

**Why.**

*Only where it is evidence.* A video costs the player effort, a reviewer minutes and the bucket
space. Asked for with every workout it would be none of those things well spent, and a queue full
of videos nobody needed is a queue where the ones that matter wait.

*Multipart.* A video of a lift is tens of megabytes, sent from a gym. With one request a dropped
connection at 90% starts over. With parts it costs 8 MB. The backend lists the parts itself
because that keeps the phone's side to "read these bytes, PUT them there", which is the same code
in a browser and on a phone.

*The system picker, both sources.* Most people film a lift with the camera app, or a friend films
it. In-app recording only would turn all of those away. Recording inside the app with a challenge
code against reused videos is still the later, optional step of
[decision 7](0007-trust-model.md); nothing here is in its way.

*Thirty days for a rejected video.* Long enough for a second look or an appeal, and the same
length as the grace period of a deleted account
([decision 11](0011-account-deletion-grace-period.md)).

*S3Mock.* MinIO's community edition was archived in 2026 and its image is gone from Docker Hub;
LocalStack needs an account since March 2026. S3Mock is maintained, has a Testcontainers module,
creates its bucket from an environment variable, and answers browsers from any origin, which the
Expo web build needs to upload from another port.

**Consequence.**

- S3Mock does not check the signature of a signed address. A wrongly signed address works locally
  and fails on R2. A test asserts that part addresses carry no checksum parameter, which is the
  mistake the AWS SDK makes by default since 2.30. The first upload against the real bucket is
  still a thing to watch.
- The service needs `ffprobe` and `ffmpeg`. The container image brings static builds of both. On a
  developer machine they have to be installed, or every check fails and the video is given up
  after three tries. Tests use a scripted inspector; one test runs the real programs where they
  are installed, which CI makes sure of.
- Nothing transcodes. An iPhone's HEVC `.mov` plays in the app and in Safari, and may not in
  another browser. A reviewer on the phone is unaffected.
- Android and browsers cannot be told to compress, so a long 4K clip can be over the limit. The
  backend refuses it with a sentence; the app does not shrink it.
- The upload lives in memory. If the app is closed mid-way, the parts that arrived wait a day for
  the same id and file to come back, which only happens if the feature that asked for the video
  remembers both. That is for sections 7 and 8 to do, like `training/store.ts` does for workouts.
- Production needs an R2 bucket, an API token, and CORS on the bucket that allows `PUT`, `GET` and
  `HEAD` from the web app's origin. Until then the endpoints answer with an error, which no
  player-facing screen runs into.
- The app has a development-only screen, `/video-trial`, that sends a video through all of it.
