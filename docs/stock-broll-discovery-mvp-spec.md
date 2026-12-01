# Stock B-roll Discovery — MVP Specification

**Status:** Proposed  
**Depends on:** Asset Planning.

## Goal

Help a creator find relevant licensed stock-video candidates for B_ROLL items in an asset plan. Search results are suggestions, not automatically approved production assets.

## Provider

- First provider: Pexels Video API.
- Endpoint: `GET https://api.pexels.com/v1/videos/search`.
- Authentication: `Authorization: <PEXELS_API_KEY>`.
- Pexels API currently documents search query, orientation, size, locale, page, and per_page.
- Pexels documents default limits of 200 requests/hour and 20,000/month; enforce conservative app-side page/result limits.
- Pexels currently indicates new API-key issuance is paused. The feature must support an existing key and return a clear configuration error when missing; do not imply a new key can currently be obtained.
- Provider interface must allow another licensed provider later, but no silent fallback.

## Workflow

1. User selects a B_ROLL item in an asset plan.
2. User explicitly requests stock search; asset-plan creation never calls the provider.
3. Search query derives from item title, description, and production prompt, but may be overridden by the user.
4. Results show preview, source page, duration, dimensions, creator name/profile, and downloadable file variants.
5. User selects a candidate. Selection creates a provenance record in PENDING review state; it does not download or embed the file yet.
6. Human approves or rejects the candidate, with optional notes.
7. Only APPROVED candidates can be downloaded/ingested by a later production workflow. Downloading is a separate explicit operation.

## Provenance and attribution

Persist:
- Provider and provider video ID.
- Pexels video page URL and preview image URL.
- Creator name and creator profile URL.
- Selected file URL, dimensions, quality, MIME type, and duration.
- Search query and source asset plan/item.
- Attribution text/link and review state.
- Retrieval timestamp.

Always display a prominent Pexels link ("Videos provided by Pexels") and creator credit with a link to the creator profile where available. Do not remove attribution from the user-facing asset record or production manifest.

## Rights and safety

- Pexels content is subject to Pexels Terms and API guidelines; do not describe it as public domain or unrestricted in all circumstances.
- Do not resell or redistribute unaltered files as a standalone stock library.
- Keep source URLs and creator attribution with every selected asset.
- Candidate search and selection do not constitute legal clearance; require human review.
- Do not bypass rate limits or scrape Pexels pages.
- Never automatically download, transcode, or publish a candidate during search.

## API

- `GET /api/asset-plans/{planId}/items/{sequence}/stock-videos?query=&orientation=&size=&page=` — search candidates for a B_ROLL item.
- `POST /api/asset-plans/{planId}/items/{sequence}/stock-selections` — select a provider candidate by provider ID and file variant; creates PENDING provenance record.
- `GET /api/asset-plans/{planId}/stock-selections` — list selected candidates.
- `POST /api/stock-selections/{selectionId}/review` — approve/reject once with optional note.
- No download endpoint in this MVP.

## Acceptance criteria

1. Search only works for B_ROLL asset items.
2. Search is explicit and never runs during asset-plan creation.
3. Missing PEXELS_API_KEY returns a clear configuration error.
4. Search validates query, orientation, size, page, and per-page bounds.
5. Provider errors and rate limits are surfaced without fallback or retry storms.
6. Search results retain video page URL, creator identity/profile, duration, preview, and available file variants.
7. Selection persists full provenance and starts in PENDING.
8. Only PENDING selections can be reviewed; APPROVED/REJECTED decisions are immutable.
9. Responses and docs show Pexels attribution and creator credit.
10. CI tests mock the Pexels API; no real provider calls or downloads occur.
11. No media download, transcode, video assembly, or publishing occurs.

## Follow-up

- Explicit download/ingestion of approved stock clips with storage limits and checksum.
- Additional licensed providers after API access and terms review.
- Production timeline assembly.
