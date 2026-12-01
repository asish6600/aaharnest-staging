import { useEffect, useState } from "react";

/* Mobile = below Tailwind's `md` breakpoint (768px). Read synchronously on first
   render so the correct layout paints immediately — no desktop flash on phones. */
const QUERY = "(max-width: 767.98px)";

export function useIsMobile() {
  const get = () => (typeof window !== "undefined" && window.matchMedia ? window.matchMedia(QUERY).matches : false);
  const [m, setM] = useState(get);
  useEffect(() => {
    const mq = window.matchMedia(QUERY);
    const on = () => setM(mq.matches);
    on();
    mq.addEventListener ? mq.addEventListener("change", on) : mq.addListener(on);
    return () => (mq.removeEventListener ? mq.removeEventListener("change", on) : mq.removeListener(on));
  }, []);
  return m;
}
