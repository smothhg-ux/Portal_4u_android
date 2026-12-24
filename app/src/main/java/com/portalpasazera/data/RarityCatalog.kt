package com.portalpasazera.data

/**
 * Rarity / collector metadata for PKP Intercity services.
 *
 * The catalogue is a plain, extensible rule set: entries can be added by train
 * number, by train name, or as a per-category fallback. The UI only renders
 * enums, so all wording lives in strings.xml and new rules need no UI changes.
 */
enum class RarityTier { COMMON, UNCOMMON, RARE, LEGENDARY }

enum class ServiceFrequency { DAILY, LIMITED, RARE_RUNS, ENDANGERED }

enum class RouteStatus { STABLE, AT_RISK, SEASONAL }

enum class BoardValue { LOW, MEDIUM, HIGH, VERY_HIGH }

enum class BoardNote { MODERN_SCREENS, MIXED_DISPLAY, CLASSIC_PLASTIC, LEGENDARY_PLASTIC }

/** Rarity plus whether it came from an explicit rule or a category fallback. */
data class RarityMatch(
    val rarity: TrainRarity,
    val explicit: Boolean
)

data class TrainRarity(
    val tier: RarityTier,
    val frequency: ServiceFrequency,
    val routeStatus: RouteStatus,
    val boardValue: BoardValue,
    val boardNote: BoardNote
)

object TrainRarityCatalog {

    val intercityCategories: Set<TrainCategory> = setOf(
        TrainCategory.IC,
        TrainCategory.EIC,
        TrainCategory.EIP,
        TrainCategory.EC,
        TrainCategory.TLK
    )

    fun isIntercity(train: TrainService): Boolean = train.category in intercityCategories

    /** Rules by exact train number, e.g. "38110". Highest priority. */
    private val byNumber: Map<String, TrainRarity> = mapOf(
        "3520" to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY),
        "3521" to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY),
        "1502" to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.LOW, BoardNote.MODERN_SCREENS),
        "1511" to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.LOW, BoardNote.MODERN_SCREENS),
        "4500" to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.LOW, BoardNote.MODERN_SCREENS),
        "6110" to TrainRarity(RarityTier.UNCOMMON, ServiceFrequency.LIMITED, RouteStatus.STABLE, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY),
        "1412" to TrainRarity(RarityTier.UNCOMMON, ServiceFrequency.LIMITED, RouteStatus.AT_RISK, BoardValue.HIGH, BoardNote.CLASSIC_PLASTIC),
        "83412" to TrainRarity(RarityTier.RARE, ServiceFrequency.RARE_RUNS, RouteStatus.AT_RISK, BoardValue.HIGH, BoardNote.CLASSIC_PLASTIC),
        "38110" to TrainRarity(RarityTier.LEGENDARY, ServiceFrequency.ENDANGERED, RouteStatus.AT_RISK, BoardValue.VERY_HIGH, BoardNote.LEGENDARY_PLASTIC),
        "1300" to TrainRarity(RarityTier.UNCOMMON, ServiceFrequency.LIMITED, RouteStatus.SEASONAL, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY)
    )

    /** Rules by train name, e.g. "Małopolska". Used when the number has no entry. */
    private val byName: Map<String, TrainRarity> = mapOf(
        "Tatry" to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY),
        "Neptun" to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.LOW, BoardNote.MODERN_SCREENS),
        "Batory" to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.LOW, BoardNote.MODERN_SCREENS),
        "Fredro" to TrainRarity(RarityTier.UNCOMMON, ServiceFrequency.LIMITED, RouteStatus.STABLE, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY),
        "Silesia" to TrainRarity(RarityTier.UNCOMMON, ServiceFrequency.LIMITED, RouteStatus.AT_RISK, BoardValue.HIGH, BoardNote.CLASSIC_PLASTIC),
        "Małopolska" to TrainRarity(RarityTier.LEGENDARY, ServiceFrequency.ENDANGERED, RouteStatus.AT_RISK, BoardValue.VERY_HIGH, BoardNote.LEGENDARY_PLASTIC),
        "Krakus" to TrainRarity(RarityTier.UNCOMMON, ServiceFrequency.LIMITED, RouteStatus.SEASONAL, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY),
        "Polonia" to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.LOW, BoardNote.MODERN_SCREENS),
        "Baltic" to TrainRarity(RarityTier.UNCOMMON, ServiceFrequency.LIMITED, RouteStatus.SEASONAL, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY)
    )

    /** Fallback per category when no number/name rule matches. */
    private val byCategory: Map<TrainCategory, TrainRarity> = mapOf(
        TrainCategory.IC to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY),
        TrainCategory.EIC to TrainRarity(RarityTier.UNCOMMON, ServiceFrequency.LIMITED, RouteStatus.STABLE, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY),
        TrainCategory.EIP to TrainRarity(RarityTier.COMMON, ServiceFrequency.DAILY, RouteStatus.STABLE, BoardValue.LOW, BoardNote.MODERN_SCREENS),
        TrainCategory.EC to TrainRarity(RarityTier.UNCOMMON, ServiceFrequency.LIMITED, RouteStatus.STABLE, BoardValue.MEDIUM, BoardNote.MIXED_DISPLAY),
        TrainCategory.TLK to TrainRarity(RarityTier.RARE, ServiceFrequency.RARE_RUNS, RouteStatus.AT_RISK, BoardValue.HIGH, BoardNote.CLASSIC_PLASTIC)
    )

    fun resolve(train: TrainService): RarityMatch? {
        if (!isIntercity(train)) return null
        byNumber[train.number]?.let { return RarityMatch(it, explicit = true) }
        train.name?.let { byName[it] }?.let { return RarityMatch(it, explicit = true) }
        byCategory[train.category]?.let { return RarityMatch(it, explicit = false) }
        return null
    }
}
