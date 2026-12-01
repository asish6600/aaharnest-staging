import { ArrowRight, Clock, FileText, Leaf, Package, RotateCcw, Sprout, Thermometer, Activity } from "lucide-react";
import { Accordion, AccordionContent, AccordionItem, AccordionTrigger } from "@/components/ui/accordion";
import { LangLink } from "@/components/LangLink";
import { ProductImg } from "@/components/ProductImg";
import { inr } from "@/lib/api";
import { real } from "./usePdp";

const ODISHA_PHOTO = "/images/media/b54e08b8c9714c9c2e4b15c085dd9b1f6cfd3912445d8e85e97073b3719ad6f6.jpeg"; // existing site photo (Koraput fields)

/* Subtle Odisha line-art (temple shikhara + Konark wheel) — decorative only. */
export function OdishaLineArt({ className = "" }) {
  return (
    <svg viewBox="0 0 220 90" fill="none" stroke="currentColor" strokeWidth="1.1" strokeLinecap="round" aria-hidden="true" className={className}>
      <path d="M4 86h212" />
      <path d="M70 86V58h8V42c0-10 6-20 12-26 6 6 12 16 12 26v16h8v28" /><path d="M90 16V8m-3 2h6" />
      <path d="M80 58h20M78 50h24M82 42h16" /><path d="M86 86V72a4 4 0 0 1 8 0v14" />
      <path d="M118 86V66h6V54c0-6 4-12 8-16 4 4 8 10 8 16v12h6v20" /><path d="M132 38v-6" />
      <path d="M40 86V72h6v-6c0-4 3-8 5-10 2 2 5 6 5 10v6h6v14" />
      <circle cx="180" cy="66" r="14" /><circle cx="180" cy="66" r="3" />
      <path d="M180 52v28M166 66h28M170 56l20 20M190 56l-20 20" />
    </svg>
  );
}

/* "From Odisha to Your Kitchen" — only facts held in the product record. */
export function OriginStory({ p, layout = "card" }) {
  const lines = [
    real(p.origin),
    p.origin_region && !String(p.origin || "").includes(p.origin_region) ? `Sourcing belt: ${p.origin_region}.` : null,
    p.farmer_connected ? "Sourced through AaharNest's farmer network." : null,
    real(p.manufacturer),
  ].filter(Boolean);
  if (!lines.length) return null;
  const wide = layout === "wide";
  return (
    <aside className={`relative overflow-hidden rounded-[26px] border border-nest-sand bg-nest-sage/45 ${wide ? "grid gap-5 p-5 md:grid-cols-[minmax(0,260px)_1fr] md:p-6" : "p-5"}`} data-testid="pdp-origin-story">
      <div>
        {!wide && <h2 className="font-display text-[20px] font-extrabold leading-snug text-nest-charcoal">From Odisha to<br />Your Kitchen</h2>}
        <img src={ODISHA_PHOTO} alt="Farmland in Odisha" loading="lazy" width="520" height="340"
          className={`aspect-[16/10] w-full rounded-2xl object-cover ${wide ? "" : "mt-4"}`} />
      </div>
      <div className="relative">
        {wide && <h2 className="font-display text-[20px] font-extrabold text-nest-charcoal">From Odisha to Your Kitchen</h2>}
        <div className={`space-y-2 text-[13.5px] leading-relaxed text-nest-charcoal/75 ${wide ? "mt-2" : "mt-4"}`} data-testid="pdp-origin-copy">
          {lines.map((l) => <p key={l}>{l}</p>)}
        </div>
        <span className="mt-4 block h-[3px] w-12 rounded-full bg-nest-forest/70" />
      </div>
      <OdishaLineArt className={`pointer-events-none text-nest-forest/25 ${wide ? "absolute bottom-2 right-3 hidden w-48 md:block" : "mt-4 w-full"}`} />
    </aside>
  );
}

/* Product information accordion — empty sections are omitted, never filled with invented data. */
export function ProductInfoAccordion({ p }) {
  const facts = [
    ["Pack size", p.pack_size], ["Net quantity", p.net_quantity], ["SKU", p.sku], ["Shelf life", p.shelf_life],
    ["Country of origin", p.country_of_origin], ["Product type", p.product_type],
    ["FSSAI", real(p.fssai_number) ? `Lic. No. ${p.fssai_number}` : null],
    ["Certification", p.organic_status && p.certification ? `${p.certification}${p.certification_number ? ` · ${p.certification_number}` : ""}` : null],
  ].filter(([, v]) => v);
  const sourcing = [real(p.origin), p.origin_region ? `Sourcing belt: ${p.origin_region}.` : null, p.country_of_origin ? `Country of origin: ${p.country_of_origin}.` : null,
    real(p.manufacturer), p.farmer_connected ? "Sourced through AaharNest's farmer network." : null].filter(Boolean);

  const sections = [
    ["description", FileText, "Product Description", (p.description || facts.length) && (
      <>
        {p.description && <p>{p.description}</p>}
        {facts.length > 0 && (
          <dl className="mt-4 grid gap-x-6 gap-y-1 sm:grid-cols-2">
            {facts.map(([k, v]) => <div key={k} className="flex justify-between gap-3 border-b border-nest-sand/70 py-2"><dt className="text-nest-charcoal/55">{k}</dt><dd className="text-right font-semibold text-nest-charcoal">{v}</dd></div>)}
          </dl>
        )}
        {!p.organic_status && <p className="mt-3 text-[12px] text-nest-charcoal/55">An organic certification is shown only when the certifying body and certificate number are on record for this product.</p>}
      </>
    )],
    ["ingredients", Leaf, "Ingredients", p.is_combo ? (p.net_quantity && <ul className="list-disc space-y-1 pl-5">{String(p.net_quantity).split(", ").map((x) => <li key={x}>{x}</li>)}</ul>) : real(p.ingredients)],
    ["nutrition", Activity, "Nutrition Information", p.nutrition?.length > 0 && (
      <>
        <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">{p.nutrition.map((n) => <div key={n.label} className="rounded-xl bg-nest-warm p-3"><p className="text-[11.5px] text-nest-charcoal/55">{n.label}</p><p className="font-bold text-nest-forest">{n.value}</p></div>)}</div>
        <p className="mt-2 text-[11.5px] text-nest-charcoal/55">Indicative values as recorded for this product.</p>
      </>
    )],
    ["sourcing", Sprout, "Sourcing & Producer", sourcing.length > 0 && <div className="space-y-1.5">{sourcing.map((s) => <p key={s}>{s}</p>)}</div>],
    ["storage", Thermometer, "Storage Instructions", (real(p.storage) || p.shelf_life) && <>{real(p.storage) && <p>{p.storage}</p>}{p.shelf_life && <p className="mt-1.5 text-nest-charcoal/60">Shelf life: {p.shelf_life}.</p>}</>],
    ["shipping", RotateCcw, "Shipping & Returns", (
      <p>Shipped from Odisha with delivery across India — check your PIN code above for timelines and Cash on Delivery. Read our{" "}
        <LangLink to="/shipping" className="font-bold text-nest-forest underline underline-offset-2">shipping policy</LangLink> and{" "}
        <LangLink to="/returns" className="font-bold text-nest-forest underline underline-offset-2">returns policy</LangLink>.</p>
    )],
  ].filter(([, , , body]) => body);

  return (
    <Accordion type="multiple" defaultValue={["description"]} className="divide-y divide-nest-sand overflow-hidden rounded-[22px] border border-nest-sand bg-white" data-testid="pdp-accordion">
      {sections.map(([id, Icon, title, body]) => (
        <AccordionItem key={id} value={id} className="border-none px-4 md:px-6">
          <AccordionTrigger className="gap-3 py-4 text-left font-display text-[15px] font-bold text-nest-charcoal hover:no-underline md:py-5" data-testid={`pdp-section-${id}`}>
            <span className="flex items-center gap-3"><span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-nest-sage/60 text-nest-forest"><Icon className="h-4 w-4" /></span>{title}</span>
          </AccordionTrigger>
          <AccordionContent className="pb-5 pl-11 text-[14px] leading-relaxed text-nest-charcoal/75">{body}</AccordionContent>
        </AccordionItem>
      ))}
    </Accordion>
  );
}

/* Ways to Use — the product's linked recipes; otherwise simple, claim-free kitchen ideas for its category. */
const TIPS = {
  "cold-pressed-oils": [["Everyday Cooking", "Use for daily sautés, dals and sabzis.", "/images/dish-lunch.jpg"], ["Chutneys and Sides", "A spoonful lifts pickles, bhartas and chutneys.", "/images/dish-chilla.jpg"], ["Traditional Recipes", "The oil of choice in many Odia home kitchens.", "/images/dish-upma.jpg"]],
  "organic-millets-grains": [["Breakfast Bowls", "Cook as porridge or upma for a filling start.", "/images/dish-millet.jpg"], ["Rice Swap", "Serve in place of rice with dal or curry.", "/images/dish-lunch.jpg"], ["Snacks", "Turn into chilla, dosa or idli batters.", "/images/dish-idli.jpg"]],
};
const GENERIC = [["Everyday Meals", "Fits easily into daily home cooking.", "/images/dish-lunch.jpg"], ["Breakfast Ideas", "Try it in quick morning recipes.", "/images/breakfast.jpg"], ["Traditional Recipes", "Explore Odia dishes in the Nest Kitchen.", "/images/dish-upma.jpg"]];

export function WaysToUse({ p, recipes = [], locked }) {
  const fromRecipes = recipes.slice(0, 3).map((r) => ({ key: r.slug, title: r.title, text: r.summary, img: r.image, to: `/recipes/${r.slug}`, minutes: r.minutes }));
  const cards = fromRecipes.length ? fromRecipes : (TIPS[p.category] || GENERIC).map(([title, text, img]) => ({ key: title, title, text, img, to: "/recipes" }));
  return (
    <section className="mt-14 md:mt-20" data-testid="pdp-ways-to-use">
      <div className="flex items-end justify-between gap-4">
        <div>
          <p className="text-[11px] font-extrabold uppercase tracking-[0.18em] text-nest-forest/70">{fromRecipes.length ? "Recipes with this product" : "Kitchen ideas"}</p>
          <h2 className="mt-1 font-display text-[24px] font-extrabold text-nest-charcoal md:text-[28px]">Ways to Use</h2>
        </div>
        <LangLink to="/recipes" className="hidden items-center gap-1 text-[14px] font-bold text-nest-forest hover:underline sm:inline-flex">All recipes<ArrowRight className="h-4 w-4" /></LangLink>
      </div>
      <div className="-mx-4 mt-5 flex snap-x gap-4 overflow-x-auto px-4 pb-2 [scrollbar-width:none] md:mx-0 md:grid md:grid-cols-3 md:overflow-visible md:px-0 [&::-webkit-scrollbar]:hidden">
        {cards.map((c) => (
          <LangLink key={c.key} to={c.to} data-testid={`pdp-use-${c.key}`}
            className="group w-[78%] shrink-0 snap-start overflow-hidden rounded-[22px] border border-nest-sand bg-white transition-shadow duration-200 hover:shadow-[0_14px_36px_-20px_rgba(23,75,50,0.45)] sm:w-[46%] md:w-auto">
            <div className="aspect-[4/3] overflow-hidden bg-nest-sand/40">
              <img src={c.img} alt={c.title} loading="lazy" width="480" height="360" className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-[1.04]" />
            </div>
            <div className="p-4">
              <h3 className="font-display text-[16px] font-extrabold text-nest-charcoal">{c.title}</h3>
              {c.text && <p className="mt-1 line-clamp-2 text-[13px] leading-relaxed text-nest-charcoal/65">{c.text}</p>}
              {c.minutes && <p className="mt-2 inline-flex items-center gap-1 text-[12px] text-nest-charcoal/55"><Clock className="h-3.5 w-3.5" />{c.minutes} min{locked ? " · sign in to view" : ""}</p>}
            </div>
          </LangLink>
        ))}
      </div>
    </section>
  );
}

/* Related products — real catalogue items from the API. */
export function RelatedProducts({ items = [] }) {
  if (!items.length) return null;
  return (
    <section className="mt-14 md:mt-20" data-testid="related-products">
      <h2 className="font-display text-[24px] font-extrabold text-nest-charcoal md:text-[28px]">You May Also Like</h2>
      <div className="-mx-4 mt-5 flex snap-x gap-4 overflow-x-auto px-4 pb-2 [scrollbar-width:none] md:mx-0 md:grid md:grid-cols-3 md:overflow-visible md:px-0 lg:grid-cols-4 [&::-webkit-scrollbar]:hidden" data-testid="related-products-grid">
        {items.slice(0, 4).map((rp) => {
          const out = rp.out_of_stock || rp.stock <= 0;
          return (
            <article key={rp.slug} className="flex w-[64%] shrink-0 snap-start flex-col overflow-hidden rounded-[22px] border border-nest-sand bg-white sm:w-[40%] md:w-auto" data-testid={`related-${rp.slug}`}>
              <LangLink to={`/product/${rp.slug}`} className="block aspect-square overflow-hidden bg-white" tabIndex={-1} aria-hidden="true">
                <ProductImg p={rp} sizes="(min-width: 1024px) 22vw, 60vw" alt="" loading="lazy" className="h-full w-full object-cover transition-transform duration-500 hover:scale-[1.04]" />
              </LangLink>
              <div className="flex flex-1 flex-col p-4">
                <h3 className="line-clamp-2 font-display text-[14.5px] font-bold leading-snug text-nest-charcoal">{rp.name}</h3>
                <p className="mt-0.5 text-[12px] text-nest-charcoal/55">{rp.pack_size}</p>
                <div className="mt-2 flex items-baseline gap-2">
                  <span className="text-[16px] font-extrabold text-nest-forest">{inr(rp.price)}</span>
                  {rp.mrp > rp.price && <span className="text-[12px] text-nest-charcoal/40 line-through">{inr(rp.mrp)}</span>}
                </div>
                <p className={`mt-1 inline-flex items-center gap-1 text-[12px] font-semibold ${out ? "text-red-700" : "text-nest-forest"}`}><Package className="h-3.5 w-3.5" />{out ? "Out of stock" : "In stock"}</p>
                <div className="mt-auto pt-3.5">
                  <LangLink to={`/product/${rp.slug}`} data-testid={`related-view-${rp.slug}`}
                    className="flex h-10 items-center justify-center rounded-full border border-nest-forest text-[13px] font-bold text-nest-forest transition-colors duration-150 hover:bg-nest-forest hover:text-white">View Product</LangLink>
                </div>
              </div>
            </article>
          );
        })}
      </div>
    </section>
  );
}
