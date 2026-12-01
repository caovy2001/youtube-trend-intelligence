export const API_BASE = import.meta.env.VITE_API_BASE_URL || "";
export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await fetch(API_BASE + path, {
    ...init,
    headers: { ...(init.body instanceof FormData ? {} : { "Content-Type": "application/json" }), ...init.headers },
  });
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
