package com.cnc.calculator.logic

import org.junit.Assert.*
import org.junit.Test

class EverydayCalculationsTest {
    @Test fun comparesPricesBeforeRoundingAndHandlesFreeItems() {
        val result = EverydayCalculations.comparePrices(
            "99".toBigDecimal(), "0.5".toBigDecimal(), "180".toBigDecimal(), "1".toBigDecimal()
        )!!
        assertTrue(result.cheaper > 0)
        assertEquals(0, "198".toBigDecimal().compareTo(result.firstRate))
        assertEquals(0, "9.09090909".toBigDecimal().compareTo(result.savingsPercent))
        val free = EverydayCalculations.comparePrices(
            "0".toBigDecimal(), "2".toBigDecimal(), "50".toBigDecimal(), "1".toBigDecimal()
        )!!
        assertEquals(0, "100".toBigDecimal().compareTo(free.savingsPercent))
        assertNull(EverydayCalculations.comparePrices(
            "99".toBigDecimal(), "0".toBigDecimal(), "180".toBigDecimal(), "1".toBigDecimal()
        ))
    }

    @Test fun renovationBuysWholePackagesAndCountsOnlyCompleteWallpaperStrips() {
        val areaWithReserve = EverydayCalculations.withReserve("41".toBigDecimal(), "10".toBigDecimal())
        assertEquals("4".toBigDecimal(), EverydayCalculations.paintPackages(areaWithReserve, 2, "10".toBigDecimal(), "3".toBigDecimal()))
        assertEquals("11".toBigDecimal(), EverydayCalculations.packages("22".toBigDecimal(), "2".toBigDecimal()))
        assertEquals("12".toBigDecimal(), EverydayCalculations.packages("22.0001".toBigDecimal(), "2".toBigDecimal()))
        assertEquals("7".toBigDecimal(), EverydayCalculations.wallpaperRolls(
            "10".toBigDecimal(), "2.6".toBigDecimal(), "0.53".toBigDecimal(), "10.05".toBigDecimal()
        ))
        assertNull(EverydayCalculations.wallpaperRolls(
            "10".toBigDecimal(), "10.1".toBigDecimal(), "0.53".toBigDecimal(), "10.05".toBigDecimal()
        ))
    }

    @Test fun tripUsesLitresPerHundredKilometres() {
        assertEquals(0, "16.2".toBigDecimal().compareTo(EverydayCalculations.fuelLiters("240".toBigDecimal(), "6.75".toBigDecimal())))
    }
}
