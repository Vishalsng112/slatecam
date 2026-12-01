package io.github.vishalsng112.slatecam.core.common

import java.util.Locale


object FlickerGrid {

    private const val NS_PER_SECOND = 1_000_000_000L

    const val FIFTY_HZ_STEP_NS = NS_PER_SECOND / 100L

    const val SIXTY_HZ_STEP_NS = NS_PER_SECOND / 120L


    private val SIXTY_HZ_REGIONS = setOf(
        "US", "CA", "MX", "BR", "CL", "PE", "CO", "VE", "EC",
        "PA", "PR", "DO", "GT", "HN", "SV", "NI", "CR", "JM", "TT", "BS",
        "CU", "HT", "BB", "BZ", "GD", "LC", "VC", "AG", "DM", "KN",
        "KR", "TW", "PH", "SA", "GU", "AS",
    )


    fun stepNs(antibanding: String, region: String? = Locale.getDefault().country): Long? =
        when (antibanding) {
            "50hz" -> FIFTY_HZ_STEP_NS
            "60hz" -> SIXTY_HZ_STEP_NS
            "auto" -> if (region?.uppercase(Locale.US) in SIXTY_HZ_REGIONS) {
                SIXTY_HZ_STEP_NS
            } else {
                FIFTY_HZ_STEP_NS
            }
            else -> null
        }
}
