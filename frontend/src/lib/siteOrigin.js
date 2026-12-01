/**
 * Public site origin used for canonical / hreflang / Open Graph / JSON-LD URLs.
 * The owner sets the live domain in Admin Studio → Google Growth & SEO Studio; it arrives via
 * /api/site-integrations (SiteIntegrations sets it). Until then — or if none is set — the
 * current browser origin is used.
 */
import { useSyncExternalStore } from "react";

let configured = "";
const listeners = new Set();

export function setSiteOrigin(url) {
  const next = (url || "").trim().replace(/\/+$/, "");
  if (next === configured) return;
  configured = next;
  listeners.forEach((l) => l());
}

export const siteOrigin = () => configured || window.location.origin;

const subscribe = (cb) => { listeners.add(cb); return () => listeners.delete(cb); };

/** Re-renders the caller when the configured live domain loads or changes. */
export function useSiteOrigin() {
  return useSyncExternalStore(subscribe, siteOrigin);
}
