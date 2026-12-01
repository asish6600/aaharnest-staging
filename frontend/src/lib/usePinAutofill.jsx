import { useEffect, useRef, useState } from "react";
import api from "@/lib/api";

/* Fill city / district / state from a 6-digit PIN (GET /api/pincode/:pin).
   Only fills fields that are empty or were filled by a previous lookup — never overwrites
   what the customer typed. Every field stays editable. */
export function usePinAutofill(addr, setAddr, enabled = true) {
  const [state, setState] = useState({ loading: false, filled: false, notFound: false });
  const last = useRef({ pin: "", vals: {} });
  const pin = addr?.pincode || "";

  useEffect(() => {
    if (!enabled || !/^[1-9]\d{5}$/.test(pin)) {
      // form cleared / PIN edited: forget the previous lookup so the same PIN fills again
      last.current = { pin: "", vals: {} };
      setState({ loading: false, filled: false, notFound: false });
      return undefined;
    }
    if (pin === last.current.pin) return undefined;
    let live = true;
    setState({ loading: true, filled: false, notFound: false });
    api.get(`/pincode/${pin}`).then(({ data }) => {
      if (!live) return;
      last.current.pin = pin;
      if (!data.found) { setState({ loading: false, filled: false, notFound: true }); return; }
      const prev = last.current.vals;
      setAddr((a) => {
        const next = { ...a };
        for (const k of ["city", "state", "district"]) {
          if (!(k in a) || !data[k]) continue;
          if (!a[k] || a[k] === prev[k]) next[k] = data[k];
        }
        return next;
      });
      last.current.vals = { city: data.city, state: data.state, district: data.district };
      setState({ loading: false, filled: true, notFound: false });
    }).catch(() => live && setState({ loading: false, filled: false, notFound: false }));
    return () => { live = false; };
  }, [pin, enabled]); // eslint-disable-line react-hooks/exhaustive-deps

  return state;
}

export function PinHint({ s, testid = "pin-autofill-hint" }) {
  if (s.loading) return <p className="mt-1 text-xs text-charcoal/55" data-testid={testid}>Looking up your PIN code…</p>;
  if (s.filled) return <p className="mt-1 text-xs text-forest" data-testid={testid}>City and state filled from your PIN code — edit if needed.</p>;
  if (s.notFound) return <p className="mt-1 text-xs text-charcoal/55" data-testid={testid}>We couldn't find this PIN — please enter city and state.</p>;
  return null;
}
