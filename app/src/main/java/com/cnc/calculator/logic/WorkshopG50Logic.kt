package com.cnc.calculator.logic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

data class G50DiameterStep(
    val diameterMm: Double,
    val calculatedRpm: Double,
    val actualRpm: Double,
    val actualVc: Double,
    val isClampedByG50: Boolean,
    val isTransitionPoint: Boolean = false
)

data class G50Result(
    val maxRpm: Double,
    val targetVc: Double,
    val startDiameterMm: Double,
    val calculatedRpmAtD: Double,
    val actualRpmAtD: Double,
    val actualVcAtD: Double,
    val isClampedAtD: Boolean,
    val transitionDiameterMm: Double,
    val steps: List<G50DiameterStep>
)

data class G50PickResult(
    val targetDiameterMm: Double,
    val desiredRpm: Double,
    val requiredVc: Double,
    val maxRpm: Double,
    val isDesiredExceedingG50: Boolean,
    val g50Summary: G50Result
)

object WorkshopG50Logic {

    fun calculate(maxRpm: Double, targetVc: Double, diameterMm: Double): G50Result? {
        if (!maxRpm.isFinite() || !targetVc.isFinite() || !diameterMm.isFinite()) return null
        if (maxRpm <= 0.0 || targetVc <= 0.0 || diameterMm <= 0.0) return null

        val calcRpm = (1000.0 * targetVc) / (PI * diameterMm)
        val actualRpm = min(calcRpm, maxRpm)
        val actualVc = (PI * diameterMm * actualRpm) / 1000.0
        val isClamped = calcRpm >= maxRpm - 1e-6
        val dG50 = (1000.0 * targetVc) / (PI * maxRpm)

        val rawDiams = mutableListOf<Double>()
        rawDiams.add(diameterMm)

        val stepCount = 6
        for (i in 1 until stepCount) {
            val d = diameterMm * (stepCount - i).toDouble() / stepCount.toDouble()
            if (d >= 1.0) rawDiams.add(d)
        }
        if (dG50 > 0.5 && dG50 < diameterMm * 1.8) {
            rawDiams.add(dG50)
        }
        if (diameterMm > 10.0) rawDiams.add(5.0)
        if (diameterMm > 2.0) rawDiams.add(1.0)

        val sorted = rawDiams.sortedDescending()
        val unique = mutableListOf<Double>()
        for (d in sorted) {
            val isExactTransition = abs(d - dG50) < 1e-4
            if (unique.isEmpty()) {
                unique.add(d)
            } else if (isExactTransition) {
                if (unique.size > 1 && abs(unique.last() - d) < diameterMm * 0.03) {
                    unique[unique.lastIndex] = d
                } else {
                    unique.add(d)
                }
            } else if (abs(unique.last() - d) > diameterMm * 0.04) {
                unique.add(d)
            }
        }

        val steps = unique.map { d ->
            val nCalc = (1000.0 * targetVc) / (PI * d)
            val nAct = min(nCalc, maxRpm)
            val vcAct = (PI * d * nAct) / 1000.0
            val trans = abs(d - dG50) < 1e-3
            G50DiameterStep(
                diameterMm = d,
                calculatedRpm = nCalc,
                actualRpm = nAct,
                actualVc = vcAct,
                isClampedByG50 = nCalc >= maxRpm - 1e-4,
                isTransitionPoint = trans
            )
        }

        return G50Result(
            maxRpm = maxRpm,
            targetVc = targetVc,
            startDiameterMm = diameterMm,
            calculatedRpmAtD = calcRpm,
            actualRpmAtD = actualRpm,
            actualVcAtD = actualVc,
            isClampedAtD = isClamped,
            transitionDiameterMm = dG50,
            steps = steps
        )
    }

    fun pickByTargetRpm(
        targetDiameterMm: Double,
        desiredRpm: Double,
        maxRpm: Double
    ): G50PickResult? {
        if (!targetDiameterMm.isFinite() || !desiredRpm.isFinite() || !maxRpm.isFinite()) return null
        if (targetDiameterMm <= 0.0 || desiredRpm <= 0.0 || maxRpm <= 0.0) return null

        val reqVc = (PI * targetDiameterMm * desiredRpm) / 1000.0
        val summary = calculate(maxRpm = maxRpm, targetVc = reqVc, diameterMm = targetDiameterMm) ?: return null
        return G50PickResult(
            targetDiameterMm = targetDiameterMm,
            desiredRpm = desiredRpm,
            requiredVc = reqVc,
            maxRpm = maxRpm,
            isDesiredExceedingG50 = desiredRpm > maxRpm + 1e-4,
            g50Summary = summary
        )
    }

    fun formatRpm(rpm: Double): String = rpm.roundToInt().toString()
}
