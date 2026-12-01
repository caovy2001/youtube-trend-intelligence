# Creator-Uploaded Media Ingestion MVP

## Goal

Allow a creator to upload original video clips, screen recordings, and audio assets to an asset-plan item so the production timeline can use creator-owned footage alongside approved generated images and licensed stock B-roll.

This is an ingestion and review increment. It does not introduce a browser editor, multi-track timeline, transcoding pipeline, or automatic publishing.

## Supported upload categories

- `VIDEO_CLIP`: creator-recorded video footage used as a visual timeline clip.
- `SCREEN_RECORDING`: creator screen captures used as a visual timeline clip.
- `AUDIO`: creator-supplied narration, voiceover, or audio bed. The initial renderer may use one approved voiceover track; multi-track mixing remains out of scope.

Uploads are attached to exactly one asset-plan ID and item sequence. The API must reject unknown plans, invalid sequences, and categories that do not match the selected item.

## API proposal

- `POST /api/asset-plans/{planId}/items/{sequence}/uploads` — multipart upload with an explicit `category`.
- `GET /api/asset-plans/{planId}/items/{sequence}/uploads` — list upload metadata and review state.
- `GET /api/creator-media/{mediaId}` — retrieve metadata.
- `GET /api/creator-media/{mediaId}/content` — stream the stored file.
- `POST /api/creator-media/{mediaId}/review` — approve or reject once.
- `POST /api/asset-plans/{planId}/voiceover/{mediaId}/select` — explicitly select an approved audio upload.
- `GET /api/video-projects/{projectId}/voiceover-selections` — retrieve the immutable selection audit history.

The upload response must not expose absolute filesystem paths.

## Validation and storage

- Require a non-empty file and enforce configurable per-file byte limits.
- Validate category, extension, declared MIME type, and file signature; do not trust the browser-provided content type alone.
- Accept common MP4 video, WebM video, and MP3/WAV/M4A/AAC audio formats only when the detected media type agrees with the category.
- Reject path traversal, executable content, malformed files, and unsupported formats.
- Store files under a dedicated configurable creator-media directory using generated opaque filenames; never use the supplied filename as a storage path.
- Persist plan ID, item sequence, category, original display filename, detected content type, byte size, SHA-256 checksum, storage key, duration/dimensions when safely probeable, upload timestamp, and review state.
- Make duplicate retries safe: an idempotency key or checksum-based duplicate policy must prevent accidental duplicate records while still allowing an intentional replacement upload.
- Never fetch arbitrary remote URLs as part of this feature.

## Human review and production gates

- New uploads start as `PENDING`.
- A creator must explicitly approve or reject each upload; decisions are immutable.
- The renderer may consume only `APPROVED` creator media.
- `VIDEO_CLIP` and `SCREEN_RECORDING` can satisfy visual asset items. They must be normalized to the plan's aspect ratio and planned duration by the existing FFmpeg renderer.
- `AUDIO` can be selected as the voiceover source only after approval. The initial MVP supports one active voiceover per asset plan; selecting a replacement must be explicit and auditable.
- Existing generated-image and Pexels B-roll approval/download gates remain unchanged.
- Rendering must fail clearly when a required visual item has no approved, available source.

## Security and operational requirements

- Enforce a configurable upload size limit (initial default: 250 MiB for video and 50 MiB for audio).
- Do not trust filename, extension, or request MIME type without content inspection.
- Use bounded streaming writes; do not load large uploads fully into memory.
- Ensure normalized storage paths remain inside the configured root.
- Clean up partial files when validation or persistence fails.
- Keep creator-uploaded media separate from generated-media, stock-media, and rendered-output directories.
- Document persistent-volume requirements and backup/retention considerations.

## Tests and acceptance criteria

- Integration tests cover successful upload/list/content retrieval for each supported category.
- Reject empty files, oversized files, mismatched category/MIME/signature, unsupported formats, invalid plan/item references, and path traversal attempts.
- Verify metadata, checksum, size, and review status are persisted.
- Verify review decisions cannot be changed after approval/rejection.
- Verify pending/rejected uploads cannot be rendered and approved uploads can be rendered through a mocked FFmpeg renderer.
- Verify duplicate upload retries follow the documented idempotency policy.
- Verify partial files are removed after failed uploads.
- Full Java 26 / Gradle test-package and PostgreSQL-backed API smoke workflow must pass before merge.

## Explicitly out of scope

- Multi-track audio mixing, music licensing/catalog discovery, captions/subtitles, transitions, timeline editing UI, proxy generation, cloud object storage, virus-scanning service integration, and automatic public publishing.


## Implementation status

Implemented through the Creator Media Upload and FFmpeg integration increments:
- Multipart upload, metadata listing/detail, content streaming, immutable review and SHA-256 idempotent retries.
- Signature/MIME/extension/category checks and configurable file-size limits.
- Approved VIDEO_CLIP and SCREEN_RECORDING items are rendered by FFmpeg.
- Approved AUDIO uploads require explicit voiceover selection; each selection/replacement is persisted and exposed through an audit endpoint.
- Generated images and licensed stock B-roll retain their existing approval/download gates.

Known follow-up hardening: media duration/dimension probing, antivirus scanning integration, ownership authorization, retention/backup automation, and cloud object storage remain outside this MVP.
