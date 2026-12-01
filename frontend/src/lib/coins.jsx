import { useEffect, useState } from "react";
import { Coins } from "lucide-react";
import api from "@/lib/api";

let cache = null;
let inflight = null;

/* Public programme rules (server is still the authority for real credits). */
export function useCoinsConfig() {
  const [cfg, setCfg] = useState(cache);
  useEffect(() => {
    if (cache) return;
    inflight = inflight || api.get("/coins/config").then((r) => (cache = r.data)).catch(() => (cache = { enabled: false }));
    inflight.then(setCfg);
  }, []);
  return cfg;
}

export const coinsFor = (amount, cfg) => (cfg?.enabled ? Math.floor((amount * cfg.earn_pct) / 100 / cfg.coin_value + 1e-9) : 0);

export function CoinsBadge({ price, className = "", testid }) {
  const cfg = useCoinsConfig();
  const n = coinsFor(price, cfg);
  if (!n) return null;
  return (
    <span className={`inline-flex items-center gap-1 text-[11.5px] font-600 text-[#8A6212] ${className}`} data-testid={testid}>
      <Coins className="h-3.5 w-3.5 text-[#E8B547]" />Earn {n} AaharNest Coins
    </span>
  );
}
