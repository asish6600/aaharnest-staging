import { useEffect, useMemo, useState } from "react";
import { Minus, Plus, Gift, Loader2, PackageCheck } from "lucide-react";
import { toast } from "sonner";
import api, { inr, apiError } from "@/lib/api";
import { useSEO } from "@/components/common";
import { ProductImg } from "@/components/ProductImg";
import { useCart } from "@/context/CartContext";

const TABS = [["organic-millets-grains", "Millets & Grains"], ["organic-pulses-dals", "Pulses & Dals"], ["organic-spices", "Spices"]];

/* Build-your-own combo box. Prices shown here are previews; the server
   re-prices the box (and applies the bundle discount) when it's added to cart. */
export default function ComboBuilder() {
  useSEO({ title: "Build Your Combo Box · AaharNest", description: "Pick millets, dals and spices for your own combo box — 5% off with 3 items, 10% off with 5." });
  const [data, setData] = useState(null);
  const [tab, setTab] = useState(TABS[0][0]);
  const [box, setBox] = useState({});
  const [busy, setBusy] = useState(false);
  const { refresh, setOpen } = useCart();

  useEffect(() => { api.get("/combo-builder").then((r) => setData(r.data)).catch(() => setData({ products: [], tiers: [] })); }, []);
  const bySlug = useMemo(() => Object.fromEntries((data?.products || []).map((p) => [p.slug, p])), [data]);
  const count = Object.values(box).reduce((a, b) => a + b, 0);
  const total = Object.entries(box).reduce((a, [s, q]) => a + (bySlug[s]?.price || 0) * q, 0);
  const tiers = [...(data?.tiers || [])].sort((a, b) => b.min_items - a.min_items);
  const pct = tiers.find((t) => count >= t.min_items)?.pct || 0;
  const next = [...tiers].reverse().find((t) => count < t.min_items);
  const final = Math.round((total * (100 - pct)) / 100);
  const set = (slug, d) => setBox((b) => {
    const q = Math.max(0, Math.min(10, (b[slug] || 0) + d));
    const n = { ...b, [slug]: q };
    if (!q) delete n[slug];
    return n;
  });
  const addToCart = async () => {
    setBusy(true);
    try {
      await api.post("/cart/combo", { items: Object.entries(box).map(([slug, qty]) => ({ slug, qty })) });
      await refresh(); setBox({}); setOpen(true);
      toast.success("Your combo box is in the cart");
    } catch (e) { toast.error(apiError(e)); } finally { setBusy(false); }
  };

  const list = (data?.products || []).filter((p) => p.category === tab);
  return (
    <div className="bg-[#F8F4EA] pb-36 text-[#172E24] md:pb-16" data-testid="combo-builder-page">
      <header className="bg-[#073B29] px-5 pb-6 pt-6 text-white md:px-10 md:py-12">
        <div className="mx-auto max-w-5xl">
          <p className="text-[11px] font-700 uppercase tracking-[0.18em] text-[#E8B547]">Combo Builder</p>
          <h1 className="mt-1 font-serif text-[30px] leading-tight md:text-5xl">Build your own box</h1>
          <p className="mt-2 text-[14px] text-white/80">Pick millets, dals and spices. {data?.tiers?.map((t) => `${t.pct}% off with ${t.min_items}+ items`).join(" · ")}</p>
        </div>
      </header>
      <div className="mx-auto max-w-5xl px-4">
        <div className="mt-4 flex gap-2 overflow-x-auto pb-1 [scrollbar-width:none]" role="tablist">
          {TABS.map(([slug, label]) => (
            <button key={slug} role="tab" aria-selected={tab === slug} onClick={() => setTab(slug)} data-testid={`combo-tab-${slug}`}
              className={`h-10 shrink-0 rounded-full px-4 text-[13.5px] font-600 transition-colors duration-150 ${tab === slug ? "bg-[#174B36] text-white" : "border border-[#DDE8D5] bg-white text-[#174B36]"}`}>{label}</button>
          ))}
        </div>
        {data === null ? <div className="mt-6 flex justify-center"><Loader2 className="h-6 w-6 animate-spin text-[#174B36]" /></div> : (
          <div className="mt-4 grid grid-cols-2 gap-3 md:grid-cols-4" data-testid="combo-product-grid">
            {list.map((p) => {
              const q = box[p.slug] || 0;
              return (
                <div key={p.slug} className={`flex flex-col overflow-hidden rounded-2xl border bg-white transition-[border-color] duration-150 ${q ? "border-[#174B36]" : "border-[#E5E1D4]"}`} data-testid={`combo-item-${p.slug}`}>
                  <ProductImg p={p} className="aspect-square w-full object-cover" loading="lazy" />
                  <div className="flex flex-1 flex-col p-3">
                    <p className="line-clamp-2 text-[13px] font-600 leading-snug">{p.name}</p>
                    <p className="text-[12px] text-[#65766B]">{p.pack_size} · {inr(p.price)}</p>
                    <div className="mt-auto pt-2">
                      {q === 0 ? (
                        <button onClick={() => set(p.slug, 1)} data-testid={`combo-add-${p.slug}`} className="flex h-9 w-full items-center justify-center gap-1 rounded-full bg-[#174B36] text-[13px] font-700 text-white"><Plus className="h-4 w-4" />Add</button>
                      ) : (
                        <div className="flex h-9 items-center justify-between rounded-full bg-[#DDE8D5] px-2">
                          <button onClick={() => set(p.slug, -1)} aria-label="Remove one" data-testid={`combo-dec-${p.slug}`}><Minus className="h-4 w-4" /></button>
                          <span className="text-[14px] font-700" data-testid={`combo-qty-${p.slug}`}>{q}</span>
                          <button onClick={() => set(p.slug, 1)} aria-label="Add one" data-testid={`combo-inc-${p.slug}`}><Plus className="h-4 w-4" /></button>
                        </div>
                      )}
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
      <div className="fixed inset-x-0 bottom-[calc(4rem+env(safe-area-inset-bottom))] z-40 pl-3 pr-[76px] md:bottom-4 md:px-3" data-testid="combo-summary-bar">
        <div className="mx-auto flex max-w-3xl items-center gap-3 rounded-2xl bg-[#073B29] p-3 text-white shadow-[0_10px_30px_rgba(4,30,20,0.35)]">
          <Gift className="h-6 w-6 shrink-0 text-[#E8B547]" />
          <div className="min-w-0 flex-1">
            <p className="text-[12px] text-white/75" data-testid="combo-count">{count} {count === 1 ? "item" : "items"}{pct ? ` · ${pct}% off` : ""}</p>
            <p className="text-[17px] font-800 leading-tight" data-testid="combo-total">{inr(final)}{pct > 0 && <span className="ml-1.5 text-[12px] font-500 text-white/60 line-through">{inr(total)}</span>}</p>
            {next && count > 0 && <p className="text-[11px] text-[#C9EE8B]" data-testid="combo-next-tier">Add {next.min_items - count} more for {next.pct}% off</p>}
          </div>
          <button onClick={addToCart} disabled={count < 2 || busy} data-testid="combo-add-to-cart"
            className="flex h-11 shrink-0 items-center gap-1.5 rounded-full bg-[#E8B547] px-4 text-[14px] font-700 text-[#073B29] disabled:opacity-50">
            {busy ? <Loader2 className="h-4 w-4 animate-spin" /> : <PackageCheck className="h-4 w-4" />}{count < 2 ? "Pick 2+" : "Add box"}
          </button>
        </div>
      </div>
    </div>
  );
}
