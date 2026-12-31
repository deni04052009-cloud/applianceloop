package dev.denison.applianceloop.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * A locally stored appliance record.
 *
 * Dates are Unix timestamps in milliseconds. They are stored in UTC so a device
 * timezone change does not silently alter the purchase or warranty dates.
 */
data class Appliance(
    val id: Long,
    val name: String,
    val purchaseDate: Long,
    val warrantyMonths: Int,
    val expiryDate: Long,
    val servicePhone: String? = null,
    val billPath: String? = null,
    val warrantyCardPath: String? = null,
    val expiryOverride: Boolean = false
) {
    init {
        require(id >= 0L) { "Appliance ID must not be negative" }
        require(name.trim().length in 1..80) { "Appliance name must contain 1 to 80 characters" }
        require(warrantyMonths in 1..1200) { "Warranty months must be between 1 and 1200" }
        require(purchaseDate >= 0L) { "Purchase date must not be negative" }
        require(expiryDate >= 0L) { "Expiry date must not be negative" }
        servicePhone?.let { normalizeServicePhone(it) }
    }

    companion object {
        /** Calculates an expiry timestamp by calendar months from a purchase timestamp. */
        @JvmStatic
        fun calculateExpiryDate(purchaseDate: Long, warrantyMonths: Int): Long {
            require(purchaseDate >= 0L) { "Purchase date must not be negative" }
            require(warrantyMonths in 1..1200) { "Warranty months must be between 1 and 1200" }

            val purchaseLocalDate = Instant.ofEpochMilli(purchaseDate)
                .atZone(ZoneOffset.UTC)
                .toLocalDate()
            val expiryLocalDate = purchaseLocalDate.plusMonths(warrantyMonths.toLong())

            return expiryLocalDate.atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }

        @JvmStatic
        fun normalizeServicePhone(rawPhone: String?): String? {
            val trimmed = rawPhone?.trim().orEmpty()
            if (trimmed.isEmpty()) return null

            val plusAllowed = trimmed.startsWith("+")
            val allowedInput = trimmed.matches(Regex("^\\+?[0-9 ()-]+$"))
            require(plusAllowed || trimmed.none { it == '+' }) { "Only a leading plus sign is allowed" }
            require(allowedInput) { "Service phone contains invalid characters" }

            val digits = trimmed.replace(Regex("[\\s()\\-+]"), "")
            require(digits.length in 5..20) { "Service phone must contain 5 to 20 digits" }
            require(digits.all(Char::isDigit)) { "Service phone must contain digits only after formatting" }

            return if (plusAllowed) "+$digits" else digits
        }
    }
}
