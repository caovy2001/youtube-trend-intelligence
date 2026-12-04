# Stock B-roll Discovery — MVP Specification

**Status:** Implemented  
**Provider:** Pixabay Video API  
**Depends on:** Asset Planning.

## Goal

Help a creator find relevant stock-video candidates for B_ROLL items in an asset plan. Search results are suggestions, not automatically approved production assets.

## Provider and API

- Primary provider: Pixabay Video API.
- Endpoint: `GET https://pixabay.com/api/videos/`.
- Authentication: `key=<PIXABAY_API_KEY>` query parameter. Keep the key server-side and never log the complete request URL.
- Search term parameter: `q` (maximum 100 characters).
- Pagination: `page` and `per_page`; the application limits `per_page` to 20.
- Safe search is always enabled.
- Pixabay's documented default rate limit is 100 requests per 60 seconds per API key.
- Cache successful search responses on disk for 24 hours (default `./data/stock-cache`) and keep a process-local memory cache for fast repeated requests. Cache files survive application restarts.
- Do not systematically crawl or mass-download the catalog. Search is user-initiated and downloading is an explicit, reviewed action.
- Show a prominent Pixabay source link/credit whenever search results are displayed.
- Pixabay may return an HTTP 429 rate-limit response. Surface it clearly; do not run retry storms or silently fall back to another provider.

## Search behavior

The existing API accepts orientation values `landscape`, `portrait`, and `square`, plus size values `small`, `medium`, and `large`. Pixabay does not expose the same orientation/size query parameters as Pexels, so the adapter filters returned video variants locally:
- `small`: longest side at least 640 px.
- `medium`: longest side at least 1280 px.
- `large`: longest side at least 1920 px.
- Orientation is derived from the selected candidate's dimensions.

Pixabay returns `tiny`, `small`, `medium`, and `large` MP4 variants. The adapter maps available variants to the existing stock selection model. Variant IDs are stable synthetic numeric identifiers derived from the Pixabay video ID and variant code; the selected variant is revalidated by fetching the video by its Pixabay ID before persistence.

## Workflow

1. User selects a B_ROLL item in an asset plan.
2. User explicitly requests stock search; asset-plan creation never calls Pixabay.
3. Search query derives from the user's chosen text and is limited to 100 characters.
4. Results show preview, Pixabay source page, duration, dimensions, creator name/profile, and downloadable file variants.
5. User selects a candidate. Selection creates a provenance record in PENDING review state; it does not download or embed the file yet.
6. Human approves or rejects the candidate, with optional notes.
7. Only APPROVED candidates can be downloaded/ingested by the production workflow.
8. The ingestion service accepts only HTTPS downloads from the exact Pixabay CDN host `cdn.pixabay.com`, MP4 content, and files within the configured size limit.

## Provenance and attribution

Persist:
- Provider (`PIXABAY`) and Pixabay video ID.
- Pixabay video page URL and preview URL.
- Creator name and creator profile URL.
- Selected file URL, dimensions, quality, MIME type, and duration.
- Source asset plan/item, attribution text, and review state.
- Ingestion storage key, content type, byte size, SHA-256 checksum and download timestamp.

The user interface must clearly identify search results as Pixabay content and link to each source page. Preserve creator identity/profile metadata with the selected asset.

## Rights and safety

- Pixabay content is governed by the Pixabay Content License and its current terms; do not describe every asset as public domain or unrestricted.
- API search and human review do not constitute legal clearance. Review third-party rights (including trademarks, recognizable people, and other protected material) before publication.
- Do not resell or redistribute unaltered files as a standalone stock library.
- Do not bypass API rate limits, scrape pages, or systematically mass-download assets.
- Download only an explicitly selected and approved clip.
- Validate provider-specific HTTPS CDN hosts; never accept arbitrary user-supplied download URLs.
- Retain legacy Pexels provider markers only for already-persisted historical selections; no new Pexels searches are made.

## API

- `GET /api/asset-plans/{planId}/items/{sequence}/stock-videos?query=&orientation=&size=&page=` — search Pixabay candidates for a B_ROLL item.
- `POST /api/asset-plans/{planId}/items/{sequence}/stock-selections` — select a Pixabay candidate by video ID and variant ID; creates PENDING provenance record.
- `GET /api/asset-plans/{planId}/stock-selections` — list selected candidates.
- `POST /api/stock-selections/{selectionId}/review` — approve/reject once with optional note.
- `POST /api/stock-selections/{selectionId}/download` — download only an approved selection.

## Configuration

- `PIXABAY_API_KEY` (required to search).
- `PIXABAY_BASE_URL` (optional; defaults to `https://pixabay.com/api`).
- `STOCK_MEDIA_DIRECTORY` (default `./data/stock-media`).
- `STOCK_MEDIA_MAX_FILE_BYTES` (default 250 MiB).

## Acceptance criteria

1. Search only works for B_ROLL asset items.
2. Search is explicit and never runs during asset-plan creation.
3. Missing `PIXABAY_API_KEY` returns a clear configuration error.
4. Search validates query (1–100 chars), orientation, size, page, and per-page bounds.
5. Search results are cached on disk and in memory for 24 hours.
6. Provider errors and rate limits are surfaced without fallback or retry storms.
7. Search results retain Pixabay page URL, creator identity/profile, duration, preview, and available MP4 variants.
8. Selection persists provider provenance and starts in PENDING.
9. Only PENDING selections can be reviewed; APPROVED/REJECTED decisions are immutable.
10. Only approved selections can be downloaded, and downloads are restricted to the Pixabay CDN.
11. CI tests mock external provider calls and downloads; no real Pixabay API calls or paid services are used.
