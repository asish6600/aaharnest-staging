import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, Pencil, Trash2, Upload, Download, Eye, Archive } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { sapi, apiError, download } from "@/studio/api";
import { POLICIES } from "@/constants/legal";
import { BannerEditorDialog, BannerPreviewDialog, NEW_BANNER, toForm, toBody } from "@/studio/pages/FestivalBannerEditor";
import { FESTIVAL_META } from "@/lib/festivalMeta";
import { PageHeader, Panel, Toolbar, SearchBox, DataTable, Pill, Field, ConfirmDialog, EmptyState, when, useDebounced, btnPrimary } from "@/studio/ui";

const useInv = () => { const qc = useQueryClient(); return (k) => qc.invalidateQueries({ queryKey: ["studio", k] }); };

/* ---------------- Homepage & Banners (campaigns) ---------------- */
const bannerState = (c) => {
  if (c.is_live) return ["Live now", "success"];
  if (c.status !== "active") return ["Draft", undefined];
  if (c.end_at && new Date(c.end_at) < new Date()) return ["Ended", undefined];
  return ["Scheduled", "warning"];
};

export function Banners() {
  const inv = useInv();
  const [edit, setEdit] = useState(null);
  const [del, setDel] = useState(null);
  const [preview, setPreview] = useState(null);
  const [saving, setSaving] = useState(false);
  const { data, isLoading, error } = useQuery({ queryKey: ["studio", "campaigns"], queryFn: () => sapi.get("/admin/campaigns").then((r) => r.data.campaigns) });
  const save = async (publish) => {
    const body = toBody(edit, publish);
    setSaving(true);
    try {
      if (edit._new) await sapi.post("/admin/campaigns", body); else await sapi.put(`/admin/campaigns/${edit.campaign_slug}`, body);
      toast.success(publish ? "Published — the banner shows while its schedule is live" : "Banner saved");
      inv("campaigns"); setEdit(null);
    } catch (e) { toast.error(apiError(e)); } finally { setSaving(false); }
  };
  const rows = (data || []).slice().sort((a, b) => (b.is_live - a.is_live) || ((b.priority || 0) - (a.priority || 0)));
  return (
    <>
      <PageHeader overline="Content" title="Homepage & Banners" desc="Festival campaigns power the compact animated homepage banner (mobile + desktop). Only active campaigns inside their IST schedule show; on overlap the highest priority wins."
        actions={<Button className={btnPrimary} onClick={() => setEdit(toForm(NEW_BANNER))} data-testid="banner-create-button"><Plus className="mr-1.5 h-4 w-4" />New banner</Button>} />
      <Panel>
        <DataTable rowKey="campaign_slug" loading={isLoading} error={error && apiError(error)} rows={rows} empty="No campaigns" testid="banners-table" columns={[
          { key: "campaign_name", label: "Campaign", render: (c) => <div><div className="font-semibold">{c.campaign_name}</div><div className="st-mono text-[11.5px] text-[#6B7D72]">{c.campaign_slug}</div></div> },
          { key: "festival", label: "Festival", render: (c) => (c.festival ? <span data-testid={`banner-festival-${c.campaign_slug}`}>{FESTIVAL_META[c.festival]?.emoji} {FESTIVAL_META[c.festival]?.label}</span> : <span className="text-[#6B7D72]">—</span>) },
          { key: "priority", label: "Priority", render: (c) => c.priority ?? 0 },
          { key: "discount", label: "Discount", render: (c) => (c.discount_value ? `${c.discount_value}${c.discount_type === "percentage" ? "%" : "₹"}` : "—") },
          { key: "window", label: "Runs (IST)", render: (c) => <span className="text-[12px]">{c.start_at ? when(c.start_at).split(",")[0] : "—"} → {c.end_at ? when(c.end_at).split(",")[0] : "—"}</span> },
          { key: "status", label: "Status", render: (c) => { const [l, tone] = bannerState(c); return <Pill tone={tone} testid={`banner-state-${c.campaign_slug}`}>{l}</Pill>; } },
          { key: "a", label: "", render: (c) => <div className="flex gap-1">
            <Button size="sm" variant="ghost" onClick={() => setPreview(c)} data-testid={`banner-preview-${c.campaign_slug}`}><Eye className="h-4 w-4" /></Button>
            <Button size="sm" variant="ghost" onClick={() => setEdit(toForm(c))} data-testid={`banner-edit-${c.campaign_slug}`}><Pencil className="h-4 w-4" /></Button>
            <Button size="sm" variant="ghost" onClick={() => setDel(c)} data-testid={`banner-delete-${c.campaign_slug}`}><Trash2 className="h-4 w-4 text-[#B91C1C]" /></Button></div> },
        ]} />
      </Panel>
      <BannerEditorDialog form={edit} setForm={setEdit} onSave={save} saving={saving} />
      <BannerPreviewDialog campaign={preview} onClose={() => setPreview(null)} />
      <ConfirmDialog open={!!del} onOpenChange={(o) => !o && setDel(null)} destructive title={`Delete ${del?.campaign_name}?`} description="Prices linked to this campaign return to normal. Audit-logged." confirmLabel="Delete"
        onConfirm={async () => { try { await sapi.delete(`/admin/campaigns/${del.campaign_slug}`); toast.success("Deleted"); inv("campaigns"); setDel(null); } catch (e) { toast.error(apiError(e)); } }} testid="banner-delete-dialog" />
    </>
  );
}

/* ---------------- Recipes & Articles ---------------- */
const sectionsBody = (secs) => secs.map((b) => (b.type === "h" ? `## ${b.text}` : b.type === "ul" ? (b.items || []).map((i) => `- ${i}`).join("\n") : b.text)).join("\n\n");
export function Recipes() {
  const inv = useInv();
  const [kind, setKind] = useState("recipes");
  const [q, setQ] = useState("");
  const [edit, setEdit] = useState(null);
  const [preview, setPreview] = useState(false);
  const dq = useDebounced(q);
  const { data, isLoading, error } = useQuery({ queryKey: ["studio", "pieces", kind, dq], queryFn: () => sapi.get(`/studio/content/${kind}`, { params: { q: dq || undefined } }).then((r) => r.data.items) });
  const lines = (v) => (Array.isArray(v) ? v.map((x) => (typeof x === "string" ? x : x.text || x.name || JSON.stringify(x))).join("\n") : v || "");
  const save = async () => {
    const body = { title: edit.title, summary: edit.summary || edit.excerpt || "", image: edit.image || "", body: typeof edit.body === "string" ? edit.body : "", tags: edit.tags || [], status: edit.status || "DRAFT" };
    if (kind === "recipes" && edit._ing !== undefined) body.ingredients = edit._ing.split("\n").map((s) => s.trim()).filter(Boolean);
    if (kind === "recipes" && edit._steps !== undefined) body.steps = edit._steps.split("\n").map((s) => s.trim()).filter(Boolean);
    try {
      if (edit._new) await sapi.post(`/studio/content/${kind}`, body); else await sapi.put(`/studio/content/${kind}/${edit.slug}`, body);
      toast.success(body.status === "PUBLISHED" ? "Published to the storefront" : "Saved as draft"); inv("pieces"); setEdit(null);
    } catch (e) { toast.error(apiError(e)); }
  };
  return (
    <>
      <PageHeader overline="Content" title="Recipes & Articles" desc="Edits here are kept even when the catalogue seed runs again."
        actions={<Button className={btnPrimary} onClick={() => setEdit({ _new: true, title: "", summary: "", image: "", body: "", status: "DRAFT" })} data-testid="piece-create-button"><Plus className="mr-1.5 h-4 w-4" />New {kind === "recipes" ? "recipe" : "article"}</Button>} />
      <Panel>
        <Toolbar>
          <Tabs value={kind} onValueChange={setKind}><TabsList><TabsTrigger value="recipes" data-testid="tab-recipes">Recipes</TabsTrigger><TabsTrigger value="articles" data-testid="tab-articles">Articles</TabsTrigger></TabsList></Tabs>
          <SearchBox value={q} onChange={setQ} placeholder="Search title" testid="pieces-search-input" />
        </Toolbar>
        <DataTable rowKey="slug" loading={isLoading} error={error && apiError(error)} rows={data} empty={`No ${kind}`} testid="pieces-table" columns={[
          { key: "img", label: "", className: "w-12", render: (p) => (p.image ? <img src={p.image} alt="" className="h-9 w-9 rounded-md object-cover" /> : <div className="h-9 w-9 rounded-md bg-[#EDF2EE]" />) },
          { key: "title", label: "Title", render: (p) => <div><div className="font-semibold">{p.title}</div><div className="st-mono text-[11.5px] text-[#6B7D72]">{p.slug}</div></div> },
          { key: "admin_managed", label: "Source", render: (p) => (p.admin_managed ? "Studio" : "Seed") },
          { key: "status", label: "Status", render: (p) => <Pill>{p.status || "PUBLISHED"}</Pill> },
          { key: "a", label: "", render: (p) => <Button size="sm" variant="ghost" onClick={() => setEdit({ ...p, ...(kind === "articles" && !p.body && p.sections?.length ? { body: sectionsBody(p.sections) } : {}), _ing: lines(p.ingredients), _steps: lines(p.steps || p.method) })} data-testid={`piece-edit-${p.slug}`}><Pencil className="h-4 w-4" /></Button> },
        ]} />
      </Panel>
      <Dialog open={!!edit} onOpenChange={(o) => { if (!o) { setEdit(null); setPreview(false); } }}>
        <DialogContent className="studio-root max-h-[90vh] max-w-2xl overflow-y-auto" data-testid="piece-dialog">
          <DialogHeader><DialogTitle className="st-serif">{edit?._new ? "New" : "Edit"} {kind === "recipes" ? "recipe" : "article"}</DialogTitle></DialogHeader>
          {edit && !preview && <div className="space-y-3">
            <Field label="Title"><Input value={edit.title} onChange={(e) => setEdit({ ...edit, title: e.target.value })} data-testid="piece-title-input" /></Field>
            <Field label="Summary"><Textarea rows={2} value={edit.summary || edit.excerpt || ""} onChange={(e) => setEdit({ ...edit, summary: e.target.value })} data-testid="piece-summary-input" /></Field>
            <Field label="Image URL"><Input value={edit.image || ""} onChange={(e) => setEdit({ ...edit, image: e.target.value })} data-testid="piece-image-input" /></Field>
            {kind === "recipes" && <><Field label="Ingredients" hint="One per line"><Textarea rows={4} value={edit._ing || ""} onChange={(e) => setEdit({ ...edit, _ing: e.target.value })} data-testid="piece-ingredients-input" /></Field>
              <Field label="Steps" hint="One per line"><Textarea rows={4} value={edit._steps || ""} onChange={(e) => setEdit({ ...edit, _steps: e.target.value })} data-testid="piece-steps-input" /></Field></>}
            {(kind === "articles" || typeof edit.body === "string") && <Field label={kind === "articles" ? "Body (## for headings, - for bullet points, blank line between paragraphs)" : "Body"}><Textarea rows={kind === "articles" ? 14 : 6} value={typeof edit.body === "string" ? edit.body : ""} onChange={(e) => setEdit({ ...edit, body: e.target.value })} data-testid="piece-body-input" /></Field>}
            <Field label="Status"><Select value={edit.status || "DRAFT"} onValueChange={(v) => setEdit({ ...edit, status: v })}><SelectTrigger data-testid="piece-status-select"><SelectValue /></SelectTrigger><SelectContent><SelectItem value="PUBLISHED">Published</SelectItem><SelectItem value="DRAFT">Draft</SelectItem></SelectContent></Select></Field>
          </div>}
          {edit && preview && <article className="st-prose rounded-xl border border-[#E5EBE6] p-5" data-testid="piece-preview">
            <div className="st-overline">Preview</div>{edit.image && <img src={edit.image} alt="" className="my-3 max-h-60 w-full rounded-lg object-cover" />}
            <h2 className="st-serif text-[26px] font-semibold">{edit.title}</h2><p className="text-[#4B5E53]">{edit.summary || edit.excerpt}</p>
            {edit._ing && <><h4 className="mt-3 font-semibold">Ingredients</h4><ul className="list-disc pl-5">{edit._ing.split("\n").filter(Boolean).map((l) => <li key={l}>{l}</li>)}</ul></>}
            {typeof edit.body === "string" && edit.body.split("\n\n").map((p, i) => (p.startsWith("## ") ? <h3 key={i} className="mt-3 font-semibold">{p.slice(3)}</h3>
              : p.startsWith("- ") ? <ul key={i} className="list-disc pl-5">{p.split("\n").map((l, j) => <li key={j}>{l.replace(/^- /, "")}</li>)}</ul> : <p key={i}>{p}</p>))}
          </article>}
          <DialogFooter className="gap-2"><Button variant="outline" onClick={() => setPreview((v) => !v)} data-testid="piece-preview-toggle"><Eye className="mr-1.5 h-4 w-4" />{preview ? "Back to edit" : "Preview"}</Button><Button className={btnPrimary} onClick={save} data-testid="piece-save">Save</Button></DialogFooter>
        </DialogContent>
      </Dialog>
    </>
  );
}

/* ---------------- FAQs ---------------- */
export function Faqs() {
  const inv = useInv();
  const [edit, setEdit] = useState(null);
  const [del, setDel] = useState(null);
  const { data, isLoading, error } = useQuery({ queryKey: ["studio", "faqs"], queryFn: () => sapi.get("/studio/faqs").then((r) => r.data.items) });
  const save = async () => {
    try { if (edit.id) await sapi.put(`/studio/faqs/${edit.id}`, edit); else await sapi.post("/studio/faqs", edit); toast.success(edit.status === "PUBLISHED" ? "FAQ published" : "FAQ saved as draft"); inv("faqs"); setEdit(null); }
    catch (e) { toast.error(apiError(e)); }
  };
  return (
    <>
      <PageHeader overline="Content" title="FAQs" desc="Published FAQs are added to the storefront FAQ page, after the built-in questions."
        actions={<Button className={btnPrimary} onClick={() => setEdit({ question: "", answer: "", group: "More questions", order: 0, status: "DRAFT" })} data-testid="faq-create-button"><Plus className="mr-1.5 h-4 w-4" />New FAQ</Button>} />
      <Panel>
        <DataTable loading={isLoading} error={error && apiError(error)} rows={data} empty="No custom FAQs yet" emptyHint="The storefront still shows its built-in FAQ set." testid="faqs-table" columns={[
          { key: "question", label: "Question", render: (f) => <div><div className="font-semibold">{f.question}</div><div className="line-clamp-1 text-[12px] text-[#6B7D72]">{f.answer}</div></div> },
          { key: "group", label: "Group" },
          { key: "status", label: "Status", render: (f) => <Pill>{f.status}</Pill> },
          { key: "updated_at", label: "Updated", render: (f) => when(f.updated_at) },
          { key: "a", label: "", render: (f) => <div className="flex gap-1"><Button size="sm" variant="ghost" onClick={() => setEdit({ ...f })} data-testid={`faq-edit-${f.id}`}><Pencil className="h-4 w-4" /></Button><Button size="sm" variant="ghost" onClick={() => setDel(f)} data-testid={`faq-delete-${f.id}`}><Trash2 className="h-4 w-4 text-[#B91C1C]" /></Button></div> },
        ]} />
      </Panel>
      <Dialog open={!!edit} onOpenChange={(o) => !o && setEdit(null)}>
        <DialogContent className="studio-root max-w-lg" data-testid="faq-dialog">
          <DialogHeader><DialogTitle className="st-serif">{edit?.id ? "Edit FAQ" : "New FAQ"}</DialogTitle></DialogHeader>
          {edit && <div className="space-y-3">
            <Field label="Question"><Input value={edit.question} onChange={(e) => setEdit({ ...edit, question: e.target.value })} data-testid="faq-question-input" /></Field>
            <Field label="Answer"><Textarea rows={4} value={edit.answer} onChange={(e) => setEdit({ ...edit, answer: e.target.value })} data-testid="faq-answer-input" /></Field>
            <div className="grid grid-cols-2 gap-3"><Field label="Group heading"><Input value={edit.group} onChange={(e) => setEdit({ ...edit, group: e.target.value })} data-testid="faq-group-input" /></Field>
              <Field label="Status"><Select value={edit.status} onValueChange={(v) => setEdit({ ...edit, status: v })}><SelectTrigger data-testid="faq-status-select"><SelectValue /></SelectTrigger><SelectContent><SelectItem value="PUBLISHED">Published</SelectItem><SelectItem value="DRAFT">Draft</SelectItem></SelectContent></Select></Field></div>
            {edit.question && <div className="rounded-xl border border-dashed border-[#CFDBD2] p-3 text-[13px]" data-testid="faq-preview"><div className="st-overline mb-1">Preview</div><div className="font-semibold">{edit.question}</div><p className="mt-1 text-[#4B5E53]">{edit.answer}</p></div>}
          </div>}
          <DialogFooter><Button variant="outline" onClick={() => setEdit(null)}>Cancel</Button><Button className={btnPrimary} onClick={save} data-testid="faq-save">Save</Button></DialogFooter>
        </DialogContent>
      </Dialog>
      <ConfirmDialog open={!!del} onOpenChange={(o) => !o && setDel(null)} destructive title="Remove this FAQ?" description="It is unpublished and removed from this list." confirmLabel="Remove"
        onConfirm={async () => { try { await sapi.delete(`/studio/faqs/${del.id}`); toast.success("FAQ removed"); inv("faqs"); setDel(null); } catch (e) { toast.error(apiError(e)); } }} testid="faq-delete-dialog" />
    </>
  );
}

/* ---------------- Legal pages ---------------- */
const LEGAL_LABEL = { privacy: "Privacy Policy", terms: "Terms of Use", shipping: "Shipping Policy", returns: "Return & Refund Policy", cancellation: "Cancellation Policy", disclaimer: "Disclaimer" };

export function Legal() {
  const inv = useInv();
  const [slug, setSlug] = useState(null);
  const [draft, setDraft] = useState(null);
  const [preview, setPreview] = useState(false);
  const [confirm, setConfirm] = useState(false);
  const { data, isLoading, error } = useQuery({ queryKey: ["studio", "legal"], queryFn: () => sapi.get("/studio/legal").then((r) => r.data.items) });
  const open = async (s) => {
    const { data: d } = await sapi.get(`/studio/legal/${s}`);
    setSlug(s); setPreview(false);
    // Start from the live text: Studio draft → published override → built-in storefront policy.
    const builtIn = POLICIES[s] && { title: POLICIES[s].title, intro: POLICIES[s].intro, sections: POLICIES[s].sections.map(([h, pts]) => ({ heading: h, body: pts.join("\n") })) };
    setDraft(d.page.draft || d.page.published || builtIn || { title: LEGAL_LABEL[s], intro: "", sections: [{ heading: "", body: "" }] });
  };
  const saveDraft = async () => { try { await sapi.put(`/studio/legal/${slug}/draft`, draft); toast.success("Draft saved (not live yet)"); inv("legal"); } catch (e) { toast.error(apiError(e)); } };
  const publish = async () => { try { await sapi.put(`/studio/legal/${slug}/draft`, draft); await sapi.post(`/studio/legal/${slug}/publish`); toast.success("Published — the storefront now shows this version"); inv("legal"); setConfirm(false); setSlug(null); } catch (e) { toast.error(apiError(e)); } };
  const sec = (i, k, v) => setDraft({ ...draft, sections: draft.sections.map((s, j) => (j === i ? { ...s, [k]: v } : s)) });
  return (
    <>
      <PageHeader overline="Compliance" title="Legal Pages" desc="Until you publish an override, the storefront shows its built-in policy text. Every publish is versioned and audit-logged." />
      <Panel>
        <DataTable rowKey="slug" loading={isLoading} error={error && apiError(error)} rows={data} testid="legal-table" columns={[
          { key: "slug", label: "Policy", render: (p) => <span className="font-semibold">{LEGAL_LABEL[p.slug]}</span> },
          { key: "pub", label: "Storefront shows", render: (p) => (p.published ? <Pill tone="success">Studio version</Pill> : <Pill tone="neutral">Built-in text</Pill>) },
          { key: "when", label: "Last published", render: (p) => (p.published ? `${when(p.published.published_at)} · ${p.published.published_by}` : "—") },
          { key: "draft", label: "Draft", render: (p) => (p.draft ? when(p.draft.saved_at) : "—") },
          { key: "a", label: "", render: (p) => <Button size="sm" variant="ghost" onClick={() => open(p.slug)} data-testid={`legal-edit-${p.slug}`}><Pencil className="h-4 w-4" /></Button> },
        ]} />
      </Panel>
      <Dialog open={!!slug} onOpenChange={(o) => !o && setSlug(null)}>
        <DialogContent className="studio-root max-h-[90vh] max-w-3xl overflow-y-auto" data-testid="legal-dialog">
          <DialogHeader><DialogTitle className="st-serif">{LEGAL_LABEL[slug]}</DialogTitle></DialogHeader>
          {draft && !preview && <div className="space-y-3">
            <Field label="Title"><Input value={draft.title} onChange={(e) => setDraft({ ...draft, title: e.target.value })} data-testid="legal-title-input" /></Field>
            <Field label="Introduction"><Textarea rows={3} value={draft.intro} onChange={(e) => setDraft({ ...draft, intro: e.target.value })} data-testid="legal-intro-input" /></Field>
            {draft.sections.map((s, i) => (
              <div key={i} className="rounded-xl border border-[#E5EBE6] p-3">
                <div className="flex gap-2"><Input placeholder="Section heading" value={s.heading} onChange={(e) => sec(i, "heading", e.target.value)} data-testid={`legal-section-heading-${i}`} />
                  <Button variant="ghost" size="sm" onClick={() => setDraft({ ...draft, sections: draft.sections.filter((_, j) => j !== i) })}><Trash2 className="h-4 w-4" /></Button></div>
                <Textarea className="mt-2" rows={4} placeholder="Section text — one point per line" value={s.body} onChange={(e) => sec(i, "body", e.target.value)} data-testid={`legal-section-body-${i}`} />
              </div>
            ))}
            <Button variant="outline" size="sm" onClick={() => setDraft({ ...draft, sections: [...draft.sections, { heading: "", body: "" }] })} data-testid="legal-add-section"><Plus className="mr-1 h-4 w-4" />Add section</Button>
          </div>}
          {draft && preview && <article className="st-prose" data-testid="legal-preview"><div className="st-overline">Preview — not live</div><h2 className="st-serif mt-2 text-[30px] font-semibold">{draft.title}</h2><p className="text-[#4B5E53]">{draft.intro}</p>
            {draft.sections.map((s, i) => <section key={i} className="mt-4"><h3 className="st-serif text-[19px] font-semibold">{s.heading}</h3>{s.body.split("\n\n").map((p, j) => <p key={j}>{p}</p>)}</section>)}</article>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setPreview((v) => !v)} data-testid="legal-preview-toggle"><Eye className="mr-1.5 h-4 w-4" />{preview ? "Edit" : "Preview"}</Button>
            <Button variant="outline" onClick={saveDraft} data-testid="legal-save-draft">Save draft</Button>
            <Button className={btnPrimary} onClick={() => setConfirm(true)} data-testid="legal-publish">Publish</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
      <ConfirmDialog open={confirm} onOpenChange={setConfirm} title={`Publish ${LEGAL_LABEL[slug]}?`} description="Customers will see this text immediately. The previous version is kept in history." confirmLabel="Publish" onConfirm={publish} testid="legal-publish-dialog" />
    </>
  );
}

/* ---------------- Certifications & supplier documents ---------------- */
const DOC_LABEL = { ORGANIC_CERTIFICATE: "Organic certificate", FSSAI_LICENSE: "FSSAI licence", SUPPLIER_AGREEMENT: "Supplier agreement", LAB_REPORT: "Lab report", INVOICE: "Purchase invoice", OTHER: "Other" };

export function Documents() {
  const inv = useInv();
  const [q, setQ] = useState("");
  const [up, setUp] = useState(null);
  const [busy, setBusy] = useState(false);
  const [arch, setArch] = useState(null);
  const dq = useDebounced(q);
  const { data, isLoading, error } = useQuery({ queryKey: ["studio", "documents", dq], queryFn: () => sapi.get("/studio/documents", { params: { q: dq || undefined } }).then((r) => r.data) });
  const submit = async () => {
    const fd = new FormData();
    Object.entries(up).forEach(([k, v]) => v != null && fd.append(k, v));
    setBusy(true);
    try { await sapi.post("/studio/documents", fd); toast.success("Document stored securely"); inv("documents"); setUp(null); } catch (e) { toast.error(apiError(e, "Upload failed.")); } finally { setBusy(false); }
  };
  return (
    <>
      <PageHeader overline="Compliance" title="Organic Certifications & Supplier Documents" desc="Private files — not publicly reachable. PDF, JPG, PNG or WEBP up to 10 MB; file content is verified on upload."
        actions={<Button className={btnPrimary} onClick={() => setUp({ title: "", doc_type: "ORGANIC_CERTIFICATE", supplier: "", number: "", issued_by: "", valid_until: "", product_slugs: "", file: null })} data-testid="document-upload-button"><Upload className="mr-1.5 h-4 w-4" />Upload document</Button>} />
      <Panel>
        <Toolbar><SearchBox value={q} onChange={setQ} placeholder="Title, supplier, number, product" testid="documents-search-input" /></Toolbar>
        {!isLoading && !error && data?.items?.length === 0 ? <div className="py-14"><EmptyState title="No documents uploaded" hint="Upload organic certificates, FSSAI licences and supplier agreements to track their expiry." testid="documents-empty" /></div> :
          <DataTable loading={isLoading} error={error && apiError(error)} rows={data?.items} testid="documents-table" columns={[
            { key: "title", label: "Document", render: (d) => <div><div className="font-semibold">{d.title}</div><div className="text-[11.5px] text-[#6B7D72]">{DOC_LABEL[d.doc_type]} · {d.original_filename}</div></div> },
            { key: "supplier", label: "Supplier / issuer", render: (d) => <div>{d.supplier || "—"}<div className="text-[11.5px] text-[#6B7D72]">{d.issued_by}</div></div> },
            { key: "number", label: "Number", render: (d) => <span className="st-mono text-[12px]">{d.number || "—"}</span> },
            { key: "valid_until", label: "Valid until", render: (d) => d.valid_until || "—" },
            { key: "validity", label: "Validity", render: (d) => <Pill>{d.validity}</Pill> },
            { key: "a", label: "", render: (d) => <div className="flex gap-1"><Button size="sm" variant="ghost" onClick={() => download(`/studio/documents/${d.id}/file`, d.original_filename || "document").catch((e) => toast.error(apiError(e)))} data-testid={`document-download-${d.id}`}><Download className="h-4 w-4" /></Button>
              <Button size="sm" variant="ghost" onClick={() => setArch(d)} data-testid={`document-archive-${d.id}`}><Archive className="h-4 w-4 text-[#B45309]" /></Button></div> },
          ]} />}
      </Panel>
      <Dialog open={!!up} onOpenChange={(o) => !o && setUp(null)}>
        <DialogContent className="studio-root max-w-lg" data-testid="document-dialog">
          <DialogHeader><DialogTitle className="st-serif">Upload document</DialogTitle></DialogHeader>
          {up && <div className="grid gap-3 sm:grid-cols-2">
            <div className="sm:col-span-2"><Field label="Title"><Input value={up.title} onChange={(e) => setUp({ ...up, title: e.target.value })} data-testid="document-title-input" /></Field></div>
            <Field label="Type"><Select value={up.doc_type} onValueChange={(v) => setUp({ ...up, doc_type: v })}><SelectTrigger data-testid="document-type-select"><SelectValue /></SelectTrigger><SelectContent>{Object.entries(DOC_LABEL).map(([k, v]) => <SelectItem key={k} value={k}>{v}</SelectItem>)}</SelectContent></Select></Field>
            <Field label="Valid until"><Input type="date" value={up.valid_until} onChange={(e) => setUp({ ...up, valid_until: e.target.value })} data-testid="document-valid-input" /></Field>
            <Field label="Supplier"><Input value={up.supplier} onChange={(e) => setUp({ ...up, supplier: e.target.value })} data-testid="document-supplier-input" /></Field>
            <Field label="Certificate / licence no."><Input value={up.number} onChange={(e) => setUp({ ...up, number: e.target.value })} data-testid="document-number-input" /></Field>
            <Field label="Issued by"><Input value={up.issued_by} onChange={(e) => setUp({ ...up, issued_by: e.target.value })} /></Field>
            <Field label="Product slugs" hint="Comma-separated"><Input value={up.product_slugs} onChange={(e) => setUp({ ...up, product_slugs: e.target.value })} /></Field>
            <div className="sm:col-span-2"><Field label="File"><Input type="file" accept=".pdf,.jpg,.jpeg,.png,.webp" onChange={(e) => setUp({ ...up, file: e.target.files?.[0] || null })} data-testid="document-file-input" /></Field></div>
          </div>}
          <DialogFooter><Button variant="outline" onClick={() => setUp(null)}>Cancel</Button><Button className={btnPrimary} disabled={busy || !up?.file || (up?.title || "").length < 3} onClick={submit} data-testid="document-upload-submit">Upload</Button></DialogFooter>
        </DialogContent>
      </Dialog>
      <ConfirmDialog open={!!arch} onOpenChange={(o) => !o && setArch(null)} title={`Archive ${arch?.title}?`} description="The file is retained for records but hidden from this list. Audit-logged." confirmLabel="Archive"
        onConfirm={async () => { try { await sapi.delete(`/studio/documents/${arch.id}`); toast.success("Archived"); inv("documents"); setArch(null); } catch (e) { toast.error(apiError(e)); } }} testid="document-archive-dialog" />
    </>
  );
}

/* ---------------- FSSAI & ISO trust marks ---------------- */
function TrustMarkCard({ k, m, onSaved }) {
  const [f, setF] = useState({ number: m.number || "", valid_until: m.valid_until || "", enabled: m.enabled });
  const [busy, setBusy] = useState(false);
  const [rm, setRm] = useState(false);
  const logo = m.logo_url ? (m.logo_url.startsWith("/api") ? `${process.env.REACT_APP_BACKEND_URL || ""}${m.logo_url}` : m.logo_url) : "";
  const save = async () => {
    setBusy(true);
    try { await sapi.put(`/studio/trust-marks/${k}`, f); toast.success(f.number ? `${m.label} details saved — shown on the storefront when enabled` : `${m.label} saved as a placeholder — hidden on the live site until a real number is entered`); onSaved(); }
    catch (e) { toast.error(apiError(e)); } finally { setBusy(false); }
  };
  const upload = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const fd = new FormData();
    fd.append("file", file);
    setBusy(true);
    try { await sapi.post(`/studio/trust-marks/${k}/logo`, fd); toast.success("Official logo uploaded"); onSaved(); }
    catch (er) { toast.error(apiError(er, "Upload failed.")); } finally { setBusy(false); e.target.value = ""; }
  };
  return (
    <Panel className="p-5" testid={`trust-card-${k}`}>
      <div className="flex items-start gap-4">
        <div className="flex h-20 w-20 shrink-0 items-center justify-center overflow-hidden rounded-2xl border border-[#E5EBE6] bg-white" data-testid={`trust-logo-preview-${k}`}>
          {logo ? <img src={logo} alt={`${m.label} logo`} className="h-full w-full object-contain p-1.5" /> : <span className="px-2 text-center text-[11px] text-[#6B7D72]">Placeholder mark in use</span>}
        </div>
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h3 className="st-serif text-[19px] font-semibold">{m.label}</h3>
            <div className="flex flex-wrap gap-1.5">
            {m.placeholder || m.expired ? null : <Pill tone={f.enabled ? "success" : "neutral"}>{f.enabled ? "Shown" : "Hidden"}</Pill>}
            {m.placeholder && <Pill tone="warning" testid={`trust-placeholder-${k}`}>Placeholder — hidden on the live site</Pill>}
            {m.expired && <Pill tone="danger" testid={`trust-expired-${k}`}>Expired — hidden on the live site</Pill>}
            </div>
          </div>
          <p className="text-[12.5px] text-[#526359]">{m.subtitle}</p>
          <div className="mt-2 flex flex-wrap gap-2">
            <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-md border border-[#DCE5DE] bg-white px-3 py-1.5 text-[12.5px] font-semibold hover:border-[#1B4D3E]/50" data-testid={`trust-logo-upload-${k}`}>
              <Upload className="h-3.5 w-3.5" />{logo ? "Replace logo" : "Upload official logo"}
              <input type="file" accept="image/png,image/jpeg,image/webp" className="hidden" onChange={upload} data-testid={`trust-logo-input-${k}`} />
            </label>
            {logo && <Button size="sm" variant="outline" onClick={() => setRm(true)} data-testid={`trust-logo-remove-${k}`}>Remove logo</Button>}
          </div>
        </div>
      </div>
      <div className="mt-4 grid gap-3 sm:grid-cols-2">
        <Field label={k === "fssai" ? "FSSAI licence number (14 digits)" : "Certificate number"}>
          <Input value={f.number} onChange={(e) => setF({ ...f, number: e.target.value })} className="st-mono" placeholder={k === "fssai" ? "10026XXXXXXXXX" : "e.g. IN-22000-1234"} data-testid={`trust-number-${k}`} />
        </Field>
        <Field label="Valid until"><Input type="date" value={f.valid_until} onChange={(e) => setF({ ...f, valid_until: e.target.value })} data-testid={`trust-valid-${k}`} /></Field>
      </div>
      <div className="mt-4 flex items-center justify-between">
        <label className="flex items-center gap-2 text-[13px]"><input type="checkbox" checked={f.enabled} onChange={(e) => setF({ ...f, enabled: e.target.checked })} className="h-4 w-4 accent-[#1B4D3E]" data-testid={`trust-enabled-${k}`} />Show on website</label>
        <Button className={btnPrimary} disabled={busy} onClick={save} data-testid={`trust-save-${k}`}>Save</Button>
      </div>
      {m.updated_by && <p className="mt-2 text-[11.5px] text-[#6B7D72]">Last updated {when(m.updated_at)} by {m.updated_by}</p>}
      <ConfirmDialog open={rm} onOpenChange={setRm} title={`Remove the ${m.label} logo?`} description="The website falls back to the placeholder mark." confirmLabel="Remove" destructive testid={`trust-logo-remove-dialog-${k}`}
        onConfirm={async () => { try { await sapi.delete(`/studio/trust-marks/${k}/logo`); toast.success("Logo removed"); onSaved(); setRm(false); } catch (e) { toast.error(apiError(e)); } }} />
    </Panel>
  );
}

export function TrustMarks() {
  const inv = useInv();
  const { data, isLoading, error } = useQuery({ queryKey: ["studio", "trust-marks"], queryFn: () => sapi.get("/studio/trust-marks").then((r) => r.data.marks) });
  return (
    <>
      <PageHeader overline="Compliance" title="FSSAI & ISO Marks" desc="Licence numbers and official logos shown in the website footer and on every product page. Logos: PNG, JPG or WEBP up to 2 MB. Changes are audit-logged." />
      {isLoading && <div className="grid gap-5 lg:grid-cols-3">{[0, 1, 2].map((i) => <div key={i} className="st-card h-64 animate-pulse" />)}</div>}
      {error && <div className="text-[#B91C1C]">{apiError(error)}</div>}
      {data && <div className="grid gap-5 lg:grid-cols-3">{Object.entries(data).map(([k, m]) => <TrustMarkCard key={`${k}-${m.updated_at}-${m.logo_url}`} k={k} m={m} onSaved={() => inv("trust-marks")} />)}</div>}
    </>
  );
}
