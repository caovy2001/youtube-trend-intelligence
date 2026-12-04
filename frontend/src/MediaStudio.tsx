import { useEffect, useState } from "react";
import { API_BASE, api } from "./api";
import { Check, Download, ExternalLink, Film, Image, Loader2, Play, RefreshCw, Search, Upload, Youtube } from "lucide-react";

type RecordData = Record<string, unknown>;
const message = (e: unknown) => e instanceof Error ? e.message : "Request failed";
const text = (v: unknown) => v == null ? "—" : String(v);

export default function MediaStudio({ initialPlanId = "" }: { initialPlanId?: string }) {
  const [planId,setPlanId] = useState("");
  const [sequence,setSequence] = useState("1");
  const [projectId,setProjectId] = useState("");
  const [metadataId,setMetadataId] = useState("");
  const [privacy,setPrivacy] = useState("PRIVATE");
  const [query,setQuery] = useState("technology documentary");
  const [orientation,setOrientation] = useState("landscape");
  const [prompt,setPrompt] = useState("A cinematic, original visual that supports this section of the documentary");
  const [category,setCategory] = useState("VIDEO_CLIP");
  const [file,setFile] = useState<File|null>(null);
  const [records,setRecords] = useState<RecordData[]>([]);
  const [uploads,setUploads] = useState<RecordData[]>([]);
  const [seoRecords,setSeoRecords] = useState<RecordData[]>([]);
  const [stock,setStock] = useState<RecordData[]>([]);
  const [connection,setConnection] = useState<RecordData|null>(null);
  const [renderedProject,setRenderedProject] = useState<RecordData|null>(null);
  const [publication,setPublication] = useState<RecordData|null>(null);
  const [result,setResult] = useState<unknown>(null);
  const [busy,setBusy] = useState("");
  const [error,setError] = useState("");
  const [notice,setNotice] = useState("");
  const [selectionId,setSelectionId] = useState("");
  const [mediaId,setMediaId] = useState("");
  const [reviewNote,setReviewNote] = useState("");

  const run = async (key:string,fn:()=>Promise<unknown>,success?:string) => {
    setBusy(key); setError(""); setNotice("");
    try { const value=await fn(); setResult(value); if(success) setNotice(success); return value; }
    catch(e) { setError(message(e)); return null; }
    finally { setBusy(""); }
  };
  const load = async () => {
    if(!planId.trim()) { setError("Enter an asset plan ID first."); return; }
    const value=await run("load",()=>api<RecordData[]>(`/api/asset-plans/${encodeURIComponent(planId)}/generations`));
    if(Array.isArray(value)) setRecords(value);
  };
  const loadConnection = async () => {
    const value=await run("connection",()=>api<RecordData>("/api/youtube/connection"));
    if(value && typeof value==="object") setConnection(value as RecordData);
  };
  useEffect(()=>{ void loadConnection(); },[]);
  useEffect(()=>{
    if(!initialPlanId) return;
    setPlanId(initialPlanId);
    setError("");
    void api<RecordData[]>(`/api/asset-plans/${encodeURIComponent(initialPlanId)}/generations`)
      .then(setRecords)
      .catch(e=>setError(message(e)));
  },[initialPlanId]);

  const generateImage = async () => {
    const value=await run("image",()=>api<RecordData>(`/api/asset-plans/${encodeURIComponent(planId)}/items/${sequence}/generations`,{method:"POST"}),"Image generation requested. This may incur OpenAI API charges.");
    if(value && typeof value==="object") setRecords(current=>[value as RecordData,...current]);
  };
  const searchStock = async () => {
    const value=await run("stock",()=>api<RecordData[]>(`/api/asset-plans/${encodeURIComponent(planId)}/items/${sequence}/stock-videos?query=${encodeURIComponent(query)}&orientation=${orientation}&size=medium&page=1&perPage=10`));
    if(Array.isArray(value)) setStock(value);
    else if(value && typeof value==="object") setStock(Array.isArray((value as RecordData).videos)?(value as RecordData).videos as RecordData[]:[]);
  };
  const selectStock = (item:RecordData) => {
    const videoId=item.videoId ?? item.id;
    const files=Array.isArray(item.files)?item.files as RecordData[]:[];
    const preferred=files.find(x=>String(x.quality||"").toLowerCase()==="large")||files.find(x=>String(x.quality||"").toLowerCase()==="medium")||files[0];
    const fileId=preferred?.id ?? item.fileId;
    if(videoId==null||fileId==null) { setError("This stock result does not include a usable videoId and fileId."); return; }
    void run("select-stock",async()=> {
      const v=await api<RecordData>(`/api/asset-plans/${encodeURIComponent(planId)}/items/${sequence}/stock-selections`,{method:"POST",body:JSON.stringify({videoId:Number(videoId),fileId:Number(fileId)})});
      if(v.id) setSelectionId(String(v.id));
      return v;
    },"Stock clip selected. Review it before downloading.");
  };
  const refreshUploads = async () => {
    if(!planId.trim()) return;
    try {
      const value=await api<RecordData[]>(`/api/asset-plans/${encodeURIComponent(planId)}/items/${sequence}/uploads`);
      setUploads(value);
    } catch(e) { setError(message(e)); }
  };
  const uploadCreatorMedia = async () => {
    if(!file) { setError("Choose a media file first."); return; }
    const data=new FormData(); data.append("category",category); data.append("file",file);
    const value=await run("upload",()=>api(`/api/asset-plans/${encodeURIComponent(planId)}/items/${sequence}/uploads`,{method:"POST",body:data}),"Creator media uploaded for review.");
    if(value) { setFile(null); await refreshUploads(); }
  };
  const reviewMedia = async (id:string,status:"APPROVED"|"REJECTED",kind:"generated-media"|"creator-media"|"stock-selections"|"video-packaging") => {
    const value=await run("review-"+id,()=>api(`/api/${kind}/${encodeURIComponent(id)}/review`,{method:"POST",body:JSON.stringify({status,note:reviewNote})}),`Media marked ${status.toLowerCase()}.`);
    if(value && kind==="creator-media") await refreshUploads();
    if(value && kind==="video-packaging" && typeof value==="object") {
      const updated=value as RecordData;
      setSeoRecords(current=>current.map(item=>item.id===updated.id?updated:item));
    }
    return value;
  };
  const listUploads = async () => {
    if(!planId.trim()) { setError("Enter an asset plan ID first."); return; }
    await run("uploads",async()=> {
      const value=await api<RecordData[]>(`/api/asset-plans/${encodeURIComponent(planId)}/items/${sequence}/uploads`);
      setUploads(value);
      return value;
    });
  };
  const downloadStock = () => run("download",()=>api(`/api/stock-selections/${encodeURIComponent(selectionId)}/download`,{method:"POST"}),"Approved stock clip downloaded.");
  const render = async () => {
    const value=await run("render",()=>api<RecordData>(`/api/asset-plans/${encodeURIComponent(planId)}/render`,{method:"POST"}),"Video render completed.");
    if(value && typeof value==="object") {
      const project=value as RecordData;
      setRenderedProject(project);
      if(project.id) setProjectId(String(project.id));
    }
  };
  const uploadVoiceover = (voice:File) => {
    const data=new FormData(); data.append("file",voice);
    return run("voiceover",()=>api(`/api/asset-plans/${encodeURIComponent(planId)}/voiceover`,{method:"POST",body:data}),"Voiceover uploaded.");
  };
  const createSeo = async () => {
    const value=await run("seo",()=>api<RecordData>(`/api/asset-plans/${encodeURIComponent(planId)}/seo`,{method:"POST"}),"SEO package generated for review.");
    if(value && typeof value==="object") {
      const record=value as RecordData;
      setSeoRecords(current=>[record,...current.filter(item=>item.id!==record.id)]);
      if(record.id) setMetadataId(String(record.id));
    }
  };
  const loadSeo = async () => {
    if(!planId.trim()) { setError("Enter an asset plan ID first."); return; }
    const value=await run("seo-list",()=>api<RecordData[]>(`/api/asset-plans/${encodeURIComponent(planId)}/seo`));
    if(Array.isArray(value)) setSeoRecords(value);
  };
  const createThumbnail = async () => {
    const value=await run("thumbnail",()=>api<RecordData>(`/api/asset-plans/${encodeURIComponent(planId)}/thumbnail`,{method:"POST",body:JSON.stringify({prompt})}),"Thumbnail generated as a pending review item.");
    if(value && typeof value==="object" && (value as RecordData).id) {
      const record=value as RecordData;
      setMediaId(String(record.id));
      setRecords(current=>[record,...current.filter(item=>item.id!==record.id)]);
    }
  };
  const connectYoutube = async () => {
    const value=await run("oauth",()=>api<RecordData>("/api/youtube/oauth/authorize",{method:"POST"})) as RecordData|null;
    const url=value?.authorizationUrl;
    if(typeof url==="string") window.open(url,"_blank","noopener,noreferrer");
  };
  const publish = async () => {
    const value=await run("publish",()=>api<RecordData>(`/api/youtube/video-projects/${encodeURIComponent(projectId)}/upload`,{method:"POST",body:JSON.stringify({metadataId,privacyStatus:privacy})}),"YouTube upload request completed.");
    if(value && typeof value==="object") setPublication(value as RecordData);
  };
  const checkPublication = async () => {
    const value=await run("publication",()=>api<RecordData>(`/api/youtube/video-projects/${encodeURIComponent(projectId)}/publication`));
    if(value && typeof value==="object") setPublication(value as RecordData);
  };
  const publishPublic = () => {
    if(!window.confirm("Publish this video publicly on YouTube? This action is external and cannot be automatically undone.")) return;
    return run("public",async()=> {
      const value=await api<RecordData>(`/api/youtube/video-projects/${encodeURIComponent(projectId)}/publish-public`,{method:"POST",body:JSON.stringify({metadataId,confirmPublic:true})});
      setPublication(value);
      return value;
    },"Public publishing request completed.");
  };

  return <div className="media-studio">
    <div className="media-intro"><div><div className="eyebrow">PRODUCTION WORKFLOW</div><h2>Media <span className="accent">studio.</span></h2><p>Manage generated visuals, licensed stock, creator uploads, rendering and YouTube delivery.</p></div><div className="ai-chip"><Film size={13}/> HUMAN REVIEW GATES</div></div>
    {error&&<div className="alert error">{error}<button onClick={()=>setError("")}>Dismiss</button></div>}
    {notice&&<div className="alert success"><Check size={15}/>{notice}<button onClick={()=>setNotice("")}>Dismiss</button></div>}
    <section className="panel"><div className="panel-heading"><div><h2>Active production plan</h2><p>Use the asset plan ID returned by Script → Create asset plan.</p></div><button className="secondary" onClick={load} disabled={!planId||!!busy}><RefreshCw size={14}/> Load plan media</button></div><div className="media-form-grid"><label>Asset plan ID<input value={planId} onChange={e=>setPlanId(e.target.value)} placeholder="Paste assetPlanId"/></label><label>Item sequence<input type="number" min="1" value={sequence} onChange={e=>setSequence(e.target.value)}/></label></div></section>

    <div className="media-grid">
      <section className="panel"><div className="media-card-icon purple"><Image size={18}/></div><h3>AI image generation</h3><p>Generate an original image for the selected asset-plan item. Each generation uses OpenAI and may incur API charges.</p><button className="primary" onClick={generateImage} disabled={!planId||!!busy}>{busy==="image"?<Loader2 className="spin" size={14}/>:<Image size={14}/>} Generate image</button></section>
      <section className="panel"><div className="media-card-icon blue"><Search size={18}/></div><h3>Licensed stock B-roll</h3><p>Search Pixabay, select a clip, review its source and creator attribution, then download only after approval.</p><label>Search query<input value={query} onChange={e=>setQuery(e.target.value)}/></label><label>Orientation<select value={orientation} onChange={e=>setOrientation(e.target.value)}><option value="landscape">Landscape</option><option value="portrait">Portrait</option><option value="square">Square</option></select></label><button className="secondary" onClick={searchStock} disabled={!planId||!!busy}><Search size={14}/> Search Pixabay</button></section>
      <section className="panel"><div className="media-card-icon green"><Upload size={18}/></div><h3>Creator uploads</h3><p>Upload original footage, screen recordings or audio to the selected plan item.</p><label>Media category<select value={category} onChange={e=>setCategory(e.target.value)}><option value="VIDEO_CLIP">Video clip</option><option value="SCREEN_RECORDING">Screen recording</option><option value="AUDIO">Audio</option></select></label><input className="file-input" type="file" accept={category==="AUDIO"?"audio/*":"video/*"} onChange={e=>setFile(e.target.files?.[0]||null)}/><button className="secondary" onClick={uploadCreatorMedia} disabled={!planId||!file||!!busy}><Upload size={14}/> Upload media</button><button className="quiet-button" onClick={listUploads} disabled={!planId||!!busy}>View uploads</button></section>
      <section className="panel"><div className="media-card-icon orange"><Play size={18}/></div><h3>Render video</h3><p>Render only after every visual item has an approved source. FFmpeg must be installed on the backend host.</p><button className="primary" onClick={render} disabled={!planId||!!busy}><Play size={14}/> Render asset plan</button><label className="file-label">Optional voiceover<input type="file" accept="audio/mpeg,audio/wav,audio/mp4,audio/aac" onChange={e=>{const f=e.target.files?.[0];if(f) void uploadVoiceover(f);}}/></label></section>
    </div>

    {renderedProject&&<section className="panel"><div className="panel-heading"><div><h2>Rendered video</h2><p>Backend render result for this asset plan.</p></div><span className={`status ${String(renderedProject.status||"").toLowerCase()}`}>{text(renderedProject.status)}</span></div><div className="stock-row"><div><b>Project ID: {text(renderedProject.id)}</b><span>Duration: {text(renderedProject.durationSeconds)} seconds · Rendered: {text(renderedProject.renderedAt)}</span></div>{renderedProject.status==="RENDERED"&&Boolean(renderedProject.id)&&<a className="secondary" href={API_BASE+`/api/video-projects/${encodeURIComponent(String(renderedProject.id))}/content`}><Download size={14}/> Download MP4</a>}</div></section>}

    <section className="panel"><div className="panel-heading"><div><h2>Pixabay search results</h2><p>Videos provided by <a href="https://pixabay.com/" target="_blank" rel="noreferrer">Pixabay</a>. Check each source and creator before selecting.</p></div><span className="ai-chip">PIXABAY</span></div>{stock.length? <div className="stock-results">{stock.map((s,i)=><article className="stock-row" key={String(s.id??i)}><div><b>{text(s.creatorName)||text(s.pageUrl)||"Pixabay video"}</b><span>{text(s.durationSeconds)} sec · {text(s.width)}×{text(s.height)}</span>{typeof s.pageUrl==="string"&&<a href={s.pageUrl} target="_blank" rel="noreferrer">View on Pixabay <ExternalLink size={11}/></a>}</div><button className="secondary" onClick={()=>selectStock(s)} disabled={!!busy}>Select clip</button></article>)}</div>:<div className="muted">No stock search results loaded.</div>}</section>

    <section className="panel"><div className="panel-heading"><div><h2>Review & packaging</h2><p>Generate a thumbnail and SEO package. Review each generated item before publishing.</p></div></div><label>Thumbnail prompt<textarea value={prompt} onChange={e=>setPrompt(e.target.value)} rows={2}/></label><div className="inline-actions"><button className="secondary" onClick={createThumbnail} disabled={!planId||!!busy}><Image size={14}/> Generate thumbnail</button><button className="secondary" onClick={createSeo} disabled={!planId||!!busy}><Film size={14}/> Generate SEO package</button></div><label>Review note<input value={reviewNote} onChange={e=>setReviewNote(e.target.value)} placeholder="Optional review reason"/></label><div className="media-form-grid"><label>Media ID for review<input value={mediaId} onChange={e=>setMediaId(e.target.value)} placeholder="Generated media ID"/></label><div className="inline-actions review-buttons"><button className="approve" onClick={()=>reviewMedia(mediaId,"APPROVED","generated-media")} disabled={!mediaId||!!busy}>Approve media</button><button className="reject" onClick={()=>reviewMedia(mediaId,"REJECTED","generated-media")} disabled={!mediaId||!!busy}>Reject</button></div></div><div className="media-form-grid"><label>Stock selection ID<input value={selectionId} onChange={e=>setSelectionId(e.target.value)} placeholder="Selection ID"/></label><div className="inline-actions review-buttons"><button className="approve" onClick={()=>reviewMedia(selectionId,"APPROVED","stock-selections")} disabled={!selectionId||!!busy}>Approve stock</button><button className="secondary" onClick={downloadStock} disabled={!selectionId||!!busy}><Download size={13}/> Download approved clip</button></div></div></section>

    <section className="panel"><div className="panel-heading"><div><h2>SEO package review</h2><p>Review saved titles, descriptions and tags before using the metadata for YouTube upload.</p></div><button className="secondary" onClick={loadSeo} disabled={!planId||!!busy}><RefreshCw size={14}/> Load SEO versions</button></div>
      {seoRecords.length===0?<div className="muted">No SEO versions loaded. Generate a package or load existing versions.</div>:<div className="stock-results">{seoRecords.map((seo,i)=><article className="stock-row" key={String(seo.id??i)}><div><b>{text(seo.title||`SEO package v${seo.version||"?"}`)}</b><span>Version {text(seo.version)} · Review: {text(seo.reviewStatus)}</span><span>{text(seo.description).slice(0,220)}</span><span>Tags: {Array.isArray(seo.tags)?(seo.tags as unknown[]).map(String).join(", "):"—"}</span>{Boolean(seo.thumbnailMediaId)&&<button className="quiet-button" onClick={()=>setMediaId(String(seo.thumbnailMediaId))}>Use thumbnail ID for media review</button>}</div><div className="inline-actions review-buttons"><button className="secondary" onClick={()=>setMetadataId(String(seo.id))} disabled={!seo.id}>Use for upload</button><button className="approve" onClick={()=>reviewMedia(String(seo.id),"APPROVED","video-packaging")} disabled={!seo.id||!!busy||seo.reviewStatus!=="PENDING"}>Approve</button><button className="reject" onClick={()=>reviewMedia(String(seo.id),"REJECTED","video-packaging")} disabled={!seo.id||!!busy||seo.reviewStatus!=="PENDING"}>Reject</button></div></article>)}</div>}
    </section>

    <section className="panel"><div className="panel-heading"><div><h2>Creator upload review</h2><p>Review files uploaded to this asset-plan item before they can be used in production.</p></div><button className="secondary" onClick={listUploads} disabled={!planId||!!busy}><RefreshCw size={14}/> Refresh uploads</button></div>
      {uploads.length===0?<div className="muted">No creator uploads loaded for this item. Use “View uploads” above to check the backend.</div>:<div className="stock-results">{uploads.map((upload,i)=><article className="stock-row" key={String(upload.id??i)}><div><b>{text(upload.originalFilename||upload.id||"Creator upload")}</b><span>{text(upload.category)} · {text(upload.mimeType)} · {text(upload.byteSize)} bytes</span><span>Review: {text(upload.reviewStatus)}{Boolean(upload.reviewNote)? ` · ${text(upload.reviewNote)}`:""}</span>{Boolean(upload.id)&&<a href={API_BASE+`/api/creator-media/${encodeURIComponent(String(upload.id))}/content`} target="_blank" rel="noreferrer">Open uploaded file <ExternalLink size={11}/></a>}</div><div className="inline-actions review-buttons"><button className="approve" onClick={()=>reviewMedia(String(upload.id),"APPROVED","creator-media")} disabled={!upload.id||!!busy||upload.reviewStatus==="APPROVED"}>Approve</button><button className="reject" onClick={()=>reviewMedia(String(upload.id),"REJECTED","creator-media")} disabled={!upload.id||!!busy||upload.reviewStatus==="REJECTED"}>Reject</button></div></article>)}</div>}
    </section>

    <section className="panel"><div className="panel-heading"><div><h2>YouTube publishing</h2><p>Connect OAuth, upload privately or unlisted, then explicitly publish publicly.</p></div><span className="status">{connection?text(connection.status||connection.connected):"NOT CHECKED"}</span></div><div className="inline-actions"><button className="secondary" onClick={loadConnection} disabled={!!busy}><RefreshCw size={14}/> Refresh connection</button><button className="primary" onClick={connectYoutube} disabled={!!busy}><Youtube size={14}/> Connect YouTube</button><button className="secondary" onClick={checkPublication} disabled={!projectId||!!busy}>Check upload status</button></div><div className="media-form-grid"><label>Video project ID<input value={projectId} onChange={e=>setProjectId(e.target.value)} placeholder="Rendered video project ID"/></label><label>Approved SEO metadata ID<input value={metadataId} onChange={e=>setMetadataId(e.target.value)} placeholder="Metadata ID"/></label><label>Initial privacy<select value={privacy} onChange={e=>setPrivacy(e.target.value)}><option value="PRIVATE">Private</option><option value="UNLISTED">Unlisted</option></select></label></div><div className="inline-actions"><button className="primary" onClick={publish} disabled={!projectId||!metadataId||!!busy}><Youtube size={14}/> Upload to YouTube</button><button className="reject" onClick={publishPublic} disabled={!projectId||!metadataId||!!busy}>Publish publicly</button></div>{publication&&<div className="publication-status"><b>Latest YouTube publication</b><span>Status: {text(publication.status)} · Privacy: {text(publication.privacyStatus)}</span>{Boolean(publication.errorMessage)&&<span className="error-text">{text(publication.errorMessage)}</span>}{typeof publication.youtubeUrl==="string"&&<a href={publication.youtubeUrl} target="_blank" rel="noreferrer">Open YouTube video <ExternalLink size={12}/></a>}</div>}</section>

    {records.length>0&&<section className="panel"><div className="panel-heading"><div><h2>Generated media review</h2><p>Preview generated images and thumbnails, then approve or reject each pending item.</p></div><button className="secondary" onClick={load} disabled={!planId||!!busy}><RefreshCw size={14}/> Refresh media</button></div><div className="generated-media-grid">{records.map((r,i)=><article className="generated-media-card" key={String(r.id??i)}>{Boolean(r.contentUrl)&&<img src={API_BASE+String(r.contentUrl)} alt={text(r.prompt)}/>}<div className="generated-media-meta"><b>{text(r.mediaType||"Generated asset")} · v{text(r.version)}</b><span>{text(r.reviewStatus)} · {text(r.mimeType)} · {text(r.byteSize)} bytes</span><small>{text(r.prompt)}</small><span className="muted">ID: {text(r.id)}</span></div><div className="inline-actions review-buttons"><button className="approve" onClick={()=>reviewMedia(String(r.id),"APPROVED","generated-media")} disabled={!r.id||!!busy||r.reviewStatus!=="PENDING"}>Approve</button><button className="reject" onClick={()=>reviewMedia(String(r.id),"REJECTED","generated-media")} disabled={!r.id||!!busy||r.reviewStatus!=="PENDING"}>Reject</button></div></article>)}</div></section>}
    {result!=null&&<section className="panel"><div className="panel-heading"><div><h2>Latest API response</h2><p>Raw response from the selected backend operation.</p></div><button className="quiet-button" onClick={()=>setResult(null)}>Clear</button></div><pre className="api-result">{JSON.stringify(result,null,2)}</pre></section>}
  </div>;
}
