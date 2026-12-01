import { useEffect, useState } from "react";
import { useLocation } from "react-router-dom";
import { Menu, Heart, ShoppingBag, Search, User, ChevronRight, LogOut, Coins } from "lucide-react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Sheet, SheetContent, SheetTrigger, SheetClose, SheetTitle } from "@/components/ui/sheet";
import { Accordion, AccordionContent, AccordionItem, AccordionTrigger } from "@/components/ui/accordion";
import { LangLink, useLangNavigate } from "@/components/LangLink";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { SearchDialog } from "@/components/SearchDialog";
import { useI18n } from "@/lib/i18n";
import { useAuth } from "@/context/AuthContext";
import { useCart } from "@/context/CartContext";
import api from "@/lib/api";
import { INFO_GROUPS } from "@/components/mobile/links";

const SHOP_LINKS = [["nav.home", "/"], ["nav.shop", "/shop"], ["nav.allCategories", "/categories"], ["nav.combos", "/combo-packs"], ["Build your combo", "/build-your-combo"], ["nav.deals", "/daily-deals"], ["nav.recipes", "/recipes"]];

/* Compact mobile header (< md). Desktop keeps the original <Header /> untouched. */
export function MobileHeader() {
  const { t } = useI18n();
  const { isAuthed, user, logout } = useAuth();
  const { count, setOpen } = useCart();
  const navigate = useLangNavigate();
  const { pathname } = useLocation();
  const [searchOpen, setSearchOpen] = useState(false);
  const [wishCount, setWishCount] = useState(0);
  const { data: coins } = useQuery({
    queryKey: ["me", "coins-balance", user?.id], enabled: isAuthed, staleTime: 30_000,
    queryFn: () => api.get("/me/coins").then((r) => ({ balance: r.data.balance, enabled: r.data.enabled })),
  });
  const qc = useQueryClient();
  useEffect(() => { if (isAuthed) qc.invalidateQueries({ queryKey: ["me", "coins-balance"] }); }, [pathname, isAuthed, qc]);
  const lbl = (k) => { const v = t(k); return v === k ? k.split(".").pop() : v; };
  const dark = true; // one global header on phones (Categories design is the standard)

  useEffect(() => {
    if (!isAuthed) { setWishCount(0); return; }
    api.get("/me/wishlist").then((r) => setWishCount((r.data.wishlist || []).length)).catch(() => {});
  }, [isAuthed, pathname]);

  return (
    <header className={`sticky top-0 z-50 md:hidden ${dark ? "bg-[#073B29]" : "border-b border-[#E5E1D4] bg-[#F8F6EF]/95 backdrop-blur-md"}`} data-testid="mobile-header" data-variant={dark ? "dark" : "light"}>
      {dark && <img src="/images/m/bg_leaves-480.webp" alt="" aria-hidden className="pointer-events-none absolute inset-0 h-full w-full object-cover object-top opacity-50" />}
      <div className={`relative grid grid-cols-[auto_1fr_auto] items-center gap-2 px-3 ${dark ? "h-[68px]" : "h-14"}`}>
        <Sheet>
          <SheetTrigger asChild>
            <button aria-label="Open menu" data-testid="mobile-menu-trigger"
              className={`flex h-10 w-10 items-center justify-center transition-transform duration-150 active:scale-95 ${dark ? "rounded-2xl border border-white/20 bg-white/10 text-white backdrop-blur-sm" : "rounded-full text-[#174B36]"}`}>
              <Menu className="h-6 w-6" />
            </button>
          </SheetTrigger>
          <SheetContent side="left" className="flex h-[100dvh] w-[86vw] max-w-sm flex-col gap-0 overflow-hidden border-r border-[#E5E1D4] bg-[#F8F6EF] p-0" data-testid="mobile-nav-drawer">
            <SheetTitle className="sr-only">Menu</SheetTitle>
            <div className="flex items-center gap-2 border-b border-[#E5E1D4] px-5 py-4">
              <img src="/brand/aaharnest-mark.png" alt="" className="h-8 w-8 object-contain" />
              <span className="font-serif text-xl font-700"><span className="text-[#174B36]">Aahar</span><span className="text-[#E8B547]">Nest</span></span>
            </div>
            <nav className="flex-1 overflow-y-auto overscroll-contain px-3 pb-10 pt-3" data-testid="mobile-nav-scroll">
              <SheetClose asChild>
                <LangLink to={isAuthed ? "/account" : "/auth"} data-testid="mobile-menu-account"
                  className="mb-3 flex items-center gap-3 rounded-2xl bg-white px-4 py-3 shadow-[0_4px_16px_rgba(23,75,54,0.06)]">
                  <span className="flex h-9 w-9 items-center justify-center rounded-full bg-[#E9EDE4] text-[#174B36]"><User className="h-5 w-5" /></span>
                  <span className="min-w-0 flex-1">
                    <span className="block truncate text-sm font-700 text-[#203B2C]">{isAuthed ? (user?.display_name || user?.email) : "Sign in / Create account"}</span>
                    <span className="block text-xs text-[#637465]">{isAuthed ? "Orders, addresses & wishlist" : "Track orders and save favourites"}</span>
                  </span>
                  <ChevronRight className="h-4 w-4 text-[#637465]" />
                </LangLink>
              </SheetClose>

              <p className="px-3 pb-1 pt-2 text-[11px] font-700 uppercase tracking-[0.14em] text-[#637465]">Shop</p>
              {SHOP_LINKS.map(([k, to]) => (
                <SheetClose asChild key={to}>
                  <LangLink to={to} data-testid={`mobile-nav-${to === "/" ? "home" : to.slice(1)}`}
                    className="flex items-center justify-between rounded-xl px-3 py-2.5 text-[15px] font-600 text-[#203B2C] transition-colors duration-150 active:bg-[#E9EDE4]">
                    {lbl(k)}<ChevronRight className="h-4 w-4 text-[#637465]/60" />
                  </LangLink>
                </SheetClose>
              ))}

              <p className="px-3 pb-1 pt-5 text-[11px] font-700 uppercase tracking-[0.14em] text-[#637465]" data-testid="mobile-info-support-heading">Information &amp; Support</p>
              <Accordion type="single" collapsible className="rounded-2xl bg-white px-3" data-testid="mobile-info-support">
                {INFO_GROUPS.map((g) => (
                  <AccordionItem key={g.id} value={g.id} className="border-[#E5E1D4] last:border-b-0">
                    <AccordionTrigger className="py-3 text-[14px] font-700 text-[#174B36] hover:no-underline" data-testid={`mobile-info-group-${g.id}`}>{g.title}</AccordionTrigger>
                    <AccordionContent className="pb-2">
                      <ul>
                        {g.links.map(([k, to]) => (
                          <li key={to}>
                            <SheetClose asChild>
                              <LangLink to={to} data-testid={`mobile-info-link-${g.id}-${to.slice(1).replace(/\//g, "-")}`}
                                className="block rounded-lg px-2 py-2 text-sm text-[#203B2C]/85 active:bg-[#E9EDE4]">{lbl(k)}</LangLink>
                            </SheetClose>
                          </li>
                        ))}
                      </ul>
                    </AccordionContent>
                  </AccordionItem>
                ))}
              </Accordion>

              <div className="mt-5 px-3"><LanguageSwitcher /></div>
              {isAuthed && (
                <SheetClose asChild>
                  <button onClick={async () => { await logout(); navigate("/"); }} data-testid="mobile-menu-logout"
                    className="mt-4 flex items-center gap-2 px-3 text-sm font-600 text-red-700"><LogOut className="h-4 w-4" />{lbl("account.logout")}</button>
                </SheetClose>
              )}
              <p className="mt-6 px-3 text-[11px] text-[#637465]">© 2026 AaharNest</p>
            </nav>
          </SheetContent>
        </Sheet>

        <LangLink to="/" className="flex items-center justify-center gap-1.5" data-testid="mobile-logo-link" aria-label="AaharNest home">
          <img src="/brand/aaharnest-mark.png" alt="" className="h-7 w-7 object-contain" width="28" height="28" />
          <span className="flex flex-col leading-none">
            <span className="font-serif text-[21px] font-700 leading-none tracking-tight"><span className={dark ? "text-white" : "text-[#174B36]"}>Aahar</span><span className="text-[#E8B547]">Nest</span></span>
            {dark && <span className="mt-0.5 hidden whitespace-nowrap text-[9.5px] tracking-wide text-white/80 min-[360px]:block" data-testid="mobile-logo-tagline">Odisha's Authentic Food Store</span>}
          </span>
        </LangLink>

        <div className={`flex items-center ${dark ? "gap-1.5" : ""}`}>
          <LangLink to="/account/wishlist" aria-label="Wishlist" data-testid="mobile-header-wishlist"
            className={`relative flex h-10 w-10 items-center justify-center rounded-full active:scale-95 ${dark ? "border border-white/20 bg-white/10 text-white backdrop-blur-sm" : "text-[#174B36]"}`}>
            <Heart className="h-[22px] w-[22px]" />
            {wishCount > 0 && <span data-testid="mobile-wishlist-count" className="absolute right-0.5 top-0.5 flex h-[18px] min-w-[18px] items-center justify-center rounded-full bg-[#174B36] px-1 text-[10px] font-700 text-white">{wishCount}</span>}
          </LangLink>
          {isAuthed && coins && coins.enabled !== false && (
            <LangLink to="/account/coins" aria-label={`AaharNest Coins: ${coins.balance}`} data-testid="mobile-header-coins"
              className="flex h-10 items-center gap-1 rounded-full border border-[#E8B547]/50 bg-[#E8B547]/15 pl-2 pr-2.5 text-[#F6D27A] backdrop-blur-sm transition-transform duration-150 active:scale-95">
              <Coins className="h-[17px] w-[17px]" />
              <span data-testid="mobile-header-coins-balance" className="text-[12.5px] font-700 tabular-nums">{coins.balance > 9999 ? `${Math.floor(coins.balance / 1000)}k` : coins.balance}</span>
            </LangLink>
          )}
          <button onClick={() => setOpen(true)} aria-label="Cart" data-testid="cart-trigger-mobile"
            className={`relative flex h-10 w-10 items-center justify-center rounded-full active:scale-95 ${dark ? "border border-white/20 bg-white/10 text-white backdrop-blur-sm" : "text-[#174B36]"}`}>
            <ShoppingBag className="h-[22px] w-[22px]" />
            {count > 0 && <span data-testid="mobile-cart-count" className="absolute right-0.5 top-0.5 flex h-[18px] min-w-[18px] items-center justify-center rounded-full bg-[#E8B547] px-1 text-[10px] font-700 text-[#203B2C]">{count}</span>}
          </button>
        </div>
      </div>
      <div className="relative px-4 pb-3">
        <div className={`flex h-11 w-full items-center rounded-full ${dark ? "border border-white/25 bg-[#DDE8D5]/15 backdrop-blur-md" : "border border-[#E5E1D4] bg-white shadow-[0_2px_10px_rgba(23,75,54,0.05)]"}`}>
          <button onClick={() => setSearchOpen(true)} data-testid="mobile-search-bar"
            className={`flex h-full min-w-0 flex-1 items-center gap-3 px-4 text-left text-sm ${dark ? "text-white/80" : "text-[#637465]"}`}>
            <Search className={`h-[18px] w-[18px] shrink-0 ${dark ? "text-white" : "text-[#174B36]"}`} />
            <span className="truncate">Search millets, rice, spices...</span>
          </button>
        </div>
      </div>
      <SearchDialog open={searchOpen} onOpenChange={setSearchOpen} />
    </header>
  );
}
