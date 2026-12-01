import { useCallback, useEffect, useState } from "react";
import { Activity, ArrowUpRight, Clapperboard, FileText, Film, Loader2, RefreshCw, Target } from "lucide-react";
import { api, type Opportunity } from "./api";

type Script = {
  id: string;
  title?: string;
  version?: number;
  status?: string;
  format?: string;
  createdAt?: string;
};
type AssetPlan = {
  id: string;
  scriptId: string;
  version?: number;
  status?: string;
  assets?: unknown[];
  createdAt?: string;
};
type PipelineItem = { opportunity: Opportunity; scripts: Script[]; plans: AssetPlan[]; error?: string };

const statusLabel = (value?: string) => (value || "NOT STARTED").replaceAll("_", " ").toLowerCase();
const stamp = (value?: string) => value ? new Date(value).toLocaleString() : "—";

export default function ProductionTracker({ opportunities }: { opportunities: Opportunity[] }) {
  const [items, setItems] = useState<PipelineItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    const approved = opportunities.filter(item => item.reviewStatus === "APPROVED");
    try {
      const rows = await Promise.all(approved.map(async opportunity => {
        try {
          const scripts = await api<Script[]>(`/api/opportunities/${opportunity.id}/scripts`);
          const planGroups = await Promise.all(scripts.map(script =>
            api<AssetPlan[]>(`/api/scripts/${script.id}/asset-plans`).catch(() => [])
          ));
          return { opportunity, scripts, plans: planGroups.flat() };
        } catch (cause) {
          return { opportunity, scripts: [], plans: [], error: cause instanceof Error ? cause.message : "Could not load production history" };
        }
      }));
      setItems(rows);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not load production history");
    } finally {
      setLoading(false);
    }
  }, [opportunities]);

  useEffect(() => { void load(); }, [load]);

  const scriptCount = items.reduce((sum, item) => sum + item.scripts.length, 0);
  const planCount = items.reduce((sum, item) => sum + item.plans.length, 0);

  return <section className="panel production-tracker">
    <div className="panel-heading">
      <div><h2>Production pipeline</h2><p>Live history from saved scripts and asset plans for approved topics.</p></div>
      <button className="secondary" onClick={() => void load()} disabled={loading}>
        {loading ? <Loader2 className="spin" size={14}/> : <RefreshCw size={14}/>} Refresh
      </button>
    </div>
    <div className="tracker-stats">
      <div><Target size={16}/><b>{opportunities.filter(item => item.reviewStatus === "APPROVED").length}</b><span>Approved topics</span></div>
      <div><FileText size={16}/><b>{scriptCount}</b><span>Script versions</span></div>
      <div><Film size={16}/><b>{planCount}</b><span>Asset plans</span></div>
    </div>
    {error && <div className="alert error">{error}</div>}
    {loading && !items.length && <div className="tracker-empty"><Loader2 className="spin" size={18}/> Loading production history…</div>}
    {!loading && !items.length && <div className="tracker-empty"><Activity size={22}/><b>No production history yet</b><span>Approve a topic and generate a script to start tracking its progress.</span></div>}
    <div className="tracker-list">
      {items.map(item => <article className="tracker-item" key={item.opportunity.id}>
        <div className="tracker-topic">
          <div><span className="eyebrow">APPROVED TOPIC</span><h3>{item.opportunity.title}</h3></div>
          <span className="status approved">APPROVED</span>
        </div>
        {item.error && <p className="muted">{item.error}</p>}
        <div className="tracker-stages">
          <div className="tracker-stage complete"><span><Target size={15}/></span><b>Topic approved</b><small>Ready for production</small></div>
          <div className={item.scripts.length ? "tracker-stage complete" : "tracker-stage"}><span><FileText size={15}/></span><b>Script</b><small>{item.scripts.length ? `${item.scripts.length} version(s)` : "Not generated"}</small></div>
          <div className={item.plans.length ? "tracker-stage complete" : "tracker-stage"}><span><Film size={15}/></span><b>Asset plan</b><small>{item.plans.length ? `${item.plans.length} plan(s)` : "Not created"}</small></div>
          <div className="tracker-stage"><span><Clapperboard size={15}/></span><b>Media & publish</b><small>Continue in Media Studio</small></div>
        </div>
        {item.scripts.length > 0 && <div className="tracker-records">
          <b>Saved scripts</b>
          {item.scripts.map(script => {
            const plans = item.plans.filter(plan => plan.scriptId === script.id);
            return <div className="tracker-record" key={script.id}>
              <div><strong>{script.title || `Script v${script.version || "?"}`}</strong><span>{script.format || "—"} · v{script.version || 1} · {stamp(script.createdAt)}</span></div>
              <span className="status">{statusLabel(script.status)}</span>
              {plans.length > 0 && <small>{plans.map(plan => `Asset plan v${plan.version || 1}: ${statusLabel(plan.status)}`).join(" · ")}</small>}
            </div>;
          })}
        </div>}
        {item.plans.length > 0 && <p className="tracker-note">Media generation, human review, rendering, packaging and YouTube delivery are managed in Media Studio. This tracker does not mark those stages complete without backend records.</p>}
      </article>)}
    </div>
  </section>;
}
