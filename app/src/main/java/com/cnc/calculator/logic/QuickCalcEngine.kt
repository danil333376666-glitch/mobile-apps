package com.cnc.calculator.logic

import java.math.BigDecimal
import java.math.BigInteger
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class QuickCalcMode(val title: String, val shortTitle: String) {
    CHAMFER_COMP("Фаска + R пластины", "Фаска + R"),
    TAPER_ANGLE("Конус и угол", "Конус / Угол"),
    ROUGHNESS_TIME("Подача, Ra и время", "Подача / Ra"),
    STOCK_HEX_SQ("Заготовка 6-гр / □", "6-гр / Квадрат"),
    BOLT_CIRCLE("Отверстия по кругу (PCD)", "Отверстия PCD"),
    CUTTING_POWER("Режимы и мощность кВт", "Мощность кВт"),
    DRILL_POINT("Конус сверла (заход Z)", "Конус сверла"),
    RIGHT_TRIANGLE("Калькулятор треугольника", "Треугольник"),
    MILLING_FEED("Фрезерование (n, Vf)", "Фрезерование"),
    ARC_CHORD("Дуга, хорда и сегмент", "Дуга / Хорда"),
    HARDNESS_CONV("Перевод твёрдости", "Твёрдость"),
    BATCH_TIME("Время всей партии", "Время партии"),
    CUTTING_SPEED("Скорость резания по оборотам", "Скорость резания"),
    FEED_CONVERSION("Подача за оборот и в минуту", "Перевод подачи"),
    THERMAL_EXPANSION("Линейное расширение при нагреве", "Тепловое расширение"),
    THREAD_LEAD("Ход многозаходной резьбы", "Ход резьбы")
}

data class ChamferCompResult(
    val chamferZ: Double,
    val chamferXRad: Double,
    val compensatedZ: Double,
    val compensatedXDia: Double,
    val startDiaNoComp: Double,
    val startDiaComp: Double
)

data class TaperResult(
    val halfAngleDeg: Double,
    val fullAngleDeg: Double,
    val taperRatioK: Double,
    val slopePercent: Double,
    val diaChangePerMm: Double
)

data class RoughnessTimeResult(
    val rzMicrons: Double,
    val raMicrons: Double,
    val feedMmPerMin: Double,
    val passTimeSec: Double,
    val recommendedFeedForRa: Double
)

data class BoltHoleCoord(val index: Int, val angleDeg: Double, val xMm: Double, val yMm: Double)
data class BoltCircleResult(val chordMm: Double, val stepAngleDeg: Double, val holes: List<BoltHoleCoord>)
data class CuttingPowerResult(val rpm: Double, val mrrCm3Min: Double, val powerKw: Double)
data class DrillPointResult(val tipLengthMm: Double, val totalDepthMm: Double)
data class TriangleResult(val sideA: Double, val sideB: Double, val hypC: Double, val angleADeg: Double, val angleBDeg: Double)
data class MillingFeedResult(val rpm: Double, val feedPerRevMm: Double, val tableFeedMmMin: Double)
data class ArcChordResult(val chordMm: Double, val arcLengthMm: Double, val sagittaHeightMm: Double)
data class HardnessResult(val hrc: Double, val hb: Double, val hv: Double, val tensileMpa: Double)
data class BatchTimeResult(
    val totalSeconds: BigDecimal,
    val partsPerHour: Double,
    val partsPerShift: BigInteger?
)

data class GeneralTriangleResult(
    val a: Double, val b: Double, val c: Double,
    val alpha: Double, val beta: Double, val gamma: Double,
    val area: Double, val perimeter: Double
)

object QuickCalcEngine {

    fun calcChamferComp(outerDiaMm: Double, chamferLengthZ: Double, angleDeg: Double, noseRadiusR: Double): ChamferCompResult? {
        if (outerDiaMm <= 0.0 || chamferLengthZ <= 0.0 || angleDeg <= 1.0 || angleDeg >= 89.0 || noseRadiusR < 0.0) return null
        val aRad = Math.toRadians(angleDeg)
        val chamferRadX = chamferLengthZ * tan(aRad)
        val deltaZ = noseRadiusR * (1.0 - tan(Math.toRadians((90.0 - angleDeg) / 2.0)))
        val deltaXRad = noseRadiusR * (1.0 - tan(Math.toRadians(angleDeg / 2.0)))
        val compZ = chamferLengthZ + deltaZ
        val compXDia = 2.0 * (chamferRadX + deltaXRad)
        return ChamferCompResult(chamferLengthZ, chamferRadX, compZ, compXDia, (outerDiaMm - 2.0 * chamferRadX).coerceAtLeast(0.0), (outerDiaMm - compXDia).coerceAtLeast(0.0))
    }

    fun calcTaper(bigDiaMm: Double, smallDiaMm: Double, lengthMm: Double): TaperResult? {
        if (lengthMm <= 0.0 || bigDiaMm <= smallDiaMm || smallDiaMm < 0.0) return null
        val diff = bigDiaMm - smallDiaMm
        val halfDeg = Math.toDegrees(atan((diff / 2.0) / lengthMm))
        return TaperResult(halfDeg, halfDeg * 2.0, lengthMm / diff, (diff / (2.0 * lengthMm)) * 100.0, diff / lengthMm)
    }

    fun calcRoughnessAndTime(feedMmRev: Double, noseRadiusMm: Double, rpm: Double, cutLengthMm: Double, targetRaMicrons: Double): RoughnessTimeResult? {
        if (feedMmRev <= 0.0 || noseRadiusMm <= 0.0 || rpm <= 0.0 || cutLengthMm <= 0.0) return null
        val rz = (feedMmRev * feedMmRev) / (8.0 * noseRadiusMm) * 1000.0
        val ra = rz / 4.0
        val vf = feedMmRev * rpm
        val timeSec = (cutLengthMm / vf) * 60.0
        val recF = sqrt((targetRaMicrons.coerceAtLeast(0.1) * 32.0 * noseRadiusMm) / 1000.0)
        return RoughnessTimeResult(rz, ra, vf, timeSec, recF)
    }

    fun calcStockMinRoundForHex(acrossFlatsS: Double): Double? = if (acrossFlatsS > 0.0) acrossFlatsS / cos(Math.toRadians(30.0)) else null
    fun calcStockMinRoundForSquare(sideS: Double): Double? = if (sideS > 0.0) sideS * sqrt(2.0) else null

    fun calcBoltCircle(pcdMm: Double, holeCount: Int, startAngleDeg: Double): BoltCircleResult? {
        if (!pcdMm.isFinite() || !startAngleDeg.isFinite() || pcdMm <= 0.0 || holeCount !in 2..72) return null
        val r = pcdMm / 2.0
        val step = 360.0 / holeCount
        val chord = pcdMm * sin(Math.toRadians(180.0 / holeCount))
        val holes = (0 until holeCount).map { i ->
            val deg = ((startAngleDeg % 360.0 + i * step) % 360.0 + 360.0) % 360.0
            val rad = Math.toRadians(deg)
            BoltHoleCoord(i + 1, deg, r * cos(rad), r * sin(rad))
        }
        return BoltCircleResult(chord, step, holes)
    }

    fun calcCuttingPower(diameterMm: Double, vcMMin: Double, apMm: Double, feedMmRev: Double, kcNmm2: Double = 2100.0, efficiency: Double = 0.80): CuttingPowerResult? {
        if (diameterMm <= 0.0 || vcMMin <= 0.0 || apMm <= 0.0 || feedMmRev <= 0.0 || kcNmm2 <= 0.0 || efficiency <= 0.0 || efficiency > 1.0 || !efficiency.isFinite()) return null
        val rpm = (1000.0 * vcMMin) / (PI * diameterMm)
        val q = vcMMin * apMm * feedMmRev
        val kw = (vcMMin * apMm * feedMmRev * kcNmm2) / (60000.0 * efficiency)
        return CuttingPowerResult(rpm, q, kw)
    }

    fun calcDrillPoint(drillDiaMm: Double, pointAngleDeg: Double, cylDepthMm: Double): DrillPointResult? {
        if (drillDiaMm <= 0.0 || pointAngleDeg <= 10.0 || pointAngleDeg >= 179.0 || cylDepthMm < 0.0) return null
        val tip = (drillDiaMm / 2.0) / tan(Math.toRadians(pointAngleDeg / 2.0))
        return DrillPointResult(tip, cylDepthMm + tip)
    }

    fun calcRightTriangleLegs(a: Double, b: Double): TriangleResult? {
        if (!a.isFinite() || !b.isFinite() || a <= 0.0 || b <= 0.0) return null
        val c = hypot(a, b)
        if (!c.isFinite()) return null
        val angA = Math.toDegrees(atan2(a, b))
        return TriangleResult(a, b, c, angA, 90.0 - angA)
    }

    fun triangleFromSides(a: Double, b: Double, c: Double): GeneralTriangleResult? {
        if (listOf(a, b, c).any { !it.isFinite() || it <= 0.0 }) return null
        val scale = maxOf(a, b, c)
        val (small, middle, large) = listOf(a / scale, b / scale, c / scale).sorted()
        if (small <= large - middle) return null
        val areaScaled = sqrt((large + (middle + small)) * (small - (large - middle)) *
            (small + (large - middle)) * (large + (middle - small))) / 4.0
        fun angle(opposite: Double, sideA: Double, sideB: Double): Double {
            val x = sideA / scale
            val y = sideB / scale
            val z = opposite / scale
            return Math.toDegrees(atan2(4 * areaScaled, x * x + y * y - z * z))
        }
        val area = (areaScaled * scale) * scale
        val perimeter = a + b + c
        if (!area.isFinite() || area <= 0 || !perimeter.isFinite()) return null
        return GeneralTriangleResult(a, b, c, angle(a, b, c), angle(b, a, c), angle(c, a, b), area, perimeter)
    }

    fun triangleFromIncludedAngle(a: Double, b: Double, gamma: Double): GeneralTriangleResult? {
        if (!a.isFinite() || !b.isFinite() || a <= 0.0 || b <= 0.0 || !(gamma > 0.0 && gamma < 180.0)) return null
        val scale = maxOf(a, b)
        val c = scale * hypot((a - b) / scale,
            2 * sqrt(a / scale) * sqrt(b / scale) * sin(Math.toRadians(gamma / 2)))
        return triangleFromSides(a, b, c)
    }

    fun triangleFromSideAndAngles(a: Double, alpha: Double, beta: Double): GeneralTriangleResult? {
        if (!a.isFinite() || a <= 0.0 || !(alpha > 0.0 && beta > 0.0 && alpha + beta < 180.0)) return null
        val gamma = 180.0 - alpha - beta
        val scale = a / sin(Math.toRadians(alpha))
        return triangleFromSides(a, scale * sin(Math.toRadians(beta)), scale * sin(Math.toRadians(gamma)))
    }

    fun cuttingSpeed(diameter: Double, rpm: Double): Double? =
        if (diameter > 0 && rpm > 0) (PI * (diameter / 1000) * rpm).takeIf(Double::isFinite) else null

    fun convertFeed(feed: Double, rpm: Double, fromPerRevolution: Boolean): Double? =
        if (feed > 0 && rpm > 0 && feed.isFinite() && rpm.isFinite()) {
            (if (fromPerRevolution) feed * rpm else feed / rpm).takeIf(Double::isFinite)
        } else null

    fun thermalExpansion(length: Double, coefficientMicrons: Double, deltaDegrees: Double): Double? =
        if (length > 0 && coefficientMicrons >= 0)
            (length * (coefficientMicrons / 1_000_000) * deltaDegrees).takeIf(Double::isFinite) else null

    fun threadLead(pitch: Double, starts: Int): Double? =
        if (pitch > 0 && starts > 0) (pitch * starts).takeIf(Double::isFinite) else null

    fun calcMillingFeed(cutterDiaMm: Double, vcMMin: Double, teethZ: Int, fzMm: Double): MillingFeedResult? {
        if (cutterDiaMm <= 0.0 || vcMMin <= 0.0 || teethZ <= 0 || fzMm <= 0.0) return null
        val rpm = (1000.0 * vcMMin) / (PI * cutterDiaMm)
        val fRev = fzMm * teethZ
        return MillingFeedResult(rpm, fRev, fRev * rpm)
    }

    fun calcArcChord(radiusMm: Double, angleDeg: Double): ArcChordResult? {
        if (radiusMm <= 0.0 || angleDeg <= 0.0 || angleDeg >= 360.0) return null
        val rad = Math.toRadians(angleDeg)
        val chord = 2.0 * radiusMm * sin(rad / 2.0)
        val arcLen = radiusMm * rad
        val sagitta = radiusMm * (1.0 - cos(rad / 2.0))
        return ArcChordResult(chord, arcLen, sagitta)
    }

    // ASTM E140 approximate steel hardness conversion from HRC (20..68)
    private val hrcTable = listOf(
        Triple(20.0, 226.0, 238.0), Triple(25.0, 253.0, 266.0), Triple(30.0, 286.0, 302.0),
        Triple(35.0, 327.0, 345.0), Triple(40.0, 371.0, 392.0), Triple(45.0, 421.0, 446.0),
        Triple(50.0, 481.0, 513.0), Triple(55.0, 560.0, 595.0), Triple(60.0, 654.0, 697.0),
        Triple(65.0, 739.0, 832.0), Triple(68.0, 780.0, 940.0)
    )

    fun convertFromHrc(hrc: Double): HardnessResult? {
        if (hrc < 20.0 || hrc > 68.0) return null
        for (i in 0 until hrcTable.lastIndex) {
            val (h0, b0, v0) = hrcTable[i]
            val (h1, b1, v1) = hrcTable[i + 1]
            if (hrc in h0..h1) {
                val t = (hrc - h0) / (h1 - h0)
                val hb = b0 + t * (b1 - b0)
                val hv = v0 + t * (v1 - v0)
                return HardnessResult(hrc, hb, hv, hb * 3.45)
            }
        }
        return null
    }

    fun calcBatchTime(
        cycleSec: Double,
        loadSec: Double,
        qty: Int,
        setupMin: Double,
        shiftHours: BigDecimal? = null
    ): BatchTimeResult? {
        if (!cycleSec.isFinite() || !loadSec.isFinite() || !setupMin.isFinite()) return null
        if (cycleSec <= 0.0 || loadSec < 0.0 || qty <= 0 || setupMin < 0.0) return null
        if (shiftHours != null && shiftHours.signum() <= 0) return null

        val secondsPerHour = BigDecimal.valueOf(3600)
        val partSeconds = BigDecimal.valueOf(cycleSec) + BigDecimal.valueOf(loadSec)
        val setupSeconds = BigDecimal.valueOf(setupMin) * BigDecimal.valueOf(60)
        val totalSeconds = setupSeconds + partSeconds * BigDecimal.valueOf(qty.toLong())
        val partsPerShift = shiftHours?.let {
            val availableSeconds = (it * secondsPerHour - setupSeconds).max(BigDecimal.ZERO)
            availableSeconds.divideToIntegralValue(partSeconds).toBigIntegerExact()
        }
        return BatchTimeResult(totalSeconds, 3600.0 / partSeconds.toDouble(), partsPerShift)
    }
}
