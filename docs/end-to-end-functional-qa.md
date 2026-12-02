# End-to-End Functional QA

## CI quality gates

Every pull request targeting `main` runs two independent jobs:

- **Frontend:** Vitest API-client/manual-AI tests, Playwright Chromium browser workflows, and a production TypeScript/Vite build.
- **Backend:** the Java test suite with mock external providers, a packaged Spring Boot application, and a PostgreSQL 17-backed startup/API smoke test.

The CI workflow uses deterministic fixtures for external providers. It does not require paid provider credentials.

## Frontend browser scenarios

Playwright starts the real Vite React application and intercepts backend HTTP requests with stateful fixtures. These tests exercise actual browser interactions without calling paid APIs:

1. Create a channel through the onboarding modal and verify the selected workspace.
2. Generate keyword ideas from the Research screen and verify rendered results.
3. Review and approve a pending opportunity, then generate and display its script.

Screenshots, traces and Playwright reports are retained as CI artifacts when available. Add scenarios as new user-facing workflows are completed.

## Backend end-to-end scenario

`EndToEndWorkflowIntegrationTest` exercises the production workflow from API to rendered-video content:

1. Create a channel profile.
2. Generate and persist seed/related keywords.
3. Collect YouTube public video metadata (YouTube client is mocked).
4. Analyze metadata through the OpenAI provider contract (provider is mocked).
5. Score the topic and create a pending content opportunity.
6. Verify script generation is blocked before human approval.
7. Approve the opportunity and generate a versioned script (OpenAI script provider is mocked).
8. Create a versioned asset plan from the script.
9. Generate media explicitly (image provider is mocked; no paid image API call).
10. Verify generated media starts in PENDING and approve it explicitly.
11. Render the approved visual asset into a video project (FFmpeg renderer is mocked).
12. Retrieve the rendered video content and verify non-empty output.
13. Verify duplicate processing and repeated review protections.

## External integration coverage

Dedicated backend integration tests cover YouTube collection, AI analysis, media, publishing, OAuth handling, Analytics collection and feedback reporting. They verify application orchestration, persistence, validation, error handling and provider request/response mapping using mocks.

Mock tests do **not** prove live provider credentials, quotas, account permissions, current API availability, real upload behavior, codec compatibility or visual quality. Live smoke tests must be run separately against explicitly configured sandbox/test accounts and must never publish publicly without operator confirmation.

## Workflow reliability and recovery coverage

The automated workflow suite also checks failure boundaries and retry safety:

| Failure or guard | Expected behavior | Automated coverage |
|---|---|---|
| YouTube collection provider throws a quota error | Persist a FAILED collection run with a reason; a later run can complete | `CollectionFailureRecoveryIntegrationTest` |
| Script generation before human approval | Reject the request and do not create a script | `EndToEndWorkflowIntegrationTest` |
| Repeated analysis, scoring or opportunity generation | Do not create duplicate records | `EndToEndWorkflowIntegrationTest` |
| Re-review an already approved opportunity | Reject the conflicting second decision | `EndToEndWorkflowIntegrationTest` |
| Render without approved visual assets | Reject rendering and do not invoke the renderer | `VideoProductionIntegrationTest` |
| YouTube thumbnail upload fails after the video upload succeeded | Keep the returned YouTube video ID; retry thumbnail setup without uploading a duplicate video | `YouTubePublishingIntegrationTest` |
| Repeat a successful YouTube upload request | Return the existing publication and do not upload twice | `YouTubePublishingIntegrationTest` |
| Attempt public publishing without explicit confirmation | Reject before calling the YouTube provider | `YouTubePublishingIntegrationTest` |

The end-to-end happy path also verifies the state transitions `PENDING → APPROVED` for opportunities, generated media and SEO packaging; video rendering; a mocked OAuth connection; a PRIVATE YouTube upload; and Analytics persistence.

## What this suite does not prove

- YouTube, OpenAI, Pexels and image-provider calls are mocked in CI. No real credentials, paid requests or public uploads are used.
- The renderer is mocked in the workflow integration test. A non-empty output file is verified, but real FFmpeg codec compatibility, audio/video synchronization, duration and visual quality are not.
- The YouTube upload test verifies application orchestration and retry behavior, not YouTube's live processing or playback.
- PostgreSQL 17 is used by the CI application smoke test; most focused integration tests use isolated H2 databases in PostgreSQL compatibility mode.

A separate opt-in sandbox validation should be used before production: real OAuth connection, PRIVATE/UNLISTED upload to a test channel, processing/playback verification, thumbnail verification and Analytics read-back. Public publishing must remain a separately confirmed operator action.

## Local commands

Backend:

```bash
./gradlew test
```

Frontend:

```bash
cd frontend
npm install
npm test
npx playwright install chromium
npm run test:e2e
npm run build
```

A green CI run means all automated gates passed; it is not a claim that paid third-party APIs were called successfully.
