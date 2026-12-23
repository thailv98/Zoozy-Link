package com.zoozy.link.game.engine.economy

/** How a cosmetic item becomes available. */
sealed interface UnlockRule {
    data object Free : UnlockRule
    data class ReachLevel(val level: Int) : UnlockRule
    data class Coins(val price: Int) : UnlockRule
    data object ThemeBundle : UnlockRule
    data object Premium : UnlockRule
}

data class Animal(val id: String, val name: String, val packId: String)

data class AnimalPack(val id: String, val name: String, val description: String, val unlock: UnlockRule, val animals: List<Animal>)

data class BoardTheme(val id: String, val name: String, val unlock: UnlockRule)

/** All collectible content. Visual definitions live in the design system keyed by these ids. */
object ContentCatalog {

    private fun pack(id: String, name: String, description: String, unlock: UnlockRule, vararg animals: Pair<String, String>) =
        AnimalPack(id, name, description, unlock, animals.map { (aid, aname) -> Animal(aid, aname, id) })

    val packs: List<AnimalPack> = listOf(
        pack(
            "farm", "Farm Friends", "The cozy crew from the barnyard.", UnlockRule.Free,
            "cat" to "Mochi the Cat", "dog" to "Biscuit the Pup", "bunny" to "Clover the Bunny", "pig" to "Peaches the Piglet",
            "cow" to "Daisy the Calf", "chick" to "Pip the Chick", "sheep" to "Cotton the Lamb", "mouse" to "Nibbles the Mouse",
            "duck" to "Puddle the Duckling", "hamster" to "Pudding the Hamster",
        ),
        pack(
            "forest", "Forest Pals", "Woodland neighbors full of mischief.", UnlockRule.Free,
            "fox" to "Ember the Fox", "bear" to "Honey the Bear", "raccoon" to "Bandit the Raccoon", "owl" to "Hoot the Owl",
            "deer" to "Fawn the Deer", "hedgehog" to "Prickle the Hedgehog", "frog" to "Lily the Frog", "squirrel" to "Acorn the Squirrel",
            "badger" to "Stripe the Badger", "wolf" to "Echo the Wolf Pup",
        ),
        pack(
            "jungle", "Jungle Crew", "Loud, bright and always on the move.", UnlockRule.ReachLevel(40),
            "lion" to "Sunny the Lion", "tiger" to "Tango the Tiger", "monkey" to "Mango the Monkey", "panda" to "Bao the Panda",
            "elephant" to "Peanut the Elephant", "koala" to "Gumdrop the Koala", "giraffe" to "Twiga the Giraffe", "zebra" to "Zuzu the Zebra",
        ),
        pack(
            "arctic", "Arctic Buddies", "Chilly cuties from the frozen north.", UnlockRule.Coins(1500),
            "penguin" to "Waddles the Penguin", "seal" to "Splash the Seal", "polar" to "Frost the Polar Bear", "walrus" to "Tusk the Walrus",
            "arcticfox" to "Flurry the Snow Fox", "orca" to "Wave the Orca",
        ),
        pack(
            "mythic", "Mythic Wonders", "Legendary friends for Premium players.", UnlockRule.Premium,
            "unicorn" to "Stardust the Unicorn", "dragon" to "Blaze the Dragon", "phoenix" to "Flare the Phoenix", "griffin" to "Gale the Griffin",
            "kitsune" to "Moon the Kitsune", "yeti" to "Snowball the Yeti",
        ),
    )

    val animals: List<Animal> = packs.flatMap { it.animals }

    val themes: List<BoardTheme> = listOf(
        BoardTheme("meadow", "Sunny Meadow", UnlockRule.Free),
        BoardTheme("ocean", "Bubble Ocean", UnlockRule.Free),
        BoardTheme("sunset", "Peach Sunset", UnlockRule.ReachLevel(25)),
        BoardTheme("candy", "Candy Clouds", UnlockRule.Coins(800)),
        BoardTheme("autumn", "Maple Autumn", UnlockRule.ThemeBundle),
        BoardTheme("snow", "Snowy Night", UnlockRule.ThemeBundle),
        BoardTheme("lagoon", "Lagoon Glow", UnlockRule.ThemeBundle),
        BoardTheme("galaxy", "Starry Galaxy", UnlockRule.Premium),
        BoardTheme("aurora", "Aurora Dream", UnlockRule.Premium),
    )

    fun pack(id: String): AnimalPack? = packs.firstOrNull { it.id == id }
    fun theme(id: String): BoardTheme? = themes.firstOrNull { it.id == id }

    /**
     * Ordered animal ids used to render tile types. The player's chosen pack leads, followed by every
     * other unlocked animal so even large boards always have enough distinct faces.
     */
    fun tileAnimals(selectedPackId: String, unlockedPackIds: Set<String>): List<Animal> {
        val unlocked = packs.filter { it.id in unlockedPackIds || it.unlock == UnlockRule.Free }
        val lead = unlocked.firstOrNull { it.id == selectedPackId }
        val ordered = listOfNotNull(lead) + unlocked.filter { it.id != selectedPackId }
        val result = ordered.flatMap { it.animals }
        // Free packs alone provide 20 animals; pad from all packs to support the largest boards.
        return if (result.size >= MAX_TILE_TYPES) result else result + animals.filter { it !in result }.take(MAX_TILE_TYPES - result.size)
    }

    const val MAX_TILE_TYPES = 28

    /** Whether an unlock rule is satisfied, ignoring coin purchases (tracked separately). */
    fun isUnlockedBy(rule: UnlockRule, highestLevelCleared: Int, premium: Boolean, themeBundle: Boolean, purchasedWithCoins: Boolean): Boolean =
        when (rule) {
            UnlockRule.Free -> true
            is UnlockRule.ReachLevel -> highestLevelCleared >= rule.level || premium
            is UnlockRule.Coins -> purchasedWithCoins || premium
            UnlockRule.ThemeBundle -> themeBundle || premium
            UnlockRule.Premium -> premium
        }
}
