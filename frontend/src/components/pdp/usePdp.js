import { useCallback, useEffect, useState } from "react";
import { toast } from "sonner";
import api, { apiError } from "@/lib/api";
import { useCart } from "@/context/CartContext";
import { useAuth } from "@/context/AuthContext";
import { useLangNavigate } from "@/components/LangLink";

/* Product-page state shared by desktop, tablet and mobile layouts.
   Uses only the existing endpoints: GET /products/:slug, /me/wishlist and the cart context. */
export function usePdp(slug) {
  const [d, setD] = useState(null);
  const [qty, setQty] = useState(1);
  const [switching, setSwitching] = useState(null);
  const [adding, setAdding] = useState(false);
  const [added, setAdded] = useState(false);
  const [wished, setWished] = useState(false);
  const { add } = useCart();
  const { isAuthed } = useAuth();
  const navigate = useLangNavigate();

  useEffect(() => {
    let live = true;
    setD(null); setQty(1); setAdded(false);
    api.get(`/products/${slug}`).then((r) => live && setD(r.data)).catch(() => live && setD(false));
    return () => { live = false; };
  }, [slug]);

  // Pack sizes are sibling SKUs: swap in place, keep the URL in sync, cart stays keyed by the chosen slug.
  const switchVariant = useCallback(async (vSlug) => {
    if (!vSlug || vSlug === d?.product?.slug) return;
    setSwitching(vSlug);
    try {
      const { data } = await api.get(`/products/${vSlug}`);
      setD(data); setQty(1); setAdded(false);
      window.history.replaceState(null, "", window.location.pathname.replace(/\/product\/[^/?#]+/, `/product/${vSlug}`));
    } catch (e) { toast.error(apiError(e)); } finally { setSwitching(null); }
  }, [d?.product?.slug]);

  const addToCart = async (pslug) => {
    setAdding(true);
    try { await add(pslug, qty); setAdded(true); setTimeout(() => setAdded(false), 2200); }
    finally { setAdding(false); }
  };
  const buyNow = async (pslug) => { await add(pslug, qty, false); navigate(isAuthed ? "/checkout" : "/auth?next=/checkout"); };
  const toggleWish = async (pslug) => {
    if (!isAuthed) { navigate("/auth"); return; }
    try {
      if (wished) { await api.delete(`/me/wishlist/${pslug}`); setWished(false); toast.success("Removed from wishlist"); }
      else { await api.post("/me/wishlist", { product_slug: pslug }); setWished(true); toast.success("Added to wishlist"); }
    } catch (e) { toast.error(apiError(e)); }
  };

  return { d, setD, qty, setQty, switching, switchVariant, adding, added, addToCart, buyNow, wished, toggleWish, isAuthed };
}

/* Strip placeholder values ("to be updated") so they are never presented as facts. */
export const real = (v) => (v && !/to be updated|being updated|^tbd$/i.test(String(v)) ? v : null);
