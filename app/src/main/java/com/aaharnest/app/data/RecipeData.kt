package com.aaharnest.app.data

object RecipeData {

    private fun mediaAsset(hash: String) = "file:///android_asset/media/$hash.jpeg"
    private fun mobileAsset(name: String) = "file:///android_asset/m/$name"

    val mealGroups: List<String> = listOf("All", "Breakfast", "Lunch", "Dinner", "Snacks")

    val ingredientChips: List<String> = listOf(
        "Ragi", "Jaggery", "Mustard Oil", "Coconut", "Moong Dal",
        "Toor Dal", "Urad Dal", "Poha", "Sattu", "Sesame",
        "Turmeric", "Cardamom", "Tulsi"
    )

    private fun n(
        energy: String,
        protein: String? = null,
        fibre: String? = null,
        carbs: String? = null
    ): List<NutritionEntry> = buildList {
        add(NutritionEntry("Energy", energy))
        if (protein != null) add(NutritionEntry("Protein", protein))
        if (fibre != null) add(NutritionEntry("Fibre", fibre))
        if (carbs != null) add(NutritionEntry("Carbs", carbs))
    }

    val allRecipes: List<Recipe> = listOf(
        // BREAKFAST
        Recipe(
            slug = "chakuli-pitha",
            title = "Chakuli Pitha",
            mealCategory = "Breakfast",
            summary = "The everyday Odia breakfast crepe — soaked rice and biri dal, fermented overnight and spread thin on a hot tawa. Soft in the middle, lacy at the edges.",
            minutes = 35, prep = "20 min (plus soaking)", cook = "15 min", servings = "4", difficulty = "Medium",
            imageUri = mediaAsset("0d73d737cde49c8783237b603b23145919e846700c601d66364e444ca2045893"),
            ingredients = listOf("1 cup raw rice (arua chaula)", "⅓ cup husked black gram (biri / urad dal)", "½ tsp salt", "Mustard oil, for the tawa", "Water, as needed"),
            steps = listOf(
                "Rinse the rice and biri dal well, then soak them together for 6–8 hours or overnight.",
                "Grind to a smooth, pourable batter with just enough water — it should coat the back of a spoon.",
                "Cover and leave to ferment in a warm spot for 5–8 hours, until it smells faintly sour and looks airy.",
                "Stir in the salt gently; do not beat the air out of the batter.",
                "Heat a tawa, rub it with a little mustard oil, pour a ladle of batter and spread it thin.",
                "Cover and cook 1–2 minutes until the edges lift, flip briefly, and serve hot with ghuguni."
            ),
            notes = "Fermentation time is the whole recipe. In cold weather keep the batter somewhere warm and give it the full 8 hours.",
            tags = listOf("chakuli", "pitha", "fermented", "breakfast", "rice", "urad dal", "mustard oil"),
            nutrition = n("150 kcal", "5 g", "2 g", "28 g"),
            healthy = true, popular = true
        ),
        Recipe(
            slug = "ghuguni",
            title = "Ghuguni",
            mealCategory = "Breakfast",
            summary = "Slow-cooked dried yellow peas, mashed just enough to thicken their own gravy. The standing partner to chakuli and bara, and a protein-heavy start to the day.",
            minutes = 45, prep = "10 min (plus soaking)", cook = "35 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("d35cb2858a3f2feb527390f7a8aa72b9e68a7915d1e37f7a06e52a3d296582c1"),
            ingredients = listOf("1 cup dried yellow or white peas", "1 medium potato, cubed", "1 onion, finely chopped", "1 tomato, chopped", "1 tsp ginger-garlic paste", "½ tsp cumin seeds", "½ tsp turmeric", "1 tsp cumin-coriander powder", "½ tsp red chilli powder", "½ tsp garam masala", "2 tbsp mustard oil", "Salt", "Coriander leaves"),
            steps = listOf(
                "Soak the peas 6–8 hours, then pressure-cook with the potato, turmeric and salt for 4–5 whistles until soft.",
                "Heat mustard oil, splutter the cumin seeds, then fry the onion until golden.",
                "Add the ginger-garlic paste and cook until it no longer smells raw; add the tomato and cook to a pulp.",
                "Stir in the cumin-coriander and chilli powders for 30 seconds.",
                "Tip in the cooked peas with their water. Mash a few against the side of the pan to thicken the gravy.",
                "Simmer 8–10 minutes, finish with garam masala and coriander, and serve with chakuli or bara."
            ),
            notes = "The gravy should thicken from the mashed peas themselves — resist adding flour or besan.",
            tags = listOf("ghuguni", "peas", "protein", "breakfast", "curry", "turmeric", "mustard oil"),
            nutrition = n("210 kcal", "11 g", "9 g", "32 g"),
            healthy = true, popular = true
        ),
        Recipe(
            slug = "chuda-kadali",
            title = "Chuda Kadali",
            mealCategory = "Breakfast",
            summary = "No stove, no sugar syrup, five minutes: flattened rice softened in water, mashed banana, fresh coconut and a little jaggery. The lightest breakfast in the Odia repertoire.",
            minutes = 10, prep = "10 min", cook = "No cooking", servings = "2", difficulty = "Easy",
            imageUri = mediaAsset("499dc4888c89c6f6314934ce344c6a079650c3301f7a9b42f7724edaee4f1982"),
            ingredients = listOf("1 cup flattened rice (chuda / poha), thick variety", "2 ripe bananas", "3 tbsp freshly grated coconut", "2–3 tbsp grated jaggery", "A pinch of cardamom powder", "A pinch of salt"),
            steps = listOf(
                "Rinse the chuda once, then soak it in just enough water for 5–10 minutes until it softens. Drain well.",
                "Mash the bananas coarsely in a bowl.",
                "Add the softened chuda, coconut, jaggery, cardamom and salt.",
                "Rub everything together with your fingers until the jaggery dissolves into the banana.",
                "Serve immediately, while the chuda still has a little bite."
            ),
            notes = "Use thick chuda — the thin kind turns to paste. Eat it straight away; it does not keep.",
            tags = listOf("chuda", "poha", "no-cook", "breakfast", "jaggery", "coconut", "cardamom"),
            nutrition = n("240 kcal", "4 g", "4 g", "52 g"),
            healthy = true
        ),
        Recipe(
            slug = "biri-bara",
            title = "Biri Bara",
            mealCategory = "Breakfast",
            summary = "Fluffy black-gram fritters, crisp outside and almost hollow inside. Fried fresh in the morning and eaten with ghuguni across Odisha.",
            minutes = 30, prep = "15 min (plus soaking)", cook = "15 min", servings = "4", difficulty = "Medium",
            imageUri = mediaAsset("8b53e9673324258f92a40c1999fc92262ae92ff3e634be35e0edb01c2319f219"),
            ingredients = listOf("1 cup husked black gram (biri / urad dal)", "1 inch ginger, grated", "2 green chillies, chopped", "6–8 curry leaves, chopped", "½ tsp whole black pepper", "Salt", "Cold-pressed groundnut or mustard oil, for frying"),
            steps = listOf(
                "Soak the biri dal for 4–6 hours, then drain thoroughly.",
                "Grind to a thick, fluffy paste using as little water as possible — it should hold its shape on a spoon.",
                "Beat the batter by hand for 3–4 minutes to aerate it; this is what makes the bara light.",
                "Fold in the ginger, green chillies, curry leaves, pepper and salt.",
                "Heat oil to medium-high. Wet your palm, shape a portion into a disc and slide it in.",
                "Fry until deep golden on both sides, drain, and serve hot with ghuguni."
            ),
            notes = "A dollop of batter dropped into water should float — that is the sign it has enough air to fry light.",
            tags = listOf("bara", "biri", "urad dal", "fritter", "breakfast"),
            nutrition = n("190 kcal", "9 g", "4 g", "22 g")
        ),
        Recipe(
            slug = "enduri-pitha",
            title = "Enduri Pitha",
            mealCategory = "Breakfast",
            summary = "Fermented rice-and-biri batter spread on a turmeric leaf, filled with coconut and jaggery, then steamed. Made for Prathamastami — the leaf perfumes the whole pitha.",
            minutes = 60, prep = "25 min (plus soaking)", cook = "20 min", servings = "6", difficulty = "Hard",
            imageUri = mediaAsset("b5175b563dabc4a490075240edcdc197608b6200ef84ae6f318d0b43f892ca19"),
            ingredients = listOf("1½ cups raw rice", "1 cup husked black gram (biri / urad dal)", "Fresh turmeric leaves (or banana leaves)", "1 cup freshly grated coconut", "¾ cup grated jaggery", "¼ cup chhena (fresh cottage cheese), optional", "½ tsp cardamom powder", "¼ tsp crushed black pepper", "A pinch of salt"),
            steps = listOf(
                "Soak the rice and biri dal together for 5–6 hours, then grind to a slightly coarse, thick batter.",
                "Add salt, cover and ferment 5–8 hours until risen and lightly sour.",
                "For the filling, cook the coconut and jaggery in a pan until thick and glossy, 8–10 minutes.",
                "Stir in the chhena, cardamom and pepper; cool completely.",
                "Wipe the turmeric leaves clean and grease lightly. Spread a thin layer of batter on each.",
                "Spoon the filling along the centre, fold the leaf over to enclose, and arrange in a steamer.",
                "Steam 10–15 minutes until the batter is set and comes away from the leaf. Serve warm."
            ),
            notes = "Turmeric leaf is what makes this enduri rather than any other pitha.",
            tags = listOf("enduri", "pitha", "steamed", "festive", "prathamastami", "coconut", "jaggery", "urad dal", "cardamom"),
            nutrition = n("260 kcal", "6 g", "4 g", "48 g"),
            festive = "Prathamastami"
        ),
        Recipe(
            slug = "mandia-manda",
            title = "Mandia Manda",
            mealCategory = "Breakfast",
            summary = "Soft ragi flour dumplings steamed with a jaggery-coconut filling — a classic tribal Odia breakfast from the Koraput and Kandhamal belts.",
            minutes = 35, prep = "15 min", cook = "20 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("b5175b563dabc4a490075240edcdc197608b6200ef84ae6f318d0b43f892ca19"),
            ingredients = listOf("1½ cups ragi flour (mandia atta)", "2 cups water", "½ tsp salt", "¾ cup freshly grated or desiccated coconut", "½ cup grated jaggery", "¼ tsp cardamom powder", "A pinch of black pepper", "A few drops of cold-pressed coconut oil, for shaping"),
            steps = listOf(
                "Cook the coconut and jaggery in a pan on low heat until thick and glossy, 6–8 minutes. Stir in cardamom and pepper and cool.",
                "Bring water with salt to a boil. Rain in the ragi flour, stirring hard until the dough gathers.",
                "Cover and rest 5 minutes, then knead smooth with lightly oiled hands while still warm.",
                "Pinch out small balls, flatten each, place a teaspoon of filling in the centre and seal.",
                "Steam the manda in a greased steamer for 10–12 minutes until firm to the touch."
            ),
            notes = "The dough must be worked warm — once it cools, it cracks.",
            tags = listOf("ragi", "mandia", "pitha", "steamed", "koraput", "breakfast", "coconut", "jaggery"),
            nutrition = n("235 kcal", "5 g", "6 g", "44 g"),
            healthy = true
        ),
        Recipe(
            slug = "mandia-ambili",
            title = "Mandia Ambili",
            mealCategory = "Breakfast",
            summary = "Fermented ragi gruel — the staple summer drink of tribal Odisha. Cooling, mildly sour and filling, poured straight from the pot into a terracotta bowl.",
            minutes = 20, prep = "10 min (plus fermenting)", cook = "10 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("6915c28d38f0ea74d433754c53ad3dff4528cba80cdd012ef494b5a4a299b209"),
            ingredients = listOf("½ cup ragi flour (mandia atta)", "4 cups water", "½ tsp salt", "¼ cup cooked rice (optional)", "¼ cup buttermilk or thin curd", "A pinch of cumin powder (optional)"),
            steps = listOf(
                "Whisk the ragi flour into 1 cup of cold water to make a smooth slurry.",
                "Bring the remaining 3 cups of water with salt to a gentle boil in a heavy pot.",
                "Pour the slurry in slowly, stirring continuously so no lumps form.",
                "Cook on low for 6–8 minutes until it thickens into a loose porridge. Cool completely.",
                "Stir in the buttermilk, cover and leave overnight (8–10 hours) to ferment gently.",
                "Loosen with a little extra water the next morning, finish with cumin and serve chilled."
            ),
            notes = "In Koraput homes the ambili is poured into a maati handi overnight — the clay keeps it cool.",
            tags = listOf("ragi", "mandia", "ambili", "fermented", "summer", "koraput", "healthy"),
            nutrition = n("150 kcal", "4 g", "4 g", "28 g"),
            healthy = true
        ),
        Recipe(
            slug = "chatua-pana",
            title = "Chatua Pana",
            mealCategory = "Breakfast",
            summary = "The Odia summer cooler — roasted gram sattu stirred into cold water with jaggery, lime and a crack of pepper. Offered across Odisha on Pana Sankranti.",
            minutes = 5, prep = "5 min", cook = "No cooking", servings = "2", difficulty = "Easy",
            imageUri = mediaAsset("499dc4888c89c6f6314934ce344c6a079650c3301f7a9b42f7724edaee4f1982"),
            ingredients = listOf("4 tbsp chana sattu (roasted gram flour)", "2 tbsp grated jaggery or jaggery powder", "½ tsp freshly cracked black pepper", "¼ tsp roasted cumin powder", "1 tsp lime juice", "A pinch of rock salt", "2½ cups cold water", "Soaked basil (sabja) or chia seeds for topping"),
            steps = listOf(
                "Dissolve the jaggery in a splash of warm water, then top up to 2½ cups with cold water.",
                "Whisk in the sattu a spoon at a time so it dissolves without lumps.",
                "Add pepper, roasted cumin, rock salt and lime; whisk again.",
                "Top with soaked sabja or chia seeds and serve immediately."
            ),
            notes = "On Pana Sankranti (Odia New Year) this is offered to passers-by in earthen pots.",
            tags = listOf("sattu", "chatua", "pana", "summer", "drink", "jaggery", "sankranti"),
            nutrition = n("190 kcal", "9 g", "3 g", "32 g"),
            healthy = true, popular = true
        ),
        Recipe(
            slug = "tulasi-chaha",
            title = "Tulasi Chaha",
            mealCategory = "Breakfast",
            summary = "The caffeine-free tulsi infusion from every Odia courtyard tulasi chaura — holy basil leaves simmered with black pepper, cinnamon, cardamom and jaggery.",
            minutes = 10, prep = "3 min", cook = "7 min", servings = "2", difficulty = "Easy",
            imageUri = mediaAsset("499dc4888c89c6f6314934ce344c6a079650c3301f7a9b42f7724edaee4f1982"),
            ingredients = listOf("2 cups water", "1 tbsp dried tulsi tea (or 12 fresh leaves)", "1 small cinnamon stick", "2 green cardamom pods, bruised", "4–5 black peppercorns, crushed", "1 clove", "1 inch ginger, sliced", "1–2 tsp jaggery powder (optional)"),
            steps = listOf(
                "Bring the water with cinnamon, cardamom, peppercorns, clove and ginger to a boil.",
                "Lower the flame, drop in the tulsi, cover and simmer gently for 5–7 minutes.",
                "Take off the heat, stir in jaggery to taste and strain into cups."
            ),
            notes = "Do not boil the tulsi hard — simmer it just below the boil for a fragrant cup.",
            tags = listOf("tulsi", "tulasi", "tea", "infusion", "cardamom", "cinnamon", "jaggery"),
            nutrition = n("20 kcal", carbs = "5 g"),
            healthy = true, popular = true
        ),
        Recipe(
            slug = "moringa-rasa",
            title = "Moringa Rasa",
            mealCategory = "Breakfast",
            summary = "A warming moringa (sajana) herbal drink from Odia kitchens — moringa leaf powder stirred into hot water with pepper, ginger and jaggery.",
            minutes = 8, prep = "3 min", cook = "5 min", servings = "2", difficulty = "Easy",
            imageUri = mediaAsset("6915c28d38f0ea74d433754c53ad3dff4528cba80cdd012ef494b5a4a299b209"),
            ingredients = listOf("2 cups water", "2 tsp moringa leaf powder", "1 inch ginger, grated", "4–5 black peppercorns, crushed", "1 small cinnamon stick", "1–2 tsp jaggery (optional)", "½ tsp lime juice"),
            steps = listOf(
                "Boil the water with ginger, pepper and cinnamon for 3 minutes.",
                "Lower the flame and whisk in the moringa powder so it does not clump.",
                "Simmer gently for 2 minutes until deep forest green.",
                "Take off the heat, stir in jaggery and lime, strain and serve hot."
            ),
            notes = "Keep it just below the boil to protect the bright colour and gentle grassy flavour.",
            tags = listOf("moringa", "sajana", "drink", "wellness", "jaggery"),
            nutrition = n("25 kcal", carbs = "5 g"),
            healthy = true
        ),

        // LUNCH
        Recipe(
            slug = "dahi-pakhala",
            title = "Dahi Pakhala",
            mealCategory = "Lunch",
            summary = "Odisha's answer to summer: cooked rice left in water to ferment, loosened with sour curd and a little salt. Cooling, probiotic, and the centre of the Odia summer plate.",
            minutes = 20, prep = "10 min (plus fermenting)", cook = "No cooking", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("6915c28d38f0ea74d433754c53ad3dff4528cba80cdd012ef494b5a4a299b209"),
            ingredients = listOf("3 cups cooked rice, completely cooled", "4 cups water", "1 cup sour curd, whisked", "Salt", "1 tsp cumin seeds, dry-roasted and crushed", "2 green chillies, slit", "1 inch ginger, grated", "Curry leaves", "Fresh coriander", "1 tsp cold-pressed mustard oil (optional)"),
            steps = listOf(
                "Put the cooled rice in an earthen or glass pot and pour in the water. Cover loosely.",
                "Leave to ferment 8–10 hours at room temperature, or overnight, until pleasantly tangy.",
                "Whisk in the sour curd and salt until the liquid turns milky and the grains loosen.",
                "Add the crushed roasted cumin, ginger, green chillies, curry leaves and coriander.",
                "Finish with a few drops of mustard oil and serve cool with badi chura and saga bhaja."
            ),
            notes = "Saja pakhala is eaten the same day; basi pakhala is fermented overnight and is even more cooling.",
            tags = listOf("pakhala", "fermented", "summer", "probiotic", "rice", "lunch", "mustard oil"),
            nutrition = n("190 kcal", "5 g", "1 g", "40 g"),
            healthy = true, popular = true
        ),
        Recipe(
            slug = "dalma",
            title = "Dalma",
            mealCategory = "Lunch",
            summary = "The signature Odia one-pot: arhar dal cooked with chunks of seasonal vegetable, no onion or garlic, finished with roasted cumin-chilli powder and panch phutana.",
            minutes = 45, prep = "15 min", cook = "30 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("d83656cffa50b5e597c4e4b26aebbec5617fa720e1ee77d57966de3caa1be0ea"),
            ingredients = listOf("1 cup arhar (toor) dal", "1 raw banana, thickly sliced", "1 cup pumpkin, cubed", "1 brinjal, cubed", "1 small piece raw papaya, cubed", "½ tsp turmeric", "1 tsp panch phutana", "2 dry red chillies", "1 tsp cumin seeds", "1 bay leaf", "1 tbsp ghee or cold-pressed mustard oil", "3 tbsp grated coconut", "Salt", "Coriander leaves"),
            steps = listOf(
                "Rinse the toor dal and pressure-cook it with the vegetables, turmeric and salt for 3–4 whistles until tender.",
                "Dry-roast the cumin seeds and one red chilli, then grind to a coarse bhaja masala.",
                "Heat ghee or mustard oil. Splutter the bay leaf, remaining red chilli and panch phutana.",
                "Pour the tempering over the dal.",
                "Stir in the freshly roasted bhaja masala and most of the coconut; simmer 5 minutes.",
                "Garnish with remaining coconut and coriander. Serve with steamed rice."
            ),
            notes = "Temple-style dalma is strictly satvik — no onion, no garlic. The freshly roasted cumin-chilli powder is essential.",
            tags = listOf("dalma", "toor dal", "dal", "satvik", "one-pot", "lunch", "turmeric", "mustard oil", "coconut"),
            nutrition = n("230 kcal", "12 g", "8 g", "34 g"),
            healthy = true, popular = true
        ),
        Recipe(
            slug = "saga-bhaja",
            title = "Saga Bhaja",
            mealCategory = "Lunch",
            summary = "Seasonal greens stir-fried fast and hot in mustard oil with garlic and dry chilli. The dish that makes a pakhala plate complete.",
            minutes = 15, prep = "10 min", cook = "5 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("6e6d46b02312f7e4e87a3ae2da27e6233677713b27db94edc7592c7c36bc821d"),
            ingredients = listOf("4 cups chopped greens (leutia, amaranth or spinach)", "4 garlic cloves, crushed", "2 dry red chillies, broken", "½ tsp mustard seeds", "½ tsp panch phutana", "1 tbsp cold-pressed mustard oil", "Salt"),
            steps = listOf(
                "Wash the greens thoroughly, chop and drain well.",
                "Heat mustard oil until it just begins to smoke, then lower the heat.",
                "Splutter mustard seeds and panch phutana, add garlic and red chillies.",
                "Add greens and salt. Toss on high flame 3–4 minutes — no lid, no water."
            ),
            notes = "Keep the flame high and the pan uncovered so the greens stay bright and crisp.",
            tags = listOf("saga", "greens", "quick", "lunch", "mustard oil"),
            nutrition = n("70 kcal", "3 g", "4 g", "6 g"),
            healthy = true
        ),
        Recipe(
            slug = "badi-chura",
            title = "Badi Chura",
            mealCategory = "Lunch",
            summary = "Sun-dried biri badi, roasted until it crackles and then crushed with raw onion, garlic, green chilli and raw mustard oil. The crunchy counterpoint to pakhala.",
            minutes = 15, prep = "5 min", cook = "10 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("2a8823c345b91cdace582f82f12f957e6df69096c2f635309431a7ce786c7858"),
            ingredients = listOf("8–10 biri badi (sun-dried lentil dumplings)", "1 small onion, finely chopped", "3 garlic cloves", "2 green chillies", "1 tbsp raw cold-pressed mustard oil", "Salt"),
            steps = listOf(
                "Dry-roast the badi on a tawa over medium flame, turning often, until deeply browned and crisp.",
                "Cool slightly, then crush coarsely in a mortar or by hand.",
                "Pound garlic and green chillies with a pinch of salt.",
                "Mix the crushed badi, garlic-chilli paste, onion and raw mustard oil. Serve alongside pakhala."
            ),
            notes = "The mustard oil goes in raw — that sharp pungency is the signature of badi chura.",
            tags = listOf("badi", "chura", "pakhala", "side", "mustard oil"),
            nutrition = n("130 kcal", "6 g", "3 g", "12 g")
        ),
        Recipe(
            slug = "tomato-khata",
            title = "Tomato Khata",
            mealCategory = "Lunch",
            summary = "The sweet-sour relish that closes an Odia meal — ripe tomatoes simmered with jaggery and a crackling panch phutana tempering.",
            minutes = 25, prep = "5 min", cook = "20 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("5414bdeb86a18d84ec5c6a09f5ef02bb11a499fc4ac9bd7d005a21a90906ad8b"),
            ingredients = listOf("4 ripe tomatoes, roughly chopped", "3 tbsp grated jaggery", "1 tsp panch phutana", "2 dry red chillies", "½ tsp turmeric", "1 tbsp cold-pressed mustard oil", "Salt", "A few raisins or dates (optional)"),
            steps = listOf(
                "Heat mustard oil, splutter panch phutana and broken red chillies.",
                "Add tomatoes, turmeric and salt. Cover and cook 10–12 minutes until collapsed.",
                "Stir in jaggery and raisins if using.",
                "Simmer uncovered 6–8 minutes until glossy. Serve warm or at room temperature."
            ),
            notes = "Made with ou (elephant apple) or raw mango in season; tomato is the year-round staple.",
            tags = listOf("khata", "chutney", "jaggery", "turmeric", "mustard oil", "lunch"),
            nutrition = n("95 kcal", "1 g", "2 g", "22 g"),
            healthy = true
        ),
        Recipe(
            slug = "palli-chatani",
            title = "Palli Chatani",
            mealCategory = "Lunch",
            summary = "The coarse peanut chutney that goes with dahi pakhala in Odia homes — roasted groundnuts pounded with green chilli, ginger and a drop of mustard oil.",
            minutes = 10, prep = "10 min", cook = "No cooking", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("2a8823c345b91cdace582f82f12f957e6df69096c2f635309431a7ce786c7858"),
            ingredients = listOf("¾ cup roasted peanuts", "2 green chillies", "1 inch ginger", "2 cloves garlic (optional)", "1 tsp cold-pressed mustard oil", "½ tsp cumin powder", "½ tsp lime juice", "Salt", "Splash of water"),
            steps = listOf(
                "Dry-roast raw peanuts until skins loosen and rub them off.",
                "Pound peanuts coarsely in a mortar — keep texture rather than blending smooth.",
                "Pound in green chilli, ginger and garlic, then stir in mustard oil, cumin, lime and salt."
            ),
            notes = "Pounded is far better than blended — raw mustard oil gives it the true Odia character.",
            tags = listOf("chatani", "peanut", "chutney", "mustard oil", "no-cook"),
            nutrition = n("200 kcal", "9 g", "3 g", "9 g"),
            healthy = true
        ),
        Recipe(
            slug = "amla-chatani",
            title = "Amla Chatani",
            mealCategory = "Lunch",
            summary = "A tangy amla (anla) chutney that sits on the Odia thali through winter — amla powder pounded with mustard oil, roasted cumin, green chilli and jaggery.",
            minutes = 10, prep = "10 min", cook = "No cooking", servings = "6", difficulty = "Easy",
            imageUri = mediaAsset("5414bdeb86a18d84ec5c6a09f5ef02bb11a499fc4ac9bd7d005a21a90906ad8b"),
            ingredients = listOf("3 tbsp amla powder", "1 tsp roasted cumin powder", "1 green chilli, finely chopped", "1 inch ginger, grated", "1 tbsp grated jaggery", "½ tsp black salt", "2 tbsp cold-pressed mustard oil", "1 tsp lime juice", "3 tbsp warm water"),
            steps = listOf(
                "Soak amla powder in warm water for 5 minutes until it swells.",
                "Add roasted cumin, chilli, ginger, jaggery and salt; pound until the jaggery dissolves.",
                "Stir in mustard oil and lime; rest 10 minutes before serving."
            ),
            notes = "Pair with dahi pakhala, khechedi or plain roti. Stores 2 weeks in a glass jar in the fridge.",
            tags = listOf("amla", "anla", "chutney", "jaggery", "mustard oil"),
            nutrition = n("55 kcal", "1 g", "4 g", "10 g"),
            healthy = true
        ),

        // DINNER
        Recipe(
            slug = "santula",
            title = "Santula",
            mealCategory = "Dinner",
            summary = "Vegetables boiled soft, then barely tempered — the lightest thing on an Odia table and the comfort dish Odia households turn to every week.",
            minutes = 30, prep = "10 min", cook = "20 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("def02a70d95f3ca3775f7dd01921792167c2f4c7a8e5aacf55b5fc87737db78e"),
            ingredients = listOf("1 potato, cubed", "1 brinjal, cubed", "1 cup raw papaya, cubed", "1 cup pumpkin, cubed", "1 tomato, chopped", "2 green chillies, slit", "½ tsp panch phutana", "½ tsp turmeric", "1 tbsp cold-pressed mustard oil", "2 crushed roasted badi (optional)", "Salt", "Coriander leaves"),
            steps = listOf(
                "Boil potato, brinjal, papaya and pumpkin with turmeric, salt and just enough water until tender.",
                "Add the tomato in the last 3 minutes.",
                "Heat mustard oil in a small pan and splutter panch phutana with green chillies.",
                "Pour tempering over the vegetables, fold gently, top with crushed badi and coriander."
            ),
            notes = "Boiled santula uses barely a spoon of oil; for bhaja santula, sauté the vegetables directly.",
            tags = listOf("santula", "light", "low-oil", "dinner", "turmeric", "mustard oil"),
            nutrition = n("120 kcal", "3 g", "5 g", "22 g"),
            healthy = true, popular = true
        ),
        Recipe(
            slug = "besara",
            title = "Besara",
            mealCategory = "Dinner",
            summary = "Seasonal vegetables simmered in a ground mustard paste — pungent, thin-gravied and unmistakably Odia.",
            minutes = 35, prep = "15 min", cook = "20 min", servings = "4", difficulty = "Medium",
            imageUri = mediaAsset("9e7e665ab3027f3c73820b79fa68aab2b2430fbf3b2f2c51f1f87b40ed267ded"),
            ingredients = listOf("2 tbsp mustard seeds", "1 tsp cumin seeds", "2 dry red chillies", "3 garlic cloves (optional)", "1 raw banana, sliced", "1 cup pumpkin, cubed", "1 cup yam or potato, cubed", "1 brinjal, cubed", "½ tsp turmeric", "½ tsp panch phutana", "2 tbsp cold-pressed mustard oil", "Salt"),
            steps = listOf(
                "Soak mustard seeds 15 minutes, then grind with cumin, one red chilli and garlic to a smooth paste.",
                "Boil vegetables with turmeric and salt until just tender; reserve the cooking water.",
                "Heat mustard oil, splutter panch phutana and second red chilli.",
                "Lower heat, fry mustard paste gently 2–3 minutes — never on high flame.",
                "Add vegetables and enough cooking water for a thin gravy; simmer 5–6 minutes."
            ),
            notes = "Mustard paste turns bitter if fried hard or boiled long. Keep the flame low.",
            tags = listOf("besara", "mustard", "mustard oil", "turmeric", "dinner"),
            nutrition = n("160 kcal", "4 g", "6 g", "20 g"),
            healthy = true
        ),
        Recipe(
            slug = "dahi-baigana",
            title = "Dahi Baigana",
            mealCategory = "Dinner",
            summary = "Pan-fried brinjal slices sunk into whisked curd and finished with a crackling mustard-seed tempering. Cool, tangy and ready in twenty minutes.",
            minutes = 25, prep = "10 min", cook = "15 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("b91af9b6fd24afdc7c707aa958af98d498ca7e67af1c26f1029fcce23813419f"),
            ingredients = listOf("2 medium brinjals, sliced into rounds", "1½ cups thick curd, whisked smooth", "½ tsp turmeric", "½ tsp jaggery or sugar", "½ tsp roasted cumin powder", "½ tsp mustard seeds", "6–8 curry leaves", "2 green chillies, slit", "1 dry red chilli", "2 tbsp cold-pressed mustard oil", "Salt", "Coriander leaves"),
            steps = listOf(
                "Rub brinjal rounds with turmeric and salt; rest 10 minutes.",
                "Shallow-fry in mustard oil until golden on both sides and cool slightly.",
                "Whisk curd with salt, jaggery and roasted cumin powder.",
                "Lay brinjal in a shallow dish, pour curd over, and finish with hot mustard-curry leaf tempering."
            ),
            notes = "Let the brinjal cool slightly before adding to curd so the curd stays velvety.",
            tags = listOf("dahi baigana", "brinjal", "curd", "dinner", "mustard oil", "turmeric"),
            nutrition = n("150 kcal", "6 g", "4 g", "14 g"),
            healthy = true
        ),
        Recipe(
            slug = "khechedi",
            title = "Khechedi",
            mealCategory = "Dinner",
            summary = "The Jagannath temple's rice-and-moong khichdi: dry-roasted moong dal, soft rice, turmeric, ghee and whole spices. Satvik and deeply comforting.",
            minutes = 40, prep = "10 min", cook = "30 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("91516444181be46e1c9b9afcbfcec8bff94e98014b60b993e38c0aba2155b8d9"),
            ingredients = listOf("1 cup raw rice", "½ cup split yellow moong dal", "½ tsp turmeric", "1 tsp cumin seeds", "1 bay leaf", "2 cloves", "1 inch cinnamon", "1 inch ginger, grated", "2 green chillies, slit", "2 tbsp ghee", "Salt", "4 cups water"),
            steps = listOf(
                "Dry-roast the moong dal until it smells nutty and turns a shade darker.",
                "Rinse the roasted dal with the rice and drain.",
                "Heat ghee in a pressure cooker. Add cumin, bay leaf, cloves, cinnamon, ginger and chillies.",
                "Stir in rice, dal, turmeric, salt and water. Pressure-cook 3 whistles.",
                "Fluff to a soft porridge-like consistency and serve hot with dalma."
            ),
            notes = "Roasting the moong dal first is the secret to authentic temple khechedi aroma.",
            tags = listOf("khechedi", "moong dal", "satvik", "mahaprasad", "turmeric", "dinner"),
            nutrition = n("280 kcal", "11 g", "5 g", "48 g"),
            healthy = true, popular = true
        ),
        Recipe(
            slug = "kodo-khechedi",
            title = "Kodo Khechedi",
            mealCategory = "Dinner",
            summary = "A millet take on the Puri temple khechedi — kodo (or foxtail) millet and moong dal cooked slow with cumin, turmeric and whole spices.",
            minutes = 40, prep = "10 min", cook = "30 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("91516444181be46e1c9b9afcbfcec8bff94e98014b60b993e38c0aba2155b8d9"),
            ingredients = listOf("¾ cup kodo or foxtail millet", "½ cup split yellow moong dal", "4 cups water", "1 tsp turmeric powder", "1 tsp cumin seeds", "2 cloves & 1 cinnamon stick", "2 bay leaves", "6–8 black peppercorns", "1 inch ginger, crushed", "2 tbsp ghee or mustard oil", "8–10 cashew halves", "Salt"),
            steps = listOf(
                "Rinse millet and moong dal together and drain.",
                "Heat ghee or oil; splutter cumin, cloves, cinnamon, bay leaves, pepper and ginger. Fry cashews till pale gold.",
                "Toast the millet-dal mix 1 minute, add water, turmeric and salt.",
                "Simmer uncovered on low 25–30 minutes until loose and porridgey. Serve hot with dalma."
            ),
            notes = "Millets absorb more water than rice — add a splash of hot water if it tightens up.",
            tags = listOf("khechedi", "kodo", "millet", "moong dal", "turmeric", "dinner"),
            nutrition = n("260 kcal", "11 g", "6 g", "44 g"),
            healthy = true
        ),
        Recipe(
            slug = "kanika",
            title = "Kanika",
            mealCategory = "Dinner",
            summary = "Fragrant sweet ghee rice with cardamom, cinnamon, cashew and raisin — the festive rice of the Odia table and Jagannath temple abadha.",
            minutes = 35, prep = "10 min", cook = "25 min", servings = "4", difficulty = "Medium",
            imageUri = mediaAsset("a97e7bdcc9ac212069eda8b8bd2ec7a0003031ac52e2811b71f85d7b4f3e1236"),
            ingredients = listOf("1½ cups aromatic rice", "3 tbsp ghee", "⅓ cup grated jaggery or sugar", "4 green cardamoms, crushed", "2 cloves", "1 inch cinnamon", "1 bay leaf", "2 tbsp cashews", "2 tbsp raisins", "Pinch of saffron & salt", "2¾ cups water"),
            steps = listOf(
                "Rinse rice gently, soak 20 minutes and drain.",
                "Fry cashews and raisins in ghee until golden; set aside.",
                "Bloom bay leaf, cardamom, cloves and cinnamon in the same ghee.",
                "Toss rice carefully 2 minutes, add water, salt and saffron; cook covered on low till done.",
                "Fold in jaggery off the heat, scatter cashews and raisins, and rest 5 minutes."
            ),
            notes = "Always fold in sweetener at the end so the rice grains stay long and tender.",
            tags = listOf("kanika", "sweet rice", "festive", "mahaprasad", "cardamom", "jaggery", "dinner"),
            nutrition = n("340 kcal", "5 g", "2 g", "62 g"),
            festive = "Rath Yatra"
        ),
        Recipe(
            slug = "chenchudi",
            title = "Chenchudi",
            mealCategory = "Dinner",
            summary = "The everyday Odia dry sabzi — seasonal vegetables cooked in their own moisture with panch phutana, mustard oil and ground coriander.",
            minutes = 25, prep = "10 min", cook = "15 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("def02a70d95f3ca3775f7dd01921792167c2f4c7a8e5aacf55b5fc87737db78e"),
            ingredients = listOf("3 cups mixed vegetables, cubed", "1 tsp panch phutana", "1 tsp turmeric powder", "1 tsp coriander powder", "½ tsp red chilli powder", "¼ tsp garam masala", "2 tbsp cold-pressed mustard oil", "Salt", "Fresh coriander"),
            steps = listOf(
                "Heat mustard oil till lightly smoking, lower flame and splutter panch phutana.",
                "Add firmer vegetables first and sauté 2 minutes.",
                "Stir in turmeric, chilli powder, salt and remaining vegetables; cook covered on low 10–12 minutes without water.",
                "Finish with coriander powder, garam masala and fresh coriander."
            ),
            notes = "Do not burn the fenugreek in the panch phutana — keep the flame medium-low while tempering.",
            tags = listOf("chenchudi", "vegetable", "panch-phutana", "dinner", "mustard oil", "turmeric"),
            nutrition = n("160 kcal", "4 g", "6 g", "22 g"),
            healthy = true
        ),
        Recipe(
            slug = "ashwa-pana",
            title = "Ashwa Pana",
            mealCategory = "Dinner",
            summary = "The warm bedtime drink from Odia households — ashwagandha root powder whisked into warm milk with jaggery, cardamom and a crack of pepper.",
            minutes = 6, prep = "2 min", cook = "4 min", servings = "1", difficulty = "Easy",
            imageUri = mediaAsset("499dc4888c89c6f6314934ce344c6a079650c3301f7a9b42f7724edaee4f1982"),
            ingredients = listOf("1 cup milk (dairy or plant)", "½ tsp ashwagandha root powder", "1 tsp jaggery powder", "Pinch of cardamom powder", "Pinch of cracked black pepper"),
            steps = listOf(
                "Warm milk gently to just below the boil.",
                "Whisk in ashwagandha powder evenly, then stir in jaggery, cardamom and pepper.",
                "Simmer gently 2 minutes and drink warm."
            ),
            notes = "Jaggery and cardamom round off ashwagandha's earthy note. Traditional evening drink.",
            tags = listOf("ashwagandha", "pana", "jaggery", "cardamom", "wellness"),
            nutrition = n("165 kcal", "7 g", carbs = "18 g")
        ),

        // SNACKS & FESTIVE PITHAS
        Recipe(
            slug = "chuda-ghasa",
            title = "Chuda Ghasa",
            mealCategory = "Snacks",
            summary = "Beaten rice rubbed by hand with ghee and jaggery until it softens into a crumbly sweet. A Ganesh and Saraswati Puja offering with zero cooking.",
            minutes = 30, prep = "30 min", cook = "No cooking", servings = "6", difficulty = "Easy",
            imageUri = mediaAsset("ddaf25d6e6dac014fa39ad7c7aa84993fd6f043a59cf4906b414265cc86edbd9"),
            ingredients = listOf("2 cups thin beaten rice (chuda / poha)", "¾ cup grated jaggery", "3 tbsp ghee", "½ cup freshly grated coconut", "½ tsp cardamom powder", "¼ tsp crushed black pepper", "Chopped cashews"),
            steps = listOf(
                "Pulse chuda to a coarse meal while keeping some texture.",
                "Add jaggery and ghee and rub between your palms for 15–20 minutes until the jaggery melts from friction.",
                "Work in coconut, cardamom and crushed pepper; shape and garnish with cashews."
            ),
            notes = "No heat and no water — only palm friction brings chuda ghasa together.",
            tags = listOf("chuda", "poha", "jaggery", "coconut", "cardamom", "festive", "snack"),
            nutrition = n("290 kcal", "3 g", "3 g", "54 g"),
            festive = "Ganesh Puja"
        ),
        Recipe(
            slug = "arisa-pitha",
            title = "Arisa Pitha",
            mealCategory = "Snacks",
            summary = "Ground rice stirred into one-string jaggery syrup, pressed into discs, coated in white sesame and fried crisp at the rim. Keeps for weeks.",
            minutes = 75, prep = "45 min (plus soaking)", cook = "30 min", servings = "8", difficulty = "Hard",
            imageUri = mediaAsset("a286bcc7ff1f197fedf2dae6d7931fac0ee1f625102996bfe1f8e2ed3ea519d2"),
            ingredients = listOf("2 cups raw rice", "1 cup grated jaggery", "½ cup water", "3 tbsp white sesame seeds", "¼ tsp cardamom powder", "Pinch of salt", "Cold-pressed sesame or groundnut oil for frying"),
            steps = listOf(
                "Soak rice 4–8 hours, drain on a cloth till barely damp, then grind and sieve into moist rice flour.",
                "Boil jaggery with water to a one-string syrup stage.",
                "Lower heat and stir in rice flour gradually with cardamom and salt to form a soft dough.",
                "Cool until handleable, flatten into discs, press both sides into white sesame seeds.",
                "Deep-fry on medium flame until golden and crisp at the edges."
            ),
            notes = "The one-string syrup stage decides everything — pull it just as a single thread forms.",
            tags = listOf("arisa", "pitha", "jaggery", "sesame", "festive", "manabasa", "snack"),
            nutrition = n("230 kcal", "3 g", "2 g", "44 g"),
            festive = "Manabasa Gurubara"
        ),
        Recipe(
            slug = "kakara-pitha",
            title = "Kakara Pitha",
            mealCategory = "Snacks",
            summary = "A fried semolina parcel with a coconut, jaggery and fennel filling — crisp at the seam, soft inside.",
            minutes = 50, prep = "25 min", cook = "25 min", servings = "6", difficulty = "Medium",
            imageUri = mediaAsset("bab30c628ba74a932ab460dbf2e8e0a325ec36ef5e13ec332facf38bc7b5863b"),
            ingredients = listOf("1 cup semolina (suji)", "2 cups water", "2 tbsp ghee", "½ tsp fennel powder", "1 cup grated coconut", "½ cup grated jaggery", "¼ tsp cardamom powder", "Chopped cashews & raisins", "Oil for deep-frying"),
            steps = listOf(
                "Cook coconut and jaggery till thick; fold in cardamom, cashews and raisins and cool.",
                "Boil water with ghee, salt and fennel powder; rain in semolina, stirring until it leaves the pan.",
                "Rest 10 minutes, knead smooth while warm, stuff with coconut filling and seal into discs.",
                "Fry on medium flame until golden on both sides."
            ),
            notes = "Knead the suji dough while still warm so the edges seal cleanly.",
            tags = listOf("kakara", "pitha", "coconut", "jaggery", "cardamom", "snack"),
            nutrition = n("270 kcal", "4 g", "3 g", "46 g")
        ),
        Recipe(
            slug = "chhena-poda",
            title = "Chhena Poda",
            mealCategory = "Snacks",
            summary = "Odisha's iconic caramelised baked cheese dessert, born in Dashapalla — fresh chhena kneaded with jaggery, semolina and cardamom, baked dark and smoky.",
            minutes = 75, prep = "20 min", cook = "45 min", servings = "8", difficulty = "Medium",
            imageUri = mediaAsset("dab9c4393113ca4dec2a0049f6606e2116e3039853433ebc9651fc0318bf4055"),
            ingredients = listOf("500 g fresh chhena", "¾ cup grated jaggery or coconut sugar", "3 tbsp semolina (suji)", "½ tsp cardamom powder", "2 tbsp chopped cashews", "2 tbsp raisins", "1 tbsp ghee for greasing"),
            steps = listOf(
                "Knead fresh chhena with the heel of your palm for 8–10 minutes until completely silky.",
                "Work in jaggery, semolina and cardamom; rest 15 minutes, then fold in cashews and raisins.",
                "Line a greased tin with a sal or banana leaf, spread the mixture and level.",
                "Bake at 180°C for 35–45 minutes until the top caramelises dark brown. Cool fully before slicing."
            ),
            notes = "The deeply caramelised crust is the soul of chhena poda — don't pull it out pale.",
            tags = listOf("chhena poda", "dessert", "sweet", "jaggery", "cardamom", "snack"),
            nutrition = n("310 kcal", "11 g", "1 g", "38 g"),
            popular = true
        ),
        Recipe(
            slug = "podo-pitha",
            title = "Podo Pitha",
            mealCategory = "Snacks",
            summary = "The Raja Parba centrepiece — a slow-baked cake of fermented rice, biri dal, coconut, jaggery and cardamom with a dark crust and fragrant middle.",
            minutes = 90, prep = "25 min (plus fermenting)", cook = "65 min", servings = "8", difficulty = "Hard",
            imageUri = mediaAsset("dab9c4393113ca4dec2a0049f6606e2116e3039853433ebc9651fc0318bf4055"),
            ingredients = listOf("1½ cups raw rice", "½ cup husked biri (urad) dal", "1 cup grated coconut", "¾ cup grated jaggery", "½ tsp cardamom powder", "¼ tsp black pepper", "2 tbsp cashews & raisins", "2 tbsp ghee or coconut oil"),
            steps = listOf(
                "Soak rice and biri dal 5–6 hours, grind coarse and thick, add salt and ferment 6 hours.",
                "Cook coconut and jaggery into a thick filling with cardamom, pepper, cashews and raisins.",
                "Fold filling into batter, pour into a greased heavy kadhai or tin.",
                "Cover tightly and slow-bake on lowest flame (or 160°C) for 60–70 minutes until deeply crusted."
            ),
            notes = "Rest 15 minutes before unmoulding so the caramelised crust sets cleanly.",
            tags = listOf("pitha", "podo", "raja", "festival", "urad dal", "coconut", "jaggery", "cardamom"),
            nutrition = n("295 kcal", "7 g", "4 g", "52 g"),
            popular = true, festive = "Raja Parba"
        ),
        Recipe(
            slug = "til-nadia-ladoo",
            title = "Til Nadia Ladoo",
            mealCategory = "Snacks",
            summary = "Toasted white sesame, coconut and warm jaggery rolled into crisp Makar Sankranti ladoos.",
            minutes = 25, prep = "10 min", cook = "15 min", servings = "16 ladoos", difficulty = "Easy",
            imageUri = mediaAsset("a286bcc7ff1f197fedf2dae6d7931fac0ee1f625102996bfe1f8e2ed3ea519d2"),
            ingredients = listOf("1 cup white sesame seeds (til)", "¾ cup grated jaggery", "½ cup desiccated or fresh coconut", "¼ tsp cardamom powder", "1 tsp cold-pressed coconut oil"),
            steps = listOf(
                "Dry-roast sesame on low flame until popping and nutty; lightly toast coconut.",
                "Melt jaggery with oil until bubbling at soft-ball stage.",
                "Off the heat, stir in sesame, coconut and cardamom; roll into tight ladoos with greased palms while warm."
            ),
            notes = "Pull the jaggery just at soft-ball stage so the ladoos stay crisp without turning rock hard.",
            tags = listOf("til", "sesame", "coconut", "jaggery", "ladoo", "sankranti", "snack"),
            nutrition = n("165 kcal", "4 g", "3 g", "18 g"),
            festive = "Makar Sankranti"
        ),
        Recipe(
            slug = "mudhi-mishrana",
            title = "Mudhi Mishrana",
            mealCategory = "Snacks",
            summary = "Cuttack's iconic evening snack — crisp puffed rice or millet puffs tossed with pungent mustard oil, roasted chana, peanuts, onion and green chilli.",
            minutes = 10, prep = "10 min", cook = "No cooking", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("ddaf25d6e6dac014fa39ad7c7aa84993fd6f043a59cf4906b414265cc86edbd9"),
            ingredients = listOf("4 cups puffed rice or millet puffs (mudhi)", "¼ cup roasted chana", "¼ cup roasted peanuts", "1 small onion, finely chopped", "1–2 green chillies, chopped", "2 tbsp cold-pressed mustard oil", "1 tsp lime juice", "½ tsp chaat masala", "Salt & fresh coriander"),
            steps = listOf(
                "Combine crisp mudhi, roasted chana and peanuts in a wide bowl.",
                "Add onion, green chilli and coriander.",
                "Drizzle cold-pressed mustard oil, lime juice, chaat masala and salt; toss gently and eat immediately."
            ),
            notes = "Always add salt at the very last second so the mudhi stays crisp.",
            tags = listOf("mudhi", "mishrana", "snack", "cuttack", "mustard oil"),
            nutrition = n("220 kcal", "8 g", "4 g", "28 g"),
            healthy = true, popular = true
        ),
        Recipe(
            slug = "kadali-manja-bara",
            title = "Kadali Manja Bara",
            mealCategory = "Snacks",
            summary = "Ripe banana and besan fritters sweetened with jaggery and scented with fennel — a coastal Odisha monsoon favourite.",
            minutes = 20, prep = "10 min", cook = "10 min", servings = "4", difficulty = "Easy",
            imageUri = mediaAsset("8b53e9673324258f92a40c1999fc92262ae92ff3e634be35e0edb01c2319f219"),
            ingredients = listOf("3 ripe bananas, mashed", "¾ cup besan (gram flour)", "2 tbsp rice flour", "3 tbsp grated jaggery", "¼ tsp cardamom & pinch of fennel", "Pinch of salt", "Cold-pressed groundnut oil for frying"),
            steps = listOf(
                "Mash bananas smooth, then whisk in besan, rice flour, jaggery, spices and salt.",
                "Drop spoonfuls into medium-hot groundnut oil and fry 3–4 minutes per side until deep golden."
            ),
            notes = "Serve warm with a steaming cup of masala chai or tulasi chaha.",
            tags = listOf("banana", "besan", "bara", "snack", "jaggery"),
            nutrition = n("250 kcal", "6 g", "4 g", "40 g"),
            popular = true
        ),
        Recipe(
            slug = "nadia-ladoo",
            title = "Nadia Ladoo",
            mealCategory = "Snacks",
            summary = "Palm-pressed coconut and jaggery ladoos offered at Lakshmi Puja and Kartika — naturally sweet with zero refined sugar.",
            minutes = 25, prep = "10 min", cook = "15 min", servings = "14 ladoos", difficulty = "Easy",
            imageUri = mediaAsset("bab30c628ba74a932ab460dbf2e8e0a325ec36ef5e13ec332facf38bc7b5863b"),
            ingredients = listOf("2 cups desiccated or freshly grated coconut", "1 cup grated jaggery", "½ tsp cardamom powder", "2 tbsp chopped cashews", "1 tsp cold-pressed coconut oil"),
            steps = listOf(
                "Lightly toast coconut on low heat 2 minutes without browning.",
                "Melt jaggery with coconut oil to soft-ball stage, then fold in coconut, cardamom and cashews.",
                "Press warm portions into tight walnut-sized ladoos."
            ),
            notes = "If using desiccated coconut, add 2 tbsp warm water to the jaggery so it binds smoothly.",
            tags = listOf("nadia", "ladoo", "coconut", "jaggery", "cardamom", "festive", "snack"),
            nutrition = n("150 kcal", "2 g", "3 g", "16 g"),
            festive = "Lakshmi Puja"
        )
    )

    val festivalCollections: List<FestivalCollection> = listOf(
        FestivalCollection("raja", "Raja Parba", "June · Monsoon") { r ->
            r.festive?.contains("Raja", ignoreCase = true) == true || r.slug in setOf("podo-pitha", "kakara-pitha", "chakuli-pitha")
        },
        FestivalCollection("rathyatra", "Rath Yatra & Abadha", "June–July") { r ->
            r.festive?.contains("Rath", ignoreCase = true) == true || r.slug in setOf("kanika", "khechedi", "dalma", "arisa-pitha")
        },
        FestivalCollection("pakhala", "Pakhala Dibasa", "20 March · Summer") { r ->
            r.slug in setOf("dahi-pakhala", "badi-chura", "saga-bhaja", "palli-chatani", "chatua-pana", "mandia-ambili")
        },
        FestivalCollection("prathamastami", "Prathamastami & Puja", "Autumn–Winter") { r ->
            r.festive in setOf("Prathamastami", "Ganesh Puja", "Lakshmi Puja", "Manabasa Gurubara")
        },
        FestivalCollection("sankranti", "Makar Sankranti", "January · Harvest") { r ->
            r.festive?.contains("Sankranti", ignoreCase = true) == true || r.slug in setOf("til-nadia-ladoo", "chuda-ghasa", "nadia-ladoo")
        }
    )

    val heritageChapters: List<HeritageChapter> = listOf(
        HeritageChapter(
            id = "mandia",
            kicker = "CHAPTER 1",
            title = "Mandia — the hill grain",
            body = "In Odia, ragi is called mandia. Along with other small millets, it has long been grown and eaten in the hilly districts of southern and western Odisha, where it is cooked as a porridge (mandia jau) or a cooling fermented drink (ambili), and ground into flour.",
            imageUri = mobileAsset("cc_millets-400.webp"),
            linkLabel = "Shop millets & grains",
            targetCategorySlug = "organic-millets-grains"
        ),
        HeritageChapter(
            id = "chaula",
            kicker = "CHAPTER 2",
            title = "Chaula — rice at the centre of the plate",
            body = "Rice (chaula) is the heart of an Odia meal. Leftover cooked rice soaked overnight in water becomes pakhala — so loved that the state marks Pakhala Dibasa every year on 20 March.",
            imageUri = mobileAsset("hero-960.webp"),
            linkLabel = "Shop rice",
            targetSearchQuery = "rice"
        ),
        HeritageChapter(
            id = "dali",
            kicker = "CHAPTER 3",
            title = "Dali, besara and the everyday kitchen",
            body = "Home cooking leans on dals (dali), whole spices and mustard. Besara — a ground mustard paste — and the five-spice tempering pancha phutana give many Odia dishes their distinct flavour.",
            imageUri = mobileAsset("heritage-960.webp"),
            linkLabel = "Shop pulses & dals",
            targetCategorySlug = "organic-pulses-dals"
        ),
        HeritageChapter(
            id = "sorisa",
            kicker = "CHAPTER 4",
            title = "Sorisa — mustard in the pan",
            body = "Mustard (sorisa) appears twice in the Odia kitchen: as seeds for tempering and paste, and as the pungent wood-pressed mustard oil many households still cook with.",
            imageUri = mobileAsset("cc_oils-400.webp"),
            linkLabel = "Shop cold-pressed oils",
            targetCategorySlug = "cold-pressed-oils"
        ),
        HeritageChapter(
            id = "konark",
            kicker = "CHAPTER 5",
            title = "Food as part of culture",
            body = "From temple kitchens in Puri to village festivals, food in Odisha is tied to ritual, season and community. The great stone wheel of Konark's Sun Temple, a UNESCO World Heritage Site, is a fitting symbol of that unbroken cycle.",
            imageUri = mobileAsset("b_konark-1080.webp"),
            linkLabel = "Explore all staples",
            targetCategorySlug = null
        )
    )

    val faqs: List<FaqItem> = listOf(
        FaqItem(
            question = "How does free shipping work?",
            answer = "Orders of ₹499 or more qualify for free delivery across India. Orders below ₹499 carry a flat ₹49 shipping fee."
        ),
        FaqItem(
            question = "How do AaharNest Coins work?",
            answer = "You earn AaharNest Coins on every confirmed order (roughly 1 coin per ₹25 spent). At checkout, 1 Coin equals ₹1 off, redeemable up to 20% of your order subtotal."
        ),
        FaqItem(
            question = "Why do some products show a certification transparency note?",
            answer = "We only display organic certification badges and FSSAI licence numbers once verified batch records are attached by the producer. Until then, we show full ingredients, sourcing belt, shelf life and storage details openly."
        ),
        FaqItem(
            question = "Can I search using Odia ingredient names?",
            answer = "Yes! Search for familiar Odia names like mandia (ragi), muga dali (moong dal), sorisha tela (mustard oil), chuda (poha), chatua (sattu) or haladi (turmeric) in the Shop search bar."
        ),
        FaqItem(
            question = "Which payment methods are supported?",
            answer = "Cash on Delivery (COD) is available immediately in this app. Online UPI/Card checkout via Razorpay requires live merchant gateway credentials and is marked as Coming Soon."
        )
    )

    private val bySlug: Map<String, Recipe> = allRecipes.associateBy { it.slug }

    fun recipeBySlug(slug: String): Recipe? = bySlug[slug]

    fun recipesForProduct(product: Product): List<Recipe> {
        val explicit = product.recipeSlugs.mapNotNull { bySlug[it] }
        if (explicit.isNotEmpty()) return explicit.take(5)
        val terms = listOf(product.subcategory, product.odiaName.substringBefore(" "))
            .map { it.trim().lowercase() }
            .filter { it.length >= 3 }
        return allRecipes.filter { r ->
            val blob = (r.ingredients + r.tags).joinToString(" ").lowercase()
            terms.any { blob.contains(it) }
        }.take(5)
    }
}
