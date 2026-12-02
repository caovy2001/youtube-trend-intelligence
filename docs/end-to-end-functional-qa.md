# End-to-End Functional QA

## CI quality gates

Every pull request targeting `main` runs two independent required-to-pass jobs:

- **Frontend:** deterministic mock API tests for HTTP success/errors, empty responses, manual AI text/image handshakes and cancellation, followed by a production TypeScript/Vite build.
- **Backend:** the complete Java test suite with mock external providers, a packaged Spring Boot application, and a PostgreSQL 17-backed startup/API smoke test.

The CI workflow never needs paid provider credentials. External provider calls are replaced with deterministic fixtures/mocks in automated tests.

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

Dedicated backend integration tests cover the YouTube collection, AI analysis, media, publishing, OAuth handling, Analytics collection and feedback reporting workflows. They verify application orchestration, persistence, validation, error handling and provider request/response mapping using mocks.

Mock tests **do not** prove live provider credentials, quotas, account permissions, current API availability, real upload behavior, codec compatibility or visual quality. Live smoke tests must be run separately against explicitly configured sandbox/test accounts and must never publish publicly without operator confirmation.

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
npm run build
```

A green CI run means all automated gates passed; it is not a claim that paid third-party APIs were called successfully.
