/* "Recently viewed" — slugs kept on this device only (no account needed). */
const KEY = "an_recent_v1";
const MAX = 10;

export function recordView(slug) {
  if (!slug) return;
  try {
    const list = JSON.parse(localStorage.getItem(KEY) || "[]").filter((s) => s !== slug);
    localStorage.setItem(KEY, JSON.stringify([slug, ...list].slice(0, MAX)));
  } catch { /* storage unavailable */ }
}

export function recentSlugs() {
  try { return JSON.parse(localStorage.getItem(KEY) || "[]"); } catch { return []; }
}
