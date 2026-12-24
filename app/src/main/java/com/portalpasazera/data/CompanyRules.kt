package com.portalpasazera.data

data class CompanyInfo(val id: String, val label: String)

/** User-selected options applied to the board after the raw filters. */
data class CompanyProcessing(
    val sortByActual: Boolean = true,
    val groupIntercity: Boolean = true,
    val splitIntercity: Boolean = false,
    val visibleCompanyIds: Set<String> = emptySet(),
    val limitPerCompany: Int = 0
)

/**
 * Company (operator) rules for the board:
 * - PKP Intercity can be grouped (IC/EIC/EIP/EC/TLK as one operator) or split;
 * - only the selected companies are shown (empty set = all);
 * - an optional per-company limit is applied after sorting by effective time.
 */
object CompanyRules {

    val intercityCategories: Set<TrainCategory> = setOf(
        TrainCategory.IC,
        TrainCategory.EIC,
        TrainCategory.EIP,
        TrainCategory.EC,
        TrainCategory.TLK
    )

    fun companyFor(train: TrainService, groupIntercity: Boolean, splitIntercity: Boolean): CompanyInfo {
        val carrier = train.carrier
        if (groupIntercity && carrier.id == "pkp" && train.category in intercityCategories) {
            return if (splitIntercity) {
                CompanyInfo(
                    id = "pkp-${train.category.label}",
                    label = "PKP Intercity · ${train.category.label}"
                )
            } else {
                CompanyInfo(id = "pkp", label = "PKP Intercity")
            }
        }
        return CompanyInfo(id = carrier.id, label = carrierLabel(carrier))
    }

    /** Operator names are proper nouns, so they are not translated. */
    fun carrierLabel(carrier: Carrier): String = when (carrier.id) {
        "pkp" -> "PKP Intercity"
        "km" -> "Koleje Mazowieckie"
        "skm" -> "SKM"
        "pr" -> "Polregio"
        "wkd" -> "WKD"
        else -> carrier.shortName
    }

    fun knownCompanies(
        carriers: List<Carrier>,
        groupIntercity: Boolean,
        splitIntercity: Boolean
    ): List<CompanyInfo> {
        val base = carriers.map { CompanyInfo(it.id, carrierLabel(it)) }
        if (!groupIntercity) return base
        val others = base.filterNot { it.id == "pkp" }
        return if (splitIntercity) {
            val split = intercityCategories
                .sortedBy { it.label }
                .map { CompanyInfo("pkp-${it.label}", "PKP Intercity · ${it.label}") }
            split + others
        } else {
            listOf(CompanyInfo("pkp", "PKP Intercity")) + others
        }
    }

    /** Estimated time when available, otherwise the scheduled time. */
    fun effectiveMinutes(entry: StationBoardEntry, sortByActual: Boolean): Int {
        val time = if (sortByActual) entry.actualTime else entry.time
        return time.hour * 60 + time.minute
    }

    fun process(
        entries: List<StationBoardEntry>,
        options: CompanyProcessing
    ): List<StationBoardEntry> {
        val sorted = entries.sortedWith(compareBy<StationBoardEntry>(
            { it.train.serviceDate ?: java.time.LocalDate.MIN },
            { effectiveMinutes(it, options.sortByActual) }
        ))
        val visible = if (options.visibleCompanyIds.isEmpty()) {
            sorted
        } else {
            sorted.filter { entry ->
                companyFor(entry.train, options.groupIntercity, options.splitIntercity).id in
                    options.visibleCompanyIds
            }
        }
        if (options.limitPerCompany <= 0) return visible
        val counts = mutableMapOf<String, Int>()
        return visible.filter { entry ->
            val id = companyFor(entry.train, options.groupIntercity, options.splitIntercity).id
            val count = counts[id] ?: 0
            if (count >= options.limitPerCompany) {
                false
            } else {
                counts[id] = count + 1
                true
            }
        }
    }
}

