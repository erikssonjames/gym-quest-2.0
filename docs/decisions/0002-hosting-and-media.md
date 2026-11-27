# 2. API and database on the home k3s cluster, media on Cloudflare R2

**Decision.** Spring Boot and PostgreSQL run on the home k3s cluster, deployed through the Flux GitOps
repo (`erikssonjames/k3s-config`). Images and videos live in a private Cloudflare R2 bucket. The app
uploads to R2 directly with presigned URLs and reads through short-lived signed URLs.

**Why.** The cluster already exists and costs nothing extra. Video does not fit it: requests through the
Cloudflare tunnel are capped at 100 MB on the free plan, and the home disk and uplink would carry every
upload and playback. R2 speaks the S3 API, has no egress fees, and keeps large files off the tunnel.

**Consequence.** Locally, an S3-compatible stand-in replaces R2; it is chosen when section 6 starts. The old GymQuest deployment (`apps/gym-quest`) is left
alone; this app gets its own name and namespace.
