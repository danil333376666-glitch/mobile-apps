package com.cnc.calculator.logic

import java.math.BigDecimal
import java.math.BigInteger

internal data class BarCutPlan(
    val piecesPerBar: BigInteger,
    val barsNeeded: BigInteger,
    val piecesOnLastBar: BigInteger,
    val lastBarPartsMm: BigDecimal,
    val lastBarKerfMm: BigDecimal,
    val lastBarFreeMm: BigDecimal,
    val fullBarFreeMm: BigDecimal
)

internal object BarCutEngine {
    fun calculate(
        barMm: BigDecimal,
        pieceMm: BigDecimal,
        kerfMm: BigDecimal,
        clampMm: BigDecimal,
        quantity: Int
    ): BarCutPlan? {
        if (barMm.signum() <= 0 || pieceMm.signum() <= 0 || quantity <= 0) return null
        if (kerfMm.signum() < 0 || clampMm.signum() < 0 || clampMm >= barMm) return null

        val usableMm = barMm - clampMm
        val stepMm = pieceMm + kerfMm
        val piecesPerBar = usableMm.divideToIntegralValue(stepMm).toBigIntegerExact()
        if (piecesPerBar.signum() == 0) return null

        val order = BigInteger.valueOf(quantity.toLong())
        val completeBars = (order - BigInteger.ONE) / piecesPerBar
        val piecesOnLastBar = order - completeBars * piecesPerBar
        val lastBarPartsMm = pieceMm * piecesOnLastBar.toBigDecimal()
        val lastBarKerfMm = kerfMm * piecesOnLastBar.toBigDecimal()

        return BarCutPlan(
            piecesPerBar = piecesPerBar,
            barsNeeded = completeBars + BigInteger.ONE,
            piecesOnLastBar = piecesOnLastBar,
            lastBarPartsMm = lastBarPartsMm,
            lastBarKerfMm = lastBarKerfMm,
            lastBarFreeMm = usableMm - lastBarPartsMm - lastBarKerfMm,
            fullBarFreeMm = usableMm.remainder(stepMm)
        )
    }
}
