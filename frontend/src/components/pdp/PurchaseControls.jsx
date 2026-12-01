import { useState } from "react";
import { Check, Loader2, MapPin, Minus, Plus, ShieldCheck, ShoppingCart, Truck, Zap, PackageCheck } from "lucide-react";
import api, { inr, apiError } from "@/lib/api";

/* ---------- Variant (pack size) selector: only real sibling SKUs from the database ---------- */
export function VariantSelector({ variants, current, switching, onSelect, compact = false }) {
  if (!variants || variants.length < 2) return null;
  return (
    <fieldset className="mt-5" data-testid="pack-size-picker">
      <legend className="text-[13px] font-bold text-nest-charcoal">Pack Size</legend>
      <div className={`mt-2 grid gap-2.5 ${variants.length >= 3 ? "grid-cols-3" : "grid-cols-2"} ${compact ? "" : "max-w-[440px]"}`} role="radiogroup">
        {variants.map((v) => {
          const on = v.slug === current;
          const out = v.out_of_stock || v.stock <= 0;
          return (
            <button key={v.slug} type="button" role="radio" aria-checked={on} onClick={() => onSelect(v.slug)} disabled={out || !!switching}
              data-testid={`pack-option-${v.slug}`}
              className={`relative min-h-[56px] rounded-2xl border px-2 py-2 text-center transition-[border-color,background-color,box-shadow] duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-nest-forest disabled:cursor-not-allowed disabled:opacity-50
                ${on ? "border-nest-forest bg-nest-sage/70 shadow-[inset_0_0_0_1px_#174B32]" : "border-nest-sand bg-white hover:border-nest-forest/60"}`}>
              <span className="block text-[14px] font-bold leading-tight text-nest-charcoal">{v.pack_size}</span>
              <span className="mt-0.5 block text-[12.5px] font-semibold text-nest-forest">{inr(v.price)}</span>
              {out && <span className="block text-[10.5px] font-semibold text-red-700">Out of stock</span>}
              {switching === v.slug && <Loader2 className="absolute right-1.5 top-1.5 h-3.5 w-3.5 animate-spin text-nest-forest" />}
            </button>
          );
        })}
      </div>
    </fieldset>
  );
}

/* ---------- Quantity stepper ---------- */
export function QuantityStepper({ qty, setQty, max = 20, size = "md", testid = "qty" }) {
  const h = size === "sm" ? "h-10" : "h-12";
  return (
    <div className={`inline-flex ${h} shrink-0 items-center rounded-full border border-nest-sand bg-white`} role="group" aria-label="Quantity">
      <button type="button" onClick={() => setQty(Math.max(1, qty - 1))} disabled={qty <= 1} aria-label="Decrease quantity" data-testid={`${testid}-dec`}
        className={`flex ${h} w-10 items-center justify-center rounded-full text-nest-forest disabled:opacity-35`}><Minus className="h-4 w-4" /></button>
      <span className="w-7 text-center text-[15px] font-bold tabular-nums text-nest-charcoal" aria-live="polite" data-testid={`${testid}-value`}>{qty}</span>
      <button type="button" onClick={() => setQty(Math.min(max, qty + 1))} disabled={qty >= max} aria-label="Increase quantity" data-testid={`${testid}-inc`}
        className={`flex ${h} w-10 items-center justify-center rounded-full text-nest-forest disabled:opacity-35`}><Plus className="h-4 w-4" /></button>
    </div>
  );
}

/* ---------- Add to cart / Buy now / Wishlist row ---------- */
export function PurchaseButtons({ pdp, p, soldOut }) {
  const { qty, setQty, adding, added, addToCart, buyNow } = pdp;
  const max = Math.max(1, Math.min(20, Number(p.stock) || 20));
  return (
    <div className="mt-5 grid grid-cols-[auto_1fr] gap-3 sm:grid-cols-[auto_1fr_1fr]" data-testid="pdp-actions">
      <QuantityStepper qty={qty} setQty={setQty} max={max} />
      <button type="button" onClick={() => addToCart(p.slug)} disabled={soldOut || adding} data-testid="pdp-add-to-cart"
        className="inline-flex h-12 min-w-0 items-center justify-center gap-2 rounded-full bg-nest-forest px-6 text-[15px] font-bold text-white shadow-[0_8px_20px_-10px_rgba(6,75,50,0.7)] transition-[background-color,transform] duration-150 hover:bg-nest-deep active:scale-[0.98] disabled:bg-nest-charcoal/30 disabled:shadow-none">
        {adding ? <Loader2 className="h-4 w-4 animate-spin" /> : added ? <Check className="h-4 w-4" /> : <ShoppingCart className="h-4 w-4" />}
        {soldOut ? "Out of Stock" : added ? "Added" : "Add to Cart"}
      </button>
      <button type="button" onClick={() => buyNow(p.slug)} disabled={soldOut} data-testid="pdp-buy-now"
        className="inline-flex h-12 col-span-2 min-w-0 items-center sm:col-span-1 justify-center gap-2 rounded-full border-[1.5px] border-nest-forest bg-white px-5 text-[15px] font-bold text-nest-forest transition-[background-color,transform] duration-150 hover:bg-nest-sage/50 active:scale-[0.98] disabled:border-nest-charcoal/20 disabled:text-nest-charcoal/35">
        <Zap className="h-4 w-4 fill-amber text-amber" />Buy Now
      </button>
    </div>
  );
}

/* ---------- Delivery PIN check (existing /serviceability endpoint) ---------- */
export function DeliveryCheck() {
  const [pin, setPin] = useState("");
  const [busy, setBusy] = useState(false);
  const [serv, setServ] = useState(null);
  const check = async (e) => {
    e.preventDefault();
    if (pin.length !== 6) { setServ({ serviceable: false, message: "Enter a valid 6-digit PIN code." }); return; }
    setBusy(true);
    try { const { data } = await api.post("/serviceability", { pin }); setServ(data); }
    catch (err) { setServ({ serviceable: false, message: apiError(err) }); }
    finally { setBusy(false); }
  };
  return (
    <form onSubmit={check} className="mt-5 flex flex-wrap items-center gap-x-4 gap-y-2" data-testid="pdp-delivery-check">
      <label htmlFor="pdp-pin" className="flex items-center gap-2 text-[13px] font-semibold text-nest-charcoal"><MapPin className="h-4 w-4 text-nest-forest" />Check delivery to your area</label>
      <div className="flex min-w-0 flex-1 basis-[240px] items-center gap-2 rounded-full border border-nest-sand bg-white p-1 pl-4">
        <input id="pdp-pin" inputMode="numeric" autoComplete="postal-code" value={pin} onChange={(e) => setPin(e.target.value.replace(/\D/g, "").slice(0, 6))}
          placeholder="Enter PIN code" data-testid="pdp-pin-input" className="min-w-0 flex-1 bg-transparent text-[14px] outline-none placeholder:text-nest-charcoal/40" />
        <button type="submit" disabled={busy} data-testid="pdp-pin-check" className="h-9 shrink-0 rounded-full bg-nest-forest px-5 text-[13px] font-bold text-white transition-colors duration-150 hover:bg-nest-deep disabled:opacity-60">
          {busy ? <Loader2 className="h-4 w-4 animate-spin" /> : "Check"}
        </button>
      </div>
      {serv && <p role="status" className={`w-full text-[13px] ${serv.serviceable ? "text-nest-forest" : "text-red-700"}`} data-testid="pdp-serviceability-msg">{serv.message}{serv.serviceable && serv.cod ? " · Cash on Delivery available." : ""}</p>}
    </form>
  );
}

/* ---------- Three compact trust indicators (operations the store actually runs) ---------- */
const TRUST = [
  [ShieldCheck, "Secure Checkout", "Encrypted payments"],
  [PackageCheck, "Carefully Packed", "Sealed for transit"],
  [Truck, "Pan-India Delivery", "Shipped from Odisha"],
];
export function TrustRow({ stacked = false }) {
  return (
    <ul className={stacked ? "space-y-5" : "mt-6 grid grid-cols-3 gap-2 border-t border-nest-sand pt-5"} data-testid="pdp-trust-row">
      {TRUST.map(([Icon, t, s]) => (
        <li key={t} className={`flex min-w-0 gap-2 ${stacked ? "items-center" : "flex-col items-center text-center sm:flex-row sm:items-center sm:gap-2.5 sm:text-left"}`}>
          <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-nest-sage/60 text-nest-forest"><Icon className="h-[18px] w-[18px]" /></span>
          <span className="min-w-0"><span className="block text-[12px] font-bold leading-tight text-nest-charcoal sm:text-[12.5px]">{t}</span><span className="mt-0.5 hidden text-[11px] leading-tight text-nest-charcoal/55 sm:block">{s}</span></span>
        </li>
      ))}
    </ul>
  );
}
