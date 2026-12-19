# 42. The videos have a limit of their own

Cloudflare R2 is free up to 10 GB a month and has no limit that can be set: a bucket takes whatever
is sent to it, and a budget alert only writes an email. HeroWeight has no income yet, so the bill must
not grow by itself.

**Decision.** The backend keeps the sum. An upload is refused (`video_storage_full`) when the videos
of all players together would pass `heroweight.media.max-stored`, 8 GB unless `MEDIA_MAX_STORED` says
otherwise.

- **An upload counts from its start,** with the size it was announced with, and starts take turns. So
  several uploads at once cannot pass the limit together.
- **An upload that has started may finish.** Its room was taken when it started.
- **Room comes back by itself:** a given-up upload and an unused video after a day, a rejected one
  after thirty. Approved videos stay, because a place on a leaderboard rests on them.
- **8 and not 10,** because the backups are in the same free 10 GB, and so are the still pictures of
  the videos, which are not counted.

**Why not the others.** A rule in R2 that deletes old files would take away accepted evidence. Asking
R2 how full it is costs a listing for every upload and does not know of those on their way.

**What it does not do.** The backups are not counted: thirty dumps are kept there, so they need
watching once a dump is more than about 40 MB. An address for a part does not say how large that part
may be, so somebody with a changed app could send more than was announced; such an upload is never
accepted, and is removed within about a day.

**Consequence.** When it is full, nobody can hand in a video until something goes or the limit is
raised. Each refusal is a warning in the log with the bytes in use, and not an alert.
