/**
 * Google Growth & SEO Studio. Every status shown comes from the API, which only reports
 * "connected" after a real Google API call succeeded. Nothing here can insert scripts.
 */
import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { RefreshCw, ExternalLink, PlugZap, Unplug, Search, Download, CheckCircle2, XCircle } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { sapi, apiError } from "@/studio/api";
import { PageHeader, Panel, Pill, Field, btnPrimary } from "@/studio/ui";
import { GoogleConnect, AiAssistant, GeoVisibility, AlertsMonitor, SyncLog, Translations, Performance } from "@/studio/pages/GrowthAI";

const TABS = [
  ["overview", "Overview"], ["alerts", "Alerts & Monitoring"], ["performance", "Performance History"], ["gsc", "Search Console"], ["technical", "Technical SEO"],
  ["merchant", "Merchant Center"], ["products", "Product SEO"], ["ai", "AI Assistant (AEO)"], ["geo", "AI Visibility (GEO)"], ["content", "Content & Blog SEO"],
  ["translations", "Languages & hreflang"], ["sync", "Catalogue Sync"], ["ga4", "Google Analytics 4"], ["gtm", "Tag Manager"],
  ["ads", "Google Ads"], ["adsense", "AdSense"], ["sitemap", "Sitemap & Indexing"], ["audit", "SEO Audit"],
  ["integrations", "Integrations & Settings"], ["activity", "Activity Logs"],
];
const STATE = {
  connected: ["Connected & verified", "success"], configured: ["Configured — not tested", "warning"], implemented: ["Implemented in code", "info"],
  configuration_required: ["Configuration required", undefined], waiting_review: ["Waiting for Google review", "warning"], error: ["Error — needs attention", "danger"],
};
const SVC_LABEL = { gsc: "Google Search Console", ga4: "Google Analytics 4", merchant: "Google Merchant Center", gtm: "Google Tag Manager", ads: "Google Ads", adsense: "Google AdSense" };
const when = (t) => (t ? new Date(t).toLocaleString("en-IN", { timeZone: "Asia/Kolkata", dateStyle: "medium", timeStyle: "short" }) : "—");
const StatePill = ({ s, testid }) => { const [l, tone] = STATE[s] || [s, undefined]; return <Pill tone={tone} testid={testid}>{l}</Pill>; };
const H = ({ children }) => <h3 className="st-serif mb-3 text-lg text-[#121E17]">{children}</h3>;
const Muted = ({ children }) => <p className="text-[12.5px] text-[#6B7D72]">{children}</p>;

function useSeo(path, opts = {}) {
  return useQuery({ queryKey: ["studio", "seo", path], queryFn: () => sapi.get(`/studio/seo/${path}`).then((r) => r.data), retry: false, ...opts });
}

function ServiceCard({ svc, data }) {
  const qc = useQueryClient();
  const s = data?.services?.find((x) => x.service === svc);
  const [busy, setBusy] = useState(false);
  if (!s) return null;
  const act = async (kind) => {
    setBusy(true);
    try { await sapi.post(`/studio/seo/integrations/${svc}/${kind}`); toast.success(kind === "test" ? "Connection verified with Google" : "Disconnected"); }
    catch (e) { toast.error(apiError(e)); }
    finally { setBusy(false); qc.invalidateQueries({ queryKey: ["studio", "seo"] }); }
  };
  return (
    <Panel className="p-4" testid={`seo-service-${svc}`}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-semibold text-[#121E17]">{SVC_LABEL[svc]}</p>
        <StatePill s={s.state} testid={`seo-service-state-${svc}`} />
      </div>
      <dl className="mt-2 grid gap-x-4 gap-y-1 text-[12.5px] sm:grid-cols-2">
        <div><dt className="text-[#6B7D72]">Identifier</dt><dd className="st-mono" data-testid={`seo-service-id-${svc}`}>{s.identifier || "—"}</dd></div>
        <div><dt className="text-[#6B7D72]">Last successful check</dt><dd>{when(s.last_ok)}</dd></div>
        {s.last_error && <div className="sm:col-span-2"><dt className="text-[#B91C1C]">Last error</dt><dd className="text-[#B91C1C]" data-testid={`seo-service-error-${svc}`}>{s.last_error}</dd></div>}
      </dl>
      {s.needs_service_account && !data.service_account_email && !data.oauth?.connected && <p className="mt-2 rounded-md bg-[#FFF7E6] px-2 py-1.5 text-[12px] text-[#8A6212]">Google is not connected — use “Connect Google account” under Integrations (or set the GOOGLE_SERVICE_ACCOUNT_JSON server secret).</p>}
      <details className="mt-2 text-[12.5px]"><summary className="cursor-pointer font-semibold text-[#1B4D3E]">Setup steps</summary>
        <ol className="mt-1 list-decimal space-y-1 pl-5 text-[#3D5246]">{s.setup.map((x) => <li key={x}>{x}</li>)}</ol></details>
      <div className="mt-3 flex gap-2">
        <Button size="sm" variant="outline" disabled={busy || !s.identifier} onClick={() => act("test")} data-testid={`seo-test-${svc}`}><PlugZap className="mr-1 h-3.5 w-3.5" />Test connection</Button>
        {["gsc", "ga4", "merchant", "ads"].includes(svc) && s.identifier && <Button size="sm" variant="ghost" disabled={busy} onClick={() => act("disconnect")} data-testid={`seo-disconnect-${svc}`}><Unplug className="mr-1 h-3.5 w-3.5" />Disconnect</Button>}
      </div>
    </Panel>
  );
}

function Overview() {
  const { data, isLoading, error } = useSeo("overview");
  if (isLoading) return <Muted>Loading…</Muted>;
  if (error) return <Muted>{apiError(error)}</Muted>;
  const a = data.last_audit;
  return (
    <div className="grid gap-4 lg:grid-cols-[1.4fr_1fr]">
      <Panel className="p-4" testid="seo-readiness">
        <H>Google launch readiness</H>
        <ul className="divide-y divide-[#E5E8E2]">
          {data.readiness.map((r) => (
            <li key={r.label} className="flex items-center justify-between gap-3 py-2 text-[13px]" data-testid="seo-readiness-row">
              <span><span className="font-semibold">{r.label}</span><span className="block text-[11.5px] text-[#6B7D72]">{r.detail}</span></span>
              <StatePill s={r.status} />
            </li>
          ))}
        </ul>
      </Panel>
      <div className="space-y-4">
        <Panel className="p-4"><H>Google services</H>
          {data.services.map((s) => <div key={s.service} className="flex items-center justify-between py-1 text-[13px]"><span>{SVC_LABEL[s.service]}</span><StatePill s={s.state} testid={`overview-state-${s.service}`} /></div>)}
        </Panel>
        <Panel className="p-4"><H>Catalogue</H><p className="text-[13px]">Merchant feed: <b>{data.feed.eligible}</b> eligible · {data.feed.excluded} excluded</p>
          <p className="mt-1 text-[13px]">Last audit: {a ? <>{when(a.ran_at)} — <b className="text-[#B91C1C]">{a.counts.high} high</b>, {a.counts.medium} medium, {a.counts.low} low</> : "not run yet"}</p></Panel>
        <Panel className="p-4"><Muted>{data.csr_note}</Muted></Panel>
      </div>
    </div>
  );
}

function Gsc({ integ }) {
  const s = integ?.services?.find((x) => x.service === "gsc");
  const [f, setF] = useState({ days: 28, dimension: "query", page_filter: "", query_filter: "" });
  const [res, setRes] = useState(null);
  const [url, setUrl] = useState("");
  const [insp, setInsp] = useState(null);
  const [busy, setBusy] = useState(false);
  if (!s || !s.identifier) return <><ServiceCard svc="gsc" data={integ} /><div className="mt-3"><Muted>Search Console data appears here once a verified property and service-account access are configured. No numbers are shown before that.</Muted></div></>;
  const run = async (fn) => { setBusy(true); try { await fn(); } catch (e) { toast.error(apiError(e)); } finally { setBusy(false); } };
  const t = res?.totals || {}, p = res?.previous_totals || {};
  const delta = (k, pct) => (p[k] ? `${(((t[k] || 0) - p[k]) / p[k] * 100).toFixed(1)}%` : "—") + (pct ? "" : "");
  return (
    <div className="space-y-4">
      <ServiceCard svc="gsc" data={integ} />
      <Panel className="p-4">
        <div className="grid gap-2 sm:grid-cols-5">
          <Field label="Days"><Input type="number" value={f.days} onChange={(e) => setF({ ...f, days: Number(e.target.value) })} data-testid="gsc-days" /></Field>
          <Field label="Group by"><select className="h-9 w-full rounded-md border px-2 text-sm" value={f.dimension} onChange={(e) => setF({ ...f, dimension: e.target.value })} data-testid="gsc-dimension">
            {["query", "page", "country", "device", "searchAppearance"].map((d) => <option key={d}>{d}</option>)}</select></Field>
          <Field label="Pages"><select className="h-9 w-full rounded-md border px-2 text-sm" value={f.page_filter} onChange={(e) => setF({ ...f, page_filter: e.target.value })} data-testid="gsc-page-filter">
            <option value="">All</option><option value="/product/">Products</option><option value="/categories/">Categories</option><option value="/recipes/">Recipes</option><option value="/articles/">Articles</option></select></Field>
          <Field label="Search term contains"><Input value={f.query_filter} onChange={(e) => setF({ ...f, query_filter: e.target.value })} data-testid="gsc-query-filter" /></Field>
          <div className="flex items-end"><Button className={btnPrimary} disabled={busy} onClick={() => run(async () => setRes((await sapi.post("/studio/seo/gsc/performance", f)).data))} data-testid="gsc-load">Load</Button></div>
        </div>
        {res && <>
          <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-4" data-testid="gsc-totals">
            {[["Clicks", "clicks"], ["Impressions", "impressions"], ["CTR", "ctr"], ["Avg position", "position"]].map(([l, k]) => (
              <div key={k} className="rounded-lg bg-[#F1F4EF] p-3"><p className="text-[11px] uppercase text-[#6B7D72]">{l}</p>
                <p className="text-xl font-bold">{k === "ctr" ? `${((t[k] || 0) * 100).toFixed(2)}%` : k === "position" ? (t[k] || 0).toFixed(1) : t[k] || 0}</p><p className="text-[11px] text-[#6B7D72]">vs previous: {delta(k)}</p></div>))}
          </div>
          <table className="mt-3 w-full text-[12.5px]"><thead><tr className="text-left text-[#6B7D72]"><th>{f.dimension}</th><th>Clicks</th><th>Impr.</th><th>CTR</th><th>Pos.</th></tr></thead>
            <tbody>{res.rows.map((r) => <tr key={r.keys.join()} className="border-t"><td className="py-1">{r.keys.join(" · ")}</td><td>{r.clicks}</td><td>{r.impressions}</td><td>{(r.ctr * 100).toFixed(1)}%</td><td>{r.position.toFixed(1)}</td></tr>)}</tbody></table>
          <Muted>{res.range.join(" → ")} · synced {when(res.synced_at)} · {res.note}</Muted>
        </>}
      </Panel>
      <Panel className="p-4"><H>URL inspection</H>
        <div className="flex gap-2"><Input placeholder="https://aaharnest.com/en/product/…" value={url} onChange={(e) => setUrl(e.target.value)} data-testid="gsc-inspect-url" />
          <Button variant="outline" disabled={busy || !url} onClick={() => run(async () => setInsp((await sapi.post("/studio/seo/gsc/inspect", { url })).data))} data-testid="gsc-inspect"><Search className="mr-1 h-3.5 w-3.5" />Inspect</Button>
          <Button variant="outline" disabled={busy} onClick={() => run(async () => { const r = (await sapi.post("/studio/seo/gsc/submit-sitemap")).data; toast.success(`Sitemap submitted: ${r.submitted}`); })} data-testid="gsc-submit-sitemap">Submit sitemap</Button></div>
        {insp && <pre className="mt-2 max-h-64 overflow-auto rounded bg-[#F1F4EF] p-2 text-[11px]" data-testid="gsc-inspect-result">{JSON.stringify(insp.indexStatusResult || insp, null, 2)}</pre>}
        <Muted>Inspection reports Google's view of one URL; it does not request indexing and is quota-limited by Google.</Muted>
      </Panel>
    </div>
  );
}

function Technical() {
  const rows = [["Unique title + meta description per page", "Product pages use the approved Product SEO override, else the product name/description."],
    ["Canonical URL", "Clean /{lang}/path, no query strings — set on every page via the shared SEO hook."],
    ["Robots directives", "index,follow by default; noindex for products marked noindex (also removed from sitemap + feed)."],
    ["Open Graph + Twitter cards", "Title, description, canonical URL, product image, locale (en_IN / hi_IN / or_IN)."],
    ["hreflang", "Interface pages: all 7 locales (en, hi, or, bn, gu, ta, te) + x-default. Product pages: only languages with a human-reviewed translation; others canonicalise to English. Recipes & articles: English only."],
    ["FAQ structured data (AEO)", "Approved product FAQs are emitted as FAQPage JSON-LD on desktop and mobile product pages. Google shows FAQ rich results only for a few site types, but the markup helps answer engines read the page."],
    ["Mobile parity", "Mobile product pages (what Googlebot Smartphone renders) carry the same title, meta, Product/Offer, FAQPage and BreadcrumbList data as desktop."],
    ["Structured data", "Product + Offer (INR, live stock, URL, images, SKU; GTIN only when stored), BreadcrumbList on product pages. No ratings are invented."],
    ["robots.txt at domain root", "Static file generated at build (frontend/scripts/gen-robots.js); /api/robots.txt always reflects the Live website URL set in this Studio."],
    ["Live website URL", "Set under Overview / Integrations — sitemap, feed, canonical, Open Graph, hreflang and JSON-LD use it instead of the preview host."],
    ["Rendering", "Client-rendered React: Google renders JS but may defer it. Recommended at go-live: hosting-level prerendering for /product and /categories."]];
  return <Panel className="p-4" testid="seo-technical"><H>Technical SEO (implemented in code)</H>
    <ul className="space-y-2 text-[13px]">{rows.map(([a, b]) => <li key={a}><b>{a}</b><span className="block text-[#3D5246]">{b}</span></li>)}</ul></Panel>;
}

function Merchant({ integ }) {
  const { data, isLoading } = useSeo("merchant");
  return (
    <div className="space-y-4">
      <ServiceCard svc="merchant" data={integ} />
      {isLoading ? <Muted>Loading…</Muted> : data && <Panel className="p-4" testid="seo-merchant">
        <H>Product feed</H>
        <p className="text-[13px]">Feed URL (register as a scheduled fetch in Merchant Center): <a className="st-mono text-[#1B4D3E] underline" href={data.feed_url} target="_blank" rel="noreferrer" data-testid="merchant-feed-url">{data.feed_url}</a></p>
        <div className="mt-3 grid grid-cols-3 gap-3 text-center">
          <div className="rounded-lg bg-[#F1F4EF] p-3"><p className="text-2xl font-bold" data-testid="merchant-eligible">{data.eligible}</p><Muted>eligible products</Muted></div>
          <div className="rounded-lg bg-[#F1F4EF] p-3"><p className="text-2xl font-bold">{data.excluded.length}</p><Muted>excluded (missing fields)</Muted></div>
          <div className="rounded-lg bg-[#F1F4EF] p-3"><p className="text-2xl font-bold">{data.missing_gtin}</p><Muted>without GTIN (sent as identifier_exists=no)</Muted></div>
        </div>
        <p className="mt-2 text-[12.5px]">Last fetched: {when(data.feed_last_served)}</p>
        {data.excluded.length > 0 && <ul className="mt-2 text-[12.5px]">{data.excluded.map((x) => <li key={x.slug}>• {x.name}: missing {x.missing.join(", ")}</li>)}</ul>}
        <div className="mt-2"><Muted>{data.note}</Muted></div>
      </Panel>}
    </div>
  );
}

function ProductSeo() {
  const qc = useQueryClient();
  const { data, isLoading } = useSeo("products");
  const [q, setQ] = useState("");
  const [edit, setEdit] = useState(null);
  const save = async () => {
    try { await sapi.put(`/studio/seo/products/${edit.slug}`, edit.form); toast.success("SEO approved — page metadata, structured data, sitemap and feed use it now"); setEdit(null); qc.invalidateQueries({ queryKey: ["studio", "seo", "products"] }); }
    catch (e) { toast.error(apiError(e)); }
  };
  if (isLoading) return <Muted>Loading…</Muted>;
  const rows = (data?.products || []).filter((p) => p.name.toLowerCase().includes(q.toLowerCase()));
  return (
    <Panel className="p-4" testid="seo-products">
      <div className="mb-3 flex items-center gap-2"><Input placeholder="Search products" value={q} onChange={(e) => setQ(e.target.value)} data-testid="seo-products-search" className="max-w-xs" />
        <Muted>Suggestions are built only from verified product fields; review before approving.</Muted></div>
      <div className="divide-y divide-[#E5E8E2]">
        {rows.map((p) => (
          <div key={p.slug} className="py-2" data-testid={`seo-product-${p.slug}`}>
            <div className="flex flex-wrap items-center justify-between gap-2 text-[13px]">
              <span><b>{p.name}</b> <span className="text-[#6B7D72]">· {p.seo.seo_title ? "Approved override" : "Auto"}</span>{p.noindex && <Pill tone="warning">noindex</Pill>}</span>
              <span className="flex items-center gap-2">{p.issues.map((i) => <span key={i} className="text-[11px] text-[#8A6212]">{i}</span>)}
                <Button size="sm" variant="outline" onClick={() => setEdit({ slug: p.slug, sug: p.suggested, form: { seo_title: p.seo.seo_title || "", meta_description: p.seo.meta_description || "", image_alt: p.seo.image_alt || "", noindex: !!p.seo.noindex } })} data-testid={`seo-product-edit-${p.slug}`}>Edit SEO</Button></span>
            </div>
            {edit?.slug === p.slug && (
              <div className="mt-2 grid gap-2 rounded-lg bg-[#F8F5EC] p-3 sm:grid-cols-2">
                <Field label={`SEO title (${edit.form.seo_title.length}/60)`}><Input value={edit.form.seo_title} onChange={(e) => setEdit({ ...edit, form: { ...edit.form, seo_title: e.target.value } })} data-testid="seo-edit-title" /></Field>
                <Field label="Image alt text"><Input value={edit.form.image_alt} onChange={(e) => setEdit({ ...edit, form: { ...edit.form, image_alt: e.target.value } })} data-testid="seo-edit-alt" /></Field>
                <div className="sm:col-span-2"><Field label={`Meta description (${edit.form.meta_description.length}/158)`}><Input value={edit.form.meta_description} onChange={(e) => setEdit({ ...edit, form: { ...edit.form, meta_description: e.target.value } })} data-testid="seo-edit-desc" /></Field></div>
                <div className="sm:col-span-2 rounded-md bg-white p-2 text-[12px]" data-testid="seo-edit-preview">
                  <p className="text-[#1a0dab]">{edit.form.seo_title || edit.sug.seo_title}</p><p className="text-[#006621]">…/en/product/{p.slug}</p><p className="text-[#545454]">{edit.form.meta_description || edit.sug.meta_description}</p>
                  <p className="mt-1 text-[#6B7D72]">Suggested slug: {edit.sug.slug} · Regional terms: {edit.sug.search_terms.join(", ") || "—"} · Internal link: {edit.sug.internal_links.join(", ") || "—"}</p></div>
                <label className="flex items-center gap-2 text-[12.5px]"><input type="checkbox" checked={edit.form.noindex} onChange={(e) => setEdit({ ...edit, form: { ...edit.form, noindex: e.target.checked } })} data-testid="seo-edit-noindex" />noindex (hide from Google, sitemap and feed)</label>
                <div className="flex justify-end gap-2 sm:col-span-2">
                  <Button size="sm" variant="ghost" onClick={() => setEdit({ ...edit, form: { ...edit.form, seo_title: edit.sug.seo_title, meta_description: edit.sug.meta_description, image_alt: edit.sug.image_alt } })} data-testid="seo-use-suggestion">Use suggestions</Button>
                  <Button size="sm" variant="outline" onClick={() => setEdit(null)}>Cancel</Button>
                  <Button size="sm" className={btnPrimary} onClick={save} data-testid="seo-edit-save">Approve & publish</Button>
                </div>
              </div>
            )}
          </div>
        ))}
      </div>
    </Panel>
  );
}

function Content() {
  const { data, isLoading } = useSeo("content");
  if (isLoading || !data) return <Muted>Loading…</Muted>;
  return (
    <div className="grid gap-4 lg:grid-cols-2">
      <Panel className="p-4" testid="seo-content-topics"><H>Topic suggestions</H>
        <ul className="space-y-1 text-[13px]">{data.topics.map((t) => <li key={t.topic}>• {t.topic} <span className="text-[11px] text-[#6B7D72]">({t.intent})</span></li>)}</ul>
        <div className="mt-2"><Muted>{data.policy} Write and schedule in Content → Recipes & Articles.</Muted></div></Panel>
      <Panel className="p-4"><H>Articles ({data.articles.length}) · Recipes ({data.recipes})</H>
        <ul className="max-h-72 space-y-1 overflow-y-auto text-[12.5px]">{data.articles.map((a) => <li key={a.slug}>{a.title} — {a.status}, {a.words} words{!a.has_summary && <span className="text-[#8A6212]"> · no meta description</span>}{a.words && a.words < 300 ? <span className="text-[#8A6212]"> · thin</span> : null}</li>)}</ul>
        {data.duplicates.length > 0 && <p className="mt-2 text-[12.5px] text-[#B91C1C]">Possible duplicates: {data.duplicates.map((d) => d.join(" / ")).join("; ")}</p>}
        {data.stale.length > 0 && <p className="mt-1 text-[12.5px] text-[#8A6212]">Not updated in a year: {data.stale.join(", ")}</p>}</Panel>
    </div>
  );
}

function SiteTags({ integ, fields }) {
  const qc = useQueryClient();
  const [f, setF] = useState(null);
  const tags = f || integ?.site_tags || {};
  const save = async () => { try { await sapi.put("/studio/seo/site-tags", tags); toast.success("Saved"); setF(null); qc.invalidateQueries({ queryKey: ["studio", "seo"] }); } catch (e) { toast.error(apiError(e)); } };
  const label = { ga4_measurement_id: "GA4 Measurement ID (G-…)", gtm_container_id: "GTM container ID (GTM-…)", adsense_publisher_id: "AdSense Publisher ID (ca-pub-…)", search_console_verification: "Search Console HTML-tag verification code" };
  return <Panel className="p-4"><div className="grid gap-2 sm:grid-cols-2">
    {fields.map((k) => <Field key={k} label={label[k]}><Input value={tags[k] || ""} onChange={(e) => setF({ ...tags, [k]: e.target.value })} data-testid={`site-tag-${k}`} /></Field>)}
  </div><Button size="sm" className={`mt-3 ${btnPrimary}`} onClick={save} data-testid="site-tags-save">Save site tags</Button>
    <Muted>Only validated IDs are accepted — no free-form scripts. Tags load for visitors only after they accept analytics cookies.</Muted></Panel>;
}

function Config({ integ, keys }) {
  const qc = useQueryClient();
  const [f, setF] = useState(null);
  const cfg = f || integ?.config || {};
  const save = async () => { try { await sapi.put("/studio/seo/integrations", cfg); toast.success("Saved — press Test connection to verify"); setF(null); qc.invalidateQueries({ queryKey: ["studio", "seo"] }); } catch (e) { toast.error(apiError(e)); } };
  const label = { gsc_property: "Search Console property", ga4_property_id: "GA4 Property ID (numeric)", merchant_id: "Merchant Center ID", ads_conversion_id: "Google Ads conversion ID (AW-…)", ads_conversion_label: "Conversion label", adsense_approved: "Google has approved this site in AdSense",
    merchant_data_source_id: "Merchant API data source ID (for real-time push)", merchant_push_enabled: "Push product changes to Merchant Center in real time (Merchant API)" };
  return <Panel className="p-4"><div className="grid gap-2 sm:grid-cols-2">
    {keys.map((k) => ["adsense_approved", "merchant_push_enabled"].includes(k)
      ? <label key={k} className="flex items-center gap-2 text-[13px]"><input type="checkbox" checked={!!cfg[k]} onChange={(e) => setF({ ...cfg, [k]: e.target.checked })} data-testid={`cfg-${k.replace(/_/g, "-")}`} />{label[k]}</label>
      : <Field key={k} label={label[k]}><Input value={cfg[k] || ""} onChange={(e) => setF({ ...cfg, [k]: e.target.value })} data-testid={`cfg-${k}`} /></Field>)}
  </div><Button size="sm" className={`mt-3 ${btnPrimary}`} onClick={save} data-testid="cfg-save">Save</Button></Panel>;
}

const SOURCE = { studio: "Set here", env: "Server default (APP_URL)", request: "Current host (not set)" };

function LiveDomain({ integ }) {
  const qc = useQueryClient();
  const info = integ?.site_url;
  const [val, setVal] = useState(null);
  const [busy, setBusy] = useState(false);
  const [check, setCheck] = useState(null);
  const value = val ?? info?.configured ?? "";
  const result = check?.base === info?.effective ? check : info?.last_check;
  const runCheck = async () => {
    setBusy(true);
    try {
      const r = (await sapi.post("/studio/seo/site-url/check")).data;
      setCheck(r);
      r.ok ? toast.success("Your live domain is ready for Google") : toast.error("Some checks failed — see details below");
    } catch (e) { toast.error(apiError(e)); } finally { setBusy(false); }
  };
  const downloadRobots = async () => {
    try {
      const txt = (await sapi.get("/robots.txt", { responseType: "text", transformResponse: (d) => d })).data;
      const a = document.createElement("a");
      a.href = URL.createObjectURL(new Blob([txt], { type: "text/plain" }));
      a.download = "robots.txt"; document.body.appendChild(a); a.click(); a.remove();
      setTimeout(() => URL.revokeObjectURL(a.href), 1000);
      toast.success("robots.txt downloaded — upload it to the root folder of your live site");
    } catch (e) { toast.error(apiError(e)); }
  };
  const save = async (next) => {
    setBusy(true);
    try {
      const r = (await sapi.put("/studio/seo/site-url", { live_site_url: next })).data;
      toast.success(r.configured ? `Live website set to ${r.configured}` : "Live website URL cleared");
      setVal(null); qc.invalidateQueries({ queryKey: ["studio", "seo"] });
    } catch (e) { toast.error(apiError(e)); } finally { setBusy(false); }
  };
  return (
    <Panel className="p-4" testid="seo-live-domain">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <H>Live website URL</H>
        {info && <Pill tone={info.source === "studio" ? "success" : "warning"} testid="seo-live-domain-source">{SOURCE[info.source]}</Pill>}
      </div>
      <Muted>The address where customers open the store (e.g. https://aaharnest.com). The sitemap, robots.txt, Merchant feed, canonical, Open Graph, hreflang and structured-data URLs all use it. Change it whenever you move hosting.</Muted>
      <form className="mt-3 flex flex-col gap-2 sm:flex-row" onSubmit={(e) => { e.preventDefault(); save(value); }}>
        <Input placeholder="https://www.yourdomain.com" value={value} onChange={(e) => setVal(e.target.value)} inputMode="url" autoComplete="off" data-testid="seo-live-domain-input" className="sm:max-w-md" />
        <Button type="submit" size="sm" className={`h-9 ${btnPrimary}`} disabled={busy || !integ} data-testid="seo-live-domain-save">Save URL</Button>
        {info?.configured && <Button type="button" size="sm" variant="ghost" className="h-9" disabled={busy} onClick={() => save("")} data-testid="seo-live-domain-clear">Clear</Button>}
      </form>
      {info && <dl className="mt-3 grid gap-x-4 gap-y-1 text-[12.5px] sm:grid-cols-2" data-testid="seo-live-domain-effective">
        <div><dt className="text-[#6B7D72]">In use now</dt><dd className="st-mono" data-testid="seo-live-domain-current">{info.effective || "—"}</dd></div>
        <div><dt className="text-[#6B7D72]">Sitemap</dt><dd className="st-mono break-all">{info.sitemap_url}</dd></div>
        <div><dt className="text-[#6B7D72]">Merchant feed</dt><dd className="st-mono break-all">{info.feed_url}</dd></div>
        <div><dt className="text-[#6B7D72]">robots.txt</dt><dd className="st-mono break-all">{info.robots_url}</dd></div>
      </dl>}
      {info && <div className="mt-3 flex flex-wrap gap-2">
        <Button type="button" size="sm" variant="outline" disabled={busy || !info.effective} onClick={runCheck} data-testid="seo-live-domain-check"><PlugZap className="mr-1 h-3.5 w-3.5" />{busy ? "Checking…" : "Check my domain"}</Button>
        <Button type="button" size="sm" variant="outline" onClick={downloadRobots} data-testid="seo-robots-download"><Download className="mr-1 h-3.5 w-3.5" />Download robots.txt</Button>
      </div>}
      {result && <div className="mt-3 rounded-lg bg-[#F8F5EC] p-3" data-testid="seo-domain-check-result">
        <div className="flex flex-wrap items-center justify-between gap-2 text-[12.5px]">
          <b>{result.ok ? "All checks passed" : "Needs attention"}</b>
          <span className="text-[#6B7D72]">Checked {when(result.checked_at)}</span>
        </div>
        <ul className="mt-2 space-y-1.5">
          {result.checks.map((c) => (
            <li key={c.label} className="flex items-start gap-2 text-[12.5px]" data-testid={`seo-domain-check-${c.label.toLowerCase().replace(/[^a-z]+/g, "-")}`}>
              {c.ok ? <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#15803D]" /> : <XCircle className="mt-0.5 h-4 w-4 shrink-0 text-[#B91C1C]" />}
              <span><b>{c.label}</b>{c.status_code ? <span className="text-[#6B7D72]"> · HTTP {c.status_code}{c.ms != null ? ` · ${c.ms} ms` : ""}</span> : null}
                <span className="block break-all text-[#3D5246]">{c.detail}</span></span>
            </li>
          ))}
        </ul>
      </div>}
      <div className="mt-2"><Muted>Your live host must forward /api/… to this backend so the sitemap and feed links resolve. The robots.txt file at the domain root is a static file — use Download robots.txt and upload it to your host's root folder after changing the URL. Order and invoice emails link to this address too.</Muted></div>
    </Panel>
  );
}

const EVENTS = "view_item, add_to_cart, remove_from_cart, search, begin_checkout, purchase (once per order number, real grand total, INR)";

function SitemapTab() {
  const { data, refetch, isFetching } = useSeo("sitemap");
  return <Panel className="p-4" testid="seo-sitemap"><H>Sitemap & indexing monitor</H>{data && <div className="space-y-1 text-[13px]">
    <p>Sitemap: <a className="st-mono text-[#1B4D3E] underline" href={data.url} target="_blank" rel="noreferrer">{data.url}</a> <ExternalLink className="inline h-3 w-3" /></p>
    <p>robots.txt: <a className="st-mono text-[#1B4D3E] underline" href={data.robots_url} target="_blank" rel="noreferrer">{data.robots_url}</a></p>
    <p>Validation: {data.valid ? <Pill tone="success" testid="sitemap-valid">Valid XML</Pill> : <Pill tone="danger" testid="sitemap-valid">Invalid: {data.error}</Pill>} · <b data-testid="sitemap-count">{data.url_count}</b> URLs · generated {when(data.generated_at)}</p>
    <Muted>{data.note} Inclusion in the sitemap does not mean a page is indexed — use URL inspection in Search Console.</Muted></div>}
    <Button size="sm" variant="outline" className="mt-2" onClick={() => refetch()} disabled={isFetching}><RefreshCw className="mr-1 h-3.5 w-3.5" />Regenerate & validate</Button></Panel>;
}

function Audit() {
  const qc = useQueryClient();
  const { data } = useSeo("overview");
  const [busy, setBusy] = useState(false);
  const [res, setRes] = useState(null);
  const a = res || data?.last_audit;
  const run = async () => { setBusy(true); try { setRes((await sapi.post("/studio/seo/audit")).data); qc.invalidateQueries({ queryKey: ["studio", "seo", "overview"] }); } catch (e) { toast.error(apiError(e)); } finally { setBusy(false); } };
  return <Panel className="p-4" testid="seo-audit"><div className="flex items-center justify-between"><H>SEO health audit</H><Button size="sm" className={btnPrimary} onClick={run} disabled={busy} data-testid="seo-audit-run">{busy ? "Running…" : "Run audit now"}</Button></div>
    {a ? <>
      <p className="text-[13px]">Ran {when(a.ran_at)}: <b className="text-[#B91C1C]">{a.counts.high} high</b> · {a.counts.medium} medium · {a.counts.low} low</p>
      <table className="mt-2 w-full text-[12.5px]"><thead><tr className="text-left text-[#6B7D72]"><th>Severity</th><th>Check</th><th>Item</th><th>Recommended fix</th></tr></thead>
        <tbody>{a.issues.map((i, k) => <tr key={k} className="border-t align-top" data-testid="seo-audit-issue"><td className="py-1"><Pill tone={i.severity === "high" ? "danger" : i.severity === "medium" ? "warning" : undefined}>{i.severity}</Pill></td><td>{i.check}</td><td>{i.item}</td><td>{i.fix}</td></tr>)}</tbody></table>
      <div className="mt-2"><Muted>Not checked here: {a.not_checked.join(", ")}. {a.note}</Muted></div></> : <Muted>No audit yet.</Muted>}</Panel>;
}

function Activity() {
  const { data } = useSeo("activity");
  return <Panel className="p-4" testid="seo-activity"><H>Activity logs</H>
    <table className="w-full text-[12.5px]"><thead><tr className="text-left text-[#6B7D72]"><th>When</th><th>Action</th><th>By</th><th>Detail</th></tr></thead>
      <tbody>{(data?.activity || []).map((r, i) => <tr key={i} className="border-t"><td className="py-1">{when(r.at || r.created_at)}</td><td className="st-mono">{r.action}</td><td>{r.actor_email || r.actor?.email || "—"}</td><td className="max-w-xs truncate">{JSON.stringify(r.meta || r.target_id || "")}</td></tr>)}</tbody></table></Panel>;
}

export default function GrowthSeo() {
  const [tab, setTab] = useState("overview");
  const { data: integ } = useSeo("integrations");
  const svc = (k) => <ServiceCard svc={k} data={integ} />;
  const body = {
    overview: <div className="space-y-4"><LiveDomain integ={integ} /><Overview /></div>, gsc: <Gsc integ={integ} />, technical: <Technical />, merchant: <Merchant integ={integ} />, products: <ProductSeo />, content: <Content />,
    ga4: <div className="space-y-4">{svc("ga4")}<SiteTags integ={integ} fields={["ga4_measurement_id"]} /><Config integ={integ} keys={["ga4_property_id"]} /><Panel className="p-4"><Muted>Ecommerce events sent (only after consent): {EVENTS}. No passwords, OTPs, payment or contact data are sent. Traffic and revenue reports appear once the GA4 Data API connection is verified; the first-party traffic counter stays in the Overview dashboard.</Muted></Panel></div>,
    gtm: <div className="space-y-4">{svc("gtm")}<SiteTags integ={integ} fields={["gtm_container_id"]} /><Panel className="p-4"><Muted>When a GTM container is set, GA4 is NOT loaded directly — GTM owns it. The site pushes dataLayer events: virtual_page_view and the ecommerce events ({EVENTS}). Configure GA4 tags in GTM on those events to avoid duplicate page views or purchases.</Muted></Panel></div>,
    ads: <div className="space-y-4">{svc("ads")}<Config integ={integ} keys={["ads_conversion_id", "ads_conversion_label"]} /><Panel className="p-4"><Muted>Nothing here creates campaigns or changes budgets. Paid performance is reported separately from organic Search Console data.</Muted></Panel></div>,
    adsense: <div className="space-y-4">{svc("adsense")}<SiteTags integ={integ} fields={["adsense_publisher_id"]} /><Config integ={integ} keys={["adsense_approved"]} /><Panel className="p-4"><Muted>Ads never render before approval is confirmed, without visitor consent, or on cart, checkout, payment and account pages. AdSense has no effect on SEO rankings.</Muted></Panel></div>,
    sitemap: <div className="space-y-4"><LiveDomain integ={integ} /><SitemapTab /></div>, audit: <Audit />,
    alerts: <AlertsMonitor />, performance: <Performance integ={integ} />, ai: <AiAssistant />, geo: <GeoVisibility />, translations: <Translations />, sync: <SyncLog />,
    integrations: <div className="space-y-4">
      <GoogleConnect />
      <LiveDomain integ={integ} />
      <Panel className="p-4"><p className="text-[13px]">Service account: {integ?.service_account_email ? <b className="st-mono" data-testid="seo-sa-email">{integ.service_account_email}</b> : <span className="text-[#8A6212]" data-testid="seo-sa-missing">not configured (GOOGLE_SERVICE_ACCOUNT_JSON backend secret)</span>}</p>
        <Muted>The key stays on the server and is never shown here. Add the e-mail above as a user in Search Console, GA4 and Merchant Center.</Muted></Panel>
      <Config integ={integ} keys={["gsc_property", "ga4_property_id", "merchant_id", "merchant_data_source_id", "merchant_push_enabled", "ads_conversion_id", "ads_conversion_label"]} />
      <SiteTags integ={integ} fields={["ga4_measurement_id", "gtm_container_id", "adsense_publisher_id", "search_console_verification"]} />
      <div className="grid gap-3 md:grid-cols-2">{["gsc", "ga4", "merchant", "gtm", "ads", "adsense"].map((k) => <div key={k}>{svc(k)}</div>)}</div></div>,
    activity: <Activity />,
  }[tab];
  return (
    <>
      <PageHeader overline="Growth" title="Search & AI Growth Studio" desc="SEO, answer-engine (AEO) and AI-visibility (GEO) management with Google integrations. Statuses turn green only after Google confirms them; no ranking is ever guaranteed." testid="growth-seo-header" />
      <div className="mb-4 flex flex-wrap gap-1.5" role="tablist">
        {TABS.map(([k, l]) => <button key={k} role="tab" aria-selected={tab === k} onClick={() => setTab(k)} data-testid={`seo-tab-${k}`}
          className={`rounded-full px-3 py-1.5 text-[12.5px] font-semibold transition-colors ${tab === k ? "bg-[#1B4D3E] text-white" : "bg-white text-[#3D5246] ring-1 ring-[#D9DED6] hover:bg-[#F1F4EF]"}`}>{l}</button>)}
      </div>
      {body}
    </>
  );
}
