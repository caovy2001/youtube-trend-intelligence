import { useState } from "react";
import { api } from "./api";
import { Activity, BarChart3, Check, Clock3, FileBarChart, Loader2, RefreshCw, Sparkles, TrendingUp } from "lucide-react";
type Data=Record<string,unknown>;
const msg=(e:unknown)=>e instanceof Error?e.message:"Request failed";
const val=(v:unknown)=>v==null?"—":typeof v==="number"?new Intl.NumberFormat("en-US",{maximumFractionDigits:1}).format(v):String(v);
function iso(d:Date){return d.toISOString().slice(0,10)}
const today=new Date();
const endDefault=iso(new Date(today.getTime()-3*86400000));
const startDefault=iso(new Date(today.getTime()-17*86400000));

export default function AnalyticsDashboard(){
 const [projectId,setProjectId]=useState("");
 const [start,setStart]=useState(startDefault);
 const [end,setEnd]=useState(endDefault);
 const [analytics,setAnalytics]=useState<unknown>(null);
 const [feedback,setFeedback]=useState<unknown>(null);
 const [history,setHistory]=useState<unknown[]>([]);
 const [busy,setBusy]=useState("");
 const [error,setError]=useState("");
 const [notice,setNotice]=useState("");
 const run=async(key:string,fn:()=>Promise<unknown>,success?:string)=>{
  setBusy(key);setError("");setNotice("");
  try{const r=await fn();if(success)setNotice(success);return r}catch(e){setError(msg(e));return null}finally{setBusy("")}
 };
 const refresh=async()=>{
  if(!projectId.trim())return setError("Enter a video project ID.");
  const r=await run("refresh",()=>api(`/api/youtube/video-projects/${encodeURIComponent(projectId)}/analytics/refresh?startDate=${start}&endDate=${end}`,{method:"POST"}),"Analytics refresh completed.");
  if(r!==null) await loadAnalytics();
 };
 const loadAnalytics=async()=>{
  if(!projectId.trim())return setError("Enter a video project ID.");
  const r=await run("load",()=>api(`/api/youtube/video-projects/${encodeURIComponent(projectId)}/analytics`));
  if(r!==null)setAnalytics(r);
 };
 const generateFeedback=async()=>{
  if(!projectId.trim())return setError("Enter a video project ID.");
  const r=await run("feedback",()=>api(`/api/youtube/video-projects/${encodeURIComponent(projectId)}/feedback`,{method:"POST"}),"Feedback report generated.");
  if(r!==null)setFeedback(r);
 };
 const loadFeedback=async()=>{
  if(!projectId.trim())return setError("Enter a video project ID.");
  const r=await run("feedback-load",()=>api(`/api/youtube/video-projects/${encodeURIComponent(projectId)}/feedback`));
  if(r!==null)setFeedback(r);
 };
 const loadHistory=async()=>{
  if(!projectId.trim())return setError("Enter a video project ID.");
  const r=await run("history",()=>api<unknown[]>(`/api/youtube/video-projects/${encodeURIComponent(projectId)}/feedback/history`));
  if(Array.isArray(r))setHistory(r);
 };
 const rows=Array.isArray(analytics)?analytics:(analytics&&typeof analytics==="object"&&Array.isArray((analytics as Data).snapshots)?(analytics as Data).snapshots as unknown[]:[]);
 const report=feedback&&typeof feedback==="object"?feedback as Data:null;
 const metrics=[
  {label:"Views",keys:["views"],icon:TrendingUp},
  {label:"Watch time (minutes)",keys:["estimatedMinutesWatched","watchTimeMinutes"],icon:Clock3},
  {label:"Average view duration",keys:["averageViewDuration","averageViewDurationSeconds"],icon:Activity},
  {label:"Net subscribers",keys:["subscribersGained","netSubscribers"],icon:BarChart3}
 ];
 return <div className="analytics-dashboard">
  {error&&<div className="alert error">{error}<button onClick={()=>setError("")}>Dismiss</button></div>}
  {notice&&<div className="alert success"><Check size={14}/>{notice}<button onClick={()=>setNotice("")}>Dismiss</button></div>}
  <section className="panel"><div className="panel-heading"><div><h2>Video performance</h2><p>Refresh stored daily metrics from the official YouTube Analytics API.</p></div><span className="ai-chip">YOUTUBE ANALYTICS</span></div>
   <div className="media-form-grid"><label>Video project ID<input value={projectId} onChange={e=>setProjectId(e.target.value)} placeholder="Paste videoProjectId"/></label><label>Reporting window end date<input type="date" value={end} onChange={e=>setEnd(e.target.value)}/></label><label>Reporting window start date<input type="date" value={start} onChange={e=>setStart(e.target.value)}/></label></div>
   <p className="analytics-note">YouTube Analytics data has a typical 48–72 hour delay. The default end date is three days ago. Maximum refresh range: 365 days.</p>
   <div className="inline-actions"><button className="primary" onClick={refresh} disabled={!projectId||!!busy||start>end}>{busy==="refresh"?<Loader2 className="spin" size={14}/>:<RefreshCw size={14}/>} Refresh daily metrics</button><button className="secondary" onClick={loadAnalytics} disabled={!projectId||!!busy}>Load snapshots</button></div>
  </section>
  <section className="panel"><div className="panel-heading"><div><h2>Daily snapshots</h2><p>Stored metrics returned by the backend. No metrics are inferred.</p></div><span className="count-pill">{rows.length} records</span></div>
   {rows.length>0?<div className="table-wrap"><table><thead><tr><th>DATE</th><th>VIEWS</th><th>WATCH MIN.</th><th>AVG. VIEW DURATION</th><th>LIKES</th><th>COMMENTS</th><th>SHARES</th></tr></thead><tbody>{rows.map((raw,i)=>{const r=(raw||{}) as Data;return <tr key={String(r.id??r.date??i)}><td>{val(r.date)}</td><td>{val(r.views)}</td><td>{val(r.estimatedMinutesWatched)}</td><td>{val(r.averageViewDuration)}</td><td>{val(r.likes)}</td><td>{val(r.comments)}</td><td>{val(r.shares)}</td></tr>})}</tbody></table></div>:<div className="empty-state"><div><BarChart3 size={22}/></div><b>No analytics snapshots loaded</b><p>Enter a project ID and refresh the reporting window after YouTube OAuth is connected with analytics read permission.</p></div>}
  </section>
  <section className="panel"><div className="panel-heading"><div><h2>Performance feedback</h2><p>Compare the latest seven reporting days with the previous seven days.</p></div><span className="ai-chip"><Sparkles size={13}/> EVIDENCE-BASED</span></div>
   <div className="inline-actions"><button className="primary" onClick={generateFeedback} disabled={!projectId||!!busy}>{busy==="feedback"?<Loader2 className="spin" size={14}/>:<Sparkles size={14}/>} Generate feedback</button><button className="secondary" onClick={loadFeedback} disabled={!projectId||!!busy}>Load latest report</button><button className="secondary" onClick={loadHistory} disabled={!projectId||!!busy}>View report history</button></div>
   {report?<div className="feedback-report"><div className="feedback-status"><span className="status">{val(report.status||report.reportStatus||"REPORT")}</span><small>{val(report.generatedAt||report.createdAt)}</small></div><pre className="api-result">{JSON.stringify(report,null,2)}</pre></div>:<div className="empty-state"><div><FileBarChart size={22}/></div><b>No feedback report loaded</b><p>At least three reporting days are needed in each seven-day comparison window for a READY report.</p></div>}
   {history.length>0&&<div className="history-list">{history.map((r,i)=><div className="stock-row" key={i}><div><b>Feedback report {history.length-i}</b><span>{val((r as Data)?.status)} · {val((r as Data)?.generatedAt||(r as Data)?.createdAt)}</span></div><span className="muted">{val((r as Data)?.id)}</span></div>)}</div>}
  </section>
  <div className="analytics-disclaimer"><Activity size={15}/> Feedback is advisory and based on stored snapshots only. It does not auto-edit scripts, thumbnails, SEO metadata or publishing settings. Organic thumbnail impressions and CTR are not available in this MVP.</div>
 </div>;
}
