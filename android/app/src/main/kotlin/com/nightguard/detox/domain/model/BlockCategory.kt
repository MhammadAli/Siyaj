package com.nightguard.detox.domain.model

import java.util.Locale

enum class BlockCategory(
    val bitFlag: Long,
    val categoryCode: String,
    val blockTitle: String,
    val blockMessageFormat: String
) {
    ADULT(
        bitFlag = 1L shl 0,
        categoryCode = "ADULT",
        blockTitle = "Adult Content Blocked",
        blockMessageFormat = "Access to adult content (%s) is restricted by Siyaj."
    ),
    DRUGS(
        bitFlag = 1L shl 1,
        categoryCode = "DRUGS",
        blockTitle = "Drugs Site Blocked",
        blockMessageFormat = "Access to drugs-related content (%s) is restricted by Siyaj."
    ),
    GAMBLING(
        bitFlag = 1L shl 2,
        categoryCode = "GAMBLING",
        blockTitle = "Gambling Site Blocked",
        blockMessageFormat = "Access to gambling websites (%s) is restricted by Siyaj."
    ),
    DATING(
        bitFlag = 1L shl 3,
        categoryCode = "DATING",
        blockTitle = "Dating Site Blocked",
        blockMessageFormat = "Access to dating sites (%s) is restricted by Siyaj."
    );

    fun formatMessage(domain: String): String =
        String.format(Locale.US, blockMessageFormat, domain)

    companion object {
        val ALL_MASK: Long = (1L shl 0) or (1L shl 1) or (1L shl 2) or (1L shl 3)

        fun firstMatching(mask: Long): BlockCategory? =
            entries.firstOrNull { (mask and it.bitFlag) != 0L }

        fun buildMask(
            adultEnabled: Boolean,
            drugsEnabled: Boolean,
            gamblingEnabled: Boolean,
            datingEnabled: Boolean = false
        ): Long {
            var mask = 0L
            if (adultEnabled) mask = mask or ADULT.bitFlag
            if (drugsEnabled) mask = mask or DRUGS.bitFlag
            if (gamblingEnabled) mask = mask or GAMBLING.bitFlag
            if (datingEnabled) mask = mask or DATING.bitFlag
            return mask
        }
    }
}
