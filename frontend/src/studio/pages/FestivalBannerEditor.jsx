/**
 * Admin Studio — festival banner editor with live mobile / desktop preview.
 * Everything the storefront banner shows is set here: festival, artwork (starter or upload),
 * animation preset + intensity, copy, discount, linked products/category, schedule (Asia/Kolkata),
 * priority and activation.
 */
import { useMemo, useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Upload, RotateCcw, Play, Pause, Search, X, Smartphone, Monitor } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { sapi, apiError } from "@/studio/api";
import { Field, btnPrimary } from "@/studio/ui";
import { FestivalBanner } from "@/components/festival/FestivalBanner";
import { FESTIVAL_KEYS, FESTIVAL_META, ANIM_PRESETS, PRESET_LABEL, INTENSITIES, INTENSITY_LABEL, starterArt, toIstInput, discountLabel } from "@/lib/festivalMeta";

const NONE = "__none";
const WIDTHS = [320, 360, 375, 390, 430];

export const NEW_BANNER = {
  _new: true, campaign_name: "", description: "", discount_type: "percentage", discount_value: 0, max_discount_label: "",
  cta_text: "Shop now", banner_image: "", theme: "launch", status: "inactive", festival: "diwali", animation_preset: "auto",
  animation_intensity: "standard", heading: "", subtitle: "", priority: 10, target_category: "", product_slugs: [], emoji: "",
};

/** Studio row -> editable form state (dates shown in Asia/Kolkata). */
export const toForm = (c) => ({ ...NEW_BANNER, ...c, _new: !!c._new, _start: toIstInput(c.start_at), _end: toIstInput(c.end_at), product_slugs: c.product_slugs || [] });

/** Form state -> API body. datetime-local values are sent naive; the API reads them as Asia/Kolkata. */
export const toBody = (f, publish) => {
  const { _start, _end, _new, is_live, ...rest } = f;
  return { ...rest, start_at: _start || null, end_at: _end || null, status: publish ? "active" : rest.status,
    discount_value: Number(rest.discount_value) || 0, priority: Number(rest.priority) || 0 };
};

/** Banner as the storefront would render it, from form state. */
const previewCampaign = (f) => ({ ...f, start_at: f._start || f.start_at, has_products: (f.product_slugs || []).length > 0 });

/* ---------------- live preview ---------------- */
export function BannerLivePreview({ form, testid = "banner-live-preview" }) {
  const [width, setWidth] = useState(375);
  const [motion, setMotion] = useState("auto");
  const [replay, setReplay] = useState(0);
  const c = previewCampaign(form);
  const desktop = width === "desktop";
  const scale = 0.37;
  return (
    <div className="space-y-3" data-testid={testid}>
      <div className="flex flex-wrap items-center gap-1.5">
        {WIDTHS.map((w) => (
          <button key={w} type="button" onClick={() => setWidth(w)} data-testid={`viewport-${w}`}
            className={`rounded-md border px-2 py-1 text-[11.5px] font-semibold transition-colors ${width === w ? "border-[#1B4D3E] bg-[#1B4D3E] text-white" : "border-[#D9DED6] bg-white text-[#3D5246] hover:bg-[#F1F4EF]"}`}>
            <Smartphone className="mr-0.5 inline h-3 w-3" />{w}
          </button>
        ))}
        <button type="button" onClick={() => setWidth("desktop")} data-testid="viewport-desktop"
          className={`rounded-md border px-2 py-1 text-[11.5px] font-semibold transition-colors ${desktop ? "border-[#1B4D3E] bg-[#1B4D3E] text-white" : "border-[#D9DED6] bg-white text-[#3D5246] hover:bg-[#F1F4EF]"}`}>
          <Monitor className="mr-0.5 inline h-3 w-3" />Desktop
        </button>
      </div>
      <div className="flex items-center gap-1.5">
        <Button type="button" size="sm" variant="outline" onClick={() => setMotion(motion === "auto" ? "static" : "auto")} data-testid="preview-motion-toggle">
          {motion === "auto" ? <><Pause className="mr-1 h-3.5 w-3.5" />Show static fallback</> : <><Play className="mr-1 h-3.5 w-3.5" />Show animation</>}
        </Button>
        <Button type="button" size="sm" variant="ghost" onClick={() => setReplay((r) => r + 1)} data-testid="preview-replay"><RotateCcw className="mr-1 h-3.5 w-3.5" />Replay</Button>
        <span className="text-[11px] text-[#6B7D72]">{motion === "static" ? "What reduced-motion visitors see" : "Animated preview · not published"}</span>
      </div>

      {desktop ? (
        <div className="overflow-hidden rounded-xl border border-[#D9DED6] bg-[#F8F5EC] p-3" data-testid="preview-desktop-frame">
          <div style={{ width: 1180 * scale, height: 96 * scale }}>
            <div style={{ width: 1180, transform: `scale(${scale})`, transformOrigin: "top left" }}>
              <FestivalBanner key={`d${replay}`} campaign={c} preview motion={motion} />
            </div>
          </div>
          <p className="mt-2 text-[11px] text-[#6B7D72]">Desktop · 1180px content width (scaled)</p>
        </div>
      ) : (
        <div className="mx-auto overflow-hidden rounded-[30px] border-[6px] border-[#252A27] bg-[#F8F6EF] shadow-xl" style={{ width: width + 12 }} data-testid="preview-device-frame">
          <div className="flex h-6 items-center justify-between bg-white px-4 text-[10px] font-semibold text-[#203B2C]"><span>9:41</span><span className="h-3 w-14 rounded-full bg-[#252A27]" /><span>5G</span></div>
          <div className="flex h-11 items-center gap-2 border-b border-[#E5E1D4] bg-white px-4">
            <span className="h-5 w-5 rounded-md bg-[#174A35]" /><span className="font-serif text-[15px] text-[#174A35]">AaharNest</span>
            <span className="ml-auto h-6 w-24 rounded-full bg-[#EEF0EA]" />
          </div>
          <div className="px-4 pb-3 pt-2">
            <FestivalBanner key={`m${width}-${replay}`} campaign={c} preview motion={motion} />
          </div>
          <div className="px-4">
            <div className="h-[120px] rounded-[20px] bg-[#203B2C]/80" />
            <div className="mt-3 grid grid-cols-2 gap-2">{[0, 1].map((i) => <div key={i} className="h-10 rounded-xl bg-[#E9EDE4]" />)}</div>
            <div className="mt-3 grid grid-cols-3 gap-2 pb-4">{[0, 1, 2].map((i) => <div key={i} className="aspect-square rounded-xl bg-white" />)}</div>
          </div>
        </div>
      )}
      {!desktop && <p className="text-center text-[11px] text-[#6B7D72]">{width}px · banner is 96px tall — the shop content stays above the fold</p>}
    </div>
  );
}

/** Like Field, but a <div>: for groups with their own buttons / checkbox labels. */
function Block({ label, hint, children }) {
  return (
    <div>
      <span className="mb-1 block text-[12.5px] font-semibold text-[#2B3E33]">{label}</span>
      {children}
      {hint && <span className="mt-1 block text-[11.5px] text-[#6B7D72]">{hint}</span>}
    </div>
  );
}

/* ---------------- product picker ---------------- */
function ProductPicker({ value, onChange }) {
  const [q, setQ] = useState("");
  const { data: products = [] } = useQuery({ queryKey: ["studio", "banner-products"], queryFn: () => sapi.get("/products", { params: { limit: 500 } }).then((r) => r.data.products || []), staleTime: 60000 });
  const sel = new Set(value);
  const shown = useMemo(() => {
    const t = q.trim().toLowerCase();
    return (t ? products.filter((p) => p.name.toLowerCase().includes(t) || p.slug.includes(t)) : products).slice(0, 60);
  }, [products, q]);
  const toggle = (slug) => onChange(sel.has(slug) ? value.filter((s) => s !== slug) : [...value, slug]);
  return (
    <div className="rounded-lg border border-[#D9DED6]" data-testid="banner-product-picker">
      <div className="flex items-center gap-2 border-b border-[#E5E8E2] px-2.5 py-1.5">
        <Search className="h-3.5 w-3.5 text-[#6B7D72]" />
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search products to include in the offer" className="h-7 flex-1 bg-transparent text-[13px] outline-none" data-testid="banner-product-search" />
        <span className="text-[11.5px] font-semibold text-[#1B4D3E]" data-testid="banner-product-count">{value.length} selected</span>
        {value.length > 0 && <button type="button" onClick={() => onChange([])} className="text-[11.5px] text-[#B91C1C]" data-testid="banner-product-clear">Clear</button>}
      </div>
      <div className="max-h-40 overflow-y-auto p-1">
        {shown.map((p) => (
          <label key={p.slug} className="flex cursor-pointer items-center gap-2 rounded px-2 py-1 text-[12.5px] hover:bg-[#F1F4EF]">
            <input type="checkbox" checked={sel.has(p.slug)} onChange={() => toggle(p.slug)} data-testid={`banner-product-${p.slug}`} />
            <span className="truncate">{p.name}</span><span className="ml-auto shrink-0 text-[11px] text-[#6B7D72]">₹{p.price}</span>
          </label>
        ))}
        {!shown.length && <p className="px-2 py-3 text-center text-[12px] text-[#6B7D72]">No products match.</p>}
      </div>
    </div>
  );
}

/* ---------------- editor dialog ---------------- */
export function BannerEditorDialog({ form, setForm, onSave, saving }) {
  const fileRef = useRef(null);
  const [uploading, setUploading] = useState(false);
  const { data: cats = [] } = useQuery({ queryKey: ["studio", "banner-categories"], queryFn: () => sapi.get("/categories").then((r) => r.data.categories || []), staleTime: 60000 });
  const f = form;
  const set = (k) => (e) => setForm({ ...f, [k]: e?.target ? e.target.value : e });
  const festival = f?.festival || "";

  const upload = async (file) => {
    if (!file) return;
    const fd = new FormData();
    fd.append("file", file);
    setUploading(true);
    try {
      const { data } = await sapi.post("/admin/upload-image", fd);
      setForm((x) => ({ ...x, banner_image: data.url }));
      toast.success("Background uploaded — check the preview");
    } catch (e) { toast.error(apiError(e)); } finally { setUploading(false); }
  };

  const starter = starterArt(festival);
  const thumb = f?.banner_image || starter?.src;

  return (
    <Dialog open={!!f} onOpenChange={(o) => !o && setForm(null)}>
      <DialogContent className="studio-root max-h-[92vh] max-w-5xl overflow-y-auto" data-testid="banner-dialog">
        <DialogHeader><DialogTitle className="st-serif">{f?._new ? "New festival banner" : `Edit · ${f?.campaign_name}`}</DialogTitle></DialogHeader>
        {f && (
          <div className="grid gap-6 lg:grid-cols-[1fr_456px]">
            <div className="grid content-start gap-3 sm:grid-cols-2">
              <p className="sm:col-span-2 text-[11px] font-bold uppercase tracking-[0.16em] text-[#6B7D72]">Festival & animation</p>
              <div className="sm:col-span-2"><Field label="Campaign name"><Input value={f.campaign_name} onChange={set("campaign_name")} data-testid="banner-name-input" /></Field></div>
              <Field label="Festival">
                <Select value={festival || NONE} onValueChange={(v) => setForm({ ...f, festival: v === NONE ? "" : v, emoji: v === NONE ? f.emoji : FESTIVAL_META[v].emoji })}>
                  <SelectTrigger data-testid="admin-festival-select"><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value={NONE}>None — regular promo (no festival banner)</SelectItem>
                    {FESTIVAL_KEYS.map((k) => <SelectItem key={k} value={k}>{FESTIVAL_META[k].emoji} {FESTIVAL_META[k].label}</SelectItem>)}
                  </SelectContent>
                </Select>
              </Field>
              <Field label="Priority (0–100)" hint="When festival campaigns overlap, only the highest priority one shows.">
                <Input type="number" min={0} max={100} value={f.priority ?? 0} onChange={set("priority")} data-testid="banner-priority-input" />
              </Field>
              <Field label="Animation preset">
                <Select value={f.animation_preset || "auto"} onValueChange={set("animation_preset")}>
                  <SelectTrigger data-testid="admin-preset-select"><SelectValue /></SelectTrigger>
                  <SelectContent>{ANIM_PRESETS.map((p) => <SelectItem key={p} value={p}>{PRESET_LABEL(p)}</SelectItem>)}</SelectContent>
                </Select>
              </Field>
              <Field label="Animation intensity">
                <Select value={f.animation_intensity || "standard"} onValueChange={set("animation_intensity")}>
                  <SelectTrigger data-testid="admin-intensity-select"><SelectValue /></SelectTrigger>
                  <SelectContent>{INTENSITIES.map((i) => <SelectItem key={i} value={i}>{INTENSITY_LABEL[i]}</SelectItem>)}</SelectContent>
                </Select>
              </Field>

              <div className="sm:col-span-2">
                <Block label="Background artwork" hint="Wide image, focal art on the right half. JPG/PNG/WEBP up to 8 MB. Respectful imagery only — no food photography.">
                  <div className="flex items-center gap-3">
                    {thumb ? <img src={thumb} alt="" className="h-12 w-28 rounded-md object-cover ring-1 ring-black/10" data-testid="banner-art-thumb" /> : <span className="h-12 w-28 rounded-md bg-[#EEF0EA]" />}
                    <div className="flex flex-wrap gap-1.5">
                      <input ref={fileRef} type="file" accept="image/jpeg,image/png,image/webp" className="hidden" onChange={(e) => { const file = e.target.files?.[0]; e.target.value = ""; upload(file); }} data-testid="banner-image-input" />
                      <Button type="button" size="sm" variant="outline" disabled={uploading} onClick={() => fileRef.current?.click()} data-testid="banner-image-upload"><Upload className="mr-1 h-3.5 w-3.5" />{uploading ? "Uploading…" : "Upload"}</Button>
                      {f.banner_image && <Button type="button" size="sm" variant="ghost" onClick={() => setForm({ ...f, banner_image: "" })} data-testid="banner-image-reset"><X className="mr-1 h-3.5 w-3.5" />Use starter artwork</Button>}
                    </div>
                  </div>
                  <p className="mt-1 text-[11px] text-[#6B7D72]" data-testid="banner-art-source">{f.banner_image ? "Custom upload" : starter ? `Starter ${FESTIVAL_META[festival]?.label} artwork` : "Choose a festival for starter artwork"}</p>
                </Block>
              </div>

              <p className="sm:col-span-2 mt-2 text-[11px] font-bold uppercase tracking-[0.16em] text-[#6B7D72]">Promotion</p>
              <div className="sm:col-span-2"><Field label="Heading" hint="Max 60 characters. {year} inserts the campaign year."><Input maxLength={60} value={f.heading || ""} onChange={set("heading")} data-testid="banner-heading-input" /></Field></div>
              <div className="sm:col-span-2"><Field label="Subtitle" hint="Max 90 characters. Shown on larger screens."><Input maxLength={90} value={f.subtitle || ""} onChange={set("subtitle")} data-testid="banner-subtitle-input" /></Field></div>
              <Field label="Discount type"><Select value={f.discount_type} onValueChange={set("discount_type")}><SelectTrigger data-testid="banner-discount-type"><SelectValue /></SelectTrigger><SelectContent><SelectItem value="percentage">Percentage</SelectItem><SelectItem value="flat">Flat ₹</SelectItem></SelectContent></Select></Field>
              <Field label="Discount value"><Input type="number" min={0} value={f.discount_value} onChange={set("discount_value")} data-testid="banner-discount-input" /></Field>
              <Field label="Discount label (optional)" hint={`Shown as: ${discountLabel(f) || "no chip"}`}><Input value={f.max_discount_label || ""} onChange={set("max_discount_label")} placeholder="e.g. Up to 25% off" data-testid="banner-discount-label-input" /></Field>
              <Field label="Button text"><Input maxLength={22} value={f.cta_text || ""} onChange={set("cta_text")} data-testid="banner-cta-input" /></Field>
              <div className="sm:col-span-2">
                <Field label="Button opens" hint="A category wins over the product list; with neither, the general offers page opens.">
                  <Select value={f.target_category || NONE} onValueChange={(v) => setForm({ ...f, target_category: v === NONE ? "" : v })}>
                    <SelectTrigger data-testid="banner-category-select"><SelectValue /></SelectTrigger>
                    <SelectContent>
                      <SelectItem value={NONE}>Selected products below</SelectItem>
                      {cats.map((c) => <SelectItem key={c.slug} value={c.slug}>Category · {c.name}</SelectItem>)}
                    </SelectContent>
                  </Select>
                </Field>
              </div>
              <div className="sm:col-span-2"><Block label="Products in this offer"><ProductPicker value={f.product_slugs || []} onChange={(v) => setForm({ ...f, product_slugs: v })} /></Block></div>

              <p className="sm:col-span-2 mt-2 text-[11px] font-bold uppercase tracking-[0.16em] text-[#6B7D72]">Schedule · Asia/Kolkata (IST)</p>
              <Field label="Starts"><Input type="datetime-local" value={f._start || ""} onChange={set("_start")} data-testid="banner-start-input" /></Field>
              <Field label="Ends" hint="An “Ends in …” chip shows on the banner during the last 48 hours."><Input type="datetime-local" value={f._end || ""} onChange={set("_end")} data-testid="banner-end-input" /></Field>
              <Field label="Status"><Select value={f.status} onValueChange={set("status")}><SelectTrigger data-testid="banner-status-select"><SelectValue /></SelectTrigger><SelectContent><SelectItem value="active">Active</SelectItem><SelectItem value="inactive">Inactive (draft)</SelectItem></SelectContent></Select></Field>
            </div>

            <div className="lg:sticky lg:top-0 lg:self-start">
              <p className="mb-2 text-[11px] font-bold uppercase tracking-[0.16em] text-[#6B7D72]">Live preview</p>
              {festival ? <BannerLivePreview form={f} /> : <p className="rounded-lg border border-dashed border-[#D9DED6] p-6 text-center text-[13px] text-[#6B7D72]" data-testid="banner-preview-empty">Pick a festival to preview the compact animated banner.</p>}
            </div>
          </div>
        )}
        <DialogFooter className="gap-2">
          <Button variant="outline" onClick={() => setForm(null)} data-testid="banner-cancel">Cancel</Button>
          <Button variant="outline" disabled={saving} onClick={() => onSave(false)} data-testid="banner-save">Save</Button>
          <Button className={btnPrimary} disabled={saving} onClick={() => onSave(true)} data-testid="admin-publish-btn">Save & publish</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

/** Preview-only dialog (eye button in the list). */
export function BannerPreviewDialog({ campaign, onClose }) {
  return (
    <Dialog open={!!campaign} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="studio-root max-w-xl" data-testid="banner-preview-dialog">
        <DialogHeader><DialogTitle className="st-serif">Preview · {campaign?.campaign_name}</DialogTitle></DialogHeader>
        {campaign && (campaign.festival ? <BannerLivePreview form={toForm(campaign)} testid="banner-preview-live" />
          : <p className="text-[13px] text-[#6B7D72]">This campaign has no festival set, so it does not render the festival banner.</p>)}
      </DialogContent>
    </Dialog>
  );
}
