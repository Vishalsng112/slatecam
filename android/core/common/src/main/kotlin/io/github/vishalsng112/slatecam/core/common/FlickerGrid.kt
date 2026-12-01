package io.github.vishalsng112.slatecam.core.common

import java.util.Locale

/**
 * Mains flicker periods.
 *
 * Camera2 only honours `CONTROL_AE_ANTIBANDING_MODE` while auto-exposure owns
 * the sensor, so the app uses the mains frequency to pick the shutter floor:
 * two flicker periods avoid the low-frame-rate ghosting the camera must avoid.
 * The light under 50 Hz mains pulses at 100 Hz (10 ms), under 60 Hz at 120 Hz
 * (1/120 s).
 *
 * `auto` cannot be read back after AE is disabled. The fallback is the device
 * region's mains frequency, defaulting to 50 Hz (most of the world) when the
 * region is unknown. This is environment data, not a per-model branch.
 */
object FlickerGrid {

    private const val NS_PER_SECOND = 1_000_000_000L

    /** One 100 Hz flicker period. */
    const val FIFTY_HZ_STEP_NS = NS_PER_SECOND / 100L

    /** One 120 Hz flicker period. */
    const val SIXTY_HZ_STEP_NS = NS_PER_SECOND / 120L

    /**
     * Countries with a 60 Hz public supply. Everywhere else, and for an empty
     * or unknown region, the safe default is 50 Hz. Japan is intentionally
     * omitted because its regions use both frequencies.
     */
    private val SIXTY_HZ_REGIONS = setOf(
        "US", "CA", "MX", "BR", "CL", "PE", "CO", "VE", "EC",
        "PA", "PR", "DO", "GT", "HN", "SV", "NI", "CR", "JM", "TT", "BS",
        "CU", "HT", "BB", "BZ", "GD", "LC", "VC", "AG", "DM", "KN",
        "KR", "TW", "PH", "SA", "GU", "AS",
    )

    /**
     * Mains period for an anti-banding mode, or `null` when the mode is `off`
     * and the generic 50 Hz floor applies.
     */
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
