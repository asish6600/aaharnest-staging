import Foundation

struct ProductFilter {
    var query: String = ""
    var categorySlug: String? = nil
    var dietaryTags: Set<String> = []
    var minPrice: Int = 0
    var maxPrice: Int = 1000
    var minDiscountPct: Int = 0
    var onlyDeals: Bool = false
    var onlyNew: Bool = false
    var onlyMultiPack: Bool = false
    var onlyCombos: Bool = false
    var sortBy: String = "recommended"

    var activeCount: Int {
        var count = 0
        if let slug = categorySlug, !slug.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { count += 1 }
        count += dietaryTags.count
        if minPrice > 0 || maxPrice < 1000 { count += 1 }
        if minDiscountPct > 0 { count += 1 }
        if onlyDeals { count += 1 }
        if onlyNew { count += 1 }
        if onlyMultiPack { count += 1 }
        if onlyCombos { count += 1 }
        return count
    }
}

enum CatalogData {
    static let launchDiscountPct = 20

    private static func brandPhoto(_ slug: String) -> String { "brand_photos/\(slug).webp" }
    private static func mobileAsset(_ name: String) -> String { "m/\(name)" }

    static let categories: [ProductCategory] = [
        ProductCategory(slug: "organic-millets-grains", name: "Organic Millets & Grains", tagline: "Ragi, foxtail, kodo, bajra, jowar and heritage rices.", assetSubpath: mobileAsset("cc_millets-400.webp"), shortName: "Millets & Grains"),
        ProductCategory(slug: "organic-pulses-dals", name: "Organic Pulses & Dals", tagline: "Everyday dals, whole beans and chickpeas.", assetSubpath: mobileAsset("cc_dals-400.webp"), shortName: "Pulses & Dals"),
        ProductCategory(slug: "organic-super-seeds", name: "Organic Super Seeds", tagline: "Chia, flax, pumpkin, sunflower and more.", assetSubpath: mobileAsset("cc_seeds-400.webp"), shortName: "Super Seeds"),
        ProductCategory(slug: "organic-spices", name: "Organic Spices", tagline: "Whole and ground single-origin spices.", assetSubpath: mobileAsset("cc_spices-400.webp"), shortName: "Spices"),
        ProductCategory(slug: "cold-pressed-oils", name: "Organic Cold-Pressed Oils", tagline: "Wood-pressed cooking oils in glass.", assetSubpath: mobileAsset("cc_oils-400.webp"), shortName: "Cold-Pressed Oils"),
        ProductCategory(slug: "natural-sweeteners", name: "Natural Sweeteners", tagline: "Jaggery, coconut sugar and date sugar.", assetSubpath: mobileAsset("cc_sweeteners-400.webp"), shortName: "Sweeteners"),
        ProductCategory(slug: "organic-tea", name: "Organic Tea", tagline: "Loose-leaf and herbal teas.", assetSubpath: mobileAsset("cc_tea-400.webp"), shortName: "Tea"),
        ProductCategory(slug: "organic-nuts", name: "Organic Nuts", tagline: "Almonds, walnuts, cashews and peanuts.", assetSubpath: mobileAsset("cc_nuts-400.webp"), shortName: "Nuts"),
        ProductCategory(slug: "organic-flours", name: "Organic Flours", tagline: "Stone-ground millet and pulse flours.", assetSubpath: mobileAsset("cc_flours-400.webp"), shortName: "Flours"),
        ProductCategory(slug: "organic-breakfast", name: "Organic Breakfast", tagline: "Oats, dalia, porridge mixes, poha and sattu.", assetSubpath: mobileAsset("cc_breakfast-400.webp"), shortName: "Breakfast"),
        ProductCategory(slug: "healthy-snacks", name: "Healthy Organic Snacks", tagline: "Millet cookies, makhana, roasted chana and seed mixes.", assetSubpath: mobileAsset("cc_snacks-400.webp"), shortName: "Snacks"),
        ProductCategory(slug: "coconut-products", name: "Organic Coconut Products", tagline: "Desiccated coconut, coconut flour and chips.", assetSubpath: mobileAsset("cc_coconut-400.webp"), shortName: "Coconut"),
        ProductCategory(slug: "masala-blends", name: "Organic Masala Blends", tagline: "Small-batch garam masala, sambar and chaat masalas.", assetSubpath: mobileAsset("cc_masala-400.webp"), shortName: "Masala Blends"),
        ProductCategory(slug: "wellness-foods", name: "Organic Wellness Foods", tagline: "Moringa, amla, wheatgrass and ashwagandha powders.", assetSubpath: mobileAsset("cc_wellness-400.webp"), shortName: "Wellness"),
        ProductCategory(slug: "combos", name: "Combo Boxes", tagline: "Curated bundles that save more than buying separately.", assetSubpath: mobileAsset("cc_combos-400.webp"), shortName: "Combo Boxes")
    ]

    private static let odiaNames: [String: String] = [
        "organic-ragi-whole": "Mandia", "organic-foxtail-millet": "Kangu",
        "organic-little-millet": "Suan", "organic-kodo-millet": "Kodua",
        "organic-barnyard-millet": "Khira", "organic-bajra": "Bajra",
        "organic-jowar": "Juar", "organic-brown-rice": "Chamua Chaula",
        "organic-red-rice": "Rakta Chaula", "organic-quinoa": "Quinoa",
        "organic-moong-dal": "Muga Dali", "organic-whole-green-moong": "Sabuta Muga",
        "organic-masoor-dal": "Masur Dali", "organic-toor-dal": "Harada Dali",
        "organic-chana-dal": "Buta Dali", "organic-urad-dal-whole": "Sabuta Biri",
        "organic-kabuli-chana": "Kabuli Buta", "organic-rajma": "Rakta Rajma",
        "organic-kala-chana": "Kala Buta",
        "organic-chia-seeds": "Chia Munji", "organic-flax-seeds": "Tisi",
        "organic-pumpkin-seeds": "Kakharu Munji", "organic-sunflower-seeds": "Suryamukhi Munji",
        "organic-white-sesame-seeds": "Rasi (Till)", "organic-watermelon-seeds": "Tarbuja Munji",
        "organic-basil-seeds": "Tulasi Munji (Sabja)",
        "organic-turmeric-powder": "Haladi Guda", "organic-black-pepper-whole": "Golmaricha",
        "organic-cumin-seeds": "Jeera", "organic-coriander-powder": "Dhania Guda",
        "organic-fennel-seeds": "Pan Mahuri", "organic-fenugreek-seeds": "Methi",
        "organic-green-cardamom": "Alaichi", "organic-cinnamon-sticks": "Dalchini",
        "organic-cloves": "Labanga", "organic-red-chilli-powder": "Lanka Guda",
        "cold-pressed-mustard-oil": "Sorisha Tela", "cold-pressed-groundnut-oil": "China Badam Tela",
        "cold-pressed-sesame-oil": "Rasi Tela", "cold-pressed-coconut-oil": "Nadia Tela",
        "cold-pressed-sunflower-oil": "Suryamukhi Tela",
        "organic-jaggery-block": "Guda", "organic-jaggery-powder": "Guda Churna",
        "organic-coconut-sugar": "Nadia Chini", "organic-date-sugar": "Khajura Chini",
        "organic-green-tea": "Sabuja Cha", "organic-tulsi-tea": "Tulasi Cha",
        "organic-masala-chai": "Masala Cha", "organic-darjeeling-tea": "Darjeeling Cha",
        "organic-almonds": "Badam", "organic-walnuts": "Akhrota",
        "organic-cashews": "Kaju", "organic-peanuts": "China Badam",
        "organic-ragi-flour": "Mandia Pithau", "organic-jowar-flour": "Juar Pithau",
        "organic-bajra-flour": "Bajra Pithau", "organic-besan": "Buta Pithau (Besan)",
        "organic-multigrain-flour": "Mishrita Atta", "organic-buckwheat-flour": "Kuttu Pithau",
        "organic-rolled-oats": "Oats", "organic-millet-dalia": "Milet Dalia",
        "organic-ragi-porridge-mix": "Mandia Jau", "organic-muesli": "Muesli",
        "organic-poha": "Chuda", "organic-sattu": "Chatua",
        "organic-ragi-cookies": "Mandia Biscuit", "organic-millet-cookies": "Milet Biscuit",
        "organic-roasted-makhana": "Bhuja Makhana", "organic-roasted-chana": "Bhuja Buta",
        "organic-seed-mix": "Munji Mishrana", "organic-millet-puffs": "Milet Mudhi",
        "organic-desiccated-coconut": "Suka Nadia", "organic-coconut-flour": "Nadia Pithau",
        "organic-coconut-chips": "Nadia Chips",
        "organic-garam-masala": "Garam Masala", "organic-sambar-powder": "Sambar Guda",
        "organic-chana-masala": "Chole Masala", "organic-chaat-masala": "Chaat Masala",
        "organic-moringa-powder": "Sajana Patra Churna", "organic-amla-powder": "Anla Churna",
        "organic-wheatgrass-powder": "Wheatgrass Churna", "organic-ashwagandha-powder": "Aswagandha Churna"
    ]

    private struct VariantSpec {
        let pack: String
        let mult: Double
        let bulkDiscountPct: Int
    }

    private static let variantSpecs: [String: [VariantSpec]] = [
        "organic-ragi-whole": [VariantSpec(pack: "500 g", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "2 kg", mult: 2.0, bulkDiscountPct: 6)],
        "organic-foxtail-millet": [VariantSpec(pack: "250 g", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "1 kg", mult: 2.0, bulkDiscountPct: 6)],
        "organic-bajra": [VariantSpec(pack: "500 g", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "5 kg", mult: 5.0, bulkDiscountPct: 10)],
        "organic-jowar": [VariantSpec(pack: "500 g", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "5 kg", mult: 5.0, bulkDiscountPct: 10)],
        "organic-moong-dal": [VariantSpec(pack: "500 g", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "2 kg", mult: 2.0, bulkDiscountPct: 6)],
        "organic-toor-dal": [VariantSpec(pack: "500 g", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "2 kg", mult: 2.0, bulkDiscountPct: 6)],
        "organic-chia-seeds": [VariantSpec(pack: "100 g", mult: 0.4, bulkDiscountPct: 0), VariantSpec(pack: "500 g", mult: 2.0, bulkDiscountPct: 8)],
        "organic-turmeric-powder": [VariantSpec(pack: "100 g", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "500 g", mult: 2.5, bulkDiscountPct: 8)],
        "organic-ragi-flour": [VariantSpec(pack: "500 g", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "2 kg", mult: 2.0, bulkDiscountPct: 6)],
        "organic-rolled-oats": [VariantSpec(pack: "500 g", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "2 kg", mult: 2.0, bulkDiscountPct: 6)],
        "cold-pressed-mustard-oil": [VariantSpec(pack: "500 ml", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "2 L", mult: 2.0, bulkDiscountPct: 7)],
        "cold-pressed-coconut-oil": [VariantSpec(pack: "1 L", mult: 2.0, bulkDiscountPct: 7)],
        "organic-almonds": [VariantSpec(pack: "250 g", mult: 0.5, bulkDiscountPct: 0), VariantSpec(pack: "1 kg", mult: 2.0, bulkDiscountPct: 8)],
        "organic-cashews": [VariantSpec(pack: "250 g", mult: 0.5, bulkDiscountPct: 0)]
    ]

    private static let catCodes: [String: String] = [
        "organic-millets-grains": "MLT", "organic-pulses-dals": "PUL", "organic-super-seeds": "SED",
        "organic-spices": "SPC", "cold-pressed-oils": "OIL", "natural-sweeteners": "SWT",
        "organic-tea": "TEA", "organic-nuts": "NUT", "organic-flours": "FLR",
        "organic-breakfast": "BRK", "healthy-snacks": "SNK", "coconut-products": "COC",
        "masala-blends": "MSB", "wellness-foods": "WEL", "combos": "CMB"
    ]

    private static func priceFromMrp(_ mrp: Int, discPct: Int) -> Int {
        guard discPct > 0 else { return mrp }
        return Int((Double(mrp) * Double(100 - discPct) / 100.0).rounded())
    }

    private static func n(
        _ energy: String,
        _ protein: String? = nil,
        _ fibre: String? = nil,
        fat: String? = nil,
        carbs: String? = nil
    ) -> [NutritionEntry] {
        var entries = [NutritionEntry(label: "Energy", value: energy)]
        if let protein { entries.append(NutritionEntry(label: "Protein", value: protein)) }
        if let fibre { entries.append(NutritionEntry(label: "Fibre", value: fibre)) }
        if let fat { entries.append(NutritionEntry(label: "Fat", value: fat)) }
        if let carbs { entries.append(NutritionEntry(label: "Carbs", value: carbs)) }
        return entries
    }

    private static let singlesList: [Product] = {
        var skuCounters: [String: Int] = [:]

        func makeSingle(
            _ slug: String,
            _ name: String,
            _ cat: String,
            _ sub: String,
            _ mrp: Int,
            _ pack: String,
            _ short: String,
            _ desc: String,
            _ ingredients: String,
            _ nutrition: [NutritionEntry],
            _ dietary: [String],
            disc: Int = 0,
            offer: Bool = false,
            top: Int? = nil,
            isNew: Bool = false,
            region: String? = "Odisha",
            shelf: String = "12 months from packing",
            recipes: [String] = [],
            dealPct: Int? = nil,
            dealBadge: String = ""
        ) -> Product {
            let _ = recipes
            let count = (skuCounters[cat] ?? 0) + 1
            skuCounters[cat] = count
            let code = catCodes[cat] ?? "PRD"
            let sku = String(format: "AN-%@-%03d", code, count)
            let effectiveDisc = offer ? launchDiscountPct : disc
            let price = priceFromMrp(mrp, discPct: effectiveDisc)
            let odia = odiaNames[slug] ?? ""
            let dealPriceVal = dealPct.map { priceFromMrp(mrp, discPct: $0) }

            let extras = (variantSpecs[slug] ?? []).map { spec -> PackVariant in
                let vMrp = Int(((Double(mrp) * spec.mult * Double(100 - spec.bulkDiscountPct) / 100.0) / 5.0).rounded()) * 5
                let vPrice = priceFromMrp(vMrp, discPct: effectiveDisc)
                let suffix = spec.pack.lowercased().replacingOccurrences(of: " ", with: "")
                return PackVariant(slug: "\(slug)-\(suffix)", packSize: spec.pack, price: vPrice, mrp: vMrp)
            }
            let allVariants: [PackVariant] = extras.isEmpty ? [] : (
                [PackVariant(slug: slug, packSize: pack, price: dealPriceVal ?? price, mrp: mrp)] + extras
            )

            return Product(
                slug: slug,
                sku: sku,
                name: name,
                odiaName: odia,
                category: cat,
                subcategory: sub,
                price: price,
                mrp: mrp,
                packSize: pack,
                netQuantity: pack,
                imageSubpath: brandPhoto(slug),
                shortDescription: short,
                description: desc,
                ingredients: ingredients,
                storage: "Store in an airtight container in a cool, dry place.",
                shelfLife: shelf,
                countryOfOrigin: "India",
                originRegion: region,
                dietary: dietary,
                nutrition: nutrition,
                variants: allVariants,
                isCombo: false,
                isNew: isNew,
                topSellerRank: top,
                isTodaysDeal: dealPct != nil,
                dealPrice: dealPriceVal,
                dealBadge: dealBadge,
                searchKeywords: [name, sub, odia, cat.replacingOccurrences(of: "-", with: " "), short].joined(separator: " ").lowercased()
            )
        }

        return [            makeSingle("organic-ragi-whole", "Organic Ragi (Finger Millet)", "organic-millets-grains", "Ragi", 165, "1 kg", "Whole finger millet for malting, sprouting and porridge.", "Whole ragi grain that you can sprout, roast or mill at home. A traditional staple with a nutty, earthy flavour that suits porridge, laddoos and malted drinks.", "100% whole finger millet (ragi).", n("328 kcal", "7 g", "11 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 10, recipes: ["mandia-manda", "mandia-ambili"]),
            makeSingle("organic-foxtail-millet", "Organic Foxtail Millet", "organic-millets-grains", "Foxtail Millet", 160, "500 g", "Light, quick-cooking millet — a natural rice swap.", "Foxtail millet cooks in about 15 minutes and works beautifully in pulao, upma, khichdi and lemon rice. Mild in taste and naturally gluten-free.", "100% foxtail millet.", n("331 kcal", "12 g", "8 g"), ["Vegan", "Gluten-free", "High Fibre"], offer: true, top: 1, recipes: ["kodo-khechedi", "dahi-pakhala"]),
            makeSingle("organic-kodo-millet", "Organic Kodo Millet", "organic-millets-grains", "Kodo Millet", 170, "500 g", "Fibre-rich millet with a soft, fluffy texture.", "Kodo millet turns soft and fluffy when cooked and makes a comforting khichdi, pongal or millet rice. One of the hardier traditional grains of central India.", "100% kodo millet.", n("353 kcal", "8 g", "9 g"), ["Vegan", "Gluten-free", "High Fibre"], offer: true, recipes: ["kodo-khechedi", "chenchudi"]),
            makeSingle("organic-little-millet", "Organic Little Millet", "organic-millets-grains", "Little Millet", 165, "500 g", "Tiny, versatile millet for khichdi and pongal.", "Little millet is small in size but quick to cook and tender on the plate. Use it wherever you would use rice — pongal or a simple millet-dal bowl.", "100% little millet.", n("329 kcal", "10 g", "8 g"), ["Vegan", "Gluten-free"], disc: 8, recipes: ["kodo-khechedi", "dahi-pakhala"]),
            makeSingle("organic-barnyard-millet", "Organic Barnyard Millet", "organic-millets-grains", "Barnyard Millet", 175, "500 g", "Fasting-friendly, fast-cooking millet.", "Barnyard millet (sanwa) is popular for vrat cooking and light weekday meals. It cooks fast, has a gentle flavour and pairs well with curd and vegetables.", "100% barnyard millet.", n("300 kcal", "11 g", "10 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 5, recipes: ["kodo-khechedi", "dahi-pakhala"]),
            makeSingle("organic-bajra", "Organic Bajra (Pearl Millet)", "organic-millets-grains", "Bajra", 110, "1 kg", "Hearty pearl millet for rotis and winter khichdi.", "Whole bajra grain for home milling, khichdi and bajra-rice. A warming staple with a robust, slightly sweet flavour.", "100% pearl millet (bajra).", n("347 kcal", "11 g", "11 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 10, recipes: ["kodo-khechedi", "mandia-manda"]),
            makeSingle("organic-jowar", "Organic Jowar (Sorghum)", "organic-millets-grains", "Jowar", 105, "1 kg", "Pearly white sorghum for rotis, pops and salads.", "Whole jowar grain — mill it for soft bhakri, pop it as a snack or cook it like a hearty grain salad. Mild and slightly sweet.", "100% sorghum (jowar).", n("349 kcal", "10 g", "10 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 12, recipes: ["kodo-khechedi", "chenchudi"]),
            makeSingle("organic-brown-rice", "Organic Brown Rice", "organic-millets-grains", "Brown Rice", 150, "1 kg", "Unpolished rice that keeps its bran and germ.", "Wholegrain brown rice with a nutty, chewy bite. Soak for 30 minutes before cooking for a softer texture.", "100% unpolished brown rice.", n("362 kcal", "7 g", "4 g"), ["Vegan", "Gluten-free"], disc: 10, recipes: ["khechedi", "dahi-pakhala", "kanika"]),
            makeSingle("organic-red-rice", "Organic Red Rice", "organic-millets-grains", "Red Rice", 185, "1 kg", "Heritage red rice with a rich, earthy flavour.", "Traditional unpolished red rice. Its bran gives it a reddish hue and a deeper flavour that suits kanji, pakhala and simple rice-and-curry meals.", "100% unpolished red rice.", n("356 kcal", "7 g", "3 g"), ["Vegan", "Gluten-free"], disc: 8, isNew: true, recipes: ["dahi-pakhala", "podo-pitha", "chakuli-pitha"]),
            makeSingle("organic-quinoa", "Organic Quinoa", "organic-millets-grains", "Quinoa", 395, "500 g", "Fluffy white quinoa, Indian-grown.", "Light, fluffy quinoa that cooks in 15 minutes. Use it for khichdi, salads and grain bowls — rinse well before cooking.", "100% white quinoa.", n("368 kcal", "14 g", "7 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 10, isNew: true, recipes: ["kodo-khechedi", "dahi-pakhala"]),
            makeSingle("organic-moong-dal", "Organic Moong Dal (Split Yellow)", "organic-pulses-dals", "Moong Dal", 170, "1 kg", "Light, quick-cooking split yellow moong.", "Skinned and split green gram — the gentlest everyday dal. Cooks in minutes for khechedi, chilla batter and a light tadka dal.", "100% split yellow moong dal.", n("347 kcal", "24 g", "16 g"), ["Vegan", "Gluten-free", "High Protein"], offer: true, top: 3, recipes: ["khechedi", "kodo-khechedi"]),
            makeSingle("organic-whole-green-moong", "Organic Whole Green Moong", "organic-pulses-dals", "Whole Green Moong", 160, "1 kg", "Whole green gram for sprouts and sabzi.", "Whole moong beans that sprout easily overnight. Cook them into a hearty sabut moong dal or use sprouts in salads and chaat.", "100% whole green moong.", n("347 kcal", "24 g", "16 g"), ["Vegan", "Gluten-free", "High Protein", "High Fibre"], disc: 10, recipes: ["ghuguni", "dalma"]),
            makeSingle("organic-masoor-dal", "Organic Masoor Dal", "organic-pulses-dals", "Masoor Dal", 150, "1 kg", "Quick-cooking red lentils.", "Split red lentils that cook fast and turn soft and comforting — ideal for everyday dal, soups and lentil-based curries.", "100% split masoor dal.", n("352 kcal", "25 g", "11 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 10, recipes: ["dalma", "khechedi"]),
            makeSingle("organic-toor-dal", "Organic Toor Dal", "organic-pulses-dals", "Toor Dal", 195, "1 kg", "Golden pigeon peas for dalma and dal fry.", "Unpolished toor (arhar) dal — the backbone of Odia dalma, sambar and dal tadka. Pressure-cook with a pinch of turmeric for a creamy finish.", "100% split pigeon peas (toor dal).", n("343 kcal", "22 g", "15 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 8, recipes: ["dalma", "khechedi"]),
            makeSingle("organic-chana-dal", "Organic Chana Dal", "organic-pulses-dals", "Chana Dal", 145, "1 kg", "Split Bengal gram for dals and tempering.", "Nutty, hearty chana dal for dal fry, dhokla batter and crunchy tempering. Soak for an hour to shorten cooking time.", "100% split Bengal gram.", n("364 kcal", "22 g", "12 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 10, recipes: ["dalma", "chenchudi"]),
            makeSingle("organic-urad-dal-whole", "Organic Urad Dal (Whole Black)", "organic-pulses-dals", "Whole Urad", 190, "1 kg", "Whole black gram for biri bara and pitha batter.", "Whole black urad with its skin on — ideal for traditional Odia biri bara, chakuli pitha, enduri pitha and slow-cooked dals.", "100% whole black urad.", n("341 kcal", "25 g", "18 g"), ["Vegan", "Gluten-free", "High Protein", "High Fibre"], disc: 8, recipes: ["biri-bara", "chakuli-pitha", "enduri-pitha", "podo-pitha"]),
            makeSingle("organic-kabuli-chana", "Organic Kabuli Chana", "organic-pulses-dals", "Kabuli Chana", 185, "1 kg", "Large, creamy chickpeas for chole and ghuguni.", "Plump kabuli chana that cook up buttery after an overnight soak. Perfect for ghuguni, chole, salads and homemade hummus.", "100% kabuli chana (chickpeas).", n("364 kcal", "19 g", "17 g"), ["Vegan", "Gluten-free", "High Protein", "High Fibre"], disc: 10, recipes: ["ghuguni", "chenchudi"]),
            makeSingle("organic-rajma", "Organic Rajma (Red Kidney Beans)", "organic-pulses-dals", "Rajma", 210, "1 kg", "Red kidney beans for a classic rajma-chawal.", "Deep red kidney beans that hold their shape and turn creamy inside. Soak overnight and simmer slowly for a hearty curry.", "100% red kidney beans.", n("333 kcal", "24 g", "25 g"), ["Vegan", "Gluten-free", "High Protein", "High Fibre"], disc: 5, recipes: ["dalma", "ghuguni"]),
            makeSingle("organic-kala-chana", "Organic Kala Chana", "organic-pulses-dals", "Kala Chana", 150, "1 kg", "Small dark chickpeas for sundal and ghuguni.", "Nutty kala chana for ghuguni, sundal and chaat. Soak overnight; the cooking water makes a flavourful base for curries.", "100% kala chana (black chickpeas).", n("360 kcal", "20 g", "17 g"), ["Vegan", "Gluten-free", "High Protein", "High Fibre"], disc: 10, isNew: true, recipes: ["ghuguni", "chenchudi"]),
            makeSingle("organic-chia-seeds", "Organic Chia Seeds", "organic-super-seeds", "Chia", 265, "250 g", "Fibre-rich black chia for puddings and drinks.", "Chia seeds that swell into a gel when soaked — stir into overnight oats, chatua pana, puddings and smoothies.", "100% chia seeds.", n("486 kcal", "17 g", "34 g"), ["Vegan", "Gluten-free", "High Fibre"], offer: true, top: 6, recipes: ["chatua-pana", "mudhi-mishrana"]),
            makeSingle("organic-flax-seeds", "Organic Flax Seeds", "organic-super-seeds", "Flax", 135, "250 g", "Golden-brown flax for roasting and grinding.", "Roast lightly and grind for a nutty chutney powder, or add to rotis, smoothies and dosa batter.", "100% flax seeds (alsi).", n("534 kcal", "18 g", "27 g"), ["Vegan", "Gluten-free", "High Fibre"], offer: true, recipes: ["mudhi-mishrana", "palli-chatani"]),
            makeSingle("organic-pumpkin-seeds", "Organic Pumpkin Seeds", "organic-super-seeds", "Pumpkin Seeds", 245, "250 g", "Green shelled pepitas for snacking and salads.", "Mild, crunchy pumpkin seeds. Toast them lightly and sprinkle on salads, bowls, chaat and porridge.", "100% shelled pumpkin seeds.", n("559 kcal", "30 g", "6 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 10, recipes: ["mudhi-mishrana", "chuda-ghasa"]),
            makeSingle("organic-sunflower-seeds", "Organic Sunflower Seeds", "organic-super-seeds", "Sunflower Seeds", 165, "250 g", "Shelled sunflower kernels, mild and buttery.", "Soft, buttery sunflower kernels for trail mixes, granola, salads and baking.", "100% shelled sunflower seeds.", n("584 kcal", "21 g", "9 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 10, recipes: ["mudhi-mishrana", "chuda-ghasa"]),
            makeSingle("organic-white-sesame-seeds", "Organic White Sesame Seeds", "organic-super-seeds", "Sesame", 125, "250 g", "Hulled white til for arisa pitha and ladoos.", "Clean, hulled white sesame for til nadia ladoos, arisa pitha coating, chikki and tempering vegetables.", "100% hulled white sesame.", n("573 kcal", "18 g", "12 g"), ["Vegan", "Gluten-free"], disc: 8, recipes: ["til-nadia-ladoo", "arisa-pitha"]),
            makeSingle("organic-watermelon-seeds", "Organic Watermelon Seeds (Magaz)", "organic-super-seeds", "Watermelon Seeds", 215, "250 g", "Shelled magaz for gravies and snacking.", "Soft white watermelon seeds used in rich gravies, sweets and mithai, or simply roasted as a snack.", "100% shelled watermelon seeds.", n("557 kcal", "28 g", "4 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 5, isNew: true, recipes: ["kanika", "nadia-ladoo"]),
            makeSingle("organic-basil-seeds", "Organic Basil Seeds (Sabja)", "organic-super-seeds", "Basil Seeds", 145, "200 g", "Sabja seeds for pana and summer coolers.", "Tiny black sabja seeds that bloom in minutes. Classic in chatua pana, lemonade and summer sherbets.", "100% sweet basil (sabja) seeds.", n("442 kcal", "15 g", "22 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 5, isNew: true, recipes: ["chatua-pana"]),
            makeSingle("organic-turmeric-powder", "Organic Turmeric Powder", "organic-spices", "Turmeric", 110, "200 g", "Bright, aromatic single-origin haldi.", "Sun-dried and ground turmeric with a deep golden colour and warm aroma. A daily essential for dalma, besara and curries.", "100% turmeric (haldi).", n("312 kcal", "10 g"), ["Vegan", "Gluten-free"], offer: true, top: 4, recipes: ["besara", "dalma", "ghuguni"]),
            makeSingle("organic-black-pepper-whole", "Organic Black Pepper (Whole)", "organic-spices", "Black Pepper", 220, "100 g", "Bold peppercorns — grind fresh.", "Sun-dried whole peppercorns with a sharp, woody heat. Grind fresh over biri bara batter, pana and herbal infusions.", "100% black peppercorns.", n("251 kcal", "10 g"), ["Vegan", "Gluten-free"], disc: 10, recipes: ["biri-bara", "chatua-pana", "tulasi-chaha"]),
            makeSingle("organic-cumin-seeds", "Organic Cumin Seeds", "organic-spices", "Cumin", 115, "200 g", "Fragrant whole jeera for tempering.", "Whole cumin for tadka, bhaja masala in dalma and roasting into spice powders. Warm, earthy and essential.", "100% cumin seeds (jeera).", n("375 kcal", "18 g"), ["Vegan", "Gluten-free"], disc: 10, recipes: ["dalma", "khechedi", "ghuguni"]),
            makeSingle("organic-coriander-powder", "Organic Coriander Powder", "organic-spices", "Coriander", 85, "200 g", "Freshly ground dhania powder.", "Mellow, citrusy coriander powder — the base of chenchudi, ghuguni and everyday Indian gravies.", "100% coriander seeds.", n("298 kcal", "12 g"), ["Vegan", "Gluten-free"], disc: 12, recipes: ["chenchudi", "ghuguni", "dalma"]),
            makeSingle("organic-fennel-seeds", "Organic Fennel Seeds", "organic-spices", "Fennel", 120, "200 g", "Sweet green saunf for panch phutana.", "Sweet, aromatic fennel seeds for panch phutana tempering, kakara pitha dough, pickles and after-meal mukhwas.", "100% fennel seeds (saunf).", n("345 kcal", "16 g"), ["Vegan", "Gluten-free"], disc: 8, recipes: ["tomato-khata", "dalma", "badi-chura"]),
            makeSingle("organic-fenugreek-seeds", "Organic Fenugreek Seeds", "organic-spices", "Fenugreek", 75, "200 g", "Methi dana for tempering and pickles.", "Amber fenugreek seeds — an essential component of Odia panch phutana tempering and pickles.", "100% fenugreek seeds (methi dana).", n("323 kcal", "23 g", "25 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 10, recipes: ["tomato-khata", "dalma", "chenchudi"]),
            makeSingle("organic-green-cardamom", "Organic Green Cardamom", "organic-spices", "Cardamom", 395, "100 g", "Plump, fragrant elaichi pods.", "Whole green cardamom pods with an intense floral aroma. Crush for kanika, chhena poda, pithas and tulasi chaha.", "100% green cardamom.", n("311 kcal", "11 g"), ["Vegan", "Gluten-free"], disc: 5, recipes: ["kanika", "chhena-poda", "enduri-pitha", "tulasi-chaha"]),
            makeSingle("organic-cinnamon-sticks", "Organic Cinnamon Sticks", "organic-spices", "Cinnamon", 165, "100 g", "True cinnamon bark (dalchini).", "Fragrant cinnamon bark for kanika, temple khechedi, masala chai and herbal infusions.", "100% cinnamon bark.", n("247 kcal", "4 g", "53 g"), ["Vegan", "Gluten-free"], disc: 8, recipes: ["kanika", "tulasi-chaha", "kodo-khechedi"]),
            makeSingle("organic-cloves", "Organic Cloves", "organic-spices", "Cloves", 185, "100 g", "Whole laung with a deep, warm aroma.", "Oil-rich cloves for kanika, garam masala, chai and khechedi. Use sparingly — intensely aromatic.", "100% dried cloves.", n("274 kcal", "6 g"), ["Vegan", "Gluten-free"], disc: 8, recipes: ["kanika", "kodo-khechedi"]),
            makeSingle("organic-red-chilli-powder", "Organic Red Chilli Powder", "organic-spices", "Red Chilli", 125, "200 g", "Medium-hot sun-dried chilli powder.", "Sun-dried chillies ground to a vibrant red powder with balanced heat and colour.", "100% red chilli.", n("282 kcal", "12 g"), ["Vegan", "Gluten-free"], disc: 10, recipes: ["chenchudi", "besara", "palli-chatani"]),
            makeSingle("cold-pressed-mustard-oil", "Cold-Pressed Mustard Oil", "cold-pressed-oils", "Mustard Oil", 320, "1 L", "Pungent kachi ghani mustard oil.", "Wood-pressed from whole mustard seeds, with the classic pungency that makes Odia dalma, besara, badi chura and mudhi mishrana sing.", "100% mustard seed oil.", n("900 kcal / 100 ml", fat: "100 g"), ["Vegan", "Gluten-free"], offer: true, top: 7, shelf: "9 months from packing", recipes: ["dalma", "besara", "mudhi-mishrana", "chenchudi"]),
            makeSingle("cold-pressed-groundnut-oil", "Cold-Pressed Groundnut Oil", "cold-pressed-oils", "Groundnut Oil", 315, "1 L", "Nutty wood-pressed peanut oil.", "Traditional cold-pressed groundnut oil — a stable, everyday cooking oil with a gentle nutty aroma.", "100% groundnut (peanut) oil.", n("900 kcal / 100 ml", fat: "100 g"), ["Vegan", "Gluten-free"], disc: 10, shelf: "9 months from packing", recipes: ["kadali-manja-bara", "biri-bara"]),
            makeSingle("cold-pressed-sesame-oil", "Cold-Pressed Sesame Oil", "cold-pressed-oils", "Sesame Oil", 365, "1 L", "Aromatic gingelly (til) oil.", "Cold-pressed sesame oil — rich and aromatic, ideal for traditional tempering, pickles and festive frying.", "100% sesame oil.", n("900 kcal / 100 ml", fat: "100 g"), ["Vegan", "Gluten-free"], disc: 10, shelf: "9 months from packing", recipes: ["til-nadia-ladoo", "arisa-pitha"], dealPct: 25, dealBadge: "Today Only"),
            makeSingle("cold-pressed-coconut-oil", "Cold-Pressed Coconut Oil", "cold-pressed-oils", "Coconut Oil", 295, "500 ml", "Clear virgin coconut oil.", "Cold-pressed from fresh coconut — clear, fragrant and solid in cooler weather. For pithas, baking and traditional cooking.", "100% coconut oil.", n("900 kcal / 100 ml", fat: "100 g"), ["Vegan", "Gluten-free"], disc: 8, shelf: "12 months from packing", recipes: ["mandia-manda", "kakara-pitha"]),
            makeSingle("cold-pressed-sunflower-oil", "Cold-Pressed Sunflower Oil", "cold-pressed-oils", "Sunflower Oil", 285, "1 L", "Light, neutral sunflower oil.", "Light cold-pressed sunflower oil with a neutral taste — a versatile everyday oil for sautéing and shallow frying.", "100% sunflower oil.", n("900 kcal / 100 ml", fat: "100 g"), ["Vegan", "Gluten-free"], disc: 10, shelf: "9 months from packing", recipes: ["kadali-manja-bara", "biri-bara"]),
            makeSingle("organic-jaggery-block", "Organic Jaggery Block", "natural-sweeteners", "Jaggery", 110, "500 g", "Traditional unrefined cane gur.", "Chemical-free cane jaggery made the traditional way. Grate into arisa pitha, chuda ghasa, podo pitha and chai.", "100% sugarcane jaggery.", n("383 kcal", carbs: "98 g"), ["Vegan", "Gluten-free"], disc: 10, recipes: ["arisa-pitha", "chuda-ghasa", "podo-pitha", "mandia-manda"]),
            makeSingle("organic-jaggery-powder", "Organic Jaggery Powder", "natural-sweeteners", "Jaggery Powder", 135, "500 g", "Fine, free-flowing jaggery powder.", "Granulated jaggery that dissolves quickly — swap it 1:1 for sugar in chatua pana, porridge, ladoos and chai.", "100% sugarcane jaggery.", n("383 kcal", carbs: "98 g"), ["Vegan", "Gluten-free"], offer: true, top: 8, recipes: ["chatua-pana", "chuda-kadali", "til-nadia-ladoo", "nadia-ladoo"]),
            makeSingle("organic-coconut-sugar", "Organic Coconut Sugar", "natural-sweeteners", "Coconut Sugar", 265, "400 g", "Caramel-like sugar from coconut blossom.", "Made from coconut flower sap, with a soft caramel note. Lovely in chhena poda, baking and granola.", "100% coconut blossom sugar.", n("375 kcal", carbs: "94 g"), ["Vegan", "Gluten-free"], disc: 5, recipes: ["chhena-poda", "chuda-ghasa"]),
            makeSingle("organic-date-sugar", "Organic Date Sugar", "natural-sweeteners", "Date Sugar", 315, "400 g", "Ground dried dates — nothing else.", "Whole dried dates ground into a sugar. Rich, fruity and fibre-containing; ideal for ladoos, smoothies and baking.", "100% dried dates.", n("282 kcal", "2 g", "8 g", carbs: "75 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 5, isNew: true, recipes: ["chhena-poda", "kanika"]),
            makeSingle("organic-green-tea", "Organic Green Tea", "organic-tea", "Green Tea", 345, "200 g", "Fresh, grassy whole-leaf green tea.", "Whole-leaf green tea from high-elevation gardens. Brew at 80°C for 2–3 minutes for a smooth, grassy cup.", "100% green tea leaves.", n("0 kcal"), ["Vegan", "Gluten-free"], offer: true, shelf: "18 months from packing", recipes: ["tulasi-chaha"]),
            makeSingle("organic-tulsi-tea", "Organic Tulsi Tea", "organic-tea", "Tulsi Tea", 295, "100 g", "Caffeine-free holy basil infusion.", "Dried tulsi leaves for a calming, caffeine-free herbal infusion. Steep 5 minutes; add jaggery or ginger if you like.", "100% dried tulsi (holy basil) leaves.", n("0 kcal"), ["Vegan", "Gluten-free"], disc: 10, isNew: true, shelf: "18 months from packing", recipes: ["tulasi-chaha", "moringa-rasa"]),
            makeSingle("organic-masala-chai", "Organic Masala Chai Blend", "organic-tea", "Masala Tea", 325, "250 g", "Assam tea with whole spices.", "Strong leaf tea blended with cardamom, cinnamon, dried ginger, cloves and black pepper. Simmer with milk for a proper masala chai.", "Black tea, cardamom, cinnamon, ginger, cloves, black pepper.", n("0 kcal"), ["Vegan", "Gluten-free"], disc: 10, shelf: "18 months from packing", recipes: ["tulasi-chaha"]),
            makeSingle("organic-darjeeling-tea", "Organic Darjeeling Tea", "organic-tea", "Darjeeling Tea", 495, "200 g", "Muscatel whole-leaf Darjeeling.", "Second-flush Darjeeling with a bright, muscatel character. Brew without milk at 90°C for 3 minutes.", "100% Darjeeling black tea.", n("0 kcal"), ["Vegan", "Gluten-free"], disc: 5, isNew: true, shelf: "18 months from packing", recipes: ["tulasi-chaha"]),
            makeSingle("organic-almonds", "Organic Almonds", "organic-nuts", "Almonds", 595, "500 g", "Crunchy raw almonds.", "Plump, crunchy raw almonds — soak overnight for breakfast, or roast lightly for snacking and festive kanika.", "100% raw almonds.", n("579 kcal", "21 g", "12 g", fat: "50 g"), ["Vegan", "Gluten-free", "High Protein"], offer: true, top: 10, shelf: "6 months from packing", recipes: ["kanika", "chhena-poda", "mudhi-mishrana"]),
            makeSingle("organic-walnuts", "Organic Walnut Kernels", "organic-nuts", "Walnuts", 745, "500 g", "Fresh light walnut halves.", "Fresh, light-coloured walnut kernels. Great in salads, oats, ladoos and baking.", "100% walnut kernels.", n("654 kcal", "15 g", "7 g", fat: "65 g"), ["Vegan", "Gluten-free"], disc: 10, shelf: "6 months from packing", recipes: ["chhena-poda", "mudhi-mishrana"]),
            makeSingle("organic-cashews", "Organic Cashews", "organic-nuts", "Cashews", 695, "500 g", "Whole W320 cashews.", "Creamy whole cashews for kanika, chuda ghasa, kodo khechedi, payasam and snacking.", "100% whole cashew nuts.", n("553 kcal", "18 g", "3 g", fat: "44 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 10, shelf: "6 months from packing", recipes: ["kanika", "chuda-ghasa", "kodo-khechedi"]),
            makeSingle("organic-peanuts", "Organic Raw Peanuts", "organic-nuts", "Peanuts", 185, "1 kg", "Red-skin raw groundnuts.", "Raw peanuts with skin for palli chatani, mudhi mishrana, chikki and roasting at home.", "100% raw peanuts.", n("567 kcal", "26 g", "9 g", fat: "49 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 12, shelf: "6 months from packing", recipes: ["palli-chatani", "mudhi-mishrana"]),
            makeSingle("organic-ragi-flour", "Organic Ragi Flour", "organic-flours", "Ragi Flour", 185, "1 kg", "Stone-ground finger millet flour.", "Finely milled ragi for mandia manda, mandia ambili, soft rotis and porridge. Naturally gluten-free and deeply nourishing.", "100% finger millet (ragi).", n("328 kcal", "7 g", "11 g"), ["Vegan", "Gluten-free", "High Fibre"], offer: true, top: 2, shelf: "6 months from packing", recipes: ["mandia-manda", "mandia-ambili"]),
            makeSingle("organic-jowar-flour", "Organic Jowar Flour", "organic-flours", "Jowar Flour", 125, "1 kg", "Soft sorghum flour for bhakri.", "Freshly milled jowar flour for soft bhakri and rotis. Knead with warm water for the best pliability.", "100% sorghum (jowar).", n("349 kcal", "10 g", "10 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 10, shelf: "6 months from packing", recipes: ["mandia-manda", "arisa-pitha"]),
            makeSingle("organic-bajra-flour", "Organic Bajra Flour", "organic-flours", "Bajra Flour", 120, "1 kg", "Pearl millet flour for winter rotis.", "Stone-ground bajra flour for hearty winter rotis, thepla and traditional flatbreads.", "100% pearl millet (bajra).", n("347 kcal", "11 g", "11 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 10, shelf: "4 months from packing", recipes: ["mandia-manda", "arisa-pitha"]),
            makeSingle("organic-besan", "Organic Besan (Gram Flour)", "organic-flours", "Besan", 160, "1 kg", "Fine chana dal flour.", "Finely milled besan for kadali manja bara, chilla, pakoda and ladoos. Sift before use for a lump-free batter.", "100% Bengal gram (chana dal).", n("387 kcal", "22 g", "11 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 10, shelf: "6 months from packing", recipes: ["kadali-manja-bara"]),
            makeSingle("organic-multigrain-flour", "Organic Multigrain Atta", "organic-flours", "Multigrain Flour", 210, "1 kg", "Seven-grain atta for everyday rotis.", "Wheat blended with jowar, bajra, ragi, chana, oats and soy for softer, more wholesome everyday rotis.", "Wheat, jowar, bajra, ragi, chana dal, oats, soybean.", n("340 kcal", "13 g", "9 g"), ["Vegan", "High Fibre", "High Protein"], disc: 10, shelf: "4 months from packing", recipes: ["kadali-manja-bara", "mandia-manda"], dealPct: 30, dealBadge: "Flash Deal"),
            makeSingle("organic-buckwheat-flour", "Organic Buckwheat Flour (Kuttu)", "organic-flours", "Buckwheat Flour", 225, "500 g", "Kuttu atta for vrat puris and pancakes.", "Nutty buckwheat flour for fasting-day puris, pakodas and savoury pancakes.", "100% buckwheat (kuttu).", n("335 kcal", "13 g", "10 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 5, isNew: true, shelf: "4 months from packing", recipes: ["kakara-pitha", "arisa-pitha"]),
            makeSingle("organic-rolled-oats", "Organic Rolled Oats", "organic-breakfast", "Rolled Oats", 245, "1 kg", "Thick-cut rolled oats, no additives.", "Wholegrain rolled oats for porridge, overnight oats, granola and savoury oats upma.", "100% rolled oats.", n("389 kcal", "17 g", "11 g"), ["Vegan", "High Fibre", "High Protein"], offer: true, top: 9, recipes: ["chuda-ghasa", "mudhi-mishrana"]),
            makeSingle("organic-millet-dalia", "Organic Millet Dalia", "organic-breakfast", "Millet Dalia", 185, "500 g", "Cracked multi-millet dalia.", "Coarsely cracked foxtail, little and kodo millet for a quick savoury dalia or sweet porridge.", "Foxtail millet, little millet, kodo millet.", n("340 kcal", "10 g", "9 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 10, recipes: ["kodo-khechedi", "mandia-ambili"]),
            makeSingle("organic-ragi-porridge-mix", "Organic Ragi Porridge Mix", "organic-breakfast", "Ragi Porridge", 195, "500 g", "Sprouted ragi porridge, no added sugar.", "Sprouted and roasted ragi with a touch of cardamom — whisk into milk or water for a 5-minute porridge. No added sugar.", "Sprouted finger millet, cardamom.", n("330 kcal", "8 g", "11 g"), ["Vegan", "Gluten-free", "High Fibre", "No Added Sugar"], disc: 10, recipes: ["mandia-ambili", "mandia-manda"]),
            makeSingle("organic-muesli", "Organic Nut & Seed Muesli", "organic-breakfast", "Muesli", 345, "500 g", "Oats, almonds, seeds and raisins.", "Toasted oats and millet flakes with almonds, pumpkin seeds, flax and raisins. Sweetened only with jaggery.", "Oats, millet flakes, almonds, pumpkin seeds, flax, raisins, jaggery.", n("410 kcal", "12 g", "9 g"), ["Vegan", "High Fibre"], disc: 10, recipes: ["chuda-ghasa", "mudhi-mishrana"]),
            makeSingle("organic-poha", "Organic Thick Poha", "organic-breakfast", "Poha", 95, "500 g", "Thick flattened rice for chuda kadali and poha.", "Thick-cut poha (chuda) that stays fluffy after rinsing — ideal for Odia chuda kadali, chuda ghasa and kanda poha.", "100% flattened rice.", n("346 kcal", "7 g", "2 g"), ["Vegan", "Gluten-free"], disc: 10, recipes: ["chuda-kadali", "chuda-ghasa"]),
            makeSingle("organic-sattu", "Organic Chana Sattu", "organic-breakfast", "Sattu", 150, "500 g", "Roasted gram flour for chatua pana and parathas.", "Stone-ground roasted chana sattu (chatua) — stir into cold water with jaggery and lime for classic Odia chatua pana.", "100% roasted Bengal gram.", n("406 kcal", "20 g", "18 g"), ["Vegan", "Gluten-free", "High Protein", "High Fibre"], disc: 10, recipes: ["chatua-pana"]),
            makeSingle("organic-ragi-cookies", "Organic Ragi Cookies", "healthy-snacks", "Ragi Cookies", 165, "200 g", "Jaggery-sweetened finger millet cookies.", "Crisp ragi cookies sweetened with jaggery and baked with cold-pressed oil. No maida, no refined sugar.", "Ragi flour, jaggery, cold-pressed oil, cardamom.", n("450 kcal", "7 g", "6 g"), ["Vegan", "Gluten-free"], offer: true, top: 11, shelf: "4 months from packing", recipes: ["mandia-manda", "chuda-ghasa"]),
            makeSingle("organic-millet-cookies", "Organic Multi-Millet Cookies", "healthy-snacks", "Millet Cookies", 165, "200 g", "Jowar, bajra and foxtail cookies.", "Golden cookies made from a blend of millets with seeds on top. Lightly sweet, perfectly dunkable.", "Jowar, bajra, foxtail millet flour, jaggery, seeds, cold-pressed oil.", n("455 kcal", "8 g", "6 g"), ["Vegan", "Gluten-free"], disc: 10, shelf: "4 months from packing", recipes: ["mandia-manda", "chuda-ghasa"]),
            makeSingle("organic-roasted-makhana", "Organic Roasted Makhana", "healthy-snacks", "Roasted Makhana", 245, "200 g", "Lightly salted fox nuts.", "Fox nuts roasted with a pinch of sea salt — light, crunchy and satisfying.", "Fox nuts (makhana), ghee, sea salt.", n("350 kcal", "9 g", "14 g"), ["Gluten-free"], disc: 10, shelf: "4 months from packing", recipes: ["mudhi-mishrana", "chuda-ghasa"], dealPct: 35, dealBadge: "Limited Stock"),
            makeSingle("organic-roasted-chana", "Organic Roasted Chana", "healthy-snacks", "Roasted Chana", 120, "400 g", "Crunchy roasted Bengal gram.", "Dry-roasted chana with a pinch of salt — essential for mudhi mishrana or a protein-packed 4pm snack.", "Roasted Bengal gram, salt.", n("369 kcal", "22 g", "17 g"), ["Vegan", "Gluten-free", "High Protein", "High Fibre"], disc: 12, shelf: "6 months from packing", recipes: ["mudhi-mishrana", "palli-chatani"]),
            makeSingle("organic-seed-mix", "Organic Roasted Seed Mix", "healthy-snacks", "Seed Mix", 275, "250 g", "Five-seed roasted mix.", "Pumpkin, sunflower, flax, white sesame and watermelon seeds, lightly roasted. Sprinkle on everything.", "Pumpkin, sunflower, flax, sesame, watermelon seeds.", n("560 kcal", "26 g", "9 g"), ["Vegan", "Gluten-free", "High Protein"], disc: 10, shelf: "4 months from packing", recipes: ["mudhi-mishrana", "chuda-ghasa"]),
            makeSingle("organic-millet-puffs", "Organic Millet Puffs", "healthy-snacks", "Millet Puffs", 110, "150 g", "Light, airy puffed jowar and bajra.", "Puffed millets with a touch of rock salt — a light snack or a crunchy mudhi mishrana base.", "Puffed jowar, puffed bajra, rock salt.", n("360 kcal", "9 g", "7 g"), ["Vegan", "Gluten-free"], disc: 10, isNew: true, shelf: "4 months from packing", recipes: ["mudhi-mishrana"]),
            makeSingle("organic-desiccated-coconut", "Organic Desiccated Coconut", "coconut-products", "Desiccated Coconut", 175, "250 g", "Fine unsweetened coconut.", "Finely grated, unsweetened dried coconut for nadia ladoo, podo pitha, chutneys and curries.", "100% desiccated coconut.", n("660 kcal", "7 g", "16 g", fat: "65 g"), ["Vegan", "Gluten-free"], disc: 10, shelf: "9 months from packing", recipes: ["nadia-ladoo", "podo-pitha", "til-nadia-ladoo"]),
            makeSingle("organic-coconut-flour", "Organic Coconut Flour", "coconut-products", "Coconut Flour", 265, "400 g", "Gluten-free, high-fibre baking flour.", "Fine coconut flour for gluten-free pancakes, cakes and thickening gravies. Very absorbent — use less than wheat flour.", "100% coconut flour.", n("400 kcal", "18 g", "38 g"), ["Vegan", "Gluten-free", "High Fibre"], disc: 8, shelf: "9 months from packing", recipes: ["kakara-pitha", "nadia-ladoo"]),
            makeSingle("organic-coconut-chips", "Organic Toasted Coconut Chips", "coconut-products", "Coconut Chips", 195, "150 g", "Golden toasted coconut slices.", "Thin coconut slices toasted till golden with a hint of jaggery. Eat straight from the pack or over porridge.", "Coconut, jaggery.", n("590 kcal", "6 g", "14 g"), ["Vegan", "Gluten-free"], disc: 5, isNew: true, shelf: "6 months from packing", recipes: ["chuda-kadali", "mudhi-mishrana"]),
            makeSingle("organic-garam-masala", "Organic Garam Masala", "masala-blends", "Garam Masala", 165, "100 g", "Twelve-spice small-batch blend.", "Whole spices slow-roasted and ground in small batches — cardamom, cinnamon, cloves, pepper, cumin, coriander and more.", "Coriander, cumin, black pepper, cinnamon, cardamom, cloves, bay leaf, nutmeg, mace, fennel, star anise, dried ginger.", n("330 kcal", "13 g"), ["Vegan", "Gluten-free"], offer: true, top: 12, recipes: ["kanika", "ghuguni", "kodo-khechedi"]),
            makeSingle("organic-sambar-powder", "Organic Sambar Powder", "masala-blends", "Sambar Powder", 145, "200 g", "Roasted lentil-and-spice sambar podi.", "Red chillies, coriander, dals and fenugreek roasted and ground for a fragrant, balanced sambar.", "Coriander, red chilli, toor dal, chana dal, fenugreek, cumin, black pepper, turmeric, curry leaves.", n("340 kcal", "14 g"), ["Vegan", "Gluten-free"], disc: 10, recipes: ["dalma", "ghuguni"]),
            makeSingle("organic-chana-masala", "Organic Chana Masala", "masala-blends", "Chana Masala", 135, "100 g", "Tangy chole & ghuguni spice blend.", "A tangy, dark blend with dried pomegranate seeds, black salt and roasted spices for chole and ghuguni.", "Coriander, cumin, dried pomegranate, black salt, dried mango, red chilli, black pepper, cinnamon, cloves.", n("320 kcal", "12 g"), ["Vegan", "Gluten-free"], disc: 10, recipes: ["ghuguni", "chenchudi"]),
            makeSingle("organic-chaat-masala", "Organic Chaat Masala", "masala-blends", "Chaat Masala", 115, "100 g", "Zesty sprinkle for mudhi mishrana & fruits.", "Dried mango, black salt, roasted cumin and pepper — the tangy sprinkle every mudhi mishrana and fruit bowl needs.", "Dried mango, black salt, cumin, coriander, black pepper, dried ginger, ajwain, red chilli.", n("290 kcal", "10 g"), ["Vegan", "Gluten-free"], disc: 12, recipes: ["mudhi-mishrana", "palli-chatani"]),
            makeSingle("organic-moringa-powder", "Organic Moringa Leaf Powder", "wellness-foods", "Moringa Powder", 295, "200 g", "Shade-dried drumstick leaf powder.", "Moringa (sajana) leaves shade-dried and ground to a deep green powder. Stir a teaspoon into moringa rasa, dal or smoothies.", "100% moringa (drumstick) leaf powder.", n("205 kcal", "27 g", "19 g"), ["Vegan", "Gluten-free"], offer: true, recipes: ["moringa-rasa", "chenchudi"]),
            makeSingle("organic-amla-powder", "Organic Amla Powder", "wellness-foods", "Amla Powder", 195, "200 g", "Sun-dried Indian gooseberry powder.", "Tart amla (anla) fruit dried and ground. Traditionally used for tangy amla chatani or stirred into warm water.", "100% amla (Indian gooseberry) powder.", n("300 kcal", "4 g", "22 g"), ["Vegan", "Gluten-free"], disc: 10, recipes: ["amla-chatani", "chatua-pana", "tomato-khata"]),
            makeSingle("organic-wheatgrass-powder", "Organic Wheatgrass Powder", "wellness-foods", "Wheatgrass Powder", 345, "200 g", "Young wheatgrass, low-temperature dried.", "Tender wheatgrass harvested young and dried gently to keep its bright colour. Blend into juices and smoothies.", "100% wheatgrass powder.", n("312 kcal", "25 g", "29 g"), ["Vegan", "Gluten-free"], disc: 5, isNew: true, recipes: ["moringa-rasa", "chatua-pana"]),
            makeSingle("organic-ashwagandha-powder", "Organic Ashwagandha Root Powder", "wellness-foods", "Ashwagandha Powder", 325, "200 g", "Traditional root powder for warm milk.", "Finely ground ashwagandha root, traditionally stirred into warm milk with a little jaggery as ashwa pana.", "100% ashwagandha root powder.", n("245 kcal", "4 g", "32 g"), ["Vegan", "Gluten-free"], disc: 5, recipes: ["ashwa-pana"])
        ]
    }()

    private static let singlesBySlug: [String: Product] = Dictionary(uniqueKeysWithValues: singlesList.map { ($0.slug, $0) })

    private static func buildCombo(
        index: Int,
        slug: String,
        name: String,
        discountPct: Int,
        memberSlugs: [String],
        short: String,
        desc: String
    ) -> Product {
        let members = memberSlugs.compactMap { singlesBySlug[$0] }
        let itemsTotal = members.reduce(0) { $0 + $1.effectivePrice }
        let comboPrice = Int((Double(itemsTotal) * Double(100 - discountPct) / 100.0).rounded())
        let savings = max(0, itemsTotal - comboPrice)
        let contentsLabel = members.map { "\($0.name) (\($0.packSize))" }.joined(separator: ", ")
        let commonDietary: [String] = {
            guard let first = members.first else { return [] }
            return members.dropFirst().reduce(Set(first.dietary)) { $0.intersection($1.dietary) }.sorted()
        }()
        return Product(
            slug: slug,
            sku: String(format: "AN-CMB-%03d", index),
            name: name,
            odiaName: "",
            category: "combos",
            subcategory: "Combo Box",
            price: comboPrice,
            mrp: itemsTotal,
            packSize: "\(members.count) products",
            netQuantity: contentsLabel,
            imageSubpath: brandPhoto(slug),
            shortDescription: short,
            description: desc,
            ingredients: members.map { "\($0.name) — \($0.ingredients)" }.joined(separator: "; "),
            storage: "Store each pouch in an airtight container in a cool, dry place.",
            shelfLife: "See individual products",
            countryOfOrigin: "India",
            originRegion: "Odisha",
            dietary: commonDietary,
            nutrition: [
                NutritionEntry(label: "Items", value: "\(members.count) products"),
                NutritionEntry(label: "You save", value: formatINR(savings))
            ],
            variants: [],
            isCombo: true,
            isNew: false,
            topSellerRank: nil,
            isTodaysDeal: false,
            dealPrice: nil,
            dealBadge: "",
            searchKeywords: "\(name) combo bundle box \(members.map { $0.name }.joined(separator: " "))".lowercased()
        )
    }

    static let combos: [Product] = [
        buildCombo(
            index: 1,
            slug: "millet-starter-box",
            name: "Millet Starter Box",
            discountPct: 15,
            memberSlugs: ["organic-ragi-whole", "organic-foxtail-millet", "organic-kodo-millet", "organic-jowar-flour"],
            short: "Four everyday millets to start your switch.",
            desc: "Everything you need to start cooking with millets — whole ragi, foxtail, kodo and soft jowar flour. Enough for a fortnight of rotis, pulao and khichdi."
        ),
        buildCombo(
            index: 2,
            slug: "super-seeds-box",
            name: "Super Seeds Box",
            discountPct: 15,
            memberSlugs: ["organic-chia-seeds", "organic-flax-seeds", "organic-pumpkin-seeds", "organic-sunflower-seeds", "organic-white-sesame-seeds"],
            short: "Five seeds for bowls, rotis and snacking.",
            desc: "Chia, flax, pumpkin, sunflower and white sesame — a seed pantry in one box. Sprinkle, soak, roast or grind."
        ),
        buildCombo(
            index: 3,
            slug: "healthy-breakfast-box",
            name: "Healthy Breakfast Box",
            discountPct: 18,
            memberSlugs: ["organic-rolled-oats", "organic-millet-dalia", "organic-ragi-porridge-mix", "organic-jaggery-powder", "organic-seed-mix"],
            short: "A week of wholesome mornings, sorted.",
            desc: "Rolled oats, millet dalia, sprouted ragi porridge mix, jaggery powder and a roasted seed mix — rotate them through the week for breakfast without the rush."
        ),
        buildCombo(
            index: 4,
            slug: "organic-kitchen-essentials",
            name: "Organic Kitchen Essentials",
            discountPct: 12,
            memberSlugs: ["organic-turmeric-powder", "organic-cumin-seeds", "organic-coriander-powder", "cold-pressed-mustard-oil", "organic-moong-dal"],
            short: "The five things every Indian kitchen opens daily.",
            desc: "Turmeric, whole cumin, coriander powder, cold-pressed mustard oil and moong dal — restock the essentials in one go and save."
        )
    ]

    static let allProducts: [Product] = singlesList + combos

    private static let bySlug: [String: Product] = Dictionary(uniqueKeysWithValues: allProducts.map { ($0.slug, $0) })

    static let popularSearches: [String] = [
        "Ragi", "Mustard Oil", "Moong Dal", "Sesame Oil", "Turmeric"
    ]

    static let allDietaryTags: [String] = [
        "Gluten-free", "High Protein", "High Fibre", "Vegan", "No Added Sugar"
    ]

    static func category(for slug: String) -> ProductCategory? {
        categories.first { $0.slug == slug }
    }

    static func categoryLabel(for slug: String) -> String {
        category(for: slug)?.shortName ?? slug
    }

    static func product(for slug: String) -> Product? {
        bySlug[slug]
    }

    static func todaysDeals() -> [Product] {
        allProducts.filter { $0.isTodaysDeal }
    }

    static func bestSellers() -> [Product] {
        allProducts
            .filter { !$0.isCombo && $0.topSellerRank != nil }
            .sorted { ($0.topSellerRank ?? Int.MAX_VALUE) < ($1.topSellerRank ?? Int.MAX_VALUE) }
    }

    static func featuredOdishaStaples() -> [Product] {
        let prioritySlugs = [
            "cold-pressed-sesame-oil",
            "organic-ragi-whole",
            "organic-foxtail-millet",
            "organic-moong-dal",
            "organic-turmeric-powder",
            "cold-pressed-mustard-oil",
            "organic-ragi-flour",
            "organic-little-millet"
        ]
        var result = prioritySlugs.compactMap { bySlug[$0] }
        let pickedSlugs = Set(result.map { $0.slug })
        let extra = allProducts.filter {
            !$0.isCombo && ($0.originRegion?.localizedCaseInsensitiveContains("Odisha") == true) && !pickedSlugs.contains($0.slug)
        }
        result.append(contentsOf: extra)
        return Array(result.prefix(8))
    }

    static func boxEligibleProducts() -> [Product] {
        allProducts
            .filter { BoxDiscountEngine.isEligible(categorySlug: $0.category) }
            .sorted {
                let lhsRank = $0.topSellerRank ?? Int.MAX_VALUE
                let rhsRank = $1.topSellerRank ?? Int.MAX_VALUE
                if lhsRank != rhsRank { return lhsRank < rhsRank }
                return $0.name < $1.name
            }
    }

    static func count(forCategory categorySlug: String) -> Int {
        allProducts.filter { $0.category == categorySlug }.count
    }

    static func relatedProducts(to product: Product) -> [Product] {
        Array(allProducts.filter { $0.slug != product.slug && $0.category == product.category }.prefix(6))
    }

    static func filterProducts(_ filter: ProductFilter) -> [Product] {
        let q = filter.query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let filtered = allProducts.filter { product in
            let matchesCategory = (filter.categorySlug == nil || filter.categorySlug?.isEmpty == true) || product.category == filter.categorySlug
            let matchesDiet = filter.dietaryTags.isEmpty || filter.dietaryTags.allSatisfy { tag in
                product.dietary.contains { $0.caseInsensitiveCompare(tag) == .orderedSame }
            }
            let matchesPrice = product.effectivePrice >= filter.minPrice && product.effectivePrice <= filter.maxPrice
            let matchesDiscount = product.discountPct >= filter.minDiscountPct
            let matchesDeals = !filter.onlyDeals || product.isTodaysDeal
            let matchesNew = !filter.onlyNew || product.isNew
            let matchesMulti = !filter.onlyMultiPack || product.variants.count > 1
            let matchesCombo = !filter.onlyCombos || product.isCombo
            let matchesQuery = q.isEmpty ||
                product.name.lowercased().contains(q) ||
                product.odiaName.lowercased().contains(q) ||
                product.ingredients.lowercased().contains(q) ||
                (product.originRegion?.lowercased().contains(q) ?? false) ||
                product.subcategory.lowercased().contains(q) ||
                product.searchKeywords.contains(q)
            return matchesCategory && matchesDiet && matchesPrice && matchesDiscount &&
                matchesDeals && matchesNew && matchesMulti && matchesCombo && matchesQuery
        }

        switch filter.sortBy {
        case "price_asc":
            return filtered.sorted { $0.effectivePrice < $1.effectivePrice }
        case "price_desc":
            return filtered.sorted { $0.effectivePrice > $1.effectivePrice }
        case "discount":
            return filtered.sorted { $0.discountPct > $1.discountPct }
        case "newest":
            return filtered.sorted {
                if $0.isNew != $1.isNew { return $0.isNew && !$1.isNew }
                return $0.name < $1.name
            }
        case "name_asc":
            return filtered.sorted { $0.name < $1.name }
        default:
            return filtered.sorted {
                let lhsRank = $0.topSellerRank ?? Int.MAX_VALUE
                let rhsRank = $1.topSellerRank ?? Int.MAX_VALUE
                if lhsRank != rhsRank { return lhsRank < rhsRank }
                if $0.isTodaysDeal != $1.isTodaysDeal { return $0.isTodaysDeal && !$1.isTodaysDeal }
                return $0.name < $1.name
            }
        }
    }
}