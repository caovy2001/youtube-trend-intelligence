import { expect, test, type Page } from "@playwright/test";

type MockState = {
  channels: Array<Record<string, unknown>>;
  keywords: Array<Record<string, unknown>>;
  opportunities: Array<Record<string, unknown>>;
  scripts: Array<Record<string, unknown>>;
  requests: Array<{ method: string; path: string; body?: Record<string, unknown> }>;
};

const initialOpportunity = () => ({
  id: "opportunity-1",
  title: "How AI Agents Will Change Everyday Work",
  rationale: "Strong viewer interest and a clear practical angle.",
  suggestedHook: "Your next coworker may be an AI agent.",
  suggestedAngle: "Practical examples for beginners",
  score: 87,
  reviewStatus: "PENDING",
  collectedVideoId: "video-1",
});

async function mockApi(page: Page, withChannel = true): Promise<MockState> {
  const state: MockState = {
    channels: withChannel ? [{
      id: "channel-1", name: "AI Explained", niche: "AI & Technology",
      targetLanguage: "Vietnamese", targetMarket: "Vietnam",
      contentPillars: ["AI", "Technology"], videoFormats: ["LONG_FORM"],
    }] : [],
    keywords: [],
    opportunities: withChannel ? [initialOpportunity()] : [],
    scripts: [],
    requests: [],
  };

  await page.route("**/api/**", async route => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    const method = request.method();
    let body: Record<string, unknown> | undefined;
    try { body = request.postDataJSON() as Record<string, unknown> | undefined; } catch { /* no JSON body */ }
    state.requests.push({ method, path, body });

    const json = (data: unknown, status = 200) => route.fulfill({
      status, contentType: "application/json", body: JSON.stringify(data),
    });

    if (path === "/api/channels" && method === "GET") return json(state.channels);
    if (path === "/api/channels" && method === "POST") {
      const channel = {
        id: "channel-created", name: body?.name, niche: body?.niche,
        targetLanguage: body?.targetLanguage, targetMarket: body?.targetMarket,
        contentPillars: body?.contentPillars, videoFormats: body?.videoFormats,
      };
      state.channels.push(channel);
      return json(channel, 201);
    }
    if (path.endsWith("/keywords") && method === "GET") return json(state.keywords);
    if (path.endsWith("/collected-videos")) return json([]);
    if (path.endsWith("/opportunities") && method === "GET") return json(state.opportunities);
    if (path.endsWith("/keywords/generate") && method === "POST") {
      state.keywords = [
        { id: "keyword-1", text: "AI agents for beginners", type: "RELATED" },
        { id: "keyword-2", text: "How AI agents work", type: "QUESTION" },
      ];
      return json(state.keywords);
    }
    if (/^\/api\/opportunities\/[^/]+\/review$/.test(path) && method === "POST") {
      const opportunity = state.opportunities.find(item => item.id === path.split("/")[3]);
      if (opportunity) {
        opportunity.reviewStatus = body?.status;
        opportunity.reviewNote = body?.note;
      }
      return json(opportunity ?? {});
    }
    if (/^\/api\/opportunities\/[^/]+\/scripts$/.test(path) && method === "POST") {
      const script = {
        id: "script-1", title: "AI Agents: A Beginner's Guide",
        version: 1, format: body?.format, status: "DRAFT",
      };
      state.scripts = [script];
      return json(script, 201);
    }
    if (path === "/api/opportunities/opportunity-1/scripts" && method === "GET") return json(state.scripts);
    if (path === "/api/scripts/script-1/asset-plans" && method === "GET") return json([]);
    return json({ message: `Unexpected mocked request: ${method} ${path}` }, 404);
  });

  return state;
}

test("creates a channel from the onboarding modal", async ({ page }) => {
  const state = await mockApi(page, false);
  await page.goto("/");

  await expect(page.getByRole("heading", { name: /good to see you/i })).toBeVisible();
  await page.getByRole("button", { name: /new channel/i }).click();
  await page.getByRole("textbox", { name: "Channel name" }).fill("AI Daily Vietnam");
  await page.getByRole("textbox", { name: "Content niche" }).fill("AI & Technology");
  await page.getByRole("textbox", { name: "Description" }).fill("Practical AI explained in Vietnamese.");
  await page.getByRole("button", { name: /create channel/i }).click();

  await expect(page.getByLabel("Select channel")).toHaveValue("channel-created");
  await expect(page.getByText("Channel created successfully.")).toBeVisible();
  expect(state.requests.some(request =>
    request.method === "POST" && request.path === "/api/channels" &&
    request.body?.name === "AI Daily Vietnam",
  )).toBeTruthy();
});

test("generates and displays keyword ideas", async ({ page }) => {
  const state = await mockApi(page);
  await page.goto("/");
  await page.locator("nav").getByRole("button", { name: "Research" }).click();

  await page.getByPlaceholder(/e.g. AI agents/i).fill("AI");
  await page.getByRole("button", { name: /generate ideas/i }).click();

  await expect(page.getByText("AI agents for beginners")).toBeVisible();
  await expect(page.getByText("How AI agents work")).toBeVisible();
  expect(state.requests.some(request =>
    request.method === "POST" && request.path === "/api/channels/channel-1/keywords/generate",
  )).toBeTruthy();
});

test("approves an opportunity and generates its script", async ({ page }) => {
  const state = await mockApi(page);
  await page.goto("/");
  await page.getByRole("button", { name: "Opportunities" }).click();

  await expect(page.getByRole("heading", { name: "How AI Agents Will Change Everyday Work" })).toBeVisible();
  await page.getByPlaceholder(/add a review note/i).fill("Good fit for the Vietnamese audience.");
  await page.getByRole("button", { name: "Approve", exact: true }).click();

  await expect(page.getByText("APPROVED", { exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: /generate script/i })).toBeVisible();
  await page.getByRole("button", { name: /generate script/i }).click();
  await expect(page.getByText("Script draft generated.")).toBeVisible();
  await page.locator("nav").getByRole("button", { name: "Production" }).click();
  await expect(page.getByText("AI Agents: A Beginner's Guide", { exact: true })).toBeVisible();

  expect(state.requests.some(request =>
    request.method === "POST" && request.path === "/api/opportunities/opportunity-1/review" &&
    request.body?.status === "APPROVED" &&
    request.body?.note === "Good fit for the Vietnamese audience.",
  )).toBeTruthy();
  expect(state.requests.some(request =>
    request.method === "POST" && request.path === "/api/opportunities/opportunity-1/scripts",
  )).toBeTruthy();
});


test("completes the manual ChatGPT text handoff in the browser", async ({ page }) => {
  const state = await mockApi(page);
  let scriptAttempts = 0;
  await page.route("**/api/opportunities/opportunity-1/scripts", async route => {
    scriptAttempts += 1;
    if (scriptAttempts === 1) {
      return route.fulfill({
        status: 428,
        contentType: "application/json",
        body: JSON.stringify({ taskId: "manual-e2e-1", prompt: "Write a beginner-friendly video script", kind: "TEXT" }),
      });
    }
    return route.fallback();
  });
  await page.route("**/api/ai/manual/manual-e2e-1", async route => {
    expect(route.request().method()).toBe("POST");
    expect(route.request().postDataJSON()).toEqual({ response: "A complete mocked ChatGPT script." });
    return route.fulfill({ status: 200, contentType: "application/json", body: JSON.stringify({ accepted: true }) });
  });

  await page.goto("/");
  await page.getByRole("button", { name: "Opportunities" }).click();
  await page.getByRole("button", { name: "Approve", exact: true }).click();
  await expect(page.getByText("APPROVED", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: /generate script/i }).click();

  await expect(page.getByRole("heading", { name: "AI response required" })).toBeVisible();
  await expect(page.locator(".manual-prompt")).toHaveValue("Write a beginner-friendly video script");
  await page.getByLabel("ChatGPT response").fill("A complete mocked ChatGPT script.");
  await page.getByRole("button", { name: "Submit response" }).click();

  await expect(page.getByText("Script draft generated.")).toBeVisible();
  expect(scriptAttempts).toBe(2);
  expect(state.requests.some(request => request.path === "/api/ai/manual/manual-e2e-1")).toBeFalsy();
});
