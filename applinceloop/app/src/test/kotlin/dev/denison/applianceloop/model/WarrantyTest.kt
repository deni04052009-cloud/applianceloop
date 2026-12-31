package dev.denison.applianceloop.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class WarrantyTest {

    private fun millis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun expiryDate(purchase: LocalDate, months: Int): LocalDate {
        val actualMillis = Appliance.calculateExpiryDate(millis(purchase), months)
        return Instant.ofEpochMilli(actualMillis).atZone(ZoneOffset.UTC).toLocalDate()
    }

    private fun record(
        name: String = "Test appliance",
        warrantyMonths: Int = 12,
        expiryOverride: Boolean = false,
        expiryDate: LocalDate = LocalDate.of(2025, 12, 31)
    ): Appliance = Appliance(
        id = 1,
        name = name,
        purchaseDate = millis(LocalDate.of(2024, 1, 31)),
        warrantyMonths = warrantyMonths,
        expiryDate = millis(expiryDate),
        expiryOverride = expiryOverride
    )

    @Test
    fun leapYearThirtyOneJanuaryPlusOneMonth() {
        val actual = expiryDate(LocalDate.of(2024, 1, 31), 1)
        val expected = LocalDate.of(2024, 2, 29)
        println("31 Jan 2024 + 1 month | expected=$expected | actual=$actual")
        assertEquals(expected, actual)
    }

    @Test
    fun thirtyOneJanuary2027PlusOneMonth() {
        val actual = expiryDate(LocalDate.of(2027, 1, 31), 1)
        val expected = LocalDate.of(2027, 2, 28)
        println("31 Jan 2027 + 1 month | expected=$expected | actual=$actual")
        assertEquals(expected, actual)
    }

    @Test
    fun leapDay2024PlusTwelveMonths() {
        val actual = expiryDate(LocalDate.of(2024, 2, 29), 12)
        val expected = LocalDate.of(2025, 2, 28)
        println("29 Feb 2024 + 12 months | expected=$expected | actual=$actual")
        assertEquals(expected, actual)
    }

    @Test
    fun manualOverrideIsPreserved() {
        val actual = record(expiryOverride = true, expiryDate = LocalDate.of(2026, 7, 15))
        val expectedExpiry = LocalDate.of(2026, 7, 15)
        val actualExpiry = Instant.ofEpochMilli(actual.expiryDate).atZone(ZoneOffset.UTC).toLocalDate()
        println("manual override | expected=$expectedExpiry | actual=$actualExpiry | override=${actual.expiryOverride}")
        assertEquals(expectedExpiry, actualExpiry)
        assertEquals(true, actual.expiryOverride)
    }

    @Test
    fun invalidNameWarrantyPhoneAndMonthsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            record(name = "")
        }
        assertThrows(IllegalArgumentException::class.java) {
            record(warrantyMonths = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            record(warrantyMonths = 1201)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Appliance(
                id = 1,
                name = "Phone test",
                purchaseDate = millis(LocalDate.of(2024, 1, 1)),
                warrantyMonths = 12,
                expiryDate = millis(LocalDate.of(2025, 1, 1)),
                servicePhone = "123"
            )
        }
        println("invalid input cases | expected=IllegalArgumentException | actual=all rejected")
    }

    @Test
    fun statusBoundaryMinusOne() {
        assertStatusBoundary(-1, WarrantyStatus.EXPIRED)
    }

    @Test
    fun statusBoundaryZero() {
        assertStatusBoundary(0, WarrantyStatus.EXPIRING_SOON)
    }

    @Test
    fun statusBoundaryOne() {
        assertStatusBoundary(1, WarrantyStatus.EXPIRING_SOON)
    }

    @Test
    fun statusBoundaryThirty() {
        assertStatusBoundary(30, WarrantyStatus.EXPIRING_SOON)
    }

    @Test
    fun statusBoundaryThirtyOne() {
        assertStatusBoundary(31, WarrantyStatus.ACTIVE)
    }

    private fun assertStatusBoundary(daysRemaining: Int, expected: WarrantyStatus) {
        val today = LocalDate.of(2026, 1, 1)
        val expiry = today.plusDays(daysRemaining.toLong())
        val actual = calculateWarrantyStatus(today, expiry)
        println("status boundary $daysRemaining days | expected=$expected | actual=$actual")
        assertEquals(expected, actual)
    }
}
