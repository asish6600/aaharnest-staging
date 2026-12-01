import { Outlet, useLocation } from "react-router-dom";
import { useEffect, useLayoutEffect } from "react";
import { useNavigationType } from "react-router-dom";
import { MobileBottomNav } from "@/components/MobileBottomNav";
import { BackButton } from "@/components/BackButton";
import { Toaster } from "sonner";
import { Header } from "@/components/Header";
import { Footer } from "@/components/Footer";
import { CartDrawer } from "@/components/CartDrawer";
import { FestivalGreeting } from "@/components/FestivalGreeting";
import { FestivalBackdrop } from "@/components/FestivalBackdrop";
import { SupportChat } from "@/components/SupportChat";

/* New navigation → top of page. Back/forward (POP) → the exact position the visitor left,
   retried while async content (product grids) is still loading so we don't land on the footer. */
const POS = "an_scroll_pos";
const readPos = () => { try { return JSON.parse(sessionStorage.getItem(POS) || "{}"); } catch { return {}; } };
let activeKey = null; // the history entry the current scroll position belongs to
let saveTimer = null;
function ScrollManager() {
  const location = useLocation();
  const navType = useNavigationType();
  useEffect(() => {
    if ("scrollRestoration" in window.history) window.history.scrollRestoration = "manual";
    const onScroll = () => {
      clearTimeout(saveTimer);
      const key = activeKey, y = window.scrollY;
      saveTimer = setTimeout(() => { if (key !== activeKey) return; const m = readPos(); m[key] = y; try { sessionStorage.setItem(POS, JSON.stringify(m)); } catch { /* ignore */ } }, 100);
    };
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);
  useLayoutEffect(() => {
    clearTimeout(saveTimer); // a pending save belongs to the page we just left
    activeKey = location.key;
    const y = readPos()[location.key] || 0;
    if (navType !== "POP" || !y) { window.scrollTo(0, 0); return undefined; }
    let tries = 0;
    const id = setInterval(() => {
      tries += 1;
      const max = document.documentElement.scrollHeight - window.innerHeight;
      if (max >= y - 4 || tries > 80) { window.scrollTo(0, Math.min(y, max)); clearInterval(id); }
    }, 50);
    return () => clearInterval(id);
  }, [location.key, navType]);
  return null;
}

export function Layout() {
  return (
    <div className="relative flex min-h-screen flex-col bg-cream">
      <ScrollManager />
      <FestivalBackdrop />
      <Header />
      <main className="flex-1 pb-[calc(4rem+env(safe-area-inset-bottom))] md:pb-0">
        <BackButton />
        <Outlet />
      </main>
      {/* Footer is desktop/tablet only; on mobile its links live in the menu's "Information & Support". */}
      <div className="hidden md:block" data-testid="footer-wrapper"><Footer /></div>
      <MobileBottomNav />
      <CartDrawer />
      <FestivalGreeting />
      <SupportChat />
      <Toaster position="top-center" richColors toastOptions={{ style: { fontFamily: "Inter, sans-serif" } }} />
    </div>
  );
}
