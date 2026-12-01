import { useEffect, useRef, useState } from "react";
import { useParams } from "react-router-dom";
import { ArrowLeft, BadgeCheck, Heart, Boxes, ChevronRight, Loader2, ShoppingCart, Sparkles } from "lucide-react";
import { track, itemOf } from "@/lib/analytics";
import { inr } from "@/lib/api";
import { Container } from "@/components/common";
import { DealClock } from "@/components/cards";
import { LangLink } from "@/components/LangLink";
import { useI18n } from "@/lib/i18n";
import { useCampaign, offerEnds, Countdown } from "@/components/PromoBanner";
import { ProductReviews } from "@/components/ProductReviews";
import { CoinsBadge } from "@/lib/coins";
import { useProductSEO } from "@/hooks/useProductSEO";
import { recordView } from "@/lib/recent";
import { usePdp } from "@/components/pdp/usePdp";
import { ProductGallery } from "@/components/pdp/ProductGallery";
import { VariantSelector, PurchaseButtons, DeliveryCheck, TrustRow } from "@/components/pdp/PurchaseControls";
import { OriginStory, ProductInfoAccordion, WaysToUse, RelatedProducts } from "@/components/pdp/ProductSections";

/* Product detail page — one responsive page built from reusable pdp/* components.
   Mobile (<768): stacked, swipe gallery, sticky purchase bar.
   Tablet (768–1279): two columns; origin story moves below.
   Desktop (≥1280): gallery | purchase panel | "From Odisha to Your Kitchen". */
export default function Product() {
  const { slug } = useParams();
  useEffect(() => { recordView(slug); }, [slug]);
  const pdp = usePdp(slug);
  const { d, setD, switching, switchVariant } = pdp;
  const tr = useProductSEO(d, slug);
  const { catName } = useI18n();
  const campaign = useCampaign();
  const actionsRef = useRef(null);
  const [barVisible, setBarVisible] = useState(false);

  useEffect(() => { if (d && d.product) track("view_item", { value: Number(d.product.price) || 0, items: [itemOf(d.product)] }); }, [d?.product?.slug]); // eslint-disable-line react-hooks/exhaustive-deps

  // Sticky bar only while the in-page purchase controls are off-screen.
  useEffect(() => {
    const el = actionsRef.current;
    if (!el || !("IntersectionObserver" in window)) return undefined;
    const io = new IntersectionObserver(([e]) => setBarVisible(!e.isIntersecting), { rootMargin: "0px 0px -40px 0px" });
    io.observe(el);
    return () => io.disconnect();
  }, [d?.product?.slug]);

  if (d === null) return <PdpSkeleton />;
  if (d === false) return (
    <div data-testid="pdp-not-found"><Container className="py-20 text-center">
      <p className="font-display text-2xl font-extrabold text-nest-charcoal">Product not found.</p>
      <LangLink to="/shop" className="mt-4 inline-flex h-11 items-center rounded-full bg-nest-forest px-6 font-bold text-white">Browse products</LangLink>
    </Container></div>
  );

  const p = tr ? { ...d.product, ...tr } : d.product;
  const soldOut = p.out_of_stock || p.stock <= 0;
  const lowStock = !soldOut && p.stock <= 10;
  const category = catName(p.category, p.category.replace(/-/g, " "));

  return (
    <div className="bg-nest-warm pb-[calc(88px+env(safe-area-inset-bottom))] text-nest-charcoal lg:pb-0" data-testid="product-detail">
      <Container className="pt-4 md:pt-6">
        {/* Breadcrumb */}
        <nav aria-label="Breadcrumb" className="mb-4 flex min-w-0 items-center gap-1.5 text-[13px] text-nest-charcoal/55 md:mb-6" data-testid="pdp-breadcrumb">
          <button type="button" onClick={() => window.history.back()} aria-label="Back" className="-ml-1 flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-nest-charcoal md:hidden"><ArrowLeft className="h-4 w-4" /></button>
          <LangLink to="/" className="hidden hover:text-nest-forest md:inline">Home</LangLink><ChevronRight className="hidden h-3.5 w-3.5 shrink-0 md:block" />
          <LangLink to={`/categories/${p.category}`} className="shrink-0 capitalize hover:text-nest-forest">{category}</LangLink><ChevronRight className="h-3.5 w-3.5 shrink-0" />
          <span className="truncate font-semibold text-nest-charcoal" aria-current="page">{p.name}</span>
        </nav>

        <div className="grid gap-6 md:grid-cols-2 md:gap-8 xl:grid-cols-[minmax(0,1.12fr)_minmax(0,1fr)_minmax(0,300px)] xl:gap-10">
          <ProductGallery p={p} wished={pdp.wished} onWish={() => pdp.toggleWish(p.slug)} />

          {/* Purchase panel */}
          <div className="min-w-0" data-testid="pdp-info">
            <span className="inline-block rounded-md bg-amber/90 px-2.5 py-1 text-[10.5px] font-extrabold uppercase tracking-[0.14em] text-nest-charcoal" data-testid="pdp-category-badge">{category}</span>
            <div className="flex items-start gap-3">
            <h1 className="mt-3 min-w-0 flex-1 font-display text-[26px] font-extrabold leading-[1.15] tracking-[-0.01em] text-nest-charcoal sm:text-[30px] xl:text-[34px]" data-testid="pdp-name">{p.name}</h1>
            <button type="button" onClick={() => pdp.toggleWish(p.slug)} aria-label={pdp.wished ? "Remove from wishlist" : "Add to wishlist"} aria-pressed={pdp.wished} data-testid="pdp-wishlist-desktop"
              className="mt-3 hidden h-11 w-11 shrink-0 items-center justify-center rounded-full border border-nest-sand bg-white text-nest-forest transition-colors duration-150 hover:border-nest-forest md:inline-flex">
              <Heart className={`h-5 w-5 ${pdp.wished ? "fill-nest-forest" : ""}`} />
            </button>
            </div>
            {p.odia_name && <p className="mt-1 font-serif text-[15px] italic text-nest-forest/85" data-testid="pdp-odia-name">Odia: {p.odia_name}</p>}
            {p.short_description && <p className="mt-2 max-w-[46ch] text-[15px] leading-relaxed text-nest-charcoal/70" data-testid="pdp-short-description">{p.short_description}</p>}

            <div className="mt-4 flex flex-wrap items-center gap-x-3 gap-y-1" data-testid="pdp-price-block">
              <span className="font-display text-[30px] font-extrabold leading-none text-nest-charcoal" data-testid="pdp-price">{inr(p.price)}</span>
              {p.mrp > p.price && <>
                <span className="text-[16px] text-nest-charcoal/40 line-through" data-testid="pdp-mrp">{inr(p.mrp)}</span>
                <span className="rounded-md bg-red-700 px-2 py-0.5 text-[11.5px] font-extrabold uppercase text-white" data-testid="pdp-discount">{p.discount}% off</span>
              </>}
            </div>
            <p className="mt-1 text-[12px] text-nest-charcoal/50">Inclusive of all taxes · {p.pack_size}{p.sku ? ` · SKU ${p.sku}` : ""}</p>
            <CoinsBadge price={p.price} className="mt-1.5" testid="pdp-coins" />

            {p.campaign_slug && campaign && (
              <div className="mt-4 rounded-2xl border border-amber/40 bg-amber/10 px-4 py-2.5 text-[13px]" data-testid="pdp-promo-badge">
                <p className="flex items-center gap-2 font-bold"><Sparkles className="h-4 w-4 shrink-0 text-amber" />{campaign.emoji || "🌾"} {campaign.campaign_name} — {p.discount}% OFF</p>
                {offerEnds(campaign.end_at) && <div className="mt-1.5 flex items-center gap-2"><span className="text-[12px] text-nest-charcoal/60">Offer ends in</span><Countdown endIso={campaign.end_at} light={false} /></div>}
              </div>
            )}
            {p.deal?.live && (
              <div className="mt-4 rounded-2xl border border-amber/50 bg-amber/10 px-4 py-2.5 text-[13px]" data-testid="pdp-deal-live">
                <span className="font-bold">{p.deal.badge} — {p.deal.discount}% OFF</span>
                <div className="mt-1"><DealClock endsAt={p.deal.ends_at} /></div>
              </div>
            )}
            {p.deal?.ended && <p className="mt-4 rounded-2xl bg-nest-sand/50 px-4 py-2.5 text-[13px] text-nest-charcoal/70" data-testid="pdp-deal-ended">Deal ended — now shown at its regular price.</p>}
            {p.is_combo && p.net_quantity && (
              <div className="mt-4 rounded-2xl border border-nest-sand bg-white p-4" data-testid="pdp-combo-contents">
                <p className="inline-flex items-center gap-1.5 text-[12px] font-extrabold uppercase tracking-wide text-nest-forest"><Boxes className="h-4 w-4" />What's in the box</p>
                <ul className="mt-2 space-y-1 text-[13.5px]">{String(p.net_quantity).split(", ").map((x) => <li key={x}>• {x}</li>)}</ul>
              </div>
            )}

            <VariantSelector variants={d.variants} current={p.slug} switching={switching} onSelect={switchVariant} />

            <p className={`mt-4 inline-flex items-center gap-1.5 text-[13.5px] font-bold ${soldOut ? "text-red-700" : lowStock ? "text-amber" : "text-nest-forest"}`} data-testid="pdp-stock">
              <BadgeCheck className="h-4 w-4" />{soldOut ? "Out of stock" : lowStock ? `Only ${p.stock} left` : "In stock"}
            </p>

            <div ref={actionsRef}><PurchaseButtons pdp={pdp} p={p} soldOut={soldOut} /></div>
            {soldOut && <p className="mt-2 text-[12.5px] text-nest-charcoal/60" data-testid="pdp-soldout-note">This pack size is currently unavailable{d.variants?.length > 1 ? " — try another size above" : ""}.</p>}
            <DeliveryCheck />
            <TrustRow />
          </div>

          <div className="hidden xl:block"><OriginStory p={p} /></div>
        </div>

        <div className="mt-10 xl:hidden"><OriginStory p={p} layout="wide" /></div>

        <section className="mt-12 md:mt-16" aria-labelledby="pdp-info-heading">
          <h2 id="pdp-info-heading" className="mb-5 font-display text-[24px] font-extrabold md:text-[28px]">Product Information</h2>
          <ProductInfoAccordion p={p} />
        </section>

        <WaysToUse p={p} recipes={d.related_recipes} locked={!pdp.isAuthed} />

        <div className="[&>section]:mt-14">
          <ProductReviews slug={p.slug} onRatingChange={(s) => setD((prev) => (prev?.product ? { ...prev, product: { ...prev.product, rating: s.average, rating_count: s.count } } : prev))} />
        </div>

        <RelatedProducts items={d.related_products} />
        <div className="h-14 md:h-20" />
      </Container>

      {/* Sticky purchase bar (< lg), only while the in-page controls are off-screen */}
      <div data-testid="mobile-sticky-bar" aria-hidden={!barVisible}
        className={`fixed inset-x-0 bottom-0 z-40 border-t border-nest-sand bg-white/95 px-4 pb-[max(0.75rem,env(safe-area-inset-bottom))] pt-3 shadow-[0_-8px_24px_rgba(37,41,35,0.08)] backdrop-blur transition-transform duration-200 lg:hidden ${barVisible ? "translate-y-0" : "pointer-events-none translate-y-full"}`}>
        <div className="mx-auto flex max-w-xl items-center gap-3">
          <div className="min-w-0 flex-1">
            <p className="truncate text-[11.5px] text-nest-charcoal/55" data-testid="sticky-bar-pack">{p.pack_size}{pdp.qty > 1 ? ` × ${pdp.qty}` : ""}</p>
            <p className="font-display text-[19px] font-extrabold leading-tight text-nest-charcoal" data-testid="sticky-bar-price">{inr(p.price * pdp.qty)}</p>
          </div>
          <button type="button" onClick={() => pdp.buyNow(p.slug)} disabled={soldOut} tabIndex={barVisible ? 0 : -1} data-testid="sticky-bar-buy-now"
            className="hidden h-12 shrink-0 items-center rounded-full border-[1.5px] border-nest-forest px-4 text-[14px] font-bold text-nest-forest disabled:opacity-40 min-[400px]:inline-flex">Buy Now</button>
          <button type="button" onClick={() => pdp.addToCart(p.slug)} disabled={soldOut || pdp.adding} tabIndex={barVisible ? 0 : -1} data-testid="sticky-bar-add-to-cart"
            className="inline-flex h-12 shrink-0 items-center justify-center gap-2 rounded-full bg-nest-forest px-5 text-[14.5px] font-bold text-white transition-transform duration-150 active:scale-[0.98] disabled:bg-nest-charcoal/30">
            {pdp.adding ? <Loader2 className="h-4 w-4 animate-spin" /> : <ShoppingCart className="h-4 w-4" />}{soldOut ? "Out of Stock" : pdp.added ? "Added" : "Add to Cart"}
          </button>
        </div>
      </div>
    </div>
  );
}

function PdpSkeleton() {
  return (
    <div data-testid="pdp-loading"><Container className="pt-6">
      <div className="grid animate-pulse gap-8 md:grid-cols-2">
        <div className="aspect-square rounded-[26px] bg-nest-sand/60" />
        <div className="space-y-4">
          <div className="h-5 w-28 rounded bg-nest-sand/60" /><div className="h-9 w-3/4 rounded bg-nest-sand/60" />
          <div className="h-4 w-2/3 rounded bg-nest-sand/50" /><div className="h-8 w-40 rounded bg-nest-sand/60" />
          <div className="grid grid-cols-3 gap-2.5"><div className="h-14 rounded-2xl bg-nest-sand/50" /><div className="h-14 rounded-2xl bg-nest-sand/50" /><div className="h-14 rounded-2xl bg-nest-sand/50" /></div>
          <div className="h-12 rounded-full bg-nest-sand/60" />
        </div>
      </div>
    </Container></div>
  );
}
