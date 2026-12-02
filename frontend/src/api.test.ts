import { afterEach, describe, expect, it, vi } from "vitest";
import { api } from "./api";

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

function response(body: unknown, status = 200): Response {
  return new Response(body === undefined ? null : JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

describe("api client", () => {
  it("returns parsed JSON for a successful response", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(response([{ id: "channel-1" }])));
    await expect(api("/api/channels")).resolves.toEqual([{ id: "channel-1" }]);
    expect(fetch).toHaveBeenCalledWith("/api/channels", expect.objectContaining({
      headers: { "Content-Type": "application/json" },
    }));
  });

  it("returns undefined for HTTP 204", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(response(undefined, 204)));
    await expect(api("/api/channels/channel-1")).resolves.toBeUndefined();
  });

  it("surfaces a structured API error message", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(response({ message: "Channel not found" }, 404)));
    await expect(api("/api/channels/missing")).rejects.toThrow("HTTP 404: Channel not found");
  });

  it("surfaces plain-text API errors when the body is not JSON", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response("Service unavailable", { status: 503 })));
    await expect(api("/api/health")).rejects.toThrow("HTTP 503: Service unavailable");
  });

  it("completes the manual text-AI handshake after HTTP 428", async () => {
    const dispatchEvent = vi.fn((event: CustomEvent) => {
      (event as CustomEvent<{ resolve: (value: { response: string }) => void }>).detail.resolve({ response: "Mocked ChatGPT response" });
      return true;
    });
    vi.stubGlobal("window", { dispatchEvent });
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(response({ taskId: "task-text-1", prompt: "Write a hook", kind: "TEXT" }, 428))
      .mockResolvedValueOnce(response({ accepted: true }))
      .mockResolvedValueOnce(response({ result: "Generated hook" }));
    vi.stubGlobal("fetch", fetchMock);

    await expect(api<{ result: string }>("/api/scripts/generate", { method: "POST" }))
      .resolves.toEqual({ result: "Generated hook" });

    expect(dispatchEvent).toHaveBeenCalledOnce();
    expect(fetchMock).toHaveBeenCalledTimes(3);
    expect(fetchMock.mock.calls[1][0]).toBe("/api/ai/manual/task-text-1");
    expect(JSON.parse(String(fetchMock.mock.calls[1][1]?.body))).toEqual({
      response: "Mocked ChatGPT response",
    });
    expect(fetchMock.mock.calls[2][1]?.headers).toMatchObject({
      "X-Manual-AI-Task": "task-text-1",
    });
  });

  it("uploads a mocked image before retrying a manual image-AI task", async () => {
    const image = new File(["mock-image"], "thumbnail.png", { type: "image/png" });
    const dispatchEvent = vi.fn((event: CustomEvent) => {
      (event as CustomEvent<{ resolve: (value: { file: File }) => void }>).detail.resolve({ file: image });
      return true;
    });
    vi.stubGlobal("window", { dispatchEvent });
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(response({ taskId: "task-image-1", prompt: "Create thumbnail", kind: "IMAGE" }, 428))
      .mockResolvedValueOnce(response({ accepted: true }))
      .mockResolvedValueOnce(response({ result: "thumbnail-ready" }));
    vi.stubGlobal("fetch", fetchMock);

    await expect(api<{ result: string }>("/api/thumbnails", { method: "POST" }))
      .resolves.toEqual({ result: "thumbnail-ready" });

    expect(fetchMock).toHaveBeenCalledTimes(3);
    expect(fetchMock.mock.calls[1][0]).toBe("/api/ai/manual/task-image-1/image");
    expect(fetchMock.mock.calls[1][1]?.body).toBeInstanceOf(FormData);
    expect(fetchMock.mock.calls[2][1]?.headers).toMatchObject({
      "X-Manual-AI-Task": "task-image-1",
    });
  });

  it("fails safely when the manual text task is cancelled", async () => {
    vi.stubGlobal("window", {
      dispatchEvent: (event: CustomEvent) => {
        (event as CustomEvent<{ resolve: (value: Record<string, never>) => void }>).detail.resolve({});
        return true;
      },
    });
    const fetchMock = vi.fn().mockResolvedValueOnce(
      response({ taskId: "task-cancel-1", prompt: "Generate", kind: "TEXT" }, 428),
    );
    vi.stubGlobal("fetch", fetchMock);

    await expect(api("/api/scripts/generate")).rejects.toThrow("Manual ChatGPT operation cancelled");
    expect(fetchMock).toHaveBeenCalledOnce();
  });

  it("does not retry the original request when manual text submission fails", async () => {
    vi.stubGlobal("window", {
      dispatchEvent: (event: CustomEvent) => {
        (event as CustomEvent<{ resolve: (value: { response: string }) => void }>).detail.resolve({ response: "Mock answer" });
        return true;
      },
    });
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(response({ taskId: "task-submit-fail", prompt: "Generate", kind: "TEXT" }, 428))
      .mockResolvedValueOnce(response({ message: "Rejected response" }, 400));
    vi.stubGlobal("fetch", fetchMock);

    await expect(api("/api/scripts/generate")).rejects.toThrow("Could not submit the ChatGPT response");
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it("does not retry an image task when the user cancels the upload", async () => {
    vi.stubGlobal("window", {
      dispatchEvent: (event: CustomEvent) => {
        (event as CustomEvent<{ resolve: (value: Record<string, never>) => void }>).detail.resolve({});
        return true;
      },
    });
    const fetchMock = vi.fn().mockResolvedValueOnce(
      response({ taskId: "task-image-cancel", prompt: "Create an image", kind: "IMAGE" }, 428),
    );
    vi.stubGlobal("fetch", fetchMock);

    await expect(api("/api/thumbnails")).rejects.toThrow("Manual image generation cancelled");
    expect(fetchMock).toHaveBeenCalledOnce();
  });

  it("surfaces a failed retry after a successful manual text submission", async () => {
    vi.stubGlobal("window", {
      dispatchEvent: (event: CustomEvent) => {
        (event as CustomEvent<{ resolve: (value: { response: string }) => void }>).detail.resolve({ response: "Mock answer" });
        return true;
      },
    });
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(response({ taskId: "task-retry-fail", prompt: "Generate", kind: "TEXT" }, 428))
      .mockResolvedValueOnce(response({ accepted: true }))
      .mockResolvedValueOnce(response({ message: "Provider timeout" }, 504));
    vi.stubGlobal("fetch", fetchMock);

    await expect(api("/api/scripts/generate")).rejects.toThrow("HTTP 504: Provider timeout");
    expect(fetchMock).toHaveBeenCalledTimes(3);
  });

});