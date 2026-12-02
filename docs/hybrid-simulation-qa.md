# Hybrid Simulation QA

## Goal

Validate the application workflow without paid provider credentials, real OAuth accounts, or public YouTube uploads. The QA environment uses deterministic provider doubles while keeping the application, persistence layer, browser, and media renderer real where practical.

## Test layers

| Layer | Execution | External dependency |
|---|---|---|
| Frontend unit/API | Vitest with mocked HTTP responses | None |
| Browser workflows | Playwright against the real React app and stateful API fixtures | None |
| Backend workflow | Spring Boot integration tests with mocked provider beans | H2 or PostgreSQL |
| Database smoke | Application boot and API request against PostgreSQL 17 | PostgreSQL container |
| Video rendering | Real FFmpeg process with generated image/audio fixtures | FFmpeg binary only |
| Media validation | ffprobe inspects generated MP4 streams and duration | ffprobe binary |
| Publishing | Mock YouTube client verifies orchestration, retries and idempotency | None |
| Failure recovery | Provider failures/timeouts are injected in tests | None |

## Real FFmpeg integration test

`FfmpegVideoRendererIntegrationTest` runs the production `FfmpegVideoRenderer` implementation. It generates a small image and a sine-wave voiceover locally, renders a portrait MP4, and uses ffprobe to verify:

- H.264 video and AAC audio streams
- 1080 × 1920 output dimensions
- 30 FPS
- Approximately two seconds of media duration
- A non-empty MP4 file

It also checks that an empty clip list is rejected and that a missing input produces a renderer failure rather than a successful output.

The test uses `FFMPEG_BIN` and `FFPROBE_BIN` environment variables when set; otherwise it expects `ffmpeg` and `ffprobe` on PATH. CI installs FFmpeg before running Gradle tests.

## Mock-only provider boundary

OpenAI, YouTube Data API, OAuth, YouTube upload, Pexels, image generation and Analytics must remain mocked in automated QA. Tests should assert request mapping, persistence, state transitions, timeout/error handling, retries and idempotency. Do not place real API keys in CI and do not publish publicly from automated tests.

A mocked YouTube upload verifies the application's publishing orchestration; it does not verify Google's live API behavior, account permissions, video processing or playback.

## Local commands

On macOS:

```bash
brew install ffmpeg
./gradlew test --tests '*FfmpegVideoRendererIntegrationTest'
./gradlew test
```

On Ubuntu:

```bash
sudo apt-get update && sudo apt-get install -y ffmpeg
./gradlew test --tests '*FfmpegVideoRendererIntegrationTest'
./gradlew test
```

## Pass criteria

- All existing unit, integration, browser and PostgreSQL smoke checks pass.
- The real FFmpeg test produces a valid MP4 with expected streams, dimensions, frame rate and duration.
- Provider failures do not result in false-success states.
- Retrying a partially completed publication does not upload the same video twice.
- No paid external API calls or public uploads are performed.

## Remaining boundary

A green simulation suite does not replace an opt-in sandbox smoke test before production. Live OAuth, private/unlisted upload, YouTube processing/playback, thumbnail read-back and Analytics read-back still require an explicitly configured test channel and operator approval.
