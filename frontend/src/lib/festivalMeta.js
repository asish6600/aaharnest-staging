/**
 * Festival banner presets — presentation only (artwork, colours, framing).
 * Dates, discounts, copy, priority and activation all live on the campaign in
 * Admin Studio; nothing here decides WHEN a festival runs.
 *
 * pos     — object-position of the starter art inside the compact 96px strip, tuned so the
 *           focal art (deity, chariot, fireworks, kites) sits in the visible right-hand band.
 * scrim   — RGB of the left-to-right readability gradient.
 * sacred  — artwork shows a deity / sacred chariot: the image itself is NEVER moved or scaled.
 */
export const FESTIVAL_META = {
  "durga-puja": { label: "Durga Puja", emoji: "🌺", art: "durga", pos: "50% 30%", scrim: "20,10,5", muted: "#F3E3B6", chipBg: "#D99A22", chipText: "#1A1002", base: "#2A120A", sacred: true },
  diwali: { label: "Diwali", emoji: "🪔", art: "diwali", pos: "50% 55%", scrim: "14,8,24", muted: "#FADCA5", chipBg: "#F59E0B", chipText: "#1C0D02", base: "#140B22" },
  christmas: { label: "Christmas", emoji: "🎄", art: "christmas", pos: "50% 60%", scrim: "10,28,19", muted: "#D6EFE0", chipBg: "#C2410C", chipText: "#FFFFFF", base: "#0D2218" },
  "new-year": { label: "New Year", emoji: "✨", art: "newyear", pos: "50% 38%", scrim: "8,18,30", muted: "#E0EAFC", chipBg: "#D99A22", chipText: "#1A1002", base: "#0B1522" },
  "rath-yatra": { label: "Rath Yatra", emoji: "🛕", art: "rathyatra", pos: "50% 62%", scrim: "28,15,8", muted: "#FCE3B4", chipBg: "#E11D48", chipText: "#FFFFFF", base: "#2A140A", sacred: true },
  holi: { label: "Holi", emoji: "🎨", art: "holi", pos: "50% 50%", scrim: "22,9,28", muted: "#F3CEEE", chipBg: "#A855F7", chipText: "#FFFFFF", base: "#1C0D24" },
  "makar-sankranti": { label: "Makar Sankranti & Pongal", emoji: "🪁", art: "sankranti", pos: "50% 42%", scrim: "26,17,6", muted: "#FDE68A", chipBg: "#EA580C", chipText: "#FFFFFF", base: "#2A1A08" },
};
export const FESTIVAL_KEYS = Object.keys(FESTIVAL_META);
export const ANIM_PRESETS = ["auto", "none", ...FESTIVAL_KEYS];
export const INTENSITIES = ["subtle", "standard", "lively"];
export const INTENSITY_LABEL = { subtle: "Subtle", standard: "Standard", lively: "Lively" };
export const PRESET_LABEL = (p) => (p === "auto" ? "Match festival" : p === "none" ? "No animation (static)" : FESTIVAL_META[p]?.label || p);

export const starterArt = (key) => {
  const a = FESTIVAL_META[key]?.art;
  return a ? { src: `/images/festivals/${a}-640.webp`, srcSet: `/images/festivals/${a}-640.webp 640w, /images/festivals/${a}-1080.webp 1080w` } : null;
};

const IST_MS = 5.5 * 3600 * 1000;
/** Year in Asia/Kolkata; a New Year campaign that starts in December belongs to the next year. */
export function campaignYear(c) {
  if (c?.campaign_year) return c.campaign_year;
  const t = c?.start_at ? new Date(c.start_at) : new Date();
  const ist = new Date((isNaN(t) ? Date.now() : t.getTime()) + IST_MS);
  return c?.festival === "new-year" && ist.getUTCMonth() === 11 ? ist.getUTCFullYear() + 1 : ist.getUTCFullYear();
}
export const fillYear = (s, year) => String(s || "").replace(/\{year\}/gi, String(year));

export function discountLabel(c) {
  if (c?.max_discount_label) return c.max_discount_label;
  const v = Number(c?.discount_value) || 0;
  if (!v) return "";
  return c.discount_type === "flat" ? `Flat ₹${v} off` : `${v}% off`;
}

export function ctaPath(c) {
  if (c?.target_category) return `/categories/${c.target_category}`;
  if (c?.has_products || (c?.product_slugs || []).length) return `/shop?campaign=${c.campaign_slug}`;
  return "/shop?offers=1";
}

/** UTC ISO -> "YYYY-MM-DDTHH:mm" in Asia/Kolkata, for datetime-local inputs. */
export function toIstInput(iso) {
  if (!iso) return "";
  const t = new Date(iso);
  if (isNaN(t)) return String(iso).slice(0, 16);
  return new Date(t.getTime() + IST_MS).toISOString().slice(0, 16);
}

/** Campaign end as epoch ms. Public campaigns carry `_endMs` (server-anchored: fetch time +
 *  seconds_left); Studio form state carries `_end` (naive IST datetime-local). */
export function campaignEndMs(c) {
  if (!c) return null;
  if (c._endMs) return c._endMs;
  if (c._end) { const t = Date.parse(`${c._end}:00+05:30`); return isNaN(t) ? null : t; }
  if (c.end_at) { const t = Date.parse(c.end_at); return isNaN(t) ? null : t; }
  return null;
}

const HOUR = 3600 * 1000;
/** "Ends in 2 days" / "Ends in 5 hrs" / "Ends in 20 min" — only inside the last 48 hours. */
export function endsInLabel(endMs, now = Date.now()) {
  if (!endMs) return "";
  const left = endMs - now;
  if (left <= 0 || left > 48 * HOUR) return "";
  if (left > 24 * HOUR) return `Ends in ${Math.ceil(left / (24 * HOUR))} days`;
  if (left >= HOUR) { const h = Math.ceil(left / HOUR); return `Ends in ${h} ${h === 1 ? "hr" : "hrs"}`; }
  return `Ends in ${Math.max(1, Math.ceil(left / 60000))} min`;
}

/** "in 5 days" / "tomorrow" / "today" for the upcoming-festival teaser (IST calendar days, server-computed). */
export const inDaysLabel = (d) => (d <= 0 ? "starts today" : d === 1 ? "starts tomorrow" : `in ${d} days`);
