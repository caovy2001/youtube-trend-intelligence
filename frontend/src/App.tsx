import { useCallback, useEffect, useMemo, useState } from "react";
import { Activity, ArrowDownRight, ArrowUpRight, BarChart3, Bell, Check, ChevronDown, CircleHelp, Clapperboard, Compass, FileText, Film, Gauge, LayoutDashboard, Loader2, Menu, Plus, Search, Settings2, Sparkles, Target, TrendingUp, Video, WandSparkles, X } from "lucide-react";
import { api, type Channel, type CollectionRun, type Keyword, type Opportunity, type Video as CollectedVideo } from "./api";
import MediaStudio from "./MediaStudio";
import AnalyticsDashboard from "./AnalyticsDashboard";
import ProductionTracker from "./ProductionTracker";

type Tab = "overview" | "research" | "opportunities" | "production" | "media" | "analytics";
const nav: {id:Tab; label:string; icon:typeof LayoutDashboard}[] = [
  {id:"overview",label:"Overview",icon:LayoutDashboard},{id:"research",label:"Research",icon:Compass},
  {id:"opportunities",label:"Opportunities",icon:Target},{id:"production",label:"Production",icon:Clapperboard},{id:"media",label:"Media Studio",icon:Film},{id:"analytics",label:"Analytics",icon:BarChart3}
];
const fmt = (n?:number) => new Intl.NumberFormat("en-US",{notation:n && n>=10000?"compact":"standard",maximumFractionDigits:1}).format(n || 0);
const date = (s?:string) => s ? new Date(s).toLocaleDateString() : "—";
const errText = (e:unknown) => e instanceof Error ? e.message : "Something went wrong";

export default function App() {
  const [tab,setTab] = useState<Tab>("overview");
  const [channels,setChannels] = useState<Channel[]>([]);
  const [channelId,setChannelId] = useState("");
  const [keywords,setKeywords] = useState<Keyword[]>([]);
  const [videos,setVideos] = useState<CollectedVideo[]>([]);
  const [opportunities,setOpportunities] = useState<Opportunity[]>([]);
  const [runs,setRuns] = useState<CollectionRun[]>([]);
  const [busy,setBusy] = useState("");
  const [error,setError] = useState("");
  const [notice,setNotice] = useState("");
  const [search,setSearch] = useState("");
  const [filter,setFilter] = useState("ALL");
  const [seed,setSeed] = useState("");
  const [showChannel,setShowChannel] = useState(false);
  const [channelForm,setChannelForm] = useState({name:"",niche:"",description:"",targetLanguage:"English",targetMarket:"Global",pillars:"Technology, AI",formats:["LONG_FORM","SHORTS"]});
  const [reviewNotes,setReviewNotes] = useState<Record<string,string>>({});
  const [scriptFormat,setScriptFormat] = useState("LONG_FORM");
  const [productionResult,setProductionResult] = useState<Record<string,unknown>|null>(null);
  const [selectedOpportunity,setSelectedOpportunity] = useState("");
  const [selectedAssetPlanId,setSelectedAssetPlanId] = useState("");
  const [manualAi,setManualAi] = useState<{taskId:string;prompt:string;kind:"TEXT"|"IMAGE";resolve:(payload:{response?:string;file?:File})=>void}|null>(null);
  const [manualAnswer,setManualAnswer] = useState("");
  const [manualImage,setManualImage] = useState<File|null>(null);

  const selectedChannel = channels.find(c=>c.id===channelId);
  const refresh = useCallback(async (id:string) => {
    if (!id) return;
    const [kw,vid,opp] = await Promise.all([
      api<Keyword[]>(`/api/channels/${id}/keywords`),
      api<CollectedVideo[]>(`/api/channels/${id}/collected-videos`),
      api<Opportunity[]>(`/api/channels/${id}/opportunities`)
    ]);
    setKeywords(kw); setVideos(vid); setOpportunities(opp);
  },[]);
  const load = useCallback(async () => {
    setError("");
    try {
      const list = await api<Channel[]>("/api/channels");
      setChannels(list);
      const active = channelId && list.some(c=>c.id===channelId) ? channelId : list[0]?.id || "";
      setChannelId(active);
      if (active) await refresh(active);
      else { setKeywords([]); setVideos([]); setOpportunities([]); }
    } catch(e) { setError(errText(e)); }
  },[channelId,refresh]);
  useEffect(()=>{ void load(); },[]);
  useEffect(()=>{ const handler=(event:Event)=>{ const detail=(event as CustomEvent<{taskId:string;prompt:string;kind?:"TEXT"|"IMAGE";resolve:(payload:{response?:string;file?:File})=>void}>).detail; setManualAnswer(""); setManualImage(null); setManualAi({...detail,kind:detail.kind||"TEXT"}); }; window.addEventListener("manual-ai-request",handler); return ()=>window.removeEventListener("manual-ai-request",handler); },[]);
  useEffect(()=>{ if(channelId) void refresh(channelId).catch(e=>setError(errText(e))); },[channelId,refresh]);
  const runAction = async (key:string, action:()=>Promise<void>, success?:string) => {
    setBusy(key); setError(""); setNotice("");
    try { await action(); if(success) setNotice(success); }
    catch(e) { setError(errText(e)); }
    finally { setBusy(""); }
  };
  const createChannel = () => runAction("channel",async()=>{
    const payload = {name:channelForm.name,niche:channelForm.niche,description:channelForm.description,targetAgeMin:18,targetAgeMax:35,targetLanguage:channelForm.targetLanguage,targetMarket:channelForm.targetMarket,targetDurationMin:8,targetDurationMax:15,contentPillars:channelForm.pillars.split(",").map(x=>x.trim()).filter(Boolean),videoFormats:channelForm.formats};
    const created = await api<Channel>("/api/channels",{method:"POST",body:JSON.stringify(payload)});
    const list = await api<Channel[]>("/api/channels"); setChannels(list); setChannelId(created.id); setShowChannel(false);
  },"Channel created successfully.");
  const generateKeywords = () => runAction("keywords",async()=>{
    const seeds = seed.split(",").map(x=>x.trim()).filter(Boolean);
    if(!seeds.length) throw new Error("Enter at least one seed keyword.");
    const generated = await api<Keyword[]>(`/api/channels/${channelId}/keywords/generate`,{method:"POST",body:JSON.stringify({seedKeywords:seeds,maxResults:20})});
    setKeywords(generated); setSeed("");
  },"Keyword ideas generated.");
  const collect = () => runAction("collect",async()=>{
    const r = await api<CollectionRun>(`/api/channels/${channelId}/collection-runs`,{method:"POST"});
    setRuns(old=>[r,...old]); await refresh(channelId);
  },"YouTube collection finished.");
  const processRun = (run:CollectionRun) => runAction("pipeline",async()=>{
    let analyzed: unknown[];
    do { analyzed = await api<unknown[]>(`/api/collection-runs/${run.id}/analysis`,{method:"POST"}); } while (analyzed.length > 0);
    await api(`/api/collection-runs/${run.id}/topic-scores`,{method:"POST"});
    await api(`/api/collection-runs/${run.id}/opportunities?minScore=50`,{method:"POST"});
    await refresh(channelId);
  },"AI analysis and opportunity scoring completed.");
  const review = (id:string,status:"APPROVED"|"REJECTED") => runAction("review-"+id,async()=>{
    await api(`/api/opportunities/${id}/review`,{method:"POST",body:JSON.stringify({status,note:reviewNotes[id]||""})});
    await refresh(channelId);
  },`Opportunity ${status.toLowerCase()}.`);
  const generateScript = (id:string) => runAction("script-"+id,async()=>{
    const script = await api<Record<string,unknown>>(`/api/opportunities/${id}/scripts`,{method:"POST",body:JSON.stringify({format:scriptFormat})});
    setProductionResult(script); setSelectedOpportunity(id);
  },"Script draft generated.");
  const createAssetPlan = (scriptId:string) => runAction("asset-"+scriptId,async()=>{
    const plan = await api<Record<string,unknown>>(`/api/scripts/${scriptId}/asset-plans`,{method:"POST"});
    setProductionResult(plan);
    if(typeof plan.id==="string") setSelectedAssetPlanId(plan.id);
  },"Asset plan created.");
  const filteredOpps = useMemo(()=>opportunities.filter(o=>(filter==="ALL"||o.reviewStatus===filter)&&(`${o.title} ${o.rationale}`).toLowerCase().includes(search.toLowerCase())),[opportunities,filter,search]);
  const approved = opportunities.filter(o=>o.reviewStatus==="APPROVED").length;
  const avgScore = opportunities.length ? opportunities.reduce((a,o)=>a+o.score,0)/opportunities.length : 0;
  const topVideos = [...videos].sort((a,b)=>b.opportunityScore-a.opportunityScore).slice(0,5);

  return <div className="app-shell">
    <aside className="sidebar">
      <div className="brand"><div className="brand-mark"><Activity size={21}/></div><div><strong>YT Intelligence</strong><span>CREATOR WORKSPACE</span></div></div>
      <div className="workspace-label">WORKSPACE</div>
      <div className="channel-picker"><div className="channel-avatar">{selectedChannel?.name?.slice(0,1)||"Y"}</div><div className="channel-meta"><select aria-label="Select channel" value={channelId} onChange={e=>setChannelId(e.target.value)}><option value="">No channel selected</option>{channels.map(c=><option value={c.id} key={c.id}>{c.name}</option>)}</select><span>{selectedChannel?.niche||"Create a channel to begin"}</span></div><ChevronDown size={15}/></div>
      <button className="new-channel" onClick={()=>setShowChannel(true)}><Plus size={16}/> New channel</button>
      <div className="workspace-label nav-label">MENU</div>
      <nav>{nav.map(item=><button key={item.id} className={tab===item.id?"nav-item active":"nav-item"} onClick={()=>setTab(item.id)}><item.icon size={18}/><span>{item.label}</span>{item.id==="opportunities"&&opportunities.length>0&&<em>{opportunities.length}</em>}</button>)}</nav>
      <div className="sidebar-bottom"><div className="help-card"><div className="help-icon"><CircleHelp size={17}/></div><b>Need a hand?</b><p>Explore the workflow guide and API setup.</p><a href="https://github.com/caovy2001/youtube-trend-intelligence" target="_blank" rel="noreferrer">View documentation ↗</a></div><div className="profile"><div className="profile-avatar">V</div><div><b>Creator</b><span>Personal workspace</span></div><Settings2 size={17}/></div></div>
    </aside>
    <main className="main">
      <header className="topbar"><div className="breadcrumb"><span>Workspace</span><b>/</b><strong>{nav.find(n=>n.id===tab)?.label}</strong></div><div className="top-actions"><div className="api-status"><i/> API workspace</div><button className="icon-button" aria-label="Notifications"><Bell size={18}/></button><div className="mini-avatar">V</div></div></header>
      <div className="content">
        {error&&<div className="alert error"><X size={16}/><span>{error}</span><button onClick={()=>setError("")}>Dismiss</button></div>}
        {notice&&<div className="alert success"><Check size={16}/><span>{notice}</span><button onClick={()=>setNotice("")}>Dismiss</button></div>}
        {tab==="overview"&&<><div className="page-heading"><div><div className="eyebrow">YOUR CHANNEL AT A GLANCE</div><h1>Good to see you<span className="accent">.</span></h1><p>Turn YouTube signals into your next great video idea.</p></div><button className="primary" onClick={collect} disabled={!channelId||!!busy}><span>{busy==="collect"?<Loader2 className="spin" size={16}/>:<Search size={16}/>}</span> Discover videos</button></div>
          <div className="stats-grid">
            <Stat icon={Video} label="Videos collected" value={fmt(videos.length)} hint="From YouTube Data API" tone="blue"/>
            <Stat icon={Sparkles} label="Content opportunities" value={fmt(opportunities.length)} hint={`${approved} approved for production`} tone="violet"/>
            <Stat icon={Target} label="Average opportunity score" value={avgScore.toFixed(1)} hint="Out of 100 · current backlog" tone="orange"/>
            <Stat icon={TrendingUp} label="Research keywords" value={fmt(keywords.length)} hint="Saved for this channel" tone="green"/>
          </div>
          <div className="section-grid"><section className="panel wide"><div className="panel-heading"><div><h2>Top opportunities</h2><p>Highest-scoring topics from your research</p></div><button className="text-button" onClick={()=>setTab("opportunities")}>View all <ArrowUpRight size={14}/></button></div><OpportunityTable items={opportunities.slice().sort((a,b)=>b.score-a.score).slice(0,5)} onSelect={id=>{setSelectedOpportunity(id);setTab("opportunities");}}/></section>
          <section className="panel"><div className="panel-heading"><div><h2>Research activity</h2><p>Latest collection runs</p></div><span className="live-dot">LIVE</span></div>{runs.length===0?<Empty icon={Activity} title="No recent activity" text="Run your first YouTube discovery to populate this timeline."/>:<div className="run-list">{runs.slice(0,5).map(r=><div className="run-row" key={r.id}><div className="run-icon"><Search size={15}/></div><div className="run-info"><b>Video discovery</b><span>{date(r.startedAt)} · {r.keywordsSearched} keywords</span></div><Status value={r.status}/></div>)}</div>}</section></div>
          <section className="panel"><div className="panel-heading"><div><h2>Videos gaining traction</h2><p>Ranked by the project's opportunity score</p></div><button className="text-button" onClick={()=>setTab("research")}>Explore research <ArrowUpRight size={14}/></button></div><VideoGrid videos={topVideos}/></section>
        </>}
        {tab==="research"&&<><div className="page-heading"><div><div className="eyebrow">DISCOVER WHAT'S WORKING</div><h1>Research <span className="accent">lab.</span></h1><p>Find promising topics from public YouTube video signals.</p></div><button className="primary" onClick={collect} disabled={!channelId||!!busy}>{busy==="collect"?<Loader2 className="spin" size={16}/>:<Search size={16}/>} Run discovery</button></div>
          <section className="panel keyword-panel"><div className="panel-heading"><div><h2>Keyword explorer</h2><p>Expand seed ideas with OpenAI and save them to your channel.</p></div><span className="ai-chip"><Sparkles size={13}/> OPENAI</span></div><div className="keyword-form"><input value={seed} onChange={e=>setSeed(e.target.value)} placeholder="e.g. AI agents, future technology, space exploration" onKeyDown={e=>e.key==="Enter"&&generateKeywords()}/><button className="primary" onClick={generateKeywords} disabled={!channelId||!!busy}>{busy==="keywords"?<Loader2 className="spin" size={15}/>:<WandSparkles size={15}/>} Generate ideas</button></div><div className="keyword-chips">{keywords.map((k,i)=><span className="keyword-chip" key={k.id||i}>{k.text}<small>{k.type}</small></span>)}{!keywords.length&&<p className="muted">Your saved keywords will appear here.</p>}</div></section>
          <section className="panel"><div className="panel-heading"><div><h2>Collected videos</h2><p>{videos.length} public videos · sorted by opportunity score</p></div><div className="search-field"><Search size={15}/><input placeholder="Search videos..." value={search} onChange={e=>setSearch(e.target.value)}/></div></div><VideoGrid videos={videos.filter(v=>v.title.toLowerCase().includes(search.toLowerCase()))}/></section>
          {runs.length>0&&<section className="panel"><div className="panel-heading"><div><h2>Collection runs</h2><p>Continue the research pipeline after discovery.</p></div></div>{runs.map(r=><div className="collection-row" key={r.id}><div><b>{r.videosFound} videos found</b><span>{r.keywordsSearched} keywords · {r.roundsExecuted} rounds · {r.videosQualified} qualified</span></div><Status value={r.status}/><button className="secondary" onClick={()=>processRun(r)} disabled={!!busy||r.status==="FAILED"}>{busy==="pipeline"?"Processing…":"Analyze & score"} <ArrowUpRight size={14}/></button></div>)}</section>}
        </>}
        {tab==="opportunities"&&<><div className="page-heading"><div><div className="eyebrow">DECIDE WHAT TO MAKE NEXT</div><h1>Content <span className="accent">backlog.</span></h1><p>Review AI-assisted topic ideas. Your approval is required before production.</p></div><div className="count-pill"><Target size={15}/>{opportunities.length} opportunities</div></div><div className="filter-bar"><div className="search-field"><Search size={15}/><input placeholder="Search opportunities..." value={search} onChange={e=>setSearch(e.target.value)}/></div><div className="filters">{["ALL","PENDING","APPROVED","REJECTED"].map(f=><button key={f} className={filter===f?"filter active":"filter"} onClick={()=>setFilter(f)}>{f==="ALL"?"All":f[0]+f.slice(1).toLowerCase()}</button>)}</div></div>
          <div className="opportunity-list">{filteredOpps.map(o=><article className="opportunity-card" key={o.id}><div className="score-ring"><strong>{Math.round(o.score)}</strong><span>SCORE</span></div><div className="opp-content"><div className="opp-title-row"><h3>{o.title}</h3><Status value={o.reviewStatus}/></div><p>{o.rationale}</p><div className="insight-row"><span><b>Hook</b> {o.suggestedHook||"—"}</span><span><b>Angle</b> {o.suggestedAngle||"—"}</span></div>{o.reviewNote&&<div className="review-note">Review note: {o.reviewNote}</div>}{o.reviewStatus==="PENDING"&&<div className="review-actions"><input placeholder="Add a review note (optional)" value={reviewNotes[o.id]||""} onChange={e=>setReviewNotes(s=>({...s,[o.id]:e.target.value}))}/><button className="approve" onClick={()=>review(o.id,"APPROVED")} disabled={!!busy}><Check size={14}/> Approve</button><button className="reject" onClick={()=>review(o.id,"REJECTED")} disabled={!!busy}><X size={14}/> Reject</button></div>}{o.reviewStatus==="APPROVED"&&<div className="review-actions"><select value={scriptFormat} onChange={e=>setScriptFormat(e.target.value)}><option value="LONG_FORM">Long-form</option><option value="SHORTS">Shorts</option></select><button className="primary small" onClick={()=>generateScript(o.id)} disabled={!!busy}><WandSparkles size={14}/> Generate script</button></div>}</div></article>)}{!filteredOpps.length&&<Empty icon={Target} title="No opportunities found" text="Run discovery, then analyze and score a collection to create your first opportunity list."/>}</div>
        </>}
        {tab==="production"&&<><div className="page-heading"><div><div className="eyebrow">FROM IDEA TO VIDEO</div><h1>Production <span className="accent">studio.</span></h1><p>Generate scripts, plan assets, review media and render your video.</p></div><span className="ai-chip"><Sparkles size={13}/> HUMAN APPROVAL REQUIRED</span></div><div className="production-steps">{[{n:"01",name:"Approved topic",desc:"Choose an approved opportunity",icon:Target},{n:"02",name:"Script draft",desc:"Generate a versioned script with OpenAI",icon:FileText},{n:"03",name:"Asset plan",desc:"Create a visual and audio brief",icon:Film},{n:"04",name:"Media & render",desc:"Review assets before rendering",icon:Clapperboard}].map((s,i)=><div className="step-card" key={s.n}><div className="step-top"><span>{s.n}</span><s.icon size={18}/></div><b>{s.name}</b><p>{s.desc}</p></div>)}</div><section className="panel"><div className="panel-heading"><div><h2>Approved opportunities</h2><p>Select an approved topic to create a script.</p></div><span className="count-pill">{approved} approved</span></div>{opportunities.filter(o=>o.reviewStatus==="APPROVED").map(o=><div className="production-row" key={o.id}><div><b>{o.title}</b><span>Opportunity score {o.score.toFixed(1)}</span></div><button className="primary small" onClick={()=>generateScript(o.id)} disabled={!!busy}><WandSparkles size={14}/> Generate script</button></div>)}{!approved&&<Empty icon={FileText} title="Nothing approved yet" text="Approve an opportunity in the backlog to unlock script generation."/>}</section>{productionResult&&<section className="panel result-panel"><div className="panel-heading"><div><h2>Latest production result</h2><p>Returned by the backend API</p></div><button className="icon-button" onClick={()=>setProductionResult(null)}><X size={16}/></button></div><pre>{JSON.stringify(productionResult,null,2)}</pre>{typeof productionResult.id==="string"&&"title" in productionResult&&<button className="primary" onClick={()=>createAssetPlan(String(productionResult.id))} disabled={!!busy}>Create asset plan <ArrowUpRight size={15}/></button>}{typeof productionResult.id==="string"&&Array.isArray(productionResult.assets)&&<button className="primary" onClick={()=>setTab("media")}>Open in Media Studio <ArrowUpRight size={15}/></button>}</section>}</>}
        {tab==="production"&&<ProductionTracker opportunities={opportunities}/>}
        {tab==="media"&&<><div className="page-heading"><div><div className="eyebrow">CREATE, REVIEW & PUBLISH</div><h1>Media <span className="accent">studio.</span></h1><p>Continue from an approved asset plan to finished video and YouTube delivery.</p></div></div><MediaStudio initialPlanId={selectedAssetPlanId}/></>}
        {tab==="analytics"&&<><div className="page-heading"><div><div className="eyebrow">MEASURE WHAT MATTERS</div><h1>Performance <span className="accent">signals.</span></h1><p>Track daily YouTube metrics and generate evidence-linked feedback reports.</p></div></div><AnalyticsDashboard/></>}
      </div>
    </main>
    {manualAi&&<div className="modal-backdrop"><div className="modal manual-ai-modal"><div className="modal-head"><div><div className="eyebrow">CHATGPT MANUAL MODE</div><h2>{manualAi.kind==="IMAGE"?"Image generation required":"AI response required"}</h2></div><span className="ai-chip">NO API KEY</span></div><p className="muted">{manualAi.kind==="IMAGE"?"Copy this prompt into ChatGPT, generate the image, download it as PNG, then upload it here.":"Copy this prompt into ChatGPT, then paste its complete response below."}</p><textarea className="manual-prompt" readOnly value={manualAi.prompt}/><div className="modal-actions"><button className="secondary" onClick={()=>void navigator.clipboard.writeText(manualAi.prompt)}>Copy prompt</button></div>{manualAi.kind==="IMAGE"?<label>ChatGPT image (PNG)<input type="file" accept="image/png,.png" onChange={e=>setManualImage(e.target.files?.[0]||null)}/>{manualImage&&<small>{manualImage.name} · {(manualImage.size/1024/1024).toFixed(1)} MB</small>}</label>:<label>ChatGPT response<textarea className="manual-answer" value={manualAnswer} onChange={e=>setManualAnswer(e.target.value)} placeholder="Paste ChatGPT's complete answer here..." /></label>}<div className="modal-actions"><button className="secondary" onClick={()=>{manualAi.resolve({});setManualAi(null);}}>Cancel</button><button className="primary" disabled={manualAi.kind==="IMAGE"?!manualImage:!manualAnswer.trim()} onClick={()=>{manualAi.resolve(manualAi.kind==="IMAGE"?{file:manualImage||undefined}:{response:manualAnswer.trim()});setManualAi(null);}}>Submit {manualAi.kind==="IMAGE"?"image":"response"}</button></div></div></div>}
    {showChannel&&<div className="modal-backdrop" onClick={()=>setShowChannel(false)}><div className="modal" onClick={e=>e.stopPropagation()}><div className="modal-head"><div><div className="eyebrow">GET STARTED</div><h2>Create your channel</h2></div><button className="icon-button" onClick={()=>setShowChannel(false)}><X size={18}/></button></div><p className="muted">Set your channel context so research and AI suggestions stay relevant.</p><label>Channel name<input value={channelForm.name} onChange={e=>setChannelForm(s=>({...s,name:e.target.value}))} placeholder="e.g. Future Explained"/></label><label>Content niche<input value={channelForm.niche} onChange={e=>setChannelForm(s=>({...s,niche:e.target.value}))} placeholder="e.g. AI & technology"/></label><label>Description<textarea value={channelForm.description} onChange={e=>setChannelForm(s=>({...s,description:e.target.value}))} placeholder="What does your channel help viewers learn?"/></label><div className="form-grid"><label>Language<input value={channelForm.targetLanguage} onChange={e=>setChannelForm(s=>({...s,targetLanguage:e.target.value}))}/></label><label>Target market<input value={channelForm.targetMarket} onChange={e=>setChannelForm(s=>({...s,targetMarket:e.target.value}))}/></label></div><label>Content pillars <small>Comma separated</small><input value={channelForm.pillars} onChange={e=>setChannelForm(s=>({...s,pillars:e.target.value}))}/></label><div className="modal-actions"><button className="secondary" onClick={()=>setShowChannel(false)}>Cancel</button><button className="primary" onClick={createChannel} disabled={!channelForm.name||!channelForm.niche||!!busy}>{busy==="channel"?<Loader2 className="spin" size={15}/>:<Plus size={15}/>} Create channel</button></div></div></div>}
  </div>;
}

function Stat({icon:Icon,label,value,hint,tone}:{icon:typeof Activity;label:string;value:string;hint:string;tone:string}){return <div className="stat-card"><div className={"stat-icon "+tone}><Icon size={18}/></div><span className="stat-label">{label}</span><strong>{value}</strong><small>{hint}</small></div>}
function Status({value}:{value:string}){const v=(value||"UNKNOWN").toLowerCase();return <span className={"status "+v}>{value||"UNKNOWN"}</span>}
function Empty({icon:Icon,title,text}:{icon:typeof Activity;title:string;text:string}){return <div className="empty-state"><div><Icon size={22}/></div><b>{title}</b><p>{text}</p></div>}
function OpportunityTable({items,onSelect}:{items:Opportunity[];onSelect:(id:string)=>void}){return <div className="table-wrap"><table><thead><tr><th>TOPIC</th><th>SCORE</th><th>STATUS</th><th/></tr></thead><tbody>{items.map(o=><tr key={o.id}><td><b>{o.title}</b><small>{o.suggestedHook||"Content opportunity"}</small></td><td><span className="table-score">{Math.round(o.score)}</span></td><td><Status value={o.reviewStatus}/></td><td><button className="row-arrow" onClick={()=>onSelect(o.id)}><ArrowUpRight size={15}/></button></td></tr>)}</tbody></table>{!items.length&&<Empty icon={Target} title="Your backlog is empty" text="Analyze a collection run to surface opportunities."/ >}</div>}
function VideoGrid({videos}:{videos:CollectedVideo[]}){return <div className="video-grid">{videos.map(v=><a className="video-card" href={v.videoUrl||`https://youtube.com/watch?v=${v.youtubeVideoId}`} target="_blank" rel="noreferrer" key={v.id}><div className="thumb">{v.thumbnailUrl?<img src={v.thumbnailUrl} alt=""/>:<div className="thumb-placeholder"><Video size={25}/></div>}<span className="score-badge">{Math.round(v.opportunityScore||0)} pts</span></div><div className="video-info"><b>{v.title}</b><span>{v.channelTitle||"YouTube channel"}</span><div className="video-metrics"><span><TrendingUp size={12}/>{fmt(v.viewCount)} views</span><span><ArrowUpRight size={12}/>{(v.engagementRate||0).toFixed(1)}% eng.</span></div></div></a>)}{!videos.length&&<Empty icon={Video} title="No videos collected" text="Run discovery to search public YouTube video metadata."/>}</div>}
