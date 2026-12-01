# React frontend

React + TypeScript + Vite dashboard for the YouTube Trend Intelligence Spring Boot API.

## Requirements
- Node.js 20+
- npm
- Backend running at http://localhost:8080

## Run locally
From the repository root:

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. Vite proxies `/api/*` to the Spring Boot backend at `http://localhost:8080`.

To use a different backend URL during development:

```bash
API_PROXY_TARGET=http://localhost:8081 npm run dev
```

For a same-origin deployment, build with `npm run build` and serve the generated `dist/` directory behind the same host as the API. To use a separately hosted API, set `VITE_API_BASE_URL` at build time and configure CORS on the backend.

## Included workflows
- Channel profile creation and switching
- OpenAI keyword generation
- YouTube video collection
- AI analysis, topic scoring and opportunity generation
- Human approval/rejection of content opportunities
- Script generation and asset-plan creation
- Media Studio for AI image generation, Pexels stock discovery, creator uploads, human media review, FFmpeg rendering, SEO/thumbnail generation and explicit YouTube publishing
- YouTube Analytics dashboard for daily snapshots, reporting-window refresh, feedback generation and report history
- Analytics setup guidance

AI generation, YouTube collection, Pexels search and publishing still require the corresponding backend credentials. The frontend does not call paid providers directly.


### Production pipeline tracker

The Production tab now loads saved scripts for approved opportunities and the asset plans associated with each script. It reports only stages backed by persisted API records; media generation, review, rendering and publishing remain explicitly managed in Media Studio. Use Refresh to reload production history.


### Creator upload review

Media Studio can list creator uploads for the selected asset-plan item, open the stored file through the creator-media content endpoint, and approve or reject each pending upload. The UI refreshes the list after upload and after review. Backend validation remains authoritative: file signatures, MIME type, extension, category, size limits and asset-plan item category must match.


### Render and YouTube delivery status

After a successful render, Media Studio stores the returned video project ID and exposes the rendered MP4 download endpoint. The YouTube publishing panel can retrieve the latest publication record, display privacy/status/error details, and link to the uploaded YouTube video when available. Public publishing still requires an explicit confirmation.


### SEO package review

Media Studio can load saved SEO packaging versions for an asset plan, review title/description/tags, approve or reject a pending package, and select an approved metadata record for YouTube upload. When a package references a thumbnail media ID, the UI can transfer that ID into the generated-media review control.


### Generated media review gallery

Generated images and thumbnails returned by the media-generation APIs appear in a preview gallery with version, prompt, file metadata and review status. Each pending item can be approved or rejected directly; the gallery updates its saved status after review.


### Production-to-Media Studio handoff

After creating an asset plan from a saved script, the Production result provides an “Open in Media Studio” action. The asset plan ID is passed into Media Studio and its generated-media records are loaded automatically, avoiding manual ID copy/paste.
