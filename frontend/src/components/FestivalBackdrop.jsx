/**
 * Festival backdrop — the app-wide seasonal layer.
 *
 * Mounted once in Layout.jsx so the festive mood reaches every page, not just the
 * home page. It is purely decorative: a fixed, very low-opacity image wash plus two
 * ambient colour glows behind all content (`-z-10`, `pointer-events-none`), so it
 * can never intercept a click or drop text contrast. Content keeps its own solid
 * surfaces, which is what guarantees AA.
 *
 * Driven entirely by the date (lib/festivals.js) — static, no fetch.
 */
import { useFestivalTheme } from "@/lib/festivals";

export function FestivalBackdrop() {
  const f = useFestivalTheme();
  if (!f.festive) return null;

  return (
    <div className="pointer-events-none fixed inset-0 -z-10 overflow-hidden" aria-hidden
      data-testid="festival-backdrop" data-festival={f.key}>
      {f.image && (
        <img src={f.image} alt="" className="absolute inset-0 h-full w-full object-cover opacity-[0.07]" />
      )}
      <div className="absolute inset-0 bg-cream/80" />
      <div className="absolute -right-32 -top-32 h-[28rem] w-[28rem] rounded-full blur-3xl"
        style={{ background: f.accentHex, opacity: 0.1 }} />
      <div className="absolute -bottom-40 -left-32 h-[26rem] w-[26rem] rounded-full blur-3xl"
        style={{ background: "#8FAF82", opacity: 0.1 }} />
    </div>
  );
}

/* The old date-driven FestivalRibbon was replaced by the compact, Admin-Studio-controlled
   <HomeFestivalBanner /> (components/festival/FestivalBanner.jsx). */

export default FestivalBackdrop;
