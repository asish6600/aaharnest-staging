import { ArrowRight } from "lucide-react";
import { LangLink } from "@/components/LangLink";
import { useSEO } from "@/components/common";

/* Short illustrated story about Odisha's everyday food staples. Copy is kept to
   widely known, general food-culture facts — no product or sourcing claims. */
const CHAPTERS = [
  {
    id: "mandia", kicker: "Chapter 1", title: "Mandia — the hill grain",
    img: "/images/m/cc_millets-400.webp", alt: "A wooden bowl of mixed millets",
    body: "In Odia, ragi is called mandia. Along with other small millets, it has long been grown and eaten in the hilly districts of southern and western Odisha, where it is cooked as a porridge (mandia jau) or a drink, and ground into flour.",
    link: ["/categories/organic-millets-grains", "Shop millets & grains"],
  },
  {
    id: "chaula", kicker: "Chapter 2", title: "Chaula — rice at the centre of the plate",
    img: "/images/m/hero-960.webp", alt: "Bowls of rice, dals, spices and seeds",
    body: "Rice (chaula) is the heart of an Odia meal. Leftover cooked rice soaked overnight in water becomes pakhala — so loved that the state marks Pakhala Dibasa every year on 20 March.",
    link: ["/shop?q=rice", "Shop rice"],
  },
  {
    id: "dali", kicker: "Chapter 3", title: "Dali, besara and the everyday kitchen",
    img: "/images/m/heritage-960.webp", alt: "Bell-metal plate with ragi, rice, turmeric and dals",
    body: "Home cooking leans on dals (dali), whole spices and mustard. Besara — a mustard paste — and the five-spice tempering pancha phutana give many Odia dishes their distinct flavour.",
    link: ["/categories/organic-pulses-dals", "Shop pulses & dals"],
  },
  {
    id: "sorisa", kicker: "Chapter 4", title: "Sorisa — mustard in the pan",
    img: "/images/m/cc_oils-400.webp", alt: "A bottle of mustard oil beside mustard seeds",
    body: "Mustard (sorisa) appears twice in the Odia kitchen: as seeds for tempering and paste, and as the pungent mustard oil many households still cook with.",
    link: ["/categories/cold-pressed-oils", "Shop cold-pressed oils"],
  },
  {
    id: "konark", kicker: "Chapter 5", title: "Food as part of culture",
    img: "/images/m/b_konark-1080.webp", alt: "Konark Sun Temple chariot wheel at golden hour",
    body: "From temple kitchens in Puri to village festivals, food in Odisha is tied to ritual, season and community. The great stone wheel of Konark's Sun Temple, a UNESCO World Heritage Site, is a fitting symbol of that unbroken cycle.",
    link: ["/categories", "Explore all categories"],
  },
];

export default function Heritage() {
  useSEO({ title: "A Taste of Odisha · AaharNest", description: "A short illustrated story of Odisha's everyday food staples — mandia, rice, dals, mustard and more." });
  return (
    <div className="bg-[#F8F4EA] pb-10 text-[#172E24]" data-testid="heritage-page">
      <header className="relative overflow-hidden bg-[#073B29] px-5 pb-10 pt-8 text-white md:px-10 md:py-16">
        <img src="/images/m/b_konark-1080.webp" alt="" className="absolute inset-0 h-full w-full object-cover opacity-45" />
        <div className="absolute inset-0 bg-gradient-to-r from-[#073B29] via-[#073B29]/80 to-transparent" />
        <div className="relative mx-auto max-w-3xl">
          <p className="text-[11px] font-700 uppercase tracking-[0.2em] text-[#E8B547]">Odisha heritage</p>
          <h1 className="mt-2 font-serif text-[34px] leading-tight md:text-5xl" data-testid="heritage-title">A Taste of Odisha</h1>
          <span aria-hidden className="mt-3 block h-[2px] w-12 rounded-full bg-[#E8B547]" />
          <p className="mt-3 max-w-md text-[14.5px] leading-relaxed text-white/85">Five short chapters on the simple staples that shape the Odia kitchen.</p>
        </div>
      </header>
      <div className="mx-auto max-w-3xl px-4 md:px-6">
        {CHAPTERS.map((c, i) => (
          <article key={c.id} className={`mt-8 flex flex-col gap-4 md:flex-row md:items-center ${i % 2 ? "md:flex-row-reverse" : ""}`} data-testid={`heritage-chapter-${c.id}`}>
            <img src={c.img} alt={c.alt} loading="lazy" className="aspect-[16/10] w-full rounded-[24px] object-cover shadow-[0_10px_28px_rgba(23,46,36,0.12)] md:w-1/2" />
            <div className="md:w-1/2">
              <p className="text-[11px] font-700 uppercase tracking-[0.16em] text-[#B7861F]">{c.kicker}</p>
              <h2 className="mt-1 font-serif text-[24px] leading-tight text-[#174B36]">{c.title}</h2>
              <p className="mt-2 text-[14.5px] leading-relaxed text-[#172E24]/80">{c.body}</p>
              <LangLink to={c.link[0]} data-testid={`heritage-link-${c.id}`} className="mt-3 inline-flex items-center gap-1.5 text-[14px] font-700 text-[#174B36]">{c.link[1]}<ArrowRight className="h-4 w-4" /></LangLink>
            </div>
          </article>
        ))}
      </div>
    </div>
  );
}
