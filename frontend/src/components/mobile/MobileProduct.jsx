import { useEffect, useRef, useState } from "react";
import { useParams } from "react-router-dom";
import { ArrowLeft, Heart, Share2, Minus, Plus, ShoppingBag, Star, Loader2, MapPin, BadgeCheck, Clock, Package, Leaf, Boxes } from "lucide-react";
import { toast } from "sonner";
import api, { inr, apiError } from "@/lib/api";
import { PageLoader } from "@/components/common";
import { useProductSEO } from "@/hooks/useProductSEO";
import { LangLink, useLangNavigate } from "@/components/LangLink";
import { Accordion, AccordionContent, AccordionItem, AccordionTrigger } from "@/components/ui/accordion";
import { ProductReviews } from "@/components/ProductReviews";
import { MobileProductCard } from "@/components/mobile/MobileProductCard";
import { ProductImg } from "@/components/ProductImg";
import { CoinsBadge } from "@/lib/coins";
import { useCart } from "@/context/CartContext";
import { useAuth } from "@/context/AuthContext";
import { useI18n } from "@/lib/i18n";

/* Mobile product page (< md). Every value shown comes from the product record —
   sections with no data are omitted rather than filled with placeholder claims. */
export function MobileProduct() {
  const { slug } = useParams();
  const [d, setD] = useState(null);
  const [qty, setQty] = useState(1);
  const [idx, setIdx] = useState(0);
  const [switching, setSwitching] = useState(null);
  const [wished, setWished] = useState(false);
  const galleryRef = useRef(null);
  const { add } = useCart();
  const { isAuthed } = useAuth();
  const navigate = useLangNavigate();
  const { catName } = useI18n();

  useEffect(() => { setD(null); setQty(1); setIdx(0); api.get(`/products/${slug}`).then((r) => setD(r.data)).catch(() => setD(false)); }, [slug]);
  const tr = useProductSEO(d, slug);

  if (d === null) return <PageLoader />;
  if (d === false) return <div className="px-4 py-16 text-center" data-testid="m-pdp-not-found"><p className="font-serif text-xl">Product not found.</p><LangLink to="/shop" className="mt-3 inline-block font-700 text-[#174B36]">Browse products</LangLink></div>;

  const p = tr ? { ...d.product, ...tr } : d.product;
  const images = (p.images?.length ? p.images : [p.image]).filter(Boolean);
  const soldOut = p.out_of_stock || p.stock <= 0;
  const reviews = p.rating_count || 0;

  const switchVariant = async (vSlug) => {
    if (!vSlug || vSlug === p.slug) return;
    setSwitching(vSlug);
    try {
      const { data } = await api.get(`/products/${vSlug}`);
      setD(data); setQty(1); setIdx(0); galleryRef.current?.scrollTo({ left: 0 });
      window.history.replaceState(null, "", window.location.pathname.replace(/\/product\/[^/?#]+/, `/product/${vSlug}`));
    } catch (e) { toast.error(apiError(e)); } finally { setSwitching(null); }
  };
  const onScroll = (e) => { const el = e.currentTarget; setIdx(Math.round(el.scrollLeft / el.clientWidth)); };
  const share = async () => {
    const url = window.location.href;
    try {
      if (navigator.share) await navigator.share({ title: p.name, url });
      else { await navigator.clipboard.writeText(url); toast.success("Link copied"); }
    } catch { /* share cancelled */ }
  };
  const wish = async () => {
    if (!isAuthed) { navigate("/auth"); return; }
    try {
      if (wished) { await api.delete(`/me/wishlist/${p.slug}`); setWished(false); }
      else { await api.post("/me/wishlist", { product_slug: p.slug }); setWished(true); toast.success("Saved to wishlist"); }
    } catch (e) { toast.error(apiError(e)); }
  };
  const buyNow = async () => { await add(p.slug, qty, false); navigate(isAuthed ? "/checkout" : "/auth?next=/checkout"); };

  const highlights = [
    p.organic_status && p.certification ? [BadgeCheck, "Certified organic", p.certification] : null,
    p.origin_region ? [MapPin, "Sourcing belt", p.origin_region] : null,
    p.shelf_life ? [Clock, "Shelf life", p.shelf_life] : null,
    p.pack_size ? [Package, "Pack size", p.net_quantity && p.is_combo ? `${String(p.net_quantity).split(", ").length} items` : p.pack_size] : null,
    ...(p.dietary || []).slice(0, 2).map((x) => [Leaf, "Dietary", x]),
  ].filter(Boolean).slice(0, 4);

  const certText = [p.organic_status && p.certification ? `${p.certification}${p.certification_number ? ` · ${p.certification_number}` : ""}` : null,
    p.fssai_number ? (/to be updated/i.test(p.fssai_number) ? p.fssai_number : `FSSAI Lic. No. ${p.fssai_number}`) : null].filter(Boolean);
  const sections = [
    ["about", "About this product", p.description],
    ["origin", "Origin & Producer", [p.origin, p.origin_region && !String(p.origin || "").includes(p.origin_region) ? `Sourcing belt: ${p.origin_region}.` : null, p.country_of_origin ? `Country of origin: ${p.country_of_origin}.` : null, p.manufacturer ? `Marketed / packed by: ${p.manufacturer}.` : null].filter(Boolean).join(" ")],
    ["ingredients", "Ingredients", p.is_combo ? String(p.net_quantity || "") : p.ingredients],
    ["nutrition", "Nutrition", p.nutrition?.length ? (
      <><div className="grid grid-cols-2 gap-2">{p.nutrition.map((n) => <div key={n.label} className="rounded-xl bg-[#F8F6EF] p-2.5"><p className="text-[11px] text-[#637465]">{n.label}</p><p className="text-[14px] font-700 text-[#174B36]">{n.value}</p></div>)}</div>
        <p className="mt-2 text-[11px] text-[#637465]">Indicative values per 100 g.</p></>) : null],
    ["storage", "Storage", p.storage],
    ["shelf", "Shelf Life", p.shelf_life],
    ["cert", "Certifications", certText.length ? certText.join(" · ") : null],
    ["shipping", "Shipping & Returns", (
      <>Free shipping on orders above ₹499. Delivery across India. See our <LangLink to="/shipping" className="font-700 text-[#174B36] underline">shipping policy</LangLink> and <LangLink to="/returns" className="font-700 text-[#174B36] underline">returns policy</LangLink>.</>)],
  ].filter(([, , v]) => v);

  return (
    <div className="bg-[#F8F6EF] pb-[calc(6.5rem+env(safe-area-inset-bottom))] text-[#203B2C]" data-testid="m-product-detail">
      {/* GALLERY */}
      <div className="relative">
        <div ref={galleryRef} onScroll={onScroll} className="flex snap-x snap-mandatory overflow-x-auto bg-white [scrollbar-width:none] [&::-webkit-scrollbar]:hidden" data-testid="m-pdp-gallery">
          {images.map((src, i) => (
            <ProductImg key={src + i} p={p} src={src} index={i} sizes="100vw" alt={i === 0 ? p.name : `${p.name} — image ${i + 1}`} className="aspect-square w-full shrink-0 snap-center object-contain bg-white" data-testid={i === 0 ? "product-main-image" : undefined} />
          ))}
        </div>
        <div className="absolute inset-x-0 top-0 flex items-center justify-between p-3">
          <button onClick={() => window.history.length > 1 ? window.history.back() : navigate("/shop")} aria-label="Back" data-testid="m-pdp-back" className="flex h-10 w-10 items-center justify-center rounded-full bg-white/90 text-[#203B2C] shadow-sm backdrop-blur"><ArrowLeft className="h-5 w-5" /></button>
          <div className="flex gap-2">
            <button onClick={share} aria-label="Share" data-testid="m-pdp-share" className="flex h-10 w-10 items-center justify-center rounded-full bg-white/90 text-[#203B2C] shadow-sm backdrop-blur"><Share2 className="h-[18px] w-[18px]" /></button>
            <button onClick={wish} aria-label="Wishlist" data-testid="pdp-wishlist" className="flex h-10 w-10 items-center justify-center rounded-full bg-white/90 shadow-sm backdrop-blur"><Heart className={`h-[18px] w-[18px] ${wished ? "fill-[#174B36] text-[#174B36]" : "text-[#203B2C]"}`} /></button>
          </div>
        </div>
        {images.length > 1 && (
          <div className="absolute inset-x-0 bottom-3 flex justify-center gap-1.5" data-testid="m-pdp-dots">
            {images.map((_, i) => <span key={i} className={`h-1.5 rounded-full transition-[width,background-color] duration-200 ${i === idx ? "w-5 bg-[#174B36]" : "w-1.5 bg-white/90"}`} />)}
          </div>
        )}
      </div>

      {/* HEADLINE */}
      <div className="-mt-4 rounded-t-[24px] bg-[#F8F6EF] px-4 pt-5 relative">
        <LangLink to={`/categories/${p.category}`} className="text-[11px] font-700 uppercase tracking-[0.14em] text-[#637465]" data-testid="m-pdp-category">{catName(p.category, p.category.replace(/-/g, " "))}</LangLink>
        <h1 className="mt-1 font-serif text-[26px] leading-tight text-[#203B2C]" data-testid="m-pdp-name">{p.name}</h1>
        {p.odia_name && <p className="mt-0.5 font-serif text-[14px] italic text-[#174B36]/85">Odia: {p.odia_name}</p>}
        <p className="mt-1 text-[13px] text-[#637465]">{p.pack_size}{p.origin_region ? ` · ${p.origin_region}` : ""}</p>
        <div className="mt-2 text-[13px]" data-testid="m-pdp-rating">
          {reviews > 0
            ? <span className="inline-flex items-center gap-1 font-600"><Star className="h-4 w-4 fill-[#E8B547] text-[#E8B547]" />{p.rating}<span className="font-400 text-[#637465]">({reviews} {reviews === 1 ? "review" : "reviews"})</span></span>
            : <span className="text-[#637465]">Be the first to review this product.</span>}
        </div>

        {/* PRICE */}
        <div className="mt-4 rounded-2xl bg-white p-4 shadow-[0_4px_16px_rgba(23,75,54,0.06)]">
          <div className="flex flex-wrap items-baseline gap-2">
            <span className="text-[28px] font-800 leading-none text-[#174B36]" data-testid="m-pdp-price">{inr(p.price)}</span>
            {p.mrp > p.price && <><span className="text-[15px] text-[#637465]/70 line-through">MRP {inr(p.mrp)}</span><span className="rounded-full bg-[#E8B547] px-2 py-0.5 text-[12px] font-800 text-[#203B2C]">{p.discount}% off</span></>}
          </div>
          <p className="mt-1 text-[11.5px] text-[#637465]">Inclusive of all taxes</p>
          <CoinsBadge price={p.price} className="mt-1.5" testid="m-pdp-coins" />
          {p.deal?.live && <p className="mt-2 text-[12.5px] font-700 text-[#B7861F]" data-testid="pdp-deal-live">{p.deal.badge} — {p.deal.discount}% off</p>}
          <p className={`mt-2 text-[13px] font-600 ${soldOut ? "text-red-700" : "text-[#174B36]"}`} data-testid="m-pdp-stock">{soldOut ? "Out of stock" : p.stock <= 10 ? `Only ${p.stock} left` : "In stock"}</p>

          {d.variants?.length > 1 && (
            <div className="mt-4" data-testid="pack-size-picker">
              <p className="text-[11px] font-700 uppercase tracking-[0.14em] text-[#637465]">Pack size</p>
              <div className="mt-2 flex flex-wrap gap-2">
                {d.variants.map((v) => {
                  const on = v.slug === p.slug;
                  const out = v.out_of_stock || v.stock <= 0;
                  return (
                    <button key={v.slug} onClick={() => switchVariant(v.slug)} disabled={out || !!switching} aria-pressed={on} data-testid={`pack-option-${v.slug}`}
                      className={`relative min-w-[84px] rounded-xl border px-3 py-2 text-left transition-[border-color,background-color] duration-150 disabled:opacity-45 ${on ? "border-[#174B36] bg-[#E9EDE4]" : "border-[#E5E1D4] bg-white"}`}>
                      <span className="block text-[13px] font-700">{v.pack_size}</span>
                      <span className="block text-[12px] font-600 text-[#174B36]">{inr(v.price)}</span>
                      {out && <span className="block text-[10px] text-red-700">Out of stock</span>}
                      {switching === v.slug && <Loader2 className="absolute right-1 top-1 h-3 w-3 animate-spin" />}
                    </button>
                  );
                })}
              </div>
            </div>
          )}
          <div className="mt-4 flex items-center gap-3">
            <span className="text-[13px] font-600 text-[#637465]">Quantity</span>
            <div className="flex h-10 items-center gap-3 rounded-full border border-[#E5E1D4] px-3">
              <button onClick={() => setQty(Math.max(1, qty - 1))} aria-label="Decrease quantity" data-testid="qty-dec" className="text-[#174B36]"><Minus className="h-4 w-4" /></button>
              <span className="w-5 text-center text-[15px] font-700" data-testid="qty-value">{qty}</span>
              <button onClick={() => setQty(qty + 1)} aria-label="Increase quantity" data-testid="qty-inc" className="text-[#174B36]"><Plus className="h-4 w-4" /></button>
            </div>
          </div>
        </div>

        {p.is_combo && p.net_quantity && (
          <div className="mt-4 rounded-2xl border border-[#E5E1D4] bg-white p-4" data-testid="pdp-combo-contents">
            <p className="inline-flex items-center gap-1.5 text-[12px] font-700 uppercase tracking-wide text-[#174B36]"><Boxes className="h-4 w-4" />What's in the box</p>
            <ul className="mt-2 space-y-1 text-[13.5px]">{String(p.net_quantity).split(", ").map((x) => <li key={x}>• {x}</li>)}</ul>
          </div>
        )}

        {/* HIGHLIGHTS */}
        {highlights.length > 0 && (
          <div className="mt-4 grid grid-cols-2 gap-2" data-testid="m-pdp-highlights">
            {highlights.map(([Icon, k, v]) => (
              <div key={k + v} className="flex items-start gap-2 rounded-2xl bg-[#E9EDE4] p-3">
                <Icon className="mt-0.5 h-4 w-4 shrink-0 text-[#174B36]" />
                <span className="min-w-0"><span className="block text-[11px] text-[#637465]">{k}</span><span className="block text-[13px] font-600 leading-snug">{v}</span></span>
              </div>
            ))}
          </div>
        )}

        {/* DETAILS */}
        <Accordion type="multiple" defaultValue={["about"]} className="mt-5 rounded-2xl bg-white px-4" data-testid="m-pdp-accordion">
          {sections.map(([id, title, body]) => (
            <AccordionItem key={id} value={id} className="border-[#E5E1D4] last:border-b-0">
              <AccordionTrigger className="py-3.5 text-[14.5px] font-700 text-[#203B2C] hover:no-underline" data-testid={`m-pdp-section-${id}`}>{title}</AccordionTrigger>
              <AccordionContent className="text-[13.5px] leading-relaxed text-[#203B2C]/80">{body}</AccordionContent>
            </AccordionItem>
          ))}
        </Accordion>

        {/* RELATED */}
        {d.related_products?.length > 0 && (
          <section className="mt-8" data-testid="m-pdp-related">
            <h2 className="font-serif text-[21px]">You may also like</h2>
            <div className="-mx-4 mt-3 flex snap-x gap-3 overflow-x-auto px-4 pb-1 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
              {d.related_products.map((rp) => <MobileProductCard key={rp.slug} p={rp} className="w-[46%] shrink-0 snap-start" />)}
            </div>
          </section>
        )}

        <div className="[&_section]:mt-8 [&_section]:pt-6">
          <ProductReviews slug={p.slug} onRatingChange={(s) => setD((prev) => (prev?.product ? { ...prev, product: { ...prev.product, rating: s.average, rating_count: s.count } } : prev))} />
        </div>
      </div>

      {/* STICKY PURCHASE BAR */}
      <div className="fixed inset-x-0 bottom-0 z-40 border-t border-[#E5E1D4] bg-white/95 px-3 pb-[max(0.625rem,env(safe-area-inset-bottom))] pt-2.5 shadow-[0_-6px_20px_rgba(23,75,54,0.08)] backdrop-blur" data-testid="mobile-sticky-bar">
        <div className="flex items-center gap-2">
          <div className="min-w-0 shrink-0 pr-1">
            <p className="text-[11px] leading-tight text-[#637465]" data-testid="sticky-bar-pack">{p.pack_size}{qty > 1 ? ` × ${qty}` : ""}</p>
            <p className="text-[17px] font-800 leading-tight text-[#174B36]" data-testid="sticky-bar-price">{inr(p.price * qty)}</p>
          </div>
          <button onClick={() => add(p.slug, qty)} disabled={soldOut} data-testid="sticky-bar-add-to-cart"
            className="flex h-11 min-w-0 flex-1 items-center justify-center gap-1.5 rounded-full bg-[#174B36] px-3 text-[14px] font-700 text-white transition-transform duration-150 active:scale-[0.98] disabled:bg-[#637465]/40">
            <ShoppingBag className="h-4 w-4 shrink-0" /><span className="truncate">Add to Cart</span>
          </button>
          <button onClick={buyNow} disabled={soldOut} data-testid="sticky-bar-buy-now"
            className="flex h-11 shrink-0 items-center justify-center rounded-full bg-[#E8B547] px-4 text-[14px] font-700 text-[#203B2C] transition-transform duration-150 active:scale-[0.98] disabled:bg-[#637465]/30">Buy Now</button>
        </div>
      </div>
    </div>
  );
}
