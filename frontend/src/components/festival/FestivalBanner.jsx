/**
 * Compact homepage festival banner (≈96px, full content width, 14px radius).
 *
 * Layers (bottom → top):
 *   1. festival artwork (full background, object-cover — never stretched)
 *      + a very slow drift, except on sacred artwork which never moves
 *   2. festival animation layer (fireworks, snow, particles…) — under the scrim
 *   3. readability scrim (left → right gradient)
 *   4. sweep layer (New Year light sweep behind the offer)
 *   5. right-zone foreground (diyas, sleigh, lights, kites) — never under the CTA
 *   6. promo copy + discount chip + CTA (left column)
 *   7. full-banner link (tap target)
 *
 * The campaign (festival, dates, discount, artwork, priority, activation) comes from
 * Admin Studio via GET /api/campaign/festival — nothing here is date-driven.
 */
import { useEffect, useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { ArrowRight, Clock } from "lucide-react";
import api from "@/lib/api";
import { LangLink } from "@/components/LangLink";
import { FESTIVAL_META, starterArt, campaignYear, fillYear, discountLabel, ctaPath, campaignEndMs, endsInLabel } from "@/lib/festivalMeta";
import { festivalFx } from "@/components/festival/FestivalFx";
import "@/components/festival/festival.css";

const CACHE_KEY = "an_festival_banner_v1";

function readCache() {
  try {
    const c = JSON.parse(localStorage.getItem(CACHE_KEY) || "null");
    if (c && c.end_at && new Date(c.end_at) < new Date()) return null; // never show an expired campaign
    return c || undefined;
  } catch { return undefined; }
}

/** The single live festival campaign (highest priority), or null. Cached so repeat visits
 *  paint the banner immediately — no layout shift once the fetch resolves. */
export function useFestivalCampaign() {
  return useQuery({
    queryKey: ["festival-campaign"],
    queryFn: async () => {
      const c = (await api.get("/campaign/festival")).data.campaign || null;
      // anchor the countdown to the SERVER clock: device clocks on phones are often off
      if (c && c.seconds_left != null) c._endMs = Date.now() + c.seconds_left * 1000;
      try { c ? localStorage.setItem(CACHE_KEY, JSON.stringify(c)) : localStorage.removeItem(CACHE_KEY); } catch { /* private mode */ }
      return c;
    },
    initialData: readCache,
    initialDataUpdatedAt: 0,
    staleTime: 5 * 60 * 1000,
    retry: 1,
  });
}

function usePlayState(ref) {
  const [play, setPlay] = useState(true);
  useEffect(() => {
    const el = ref.current;
    if (!el) return undefined;
    let visible = true;
    const sync = () => setPlay(visible && document.visibilityState !== "hidden");
    const io = typeof IntersectionObserver !== "undefined"
      ? new IntersectionObserver(([e]) => { visible = e.isIntersecting; sync(); }, { threshold: 0.01 })
      : null;
    io?.observe(el);
    document.addEventListener("visibilitychange", sync);
    return () => { io?.disconnect(); document.removeEventListener("visibilitychange", sync); };
  }, [ref]);
  return play;
}

/**
 * @param campaign  festival campaign (public or Studio shape)
 * @param preview   render without a link (Admin Studio preview)
 * @param motion    "auto" | "static" — "static" forces the reduced-motion fallback
 */
export function FestivalBanner({ campaign: c, preview = false, motion = "auto", className = "" }) {
  const ref = useRef(null);
  const play = usePlayState(ref);
  const [artFailed, setArtFailed] = useState(false);
  useEffect(() => setArtFailed(false), [c?.banner_image, c?.festival]);
  const endMs = campaignEndMs(c);
  const now = useMinuteClock(!!endMs);
  if (!c) return null;
  if (!preview && endMs && now >= endMs) return null; // campaign just ended — never show a stale offer
  const endsIn = endsInLabel(endMs, now);

  const festival = c.festival || "";
  const preset = c.animation_preset && c.animation_preset !== "auto" ? c.animation_preset : festival;
  const meta = FESTIVAL_META[festival] || FESTIVAL_META[preset] || FESTIVAL_META.diwali;
  const intensity = c.animation_intensity || "standard";
  const year = campaignYear(c);
  const starter = starterArt(festival) || starterArt(preset);
  const custom = c.banner_image && !artFailed ? c.banner_image : "";
  const art = custom ? { src: custom } : starter;
  const heading = fillYear(c.heading || c.campaign_name, year);
  const subtitle = fillYear(c.subtitle, year);
  const eyebrow = `${c.emoji || meta.emoji} ${meta.label}${festival === "new-year" ? ` ${year}` : ""}`;
  const discount = discountLabel(c);
  const cta = c.cta_text || "Shop now";
  const fx = preset === "none" ? {} : festivalFx(preset, intensity);
  const isStatic = motion === "static" || preset === "none";
  const s = meta.scrim;

  return (
    <div ref={ref}
      className={`fb-root group relative isolate h-[96px] w-full overflow-hidden rounded-[14px] shadow-[0_8px_22px_rgba(20,14,6,0.18)] ring-1 ring-black/5 ${className}`}
      style={{ background: meta.base }}
      data-testid="festival-banner" data-festival={festival} data-preset={preset || "none"} data-intensity={intensity}
      data-play={play ? "on" : "off"} data-motion={isStatic ? "static" : "auto"}>

      {/* 1 — artwork */}
      {art && (
        <img src={art.src} srcSet={art.srcSet} sizes="(min-width: 768px) 1080px, 100vw" alt="" aria-hidden
          decoding="async" draggable={false} width={1080} height={420}
          onError={() => (custom ? setArtFailed(true) : null)}
          className={`fb-art absolute inset-0 h-full w-full select-none object-cover ${meta.sacred || custom ? "" : "fb-art-drift"}`}
          style={{ objectPosition: custom ? "70% 50%" : meta.pos }} data-testid="festival-banner-art" />
      )}

      {/* 2 — festival animation (behind the copy) */}
      {fx.back && <div className="fb-fx inset-0" data-testid="festival-banner-fx">{fx.back}</div>}

      {/* 3 — readability scrim */}
      <div className="pointer-events-none absolute inset-0" aria-hidden
        style={{ background: `linear-gradient(90deg, rgba(${s},.93) 0%, rgba(${s},.82) 40%, rgba(${s},.38) 66%, rgba(${s},.06) 100%)` }} />

      {/* 4 — sweep behind the offer */}
      {fx.sweep && <div className="fb-fx inset-y-0 left-0 w-[62%]">{fx.sweep}</div>}

      {/* 5 — right-zone foreground, never under the copy/CTA column */}
      {fx.front && <div className="fb-front inset-y-0 right-0">{fx.front}</div>}

      {/* 6 — promo copy + CTA. Sized by container queries on .fb-root (festival.css), so the
          banner adapts to its own width — identical in the Studio preview frame and on a phone. */}
      <div className="fb-copy fb-col relative z-[3] h-full min-w-0 pr-1" aria-hidden={!preview}>
        <div className="fb-textblock min-w-0">
          <div className="fb-eyebrow flex min-w-0 items-center gap-1.5 leading-[1.3]">
            <span className="truncate font-700 uppercase tracking-[0.16em]" style={{ color: meta.muted }} data-testid="festival-banner-eyebrow">{eyebrow}</span>
            {endsIn && (
              <span className="fb-ends inline-flex shrink-0 items-center gap-[3px] whitespace-nowrap rounded-full bg-white/15 px-1.5 py-[1px] font-800 uppercase tracking-wide text-[#FFFDF7] ring-1 ring-white/25"
                data-testid="festival-banner-ends-in"><Clock className="fb-ends-icon" aria-hidden />{endsIn}</span>
            )}
          </div>
          <h2 className="fb-heading mt-[2px] truncate font-serif leading-[1.2] text-[#FFFDF7]" data-testid="festival-banner-heading">{heading}</h2>
          {subtitle && <p className="fb-sub mt-0.5 truncate leading-snug" style={{ color: meta.muted }} data-testid="festival-banner-subtitle">{subtitle}</p>}
        </div>
        <div className="fb-actions flex min-w-0 items-center gap-1.5">
          {discount && (
            <span className="fb-chip shrink-0 whitespace-nowrap rounded-full font-800 uppercase leading-none tracking-wide shadow-sm"
              style={{ background: meta.chipBg, color: meta.chipText }} data-testid="festival-banner-discount">{discount}</span>
          )}
          <span className="fb-cta relative inline-flex min-w-0 items-center gap-1 overflow-hidden rounded-full border border-[#F3CD7A] bg-[#E8B547] font-700 text-[#1A2E22]"
            data-testid="banner-cta-button">
            <span className="fb-cta-sheen pointer-events-none absolute inset-y-0 left-0 w-1/3 bg-gradient-to-r from-transparent via-white/60 to-transparent" aria-hidden />
            <span className="relative truncate">{cta}</span>
            <ArrowRight className="fb-cta-arrow relative h-3.5 w-3.5 shrink-0" />
          </span>
        </div>
      </div>

      {/* 7 — tap target */}
      {!preview && (
        <LangLink to={ctaPath(c)} className="absolute inset-0 z-[4] rounded-[14px] outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-[#E8B547]"
          aria-label={[heading, discount, endsIn, cta].filter(Boolean).join(" — ")} data-testid="festival-banner-link" />
      )}
    </div>
  );
}

/** The next scheduled festival campaign (for the "coming up" teaser), or null. */
export function useUpcomingFestivalCampaign() {
  return useQuery({
    queryKey: ["festival-campaign-upcoming"],
    queryFn: async () => (await api.get("/campaign/festival/upcoming")).data.campaign || null,
    staleTime: 5 * 60 * 1000,
    retry: 1,
  });
}

/** Re-render every minute so the countdown chip stays current (and the banner leaves on time). */
function useMinuteClock(active) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    if (!active) return undefined;
    const id = setInterval(() => setNow(Date.now()), 60 * 1000);
    return () => clearInterval(id);
  }, [active]);
  return now;
}

/** Homepage slot — renders nothing (and reserves no space) when no festival campaign is live. */
export function HomeFestivalBanner({ className = "", testid = "home-festival-banner" }) {
  const { data } = useFestivalCampaign();
  if (!data) return null;
  return <div className={className} data-testid={testid}><FestivalBanner campaign={data} /></div>;
}

export default FestivalBanner;
