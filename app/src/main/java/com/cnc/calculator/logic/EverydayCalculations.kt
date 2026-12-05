package com.cnc.calculator.logic

import java.math.BigDecimal
import java.math.RoundingMode

internal data class UnitPriceComparison(
    val firstRate: BigDecimal,
    val secondRate: BigDecimal,
    val cheaper: Int,
    val savingsPercent: BigDecimal
)

internal object EverydayCalculations {
    private val hundred = BigDecimal.valueOf(100)

    fun comparePrices(priceA: BigDecimal, amountA: BigDecimal, priceB: BigDecimal, amountB: BigDecimal): UnitPriceComparison? {
        if (priceA < BigDecimal.ZERO || priceB < BigDecimal.ZERO || amountA <= BigDecimal.ZERO || amountB <= BigDecimal.ZERO) return null
        val first = priceA * amountB
        val second = priceB * amountA
        val higher = maxOf(first, second)
        val savings = if (higher.signum() == 0) BigDecimal.ZERO else ratio((first - second).abs() * hundred, higher)
        return UnitPriceComparison(ratio(priceA, amountA), ratio(priceB, amountB), first.compareTo(second), savings)
    }

    fun withReserve(amount: BigDecimal, percent: BigDecimal): BigDecimal =
        amount * (BigDecimal.ONE + percent.movePointLeft(2))

    fun packages(amount: BigDecimal, packageSize: BigDecimal): BigDecimal =
        amount.divide(packageSize, 0, RoundingMode.CEILING)

    fun ratio(amount: BigDecimal, divisor: BigDecimal): BigDecimal =
        amount.divide(divisor, 8, RoundingMode.HALF_UP)

    fun paintPackages(area: BigDecimal, coats: Int, coverage: BigDecimal, packageLiters: BigDecimal): BigDecimal =
        packages(area * coats.toBigDecimal(), coverage * packageLiters)

    fun wallpaperRolls(perimeter: BigDecimal, stripLength: BigDecimal, rollWidth: BigDecimal, rollLength: BigDecimal): BigDecimal? {
        val stripsPerRoll = rollLength.divideToIntegralValue(stripLength)
        if (stripsPerRoll.signum() == 0) return null
        return packages(packages(perimeter, rollWidth), stripsPerRoll)
    }

    fun fuelLiters(distance: BigDecimal, consumption: BigDecimal) = (distance * consumption).movePointLeft(2)
}
