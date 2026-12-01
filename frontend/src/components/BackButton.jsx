import { useLocation, useNavigate } from "react-router-dom";
import { ArrowLeft } from "lucide-react";
import { useLangNavigate } from "@/components/LangLink";

/* Persistent back arrow (top-left of every storefront page).
   - In-site history (react-router's history.state.idx > 0) → go back one step; the browser /
     phone back button keeps working exactly the same, and pages restore their own state
     (cart is server-side, checkout keeps a session draft, scroll position is restored).
   - Landed directly on a page with no previous in-site page → go to that page's parent;
     on the home page itself (nothing to go back to) the arrow is hidden. */
const HOME = /^\/(en|hi|or)?\/?$/;

function parentOf(path) {
  const p = path.replace(/^\/(en|hi|or)(?=\/|$)/, "") || "/";
  if (/^\/order\//.test(p)) return "/account/orders";
  if (/^\/checkout/.test(p)) return "/cart";
  if (/^\/product\//.test(p)) return "/shop";
  if (/^\/recipes\/./.test(p)) return "/recipes";
  if (/^\/articles\/./.test(p)) return "/articles";
  if (/^\/categories\/./.test(p)) return "/categories";
  if (/^\/account\/./.test(p)) return "/account";
  return "/";
}

export function BackButton() {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const langNavigate = useLangNavigate();
  const idx = typeof window !== "undefined" ? window.history.state?.idx ?? 0 : 0;
  const hasHistory = idx > 0;
  if (HOME.test(pathname) && !hasHistory) return null;

  // After an order is placed, stepping "back" would land on an empty checkout — go to the orders list instead.
  const isConfirmation = /\/order\//.test(pathname);
  const goBack = () => (hasHistory && !isConfirmation ? navigate(-1) : langNavigate(parentOf(pathname)));

  return (
    <div className="mx-auto w-full max-w-shell px-4 pt-3 sm:px-6 lg:px-10 2xl:px-14" data-testid="back-nav">
      <button type="button" onClick={goBack} aria-label="Go back" data-testid="back-button"
        className="inline-flex h-10 items-center gap-1.5 rounded-full border border-nest-sand bg-white/90 pl-2.5 pr-3.5 text-[13.5px] font-semibold text-nest-charcoal shadow-[0_1px_4px_rgba(37,41,35,0.06)] transition-[background-color,border-color] duration-150 hover:border-nest-forest/50 hover:bg-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-nest-forest">
        <ArrowLeft className="h-[18px] w-[18px] text-nest-forest" />Back
      </button>
    </div>
  );
}
