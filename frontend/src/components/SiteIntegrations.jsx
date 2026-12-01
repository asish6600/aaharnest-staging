/* Runtime Google tags: GA4, Tag Manager, AdSense and site-verification meta tags.
   Nothing is baked into the build — the IDs are saved in Admin Studio, stored in Mongo and
   fetched here at runtime, so the same bundle works on any host. Everything degrades
   silently: with no IDs configured, no script loads and no error surfaces. */
import { createContext, useContext, useEffect, useState } from "react";
import { useLocation } from "react-router-dom";
import api from "@/lib/api";
import { setSiteOrigin } from "@/lib/siteOrigin";

const GA_SRC = "https://www.googletagmanager.com/gtag/js";
const GTM_SRC = "https://www.googletagmanager.com/gtm.js";
const ADS_SRC = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js";

const validGA = (v) => /^G-[A-Z0-9]{4,20}$/i.test(v || "");
const validAds = (v) => /^ca-pub-\d{10,20}$/i.test(v || "");
const validGTM = (v) => /^GTM-[A-Z0-9]{4,12}$/i.test(v || "");

const SiteIntegrationsContext = createContext({ settings: null, adsenseId: null });
export const useSiteIntegrations = () => useContext(SiteIntegrationsContext);

function removeById(id) {
  const el = document.getElementById(id);
  if (el) el.remove();
}

function loadScript(id, src, attrs = {}) {
  if (document.getElementById(id)) return;
  const s = document.createElement("script");
  s.id = id;
  s.src = src;
  s.async = true;
  Object.entries(attrs).forEach(([k, v]) => s.setAttribute(k, v));
  document.head.appendChild(s);
}

function upsertMeta(id, name, content) {
  removeById(id);
  if (!content) return;
  const m = document.createElement("meta");
  m.id = id;
  m.name = name;
  m.content = content;
  document.head.appendChild(m);
}

function installGA(measurementId) {
  if (!validGA(measurementId)) return;
  window.dataLayer = window.dataLayer || [];
  if (typeof window.gtag !== "function") {
    window.gtag = function gtag() { window.dataLayer.push(arguments); };
  }
  window.gtag("js", new Date());
  // SPA: we send our own page_view on every route change, so the automatic one is off.
  window.gtag("config", measurementId, { send_page_view: false });
  loadScript("runtime-ga4", `${GA_SRC}?id=${encodeURIComponent(measurementId)}`);
}

// Google Ads purchase conversion (direct gtag mode only; with GTM, fire it from the GTM container).
function installAds(id, label) {
  if (!/^AW-\d{6,15}$/.test(id || "") || !label) return;
  window.dataLayer = window.dataLayer || [];
  if (typeof window.gtag !== "function") {
    window.gtag = function gtag() { window.dataLayer.push(arguments); };
    window.gtag("js", new Date());
    loadScript("runtime-gads", `${GA_SRC}?id=${encodeURIComponent(id)}`);
  }
  window.gtag("config", id);
  window.__an_ads = `${id}/${label}`;
}

function installGTM(containerId) {
  if (!validGTM(containerId)) return;
  window.dataLayer = window.dataLayer || [];
  window.dataLayer.push({ "gtm.start": Date.now(), event: "gtm.js" });
  loadScript("runtime-gtm", `${GTM_SRC}?id=${encodeURIComponent(containerId)}`);
}

function installAdSense(publisherId) {
  if (!validAds(publisherId)) return;
  loadScript("runtime-adsense", `${ADS_SRC}?client=${encodeURIComponent(publisherId)}`, {
    crossorigin: "anonymous",
  });
}

const CONSENT_KEY = "an_consent_v1";
const readConsent = () => { try { return localStorage.getItem(CONSENT_KEY); } catch { return null; } };
const NO_ADS = /\/(cart|checkout|payment|account|auth|order)/;

export function SiteIntegrations({ children }) {
  const [settings, setSettings] = useState(null);
  const [consent, setConsent] = useState(readConsent);  // "granted" | "denied" | null (not asked yet)
  const location = useLocation();

  useEffect(() => {
    let alive = true;
    api.get("/site-integrations")
      .then(({ data }) => {
        if (!alive || !data) return;
        setSettings(data);
        setSiteOrigin(data.site_url);
        upsertMeta("runtime-google-verification", "google-site-verification", data.search_console_verification);
        upsertMeta("runtime-bing-verification", "msvalidate.01", data.bing_verification);
      })
      .catch(() => { /* analytics and ads are optional — never break the page */ });
    return () => { alive = false; };
  }, []);

  // Google tags load ONLY after the visitor accepts analytics cookies. When a GTM container is set,
  // GTM owns GA4 (page views + ecommerce via dataLayer) and gtag is NOT loaded directly — so page
  // views and purchases are never double-counted. AdSense loads only once the owner has marked the
  // site approved in Admin Studio, and never on cart / checkout / payment / account pages.
  const gtm = validGTM(settings?.gtm_container_id);
  const ga = !gtm && validGA(settings?.ga4_measurement_id);
  useEffect(() => {
    if (!settings || consent !== "granted") return;
    window.__an_tagmode = gtm ? "gtm" : ga ? "ga" : "";
    if (gtm) installGTM(settings.gtm_container_id); else if (ga) installGA(settings.ga4_measurement_id);
    if (!gtm) installAds(settings.ads_conversion_id, settings.ads_conversion_label);
    if (settings.adsense_approved && !NO_ADS.test(location.pathname)) installAdSense(settings.adsense_publisher_id);
  }, [settings, consent, gtm, ga, location.pathname]);

  // One page_view per route change + our own first-party counter for Admin Studio.
  const pagePath = location.pathname + location.search;
  useEffect(() => {
    if (consent !== "granted") return;
    if (gtm) { (window.dataLayer = window.dataLayer || []).push({ event: "virtual_page_view", page_path: pagePath, page_title: document.title }); return; }
    const gaId = settings?.ga4_measurement_id;
    if (ga && validGA(gaId) && typeof window.gtag === "function") {
      window.gtag("event", "page_view", {
        page_path: pagePath,
        page_location: window.location.href,
        page_title: document.title,
      });
    }
  }, [settings, pagePath, consent, gtm, ga]);

  useEffect(() => {
    const lang = (location.pathname.split("/")[1] || "").slice(0, 5);
    api.post("/track/pageview", {
      path: location.pathname,
      referrer: document.referrer || null,
      lang: lang || null,
    }).catch(() => { /* a missed count must never surface to the visitor */ });
  }, [location.pathname]);

  return (
    <SiteIntegrationsContext.Provider
      value={{ settings, adsenseId: validAds(settings?.adsense_publisher_id) ? settings.adsense_publisher_id : null }}>
      {children}
      {settings && consent === null && (gtm || ga || validAds(settings.adsense_publisher_id)) && (
        <div className="fixed inset-x-3 bottom-20 z-[60] mx-auto max-w-xl rounded-2xl border border-[#E5E1D4] bg-[#FFFDF7] p-4 text-[13px] text-[#172E24] shadow-[0_12px_40px_rgba(7,59,41,0.25)] md:bottom-6" data-testid="consent-banner" role="dialog" aria-label="Cookie consent">
          <p>We use Google Analytics cookies to understand which products and pages help shoppers. No payment details, passwords or OTPs are ever shared. Allow analytics cookies?</p>
          <div className="mt-3 flex gap-2">
            <button onClick={() => { try { localStorage.setItem(CONSENT_KEY, "granted"); } catch { /* */ } setConsent("granted"); }} data-testid="consent-accept" className="rounded-full bg-[#174B36] px-4 py-2 text-[13px] font-700 text-white">Allow</button>
            <button onClick={() => { try { localStorage.setItem(CONSENT_KEY, "denied"); } catch { /* */ } setConsent("denied"); }} data-testid="consent-decline" className="rounded-full border border-[#174B36]/30 px-4 py-2 text-[13px] font-700 text-[#174B36]">Decline</button>
          </div>
        </div>
      )}
    </SiteIntegrationsContext.Provider>
  );
}

/* Ad slot that renders nothing at all until a publisher ID is configured. */
export function AdSlot({ slot, className = "" }) {
  const { adsenseId: id, settings } = useSiteIntegrations();
  const adsenseId = settings?.adsense_approved && readConsent() === "granted" && !NO_ADS.test(window.location.pathname) ? id : null;
  useEffect(() => {
    if (!adsenseId || !slot) return;
    try {
      (window.adsbygoogle = window.adsbygoogle || []).push({});
    } catch { /* adsbygoogle not ready — the script retries on its own */ }
  }, [adsenseId, slot]);
  if (!adsenseId || !slot) return null;
  return (
    <div className={`overflow-hidden rounded-2xl ${className}`} data-testid={`ad-slot-${slot}`}>
      <ins className="adsbygoogle" style={{ display: "block" }} data-ad-client={adsenseId}
        data-ad-slot={slot} data-ad-format="auto" data-full-width-responsive="true" />
    </div>
  );
}
