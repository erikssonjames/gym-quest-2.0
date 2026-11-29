-- Media: the videos players upload. The files are in the object store (Cloudflare R2); a row says
-- whose a file is and where it stands.
--
-- user_id carries no foreign key: app_user belongs to the identity module. Media removes a user's
-- videos, files and rows, when it hears that the account was purged.

CREATE TABLE video (
    -- Chosen by the phone (UUIDv7), so asking to upload it again continues the same upload.
    id                UUID        PRIMARY KEY,
    user_id           UUID        NOT NULL,
    -- UPLOADING: parts are arriving. UPLOADED: whole, waiting for its check. CHECKING: being
    -- checked. READY: a video that can be played. FAILED: the check refused it.
    -- APPROVED, REJECTED: what a reviewer decided about what it shows.
    status            TEXT        NOT NULL,
    -- CAMERA or LIBRARY: where the phone says it got the video from.
    source            TEXT        NOT NULL,
    content_type      TEXT        NOT NULL,
    size_bytes        BIGINT      NOT NULL,
    -- The upload is in parts of this size; the last part is what is left.
    part_size         BIGINT      NOT NULL,
    -- The store's id for the upload in parts. NULL once the parts were joined.
    upload_id         TEXT,
    -- What the check read from the file.
    duration_ms       INTEGER,
    width             INTEGER,
    height            INTEGER,
    recorded_at       TIMESTAMPTZ,
    has_poster        BOOLEAN     NOT NULL DEFAULT FALSE,
    -- NOT_A_VIDEO, TOO_LONG or CHECK_FAILED, when status is FAILED.
    failure           TEXT,
    check_attempts    INTEGER     NOT NULL DEFAULT 0,
    check_started_at  TIMESTAMPTZ,
    -- The review it was handed in for, if any: the kind and subject of the review in moderation.
    review_kind       TEXT,
    review_subject_id UUID,
    created_at        TIMESTAMPTZ NOT NULL,
    uploaded_at       TIMESTAMPTZ,
    checked_at        TIMESTAMPTZ,
    decided_at        TIMESTAMPTZ,
    -- When row and file are removed. Set for an upload that may be given up, for a video nothing
    -- was made of, and for a rejected one. NULL keeps it: while it is checked, while a reviewer
    -- has it, and once it is approved.
    delete_after      TIMESTAMPTZ
);

CREATE INDEX video_user_id_idx ON video (user_id, created_at);
CREATE INDEX video_to_check_idx ON video (uploaded_at) WHERE status IN ('UPLOADED', 'CHECKING');
CREATE INDEX video_delete_after_idx ON video (delete_after) WHERE delete_after IS NOT NULL;
CREATE UNIQUE INDEX video_review_key ON video (review_kind, review_subject_id) WHERE review_subject_id IS NOT NULL;
