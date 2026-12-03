package com.aaharnest.app.data

import kotlin.math.roundToInt

object CatalogData {

    const val FREE_SHIPPING_THRESHOLD = 499
    const val STANDARD_SHIPPING_FEE = 49

    private const val LAUNCH_PCT = 20

    private fun brandPhoto(slug: String) = "file:///android_asset/brand_photos/$slug.webp"
    private fun mobileAsset(name: String) = "file:///android_asset/m/$name"

    val categories: List<Category> = listOf(
        Category("organic-millets-grains", "Organic Millets & Grains", "Ragi, foxtail, kodo, bajra, jowar and heritage rices.", mobileAsset("cc_millets-400.webp"), "Millets & Grains"),
        Category("organic-pulses-dals", "Organic Pulses & Dals", "Everyday dals, whole beans and chickpeas.", mobileAsset("cc_dals-400.webp"), "Pulses & Dals"),
        Category("organic-super-seeds", "Organic Super Seeds", "Chia, flax, pumpkin, sunflower and more.", mobileAsset("cc_seeds-400.webp"), "Super Seeds"),
        Category("organic-spices", "Organic Spices", "Whole and ground single-origin spices.", mobileAsset("cc_spices-400.webp"), "Spices"),
        Category("cold-pressed-oils", "Organic Cold-Pressed Oils", "Wood-pressed cooking oils in glass.", mobileAsset("cc_oils-400.webp"), "Cold-Pressed Oils"),
        Category("natural-sweeteners", "Natural Sweeteners", "Jaggery, coconut sugar and date sugar.", mobileAsset("cc_sweeteners-400.webp"), "Sweeteners"),
        Category("organic-tea", "Organic Tea", "Loose-leaf and herbal teas.", mobileAsset("cc_tea-400.webp"), "Tea"),
        Category("organic-nuts", "Organic Nuts", "Almonds, walnuts, cashews and peanuts.", mobileAsset("cc_nuts-400.webp"), "Nuts"),
        Category("organic-flours", "Organic Flours", "Stone-ground millet and pulse flours.", mobileAsset("cc_flours-400.webp"), "Flours"),
        Category("organic-breakfast", "Organic Breakfast", "Oats, dalia, porridge mixes, poha and sattu.", mobileAsset("cc_breakfast-400.webp"), "Breakfast"),
        Category("healthy-snacks", "Healthy Organic Snacks", "Millet cookies, makhana, roasted chana and seed mixes.", mobileAsset("cc_snacks-400.webp"), "Snacks"),
        Category("coconut-products", "Organic Coconut Products", "Desiccated coconut, coconut flour and chips.", mobileAsset("cc_coconut-400.webp"), "Coconut"),
        Category("masala-blends", "Organic Masala Blends", "Small-batch garam masala, sambar and chaat masalas.", mobileAsset("cc_masala-400.webp"), "Masala Blends"),
        Category("wellness-foods", "Organic Wellness Foods", "Moringa, amla, wheatgrass and ashwagandha powders.", mobileAsset("cc_wellness-400.webp"), "Wellness"),
        Category("combos", "Combo Boxes", "Curated bundles that save more than buying separately.", mobileAsset("cc_combos-400.webp"), "Combo Boxes")
    )

    val categoryFilterGroups: Map<String, Set<String>> = mapOf(
        "grains" to setOf("organic-millets-grains", "organic-pulses-dals", "organic-flours", "organic-breakfast"),
        "oils" to setOf("cold-pressed-oils", "coconut-products", "organic-nuts", "organic-super-seeds"),
        "spices" to setOf("organic-spices", "masala-blends", "wellness-foods"),
        "traditional" to setOf("organic-millets-grains", "natural-sweeteners", "combos", "cold-pressed-oils"),
        "snacks_tea" to setOf("healthy-snacks", "organic-tea", "organic-nuts", "organic-breakfast")
    )

    private val odiaNames = mapOf(
        "organic-ragi-whole" to "Mandia", "organic-foxtail-millet" to "Kangu",
        "organic-little-millet" to "Suan", "organic-kodo-millet" to "Kodua",
        "organic-barnyard-millet" to "Khira", "organic-bajra" to "Bajra",
        "organic-jowar" to "Juar", "organic-brown-rice" to "Chamua Chaula",
        "organic-red-rice" to "Rakta Chaula", "organic-quinoa" to "Quinoa",
        "organic-moong-dal" to "Muga Dali", "organic-whole-green-moong" to "Sabuta Muga",
        "organic-masoor-dal" to "Masur Dali", "organic-toor-dal" to "Harada Dali",
        "organic-chana-dal" to "Buta Dali", "organic-urad-dal-whole" to "Sabuta Biri",
        "organic-kabuli-chana" to "Kabuli Buta", "organic-rajma" to "Rakta Rajma",
        "organic-kala-chana" to "Kala Buta",
        "organic-chia-seeds" to "Chia Munji", "organic-flax-seeds" to "Tisi",
        "organic-pumpkin-seeds" to "Kakharu Munji", "organic-sunflower-seeds" to "Suryamukhi Munji",
        "organic-white-sesame-seeds" to "Rasi (Till)", "organic-watermelon-seeds" to "Tarbuja Munji",
        "organic-basil-seeds" to "Tulasi Munji (Sabja)",
        "organic-turmeric-powder" to "Haladi Guda", "organic-black-pepper-whole" to "Golmaricha",
        "organic-cumin-seeds" to "Jeera", "organic-coriander-powder" to "Dhania Guda",
        "organic-fennel-seeds" to "Pan Mahuri", "organic-fenugreek-seeds" to "Methi",
        "organic-green-cardamom" to "Alaichi", "organic-cinnamon-sticks" to "Dalchini",
        "organic-cloves" to "Labanga", "organic-red-chilli-powder" to "Lanka Guda",
        "cold-pressed-mustard-oil" to "Sorisha Tela", "cold-pressed-groundnut-oil" to "China Badam Tela",
        "cold-pressed-sesame-oil" to "Rasi Tela", "cold-pressed-coconut-oil" to "Nadia Tela",
        "cold-pressed-sunflower-oil" to "Suryamukhi Tela",
        "organic-jaggery-block" to "Guda", "organic-jaggery-powder" to "Guda Churna",
        "organic-coconut-sugar" to "Nadia Chini", "organic-date-sugar" to "Khajura Chini",
        "organic-green-tea" to "Sabuja Cha", "organic-tulsi-tea" to "Tulasi Cha",
        "organic-masala-chai" to "Masala Cha", "organic-darjeeling-tea" to "Darjeeling Cha",
        "organic-almonds" to "Badam", "organic-walnuts" to "Akhrota",
        "organic-cashews" to "Kaju", "organic-peanuts" to "China Badam",
        "organic-ragi-flour" to "Mandia Pithau", "organic-jowar-flour" to "Juar Pithau",
        "organic-bajra-flour" to "Bajra Pithau", "organic-besan" to "Buta Pithau (Besan)",
        "organic-multigrain-flour" to "Mishrita Atta", "organic-buckwheat-flour" to "Kuttu Pithau",
        "organic-rolled-oats" to "Oats", "organic-millet-dalia" to "Milet Dalia",
        "organic-ragi-porridge-mix" to "Mandia Jau", "organic-muesli" to "Muesli",
        "organic-poha" to "Chuda", "organic-sattu" to "Chatua",
        "organic-ragi-cookies" to "Mandia Biscuit", "organic-millet-cookies" to "Milet Biscuit",
        "organic-roasted-makhana" to "Bhuja Makhana", "organic-roasted-chana" to "Bhuja Buta",
        "organic-seed-mix" to "Munji Mishrana", "organic-millet-puffs" to "Milet Mudhi",
        "organic-desiccated-coconut" to "Suka Nadia", "organic-coconut-flour" to "Nadia Pithau",
        "organic-coconut-chips" to "Nadia Chips",
        "organic-garam-masala" to "Garam Masala", "organic-sambar-powder" to "Sambar Guda",
        "organic-chana-masala" to "Chole Masala", "organic-chaat-masala" to "Chaat Masala",
        "organic-moringa-powder" to "Sajana Patra Churna", "organic-amla-powder" to "Anla Churna",
        "organic-wheatgrass-powder" to "Wheatgrass Churna", "organic-ashwagandha-powder" to "Aswagandha Churna"
    )

    private data class VariantSpec(val pack: String, val mult: Double, val bulkDiscountPct: Int)

    private val variantSpecs: Map<String, List<VariantSpec>> = mapOf(
        "organic-ragi-whole" to listOf(VariantSpec("500 g", 0.5, 0), VariantSpec("2 kg", 2.0, 6)),
        "organic-foxtail-millet" to listOf(VariantSpec("250 g", 0.5, 0), VariantSpec("1 kg", 2.0, 6)),
        "organic-bajra" to listOf(VariantSpec("500 g", 0.5, 0), VariantSpec("5 kg", 5.0, 10)),
        "organic-jowar" to listOf(VariantSpec("500 g", 0.5, 0), VariantSpec("5 kg", 5.0, 10)),
        "organic-moong-dal" to listOf(VariantSpec("500 g", 0.5, 0), VariantSpec("2 kg", 2.0, 6)),
        "organic-toor-dal" to listOf(VariantSpec("500 g", 0.5, 0), VariantSpec("2 kg", 2.0, 6)),
        "organic-chia-seeds" to listOf(VariantSpec("100 g", 0.4, 0), VariantSpec("500 g", 2.0, 8)),
        "organic-turmeric-powder" to listOf(VariantSpec("100 g", 0.5, 0), VariantSpec("500 g", 2.5, 8)),
        "organic-ragi-flour" to listOf(VariantSpec("500 g", 0.5, 0), VariantSpec("2 kg", 2.0, 6)),
        "organic-rolled-oats" to listOf(VariantSpec("500 g", 0.5, 0), VariantSpec("2 kg", 2.0, 6)),
        "cold-pressed-mustard-oil" to listOf(VariantSpec("500 ml", 0.5, 0), VariantSpec("2 L", 2.0, 7)),
        "cold-pressed-coconut-oil" to listOf(VariantSpec("1 L", 2.0, 7)),
        "organic-almonds" to listOf(VariantSpec("250 g", 0.5, 0), VariantSpec("1 kg", 2.0, 8)),
        "organic-cashews" to listOf(VariantSpec("250 g", 0.5, 0))
    )

    private val catCodes = mapOf(
        "organic-millets-grains" to "MLT", "organic-pulses-dals" to "PUL", "organic-super-seeds" to "SED",
        "organic-spices" to "SPC", "cold-pressed-oils" to "OIL", "natural-sweeteners" to "SWT",
        "organic-tea" to "TEA", "organic-nuts" to "NUT", "organic-flours" to "FLR",
        "organic-breakfast" to "BRK", "healthy-snacks" to "SNK", "coconut-products" to "COC",
        "masala-blends" to "MSB", "wellness-foods" to "WEL", "combos" to "CMB"
    )

    private fun priceFromMrp(mrp: Int, discPct: Int): Int {
        if (discPct <= 0) return mrp
        return (mrp * (100 - discPct) / 100.0).roundToInt()
    }

    private fun n(
        energy: String,
        protein: String? = null,
        fibre: String? = null,
        fat: String? = null,
        carbs: String? = null
    ): List<NutritionEntry> = buildList {
        add(NutritionEntry("Energy", energy))
        if (protein != null) add(NutritionEntry("Protein", protein))
        if (fibre != null) add(NutritionEntry("Fibre", fibre))
        if (fat != null) add(NutritionEntry("Fat", fat))
        if (carbs != null) add(NutritionEntry("Carbs", carbs))
    }

    private val skuCounters = mutableMapOf<String, Int>()

    private fun single(
        slug: String,
        name: String,
        cat: String,
        sub: String,
        mrp: Int,
        pack: String,
        short: String,
        desc: String,
        ingredients: String,
        nutrition: List<NutritionEntry>,
        dietary: List<String>,
        disc: Int = 0,
        offer: Boolean = false,
        top: Int? = null,
        isNew: Boolean = false,
        region: String? = "Odisha",
        shelf: String = "12 months from packing",
        recipes: List<String> = emptyList(),
        dealPct: Int? = null,
        dealBadge: String = ""
    ): Product {
        val count = (skuCounters[cat] ?: 0) + 1
        skuCounters[cat] = count
        val sku = "AN-${catCodes[cat] ?: "PRD"}-${count.toString().padStart(3, '0')}"
        val effectiveDisc = if (offer) LAUNCH_PCT else disc
        val price = priceFromMrp(mrp, effectiveDisc)
        val odia = odiaNames[slug].orEmpty()
        val dealPriceVal = dealPct?.let { priceFromMrp(mrp, it) }

        val extras = variantSpecs[slug].orEmpty().map { spec ->
            val vMrp = ((mrp * spec.mult * (100 - spec.bulkDiscountPct) / 100.0) / 5.0).roundToInt() * 5
            val vPrice = priceFromMrp(vMrp, effectiveDisc)
            val suffix = spec.pack.lowercase().replace(" ", "")
            PackVariant(slug = "$slug-$suffix", packSize = spec.pack, price = vPrice, mrp = vMrp)
        }
        val allVariants = if (extras.isNotEmpty()) {
            listOf(PackVariant(slug = slug, packSize = pack, price = dealPriceVal ?: price, mrp = mrp)) + extras
        } else {
            emptyList()
        }

        return Product(
            slug = slug,
            sku = sku,
            name = name,
            odiaName = odia,
            category = cat,
            subcategory = sub,
            price = price,
            mrp = mrp,
            packSize = pack,
            netQuantity = pack,
            imageUri = brandPhoto(slug),
            shortDescription = short,
            description = desc,
            ingredients = ingredients,
            shelfLife = shelf,
            originRegion = region,
            dietary = dietary,
            nutrition = nutrition,
            recipeSlugs = recipes,
            variants = allVariants,
            isCombo = false,
            isNew = isNew,
            topSellerRank = top,
            isTodaysDeal = dealPct != null,
            dealPrice = dealPriceVal,
            dealBadge = dealBadge,
            searchKeywords = listOf(name, sub, odia, cat.replace('-', ' '), short).joinToString(" ").lowercase()
        )
    }

    private val VG = "Vegan"
    private val GF = "Gluten-free"
    private val HP = "High Protein"
    private val HF = "High Fibre"
    private val NS = "No Added Sugar"

    private val singlesList: List<Product> = listOf(
        // MILLETS & GRAINS
        single("organic-ragi-whole", "Organic Ragi (Finger Millet)", "organic-millets-grains", "Ragi", 165, "1 kg",
            "Whole finger millet for malting, sprouting and porridge.",
            "Whole ragi grain that you can sprout, roast or mill at home. A traditional staple with a nutty, earthy flavour that suits porridge, laddoos and malted drinks.",
            "100% whole finger millet (ragi).", n("328 kcal", "7 g", "11 g"), listOf(VG, GF, HF), disc = 10, recipes = listOf("mandia-manda", "mandia-ambili")),
        single("organic-foxtail-millet", "Organic Foxtail Millet", "organic-millets-grains", "Foxtail Millet", 160, "500 g",
            "Light, quick-cooking millet — a natural rice swap.",
            "Foxtail millet cooks in about 15 minutes and works beautifully in pulao, upma, khichdi and lemon rice. Mild in taste and naturally gluten-free.",
            "100% foxtail millet.", n("331 kcal", "12 g", "8 g"), listOf(VG, GF, HF), offer = true, top = 1, recipes = listOf("kodo-khechedi", "dahi-pakhala")),
        single("organic-kodo-millet", "Organic Kodo Millet", "organic-millets-grains", "Kodo Millet", 170, "500 g",
            "Fibre-rich millet with a soft, fluffy texture.",
            "Kodo millet turns soft and fluffy when cooked and makes a comforting khichdi, pongal or millet rice. One of the hardier traditional grains of central India.",
            "100% kodo millet.", n("353 kcal", "8 g", "9 g"), listOf(VG, GF, HF), offer = true, recipes = listOf("kodo-khechedi", "chenchudi")),
        single("organic-little-millet", "Organic Little Millet", "organic-millets-grains", "Little Millet", 165, "500 g",
            "Tiny, versatile millet for khichdi and pongal.",
            "Little millet is small in size but quick to cook and tender on the plate. Use it wherever you would use rice — pongal or a simple millet-dal bowl.",
            "100% little millet.", n("329 kcal", "10 g", "8 g"), listOf(VG, GF), disc = 8, recipes = listOf("kodo-khechedi", "dahi-pakhala")),
        single("organic-barnyard-millet", "Organic Barnyard Millet", "organic-millets-grains", "Barnyard Millet", 175, "500 g",
            "Fasting-friendly, fast-cooking millet.",
            "Barnyard millet (sanwa) is popular for vrat cooking and light weekday meals. It cooks fast, has a gentle flavour and pairs well with curd and vegetables.",
            "100% barnyard millet.", n("300 kcal", "11 g", "10 g"), listOf(VG, GF, HF), disc = 5, recipes = listOf("kodo-khechedi", "dahi-pakhala")),
        single("organic-bajra", "Organic Bajra (Pearl Millet)", "organic-millets-grains", "Bajra", 110, "1 kg",
            "Hearty pearl millet for rotis and winter khichdi.",
            "Whole bajra grain for home milling, khichdi and bajra-rice. A warming staple with a robust, slightly sweet flavour.",
            "100% pearl millet (bajra).", n("347 kcal", "11 g", "11 g"), listOf(VG, GF, HF), disc = 10, recipes = listOf("kodo-khechedi", "mandia-manda")),
        single("organic-jowar", "Organic Jowar (Sorghum)", "organic-millets-grains", "Jowar", 105, "1 kg",
            "Pearly white sorghum for rotis, pops and salads.",
            "Whole jowar grain — mill it for soft bhakri, pop it as a snack or cook it like a hearty grain salad. Mild and slightly sweet.",
            "100% sorghum (jowar).", n("349 kcal", "10 g", "10 g"), listOf(VG, GF, HF), disc = 12, recipes = listOf("kodo-khechedi", "chenchudi")),
        single("organic-brown-rice", "Organic Brown Rice", "organic-millets-grains", "Brown Rice", 150, "1 kg",
            "Unpolished rice that keeps its bran and germ.",
            "Wholegrain brown rice with a nutty, chewy bite. Soak for 30 minutes before cooking for a softer texture.",
            "100% unpolished brown rice.", n("362 kcal", "7 g", "4 g"), listOf(VG, GF), disc = 10, recipes = listOf("khechedi", "dahi-pakhala", "kanika")),
        single("organic-red-rice", "Organic Red Rice", "organic-millets-grains", "Red Rice", 185, "1 kg",
            "Heritage red rice with a rich, earthy flavour.",
            "Traditional unpolished red rice. Its bran gives it a reddish hue and a deeper flavour that suits kanji, pakhala and simple rice-and-curry meals.",
            "100% unpolished red rice.", n("356 kcal", "7 g", "3 g"), listOf(VG, GF), disc = 8, isNew = true, recipes = listOf("dahi-pakhala", "podo-pitha", "chakuli-pitha")),
        single("organic-quinoa", "Organic Quinoa", "organic-millets-grains", "Quinoa", 395, "500 g",
            "Fluffy white quinoa, Indian-grown.",
            "Light, fluffy quinoa that cooks in 15 minutes. Use it for khichdi, salads and grain bowls — rinse well before cooking.",
            "100% white quinoa.", n("368 kcal", "14 g", "7 g"), listOf(VG, GF, HP), disc = 10, isNew = true, recipes = listOf("kodo-khechedi", "dahi-pakhala")),

        // PULSES & DALS
        single("organic-moong-dal", "Organic Moong Dal (Split Yellow)", "organic-pulses-dals", "Moong Dal", 170, "1 kg",
            "Light, quick-cooking split yellow moong.",
            "Skinned and split green gram — the gentlest everyday dal. Cooks in minutes for khechedi, chilla batter and a light tadka dal.",
            "100% split yellow moong dal.", n("347 kcal", "24 g", "16 g"), listOf(VG, GF, HP), offer = true, top = 3, recipes = listOf("khechedi", "kodo-khechedi")),
        single("organic-whole-green-moong", "Organic Whole Green Moong", "organic-pulses-dals", "Whole Green Moong", 160, "1 kg",
            "Whole green gram for sprouts and sabzi.",
            "Whole moong beans that sprout easily overnight. Cook them into a hearty sabut moong dal or use sprouts in salads and chaat.",
            "100% whole green moong.", n("347 kcal", "24 g", "16 g"), listOf(VG, GF, HP, HF), disc = 10, recipes = listOf("ghuguni", "dalma")),
        single("organic-masoor-dal", "Organic Masoor Dal", "organic-pulses-dals", "Masoor Dal", 150, "1 kg",
            "Quick-cooking red lentils.",
            "Split red lentils that cook fast and turn soft and comforting — ideal for everyday dal, soups and lentil-based curries.",
            "100% split masoor dal.", n("352 kcal", "25 g", "11 g"), listOf(VG, GF, HP), disc = 10, recipes = listOf("dalma", "khechedi")),
        single("organic-toor-dal", "Organic Toor Dal", "organic-pulses-dals", "Toor Dal", 195, "1 kg",
            "Golden pigeon peas for dalma and dal fry.",
            "Unpolished toor (arhar) dal — the backbone of Odia dalma, sambar and dal tadka. Pressure-cook with a pinch of turmeric for a creamy finish.",
            "100% split pigeon peas (toor dal).", n("343 kcal", "22 g", "15 g"), listOf(VG, GF, HP), disc = 8, recipes = listOf("dalma", "khechedi")),
        single("organic-chana-dal", "Organic Chana Dal", "organic-pulses-dals", "Chana Dal", 145, "1 kg",
            "Split Bengal gram for dals and tempering.",
            "Nutty, hearty chana dal for dal fry, dhokla batter and crunchy tempering. Soak for an hour to shorten cooking time.",
            "100% split Bengal gram.", n("364 kcal", "22 g", "12 g"), listOf(VG, GF, HP), disc = 10, recipes = listOf("dalma", "chenchudi")),
        single("organic-urad-dal-whole", "Organic Urad Dal (Whole Black)", "organic-pulses-dals", "Whole Urad", 190, "1 kg",
            "Whole black gram for biri bara and pitha batter.",
            "Whole black urad with its skin on — ideal for traditional Odia biri bara, chakuli pitha, enduri pitha and slow-cooked dals.",
            "100% whole black urad.", n("341 kcal", "25 g", "18 g"), listOf(VG, GF, HP, HF), disc = 8, recipes = listOf("biri-bara", "chakuli-pitha", "enduri-pitha", "podo-pitha")),
        single("organic-kabuli-chana", "Organic Kabuli Chana", "organic-pulses-dals", "Kabuli Chana", 185, "1 kg",
            "Large, creamy chickpeas for chole and ghuguni.",
            "Plump kabuli chana that cook up buttery after an overnight soak. Perfect for ghuguni, chole, salads and homemade hummus.",
            "100% kabuli chana (chickpeas).", n("364 kcal", "19 g", "17 g"), listOf(VG, GF, HP, HF), disc = 10, recipes = listOf("ghuguni", "chenchudi")),
        single("organic-rajma", "Organic Rajma (Red Kidney Beans)", "organic-pulses-dals", "Rajma", 210, "1 kg",
            "Red kidney beans for a classic rajma-chawal.",
            "Deep red kidney beans that hold their shape and turn creamy inside. Soak overnight and simmer slowly for a hearty curry.",
            "100% red kidney beans.", n("333 kcal", "24 g", "25 g"), listOf(VG, GF, HP, HF), disc = 5, recipes = listOf("dalma", "ghuguni")),
        single("organic-kala-chana", "Organic Kala Chana", "organic-pulses-dals", "Kala Chana", 150, "1 kg",
            "Small dark chickpeas for sundal and ghuguni.",
            "Nutty kala chana for ghuguni, sundal and chaat. Soak overnight; the cooking water makes a flavourful base for curries.",
            "100% kala chana (black chickpeas).", n("360 kcal", "20 g", "17 g"), listOf(VG, GF, HP, HF), disc = 10, isNew = true, recipes = listOf("ghuguni", "chenchudi")),

        // SUPER SEEDS
        single("organic-chia-seeds", "Organic Chia Seeds", "organic-super-seeds", "Chia", 265, "250 g",
            "Fibre-rich black chia for puddings and drinks.",
            "Chia seeds that swell into a gel when soaked — stir into overnight oats, chatua pana, puddings and smoothies.",
            "100% chia seeds.", n("486 kcal", "17 g", "34 g"), listOf(VG, GF, HF), offer = true, top = 6, recipes = listOf("chatua-pana", "mudhi-mishrana")),
        single("organic-flax-seeds", "Organic Flax Seeds", "organic-super-seeds", "Flax", 135, "250 g",
            "Golden-brown flax for roasting and grinding.",
            "Roast lightly and grind for a nutty chutney powder, or add to rotis, smoothies and dosa batter.",
            "100% flax seeds (alsi).", n("534 kcal", "18 g", "27 g"), listOf(VG, GF, HF), offer = true, recipes = listOf("mudhi-mishrana", "palli-chatani")),
        single("organic-pumpkin-seeds", "Organic Pumpkin Seeds", "organic-super-seeds", "Pumpkin Seeds", 245, "250 g",
            "Green shelled pepitas for snacking and salads.",
            "Mild, crunchy pumpkin seeds. Toast them lightly and sprinkle on salads, bowls, chaat and porridge.",
            "100% shelled pumpkin seeds.", n("559 kcal", "30 g", "6 g"), listOf(VG, GF, HP), disc = 10, recipes = listOf("mudhi-mishrana", "chuda-ghasa")),
        single("organic-sunflower-seeds", "Organic Sunflower Seeds", "organic-super-seeds", "Sunflower Seeds", 165, "250 g",
            "Shelled sunflower kernels, mild and buttery.",
            "Soft, buttery sunflower kernels for trail mixes, granola, salads and baking.",
            "100% shelled sunflower seeds.", n("584 kcal", "21 g", "9 g"), listOf(VG, GF, HP), disc = 10, recipes = listOf("mudhi-mishrana", "chuda-ghasa")),
        single("organic-white-sesame-seeds", "Organic White Sesame Seeds", "organic-super-seeds", "Sesame", 125, "250 g",
            "Hulled white til for arisa pitha and ladoos.",
            "Clean, hulled white sesame for til nadia ladoos, arisa pitha coating, chikki and tempering vegetables.",
            "100% hulled white sesame.", n("573 kcal", "18 g", "12 g"), listOf(VG, GF), disc = 8, recipes = listOf("til-nadia-ladoo", "arisa-pitha")),
        single("organic-watermelon-seeds", "Organic Watermelon Seeds (Magaz)", "organic-super-seeds", "Watermelon Seeds", 215, "250 g",
            "Shelled magaz for gravies and snacking.",
            "Soft white watermelon seeds used in rich gravies, sweets and mithai, or simply roasted as a snack.",
            "100% shelled watermelon seeds.", n("557 kcal", "28 g", "4 g"), listOf(VG, GF, HP), disc = 5, isNew = true, recipes = listOf("kanika", "nadia-ladoo")),
        single("organic-basil-seeds", "Organic Basil Seeds (Sabja)", "organic-super-seeds", "Basil Seeds", 145, "200 g",
            "Sabja seeds for pana and summer coolers.",
            "Tiny black sabja seeds that bloom in minutes. Classic in chatua pana, lemonade and summer sherbets.",
            "100% sweet basil (sabja) seeds.", n("442 kcal", "15 g", "22 g"), listOf(VG, GF, HF), disc = 5, isNew = true, recipes = listOf("chatua-pana")),

        // SPICES
        single("organic-turmeric-powder", "Organic Turmeric Powder", "organic-spices", "Turmeric", 110, "200 g",
            "Bright, aromatic single-origin haldi.",
            "Sun-dried and ground turmeric with a deep golden colour and warm aroma. A daily essential for dalma, besara and curries.",
            "100% turmeric (haldi).", n("312 kcal", "10 g"), listOf(VG, GF), offer = true, top = 4, recipes = listOf("besara", "dalma", "ghuguni")),
        single("organic-black-pepper-whole", "Organic Black Pepper (Whole)", "organic-spices", "Black Pepper", 220, "100 g",
            "Bold peppercorns — grind fresh.",
            "Sun-dried whole peppercorns with a sharp, woody heat. Grind fresh over biri bara batter, pana and herbal infusions.",
            "100% black peppercorns.", n("251 kcal", "10 g"), listOf(VG, GF), disc = 10, recipes = listOf("biri-bara", "chatua-pana", "tulasi-chaha")),
        single("organic-cumin-seeds", "Organic Cumin Seeds", "organic-spices", "Cumin", 115, "200 g",
            "Fragrant whole jeera for tempering.",
            "Whole cumin for tadka, bhaja masala in dalma and roasting into spice powders. Warm, earthy and essential.",
            "100% cumin seeds (jeera).", n("375 kcal", "18 g"), listOf(VG, GF), disc = 10, recipes = listOf("dalma", "khechedi", "ghuguni")),
        single("organic-coriander-powder", "Organic Coriander Powder", "organic-spices", "Coriander", 85, "200 g",
            "Freshly ground dhania powder.",
            "Mellow, citrusy coriander powder — the base of chenchudi, ghuguni and everyday Indian gravies.",
            "100% coriander seeds.", n("298 kcal", "12 g"), listOf(VG, GF), disc = 12, recipes = listOf("chenchudi", "ghuguni", "dalma")),
        single("organic-fennel-seeds", "Organic Fennel Seeds", "organic-spices", "Fennel", 120, "200 g",
            "Sweet green saunf for panch phutana.",
            "Sweet, aromatic fennel seeds for panch phutana tempering, kakara pitha dough, pickles and after-meal mukhwas.",
            "100% fennel seeds (saunf).", n("345 kcal", "16 g"), listOf(VG, GF), disc = 8, recipes = listOf("tomato-khata", "dalma", "badi-chura")),
        single("organic-fenugreek-seeds", "Organic Fenugreek Seeds", "organic-spices", "Fenugreek", 75, "200 g",
            "Methi dana for tempering and pickles.",
            "Amber fenugreek seeds — an essential component of Odia panch phutana tempering and pickles.",
            "100% fenugreek seeds (methi dana).", n("323 kcal", "23 g", "25 g"), listOf(VG, GF, HF), disc = 10, recipes = listOf("tomato-khata", "dalma", "chenchudi")),
        single("organic-green-cardamom", "Organic Green Cardamom", "organic-spices", "Cardamom", 395, "100 g",
            "Plump, fragrant elaichi pods.",
            "Whole green cardamom pods with an intense floral aroma. Crush for kanika, chhena poda, pithas and tulasi chaha.",
            "100% green cardamom.", n("311 kcal", "11 g"), listOf(VG, GF), disc = 5, recipes = listOf("kanika", "chhena-poda", "enduri-pitha", "tulasi-chaha")),
        single("organic-cinnamon-sticks", "Organic Cinnamon Sticks", "organic-spices", "Cinnamon", 165, "100 g",
            "True cinnamon bark (dalchini).",
            "Fragrant cinnamon bark for kanika, temple khechedi, masala chai and herbal infusions.",
            "100% cinnamon bark.", n("247 kcal", "4 g", "53 g"), listOf(VG, GF), disc = 8, recipes = listOf("kanika", "tulasi-chaha", "kodo-khechedi")),
        single("organic-cloves", "Organic Cloves", "organic-spices", "Cloves", 185, "100 g",
            "Whole laung with a deep, warm aroma.",
            "Oil-rich cloves for kanika, garam masala, chai and khechedi. Use sparingly — intensely aromatic.",
            "100% dried cloves.", n("274 kcal", "6 g"), listOf(VG, GF), disc = 8, recipes = listOf("kanika", "kodo-khechedi")),
        single("organic-red-chilli-powder", "Organic Red Chilli Powder", "organic-spices", "Red Chilli", 125, "200 g",
            "Medium-hot sun-dried chilli powder.",
            "Sun-dried chillies ground to a vibrant red powder with balanced heat and colour.",
            "100% red chilli.", n("282 kcal", "12 g"), listOf(VG, GF), disc = 10, recipes = listOf("chenchudi", "besara", "palli-chatani")),

        // COLD-PRESSED OILS
        single("cold-pressed-mustard-oil", "Cold-Pressed Mustard Oil", "cold-pressed-oils", "Mustard Oil", 320, "1 L",
            "Pungent kachi ghani mustard oil.",
            "Wood-pressed from whole mustard seeds, with the classic pungency that makes Odia dalma, besara, badi chura and mudhi mishrana sing.",
            "100% mustard seed oil.", n("900 kcal / 100 ml", fat = "100 g"), listOf(VG, GF), offer = true, top = 7, shelf = "9 months from packing", recipes = listOf("dalma", "besara", "mudhi-mishrana", "chenchudi")),
        single("cold-pressed-groundnut-oil", "Cold-Pressed Groundnut Oil", "cold-pressed-oils", "Groundnut Oil", 315, "1 L",
            "Nutty wood-pressed peanut oil.",
            "Traditional cold-pressed groundnut oil — a stable, everyday cooking oil with a gentle nutty aroma.",
            "100% groundnut (peanut) oil.", n("900 kcal / 100 ml", fat = "100 g"), listOf(VG, GF), disc = 10, shelf = "9 months from packing", recipes = listOf("kadali-manja-bara", "biri-bara")),
        single("cold-pressed-sesame-oil", "Cold-Pressed Sesame Oil", "cold-pressed-oils", "Sesame Oil", 365, "1 L",
            "Aromatic gingelly (til) oil.",
            "Cold-pressed sesame oil — rich and aromatic, ideal for traditional tempering, pickles and festive frying.",
            "100% sesame oil.", n("900 kcal / 100 ml", fat = "100 g"), listOf(VG, GF), disc = 10, shelf = "9 months from packing", recipes = listOf("til-nadia-ladoo", "arisa-pitha"), dealPct = 25, dealBadge = "Today Only"),
        single("cold-pressed-coconut-oil", "Cold-Pressed Coconut Oil", "cold-pressed-oils", "Coconut Oil", 295, "500 ml",
            "Clear virgin coconut oil.",
            "Cold-pressed from fresh coconut — clear, fragrant and solid in cooler weather. For pithas, baking and traditional cooking.",
            "100% coconut oil.", n("900 kcal / 100 ml", fat = "100 g"), listOf(VG, GF), disc = 8, shelf = "12 months from packing", recipes = listOf("mandia-manda", "kakara-pitha")),
        single("cold-pressed-sunflower-oil", "Cold-Pressed Sunflower Oil", "cold-pressed-oils", "Sunflower Oil", 285, "1 L",
            "Light, neutral sunflower oil.",
            "Light cold-pressed sunflower oil with a neutral taste — a versatile everyday oil for sautéing and shallow frying.",
            "100% sunflower oil.", n("900 kcal / 100 ml", fat = "100 g"), listOf(VG, GF), disc = 10, shelf = "9 months from packing", recipes = listOf("kadali-manja-bara", "biri-bara")),

        // NATURAL SWEETENERS
        single("organic-jaggery-block", "Organic Jaggery Block", "natural-sweeteners", "Jaggery", 110, "500 g",
            "Traditional unrefined cane gur.",
            "Chemical-free cane jaggery made the traditional way. Grate into arisa pitha, chuda ghasa, podo pitha and chai.",
            "100% sugarcane jaggery.", n("383 kcal", carbs = "98 g"), listOf(VG, GF), disc = 10, recipes = listOf("arisa-pitha", "chuda-ghasa", "podo-pitha", "mandia-manda")),
        single("organic-jaggery-powder", "Organic Jaggery Powder", "natural-sweeteners", "Jaggery Powder", 135, "500 g",
            "Fine, free-flowing jaggery powder.",
            "Granulated jaggery that dissolves quickly — swap it 1:1 for sugar in chatua pana, porridge, ladoos and chai.",
            "100% sugarcane jaggery.", n("383 kcal", carbs = "98 g"), listOf(VG, GF), offer = true, top = 8, recipes = listOf("chatua-pana", "chuda-kadali", "til-nadia-ladoo", "nadia-ladoo")),
        single("organic-coconut-sugar", "Organic Coconut Sugar", "natural-sweeteners", "Coconut Sugar", 265, "400 g",
            "Caramel-like sugar from coconut blossom.",
            "Made from coconut flower sap, with a soft caramel note. Lovely in chhena poda, baking and granola.",
            "100% coconut blossom sugar.", n("375 kcal", carbs = "94 g"), listOf(VG, GF), disc = 5, recipes = listOf("chhena-poda", "chuda-ghasa")),
        single("organic-date-sugar", "Organic Date Sugar", "natural-sweeteners", "Date Sugar", 315, "400 g",
            "Ground dried dates — nothing else.",
            "Whole dried dates ground into a sugar. Rich, fruity and fibre-containing; ideal for ladoos, smoothies and baking.",
            "100% dried dates.", n("282 kcal", "2 g", "8 g", carbs = "75 g"), listOf(VG, GF, HF), disc = 5, isNew = true, recipes = listOf("chhena-poda", "kanika")),

        // TEA
        single("organic-green-tea", "Organic Green Tea", "organic-tea", "Green Tea", 345, "200 g",
            "Fresh, grassy whole-leaf green tea.",
            "Whole-leaf green tea from high-elevation gardens. Brew at 80°C for 2–3 minutes for a smooth, grassy cup.",
            "100% green tea leaves.", n("0 kcal"), listOf(VG, GF), offer = true, shelf = "18 months from packing", recipes = listOf("tulasi-chaha")),
        single("organic-tulsi-tea", "Organic Tulsi Tea", "organic-tea", "Tulsi Tea", 295, "100 g",
            "Caffeine-free holy basil infusion.",
            "Dried tulsi leaves for a calming, caffeine-free herbal infusion. Steep 5 minutes; add jaggery or ginger if you like.",
            "100% dried tulsi (holy basil) leaves.", n("0 kcal"), listOf(VG, GF), disc = 10, isNew = true, shelf = "18 months from packing", recipes = listOf("tulasi-chaha", "moringa-rasa")),
        single("organic-masala-chai", "Organic Masala Chai Blend", "organic-tea", "Masala Tea", 325, "250 g",
            "Assam tea with whole spices.",
            "Strong leaf tea blended with cardamom, cinnamon, dried ginger, cloves and black pepper. Simmer with milk for a proper masala chai.",
            "Black tea, cardamom, cinnamon, ginger, cloves, black pepper.", n("0 kcal"), listOf(VG, GF), disc = 10, shelf = "18 months from packing", recipes = listOf("tulasi-chaha")),
        single("organic-darjeeling-tea", "Organic Darjeeling Tea", "organic-tea", "Darjeeling Tea", 495, "200 g",
            "Muscatel whole-leaf Darjeeling.",
            "Second-flush Darjeeling with a bright, muscatel character. Brew without milk at 90°C for 3 minutes.",
            "100% Darjeeling black tea.", n("0 kcal"), listOf(VG, GF), disc = 5, isNew = true, shelf = "18 months from packing", recipes = listOf("tulasi-chaha")),

        // NUTS
        single("organic-almonds", "Organic Almonds", "organic-nuts", "Almonds", 595, "500 g",
            "Crunchy raw almonds.",
            "Plump, crunchy raw almonds — soak overnight for breakfast, or roast lightly for snacking and festive kanika.",
            "100% raw almonds.", n("579 kcal", "21 g", "12 g", fat = "50 g"), listOf(VG, GF, HP), offer = true, top = 10, shelf = "6 months from packing", recipes = listOf("kanika", "chhena-poda", "mudhi-mishrana")),
        single("organic-walnuts", "Organic Walnut Kernels", "organic-nuts", "Walnuts", 745, "500 g",
            "Fresh light walnut halves.",
            "Fresh, light-coloured walnut kernels. Great in salads, oats, ladoos and baking.",
            "100% walnut kernels.", n("654 kcal", "15 g", "7 g", fat = "65 g"), listOf(VG, GF), disc = 10, shelf = "6 months from packing", recipes = listOf("chhena-poda", "mudhi-mishrana")),
        single("organic-cashews", "Organic Cashews", "organic-nuts", "Cashews", 695, "500 g",
            "Whole W320 cashews.",
            "Creamy whole cashews for kanika, chuda ghasa, kodo khechedi, payasam and snacking.",
            "100% whole cashew nuts.", n("553 kcal", "18 g", "3 g", fat = "44 g"), listOf(VG, GF, HP), disc = 10, shelf = "6 months from packing", recipes = listOf("kanika", "chuda-ghasa", "kodo-khechedi")),
        single("organic-peanuts", "Organic Raw Peanuts", "organic-nuts", "Peanuts", 185, "1 kg",
            "Red-skin raw groundnuts.",
            "Raw peanuts with skin for palli chatani, mudhi mishrana, chikki and roasting at home.",
            "100% raw peanuts.", n("567 kcal", "26 g", "9 g", fat = "49 g"), listOf(VG, GF, HP), disc = 12, shelf = "6 months from packing", recipes = listOf("palli-chatani", "mudhi-mishrana")),

        // FLOURS
        single("organic-ragi-flour", "Organic Ragi Flour", "organic-flours", "Ragi Flour", 185, "1 kg",
            "Stone-ground finger millet flour.",
            "Finely milled ragi for mandia manda, mandia ambili, soft rotis and porridge. Naturally gluten-free and deeply nourishing.",
            "100% finger millet (ragi).", n("328 kcal", "7 g", "11 g"), listOf(VG, GF, HF), offer = true, top = 2, shelf = "6 months from packing", recipes = listOf("mandia-manda", "mandia-ambili")),
        single("organic-jowar-flour", "Organic Jowar Flour", "organic-flours", "Jowar Flour", 125, "1 kg",
            "Soft sorghum flour for bhakri.",
            "Freshly milled jowar flour for soft bhakri and rotis. Knead with warm water for the best pliability.",
            "100% sorghum (jowar).", n("349 kcal", "10 g", "10 g"), listOf(VG, GF, HF), disc = 10, shelf = "6 months from packing", recipes = listOf("mandia-manda", "arisa-pitha")),
        single("organic-bajra-flour", "Organic Bajra Flour", "organic-flours", "Bajra Flour", 120, "1 kg",
            "Pearl millet flour for winter rotis.",
            "Stone-ground bajra flour for hearty winter rotis, thepla and traditional flatbreads.",
            "100% pearl millet (bajra).", n("347 kcal", "11 g", "11 g"), listOf(VG, GF, HF), disc = 10, shelf = "4 months from packing", recipes = listOf("mandia-manda", "arisa-pitha")),
        single("organic-besan", "Organic Besan (Gram Flour)", "organic-flours", "Besan", 160, "1 kg",
            "Fine chana dal flour.",
            "Finely milled besan for kadali manja bara, chilla, pakoda and ladoos. Sift before use for a lump-free batter.",
            "100% Bengal gram (chana dal).", n("387 kcal", "22 g", "11 g"), listOf(VG, GF, HP), disc = 10, shelf = "6 months from packing", recipes = listOf("kadali-manja-bara")),
        single("organic-multigrain-flour", "Organic Multigrain Atta", "organic-flours", "Multigrain Flour", 210, "1 kg",
            "Seven-grain atta for everyday rotis.",
            "Wheat blended with jowar, bajra, ragi, chana, oats and soy for softer, more wholesome everyday rotis.",
            "Wheat, jowar, bajra, ragi, chana dal, oats, soybean.", n("340 kcal", "13 g", "9 g"), listOf(VG, HF, HP), disc = 10, shelf = "4 months from packing", recipes = listOf("kadali-manja-bara", "mandia-manda"), dealPct = 30, dealBadge = "Flash Deal"),
        single("organic-buckwheat-flour", "Organic Buckwheat Flour (Kuttu)", "organic-flours", "Buckwheat Flour", 225, "500 g",
            "Kuttu atta for vrat puris and pancakes.",
            "Nutty buckwheat flour for fasting-day puris, pakodas and savoury pancakes.",
            "100% buckwheat (kuttu).", n("335 kcal", "13 g", "10 g"), listOf(VG, GF, HF), disc = 5, isNew = true, shelf = "4 months from packing", recipes = listOf("kakara-pitha", "arisa-pitha")),

        // BREAKFAST
        single("organic-rolled-oats", "Organic Rolled Oats", "organic-breakfast", "Rolled Oats", 245, "1 kg",
            "Thick-cut rolled oats, no additives.",
            "Wholegrain rolled oats for porridge, overnight oats, granola and savoury oats upma.",
            "100% rolled oats.", n("389 kcal", "17 g", "11 g"), listOf(VG, HF, HP), offer = true, top = 9, recipes = listOf("chuda-ghasa", "mudhi-mishrana")),
        single("organic-millet-dalia", "Organic Millet Dalia", "organic-breakfast", "Millet Dalia", 185, "500 g",
            "Cracked multi-millet dalia.",
            "Coarsely cracked foxtail, little and kodo millet for a quick savoury dalia or sweet porridge.",
            "Foxtail millet, little millet, kodo millet.", n("340 kcal", "10 g", "9 g"), listOf(VG, GF, HF), disc = 10, recipes = listOf("kodo-khechedi", "mandia-ambili")),
        single("organic-ragi-porridge-mix", "Organic Ragi Porridge Mix", "organic-breakfast", "Ragi Porridge", 195, "500 g",
            "Sprouted ragi porridge, no added sugar.",
            "Sprouted and roasted ragi with a touch of cardamom — whisk into milk or water for a 5-minute porridge. No added sugar.",
            "Sprouted finger millet, cardamom.", n("330 kcal", "8 g", "11 g"), listOf(VG, GF, HF, NS), disc = 10, recipes = listOf("mandia-ambili", "mandia-manda")),
        single("organic-muesli", "Organic Nut & Seed Muesli", "organic-breakfast", "Muesli", 345, "500 g",
            "Oats, almonds, seeds and raisins.",
            "Toasted oats and millet flakes with almonds, pumpkin seeds, flax and raisins. Sweetened only with jaggery.",
            "Oats, millet flakes, almonds, pumpkin seeds, flax, raisins, jaggery.", n("410 kcal", "12 g", "9 g"), listOf(VG, HF), disc = 10, recipes = listOf("chuda-ghasa", "mudhi-mishrana")),
        single("organic-poha", "Organic Thick Poha", "organic-breakfast", "Poha", 95, "500 g",
            "Thick flattened rice for chuda kadali and poha.",
            "Thick-cut poha (chuda) that stays fluffy after rinsing — ideal for Odia chuda kadali, chuda ghasa and kanda poha.",
            "100% flattened rice.", n("346 kcal", "7 g", "2 g"), listOf(VG, GF), disc = 10, recipes = listOf("chuda-kadali", "chuda-ghasa")),
        single("organic-sattu", "Organic Chana Sattu", "organic-breakfast", "Sattu", 150, "500 g",
            "Roasted gram flour for chatua pana and parathas.",
            "Stone-ground roasted chana sattu (chatua) — stir into cold water with jaggery and lime for classic Odia chatua pana.",
            "100% roasted Bengal gram.", n("406 kcal", "20 g", "18 g"), listOf(VG, GF, HP, HF), disc = 10, recipes = listOf("chatua-pana")),

        // SNACKS
        single("organic-ragi-cookies", "Organic Ragi Cookies", "healthy-snacks", "Ragi Cookies", 165, "200 g",
            "Jaggery-sweetened finger millet cookies.",
            "Crisp ragi cookies sweetened with jaggery and baked with cold-pressed oil. No maida, no refined sugar.",
            "Ragi flour, jaggery, cold-pressed oil, cardamom.", n("450 kcal", "7 g", "6 g"), listOf(VG, GF), offer = true, top = 11, shelf = "4 months from packing", recipes = listOf("mandia-manda", "chuda-ghasa")),
        single("organic-millet-cookies", "Organic Multi-Millet Cookies", "healthy-snacks", "Millet Cookies", 165, "200 g",
            "Jowar, bajra and foxtail cookies.",
            "Golden cookies made from a blend of millets with seeds on top. Lightly sweet, perfectly dunkable.",
            "Jowar, bajra, foxtail millet flour, jaggery, seeds, cold-pressed oil.", n("455 kcal", "8 g", "6 g"), listOf(VG, GF), disc = 10, shelf = "4 months from packing", recipes = listOf("mandia-manda", "chuda-ghasa")),
        single("organic-roasted-makhana", "Organic Roasted Makhana", "healthy-snacks", "Roasted Makhana", 245, "200 g",
            "Lightly salted fox nuts.",
            "Fox nuts roasted with a pinch of sea salt — light, crunchy and satisfying.",
            "Fox nuts (makhana), ghee, sea salt.", n("350 kcal", "9 g", "14 g"), listOf(GF), disc = 10, shelf = "4 months from packing", recipes = listOf("mudhi-mishrana", "chuda-ghasa"), dealPct = 35, dealBadge = "Limited Stock"),
        single("organic-roasted-chana", "Organic Roasted Chana", "healthy-snacks", "Roasted Chana", 120, "400 g",
            "Crunchy roasted Bengal gram.",
            "Dry-roasted chana with a pinch of salt — essential for mudhi mishrana or a protein-packed 4pm snack.",
            "Roasted Bengal gram, salt.", n("369 kcal", "22 g", "17 g"), listOf(VG, GF, HP, HF), disc = 12, shelf = "6 months from packing", recipes = listOf("mudhi-mishrana", "palli-chatani")),
        single("organic-seed-mix", "Organic Roasted Seed Mix", "healthy-snacks", "Seed Mix", 275, "250 g",
            "Five-seed roasted mix.",
            "Pumpkin, sunflower, flax, white sesame and watermelon seeds, lightly roasted. Sprinkle on everything.",
            "Pumpkin, sunflower, flax, sesame, watermelon seeds.", n("560 kcal", "26 g", "9 g"), listOf(VG, GF, HP), disc = 10, shelf = "4 months from packing", recipes = listOf("mudhi-mishrana", "chuda-ghasa")),
        single("organic-millet-puffs", "Organic Millet Puffs", "healthy-snacks", "Millet Puffs", 110, "150 g",
            "Light, airy puffed jowar and bajra.",
            "Puffed millets with a touch of rock salt — a light snack or a crunchy mudhi mishrana base.",
            "Puffed jowar, puffed bajra, rock salt.", n("360 kcal", "9 g", "7 g"), listOf(VG, GF), disc = 10, isNew = true, shelf = "4 months from packing", recipes = listOf("mudhi-mishrana")),

        // COCONUT
        single("organic-desiccated-coconut", "Organic Desiccated Coconut", "coconut-products", "Desiccated Coconut", 175, "250 g",
            "Fine unsweetened coconut.",
            "Finely grated, unsweetened dried coconut for nadia ladoo, podo pitha, chutneys and curries.",
            "100% desiccated coconut.", n("660 kcal", "7 g", "16 g", fat = "65 g"), listOf(VG, GF), disc = 10, shelf = "9 months from packing", recipes = listOf("nadia-ladoo", "podo-pitha", "til-nadia-ladoo")),
        single("organic-coconut-flour", "Organic Coconut Flour", "coconut-products", "Coconut Flour", 265, "400 g",
            "Gluten-free, high-fibre baking flour.",
            "Fine coconut flour for gluten-free pancakes, cakes and thickening gravies. Very absorbent — use less than wheat flour.",
            "100% coconut flour.", n("400 kcal", "18 g", "38 g"), listOf(VG, GF, HF), disc = 8, shelf = "9 months from packing", recipes = listOf("kakara-pitha", "nadia-ladoo")),
        single("organic-coconut-chips", "Organic Toasted Coconut Chips", "coconut-products", "Coconut Chips", 195, "150 g",
            "Golden toasted coconut slices.",
            "Thin coconut slices toasted till golden with a hint of jaggery. Eat straight from the pack or over porridge.",
            "Coconut, jaggery.", n("590 kcal", "6 g", "14 g"), listOf(VG, GF), disc = 5, isNew = true, shelf = "6 months from packing", recipes = listOf("chuda-kadali", "mudhi-mishrana")),

        // MASALA BLENDS
        single("organic-garam-masala", "Organic Garam Masala", "masala-blends", "Garam Masala", 165, "100 g",
            "Twelve-spice small-batch blend.",
            "Whole spices slow-roasted and ground in small batches — cardamom, cinnamon, cloves, pepper, cumin, coriander and more.",
            "Coriander, cumin, black pepper, cinnamon, cardamom, cloves, bay leaf, nutmeg, mace, fennel, star anise, dried ginger.", n("330 kcal", "13 g"), listOf(VG, GF), offer = true, top = 12, recipes = listOf("kanika", "ghuguni", "kodo-khechedi")),
        single("organic-sambar-powder", "Organic Sambar Powder", "masala-blends", "Sambar Powder", 145, "200 g",
            "Roasted lentil-and-spice sambar podi.",
            "Red chillies, coriander, dals and fenugreek roasted and ground for a fragrant, balanced sambar.",
            "Coriander, red chilli, toor dal, chana dal, fenugreek, cumin, black pepper, turmeric, curry leaves.", n("340 kcal", "14 g"), listOf(VG, GF), disc = 10, recipes = listOf("dalma", "ghuguni")),
        single("organic-chana-masala", "Organic Chana Masala", "masala-blends", "Chana Masala", 135, "100 g",
            "Tangy chole & ghuguni spice blend.",
            "A tangy, dark blend with dried pomegranate seeds, black salt and roasted spices for chole and ghuguni.",
            "Coriander, cumin, dried pomegranate, black salt, dried mango, red chilli, black pepper, cinnamon, cloves.", n("320 kcal", "12 g"), listOf(VG, GF), disc = 10, recipes = listOf("ghuguni", "chenchudi")),
        single("organic-chaat-masala", "Organic Chaat Masala", "masala-blends", "Chaat Masala", 115, "100 g",
            "Zesty sprinkle for mudhi mishrana & fruits.",
            "Dried mango, black salt, roasted cumin and pepper — the tangy sprinkle every mudhi mishrana and fruit bowl needs.",
            "Dried mango, black salt, cumin, coriander, black pepper, dried ginger, ajwain, red chilli.", n("290 kcal", "10 g"), listOf(VG, GF), disc = 12, recipes = listOf("mudhi-mishrana", "palli-chatani")),

        // WELLNESS FOODS
        single("organic-moringa-powder", "Organic Moringa Leaf Powder", "wellness-foods", "Moringa Powder", 295, "200 g",
            "Shade-dried drumstick leaf powder.",
            "Moringa (sajana) leaves shade-dried and ground to a deep green powder. Stir a teaspoon into moringa rasa, dal or smoothies.",
            "100% moringa (drumstick) leaf powder.", n("205 kcal", "27 g", "19 g"), listOf(VG, GF), offer = true, recipes = listOf("moringa-rasa", "chenchudi")),
        single("organic-amla-powder", "Organic Amla Powder", "wellness-foods", "Amla Powder", 195, "200 g",
            "Sun-dried Indian gooseberry powder.",
            "Tart amla (anla) fruit dried and ground. Traditionally used for tangy amla chatani or stirred into warm water.",
            "100% amla (Indian gooseberry) powder.", n("300 kcal", "4 g", "22 g"), listOf(VG, GF), disc = 10, recipes = listOf("amla-chatani", "chatua-pana", "tomato-khata")),
        single("organic-wheatgrass-powder", "Organic Wheatgrass Powder", "wellness-foods", "Wheatgrass Powder", 345, "200 g",
            "Young wheatgrass, low-temperature dried.",
            "Tender wheatgrass harvested young and dried gently to keep its bright colour. Blend into juices and smoothies.",
            "100% wheatgrass powder.", n("312 kcal", "25 g", "29 g"), listOf(VG, GF), disc = 5, isNew = true, recipes = listOf("moringa-rasa", "chatua-pana")),
        single("organic-ashwagandha-powder", "Organic Ashwagandha Root Powder", "wellness-foods", "Ashwagandha Powder", 325, "200 g",
            "Traditional root powder for warm milk.",
            "Finely ground ashwagandha root, traditionally stirred into warm milk with a little jaggery as ashwa pana.",
            "100% ashwagandha root powder.", n("245 kcal", "4 g", "32 g"), listOf(VG, GF), disc = 5, recipes = listOf("ashwa-pana"))
    )

    private val singlesBySlug: Map<String, Product> = singlesList.associateBy { it.slug }

    private fun buildCombo(
        index: Int,
        slug: String,
        name: String,
        discountPct: Int,
        memberSlugs: List<String>,
        short: String,
        desc: String,
        recipes: List<String>
    ): Product {
        val members = memberSlugs.mapNotNull { singlesBySlug[it] }
        val itemsTotal = members.sumOf { it.effectivePrice }
        val comboPrice = (itemsTotal * (100 - discountPct) / 100.0).roundToInt()
        val savings = (itemsTotal - comboPrice).coerceAtLeast(0)
        val contentsLabel = members.joinToString(", ") { "${it.name} (${it.packSize})" }
        val commonDietary = if (members.isEmpty()) emptyList() else {
            members.map { it.dietary.toSet() }.reduce { acc, set -> acc intersect set }.sorted()
        }
        return Product(
            slug = slug,
            sku = "AN-CMB-${index.toString().padStart(3, '0')}",
            name = name,
            odiaName = "",
            category = "combos",
            subcategory = "Combo Box",
            price = comboPrice,
            mrp = itemsTotal,
            packSize = "${members.size} products",
            netQuantity = contentsLabel,
            imageUri = brandPhoto(slug),
            shortDescription = short,
            description = desc,
            ingredients = members.joinToString("; ") { "${it.name} — ${it.ingredients}" },
            storage = "Store each pouch in an airtight container in a cool, dry place.",
            shelfLife = "See individual products",
            originRegion = "Odisha",
            dietary = commonDietary,
            nutrition = listOf(
                NutritionEntry("Items", "${members.size} products"),
                NutritionEntry("You save", formatInr(savings))
            ),
            recipeSlugs = recipes,
            isCombo = true,
            searchKeywords = "$name combo bundle box ${members.joinToString(" ") { it.name }}".lowercase()
        )
    }

    val combos: List<Product> = listOf(
        buildCombo(
            1, "millet-starter-box", "Millet Starter Box", 15,
            listOf("organic-ragi-whole", "organic-foxtail-millet", "organic-kodo-millet", "organic-jowar-flour"),
            "Four everyday millets to start your switch.",
            "Everything you need to start cooking with millets — whole ragi, foxtail, kodo and soft jowar flour. Enough for a fortnight of rotis, pulao and khichdi.",
            listOf("kodo-khechedi", "mandia-manda")
        ),
        buildCombo(
            2, "super-seeds-box", "Super Seeds Box", 15,
            listOf("organic-chia-seeds", "organic-flax-seeds", "organic-pumpkin-seeds", "organic-sunflower-seeds", "organic-white-sesame-seeds"),
            "Five seeds for bowls, rotis and snacking.",
            "Chia, flax, pumpkin, sunflower and white sesame — a seed pantry in one box. Sprinkle, soak, roast or grind.",
            listOf("til-nadia-ladoo", "mudhi-mishrana")
        ),
        buildCombo(
            3, "healthy-breakfast-box", "Healthy Breakfast Box", 18,
            listOf("organic-rolled-oats", "organic-millet-dalia", "organic-ragi-porridge-mix", "organic-jaggery-powder", "organic-seed-mix"),
            "A week of wholesome mornings, sorted.",
            "Rolled oats, millet dalia, sprouted ragi porridge mix, jaggery powder and a roasted seed mix — rotate them through the week for breakfast without the rush.",
            listOf("mandia-ambili", "chuda-ghasa", "mudhi-mishrana")
        ),
        buildCombo(
            4, "organic-kitchen-essentials", "Organic Kitchen Essentials", 12,
            listOf("organic-turmeric-powder", "organic-cumin-seeds", "organic-coriander-powder", "cold-pressed-mustard-oil", "organic-moong-dal"),
            "The five things every Indian kitchen opens daily.",
            "Turmeric, whole cumin, coriander powder, cold-pressed mustard oil and moong dal — restock the essentials in one go and save.",
            listOf("dalma", "khechedi", "ghuguni")
        )
    )

    val allProducts: List<Product> = singlesList + combos

    private val bySlug: Map<String, Product> = allProducts.associateBy { it.slug }

    val coreCategories: List<Category> = listOf(
        Category("organic-millets-grains", "Millets", "Ragi, foxtail, little, kodo, bajra and jowar.", mobileAsset("cat_millets-320.webp")),
        Category("organic-pulses-dals", "Dals", "Moong, toor, masoor, chana and whole pulses.", mobileAsset("cat_dals-320.webp")),
        Category("organic-flours", "Flours", "Stone-ground millet and besan flours.", mobileAsset("cat_flours-320.webp")),
        Category("organic-spices", "Spices", "Single-origin turmeric, cumin and whole spices.", mobileAsset("cat_spices-320.webp")),
        Category("cold-pressed-oils", "Cold-Pressed Oils", "Wood-pressed mustard, sesame and groundnut oils.", mobileAsset("cat_oils-320.webp")),
        Category("combos", "Combo Packs", "Curated pantry bundles with extra savings.", mobileAsset("cc_combos-400.webp"))
    )

    val coreCategorySlugs: Set<String> = categories.map { it.slug }.toSet()

    val coreProducts: List<Product> = allProducts

    val popularSearches: List<String> = listOf(
        "Ragi",
        "Mustard Oil",
        "Moong Dal",
        "Sesame Oil",
        "Turmeric"
    )

    fun coreCategoryLabel(slug: String): String =
        categories.find { it.slug == slug }?.shortName
            ?: coreCategories.find { it.slug == slug }?.name
            ?: slug

    fun productBySlug(slug: String): Product? = bySlug[slug]

    fun todaysDeals(): List<Product> = allProducts.filter { it.isTodaysDeal }

    fun bestSellers(): List<Product> = allProducts
        .filter { !it.isCombo && it.topSellerRank != null }
        .sortedBy { it.topSellerRank }

    fun popularProducts(): List<Product> = allProducts
        .filter { !it.isCombo }
        .sortedWith(
            compareBy<Product> { it.topSellerRank ?: Int.MAX_VALUE }
                .thenByDescending { it.discountPct }
                .thenBy { it.name }
        )

    fun featuredOdishaStaples(): List<Product> {
        val prioritySlugs = listOf(
            "cold-pressed-sesame-oil",
            "organic-ragi-whole",
            "organic-foxtail-millet",
            "organic-moong-dal",
            "organic-turmeric-powder",
            "cold-pressed-mustard-oil",
            "organic-ragi-flour",
            "organic-little-millet"
        )
        val picked = prioritySlugs.mapNotNull { bySlug[it] }
        val extra = allProducts.filter {
            !it.isCombo && it.originRegion?.contains("Odisha", ignoreCase = true) == true && it !in picked
        }
        return (picked + extra).distinctBy { it.slug }.take(8)
    }

    fun boxEligibleProducts(): List<Product> = allProducts
        .filter { BoxDiscountEngine.isEligibleProduct(it) }
        .sortedWith(compareBy<Product> { it.topSellerRank ?: Int.MAX_VALUE }.thenBy { it.name })

    fun countForCategory(categorySlug: String): Int =
        allProducts.count { it.category == categorySlug }

    data class ProductFilter(
        val query: String = "",
        val categorySlug: String? = null,
        val dietaryTags: Set<String> = emptySet(),
        val minPrice: Int = 0,
        val maxPrice: Int = 1000,
        val minDiscountPct: Int = 0,
        val onlyDeals: Boolean = false,
        val onlyNew: Boolean = false,
        val onlyMultiPack: Boolean = false,
        val onlyCombos: Boolean = false,
        val sortBy: String = "recommended"
    ) {
        val activeCount: Int
            get() {
                var c = 0
                if (!categorySlug.isNullOrBlank()) c++
                c += dietaryTags.size
                if (minPrice > 0 || maxPrice < 1000) c++
                if (minDiscountPct > 0) c++
                if (onlyDeals) c++
                if (onlyNew) c++
                if (onlyMultiPack) c++
                if (onlyCombos) c++
                return c
            }
    }

    val allDietaryTags: List<String> = listOf("Gluten-free", "High Protein", "High Fibre", "Vegan", "No Added Sugar")

    fun filterProducts(filter: ProductFilter, coreOnly: Boolean = true): List<Product> {
        val q = filter.query.trim().lowercase()
        val source = if (coreOnly) coreProducts else allProducts
        val filtered = source.filter { p ->
            val matchesCat = filter.categorySlug.isNullOrBlank() || p.category == filter.categorySlug
            val matchesDiet = filter.dietaryTags.isEmpty() || filter.dietaryTags.all { tag ->
                p.dietary.any { it.equals(tag, ignoreCase = true) }
            }
            val matchesPrice = p.effectivePrice in filter.minPrice..filter.maxPrice
            val matchesDiscount = p.discountPct >= filter.minDiscountPct
            val matchesDeals = !filter.onlyDeals || p.isTodaysDeal
            val matchesNew = !filter.onlyNew || p.isNew
            val matchesMulti = !filter.onlyMultiPack || p.variants.size > 1
            val matchesCombo = !filter.onlyCombos || p.isCombo
            val matchesQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.odiaName.lowercase().contains(q) ||
                p.ingredients.lowercase().contains(q) ||
                (p.originRegion?.lowercase()?.contains(q) == true) ||
                p.subcategory.lowercase().contains(q) ||
                p.searchKeywords.contains(q)
            matchesCat && matchesDiet && matchesPrice && matchesDiscount &&
                matchesDeals && matchesNew && matchesMulti && matchesCombo && matchesQuery
        }
        return when (filter.sortBy) {
            "price_asc" -> filtered.sortedBy { it.effectivePrice }
            "price_desc" -> filtered.sortedByDescending { it.effectivePrice }
            "discount" -> filtered.sortedByDescending { it.discountPct }
            "newest" -> filtered.sortedWith(compareByDescending<Product> { if (it.isNew) 1 else 0 }.thenBy { it.name })
            "name_asc" -> filtered.sortedBy { it.name }
            else -> filtered.sortedWith(
                compareBy<Product> { it.topSellerRank ?: Int.MAX_VALUE }
                    .thenByDescending { if (it.isTodaysDeal) 1 else 0 }
                    .thenBy { it.name }
            )
        }
    }

    fun searchProducts(
        query: String,
        categorySlug: String? = null,
        dietaryFilter: String? = null,
        sortBy: String = "recommended"
    ): List<Product> = filterProducts(
        ProductFilter(
            query = query,
            categorySlug = categorySlug,
            dietaryTags = dietaryFilter?.let { setOf(it) } ?: emptySet(),
            sortBy = sortBy
        ),
        coreOnly = true
    )

    fun relatedProducts(product: Product): List<Product> = allProducts
        .filter { it.slug != product.slug && it.category == product.category }
        .take(6)

    fun productsForRecipe(recipe: Recipe): List<Product> {
        val explicit = allProducts.filter { !it.isCombo && recipe.slug in it.recipeSlugs }
        if (explicit.size >= 4) return explicit.take(6)
        val ingredientBlob = (recipe.ingredients + recipe.tags).joinToString(" ").lowercase()
        val matched = allProducts.filter { p ->
            !p.isCombo && p !in explicit && (
                ingredientBlob.contains(p.subcategory.lowercase()) ||
                    (p.odiaName.isNotBlank() && ingredientBlob.contains(p.odiaName.lowercase().substringBefore(" ")))
                )
        }
        return (explicit + matched).distinctBy { it.slug }.take(6)
    }
}
