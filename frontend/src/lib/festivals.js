/**
 * Odia + national festival calendar — date-driven, no admin action needed.
 *
 * Dates for lunar/solar festivals shift every year, so each festival carries an
 * explicit per-year window. Solar-calendar festivals (Raja, Makar Sankranti,
 * Republic/Independence Day, Christmas, New Year) repeat on fixed dates and use
 * `fixed` instead. A festival with no window for the current year simply never
 * activates — nothing is guessed.
 *
 * Everything here is static data, so the festive layer renders identically with
 * no backend (the paused-preview CDN build).
 */

import { useFestivalCampaign } from "@/components/festival/FestivalBanner";

const IMG = {
  diya: "https://images.unsplash.com/photo-1702247413045-aa486c6b0164?crop=entropy&cs=srgb&fm=jpg&w=1600&q=80",
  temple: "https://images.unsplash.com/photo-1572542090858-2b8968a0f4de?crop=entropy&cs=srgb&fm=jpg&w=1600&q=80",
  marigold: "https://images.unsplash.com/photo-1636036504904-ccb42dace056?crop=entropy&cs=srgb&fm=jpg&w=1600&q=80",
  harvest: "/images/festival-harvest.jpg",
  republic: "/images/festival-republic.jpg",
  diwaliLocal: "/images/festival-diwali.jpg",
};

/**
 * Festive copy + mood per festival. No dates live here: WHEN a festival is shown (and the
 * "coming up" teaser) is decided by Admin Studio campaigns.
 *
 * tint  — gradient scrim classes laid over the festive image so headline text
 *         keeps its AA contrast on every slide.
 * accentHex — used for the ambient page glow, kept inside the brand palette.
 */
export const FESTIVALS = [
  {
    key: "makar-sankranti",
    name: "Makar Sankranti & Pongal",
    greeting: "Happy Makar Sankranti & Pongal — a harvest of health and happiness",
    greetingOr: "ମକର ସଂକ୍ରାନ୍ତି ଓ ପୋଙ୍ଗଲର ଶୁଭେଚ୍ଛା",
    blurb: "The first harvest of the year. New rice, jaggery and sesame — the sweetest start to a season.",
    emoji: "🌾",
    image: IMG.harvest,
    tint: "from-amber-950/85 via-amber-900/45 to-transparent",
    accentHex: "#D99A22",
    motif: "sun",
    picks: "New-harvest rice, organic jaggery, sesame and millets",
  },
  {
    key: "republic-day",
    name: "Republic Day",
    greeting: "Celebrating India — Vocal for Local",
    greetingOr: "ଗଣତନ୍ତ୍ର ଦିବସର ଶୁଭେଚ୍ଛା",
    blurb: "Food grown by Indian farmers, packed in India, delivered to Indian homes across the world.",
    emoji: "🇮🇳",
    image: IMG.republic,
    tint: "from-charcoal/90 via-charcoal/55 to-transparent",
    accentHex: "#FF9933",
    motif: "tricolour",
    picks: "Made-in-India pantry staples",
  },
  {
    key: "pana-sankranti",
    name: "Pana Sankranti — Odia New Year",
    greeting: "Subha Pana Sankranti — a cool, abundant Odia new year to you",
    greetingOr: "ଶୁଭ ପଣା ସଂକ୍ରାନ୍ତି — ନୂତନ ବର୍ଷର ଶୁଭେଚ୍ଛା",
    blurb: "Odisha's new year, cooled with bela pana. Summer begins with sweetness and shade.",
    emoji: "🏺",
    image: IMG.marigold,
    tint: "from-emerald-950/85 via-amber-950/45 to-transparent",
    accentHex: "#8FAF82",
    motif: "pot",
    picks: "Jaggery, cooling spices and summer sherbet staples",
  },
  {
    key: "raja",
    name: "Raja Parba",
    greeting: "Happy Raja — celebrating mother earth, rest and good food",
    greetingOr: "ରଜ ପର୍ବର ଶୁଭେଚ୍ଛା",
    blurb: "Three days when Odisha lets the earth rest — swings, paan and a kitchen full of pitha.",
    emoji: "🌿",
    image: IMG.marigold,
    tint: "from-rose-950/85 via-emerald-950/45 to-transparent",
    accentHex: "#C85A32",
    motif: "swing",
    picks: "Poda pitha flours, organic jaggery and coconut",
  },
  {
    key: "rath-yatra",
    name: "Rath Yatra",
    greeting: "Jai Jagannath — wishing you a blessed Rath Yatra",
    greetingOr: "ଜୟ ଜଗନ୍ନାଥ — ରଥଯାତ୍ରାର ଶୁଭେଚ୍ଛା",
    blurb: "Puri's grand chariot festival. Mahaprasad begins with honest grain, clean spice and good oil.",
    emoji: "🛕",
    image: IMG.temple,
    tint: "from-amber-950/85 via-red-950/50 to-transparent",
    accentHex: "#D99A22",
    motif: "wheel",
    picks: "Aromatic rice, stone-milled flours and khaja ingredients",
  },
  {
    key: "nuakhai",
    name: "Nuakhai Juhar",
    greeting: "Nuakhai Juhar — the first grain of the harvest, shared with you",
    greetingOr: "ନୂଆଖାଇ ଜୁହାର",
    blurb: "Western Odisha greets the first rice of the season. Nothing tastes more like home.",
    emoji: "🌾",
    image: IMG.harvest,
    tint: "from-emerald-950/85 via-amber-950/45 to-transparent",
    accentHex: "#8FAF82",
    motif: "paddy",
    picks: "New-harvest fragrant rice, pitha millets and jaggery",
  },
  {
    key: "independence-day",
    name: "Independence Day",
    greeting: "Happy Independence Day — Made in India, grown by Indian farmers",
    greetingOr: "ସ୍ୱାଧୀନତା ଦିବସର ଶୁଭେଚ୍ଛା",
    blurb: "A salute to the farmers who feed the country.",
    emoji: "🇮🇳",
    image: IMG.republic,
    tint: "from-charcoal/90 via-charcoal/55 to-transparent",
    accentHex: "#138808",
    motif: "tricolour",
    picks: "Farmer-direct staples from across India",
  },
  {
    key: "holi",
    name: "Holi",
    greeting: "Happy Holi — a splash of colour and wholesome joy",
    greetingOr: "ହୋଲିର ଶୁଭେଚ୍ଛା",
    blurb: "The festival of colours. Jaggery, spices and festive pantry staples for the whole family.",
    emoji: "🎨",
    image: "/images/festivals/holi-1080.webp",
    tint: "from-fuchsia-950/85 via-purple-950/45 to-transparent",
    accentHex: "#A855F7",
    motif: "colour",
    picks: "Jaggery, spices and festive pantry staples",
  },
  {
    key: "durga-puja",
    name: "Durga Puja",
    greeting: "Shubho Durga Puja & Subha Bijaya — celebrate tradition, choose health",
    greetingOr: "ଶୁଭ ଦୁର୍ଗା ପୂଜା ଓ ଶୁଭ ବିଜୟା",
    blurb: "Pandal evenings and bhog kitchens. We stock the grain and spice that make them.",
    emoji: "🌺",
    image: IMG.marigold,
    tint: "from-red-950/85 via-amber-950/45 to-transparent",
    accentHex: "#C85A32",
    motif: "flower",
    picks: "Fragrant spices, aromatic rice and stone-milled flours",
  },
  {
    key: "diwali",
    name: "Diwali & Kali Puja",
    greeting: "Subha Deepavali — wishing you a bright, abundant Diwali",
    greetingOr: "ଶୁଭ ଦୀପାବଳି",
    blurb: "Lamps, sweets and a clean pantry. Cold-pressed oil and real jaggery make all the difference.",
    emoji: "🪔",
    image: IMG.diya,
    tint: "from-amber-950/85 via-yellow-950/50 to-transparent",
    accentHex: "#E6B800",
    motif: "diya",
    picks: "Cold-pressed mustard oil, jaggery and dry fruits",
  },
  {
    key: "christmas",
    name: "Christmas",
    greeting: "Merry Christmas — warmth, wholesome food and good company",
    greetingOr: "ବଡ଼ଦିନର ଶୁଭେଚ୍ଛା",
    blurb: "Baking season. Real jaggery, nuts and spice instead of the artificial stuff.",
    emoji: "🎄",
    image: IMG.diya,
    tint: "from-emerald-950/88 via-red-950/45 to-transparent",
    accentHex: "#138808",
    motif: "star",
    picks: "Dry fruits, jaggery and baking spices",
  },
  {
    key: "new-year",
    name: "New Year",
    greeting: "Happy New Year — to a healthier, happier you",
    greetingOr: "ନୂତନ ବର୍ଷର ଶୁଭେଚ୍ଛା",
    blurb: "A fresh start deserves a cleaner shelf.",
    emoji: "✨",
    image: IMG.diya,
    tint: "from-indigo-950/88 via-charcoal/55 to-transparent",
    accentHex: "#D99A22",
    motif: "star",
    picks: "Millets, superfoods and wholegrain swaps",
  },
];

/** Off-festival fallback — the brand's own seasonal mood, never a blank slot. */
export const DEFAULT_SEASON = {
  key: "everyday",
  name: "Grown in Odisha",
  greeting: "Wholesome food for a healthier you",
  greetingOr: "ସୁସ୍ଥ ଜୀବନ ପାଇଁ ଭଲ ଖାଦ୍ୟ",
  blurb: "Farm-direct millets, spices, flours and cold-pressed oils from the highlands of Odisha.",
  emoji: "🌿",
  image: null,
  tint: "from-forest/90 via-forest/55 to-transparent",
  accentHex: "#174A35",
  motif: "leaf",
  picks: "Everyday organic staples",
  festive: false,
};

/**
 * The festive theme to dress the app with right now. ACTIVATION is owned by Admin Studio:
 * the site is festive only while a festival campaign is live (status active, inside its
 * Asia/Kolkata start/end window, highest priority wins) — never by the dates in this file.
 * Always returns a usable object; `festive` tells you whether it is a festival or the
 * everyday brand mood.
 */
export function useFestivalTheme() {
  const { data: c } = useFestivalCampaign();
  const f = c && FESTIVALS.find((x) => x.key === c.festival);
  return f ? { ...f, festive: true } : DEFAULT_SEASON;
}
