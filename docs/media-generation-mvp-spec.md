# Media Generation — MVP Specification

**Status:** Implemented in the MVP  
**Depends on:** Script Generation and Asset Planning.

## Goal

Generate selected still-image assets from an approved asset plan using the OpenAI Images API. Asset planning remains a low-cost planning step; generation is always an explicit user action so API usage and image costs are predictable.

The first increment generates image files only. It does not generate video, source stock footage, edit a timeline, or publish content.

## Scope

Supported asset categories:
- STILL_IMAGE
- DIAGRAM
- TEXT_OVERLAY only when the generated image is a background/visual plate; final typography should normally be rendered by the video editor to avoid misspelled text.

Not generated in this MVP:
- B_ROLL and SCREEN_RECORDING (creator-recorded or licensed stock later)
- AUDIO
- Fully assembled video or thumbnails (separate stages)

## Workflow

1. User creates/retrieves an Asset Plan.
2. User explicitly requests generation for one selected asset item by plan ID and sequence.
3. The service validates the plan and item category, then sends its production prompt to OpenAI Images API.
4. The returned image is decoded and stored in configured persistent storage.
5. The service stores generated-media metadata and returns a stable media ID and retrieval URL.
6. User can list generated media for a plan and retrieve a generated image.
7. Regeneration creates a new media record/file; it never overwrites an earlier result.

Creating an asset plan must never call the Images API.

## Provider and configuration

- OpenAI Images API is the only provider in this MVP; no fallback provider or template generation.
- Require `OPENAI_API_KEY`; missing configuration or provider errors must return a clear error.
- Configure model, image quality, output format, and storage directory through environment-backed application properties.
- Use the aspect ratio from the asset plan: landscape for LONG_FORM (16:9) and portrait for SHORTS (9:16), using supported image dimensions.
- Record provider, model, requested quality/size/format, and generation timestamp.
- Keep API key server-side; never return or log it.
- Do not invoke real OpenAI API calls in CI. Mock the provider at the application boundary.

## Storage and retrieval

- Store binary files outside the database in a configurable persistent directory.
- Persist metadata in the database: UUID, plan ID, item sequence, source prompt, file name or relative storage key, MIME type, byte size, provider/model, generation status, and timestamp.
- Never store absolute host paths in API responses.
- Retrieval must resolve only generated-media records and reject path traversal.
- Document that production deployment must mount persistent storage; container-local ephemeral storage is not durable.
- Failed generations must not leave a successful metadata record or partial file.

## Safety, rights, and quality

- Use only the selected asset prompt and its script-derived context.
- Do not request copyrighted characters, logos, exact living-artist styles, or deceptive depictions of real events.
- Do not create fake evidence, fake screenshots, or visualizations that imply unverified data is real.
- Preserve factual verification notes from the asset plan in the generated-media metadata/response.
- Generated images are drafts requiring human review; no automatic approval or publication.
- Do not generate an image for B-roll or screen-recording items.

## Proposed API

- `POST /api/asset-plans/{assetPlanId}/items/{sequence}/generations` — generate a new image for one eligible item.
- `GET /api/asset-plans/{assetPlanId}/generations` — list generated images newest first.
- `GET /api/generated-media/{mediaId}` — retrieve metadata.
- `GET /api/generated-media/{mediaId}/content` — retrieve image bytes.

The POST operation is intentionally explicit and may incur provider charges. Repeated requests create new versions rather than overwriting existing files.

## Acceptance criteria

1. Asset plan creation does not call OpenAI Images API.
2. Only STILL_IMAGE, DIAGRAM, and eligible TEXT_OVERLAY items can be generated.
3. B_ROLL, SCREEN_RECORDING, and AUDIO items are rejected with a clear 4xx response.
4. Missing API key and provider failures are surfaced; there is no fallback.
5. LONG_FORM requests use landscape output and SHORTS use portrait output.
6. Image bytes are stored outside the database and metadata is persisted.
7. Content retrieval returns the correct MIME type and bytes without exposing host paths.
8. Regeneration creates a new record and preserves prior results.
9. Failed generations leave no partial file or successful metadata record.
10. Integration tests mock the OpenAI Images provider and cover validation, persistence, retrieval, versioning, and failure cleanup.
11. No API starts video production or publishes content.

## Implementation notes

- Implemented OpenAI Images API provider using the configured image model (default: `gpt-image-2.5-flare`).
- Implemented explicit per-item generation, metadata persistence, local persistent-directory storage, content retrieval, and immutable regeneration versions.
- Configure `OPENAI_API_KEY`, `OPENAI_IMAGE_MODEL`, `OPENAI_IMAGE_QUALITY`, and `GENERATED_MEDIA_DIRECTORY`.
- API: `POST /api/asset-plans/{assetPlanId}/items/{sequence}/generations`, `GET /api/asset-plans/{assetPlanId}/generations`, `GET /api/generated-media/{mediaId}`, and `GET /api/generated-media/{mediaId}/content`.

## Follow-up work

- Licensed stock-video search/download for B_ROLL.
- Creator upload and screen-recording ingestion.
- Human approval/rejection of generated media. **Implemented:** `POST /api/generated-media/{mediaId}/review`; each draft can be reviewed once as APPROVED or REJECTED, with an optional note.
- Thumbnail generation and video assembly.
- Cloud object storage (for example, S3-compatible storage) when deployment requires multiple instances.
