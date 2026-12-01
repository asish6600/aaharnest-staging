import api from "@/lib/api";

const SRC = "https://checkout.razorpay.com/v1/checkout.js";
let loading;

export function loadRazorpay() {
  if (window.Razorpay) return Promise.resolve(true);
  if (!loading) {
    loading = new Promise((resolve) => {
      const s = document.createElement("script");
      s.src = SRC;
      s.async = true;
      s.onload = () => resolve(true);
      s.onerror = () => { loading = null; resolve(false); };
      document.body.appendChild(s);
    });
  }
  return loading;
}

/* Opens the Razorpay modal for a server-created order. Resolves with
   { status: "paid" | "dismissed" | "failed" | "unavailable", order?, error? }. */
export async function payWithRazorpay(p) {
  if (!(await loadRazorpay())) return { status: "unavailable", error: "Could not load the payment window. Check your connection and retry." };
  return new Promise((resolve) => {
    let lastError = null;
    const rzp = new window.Razorpay({
      key: p.key_id, order_id: p.order_id, amount: p.amount, currency: p.currency,
      name: p.name, description: p.description, prefill: p.prefill,
      theme: { color: "#174B36" },
      handler: async (res) => {
        try {
          const { data } = await api.post("/payments/razorpay/verify", { order_number: p.order_number, ...res });
          resolve({ status: "paid", order: data.order });
        } catch (e) {
          resolve({ status: "failed", error: e?.response?.data?.detail || "We could not confirm your payment. If money was debited, it will be reconciled automatically." });
        }
      },
      modal: {
        ondismiss: () => {
          api.post("/payments/razorpay/failed", { order_number: p.order_number, dismissed: true, reason: lastError?.description }).catch(() => {});
          resolve(lastError ? { status: "failed", error: lastError.description } : { status: "dismissed" });
        },
      },
    });
    rzp.on("payment.failed", (r) => {
      lastError = r?.error || { description: "Payment failed." };
      api.post("/payments/razorpay/failed", {
        order_number: p.order_number, reason: lastError.description, code: lastError.code, payment_id: lastError.metadata?.payment_id,
      }).catch(() => {});
    });
    rzp.open();
  });
}
