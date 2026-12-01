# End-to-End Functional QA

## Automated pipeline scenario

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

Mocks are intentional: CI must not call paid OpenAI image generation, YouTube APIs or a host FFmpeg binary. The test verifies application orchestration, persistence, review gates and media hand-off. It does not certify visual quality or actual codec compatibility.

## Downstream integration coverage

Publishing, OAuth token handling, YouTube Analytics collection and feedback report generation have dedicated integration tests:

- `YouTubePublishingIntegrationTest`
- `YouTubeAnalyticsIntegrationTest`
- `YouTubeFeedbackIntegrationTest`

These tests validate their respective APIs and persistence behavior. They do not perform a real OAuth consent flow, upload to a live YouTube channel or request live Analytics data. Those actions require explicit operator credentials and a controlled test channel.

## CI command

Run the complete test suite with:

```bash
gradle test
```

The GitHub Actions QA workflow also performs the PostgreSQL-backed API smoke test. Passing CI proves automated checks succeeded; it does not replace manual verification against external provider accounts.
