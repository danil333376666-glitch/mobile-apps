package com.cnc.calculator.logic

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

enum class KnurlPattern(val title: String, val code: String) {
    STRAIGHT("Прямая накатка", "RAA (DIN 82)"),
    DIAMOND("Сетчатая накатка", "RGE / RGV")
}

enum class KnurlMethod(val title: String) {
    FORMING("Давлением (надавливание)"),
    CUTTING("Резанием (фрезерная)")
}

data class KnurlVariant(
    val offsetSteps: Int,
    val teethCount: Int,
    val blankDiameterMm: Double,
    val finishedDiameterMm: Double,
    val deltaFromIdealMm: Double,
    val isIdeal: Boolean
)

data class KnurlCalculationResult(
    val pattern: KnurlPattern,
    val method: KnurlMethod,
    val targetDiameterMm: Double,
    val pitchMm: Double,
    val helixAngleDeg: Double,
    val effectiveCircumferentialPitchMm: Double,
    val diameterStepPerToothMm: Double,
    val diameterRiseMm: Double,
    val rawTeethFloat: Double,
    val idealVariant: KnurlVariant,
    val variants: List<KnurlVariant>
)

object KnurlingEngine {

    val standardPitches = listOf(0.5, 0.6, 0.8, 1.0, 1.2, 1.5, 1.6, 2.0)

    /**
     * Exact knurling tooth & blank diameter calculation:
     * 1. Effective circumferential pitch:
     *    - Straight (0 deg): Pt = P
     *    - Diamond (30/45 deg): Pt = P / cos(angle)
     * 2. Exact integer tooth count Z directly matching the entered diameter D:
     *    Z_raw = (pi * D) / Pt  ->  Z_ideal = round(Z_raw)
     *    (e.g. D=20, P=1.0 -> pi*20/1.0 = 62.83 -> Z = 63 teeth!)
     * 3. Ideal blank diameter (exact multiple of pitch, zero double-tracking):
     *    D_blank = (Z * Pt) / pi
     * 4. Variants relative to ideal Z: +2, +1, 0 (Ideal), -1, -2, -3, -4, -5.
     */
    fun calculate(
        pattern: KnurlPattern,
        method: KnurlMethod,
        targetDiameterMm: Double,
        pitchMm: Double,
        diamondAngleDeg: Double = 30.0
    ): KnurlCalculationResult? {
        if (!targetDiameterMm.isFinite() || !pitchMm.isFinite()) return null
        if (targetDiameterMm <= 0.5 || pitchMm <= 0.05) return null

        val angle = if (pattern == KnurlPattern.STRAIGHT) 0.0 else diamondAngleDeg
        val pCirc = pitchMm / cos(Math.toRadians(angle))
        val stepPerTooth = pCirc / PI

        val riseMm = if (method == KnurlMethod.FORMING) {
            if (pattern == KnurlPattern.STRAIGHT) 0.50 * pitchMm else 0.45 * pitchMm
        } else {
            0.0
        }

        val rawZ = (PI * targetDiameterMm) / pCirc
        val idealZ = rawZ.roundToInt().coerceAtLeast(6)
        val idealBlank = idealZ * stepPerTooth

        val offsets = listOf(2, 1, 0, -1, -2, -3, -4, -5)
        val variants = offsets.mapNotNull { delta ->
            val z = idealZ + delta
            if (z < 4) return@mapNotNull null
            val dBlank = z * stepPerTooth
            val dFinish = dBlank + riseMm
            KnurlVariant(
                offsetSteps = delta,
                teethCount = z,
                blankDiameterMm = dBlank,
                finishedDiameterMm = dFinish,
                deltaFromIdealMm = dBlank - idealBlank,
                isIdeal = (delta == 0)
            )
        }
        val ideal = variants.first { it.isIdeal }

        return KnurlCalculationResult(
            pattern = pattern,
            method = method,
            targetDiameterMm = targetDiameterMm,
            pitchMm = pitchMm,
            helixAngleDeg = angle,
            effectiveCircumferentialPitchMm = pCirc,
            diameterStepPerToothMm = stepPerTooth,
            diameterRiseMm = riseMm,
            rawTeethFloat = rawZ,
            idealVariant = ideal,
            variants = variants
        )
    }
}
