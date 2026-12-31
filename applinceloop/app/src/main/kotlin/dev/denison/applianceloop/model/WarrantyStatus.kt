package dev.denison.applianceloop.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class WarrantyStatus {
    EXPIRED,
    EXPIRING_SOON,
    ACTIVE
}

/**
 * Calculates warranty status using inclusive calendar dates.
 *
 * - Today or a later expiry date is covered by the warranty.
 * - On the expiry date, the remaining day count is 0, so it is EXPIRING_SOON.
 * - Negative remaining days mean the warranty expired before today.
 */
fun calculateWarrantyStatus(today: LocalDate, expiry: LocalDate): WarrantyStatus {
    val remainingDays = ChronoUnit.DAYS.between(today, expiry)

    return when {
        remainingDays < 0L -> WarrantyStatus.EXPIRED
        remainingDays <= 30L -> WarrantyStatus.EXPIRING_SOON
        else -> WarrantyStatus.ACTIVE
    }
}

fun sortAppliancesForDashboard(records: List<Appliance>, today: LocalDate): List<Appliance> {
    return records.sortedWith { left, right ->
        val leftStatus = calculateWarrantyStatus(today, left.expiryDate.toLocalDateUtc())
        val rightStatus = calculateWarrantyStatus(today, right.expiryDate.toLocalDateUtc())
        val leftExpired = leftStatus == WarrantyStatus.EXPIRED
        val rightExpired = rightStatus == WarrantyStatus.EXPIRED

        when {
            leftExpired != rightExpired -> if (leftExpired) 1 else -1
            leftExpired -> right.expiryDate.compareTo(left.expiryDate)
            else -> left.expiryDate.compareTo(right.expiryDate)
        }
    }
}

private fun Long.toLocalDateUtc(): LocalDate =
    java.time.Instant.ofEpochMilli(this).atZone(java.time.ZoneOffset.UTC).toLocalDate()
