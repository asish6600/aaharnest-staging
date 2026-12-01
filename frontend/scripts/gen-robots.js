/* Writes public/robots.txt at build/start time from REACT_APP_BACKEND_URL (the production URL in a
   deploy). robots.txt must live at the domain ROOT, which is served by the frontend, not /api. */
const fs = require("fs");
const path = require("path");
try { require("dotenv").config({ path: path.join(__dirname, "..", ".env") }); } catch (e) { /* optional */ }
const base = (process.env.REACT_APP_SITE_URL || process.env.REACT_APP_BACKEND_URL || "").replace(/\/+$/, "");
const lines = ["User-agent: *", "Allow: /", "Disallow: /studio", "Disallow: /*/admin", "Disallow: /*/account", "Disallow: /*/checkout", "Disallow: /*/cart",
  "Disallow: /api/", "Allow: /api/sitemap.xml", "Allow: /api/merchant/feed.xml", "Allow: /api/files/"];
if (base) lines.push(`Sitemap: ${base}/api/sitemap.xml`);
fs.writeFileSync(path.join(__dirname, "..", "public", "robots.txt"), lines.join("\n") + "\n");
console.log("robots.txt written", base ? `(sitemap ${base}/api/sitemap.xml)` : "(no REACT_APP_BACKEND_URL — sitemap line omitted)");
