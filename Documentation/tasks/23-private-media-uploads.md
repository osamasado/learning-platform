# Task 23: Private media uploads with short-lived signed URLs (Phase 4, issue #51)

## What was done

### Database (`V12__create_media_assets.sql`)
- `media_assets`: uploader, original filename, content type, size, random `storage_key` (unique).
  Only metadata is in PostgreSQL; bytes live in storage (CLAUDE.md database rules). The uploader FK
  is `RESTRICT`.
- `lesson_contents.media_asset_id` (nullable FK, `RESTRICT`) and an updated payload check:
  text needs a body, link needs a URL, video/audio/document need a URL **or** an uploaded asset.

### Storage
- `MediaStorage` interface (`put` / `load` / `delete`) and `LocalFileSystemMediaStorage`, which files
  bytes under `app.media.local-root` using only server-generated UUID keys. Keys are pattern-checked
  and the resolved path must stay inside the root; writes go to a temp file and are moved into place.
- **TODO (production):** local filesystem is for development and single-node setups. A production
  deployment needs an object-storage implementation of `MediaStorage` with externally managed
  credentials; none is invented here.

### Upload
- `POST /api/v1/teacher/media` and `POST /api/v1/admin/media` (multipart field `file`), returning the
  asset metadata. Files attach to lesson content in a second step
  (`mediaAssetId` on `POST .../lessons/{id}/content`).
- An upload is accepted only if all of these hold (`MediaTypeRules`): the extension is on the
  allow-list (`pdf png jpg jpeg mp3 wav ogg mp4`), the declared content type matches that extension,
  and the first bytes match the format (so a renamed HTML or executable is rejected). Limits:
  `app.media.max-file-size-bytes` (default 50 MB, 413 when exceeded; also capped at container level),
  non-empty, and `app.media.upload-rate-limit-per-minute` per user (default 10, 429).
- Original filenames are sanitized (last path segment, no control characters, 200 characters) and are
  only metadata: they never form a path.
- Teachers may attach only their own uploads; admins any. Content type must fit the file (video needs
  `video/*`, audio `audio/*`, document PDF or image); text and link content cannot use an upload and a
  content item uses a URL or an upload, not both.

### Signed URLs and authorization
- `POST /api/v1/media/{assetId}/signed-url` (authenticated) returns a relative URL
  `/media/{id}/content?expires=...&signature=...` valid for `app.media.signed-url-ttl-seconds`
  (default 300). Access rules (`MediaAccessService`):
  - admin: any asset;
  - teacher: assets they uploaded, or used in lessons of a course they are assigned to;
  - student: assets used by an **unlocked** lesson (same availability rules as #48) of a course
    they are actively enrolled in. Locked lessons, unpaid or cancelled enrollments, and strangers get 403.
- `GET /api/v1/media/{assetId}/content` is the one public route (GET only, exact shape): the
  HMAC-SHA256 signature over `assetId:expires` and the expiry are the credential, so media elements
  that cannot send the session cookie still work. Bad, tampered, expired, or foreign signatures give
  403. Responses carry `Content-Disposition: attachment`, the stored content type,
  `Cache-Control: private, no-store`, and Spring Security's `nosniff`; HTTP range requests work.
- `app.media.signing-secret` (>= 32 characters) comes from the environment (`APP_MEDIA_SIGNING_SECRET`).
  When blank (dev and tests) a random per-process key is used and a warning is logged; the `prod`
  profile has no default and refuses to start without it. `APP_MEDIA_LOCAL_ROOT` is likewise required
  in `prod`. `backend/data/` is gitignored.

## Verification
- `./mvnw test`: 146/146 pass (10 new): upload, attach, sign, and download round trip without a
  session; tampered, expired, foreign, and extended-expiry signatures rejected; extension, declared
  type, magic bytes, empty, and oversize validation; per-user rate limit; students/anonymous cannot
  upload; the full access matrix (owner, colleague, admin, enrolled student allowed; unassigned
  teacher, pending-payment student, stranger, anonymous denied; locked lesson denied; unknown asset
  404); attach restrictions; storage path-traversal rejection and filename sanitizing.
- Frontend not touched. No manual browser run (no UI exists for uploads yet).

## Known limitations
- Local-filesystem storage only (see the production TODO above); no virus scanning, no image/video
  transcoding, no per-file quotas.
- Deleting lesson content does not delete the asset or its bytes, so unattached uploads accumulate;
  a cleanup job is needed later.
- Rate limiting is in-memory and per instance, like the login limiter.
- A signed URL works for anyone who has it until it expires (by design); the short TTL limits sharing.
- There is no endpoint to list or delete assets, and no frontend upload or player UI yet.
- Signed URLs signed with the random dev key stop working after a restart.

## Recommended next task
#52 Zoom adapter, or a small frontend slice so teachers can upload and attach files.
