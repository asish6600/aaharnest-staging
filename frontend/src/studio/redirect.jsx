import { useEffect } from "react";

// Where the Admin Studio lives. Production (aaharnest.com): https://admin.aaharnest.com ; preview: /studio
const onLiveDomain = /(^|\.)aaharnest\.com$/.test(window.location.hostname);
export const ADMIN_STUDIO_URL = process.env.REACT_APP_ADMIN_URL || (onLiveDomain ? "https://admin.aaharnest.com" : "/studio");

/* Legacy /:lang/admin URL — the old in-storefront admin page is retired. Authorised
   staff are sent to the Admin Studio, which performs its own sign-in + MFA. */
export function StudioRedirect() {
  useEffect(() => { window.location.replace(ADMIN_STUDIO_URL); }, []);
  return null;
}
