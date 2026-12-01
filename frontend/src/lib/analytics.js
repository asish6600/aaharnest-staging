/* GA4 ecommerce events — sent only when the visitor accepted analytics (tags are not loaded otherwise).
   GTM mode: pushed to dataLayer (GTM's GA4 tags pick them up); GA mode: gtag(). Never both.
   Only product ids/names/prices/quantities and order totals — no personal or payment data. */
export const itemOf = (p, qty = 1) => ({
  item_id: p.sku || p.slug, item_name: p.name, price: Number(p.price) || 0, quantity: qty,
  item_category: p.category || undefined, item_variant: p.pack_size || undefined,
});

export function track(event, params = {}) {
  try {
    const mode = window.__an_tagmode;
    const payload = { currency: "INR", ...params };
    if (mode === "gtm") { window.dataLayer = window.dataLayer || []; window.dataLayer.push({ ecommerce: null }); window.dataLayer.push({ event, ecommerce: payload }); }
    else if (mode === "ga" && typeof window.gtag === "function") window.gtag("event", event, payload);
  } catch { /* analytics must never break the shop */ }
}

/** purchase fires once per order number, even on reloads of the confirmation page. */
export function trackPurchase(order) {
  if (!order?.order_number) return;
  const KEY = "an_ga_tx";
  let sent = [];
  try { sent = JSON.parse(localStorage.getItem(KEY) || "[]"); } catch { /* */ }
  if (sent.includes(order.order_number)) return;
  track("purchase", { transaction_id: order.order_number, value: Number(order.grand_total ?? order.total) || 0, shipping: Number(order.shipping_fee ?? order.shipping) || 0,
    items: (order.items || []).map((i) => itemOf(i, i.qty)) });
  try {
    if (window.__an_ads && typeof window.gtag === "function") {
      window.gtag("event", "conversion", { send_to: window.__an_ads, value: Number(order.grand_total ?? order.total) || 0, currency: "INR", transaction_id: order.order_number });
    }
  } catch { /* ads must never break the shop */ }
  try { localStorage.setItem(KEY, JSON.stringify([...sent, order.order_number].slice(-50))); } catch { /* */ }
}
