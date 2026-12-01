# YouTube Analytics Feedback Loop — MVP

## Goal

Turn stored daily YouTube Analytics snapshots into an explainable, reviewable performance report linked to the published video, original topic score, script and asset plan. The report should inform the next production decision without changing content or publishing automatically.

## Data and limitations

The report uses only metrics currently collected by this repository:
- Views, estimated minutes watched, average view duration
- Likes, comments, shares
- Subscribers gained and lost

Organic impressions and thumbnail CTR are not collected. The report must not attribute reach or view changes to a title or thumbnail without those denominators. Average view duration divided by planned script duration is a viewing-duration proxy, not an audience-retention curve. It must never be labeled as actual retention.

## Comparison method

- Use the latest available analytics report date as the comparison end date.
- Compare the most recent seven calendar days with the immediately preceding seven calendar days.
- Sum count metrics within each window.
- Calculate engagement rate as (likes + comments + shares) / views × 100.
- Calculate average view duration weighted by daily views.
- Calculate net subscribers as subscribers gained minus subscribers lost.
- Calculate views percentage change only when the previous window has non-zero views.
- Generate a READY report only when each window contains at least three reporting days; otherwise return INSUFFICIENT_DATA and explain the missing coverage.

## Initial explainable thresholds

These are starter heuristics, not universal YouTube benchmarks:
- View momentum: at least +20% or at most -20% between windows.
- Engagement: at least 5% is a positive signal; below 1.5% needs attention.
- Average view duration / planned duration: at least 40% is a positive signal; below 20% needs attention.
- Net subscriber loss prompts an audience-fit review.

Each insight and recommendation must include the measured evidence. Thresholds can be calibrated later from channel-specific history.

## API

- `POST /api/youtube/video-projects/{projectId}/feedback` — generate and persist a new immutable report version.
- `GET /api/youtube/video-projects/{projectId}/feedback` — retrieve the latest report.
- `GET /api/youtube/video-projects/{projectId}/feedback/history` — list report versions newest first.

## Safety and behavior

- Feedback generation reads stored analytics only; it does not make YouTube or OpenAI API calls.
- No AI fallback or template generation is involved; this MVP is deterministic and evidence-based.
- Reports and recommendations are advisory. They do not edit scripts, thumbnails, metadata, schedules or publication privacy.
- A user must decide whether to apply any recommendation in a later production version.
- Reports preserve their comparison window and metric evidence for auditability.

## Acceptance criteria

1. Require a valid video project and at least one analytics snapshot.
2. Correctly compare the last two seven-day windows.
3. Return INSUFFICIENT_DATA if either window has fewer than three reporting days.
4. Persist immutable report versions with metrics, insights, recommendations and content context.
5. Provide latest-report and history endpoints.
6. Never call external APIs during feedback generation.
7. Clearly distinguish average-view-duration proxy from actual retention.
8. Explicitly state that organic impressions/CTR are unavailable and cannot support packaging attribution.
9. Integration tests cover positive trend, low data, missing analytics, persistence and history.
