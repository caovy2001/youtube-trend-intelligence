# Asset Planning — MVP Specification

**Status:** Implemented in the MVP  
**Depends on:** Channel Configuration, Content Opportunity, Human Approval, and Script Generation.

## Goal

Turn a saved script draft into a practical, ordered asset plan that can guide visual production. The first increment creates production briefs only; it does not generate, download, or license image/video/audio files.

The plan should reduce manual work while keeping a human in control of what is actually produced and used.

## Workflow

1. A user selects a saved script version.
2. The user explicitly requests an asset plan for that script.
3. The service reads the script format, duration, hook, sections, visual notes, transitions, closing, and research notes.
4. It creates an ordered list of asset briefs mapped to script sections and approximate timeline positions.
5. The user retrieves the plan and can request a new plan version without overwriting earlier plans.
6. Actual asset generation, sourcing, editing, and publishing remain separate later steps.

## Asset brief structure

Each asset item should include:

- Stable ID and sequence number within the plan
- Related script section and script version
- Asset category: B_ROLL, STILL_IMAGE, DIAGRAM, SCREEN_RECORDING, TEXT_OVERLAY, or AUDIO
- Short working title and purpose
- Visual/audio description derived from the script's visual notes
- A production prompt or actionable brief
- Suggested duration and timeline position
- Aspect ratio based on script format (16:9 for LONG_FORM, 9:16 for SHORTS)
- Suggested production method: generated, licensed stock, creator-recorded, or edit-only
- Source/rights notes and any factual verification requirement
- Draft status

An asset item may refer to a visual idea rather than a finished media file. The API must make this distinction explicit.

## Source and safety rules

- Use only the saved script and its linked channel/source metadata.
- Do not imply that a source video was watched or a transcript was read.
- Do not invent facts, quotes, data, people, events, or visual evidence.
- Mark factual visuals that require research or human verification.
- Do not copy source-video footage, thumbnails, music, or other copyrighted material.
- Stock recommendations must require a license/usage-rights check before use.
- Generated visual prompts should avoid requesting copyrighted characters, exact living-artist styles, or deceptive depictions of real events.
- Asset plans are drafts and are not approved production assets.

## Implemented API

- POST /api/scripts/{scriptId}/asset-plans — create a new plan version.
- GET /api/scripts/{scriptId}/asset-plans — list plan versions newest first.
- GET /api/asset-plans/{assetPlanId} — retrieve a complete plan.

Regeneration creates a new immutable version. It must not overwrite an earlier plan or modify the source script.

## Persistence

An asset plan should include:

- UUID, script ID, channel ID, source opportunity ID, and source-video ID
- Plan version and creation timestamp
- Format and aspect ratio
- Structured asset items
- Provider/model metadata if an AI planner is introduced
- DRAFT status

Use a uniqueness constraint for (script_id, version). Asset items can be stored as structured JSON in the first release to avoid introducing a large set of premature tables.

## MVP acceptance criteria

1. A plan can be created only for an existing saved script.
2. The plan preserves script, opportunity, channel, and source-video references.
3. Each item is linked to a script section and has a clear production brief.
4. LONG_FORM produces 16:9; SHORTS produces 9:16.
5. Factual claims and licensing/rights requirements are clearly flagged.
6. Regeneration creates a new version and preserves previous plans.
7. Retrieval APIs return structured items in sequence order.
8. Creating a plan does not generate or download media, publish content, or start video production.
9. Integration tests cover creation, retrieval, versioning, format handling, and unknown script IDs.

## Implementation boundary

Implemented first increment: a rule-based planner maps each script section's visual notes to a categorized asset brief. The planner is behind AssetPlanningProvider so an AI-powered planner can be added without changing the API or persistence model. Asset items and research notes are stored as structured JSON in versioned plans.

Actual image/video/audio generation and stock-provider integrations should be separate follow-up work. They introduce provider choice, licensing, cost controls, and storage requirements that should not be silently assumed.
