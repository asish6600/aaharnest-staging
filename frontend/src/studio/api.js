import axios from "axios";

// Empty = same-origin "/api" (recommended: CloudPanel proxies /api on each site to the backend).
const BACKEND_URL = (process.env.REACT_APP_BACKEND_URL || "").replace(/\/+$/, "");
export const API = `${BACKEND_URL}/api`;

// Synchronizer token for the studio session — kept in memory only (never storage).
let studioCsrf = "";
export function setStudioCsrf(t) {
  studioCsrf = t || "";
}

function cookieCsrf() {
  const m = document.cookie.match(/(?:^|; )an_csrf=([^;]+)/);
  return m ? decodeURIComponent(m[1]) : "";
}

let boot = null;
async function ensureCookieCsrf() {
  if (cookieCsrf()) return cookieCsrf();
  if (!boot) boot = axios.get(`${API}/csrf`, { withCredentials: true }).catch(() => {}).finally(() => { boot = null; });
  await boot;
  return cookieCsrf();
}

export const sapi = axios.create({ baseURL: API, withCredentials: true });

sapi.interceptors.request.use(async (config) => {
  const m = (config.method || "get").toLowerCase();
  if (["post", "put", "patch", "delete"].includes(m)) {
    // legacy /api/admin endpoints also check the storefront double-submit cookie
    config.headers["X-CSRF-Token"] = await ensureCookieCsrf();
    if (studioCsrf) config.headers["X-Studio-CSRF"] = studioCsrf;
  }
  return config;
});

sapi.interceptors.response.use(
  (r) => r,
  (err) => {
    const s = err?.response?.status;
    const url = err?.config?.url || "";
    if (s === 401 && !url.includes("/studio/auth/")) {
      window.dispatchEvent(new CustomEvent("studio:unauthorized"));
    }
    return Promise.reject(err);
  },
);

export function apiError(e, fallback = "Something went wrong.") {
  const d = e?.response?.data?.detail;
  if (typeof d === "string") return d;
  if (Array.isArray(d) && d[0]?.msg) return d.map((x) => `${(x.loc || []).slice(-1)[0]}: ${x.msg}`).join("; ");
  if (!e?.response) return "Can't reach the server. Check your connection and try again.";
  return fallback;
}

export async function download(url, filename) {
  const r = await sapi.get(url, { responseType: "blob" });
  const href = URL.createObjectURL(r.data);
  const a = document.createElement("a");
  a.href = href;
  a.download = filename;
  a.click();
  setTimeout(() => URL.revokeObjectURL(href), 2000);
}
