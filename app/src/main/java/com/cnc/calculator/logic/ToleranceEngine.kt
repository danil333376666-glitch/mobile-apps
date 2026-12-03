package com.cnc.calculator.logic

import kotlin.math.abs
import kotlin.math.round

enum class ToleranceStandardMode(val title: String, val shortTitle: String, val description: String) {
    NONE_ESDP(
        title = "Таблица допусков (ЕСДП)",
        shortTitle = "Без ГОСТ",
        description = "ГОСТ 25346-2013 / ISO 286 — точные табличные допуски и посадки"
    ),
    GOST_30893_1(
        title = "ГОСТ 30893.1-2002",
        shortTitle = "ГОСТ 30893.1",
        description = "Общие допуски линейных, угловых размеров и фасок (классы f, m, c, v)"
    ),
    OST_1_02578_86(
        title = "ОСТ 1 02578-86",
        shortTitle = "ОСТ1 02578-86",
        description = "Неуказанные предельные отклонения (отверстия H, валы h, прочие ±IT/2)"
    ),
    OST_4G0_070_014(
        title = "ОСТ 4Г0.070.014",
        shortTitle = "ОСТ4Г0.070.014",
        description = "Неуказанные отклонения деталей РЭА (H14, h14, ±IT14/2 и 12/15 квалитеты)"
    )
}

enum class EsdpTargetMode(val title: String) {
    HOLE("Отверстие"),
    SHAFT("Вал"),
    FIT("Посадка")
}

enum class Gost30893Class(val code: String, val title: String) {
    F("f", "f — точный"),
    M("m", "m — средний"),
    C("c", "c — грубый"),
    V("v", "v — очень грубый")
}

enum class Gost30893DimType(val title: String) {
    LINEAR("Линейный размер"),
    CHAMFER_RADIUS("Фаска / Радиус"),
    ANGLE("Угловой (по короткой стороне)")
}

enum class OstElementType(val title: String) {
    HOLE("Отверстие (H)"),
    SHAFT("Вал (h)"),
    OTHER("Прочий (±IT/2)")
}

data class ToleranceResult(
    val designation: String,
    val nominalMm: Double,
    val upperDevUm: Double,
    val lowerDevUm: Double,
    val maxMm: Double,
    val minMm: Double,
    val midMm: Double,
    val toleranceUm: Double,
    val note: String = ""
)

data class FitResult(
    val hole: ToleranceResult,
    val shaft: ToleranceResult,
    val maxClearanceUm: Double,
    val minClearanceUm: Double,
    val fitType: String
)

data class Gost30893Result(
    val dimType: Gost30893DimType,
    val accuracyClass: Gost30893Class,
    val nominalMm: Double,
    val deviationMm: Double?,
    val angleDeviationText: String?,
    val minMm: Double?,
    val maxMm: Double?,
    val rangeLabel: String,
    val note: String = ""
)

object ToleranceEngine {

    private val itStepsUpper = doubleArrayOf(
        3.0, 6.0, 10.0, 18.0, 30.0, 50.0, 80.0, 120.0, 180.0, 250.0, 315.0, 400.0, 500.0,
        630.0, 800.0, 1000.0, 1250.0, 1600.0, 2000.0, 2500.0, 3150.0
    )

    private val devStepsUpper500 = doubleArrayOf(
        3.0, 6.0, 10.0, 14.0, 18.0, 24.0, 30.0, 40.0, 50.0, 65.0, 80.0,
        100.0, 120.0, 140.0, 160.0, 180.0, 200.0, 225.0, 250.0, 280.0, 315.0,
        355.0, 400.0, 450.0, 500.0
    )

    private val itTableUm: Map<Int, DoubleArray> = mapOf(
        1 to doubleArrayOf(0.8, 1.0, 1.0, 1.2, 1.5, 1.5, 2.0, 2.5, 3.5, 4.5, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0, 13.0, 15.0, 18.0, 22.0, 26.0),
        2 to doubleArrayOf(1.2, 1.5, 1.5, 2.0, 2.5, 2.5, 3.0, 4.0, 5.0, 7.0, 8.0, 9.0, 10.0, 11.0, 13.0, 15.0, 18.0, 21.0, 25.0, 30.0, 36.0),
        3 to doubleArrayOf(2.0, 2.5, 2.5, 3.0, 4.0, 4.0, 5.0, 6.0, 8.0, 10.0, 12.0, 13.0, 15.0, 16.0, 18.0, 20.0, 24.0, 29.0, 35.0, 42.0, 50.0),
        4 to doubleArrayOf(3.0, 4.0, 4.0, 5.0, 6.0, 7.0, 8.0, 10.0, 12.0, 14.0, 16.0, 18.0, 20.0, 22.0, 25.0, 28.0, 33.0, 39.0, 46.0, 55.0, 68.0),
        5 to doubleArrayOf(4.0, 5.0, 6.0, 8.0, 9.0, 11.0, 13.0, 15.0, 18.0, 20.0, 23.0, 25.0, 27.0, 32.0, 36.0, 40.0, 47.0, 55.0, 65.0, 78.0, 96.0),
        6 to doubleArrayOf(6.0, 8.0, 9.0, 11.0, 13.0, 16.0, 19.0, 22.0, 25.0, 29.0, 32.0, 36.0, 40.0, 44.0, 50.0, 56.0, 66.0, 78.0, 92.0, 110.0, 135.0),
        7 to doubleArrayOf(10.0, 12.0, 15.0, 18.0, 21.0, 25.0, 30.0, 35.0, 40.0, 46.0, 52.0, 57.0, 63.0, 70.0, 80.0, 90.0, 105.0, 125.0, 150.0, 175.0, 210.0),
        8 to doubleArrayOf(14.0, 18.0, 22.0, 27.0, 33.0, 39.0, 46.0, 54.0, 63.0, 72.0, 81.0, 89.0, 97.0, 110.0, 125.0, 140.0, 165.0, 195.0, 230.0, 280.0, 330.0),
        9 to doubleArrayOf(25.0, 30.0, 36.0, 43.0, 52.0, 62.0, 74.0, 87.0, 100.0, 115.0, 130.0, 140.0, 155.0, 175.0, 200.0, 230.0, 260.0, 310.0, 370.0, 440.0, 540.0),
        10 to doubleArrayOf(40.0, 48.0, 58.0, 70.0, 84.0, 100.0, 120.0, 140.0, 160.0, 185.0, 210.0, 230.0, 250.0, 280.0, 320.0, 360.0, 420.0, 500.0, 600.0, 700.0, 860.0),
        11 to doubleArrayOf(60.0, 75.0, 90.0, 110.0, 130.0, 160.0, 190.0, 220.0, 250.0, 290.0, 320.0, 360.0, 400.0, 440.0, 500.0, 560.0, 660.0, 780.0, 920.0, 1100.0, 1350.0),
        12 to doubleArrayOf(100.0, 120.0, 150.0, 180.0, 210.0, 250.0, 300.0, 350.0, 400.0, 460.0, 520.0, 570.0, 630.0, 700.0, 800.0, 900.0, 1050.0, 1250.0, 1500.0, 1750.0, 2100.0),
        13 to doubleArrayOf(140.0, 180.0, 220.0, 270.0, 330.0, 390.0, 460.0, 540.0, 630.0, 720.0, 810.0, 890.0, 970.0, 1100.0, 1250.0, 1400.0, 1650.0, 1950.0, 2300.0, 2800.0, 3300.0),
        14 to doubleArrayOf(250.0, 300.0, 360.0, 430.0, 520.0, 620.0, 740.0, 870.0, 1000.0, 1150.0, 1300.0, 1400.0, 1550.0, 1750.0, 2000.0, 2300.0, 2600.0, 3100.0, 3700.0, 4400.0, 5400.0),
        15 to doubleArrayOf(400.0, 480.0, 580.0, 700.0, 840.0, 1000.0, 1200.0, 1400.0, 1600.0, 1850.0, 2100.0, 2300.0, 2500.0, 2800.0, 3200.0, 3600.0, 4200.0, 5000.0, 6000.0, 7000.0, 8600.0),
        16 to doubleArrayOf(600.0, 750.0, 900.0, 1100.0, 1300.0, 1600.0, 1900.0, 2200.0, 2500.0, 2900.0, 3200.0, 3600.0, 4000.0, 4400.0, 5000.0, 5600.0, 6600.0, 7800.0, 9200.0, 11000.0, 13500.0),
        17 to doubleArrayOf(1000.0, 1200.0, 1500.0, 1800.0, 2100.0, 2500.0, 3000.0, 3500.0, 4000.0, 4600.0, 5200.0, 5700.0, 6300.0, 7000.0, 8000.0, 9000.0, 10500.0, 12500.0, 15000.0, 17500.0, 21000.0),
        18 to doubleArrayOf(1400.0, 1800.0, 2200.0, 2700.0, 3300.0, 3900.0, 4600.0, 5400.0, 6300.0, 7200.0, 8100.0, 8900.0, 9700.0, 11000.0, 12500.0, 14000.0, 16500.0, 19500.0, 23000.0, 28000.0, 33000.0)
    )

    private val shaftEsUpper500: Map<String, IntArray> = mapOf(
        "a" to intArrayOf(-270, -270, -280, -290, -290, -300, -300, -310, -320, -340, -360, -380, -410, -460, -520, -580, -660, -740, -820, -920, -1050, -1200, -1350, -1500, -1650),
        "b" to intArrayOf(-140, -140, -150, -150, -150, -160, -160, -170, -180, -190, -200, -220, -240, -260, -280, -310, -340, -380, -420, -480, -540, -600, -680, -760, -840),
        "c" to intArrayOf(-60, -70, -80, -95, -95, -110, -110, -120, -130, -140, -150, -170, -180, -200, -210, -230, -240, -260, -280, -300, -330, -360, -400, -440, -480),
        "cd" to intArrayOf(-34, -46, -56, -72, -72, -88, -88, -98, -108, -118, -128, -144, -154, -172, -182, -198, -208, -226, -244, -262, -288, -314, -348, -382, -416),
        "d" to intArrayOf(-20, -30, -40, -50, -50, -65, -65, -80, -80, -100, -100, -120, -120, -145, -145, -145, -170, -170, -170, -190, -190, -210, -210, -230, -230),
        "e" to intArrayOf(-14, -20, -25, -32, -32, -40, -40, -50, -50, -60, -60, -72, -72, -85, -85, -85, -100, -100, -100, -110, -110, -125, -125, -135, -135),
        "ef" to intArrayOf(-10, -14, -18, -23, -23, -28, -28, -36, -36, -43, -43, -52, -52, -62, -62, -62, -72, -72, -72, -80, -80, -90, -90, -98, -98),
        "f" to intArrayOf(-6, -10, -13, -16, -16, -20, -20, -25, -25, -30, -30, -36, -36, -43, -43, -43, -50, -50, -50, -56, -56, -62, -62, -68, -68),
        "fg" to intArrayOf(-4, -6, -8, -10, -10, -12, -12, -15, -15, -18, -18, -21, -21, -25, -25, -25, -29, -29, -29, -32, -32, -36, -36, -40, -40),
        "g" to intArrayOf(-2, -4, -5, -6, -6, -7, -7, -9, -9, -10, -10, -12, -12, -14, -14, -14, -15, -15, -15, -17, -17, -18, -18, -20, -20),
        "h" to IntArray(25) { 0 }
    )

    private val shaftEiLower500: Map<String, IntArray> = mapOf(
        "k" to intArrayOf(0, 1, 1, 1, 1, 2, 2, 2, 2, 2, 2, 3, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4, 4, 5, 5),
        "m" to intArrayOf(2, 4, 6, 7, 7, 8, 8, 9, 9, 11, 11, 13, 13, 15, 15, 15, 17, 17, 17, 20, 20, 21, 21, 23, 23),
        "n" to intArrayOf(4, 8, 10, 12, 12, 15, 15, 17, 17, 20, 20, 23, 23, 27, 27, 27, 31, 31, 31, 34, 34, 37, 37, 40, 40),
        "p" to intArrayOf(6, 12, 15, 18, 18, 22, 22, 26, 26, 32, 32, 37, 37, 43, 43, 43, 50, 50, 50, 56, 56, 62, 62, 68, 68),
        "r" to intArrayOf(10, 15, 19, 23, 23, 28, 28, 34, 34, 41, 43, 51, 54, 63, 65, 68, 77, 80, 84, 94, 98, 108, 114, 126, 132),
        "s" to intArrayOf(14, 19, 23, 28, 28, 35, 35, 43, 43, 53, 59, 71, 79, 92, 100, 108, 122, 130, 140, 158, 170, 190, 208, 232, 252),
        "t" to intArrayOf(14, 19, 23, 28, 28, 35, 41, 48, 54, 66, 75, 91, 104, 122, 134, 146, 166, 180, 196, 218, 240, 268, 294, 330, 360),
        "u" to intArrayOf(18, 23, 28, 33, 33, 41, 48, 60, 70, 87, 102, 124, 144, 170, 190, 210, 236, 258, 284, 315, 350, 390, 435, 490, 540),
        "v" to intArrayOf(18, 23, 28, 33, 39, 47, 55, 68, 81, 102, 120, 146, 172, 202, 228, 252, 284, 310, 340, 385, 425, 475, 530, 595, 660),
        "x" to intArrayOf(20, 28, 34, 40, 45, 54, 64, 80, 97, 122, 146, 178, 210, 248, 280, 310, 350, 385, 425, 475, 525, 590, 660, 740, 820),
        "y" to intArrayOf(20, 28, 34, 40, 45, 63, 75, 94, 114, 144, 174, 214, 254, 300, 340, 380, 425, 470, 520, 580, 650, 730, 820, 920, 1000),
        "z" to intArrayOf(26, 35, 42, 50, 60, 73, 88, 112, 136, 172, 210, 258, 310, 365, 415, 465, 520, 575, 640, 710, 790, 900, 1000, 1100, 1250),
        "za" to intArrayOf(32, 42, 52, 64, 77, 98, 118, 148, 180, 226, 274, 335, 400, 470, 535, 600, 670, 740, 820, 920, 1000, 1150, 1300, 1450, 1600),
        "zb" to intArrayOf(40, 50, 67, 90, 108, 136, 160, 200, 242, 300, 360, 445, 525, 620, 700, 780, 880, 960, 1050, 1200, 1300, 1500, 1650, 1850, 2100),
        "zc" to intArrayOf(60, 80, 97, 130, 150, 188, 218, 274, 325, 405, 480, 585, 690, 800, 900, 1000, 1150, 1250, 1350, 1550, 1700, 1900, 2100, 2400, 2600)
    )

    private val shaftEsAbove500: Map<String, IntArray> = mapOf(
        "d" to intArrayOf(-260, -290, -320, -350, -390, -430, -480, -520),
        "e" to intArrayOf(-145, -160, -170, -195, -220, -240, -260, -290),
        "f" to intArrayOf(-76, -80, -86, -98, -110, -120, -130, -145),
        "g" to intArrayOf(-22, -24, -26, -28, -30, -32, -34, -38),
        "h" to IntArray(8) { 0 }
    )
    private val shaftEiAbove500: Map<String, IntArray> = mapOf(
        "k" to IntArray(8) { 0 },
        "m" to intArrayOf(26, 30, 34, 40, 48, 58, 68, 76),
        "n" to intArrayOf(44, 50, 56, 66, 78, 92, 110, 135),
        "p" to intArrayOf(78, 88, 100, 120, 140, 170, 195, 240),
        "r" to intArrayOf(155, 175, 210, 250, 300, 370, 440, 550),
        "s" to intArrayOf(280, 340, 430, 520, 640, 820, 1000, 1250),
        "t" to intArrayOf(400, 480, 600, 740, 920, 1150, 1450, 1850),
        "u" to intArrayOf(600, 740, 940, 1150, 1450, 1850, 2300, 2900)
    )

    private fun shaftJLowerUm(stepIdx13: Int, grade: Int): Double? {
        if (stepIdx13 !in 0..12) return null
        return when (grade) {
            5, 6 -> doubleArrayOf(-2.0, -2.0, -2.0, -3.0, -4.0, -5.0, -7.0, -9.0, -11.0, -13.0, -16.0, -18.0, -20.0)[stepIdx13]
            7 -> doubleArrayOf(-4.0, -4.0, -5.0, -6.0, -8.0, -10.0, -12.0, -15.0, -18.0, -21.0, -26.0, -28.0, -32.0)[stepIdx13]
            8 -> doubleArrayOf(-6.0, -7.0, -9.0, -11.0, -13.0, -16.0, -19.0, -23.0, -28.0, -33.0, -36.0, -41.0, -45.0)[stepIdx13]
            else -> null
        }
    }

    private fun holeJUpperUm(stepIdx13: Int, grade: Int): Double? {
        if (stepIdx13 !in 0..12) return null
        return when (grade) {
            6 -> doubleArrayOf(2.0, 5.0, 5.0, 6.0, 8.0, 10.0, 13.0, 16.0, 18.0, 22.0, 25.0, 29.0, 33.0)[stepIdx13]
            7 -> doubleArrayOf(4.0, 6.0, 8.0, 10.0, 12.0, 14.0, 18.0, 22.0, 26.0, 30.0, 36.0, 39.0, 43.0)[stepIdx13]
            8 -> doubleArrayOf(6.0, 10.0, 12.0, 15.0, 20.0, 24.0, 28.0, 34.0, 41.0, 47.0, 55.0, 60.0, 66.0)[stepIdx13]
            else -> null
        }
    }

    val holeLetters = listOf("A", "B", "C", "CD", "D", "E", "EF", "F", "FG", "G", "H", "JS", "J", "K", "M", "N", "P", "R", "S", "T", "U", "V", "X", "Y", "Z", "ZA", "ZB", "ZC")
    val shaftLetters = listOf("a", "b", "c", "cd", "d", "e", "ef", "f", "fg", "g", "h", "js", "j", "k", "m", "n", "p", "r", "s", "t", "u", "v", "x", "y", "z", "za", "zb", "zc")
    val grades = (1..18).toList()

    val popularHoles = listOf("H7", "H8", "H9", "H11", "H14", "G7", "F8", "JS7", "K7", "M7", "N7", "P7")
    val popularShafts = listOf("g6", "h6", "h7", "h8", "h9", "h11", "h14", "f7", "e8", "js6", "k6", "m6", "n6", "p6", "s6")

    private fun findItStepIndex(dMm: Double): Int {
        if (dMm <= 0.0 || dMm > 3150.0) return -1
        for (i in itStepsUpper.indices) {
            if (dMm <= itStepsUpper[i]) return i
        }
        return -1
    }

    private fun findDevSubStep500(dMm: Double): Int {
        if (dMm <= 0.0 || dMm > 500.0) return -1
        for (i in devStepsUpper500.indices) {
            if (dMm <= devStepsUpper500[i]) return i
        }
        return -1
    }

    fun getITUm(nominalMm: Double, grade: Int): Double? {
        val idx = findItStepIndex(nominalMm)
        if (idx < 0) return null
        return itTableUm[grade]?.get(idx)
    }

    fun calculateShaft(nominalMm: Double, letter: String, grade: Int): ToleranceResult? {
        if (!nominalMm.isFinite() || nominalMm <= 0.0 || nominalMm > 3150.0) return null
        val itUm = getITUm(nominalMm, grade) ?: return null
        val stepIdx = findItStepIndex(nominalMm)
        val key = letter.lowercase()

        val (esUm, eiUm) = when {
            key == "js" -> {
                val half = itUm / 2.0
                val halfRounded = if (grade in 7..11 && itUm % 2.0 != 0.0) (itUm - 1.0) / 2.0 else half
                halfRounded to -halfRounded
            }
            key == "j" -> {
                val ei = shaftJLowerUm(stepIdx, grade) ?: return null
                (ei + itUm) to ei
            }
            nominalMm <= 500.0 -> {
                val sub = findDevSubStep500(nominalMm)
                if (sub < 0) return null
                when {
                    shaftEsUpper500.containsKey(key) -> {
                        val es = shaftEsUpper500.getValue(key)[sub].toDouble()
                        es to (es - itUm)
                    }
                    shaftEiLower500.containsKey(key) -> {
                        val ei = if (key == "k" && (grade <= 3 || grade >= 8)) 0.0 else shaftEiLower500.getValue(key)[sub].toDouble()
                        (ei + itUm) to ei
                    }
                    else -> return null
                }
            }
            else -> {
                val idxAbove = stepIdx - 13
                if (idxAbove !in 0..7) return null
                when {
                    shaftEsAbove500.containsKey(key) -> {
                        val es = shaftEsAbove500.getValue(key)[idxAbove].toDouble()
                        es to (es - itUm)
                    }
                    shaftEiAbove500.containsKey(key) -> {
                        val ei = shaftEiAbove500.getValue(key)[idxAbove].toDouble()
                        (ei + itUm) to ei
                    }
                    else -> return null
                }
            }
        }

        val maxMm = nominalMm + esUm / 1000.0
        val minMm = nominalMm + eiUm / 1000.0
        return ToleranceResult(
            designation = "${formatCompactNom(nominalMm)} $key$grade",
            nominalMm = nominalMm,
            upperDevUm = esUm,
            lowerDevUm = eiUm,
            maxMm = maxMm,
            minMm = minMm,
            midMm = (maxMm + minMm) / 2.0,
            toleranceUm = esUm - eiUm
        )
    }

    fun calculateHole(nominalMm: Double, letter: String, grade: Int): ToleranceResult? {
        if (!nominalMm.isFinite() || nominalMm <= 0.0 || nominalMm > 3150.0) return null
        val itUm = getITUm(nominalMm, grade) ?: return null
        val stepIdx = findItStepIndex(nominalMm)
        val key = letter.uppercase()
        val low = key.lowercase()

        val (esUm, eiUm) = when {
            key == "JS" -> {
                val half = itUm / 2.0
                val halfRounded = if (grade in 7..11 && itUm % 2.0 != 0.0) (itUm - 1.0) / 2.0 else half
                halfRounded to -halfRounded
            }
            key == "J" -> {
                val es = holeJUpperUm(stepIdx, grade) ?: return null
                es to (es - itUm)
            }
            nominalMm <= 500.0 -> {
                val sub = findDevSubStep500(nominalMm)
                if (sub < 0) return null
                when {
                    shaftEsUpper500.containsKey(low) -> {
                        val ei = -shaftEsUpper500.getValue(low)[sub].toDouble()
                        (ei + itUm) to ei
                    }
                    shaftEiLower500.containsKey(low) -> {
                        // ISO 286-1 Table 3: Holes K3..K8 use shaftEi(k4..k7) + delta; K9+ have ES = 0
                        val shaftEi = if (low == "k" && grade > 8) 0.0 else shaftEiLower500.getValue(low)[sub].toDouble()
                        val deltaUm = computeHoleDeltaUm(nominalMm, key, grade)
                        val es = when {
                            key == "N" && grade >= 9 && nominalMm > 3.0 -> 0.0
                            key == "K" && grade > 8 -> 0.0
                            // Official ISO 286-1 special value for M6 in 250..315 mm step
                            key == "M" && grade == 6 && nominalMm > 250.0 && nominalMm <= 315.0 -> -9.0
                            else -> -shaftEi + deltaUm
                        }
                        es to (es - itUm)
                    }
                    else -> return null
                }
            }
            else -> {
                val idxAbove = stepIdx - 13
                if (idxAbove !in 0..7) return null
                when {
                    shaftEsAbove500.containsKey(low) -> {
                        val ei = -shaftEsAbove500.getValue(low)[idxAbove].toDouble()
                        (ei + itUm) to ei
                    }
                    shaftEiAbove500.containsKey(low) -> {
                        val shaftEi = shaftEiAbove500.getValue(low)[idxAbove].toDouble()
                        val es = -shaftEi
                        es to (es - itUm)
                    }
                    else -> return null
                }
            }
        }

        val maxMm = nominalMm + esUm / 1000.0
        val minMm = nominalMm + eiUm / 1000.0
        return ToleranceResult(
            designation = "${formatCompactNom(nominalMm)} $key$grade",
            nominalMm = nominalMm,
            upperDevUm = esUm,
            lowerDevUm = eiUm,
            maxMm = maxMm,
            minMm = minMm,
            midMm = (maxMm + minMm) / 2.0,
            toleranceUm = esUm - eiUm
        )
    }

    private fun computeHoleDeltaUm(nominalMm: Double, holeKey: String, grade: Int): Double {
        if (nominalMm > 500.0) return 0.0
        val needsDelta = when (holeKey) {
            "K", "M", "N" -> grade in 3..8
            "P", "R", "S", "T", "U", "V", "X", "Y", "Z", "ZA", "ZB", "ZC" -> grade in 3..7 && nominalMm > 3.0
            else -> false
        }
        if (!needsDelta) return 0.0
        val itN = getITUm(nominalMm, grade) ?: return 0.0
        val itPrev = getITUm(nominalMm, grade - 1) ?: return 0.0
        return itN - itPrev
    }

    fun calculateFit(
        nominalMm: Double,
        holeLetter: String,
        holeGrade: Int,
        shaftLetter: String,
        shaftGrade: Int
    ): FitResult? {
        val h = calculateHole(nominalMm, holeLetter, holeGrade) ?: return null
        val s = calculateShaft(nominalMm, shaftLetter, shaftGrade) ?: return null
        val maxClr = h.upperDevUm - s.lowerDevUm
        val minClr = h.lowerDevUm - s.upperDevUm
        val fitType = when {
            minClr >= 0.0 -> "Посадка с зазором"
            maxClr <= 0.0 -> "Посадка с натягом"
            else -> "Переходная посадка"
        }
        return FitResult(hole = h, shaft = s, maxClearanceUm = maxClr, minClearanceUm = minClr, fitType = fitType)
    }

    fun calculateGost30893(
        dimType: Gost30893DimType,
        accClass: Gost30893Class,
        nominalMm: Double
    ): Gost30893Result? {
        if (!nominalMm.isFinite() || nominalMm <= 0.0) return null

        return when (dimType) {
            Gost30893DimType.LINEAR -> {
                data class Row(val lo: Double, val hi: Double, val label: String, val f: Double?, val m: Double, val c: Double, val v: Double?)
                val rows = listOf(
                    Row(0.5, 3.0, "от 0,5 до 3 мм", 0.05, 0.1, 0.2, null),
                    Row(3.0, 6.0, "св. 3 до 6 мм", 0.05, 0.1, 0.3, 0.5),
                    Row(6.0, 30.0, "св. 6 до 30 мм", 0.1, 0.2, 0.5, 1.0),
                    Row(30.0, 120.0, "св. 30 до 120 мм", 0.15, 0.3, 0.8, 1.5),
                    Row(120.0, 400.0, "св. 120 до 400 мм", 0.2, 0.5, 1.2, 2.5),
                    Row(400.0, 1000.0, "св. 400 до 1000 мм", 0.3, 0.8, 2.0, 4.0),
                    Row(1000.0, 2000.0, "св. 1000 до 2000 мм", 0.5, 1.2, 3.0, 6.0),
                    Row(2000.0, 4000.0, "св. 2000 до 4000 мм", null, 2.0, 4.0, 8.0)
                )
                if (nominalMm < 0.5) {
                    return Gost30893Result(dimType, accClass, nominalMm, null, null, null, null, "меньше 0,5 мм",
                        "По ГОСТ 30893.1 для размеров < 0,5 мм предельные отклонения указываются непосредственно у размера.")
                }
                val row = rows.firstOrNull { (it.lo == 0.5 && nominalMm <= it.hi) || (nominalMm > it.lo && nominalMm <= it.hi) }
                    ?: return Gost30893Result(dimType, accClass, nominalMm, null, null, null, null, "> 4000 мм", "Вне диапазона ГОСТ 30893.1 (макс. 4000 мм).")

                val dev = when (accClass) {
                    Gost30893Class.F -> row.f
                    Gost30893Class.M -> row.m
                    Gost30893Class.C -> row.c
                    Gost30893Class.V -> row.v
                }
                Gost30893Result(
                    dimType = dimType,
                    accuracyClass = accClass,
                    nominalMm = nominalMm,
                    deviationMm = dev,
                    angleDeviationText = null,
                    minMm = dev?.let { nominalMm - it },
                    maxMm = dev?.let { nominalMm + it },
                    rangeLabel = row.label,
                    note = if (dev == null) "Для данного интервала класс «${accClass.code}» не применяется по ГОСТ 30893.1." else ""
                )
            }
            Gost30893DimType.CHAMFER_RADIUS -> {
                if (nominalMm < 0.5) {
                    return Gost30893Result(dimType, accClass, nominalMm, null, null, null, null, "< 0,5 мм", "Для фасок и радиусов < 0,5 мм допуск указывают прямо на чертеже.")
                }
                val (label, dev) = when {
                    nominalMm <= 3.0 -> "от 0,5 до 3 мм" to if (accClass == Gost30893Class.F || accClass == Gost30893Class.M) 0.2 else 0.4
                    nominalMm <= 6.0 -> "св. 3 до 6 мм" to if (accClass == Gost30893Class.F || accClass == Gost30893Class.M) 0.5 else 1.0
                    else -> "св. 6 мм" to if (accClass == Gost30893Class.F || accClass == Gost30893Class.M) 1.0 else 2.0
                }
                Gost30893Result(
                    dimType = dimType,
                    accuracyClass = accClass,
                    nominalMm = nominalMm,
                    deviationMm = dev,
                    angleDeviationText = null,
                    minMm = (nominalMm - dev).coerceAtLeast(0.0),
                    maxMm = nominalMm + dev,
                    rangeLabel = label,
                    note = "Радиусы скруглений и высоты фасок (табл. 2 ГОСТ 30893.1-2002)."
                )
            }
            Gost30893DimType.ANGLE -> {
                val (label, angText) = when {
                    nominalMm <= 10.0 -> "до 10 мм" to when (accClass) {
                        Gost30893Class.F, Gost30893Class.M -> "±1°"
                        Gost30893Class.C -> "±1°30'"
                        Gost30893Class.V -> "±3°"
                    }
                    nominalMm <= 50.0 -> "св. 10 до 50 мм" to when (accClass) {
                        Gost30893Class.F, Gost30893Class.M -> "±0°30'"
                        Gost30893Class.C -> "±1°"
                        Gost30893Class.V -> "±2°"
                    }
                    nominalMm <= 120.0 -> "св. 50 до 120 мм" to when (accClass) {
                        Gost30893Class.F, Gost30893Class.M -> "±0°20'"
                        Gost30893Class.C -> "±0°30'"
                        Gost30893Class.V -> "±1°"
                    }
                    nominalMm <= 400.0 -> "св. 120 до 400 мм" to when (accClass) {
                        Gost30893Class.F, Gost30893Class.M -> "±0°10'"
                        Gost30893Class.C -> "±0°15'"
                        Gost30893Class.V -> "±0°30'"
                    }
                    else -> "св. 400 мм" to when (accClass) {
                        Gost30893Class.F, Gost30893Class.M -> "±0°05'"
                        Gost30893Class.C -> "±0°10'"
                        Gost30893Class.V -> "±0°20'"
                    }
                }
                Gost30893Result(
                    dimType = dimType,
                    accuracyClass = accClass,
                    nominalMm = nominalMm,
                    deviationMm = null,
                    angleDeviationText = angText,
                    minMm = null,
                    maxMm = null,
                    rangeLabel = "Короткая сторона: $label",
                    note = "Табл. 3 ГОСТ 30893.1-2002 (в градусах и минутах)."
                )
            }
        }
    }

    fun calculateOst(
        standard: ToleranceStandardMode,
        elementType: OstElementType,
        grade: Int,
        nominalMm: Double
    ): ToleranceResult? {
        if (!nominalMm.isFinite() || nominalMm <= 0.0 || nominalMm > 3150.0) return null
        val base = when (elementType) {
            OstElementType.HOLE -> calculateHole(nominalMm, "H", grade)
            OstElementType.SHAFT -> calculateShaft(nominalMm, "h", grade)
            OstElementType.OTHER -> calculateHole(nominalMm, "JS", grade)
        } ?: return null

        val stdNote = when (standard) {
            ToleranceStandardMode.OST_1_02578_86 ->
                "По ОСТ 1 02578-86: неуказанные предельные отклонения H$grade, h$grade, ±IT$grade/2 (по умолчанию 14 квалитет)."
            ToleranceStandardMode.OST_4G0_070_014 ->
                "По ОСТ 4Г0.070.014 (детали РЭА): отверстия H$grade, валы h$grade, прочие ±IT$grade/2 (размеры от 0,1 мм)."
            else -> ""
        }
        val tag = when (elementType) {
            OstElementType.HOLE -> "H$grade"
            OstElementType.SHAFT -> "h$grade"
            OstElementType.OTHER -> "±IT$grade/2"
        }
        return base.copy(
            designation = "${formatCompactNom(nominalMm)} ($tag)",
            note = stdNote
        )
    }

    fun formatDeviationMm(um: Double): String {
        val mm = um / 1000.0
        if (abs(mm) < 1e-7) return "0"
        val sign = if (mm > 0.0) "+" else "−"
        val absMm = abs(mm)
        val formatted = String.format(java.util.Locale.US, "%.4f", absMm).trimEnd('0').trimEnd('.')
        return "$sign$formatted"
    }

    private fun formatCompactNom(v: Double): String {
        val r = round(v * 1000.0) / 1000.0
        return if (abs(r - round(r)) < 1e-6) round(r).toInt().toString()
        else String.format(java.util.Locale.US, "%.3f", r).trimEnd('0').trimEnd('.')
    }
}
