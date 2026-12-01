import { useEffect, useState } from "react";
import { track, itemOf } from "@/lib/analytics";
import { toast } from "sonner";
import { Truck, HeartHandshake, Wallet, Loader2, CreditCard } from "lucide-react";
import { payWithRazorpay } from "@/lib/razorpay";
import { FreeShippingBar } from "@/components/MobileBottomNav";
import api, { inr, apiError } from "@/lib/api";
import { useCart } from "@/context/CartContext";
import { Container, Section, SectionHeading, useSEO } from "@/components/common";
import { useLangNavigate } from "@/components/LangLink";

const STATES = ["Andhra Pradesh","Arunachal Pradesh","Assam","Bihar","Chhattisgarh","Goa","Gujarat","Haryana","Himachal Pradesh","Jharkhand","Karnataka","Kerala","Madhya Pradesh","Maharashtra","Manipur","Meghalaya","Mizoram","Nagaland","Odisha","Punjab","Rajasthan","Sikkim","Tamil Nadu","Telangana","Tripura","Uttar Pradesh","Uttarakhand","West Bengal","Andaman & Nicobar Islands","Chandigarh","Dadra & Nagar Haveli and Daman & Diu","Delhi","Jammu & Kashmir","Ladakh","Lakshadweep","Puducherry"];

export default function Checkout() {
  const { cart, refresh } = useCart();
  const navigate = useLangNavigate();
  const [addr, setAddr] = useState({ full_name: "", mobile: "", address: "", apartment: "", landmark: "", city: "", state: "", pincode: "" });
  const [donation, setDonation] = useState(0);
  const [serv, setServ] = useState(null);
  const [busy, setBusy] = useState(false);
  const [errors, setErrors] = useState({});
  const [method, setMethod] = useState("cod");
  const [onlineOk, setOnlineOk] = useState(false);
  useEffect(() => { api.get("/payments/config").then((r) => { setOnlineOk(!!r.data.razorpay_enabled); if (r.data.razorpay_enabled) setMethod("razorpay"); }).catch(() => setOnlineOk(false)); }, []);
  useSEO({ title: "Confirm Details · AaharNest" });

  useEffect(() => { refresh(); }, [refresh]);
  // Returning customers: start from the default (or latest) saved address — still fully editable.
  useEffect(() => {
    api.get("/me/addresses").then((r) => {
      const list = r.data.addresses || [];
      const a = list.find((x) => x.is_default) || list[list.length - 1];
      if (!a) return;
      setAddr((cur) => (cur.full_name || cur.address ? cur : Object.fromEntries(Object.keys(cur).map((k) => [k, a[k] || ""]))));
    }).catch(() => {});
  }, []);
  useEffect(() => { if (cart?.items?.length) track("begin_checkout", { value: cart.items.reduce((t, i) => t + (Number(i.price) || 0) * i.qty, 0), items: cart.items.map((i) => itemOf(i, i.qty)) }); }, [cart?.items?.length]); // eslint-disable-line react-hooks/exhaustive-deps
  useEffect(() => {
    if (/^[1-9][0-9]{5}$/.test(addr.pincode)) {
      api.post("/serviceability", { pin: addr.pincode }).then((r) => setServ(r.data)).catch(() => setServ(null));
    } else setServ(null);
  }, [addr.pincode]);

  const set = (k) => (e) => { setAddr({ ...addr, [k]: e.target.value }); setErrors((x) => ({ ...x, [k]: "" })); };
  const setMobile = (e) => { setAddr({ ...addr, mobile: e.target.value.replace(/\D/g, "").replace(/^(91|0)(?=\d{10})/, "").slice(0, 10) }); setErrors((x) => ({ ...x, mobile: "" })); };
  const [coinQ, setCoinQ] = useState(null);
  const [useCoins, setUseCoins] = useState(false);
  useEffect(() => { api.get("/me/coins/quote").then((r) => setCoinQ(r.data)).catch(() => setCoinQ(null)); }, [cart.subtotal]);
  const coinRs = useCoins && coinQ?.max_redeemable ? coinQ.discount : 0;
  const grand = Math.max(0, cart.grand_total + donation - coinRs);
  // Price breakdown from the server cart: MRP total vs selling total = product discount.
  const mrpTotal = cart.items.reduce((n, it) => n + Math.max(it.mrp || it.price, it.price) * it.qty, 0);
  const productDiscount = Math.max(0, mrpTotal - cart.subtotal) + (cart.discount || 0);

  const validate = () => {
    const e = {};
    if (addr.full_name.trim().length < 2) e.full_name = "Enter the recipient's full name.";
    if (!/^[6-9]\d{9}$/.test(addr.mobile)) e.mobile = "Enter a valid 10-digit Indian mobile number starting with 6, 7, 8 or 9.";
    if (addr.address.trim().length < 5) e.address = "Enter the house number and street.";
    if (addr.city.trim().length < 2) e.city = "Enter your city.";
    if (!addr.state) e.state = "Select your state.";
    if (!/^[1-9]\d{5}$/.test(addr.pincode)) e.pincode = "Enter a valid 6-digit PIN code.";
    setErrors(e);
    return Object.keys(e).length === 0;
  };

  const placeOrder = async () => {
    if (cart.items.length === 0) return toast.error("Your cart is empty.");
    if (!validate()) return toast.error("Please correct the highlighted details.");
    if (serv && !serv.serviceable) return toast.error("We don't deliver to this PIN code yet.");
    setBusy(true);
    try {
      const pm = method === "razorpay" && onlineOk ? "razorpay" : "cod";
      const { data } = await api.post("/orders", { address: addr, payment_method: pm, donation_amount: donation, save_address: true, use_coins: useCoins && !!coinQ?.max_redeemable });
      await refresh();
      if (pm === "razorpay") {
        const r = await payWithRazorpay(data.razorpay);
        if (r.status === "paid") toast.success("Payment successful");
        else if (r.status === "dismissed") toast.message("Payment not completed. You can retry from the order page.");
        else toast.error(r.error);
      }
      navigate(`/order/${data.order.order_number}`);
    } catch (e) { toast.error(apiError(e)); } finally { setBusy(false); }
  };

  const field = "w-full rounded-xl border border-sage/50 bg-white px-4 py-2.5 outline-none focus:border-forest";

  return (
    <Section><Container>
      <SectionHeading eyebrow="Checkout" title="Confirm Details" />
      <div className="grid gap-8 lg:grid-cols-[1fr_380px]">
        <div className="space-y-6">
          {/* address */}
          <div className="rounded-2xl border border-sage/30 bg-white p-6">
            <h3 className="flex items-center gap-2 font-serif text-xl text-charcoal"><Truck className="h-5 w-5 text-forest" />Delivery Address</h3>
            <div className="mt-4 grid gap-3 sm:grid-cols-2">
              <input placeholder="Full Name" value={addr.full_name} onChange={set("full_name")} data-testid="checkout-name" className={field} />
              <div>
                <div className={`flex items-center overflow-hidden rounded-xl border bg-white focus-within:border-forest ${errors.mobile ? "border-destructive" : "border-sage/50"}`}>
                  <span className="pl-4 pr-1 text-charcoal/60">+91</span>
                  <input type="tel" inputMode="numeric" autoComplete="tel-national" maxLength={10} placeholder="10-digit mobile number" value={addr.mobile} onChange={setMobile}
                    aria-invalid={!!errors.mobile} data-testid="checkout-mobile" className="w-full bg-transparent px-2 py-2.5 outline-none" />
                </div>
                {errors.mobile && <p className="mt-1 text-xs text-destructive" data-testid="checkout-mobile-error">{errors.mobile}</p>}
              </div>
              <input placeholder="Address (House no, Street)" value={addr.address} onChange={set("address")} data-testid="checkout-address" className={`${field} sm:col-span-2`} />
              <input placeholder="Apartment / House (optional)" value={addr.apartment} onChange={set("apartment")} data-testid="checkout-apartment" className={field} />
              <input placeholder="Landmark (optional)" value={addr.landmark} onChange={set("landmark")} data-testid="checkout-landmark" className={field} />
              <input placeholder="City" value={addr.city} onChange={set("city")} data-testid="checkout-city" className={field} />
              <select value={addr.state} onChange={set("state")} data-testid="checkout-state" className={field}>
                <option value="">Select State / UT</option>
                {STATES.map((s) => <option key={s} value={s}>{s}</option>)}
              </select>
              <input placeholder="PIN Code" value={addr.pincode} onChange={(e) => setAddr({ ...addr, pincode: e.target.value.replace(/\D/g, "").slice(0, 6) })} data-testid="checkout-pincode" className={field} />
            </div>
            {Object.entries(errors).filter(([k, v]) => v && k !== "mobile").map(([k, v]) => <p key={k} className="mt-2 text-xs text-destructive" data-testid={`checkout-error-${k}`}>{v}</p>)}
            {serv && <p className={`mt-3 text-sm ${serv.serviceable ? "text-forest" : "text-destructive"}`} data-testid="checkout-serviceability">{serv.message}</p>}
          </div>

          {/* donation */}
          <div className="rounded-2xl border border-amber/40 bg-amber/10 p-6" data-testid="donation-selector">
            <h3 className="flex items-center gap-2 font-serif text-xl text-charcoal"><HeartHandshake className="h-5 w-5 text-amber" />Help a Child Learn</h3>
            <p className="mt-1 text-sm text-charcoal/70">Add ₹1 or ₹2 to your order to support educational opportunities for underprivileged children in India. Completely voluntary.</p>
            <div className="mt-4 flex gap-2">
              {[0, 1, 2].map((v) => (
                <button key={v} onClick={() => setDonation(v)} data-testid={`donation-${v}`}
                  className={`rounded-full px-5 py-2 text-sm font-600 transition-colors ${donation === v ? "bg-forest text-cream" : "bg-white text-charcoal ring-1 ring-sage/40"}`}>
                  {v === 0 ? "No contribution" : `Add ₹${v}`}
                </button>
              ))}
            </div>
          </div>

          {/* payment */}
          <div className="rounded-2xl border border-sage/30 bg-white p-6">
            <h3 className="flex items-center gap-2 font-serif text-xl text-charcoal"><Wallet className="h-5 w-5 text-forest" />Payment Method</h3>
            {onlineOk && (
              <label className={`mt-4 flex cursor-pointer items-center gap-3 rounded-xl border-2 p-4 transition-colors ${method === "razorpay" ? "border-forest bg-cream" : "border-sage/40 bg-white"}`}>
                <input type="radio" name="pay" checked={method === "razorpay"} onChange={() => setMethod("razorpay")} data-testid="payment-razorpay" className="accent-forest" />
                <div><p className="flex items-center gap-2 font-600 text-charcoal"><CreditCard className="h-4 w-4 text-forest" />Online Payment – Razorpay</p><p className="text-xs text-charcoal/60">UPI, cards, net banking and wallets. Secured by Razorpay.</p></div>
              </label>
            )}
            <label className={`mt-3 flex cursor-pointer items-center gap-3 rounded-xl border-2 p-4 transition-colors ${method === "cod" || !onlineOk ? "border-forest bg-cream" : "border-sage/40 bg-white"}`}>
              <input type="radio" name="pay" checked={method === "cod" || !onlineOk} onChange={() => setMethod("cod")} data-testid="payment-cod" className="accent-forest" />
              <div><p className="font-600 text-charcoal">Cash on Delivery</p><p className="text-xs text-charcoal/60">Pay in cash when your order arrives.</p></div>
            </label>
            {!onlineOk && <p className="mt-2 text-xs text-charcoal/50" data-testid="payment-online-unavailable">Online payment is not available right now.</p>}
          </div>
        </div>

        {/* summary */}
        <aside className="h-fit rounded-2xl border border-sage/30 bg-white p-6">
          <h3 className="font-serif text-xl text-charcoal">Order Summary</h3>
          <div className="mt-4 max-h-56 space-y-2 overflow-y-auto">
            {cart.items.map((it) => <div key={it.slug} className="flex justify-between text-sm"><span className="text-charcoal/70">{it.name}{it.pack_size ? ` (${it.pack_size})` : ""} × {it.qty}</span><span className="font-600">{inr(it.line_total)}</span></div>)}
          </div>
          <dl className="mt-4 space-y-1.5 border-t border-sage/30 pt-4 text-sm text-charcoal/70">
            <div className="flex justify-between"><dt>Total MRP</dt><dd data-testid="checkout-mrp-total">{inr(mrpTotal)}</dd></div>
            <div className="flex justify-between text-forest"><dt>Discount</dt><dd data-testid="checkout-discount">{productDiscount > 0 ? `− ${inr(productDiscount)}` : inr(0)}</dd></div>
            <div className="flex justify-between"><dt>Subtotal</dt><dd>{inr(cart.subtotal)}</dd></div>
            <div className="flex justify-between"><dt>Delivery charges</dt><dd data-testid="checkout-delivery">{cart.shipping === 0 ? "Free" : inr(cart.shipping)}</dd></div>
            {cart.tax > 0 && <div className="flex justify-between"><dt>Taxes</dt><dd>{inr(cart.tax)}</dd></div>}
            {donation > 0 && <div className="flex justify-between text-amber"><dt>Community contribution</dt><dd>{inr(donation)}</dd></div>}
            {coinRs > 0 && <div className="flex justify-between text-forest"><dt>AaharNest Coins ({coinQ.max_redeemable})</dt><dd data-testid="checkout-coins-discount">− {inr(coinRs)}</dd></div>}
          </dl>
          {coinQ?.enabled && (
            <label className="mt-3 flex items-start gap-2 rounded-xl border border-[#E8B547]/50 bg-[#FFF8E6] p-3 text-sm" data-testid="checkout-coins">
              <input type="checkbox" className="mt-0.5 h-4 w-4 accent-[#174B36]" disabled={!coinQ.max_redeemable} checked={useCoins} onChange={(e) => setUseCoins(e.target.checked)} data-testid="checkout-use-coins" />
              <span><b>Use AaharNest Coins</b> — balance {coinQ.balance}.{" "}
                {coinQ.max_redeemable ? `Use ${coinQ.max_redeemable} coins to save ${inr(coinQ.discount)} (max ${coinQ.max_redeem_pct}% of products).` : `You need at least ${coinQ.min_redeem} coins to redeem.`}</span>
            </label>
          )}
          <div className="mt-3 flex justify-between border-t border-sage/30 pt-3 text-lg font-700 text-forest"><span>Final Payable</span><span data-testid="checkout-grand-total">{inr(grand)}</span></div>
          {productDiscount > 0 && <p className="mt-2 rounded-lg bg-[#E9EDE4] px-3 py-2 text-xs font-600 text-forest" data-testid="checkout-savings">You save {inr(productDiscount)} on this order</p>}
          <FreeShippingBar cart={cart} className="mt-3" />
          <button onClick={placeOrder} disabled={busy} data-testid="place-order-btn" className="mt-5 w-full rounded-full bg-amber px-6 py-3 font-700 text-charcoal hover:bg-amber/90 disabled:opacity-60">
            {busy ? <Loader2 className="mx-auto h-5 w-5 animate-spin" /> : method === "razorpay" && onlineOk ? `Pay ${inr(grand)} Securely` : "Place Order (COD)"}
          </button>
          <p className="mt-2 text-center text-xs text-charcoal/50">Totals are calculated and verified securely on our server.</p>
        </aside>
      </div>
    </Container></Section>
  );
}
