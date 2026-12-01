/* Every link from the desktop footer, regrouped for the mobile menu.
   Routes are identical to Footer.jsx — nothing is added or removed. */
export const INFO_GROUPS = [
  {
    id: "about", title: "About AaharNest",
    links: [["nav.why", "/why-aaharnest"], ["nav.farmers", "/farmers"], ["common.madeInIndia", "/made-in-india"], ["nav.about", "/about"], ["common.explore", "/community"]],
  },
  {
    id: "support", title: "Customer Support",
    links: [["nav.support", "/support"], ["footer.faq", "/faq"], ["util.trackOrder", "/account/orders"], ["footer.shippingPolicy", "/shipping"], ["footer.returns", "/returns"], ["footer.cancellation", "/cancellation"]],
  },
  {
    id: "legal", title: "Legal Information",
    links: [["footer.privacy", "/privacy"], ["footer.terms", "/terms"], ["footer.disclaimer", "/disclaimer"], ["footer.grievance", "/grievance"]],
  },
  {
    id: "explore", title: "Explore",
    links: [["nav.shop", "/shop"], ["nav.categories", "/categories"], ["nav.deals", "/daily-deals"], ["nav.favourites", "/top-picks"], ["nav.fresh", "/fresh-arrivals"], ["nav.combos", "/combo-packs"], ["nav.recipes", "/recipes"], ["nav.journal", "/articles"]],
  },
];

/* Category imagery for the mobile homepage — dry staples only, never fresh produce. */
export const CAT_ART = {
  "organic-millets-grains": "/images/m/cat_millets-320.webp",
  "organic-pulses-dals": "/images/m/cat_dals-320.webp",
  "organic-spices": "/images/m/cat_spices-320.webp",
  "cold-pressed-oils": "/images/m/cat_oils-320.webp",
  "organic-flours": "/images/m/cat_flours-320.webp",
};
