export const API_BASE = import.meta.env.VITE_API_BASE_URL || "";
type ManualAiRequest = { taskId:string; prompt:string; resolve:(response:string)=>void };
export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const send = (taskId?:string) => fetch(API_BASE + path, {
    ...init,
    headers: { ...(init.body instanceof FormData ? {} : { "Content-Type": "application/json" }), ...init.headers, ...(taskId ? { "X-Manual-AI-Task":taskId } : {}) },
  });
  let response = await send();
  if (response.status === 428) {
    const task = await response.json() as {taskId:string;prompt:string};
    const answer = await new Promise<string>((resolve) => {
      window.dispatchEvent(new CustomEvent<ManualAiRequest>("manual-ai-request", {detail:{...task,resolve}}));
    });
    if (!answer) throw new Error("Manual ChatGPT operation cancelled.");
    const submitted = await fetch(API_BASE + "/api/ai/manual/" + encodeURIComponent(task.taskId), {
      method:"POST", headers:{"Content-Type":"application/json"}, body:JSON.stringify({response:answer}),
    });
    if (!submitted.ok) throw new Error("Could not submit the ChatGPT response. Please try again.");
    response = await send(task.taskId);
  }
  if (!response.ok) {
    const body = await response.text();
    let message = body || response.statusText;
    try { const parsed = JSON.parse(body); message = parsed.message || parsed.error || message; } catch { /* keep response text */ }
    throw new Error(`HTTP ${response.status}: ${message}`);
  }
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}
export type Channel = { id:string; name:string; niche:string; description?:string; targetLanguage:string; targetMarket:string; contentPillars:string[]; videoFormats:string[] };
export type Keyword = { id?:string; text:string; type:string; active?:boolean };
export type Video = { id:string; youtubeVideoId:string; title:string; channelTitle:string; thumbnailUrl?:string; videoUrl?:string; viewCount:number; likeCount:number; commentCount:number; viewsPerDay:number; engagementRate:number; opportunityScore:number; matchedKeyword?:string; publishedAt?:string };
export type Opportunity = { id:string; title:string; rationale:string; suggestedHook:string; suggestedAngle:string; score:number; reviewStatus:string; collectedVideoId:string; reviewNote?:string };
export type CollectionRun = { id:string; status:string; roundsExecuted:number; keywordsSearched:number; videosFound:number; videosQualified:number; startedAt?:string; completedAt?:string; failureReason?:string };
