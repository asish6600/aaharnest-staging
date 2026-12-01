import { useEffect, useRef, useState } from "react";
import { MapPin, Search } from "lucide-react";
import api from "@/lib/api";
import { STATES } from "@/lib/india";

let loader = null;
function loadMaps(key) {
  if (window.google?.maps?.importLibrary) return Promise.resolve();
  if (loader) return loader;
  loader = new Promise((resolve, reject) => {
    const s = document.createElement("script");
    s.src = `https://maps.googleapis.com/maps/api/js?key=${encodeURIComponent(key)}&v=weekly&loading=async&libraries=places&region=IN`;
    s.async = true;
    s.onload = () => resolve();
    s.onerror = reject;
    document.head.appendChild(s);
  });
  return loader;
}

const matchState = (name) => STATES.find((s) => s.replace(/ & /g, " and ").toLowerCase() === String(name || "").replace(/ & /g, " and ").toLowerCase()) || "";

/* Google Places search (India only). Renders nothing when no key is configured,
   so manual entry keeps working. Picking a suggestion fills only the fields
   Google returns; every field stays editable afterwards. */
export function AddressSearch({ onPick }) {
  const [key, setKey] = useState(null);
  const [q, setQ] = useState("");
  const [items, setItems] = useState([]);
  const token = useRef(null);
  const lib = useRef(null);
  useEffect(() => { api.get("/config/maps").then((r) => setKey(r.data.key || "")).catch(() => setKey("")); }, []);
  useEffect(() => {
    if (!key) return;
    loadMaps(key).then(async () => { lib.current = await window.google.maps.importLibrary("places"); token.current = new lib.current.AutocompleteSessionToken(); }).catch(() => setKey(""));
  }, [key]);
  useEffect(() => {
    if (!lib.current || q.trim().length < 3) { setItems([]); return; }
    const id = setTimeout(async () => {
      try {
        const { suggestions } = await lib.current.AutocompleteSuggestion.fetchAutocompleteSuggestions({ input: q, includedRegionCodes: ["in"], sessionToken: token.current });
        setItems(suggestions.filter((s) => s.placePrediction).slice(0, 5));
      } catch { setItems([]); }
    }, 300);
    return () => clearTimeout(id);
  }, [q]);
  if (!key) return null;
  const pick = async (s) => {
    const place = s.placePrediction.toPlace();
    await place.fetchFields({ fields: ["addressComponents", "location", "formattedAddress", "id"] });
    const get = (t) => place.addressComponents?.find((c) => c.types.includes(t))?.longText || "";
    const street = [get("premise"), get("route"), get("sublocality_level_2")].filter(Boolean).join(", ");
    const locality = get("sublocality_level_1") || get("sublocality");
    onPick({
      address: street || locality || place.formattedAddress?.split(",")[0] || "",
      locality, city: get("locality") || get("administrative_area_level_3"), district: get("administrative_area_level_2"),
      state: matchState(get("administrative_area_level_1")), pincode: get("postal_code"), country: "India",
      place_id: place.id, latitude: place.location?.lat(), longitude: place.location?.lng(),
    });
    setQ(s.placePrediction.text.toString()); setItems([]);
    token.current = new lib.current.AutocompleteSessionToken();
  };
  return (
    <div className="relative sm:col-span-2" data-testid="address-search">
      <div className="flex h-11 items-center gap-2 rounded-full border border-[#DDE8D5] bg-white px-4">
        <Search className="h-4 w-4 text-[#174B36]" />
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search your area on Google Maps" className="h-full flex-1 bg-transparent text-[15px] outline-none" data-testid="address-search-input" />
      </div>
      {items.length > 0 && (
        <ul className="absolute inset-x-0 top-12 z-20 overflow-hidden rounded-2xl border border-[#DDE8D5] bg-white shadow-[0_10px_30px_rgba(23,46,36,0.15)]" data-testid="address-suggestions">
          {items.map((s, i) => (
            <li key={i}><button type="button" onClick={() => pick(s)} className="flex w-full items-start gap-2 px-4 py-2.5 text-left text-[14px] hover:bg-[#DDE8D5]/50" data-testid={`address-suggestion-${i}`}>
              <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-[#174B36]" />{s.placePrediction.text.toString()}</button></li>
          ))}
          <li className="px-4 py-1.5 text-right text-[10px] text-[#65766B]">Powered by Google</li>
        </ul>
      )}
    </div>
  );
}
