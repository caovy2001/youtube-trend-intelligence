# YouTube Trend Intelligence – Spring Boot MVP

A modular monolith covering research, content planning, media production, publishing and analytics feedback:

1. **Channel Configuration** – create, read, update and delete channel profiles.
2. **Keyword Engine** – expand, classify, deduplicate and persist research keywords.
3. **YouTube Data Collection** – collect public video metadata using YouTube Data API v3.
4. **AI Analysis** – interpret collected metadata in the context of the channel.
5. **Topic Scoring** – rank candidate topics using an explainable weighted heuristic.
6. **Content Opportunity List** – build a reviewable backlog linked to source videos.
7. **Human Approval** – explicitly approve or reject opportunities before production.
8. **Script Generation** – create versioned OpenAI-powered drafts from approved opportunities.

9. **Asset Planning** – create versioned, section-linked visual/audio production briefs from saved scripts.

The implemented workflow continues through generated and creator-uploaded media, human review, FFmpeg video production, thumbnail/SEO, explicit YouTube publishing, analytics collection and evidence-based feedback.

## Requirements

- Set `OPENAI_API_KEY` for keyword generation, AI analysis and script generation. Image generation also uses this key and is only called by an explicit API request.

- JDK 26
- Docker + Docker Compose
- Gradle Wrapper (Gradle 9.9.1)

## Run

```bash
docker compose up -d
./gradlew bootRun
```

API base URL: `http://localhost:8080`.

OpenAI is the default provider for keyword generation and AI analysis. Set `OPENAI_API_KEY` before invoking AI-backed endpoints. There is no automatic rule-based fallback: missing credentials, provider errors or invalid responses fail explicitly. An OpenAI-compatible gateway can be configured with `OPENAI_BASE_URL`.

```bash
export OPENAI_API_KEY=your-api-key
export OPENAI_MODEL=gpt-4.1-mini
./gradlew bootRun
```

An OpenAI-compatible gateway can be configured with `OPENAI_BASE_URL`. Script generation always requires `OPENAI_API_KEY`; it has no template fallback. Set `OPENAI_SCRIPT_MODEL` to override its model (default `gpt-4.1-mini`).

## 1. Create a channel

`POST /api/channels`

```json
{
  "name": "AI Visual Documentary",
  "niche": "Science and Technology",
  "description": "Cinematic science explainers for a global audience",
  "targetAgeMin": 18,
  "targetAgeMax": 35,
  "targetLanguage": "English",
  "targetMarket": "Global",
  "targetDurationMin": 8,
  "targetDurationMax": 15,
  "contentPillars": ["Space", "Science", "What If", "Future Technology"],
  "videoFormats": ["LONG_FORM", "SHORTS"]
}
```

Other endpoints:

- `GET /api/channels`
- `GET /api/channels/{channelId}`
- `PUT /api/channels/{channelId}` (same body as create)
- `DELETE /api/channels/{channelId}`

## 2. Generate keywords

`POST /api/channels/{channelId}/keywords/generate`

```json
{
  "seedKeywords": ["Black Hole", "Space Exploration"],
  "maxResults": 20
}
```

List saved keywords:

`GET /api/channels/{channelId}/keywords`

Keyword types: `SEED`, `RELATED`, `LONG_TAIL`, `QUESTION`, `TRENDING`.

The current providers intentionally do not mark suggestions as `TRENDING`. A keyword is not trending just because an LLM generated it; that label must be backed by later trend-source data.

## Design notes

- Channel settings are persisted and can be reused by later modules.
- Keyword generation is abstracted behind `KeywordExpansionProvider`.
- OpenAI is selected by default; a rule-based keyword provider can only be selected explicitly with `KEYWORD_PROVIDER=rule-based` for isolated test or development scenarios. It is never selected automatically after an OpenAI error.
- Keyword deduplication is enforced in application logic and by a database unique constraint.
- API keys should be stored in environment variables, never committed to source control.

## 3. YouTube Data Collection

The collection module searches public video metadata through the official YouTube Data API v3. It does not scrape YouTube pages.

Configure a YouTube Data API key from Google Cloud:

```bash
export YOUTUBE_API_KEY=your-youtube-data-api-key
./gradlew bootRun
```

Run collection for a channel (the channel must already have active keywords):

```bash
curl -X POST http://localhost:8080/api/channels/{channelId}/collection-runs
```

List collected videos:

```bash
curl http://localhost:8080/api/channels/{channelId}/collected-videos
```

List videos from one collection run:

```bash
curl http://localhost:8080/api/collection-runs/{runId}/videos
```

Collection behavior:

- Searches active saved keywords in batches of 5–10 keywords, with at most 3 rounds per run.
- Stops early when a video reaches the configured opportunity-score threshold.
- Fetches video statistics and duration in batches, then stores metadata and computed metrics.
- Uses `NO_RESULT`, `LOW_QUALITY`, `NO_OPPORTUNITY`, `EXHAUSTED`, `COMPLETED`, and `FAILED` run statuses so an empty result is an explicit outcome, not an infinite retry.
- `EXHAUSTED` means the bounded search budget was used while more active keywords remained.
- Quality defaults: at least 100 views, between 1 and 365 days old. Opportunity score combines logarithmic views-per-day velocity (70 points max) and engagement rate (30 points max). This is an initial heuristic, not a claim that a video is objectively viral.

Environment settings (all optional except the API key when collection is invoked):

| Variable | Default | Purpose |
|---|---:|---|
| `YOUTUBE_MAX_ROUNDS` | `3` | Maximum search rounds (hard-capped at 3) |
| `YOUTUBE_KEYWORDS_PER_ROUND` | `10` | Keywords per round (hard-capped to 5–10) |
| `YOUTUBE_MAX_RESULTS_PER_KEYWORD` | `10` | Results per search |
| `YOUTUBE_MINIMUM_VIEWS` | `100` | Minimum view count |
| `YOUTUBE_MINIMUM_AGE_DAYS` | `1` | Exclude very new uploads |
| `YOUTUBE_MAXIMUM_AGE_DAYS` | `365` | Maximum video age |
| `YOUTUBE_MINIMUM_OPPORTUNITY_SCORE` | `10.0` | Early-stop threshold |

The default YouTube API project quota allows 100 `search.list` calls per day. A maximum 3 × 10 keyword run therefore uses up to 30 search calls, before any other application usage. Monitor quota in Google Cloud Console and avoid running collection repeatedly without need.

## 4. AI Analysis

AI analysis uses the OpenAI API by default and does not silently downgrade to heuristic analysis. If OpenAI is unavailable, the request fails and can be retried after the credential or provider issue is fixed.

Analyze all videos in a collection run:

```bash
curl -X POST http://localhost:8080/api/collection-runs/{runId}/analysis
```

The module produces a topic, summary, audience fit, hook, content angle and format suggestion for each collected video using OpenAI. Configure `OPENAI_API_KEY` before invoking analysis. Missing credentials, request failures or malformed model responses stop the analysis request with a clear error; no rule-based fallback is used.

Important: this module analyzes **video metadata** (title, description, channel context and public statistics), not the actual video or its transcript. AI-generated interpretations must be verified before production.

## 5. Topic Scoring

Score analyzed videos:

```bash
curl -X POST http://localhost:8080/api/collection-runs/{runId}/topic-scores
```

Scores are normalized to 0–100 and combined using this initial, explainable heuristic:

| Factor | Weight |
|---|---:|
| Demand proxy (log views) | 20% |
| Velocity (log views/day) | 25% |
| Engagement | 15% |
| Channel fit (content pillars) | 25% |
| Freshness | 15% |

This is a prioritization heuristic, not a prediction of future views or proof of market demand. Tune weights only after collecting labeled outcomes.

## 6. Content Opportunity List

Create opportunities with a default minimum score of 50:

```bash
curl -X POST 'http://localhost:8080/api/collection-runs/{runId}/opportunities?minScore=50'
```

Read a channel's opportunity backlog:

```bash
curl http://localhost:8080/api/channels/{channelId}/opportunities
curl 'http://localhost:8080/api/channels/{channelId}/opportunities?status=PENDING'
```

Each opportunity links to its source video, analysis and score, and includes a rationale, suggested hook and content angle.

## 7. Human Approval

A human must approve an opportunity before it can move to later production steps. List pending opportunities using `?status=PENDING`, then review one:

```bash
curl -X POST http://localhost:8080/api/opportunities/{opportunityId}/review \
  -H 'Content-Type: application/json' \
  -d '{"status":"APPROVED","note":"Fits the channel and has a distinct angle."}'
```

Allowed review states: `APPROVED` and `REJECTED`. A reviewed item cannot be silently reviewed again; this protects the decision history. Scripts are generated only through the explicit Script Generation API after approval.

## 8. Script Generation

Script generation requires `OPENAI_API_KEY`; unlike the earlier analysis module, it does not use a local/template fallback. Missing credentials or an OpenAI request/response error returns a clear service error. Set `OPENAI_BASE_URL` for an OpenAI-compatible gateway and optionally `OPENAI_SCRIPT_MODEL` (default `gpt-4.1-mini`).

Generate a new immutable draft version from an approved opportunity:

```bash
curl -X POST http://localhost:8080/api/opportunities/{opportunityId}/scripts \\
  -H 'Content-Type: application/json' \\
  -d '{"format":"LONG_FORM"}'
```

For Shorts, use `{"format":"SHORTS"}`. Shorts defaults to 60 seconds and accepts 15–180 seconds using `targetDurationSeconds`. Long-form defaults to the channel's configured minimum duration and accepts overrides within its configured min/max range (in seconds). Both formats must be enabled in the channel profile.

Other endpoints:

- `GET /api/opportunities/{opportunityId}/scripts` — list versions newest first.
- `GET /api/scripts/{scriptId}` — retrieve a full draft.

Only `APPROVED` opportunities can generate scripts. Rejected and pending opportunities are blocked. Each generation creates a new version per opportunity and format; prior versions are preserved. Responses include source-video, opportunity and analysis references, model metadata, research notes and a warning that the source video/transcript was not reviewed. Scripts are drafts only: this API does not create assets or publish videos.

## 9. Asset Planning

Create a production brief from a saved script version:

```bash
curl -X POST http://localhost:8080/api/scripts/{scriptId}/asset-plans
```

Retrieve plan versions and one plan:

```bash
curl http://localhost:8080/api/scripts/{scriptId}/asset-plans
curl http://localhost:8080/api/asset-plans/{assetPlanId}
```

Each plan contains ordered, section-linked asset briefs with category, visual description, production prompt, approximate timeline, suggested duration, aspect ratio, production method, rights notes and research verification notes. LONG_FORM uses 16:9; SHORTS uses 9:16. Regeneration creates a new immutable plan version. This module creates briefs only: it does not generate, download, or license media.

### Pipeline order

For a collection run, execute these steps in order:

1. `POST /api/collection-runs/{runId}/analysis`
2. `POST /api/collection-runs/{runId}/topic-scores`
3. `POST /api/collection-runs/{runId}/opportunities?minScore=50`
4. `GET /api/channels/{channelId}/opportunities?status=PENDING`, then review selected items.
5. For approved opportunities, call `POST /api/opportunities/{opportunityId}/scripts` with the selected format.
6. Call `POST /api/scripts/{scriptId}/asset-plans` to create the visual production brief.

Migration `V3__ai_analysis_scoring_opportunities.sql` creates the analysis/scoring/opportunity tables. Migration `V4__script_generation.sql` creates versioned script storage. Migration `V5__asset_planning.sql` creates versioned asset-plan storage.


### Media Generation (MVP)

Generate an image for an eligible asset-plan item explicitly (this operation can incur OpenAI API charges):

- `POST /api/asset-plans/{assetPlanId}/items/{sequence}/generations`
- `GET /api/asset-plans/{assetPlanId}/generations`
- `GET /api/generated-media/{mediaId}`
- `GET /api/generated-media/{mediaId}/content`
- `POST /api/generated-media/{mediaId}/review` with `{"status":"APPROVED"|"REJECTED","note":"..."}`

Configure `OPENAI_API_KEY`, optional `OPENAI_IMAGE_MODEL` (default `gpt-image-2.5-flare`), `OPENAI_IMAGE_QUALITY` (default `medium`), and `GENERATED_MEDIA_DIRECTORY` (default `./data/generated-media`). Mount that directory on persistent storage in production. Image generation has no fallback and is never triggered by asset-plan creation. Generated files are drafts and require human review.


### Licensed Stock B-roll Discovery

Search Pixabay for a selected B_ROLL asset item:

```bash
curl 'http://localhost:8080/api/asset-plans/{planId}/items/{sequence}/stock-videos?query=space%20documentary&orientation=landscape&size=medium&page=1&perPage=10'
```

Select a result by its Pixabay video ID and selected file-variant ID:

```bash
curl -X POST 'http://localhost:8080/api/asset-plans/{planId}/items/{sequence}/stock-selections' \
  -H 'Content-Type: application/json' \
  -d '{"videoId":123,"fileId":1234}'
```

Review once using `POST /api/stock-selections/{selectionId}/review` with `APPROVED` or `REJECTED`. Each selection preserves its Pixabay source URL, creator profile, attribution, video dimensions, duration and chosen MP4 variant. Search/selection never downloads a clip; downloading remains a separate explicit production step.

Configure `PIXABAY_API_KEY` (and optionally `PIXABAY_BASE_URL`, default `https://pixabay.com/api`). Pixabay's default API limit is 100 requests per 60 seconds. Successful search responses are cached on disk (default `./data/stock-cache`) and in memory for 24 hours. Configure `STOCK_API_CACHE_DIRECTORY` and mount it on persistent storage if cache retention must survive deployments. Search is user-initiated, safe search is enabled, and the application does not crawl or mass-download the catalog. Pixabay asks API users to show where results come from, so the Media Studio identifies Pixabay and links each result to its source page. See [Pixabay Video API documentation](https://pixabay.com/api/docs/).

The application maps Pixabay's `tiny`, `small`, `medium` and `large` video variants to the existing stock selection workflow. Orientation and minimum resolution are filtered locally because the Pixabay Video API does not expose the same Pexels orientation/size parameters. Missing `PIXABAY_API_KEY` produces a clear configuration error.

### Stock Media Ingestion

Downloading is an explicit operation and is allowed only after a stock selection has been approved:

```bash
curl -X POST http://localhost:8080/api/stock-selections/{selectionId}/download
```

The ingestion service accepts HTTPS download URLs from the exact Pixabay CDN host `cdn.pixabay.com`, downloads MP4 content as a stream, enforces a configurable size limit, and stores files under `STOCK_MEDIA_DIRECTORY` (default `./data/stock-media`). It records the relative storage key, content type, byte size, SHA-256 checksum and download timestamp. Repeated requests return existing ingestion metadata rather than downloading the file again. The service does not expose local filesystem paths or automatically download on selection/review.

| Variable | Default | Purpose |
|---|---:|---|
| `STOCK_MEDIA_DIRECTORY` | `./data/stock-media` | Persistent directory for approved stock video |
| `STOCK_MEDIA_MAX_FILE_BYTES` | `262144000` | Maximum downloaded file size (250 MiB) |

Mount the storage directory on persistent storage in production. The current MVP accepts `video/mp4` only; other formats are rejected. Historical Pexels selections remain identifiable and can still be downloaded from the legacy Pexels CDN, but new stock discovery uses Pixabay only.

### Video Production (FFmpeg)

Once every visual item has an approved generated image or an approved, downloaded Pixabay clip, render the asset plan into an MP4 timeline:

```bash
curl -X POST http://localhost:8080/api/asset-plans/{assetPlanId}/render
```

Optional creator-recorded voiceover can be uploaded first:

```bash
curl -X POST -F "file=@voiceover.mp3" http://localhost:8080/api/asset-plans/{assetPlanId}/voiceover
```

The renderer orders visual items by sequence, creates clips at their planned durations, normalizes output to 1920x1080 (LONG_FORM) or 1080x1920 (SHORTS), concatenates them, and muxes optional voiceover audio. Audio is padded if shorter than the visual timeline. Approved creator video clips and screen recordings can be used as visual timeline items; an approved creator audio upload can be explicitly selected as the plan voiceover. The rendered MP4 is retrieved from `GET /api/video-projects/{projectId}/content`.

Install FFmpeg on the application host and configure `FFMPEG_PATH` if it is not on PATH. Configure `VIDEO_STORAGE_DIRECTORY` for persistent output storage. Voiceover uploads are limited to 50 MiB by default; `VIDEO_MAX_AUDIO_BYTES` changes this limit. MP3, WAV, M4A and AAC are accepted.

Every visual must be approved before rendering. B-roll must also have been downloaded by the Stock Media Ingestion step. Creator uploads must be approved before use. This MVP renders a single continuous timeline; transitions, captions, background music mixing and multi-track editing are future increments.

### Creator-Uploaded Media

Upload original video clips, screen recordings, or audio to a specific asset-plan item:

```bash
curl -X POST http://localhost:8080/api/asset-plans/{planId}/items/{sequence}/uploads \\
  -F "category=VIDEO_CLIP" \\
  -F "file=@clip.mp4"
```

Supported categories are `VIDEO_CLIP`, `SCREEN_RECORDING`, and `AUDIO`. The category must match the asset-plan item's category. Uploads are stored separately under `CREATOR_MEDIA_DIRECTORY` (default `./data/creator-media`), with opaque generated storage keys, detected MIME type, byte size and SHA-256 checksum. Video uploads default to a 250 MiB limit; audio uploads default to 50 MiB. Configure `CREATOR_MEDIA_MAX_VIDEO_BYTES` and `CREATOR_MEDIA_MAX_AUDIO_BYTES` to change these limits. Multipart defaults allow 250 MB per file and 251 MB per request.

Review each upload once:

```bash
curl -X POST http://localhost:8080/api/creator-media/{mediaId}/review \\
  -H "Content-Type: application/json" \\
  -d '{"status":"APPROVED","note":"Verified original footage"}'
```

List uploads for an item with `GET /api/asset-plans/{planId}/items/{sequence}/uploads`; retrieve metadata with `GET /api/creator-media/{mediaId}` and content with `GET /api/creator-media/{mediaId}/content`. Only approved creator video and screen-recording assets can be rendered. Rendering fails if a required visual item has no approved, available source.

Select an approved creator audio upload as the active voiceover explicitly:

```bash
curl -X POST http://localhost:8080/api/asset-plans/{planId}/voiceover/{mediaId}/select
```

Each selection (including replacements) is persisted in the audit history, available from `GET /api/video-projects/{projectId}/voiceover-selections`. Existing direct voiceover upload remains supported. Creator media storage must be mounted on persistent storage in production. The upload registry and voiceover selection audit are created by Flyway migrations V14 and V15. Review decisions are immutable; use a new upload when the media itself must be replaced. The audit endpoint returns selections newest first.


### YouTube Thumbnail & SEO Packaging

Generate an original thumbnail for an asset plan. The service crops the generated image to the YouTube 16:9 canvas (1280×720) and saves it as a new pending review item:

```bash
curl -X POST http://localhost:8080/api/asset-plans/{assetPlanId}/thumbnail \
  -H "Content-Type: application/json" \
  -d '{"prompt":"A curious creator looking at a surprising AI-powered workspace, cinematic lighting"}'
```

Review the returned media using the existing endpoint `POST /api/generated-media/{mediaId}/review`. Thumbnail generation uses the configured OpenAI Images API and never publishes automatically.

Generate SEO metadata from the script linked to the asset plan:

```bash
curl -X POST http://localhost:8080/api/asset-plans/{assetPlanId}/seo
```

The OpenAI text model creates a title (maximum 100 characters), description, tags (maximum 500 combined characters), hashtags and a pinned-comment suggestion. Metadata is versioned and starts in `PENDING`; approve or reject it with `POST /api/video-packaging/{metadataId}/review`. The metadata response links the latest approved thumbnail when one exists. Previous versions are preserved. Configure `OPENAI_SEO_MODEL` (default `gpt-4.1-mini`). All generation uses the OpenAI API only; there is no provider fallback or automatic YouTube publishing.


### YouTube OAuth & Publishing

Enable **YouTube Data API v3** in Google Cloud and create an OAuth 2.0 Web application client. Add the exact callback URL configured below to the OAuth client's authorized redirect URIs. The app requests only the `youtube.upload` scope and stores the refresh token encrypted with AES-256-GCM.

Required environment variables:

- `YOUTUBE_OAUTH_CLIENT_ID`
- `YOUTUBE_OAUTH_CLIENT_SECRET`
- `YOUTUBE_OAUTH_REDIRECT_URI` (for example, `https://your-domain.example/api/youtube/oauth/callback`)
- `YOUTUBE_TOKEN_ENCRYPTION_KEY`: base64-encoded 32-byte key. Generate one with `openssl rand -base64 32`.

Connect the channel:

```bash
curl -X POST http://localhost:8080/api/youtube/oauth/authorize
```

Open the returned `authorizationUrl` in a browser and approve access. Google redirects to `/api/youtube/oauth/callback`; the one-time state expires after 10 minutes. Check connection status with `GET /api/youtube/connection`.

Upload only after the rendered video, SEO metadata and thumbnail have all been approved:

```bash
curl -X POST http://localhost:8080/api/youtube/video-projects/{projectId}/upload \
  -H "Content-Type: application/json" \
  -d '{"metadataId":"{approvedMetadataId}","privacyStatus":"PRIVATE"}'
```

The initial upload supports `PRIVATE` or `UNLISTED`, then sets the approved thumbnail. Upload state and the resulting YouTube video ID/URL are stored; repeated requests for an already uploaded project return the existing result instead of creating another video. If video upload succeeds but thumbnail upload fails, the stored video ID is retained so the thumbnail step can be retried without uploading a duplicate video. A failed upload with no known video ID is intentionally blocked from blind retries.

Public publishing is a separate, explicit action and requires `confirmPublic: true`:

```bash
curl -X POST http://localhost:8080/api/youtube/video-projects/{projectId}/publish-public \
  -H "Content-Type: application/json" \
  -d '{"metadataId":"{approvedMetadataId}","confirmPublic":true}'
```

Get the stored result with `GET /api/youtube/video-projects/{projectId}/publication`. The application does not publish automatically.


## 13. YouTube Analytics & feedback data

After a video is uploaded, collect daily performance metrics from the official YouTube Analytics API:

```bash
curl -X POST "http://localhost:8080/api/youtube/video-projects/{projectId}/analytics/refresh?startDate=2026-10-01&endDate=2026-10-25"
curl "http://localhost:8080/api/youtube/video-projects/{projectId}/analytics"
```

The OAuth consent flow now requests `youtube.upload`, `yt-analytics.readonly` and `youtube.readonly`. Reconnect the channel through `POST /api/youtube/oauth/authorize` and grant the additional read-only permissions before collecting analytics.

Daily snapshots include views, estimated minutes watched, average view duration, likes, comments, shares, subscribers gained and subscribers lost. Repeated refreshes update the same project/date record rather than creating duplicate daily snapshots. Collection is limited to uploaded videos and a maximum 365-day range. The end date must be at least three days old because YouTube Analytics data commonly has 48–72 hours of processing latency.

Impressions and thumbnail CTR are intentionally not reported by this MVP: the YouTube Analytics API's `adImpressions` metric represents verified ad impressions, not organic thumbnail impressions, and must not be mislabeled as organic reach. Public view/like/comment counts from the Data API can be added separately later if near-real-time counters are needed.

The stored daily data feeds an explainable feedback loop. Generate a report after analytics refresh:

```bash
curl -X POST http://localhost:8080/api/youtube/video-projects/{projectId}/feedback
curl http://localhost:8080/api/youtube/video-projects/{projectId}/feedback
curl http://localhost:8080/api/youtube/video-projects/{projectId}/feedback/history
```

The report compares the latest seven reporting days with the preceding seven days. It summarizes view momentum, engagement rate, average view duration, and net subscriber change, then produces evidence-linked recommendations. Each window needs at least three reporting days for a `READY` report; otherwise the report is marked `INSUFFICIENT_DATA`. Reports are versioned and advisory only.

Important measurement limits: average view duration divided by planned script duration is a viewing-duration proxy, not an actual audience-retention curve. Organic impressions and thumbnail CTR are not collected, so the report does not attribute reach changes to a title or thumbnail. Feedback generation uses stored snapshots only; it makes no YouTube or OpenAI API calls and never changes scripts, packaging or publication settings automatically. See [the feedback-loop specification](docs/youtube-analytics-feedback-loop.md).


## End-to-End QA

The automated end-to-end workflow test covers channel setup through approved media and rendered-video retrieval. OpenAI, YouTube and FFmpeg integrations are mocked in CI to avoid paid API calls and external side effects. Publishing, OAuth, Analytics and feedback have dedicated integration tests; live YouTube account verification remains an operator-controlled step. See [End-to-End Functional QA](docs/end-to-end-functional-qa.md).
