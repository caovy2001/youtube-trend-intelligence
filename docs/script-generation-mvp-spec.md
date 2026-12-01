# Script Generation — MVP Specification

**Status:** Implemented in the MVP  
**Depends on:** Channel Configuration, Keyword Engine, YouTube Collection, AI Analysis, Topic Scoring, Content Opportunity List, and Human Approval.

## Goal

Turn an approved content opportunity into a usable first-draft video script. Script generation is the next workflow stage after Human Approval; it must never run for a pending or rejected opportunity.

The first release creates drafts only. It does not create video assets, publish content, or claim that a draft is fact-checked.

## Workflow

1. A user reviews an opportunity and marks it `APPROVED`.
2. The user chooses a supported video format: `LONG_FORM` or `SHORTS`.
3. The service loads the approved opportunity, its video analysis, source-video metadata, and channel profile.
4. The script provider creates a structured draft using the channel's language, market, audience, content pillars, tone/context, and selected format.
5. The draft is persisted as a version and returned to the user.
6. The user can retrieve prior versions and request a new version. Regeneration must not overwrite an existing draft.

## Source-of-truth and factuality rules

- Use the opportunity, saved analysis, channel profile, and collected public metadata as the input evidence.
- The current analysis module works from metadata, not video or transcript content. The script generator must not imply that it watched the source video or read a transcript.
- Do not invent statistics, quotations, expert statements, events, or scientific claims.
- Where a factual claim needs verification, mark it in the draft's research notes rather than presenting it as verified.
- Preserve a source-video reference and the opportunity/analysis identifiers with every generated version.
- A generated script is a draft, not an approved production asset.

## Proposed draft structure

Each draft should contain:

- Working title
- Opening hook
- Main narration, divided into named sections
- Suggested visual/B-roll notes per section
- Transition lines where useful
- Closing and call to action
- Research notes / claims that need human verification
- Selected format, target duration, language, generation provider, version number, and creation timestamp

For `LONG_FORM`, use the channel's configured target-duration range as the default. For `SHORTS`, use a short-form structure and a separately specified target duration; do not reuse a long-form duration setting.

## Proposed API contract

Implemented API endpoints:

- `POST /api/opportunities/{opportunityId}/scripts` — generate a new draft version.
- `GET /api/opportunities/{opportunityId}/scripts` — list versions, newest first.
- `GET /api/scripts/{scriptId}` — retrieve one full draft.

The generation request should specify the format and may override target duration and tone. The service should reject unsupported formats and invalid durations with a clear 4xx response.

## Proposed persistence model

A script record should include:

- UUID and opportunity/channel/source-video references
- Version number, unique per opportunity and format
- Format and target duration
- Title, hook, structured sections, closing/CTA, and research notes
- Provider/model metadata
- Draft status and created/updated timestamps

Keep previous versions immutable. A regeneration creates a new version.

## Acceptance criteria

1. A pending opportunity cannot generate a script.
2. A rejected opportunity cannot generate a script.
3. An approved opportunity can generate a draft in a format enabled for its channel.
4. The draft uses the channel language and target audience context.
5. The draft preserves references to its opportunity, analysis, and source video.
6. The response clearly identifies metadata-only evidence and claims requiring verification.
7. Regeneration creates a new version and preserves earlier versions.
8. Unsupported format, invalid duration, and unknown opportunity return clear errors.
9. No API automatically publishes a script or starts asset/video production.
10. Integration tests cover the approval gate, both formats, persistence, versioning, and error paths.

## MVP decisions

- Both `LONG_FORM` and `SHORTS` are supported from the first release.
- OpenAI API is mandatory. `OPENAI_API_KEY` is required when generation is requested; there is no template fallback.
- Shorts defaults to 60 seconds and accepts 15–180 seconds. Long-form defaults to the channel's configured minimum and accepts overrides within the configured duration range.
- No edit endpoint is included. Regeneration creates a new immutable version.
- `OPENAI_SCRIPT_MODEL` defaults to `gpt-4.1-mini`; `OPENAI_BASE_URL` can point to an OpenAI-compatible gateway.

The implementation persists structured sections and research notes as JSON, records the OpenAI model/provider, and exposes a metadata-only evidence notice with each response.
