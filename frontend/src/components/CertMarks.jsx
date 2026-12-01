/* FSSAI / ISO trust marks. Values (licence numbers, official logos) are managed by the
   Compliance Manager in Admin Studio → Trust Marks and served by /api/content/trust-marks.
   Until an official logo is uploaded, an in-house placeholder mark is drawn. */
import { useEffect, useState } from "react";
import { ShieldCheck } from "lucide-react";
import api from "@/lib/api";

const BACKEND = process.env.REACT_APP_BACKEND_URL || "";
const src = (u) => (u && u.startsWith("/api") ? `${BACKEND}${u}` : u);

export const DEFAULT_MARKS = [
  { key: "fssai", title: "FSSAI Licensed", subtitle: "Food Safety and Standards Authority of India", number: "", logo_url: "" },
  { key: "iso22000", title: "ISO 22000", subtitle: "Food Safety Management System", number: "", logo_url: "" },
  { key: "iso9001", title: "ISO 9001", subtitle: "Quality Management System (QMS)", number: "", logo_url: "" },
];
const FSSAI_PLACEHOLDER = "10026XXXXXXXXX";

let cache = null;
let inflight = null;
export function useTrustMarks() {
  // Nothing renders until the server says which marks are verified — demo values must never flash as genuine.
  const [marks, setMarks] = useState(cache || []);
  useEffect(() => {
    if (cache) return;
    inflight = inflight || api.get("/content/trust-marks").then(({ data }) => { cache = data.marks; return cache; }).catch(() => []);
    let alive = true;
    inflight.then((m) => alive && setMarks(m));
    return () => { alive = false; };
  }, []);
  return marks;
}

function PlaceholderSvg({ k }) {
  if (k === "fssai") {
    return (
      <svg viewBox="0 0 64 64" className="h-full w-full" role="img" aria-label="FSSAI mark">
        <circle cx="32" cy="32" r="31" fill="#fff" />
        <circle cx="32" cy="32" r="27" fill="none" stroke="#1f6f3a" strokeWidth="1.5" />
        <path d="M20 40c6-14 18-18 26-18-4 4-6 10-6 16-6-4-13-2-20 2z" fill="#3a9a46" />
        <path d="M24 42c5-6 12-9 18-8" fill="none" stroke="#f2a33a" strokeWidth="2.2" strokeLinecap="round" />
        <text x="32" y="53" textAnchor="middle" fontFamily="Arial, sans-serif" fontWeight="700" fontSize="10" fill="#1f6f3a">fssai</text>
      </svg>
    );
  }
  const code = k === "iso22000" ? "22000" : "9001";
  const accent = k === "iso22000" ? "#1f6f3a" : "#1c4f8c";
  return (
    <svg viewBox="0 0 64 64" className="h-full w-full" role="img" aria-label={`ISO ${code} mark`}>
      <circle cx="32" cy="32" r="31" fill="#fff" />
      <circle cx="32" cy="32" r="26.5" fill="none" stroke={accent} strokeWidth="2" />
      <circle cx="32" cy="32" r="22" fill="none" stroke={accent} strokeWidth="0.8" strokeDasharray="2 2" />
      <text x="32" y="30" textAnchor="middle" fontFamily="Arial, sans-serif" fontWeight="800" fontSize="13" fill={accent}>ISO</text>
      <text x="32" y="43" textAnchor="middle" fontFamily="Arial, sans-serif" fontWeight="700" fontSize={code.length > 4 ? 10 : 11} fill="#222">{code}</text>
    </svg>
  );
}

export function MarkLogo({ m, className = "h-12 w-12" }) {
  return (
    <span className={`flex shrink-0 items-center justify-center overflow-hidden rounded-full bg-white ring-1 ring-black/5 ${className}`}>
      {m.logo_url ? <img src={src(m.logo_url)} alt={`${m.title} logo`} className="h-full w-full object-contain p-1" /> : <PlaceholderSvg k={m.key} />}
    </span>
  );
}

const numberLine = (m) => (m.placeholder ? "Sample · not verified" : m.key === "fssai" ? `Lic. No. ${m.number || FSSAI_PLACEHOLDER}` : m.number ? `Cert. No. ${m.number}` : m.subtitle);

/* Footer row */
export function CertificationStrip() {
  const marks = useTrustMarks();
  if (!marks.length) return null;
  return (
    <ul className="grid gap-3 sm:grid-cols-3" data-testid="footer-certifications">
      {marks.map((m) => (
        <li key={m.key} data-testid={`footer-${m.key === "fssai" ? "fssai" : m.key.replace("iso", "iso-")}`}
          className="group flex items-center gap-3.5 rounded-2xl border border-cream/10 bg-white/[0.04] p-3 transition-colors duration-300 hover:border-cream/25 hover:bg-white/[0.07]">
          <MarkLogo m={m} className="h-12 w-12 transition-transform duration-300 group-hover:scale-105" />
          <div className="min-w-0 leading-tight">
            <p className="text-[11px] font-700 uppercase tracking-[0.18em] text-amber">{m.title}</p>
            <p className="mt-1 truncate text-[13px] text-cream/80" data-testid={m.key === "fssai" ? "footer-fssai-licence" : undefined}>
              {m.placeholder ? <span data-testid={`footer-${m.key}-sample`}>Sample · not verified</span> : m.key === "fssai" ? <>Lic. No. <span className="font-mono tracking-wide">{m.number}</span></> : m.subtitle}
            </p>
          </div>
        </li>
      ))}
    </ul>
  );
}

/* Product page — compact badges near the price */
export function ProductTrustBadges() {
  const marks = useTrustMarks();
  if (!marks.length) return null;
  const allSample = marks.every((m) => m.placeholder);
  return (
    <div className="mt-4 rounded-2xl border border-forest/10 bg-gradient-to-r from-forest/[0.04] to-transparent p-3" data-testid="pdp-trust-badges">
      <p className="mb-2 flex items-center gap-1.5 text-[11px] font-700 uppercase tracking-[0.16em] text-forest/70" data-testid="pdp-trust-heading"><ShieldCheck className="h-3.5 w-3.5" />{allSample ? "Sample badges · preview only" : "Certified safe & quality assured"}</p>
      <div className="flex flex-wrap gap-2">
        {marks.map((m) => (
          <div key={m.key} className="flex items-center gap-2 rounded-full border border-forest/10 bg-white py-1 pl-1 pr-3 shadow-sm" title={`${m.title} — ${m.subtitle}`} data-testid={`pdp-trust-${m.key}`}>
            <MarkLogo m={m} className="h-8 w-8" />
            <div className="leading-tight">
              <p className="text-[11.5px] font-700 text-forest">{m.key === "fssai" ? "FSSAI" : m.title}</p>
              <p className="text-[10.5px] text-charcoal/55">{m.placeholder ? "Sample · not verified" : m.key === "fssai" ? numberLine(m).replace("Lic. No. ", "Lic. ") : m.number ? `No. ${m.number}` : m.key === "iso22000" ? "Food Safety" : "Quality Mgmt."}</p>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
