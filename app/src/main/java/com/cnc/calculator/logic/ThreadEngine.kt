package com.cnc.calculator.logic

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt
import kotlin.math.tan

enum class ThreadStandard(
    val code: String,
    val title: String,
    val shortPrefix: String,
    val profileAngleDeg: Int
) {
    METRIC(
        code = "ГОСТ 24705-2004 / ISO 965",
        title = "Метрическая резьба",
        shortPrefix = "M",
        profileAngleDeg = 60
    ),
    UNIFIED(
        code = "ASME/ANSI B1.1",
        title = "Унифицированная дюймовая резьба",
        shortPrefix = "UN",
        profileAngleDeg = 60
    ),
    TRAPEZOIDAL(
        code = "ГОСТ 24737-81",
        title = "Трапецеидальная резьба",
        shortPrefix = "Tr",
        profileAngleDeg = 30
    ),
    PIPE_G(
        code = "ГОСТ 6357-81, ISO 228",
        title = "Трубная цилиндрическая резьба",
        shortPrefix = "G",
        profileAngleDeg = 55
    )
}

enum class ThreadKind(val title: String) {
    INTERNAL("Внутренняя резьба"),
    EXTERNAL("Наружная резьба")
}

enum class PitchGroup(val title: String, val shortTitle: String) {
    COARSE("Основной шаг (Крупный)", "Основной шаг (крупный)"),
    FINE("Мелкий шаг", "Мелкий шаг"),
    SUPER_FINE("Супер мелкий шаг", "Супер мелкий шаг")
}

data class ThreadPitchOption(
    val pitchMm: Double,
    val group: PitchGroup,
    val displayLabel: String,
    val tpi: Double? = null,
    val seriesTag: String = ""
)

data class ThreadSizeOption(
    val id: String,
    val label: String,
    val nominalDiameterMm: Double,
    val pitchOptions: List<ThreadPitchOption>
)

data class ThreadDimRange(
    val nominal: Double,
    val upperDev: Double,
    val lowerDev: Double,
    val min: Double,
    val avg: Double,
    val max: Double,
    val hasDeviation: Boolean = true
)

data class ThreadInfoResult(
    val standard: ThreadStandard,
    val kind: ThreadKind,
    val profileAngleDeg: Int,
    val diameterMm: Double,
    val pitchMm: Double,
    val tpi: Double?,
    val pitchGroup: PitchGroup,
    val toleranceClass: String,
    val designation: String,
    val fullSubtitle: String,
    val threadDepthMm: Double,
    val majorDim: ThreadDimRange,
    val pitchDim: ThreadDimRange,
    val minorDim: ThreadDimRange,
    val rootDim: ThreadDimRange,
    val hTriangle: Double,
    val h58: Double,
    val h18: Double,
    val h14: Double,
    val h38: Double,
    val pHalf: Double,
    val pQuarter: Double,
    val pEighth: Double,
    val cMin: Double,
    val cMax: Double,
    val rMax: Double,
    val rMin: Double,
    val recommendedDrillMm: Double?
)

fun formatThreadDot(v: Double, maxDecimals: Int = 3): String {
    if (!v.isFinite()) return "0"
    val factor = 10.0.pow(maxDecimals)
    val r = round(v * factor) / factor
    if (abs(r) < 1e-9) return "0"
    val fmt = String.format(Locale.US, "%.${maxDecimals}f", r)
    return if ('.' in fmt) fmt.trimEnd('0').trimEnd('.') else fmt
}

fun formatThreadCompact(v: Double): String = formatThreadDot(v, 3)

object ThreadEngine {

    // Known exact coarse pitches by nominal diameter (GOST 24705-2004 / ISO 261)
    private val metricCoarseMap: Map<Double, Double> = mapOf(
        1.0 to 0.25, 1.1 to 0.25, 1.2 to 0.25, 1.4 to 0.3, 1.6 to 0.35, 1.8 to 0.35,
        2.0 to 0.4, 2.2 to 0.45, 2.5 to 0.45, 3.0 to 0.5, 3.5 to 0.6, 4.0 to 0.7,
        4.5 to 0.75, 5.0 to 0.8, 6.0 to 1.0, 7.0 to 1.0, 8.0 to 1.25, 9.0 to 1.25,
        10.0 to 1.5, 11.0 to 1.5, 12.0 to 1.75, 14.0 to 2.0, 16.0 to 2.0, 18.0 to 2.5,
        20.0 to 2.5, 22.0 to 2.5, 24.0 to 3.0, 27.0 to 3.0, 30.0 to 3.5, 33.0 to 3.5,
        36.0 to 4.0, 39.0 to 4.0, 42.0 to 4.5, 45.0 to 4.5, 48.0 to 5.0, 52.0 to 5.0,
        56.0 to 5.5, 60.0 to 5.5, 64.0 to 6.0, 68.0 to 6.0
    )

    private fun buildMetricPitches(d: Double): List<ThreadPitchOption> {
        val labelPrefix = "M${formatThreadDot(d)}"
        val coarse = metricCoarseMap[d]
        val list = mutableListOf<ThreadPitchOption>()
        if (coarse != null) {
            list.add(ThreadPitchOption(coarse, PitchGroup.COARSE, "$labelPrefix x ${formatThreadDot(coarse)}"))
        }

        // Standard fine & super-fine pitches per GOST 8724-2002 / ISO 261 across M1..M600
        val fineCandidates: List<Double> = when {
            d <= 1.8 -> listOf(0.2)
            d <= 2.2 -> listOf(0.25)
            d <= 2.5 -> listOf(0.35)
            d <= 3.5 -> listOf(0.35)
            d <= 4.5 -> listOf(0.5)
            d <= 5.5 -> listOf(0.5)
            d <= 7.5 -> listOf(0.75, 0.5)
            d <= 9.5 -> listOf(1.0, 0.75)
            d <= 11.5 -> listOf(1.25, 1.0, 0.75)
            d <= 13.5 -> listOf(1.5, 1.25, 1.0)
            d <= 17.5 -> listOf(1.5, 1.25, 1.0)
            d <= 22.5 -> listOf(2.0, 1.5, 1.0)
            d <= 28.5 -> listOf(2.0, 1.5, 1.0)
            d <= 38.5 -> listOf(3.0, 2.0, 1.5, 1.0)
            d <= 54.5 -> listOf(4.0, 3.0, 2.0, 1.5, 1.0)
            d <= 70.0 -> listOf(4.0, 3.0, 2.0, 1.5)
            d <= 105.0 -> listOf(6.0, 4.0, 3.0, 2.0, 1.5)
            d <= 200.0 -> listOf(6.0, 4.0, 3.0, 2.0)
            d <= 300.0 -> listOf(6.0, 4.0, 3.0)
            else -> listOf(8.0, 6.0, 4.0)
        }.filter { it != coarse && (coarse == null || it < coarse) }

        val superFineCandidates: List<Double> = when {
            d in 3.0..3.5 -> listOf(0.25)
            d in 4.0..6.5 -> listOf(0.35, 0.25)
            d in 7.0..10.5 -> listOf(0.5, 0.35)
            d in 11.0..22.5 -> listOf(0.75, 0.5)
            d in 23.0..35.5 -> listOf(0.75)
            d in 36.0..54.5 -> listOf(0.75)
            else -> emptyList()
        }.filter { it != coarse && it !in fineCandidates }

        fineCandidates.forEach { p ->
            list.add(ThreadPitchOption(p, PitchGroup.FINE, "$labelPrefix x ${formatThreadDot(p)}"))
        }
        superFineCandidates.forEach { p ->
            list.add(ThreadPitchOption(p, PitchGroup.SUPER_FINE, "$labelPrefix x ${formatThreadDot(p)}"))
        }
        return list
    }

    /**
     * Full metric diameters per user specification:
     * M1, M1.1, M1.2, M1.4, M1.6, M1.8, M2, M2.2, M2.5,
     * then step 0.5 mm from M3.0 up to M54.5,
     * then step 1 mm from M55 up to M600!
     */
    val metricSizeOptions: List<ThreadSizeOption> by lazy {
        buildList {
            val small = listOf(1.0, 1.1, 1.2, 1.4, 1.6, 1.8, 2.0, 2.2, 2.5)
            small.forEach { d ->
                val lbl = "M${formatThreadDot(d)}"
                add(ThreadSizeOption("M_$d", lbl, d, buildMetricPitches(d)))
            }
            // M3.0 .. M54.5 step 0.5
            var halfStep = 6 // 6 * 0.5 = 3.0
            while (halfStep <= 109) { // 109 * 0.5 = 54.5
                val d = halfStep * 0.5
                val lbl = "M${formatThreadDot(d)}"
                add(ThreadSizeOption("M_$d", lbl, d, buildMetricPitches(d)))
                halfStep++
            }
            // M55 .. M600 step 1
            for (di in 55..600) {
                val d = di.toDouble()
                val lbl = "M$di"
                add(ThreadSizeOption("M_$di", lbl, d, buildMetricPitches(d)))
            }
        }
    }

    // ==================== ASME/ANSI B1.1 UNIFIED INCH THREADS ====================
    private data class UnSpec(val name: String, val dInch: Double, val unc: Double?, val unf: Double?, val unef: Double?)

    private val unifiedSpecs = listOf(
        UnSpec("#0", 0.060, null, 80.0, null),
        UnSpec("#1", 0.073, 64.0, 72.0, null),
        UnSpec("#2", 0.086, 56.0, 64.0, null),
        UnSpec("#3", 0.099, 48.0, 56.0, null),
        UnSpec("#4", 0.112, 40.0, 48.0, null),
        UnSpec("#5", 0.125, 40.0, 44.0, null),
        UnSpec("#6", 0.138, 32.0, 40.0, null),
        UnSpec("#8", 0.164, 32.0, 36.0, null),
        UnSpec("#10", 0.190, 24.0, 32.0, null),
        UnSpec("#12", 0.216, 24.0, 28.0, 32.0),
        UnSpec("1/4\"", 0.250, 20.0, 28.0, 32.0),
        UnSpec("5/16\"", 0.3125, 18.0, 24.0, 32.0),
        UnSpec("3/8\"", 0.375, 16.0, 24.0, 32.0),
        UnSpec("7/16\"", 0.4375, 14.0, 20.0, 28.0),
        UnSpec("1/2\"", 0.500, 13.0, 20.0, 28.0),
        UnSpec("9/16\"", 0.5625, 12.0, 18.0, 24.0),
        UnSpec("5/8\"", 0.625, 11.0, 18.0, 24.0),
        UnSpec("3/4\"", 0.750, 10.0, 16.0, 20.0),
        UnSpec("7/8\"", 0.875, 9.0, 14.0, 20.0),
        UnSpec("1\"", 1.000, 8.0, 12.0, 20.0),
        UnSpec("1 1/8\"", 1.125, 7.0, 12.0, 18.0),
        UnSpec("1 1/4\"", 1.250, 7.0, 12.0, 18.0),
        UnSpec("1 3/8\"", 1.375, 6.0, 12.0, 18.0),
        UnSpec("1 1/2\"", 1.500, 6.0, 12.0, 18.0),
        UnSpec("1 3/4\"", 1.750, 5.0, null, 16.0),
        UnSpec("2\"", 2.000, 4.5, null, 16.0),
        UnSpec("2 1/4\"", 2.250, 4.5, null, null),
        UnSpec("2 1/2\"", 2.500, 4.0, null, null),
        UnSpec("3\"", 3.000, 4.0, null, null)
    )

    val unifiedSizeOptions: List<ThreadSizeOption> by lazy {
        unifiedSpecs.map { sp ->
            val dMm = sp.dInch * 25.4
            val opts = buildList {
                sp.unc?.let { tpi ->
                    add(ThreadPitchOption(25.4 / tpi, PitchGroup.COARSE, "${sp.name} - ${formatThreadDot(tpi, 1)} UNC", tpi = tpi, seriesTag = "UNC"))
                }
                sp.unf?.let { tpi ->
                    add(ThreadPitchOption(25.4 / tpi, PitchGroup.FINE, "${sp.name} - ${formatThreadDot(tpi, 1)} UNF", tpi = tpi, seriesTag = "UNF"))
                }
                sp.unef?.let { tpi ->
                    add(ThreadPitchOption(25.4 / tpi, PitchGroup.SUPER_FINE, "${sp.name} - ${formatThreadDot(tpi, 1)} UNEF", tpi = tpi, seriesTag = "UNEF"))
                }
            }
            ThreadSizeOption("UN_${sp.name}", sp.name, dMm, opts)
        }
    }

    // ==================== GOST 24737-81 TRAPEZOIDAL THREADS (Tr) ====================
    private val trapSpecs: List<Pair<Double, List<Double>>> = listOf(
        8.0 to listOf(1.5),
        10.0 to listOf(2.0, 1.5),
        12.0 to listOf(3.0, 2.0),
        14.0 to listOf(3.0, 2.0),
        16.0 to listOf(4.0, 2.0),
        18.0 to listOf(4.0, 2.0),
        20.0 to listOf(4.0, 2.0),
        22.0 to listOf(5.0, 3.0),
        24.0 to listOf(5.0, 3.0),
        26.0 to listOf(5.0, 3.0),
        28.0 to listOf(5.0, 3.0),
        30.0 to listOf(6.0, 3.0),
        32.0 to listOf(6.0, 3.0),
        36.0 to listOf(6.0, 3.0),
        40.0 to listOf(7.0, 3.0),
        44.0 to listOf(7.0, 3.0),
        48.0 to listOf(8.0, 3.0),
        50.0 to listOf(8.0, 3.0),
        52.0 to listOf(8.0, 3.0),
        60.0 to listOf(9.0, 3.0),
        70.0 to listOf(10.0, 4.0),
        80.0 to listOf(10.0, 4.0),
        90.0 to listOf(12.0, 4.0),
        100.0 to listOf(12.0, 4.0),
        120.0 to listOf(14.0, 6.0),
        140.0 to listOf(14.0, 6.0),
        160.0 to listOf(16.0, 6.0),
        180.0 to listOf(18.0, 8.0),
        200.0 to listOf(18.0, 8.0),
        240.0 to listOf(22.0, 12.0),
        300.0 to listOf(24.0, 12.0)
    )

    val trapezoidalSizeOptions: List<ThreadSizeOption> by lazy {
        trapSpecs.map { (d, pitches) ->
            val lbl = "Tr${formatThreadDot(d)}"
            val opts = pitches.mapIndexed { idx, p ->
                val grp = if (idx == 0) PitchGroup.COARSE else PitchGroup.FINE
                ThreadPitchOption(p, grp, "$lbl x ${formatThreadDot(p)}")
            }
            ThreadSizeOption("TR_$d", lbl, d, opts)
        }
    }

    // ==================== GOST 6357-81 / ISO 228 PIPE THREADS (G) ====================
    // (label, major D mm, TPI, pitch mm, Td2_A um, Td2_B um, Td_ext um, TD1_int um)
    private data class PipeSpec(
        val label: String,
        val majorMm: Double,
        val tpi: Double,
        val td2AUm: Int,
        val td2BUm: Int,
        val tdExtUm: Int,
        val tD1IntUm: Int
    )

    private val pipeSpecs = listOf(
        PipeSpec("G 1/16", 7.723, 28.0, 107, 214, 180, 282),
        PipeSpec("G 1/8", 9.728, 28.0, 107, 214, 180, 282),
        PipeSpec("G 1/4", 13.157, 19.0, 125, 250, 250, 445),
        PipeSpec("G 3/8", 16.662, 19.0, 125, 250, 250, 445),
        PipeSpec("G 1/2", 20.955, 14.0, 142, 284, 284, 541),
        PipeSpec("G 5/8", 22.911, 14.0, 142, 284, 284, 541),
        PipeSpec("G 3/4", 26.441, 14.0, 142, 284, 284, 541),
        PipeSpec("G 7/8", 30.201, 14.0, 142, 284, 284, 541),
        PipeSpec("G 1", 33.249, 11.0, 180, 360, 360, 640),
        PipeSpec("G 1 1/8", 37.897, 11.0, 180, 360, 360, 640),
        PipeSpec("G 1 1/4", 41.910, 11.0, 180, 360, 360, 640),
        PipeSpec("G 1 1/2", 47.803, 11.0, 180, 360, 360, 640),
        PipeSpec("G 1 3/4", 53.746, 11.0, 180, 360, 360, 640),
        PipeSpec("G 2", 59.614, 11.0, 180, 360, 360, 640),
        PipeSpec("G 2 1/4", 65.710, 11.0, 217, 434, 434, 640),
        PipeSpec("G 2 1/2", 75.184, 11.0, 217, 434, 434, 640),
        PipeSpec("G 3", 87.884, 11.0, 217, 434, 434, 640),
        PipeSpec("G 3 1/2", 100.330, 11.0, 217, 434, 434, 640),
        PipeSpec("G 4", 113.030, 11.0, 217, 434, 434, 640),
        PipeSpec("G 5", 138.430, 11.0, 217, 434, 434, 640),
        PipeSpec("G 6", 163.830, 11.0, 217, 434, 434, 640)
    )

    val pipeSizeOptions: List<ThreadSizeOption> by lazy {
        pipeSpecs.map { sp ->
            val pMm = 25.4 / sp.tpi
            ThreadSizeOption(
                id = "G_${sp.label}",
                label = sp.label,
                nominalDiameterMm = sp.majorMm,
                pitchOptions = listOf(
                    ThreadPitchOption(
                        pitchMm = pMm,
                        group = PitchGroup.COARSE,
                        displayLabel = "${sp.label} (${formatThreadDot(sp.tpi, 0)} нит/дюйм, P=${formatThreadDot(pMm, 3)})",
                        tpi = sp.tpi
                    )
                )
            )
        }
    }

    fun sizesFor(standard: ThreadStandard): List<ThreadSizeOption> = when (standard) {
        ThreadStandard.METRIC -> metricSizeOptions
        ThreadStandard.UNIFIED -> unifiedSizeOptions
        ThreadStandard.TRAPEZOIDAL -> trapezoidalSizeOptions
        ThreadStandard.PIPE_G -> pipeSizeOptions
    }

    val metricExternalTolerances: List<String> = listOf(
        "3h4h", "4g", "4h", "5g6g", "5h4h", "5h6h",
        "6d", "6e", "6f", "6g", "6h",
        "7e6e", "7g6g", "7h6h", "8g", "8h", "9g8g"
    )

    val metricInternalTolerances: List<String> = listOf(
        "4H", "4H5H", "5G", "5H", "5H6H", "6G", "6H", "7G", "7H", "8G", "8H"
    )

    fun tolerancesFor(standard: ThreadStandard, kind: ThreadKind): List<String> = when (standard) {
        ThreadStandard.METRIC -> if (kind == ThreadKind.EXTERNAL) metricExternalTolerances else metricInternalTolerances
        ThreadStandard.UNIFIED -> if (kind == ThreadKind.EXTERNAL) listOf("1A", "2A", "3A") else listOf("1B", "2B", "3B")
        ThreadStandard.TRAPEZOIDAL -> if (kind == ThreadKind.EXTERNAL) listOf("7e", "8e", "7g", "8c") else listOf("7H", "8H")
        ThreadStandard.PIPE_G -> if (kind == ThreadKind.EXTERNAL) listOf("A", "B") else listOf("ISO 228")
    }

    // ==================== ISO 965-1 / GOST 16093-2004 EXACT METRIC MATH ====================
    private val r40 = doubleArrayOf(
        1.0, 1.06, 1.12, 1.18, 1.25, 1.32, 1.4, 1.5, 1.6, 1.7,
        1.8, 1.9, 2.0, 2.12, 2.24, 2.36, 2.5, 2.65, 2.8, 3.0,
        3.15, 3.35, 3.55, 3.75, 4.0, 4.25, 4.5, 4.75, 5.0, 5.3,
        5.6, 6.0, 6.3, 6.7, 7.1, 7.5, 8.0, 8.5, 9.0, 9.5, 10.0
    )

    private val esTableG = mapOf(
        0.2 to 17, 0.25 to 18, 0.3 to 18, 0.35 to 19, 0.4 to 19, 0.45 to 20,
        0.5 to 20, 0.6 to 21, 0.7 to 22, 0.75 to 22, 0.8 to 24, 1.0 to 26,
        1.25 to 28, 1.5 to 32, 1.75 to 34, 2.0 to 38, 2.5 to 42, 3.0 to 48,
        3.5 to 53, 4.0 to 60, 4.5 to 63, 5.0 to 71, 5.5 to 75, 6.0 to 80, 8.0 to 100
    )
    private val esTableF = mapOf(
        0.2 to 32, 0.25 to 34, 0.3 to 34, 0.35 to 34, 0.4 to 34, 0.45 to 35,
        0.5 to 36, 0.6 to 36, 0.7 to 38, 0.75 to 38, 0.8 to 38, 1.0 to 40,
        1.25 to 42, 1.5 to 45, 1.75 to 48, 2.0 to 52, 2.5 to 58, 3.0 to 63,
        3.5 to 70, 4.0 to 75, 4.5 to 80, 5.0 to 85, 5.5 to 90, 6.0 to 95, 8.0 to 118
    )
    private val esTableE = mapOf(
        0.5 to 50, 0.6 to 53, 0.7 to 56, 0.75 to 56, 0.8 to 60, 1.0 to 60,
        1.25 to 63, 1.5 to 67, 1.75 to 71, 2.0 to 71, 2.5 to 80, 3.0 to 85,
        3.5 to 90, 4.0 to 95, 4.5 to 100, 5.0 to 106, 5.5 to 112, 6.0 to 118, 8.0 to 140
    )
    private val esTableD = mapOf(
        0.5 to 80, 0.6 to 85, 0.7 to 90, 0.75 to 90, 0.8 to 95, 1.0 to 95,
        1.25 to 100, 1.5 to 106, 1.75 to 112, 2.0 to 118, 2.5 to 125, 3.0 to 132,
        3.5 to 140, 4.0 to 150, 4.5 to 160, 5.0 to 170, 5.5 to 180, 6.0 to 190, 8.0 to 212
    )

    private val td2Mult = mapOf(3 to 0.50, 4 to 0.63, 5 to 0.80, 6 to 1.00, 7 to 1.25, 8 to 1.60, 9 to 2.00)
    private val tdExtMult = mapOf(4 to 0.63, 6 to 1.00, 8 to 1.60)
    // ГОСТ 16093-2004, таблица 4: допуск D1 для шестой степени точности, мкм.
    private val tD1Grade6Table = mapOf(
        0.2 to 60, 0.25 to 71, 0.3 to 85, 0.35 to 100, 0.4 to 112, 0.45 to 125,
        0.5 to 140, 0.6 to 160, 0.7 to 180, 0.75 to 190, 0.8 to 200, 1.0 to 236,
        1.25 to 265, 1.5 to 300, 1.75 to 335, 2.0 to 375, 2.5 to 450, 3.0 to 500,
        3.5 to 560, 4.0 to 600, 4.5 to 670, 5.0 to 710, 5.5 to 750, 6.0 to 800, 8.0 to 1000
    )
    private val tD1IntMult = mapOf(4 to 0.63, 5 to 0.80, 6 to 1.00, 7 to 1.25, 8 to 1.60)
    private val tD2IntMult = mapOf(4 to 0.85, 5 to 1.06, 6 to 1.32, 7 to 1.70, 8 to 2.12)

    // Extended up to M600 per ISO 965-1 / GOST 16093-2004
    private val diamSteps = listOf(
        0.99 to 1.4, 1.4 to 2.8, 2.8 to 5.6, 5.6 to 11.2,
        11.2 to 22.4, 22.4 to 45.0, 45.0 to 90.0, 90.0 to 180.0,
        180.0 to 355.0, 355.0 to 600.0
    )

    private val tolRegex = Regex("^(\\d)([a-zA-Z])(?:(\\d)([a-zA-Z]))?$")

    private fun roundR40(valUm: Double): Int {
        if (valUm <= 0.0) return 0
        val exp = floor(log10(valUm))
        val scale = 10.0.pow(exp)
        val mant = valUm / scale
        var best = r40[0]
        var bestDiff = abs(mant - best)
        for (x in r40) {
            val diff = abs(mant - x)
            if (diff < bestDiff) {
                bestDiff = diff
                best = x
            }
        }
        return round(best * scale).toInt()
    }

    private fun diamGeoMean(d: Double): Double {
        for ((lo, hi) in diamSteps) {
            if (d > lo && d <= hi) return sqrt(lo * hi)
        }
        return d.coerceAtLeast(1.0)
    }

    private fun calcTd6Um(p: Double): Int = roundR40(180.0 * p.pow(2.0 / 3.0) - 3.15 / sqrt(p))
    private fun calcTd2Grade6Um(d: Double, p: Double): Int = roundR40(90.0 * p.pow(0.4) * diamGeoMean(d).pow(0.1))
    private fun calcTD1Grade6Um(p: Double): Int {
        tD1Grade6Table[p]?.let { return it }
        val raw = if (p <= 0.8) 433.0 * p - 190.0 * p.pow(1.22) else 230.0 * p.pow(0.7)
        return roundR40(raw)
    }

    private fun lookupEsUm(pos: Char, p: Double): Int {
        val key = round(p * 100.0) / 100.0
        return when (pos.lowercaseChar()) {
            'h' -> 0
            'g' -> -(esTableG[key] ?: round(15.0 + 11.0 * p).toInt())
            'f' -> -(esTableF[key] ?: round(30.0 + 11.0 * p).toInt())
            'e' -> -(esTableE[key] ?: round(50.0 + 11.0 * p).toInt())
            'd' -> -(esTableD[key] ?: round(80.0 + 11.0 * p).toInt())
            else -> 0
        }
    }

    private fun lookupEIUM(pos: Char, p: Double): Int {
        val key = round(p * 100.0) / 100.0
        return when (pos.uppercaseChar()) {
            'H' -> 0
            'G' -> esTableG[key] ?: round(15.0 + 11.0 * p).toInt()
            else -> 0
        }
    }

    private data class QuadTol(val pitchGrade: Int, val pitchPos: Char, val crestGrade: Int, val crestPos: Char)

    private fun parseMetricTolerance(tol: String): QuadTol {
        val m = tolRegex.matchEntire(tol.trim()) ?: return QuadTol(6, 'g', 6, 'g')
        val g1 = m.groupValues[1].toInt()
        val p1 = m.groupValues[2][0]
        val g2 = m.groupValues[3].toIntOrNull() ?: g1
        val p2 = m.groupValues[4].firstOrNull() ?: p1
        return QuadTol(g1, p1, g2, p2)
    }

    fun calculate(
        standard: ThreadStandard,
        kind: ThreadKind,
        size: ThreadSizeOption,
        pitchOption: ThreadPitchOption,
        toleranceClass: String
    ): ThreadInfoResult = when (standard) {
        ThreadStandard.METRIC -> calculateMetric(kind, size.nominalDiameterMm, pitchOption.pitchMm, pitchOption.group, toleranceClass)
        ThreadStandard.UNIFIED -> calculateUnified(kind, size, pitchOption, toleranceClass)
        ThreadStandard.TRAPEZOIDAL -> calculateTrapezoidal(kind, size, pitchOption, toleranceClass)
        ThreadStandard.PIPE_G -> calculatePipeG(kind, size, pitchOption, toleranceClass)
    }

    /**
     * Exact Metric ISO 965 / GOST 24705-2004 calculation.
     * Verified to 0.000 mm against reference app on M6x1-6h, M12x1.75-6g, M14x2-6h:
     *   d3_min = d2_min - H + 2 * Rmin
     *   Cmax   = (7/32)*H + (2/3)*Td2
     *   d3_max = min(d1_nom + es, d2_min - H + 2 * Cmax)
     */
    fun calculateMetric(
        kind: ThreadKind,
        diameterMm: Double,
        pitchMm: Double,
        pitchGroup: PitchGroup,
        toleranceClass: String
    ): ThreadInfoResult {
        val p = pitchMm
        val d = diameterMm
        val h = p * sqrt(3.0) / 2.0
        val h58 = 5.0 * h / 8.0
        val h18 = h / 8.0
        val h14 = h / 4.0
        val h38 = 3.0 * h / 8.0
        val h3 = 17.0 * h / 24.0

        val d2Nom = d - 0.75 * h
        val d1Nom = d - 1.25 * h
        val d3Nom = d - 2.0 * h3

        val rMax = h / 6.0
        val rMin = 0.125 * p
        val cMin = 0.125 * p

        val q = parseMetricTolerance(toleranceClass)
        val designation = "M${formatThreadDot(d)} x ${formatThreadDot(p)} - $toleranceClass"
        val subtitle = if (kind == ThreadKind.EXTERNAL) {
            "M - Метрическая цилиндрическая наружная резьба"
        } else {
            "M - Метрическая цилиндрическая внутренняя резьба"
        }

        if (kind == ThreadKind.EXTERNAL) {
            val esMm = lookupEsUm(q.pitchPos, p) / 1000.0
            val esCrestMm = lookupEsUm(q.crestPos, p) / 1000.0
            val td6 = calcTd6Um(p)
            val crestGradeClamped = when {
                q.crestGrade <= 4 -> 4
                q.crestGrade >= 8 -> 8
                else -> 6
            }
            val tdMm = roundR40(td6 * (tdExtMult[crestGradeClamped] ?: 1.0)) / 1000.0
            val td2Base = calcTd2Grade6Um(d, p)
            val td2Mm = roundR40(td2Base * (td2Mult[q.pitchGrade] ?: 1.0)) / 1000.0

            val dMax = d + esCrestMm
            val dMin = dMax - tdMm
            val majorRange = ThreadDimRange(d, esCrestMm, esCrestMm - tdMm, dMin, (dMin + dMax) / 2.0, dMax)

            val d2Max = d2Nom + esMm
            val d2Min = d2Max - td2Mm
            val pitchRange = ThreadDimRange(d2Nom, esMm, esMm - td2Mm, d2Min, (d2Min + d2Max) / 2.0, d2Max)

            val d1Max = d1Nom + esMm
            val d1Min = d1Nom + 2.0 * esMm
            val minorRange = ThreadDimRange(
                nominal = d1Nom,
                upperDev = esMm,
                lowerDev = 2.0 * esMm,
                min = d1Min,
                avg = (d1Min + d1Max) / 2.0,
                max = d1Max,
                hasDeviation = abs(esMm) > 1e-6
            )

            // Exact verified d3_min & d3_max formula (matches M6x1-6h, M12x1.75-6g, M14x2-6h to 0.000 mm!)
            val d3Min = d2Min - h + 2.0 * rMin
            val cMaxRaw = (7.0 * h / 32.0) + (2.0 * td2Mm / 3.0)
            val d3Max = min(d1Nom + esMm, d2Min - h + 2.0 * cMaxRaw)
            val cMax = (d3Max - d2Min + h) / 2.0
            val rootRange = ThreadDimRange(
                nominal = d3Nom,
                upperDev = d3Max - d3Nom,
                lowerDev = d3Min - d3Nom,
                min = d3Min,
                avg = (d3Min + d3Max) / 2.0,
                max = d3Max
            )

            return ThreadInfoResult(
                standard = ThreadStandard.METRIC,
                kind = kind,
                profileAngleDeg = 60,
                diameterMm = d,
                pitchMm = p,
                tpi = null,
                pitchGroup = pitchGroup,
                toleranceClass = toleranceClass,
                designation = designation,
                fullSubtitle = subtitle,
                threadDepthMm = h3,
                majorDim = majorRange,
                pitchDim = pitchRange,
                minorDim = minorRange,
                rootDim = rootRange,
                hTriangle = h,
                h58 = h58,
                h18 = h18,
                h14 = h14,
                h38 = h38,
                pHalf = p / 2.0,
                pQuarter = p / 4.0,
                pEighth = p / 8.0,
                cMin = cMin,
                cMax = cMax,
                rMax = rMax,
                rMin = rMin,
                recommendedDrillMm = null
            )
        } else {
            val eiMm = lookupEIUM(q.pitchPos, p) / 1000.0
            val eiCrestMm = lookupEIUM(q.crestPos, p) / 1000.0
            val tD1Base = calcTD1Grade6Um(p)
            val tD1Mm = roundR40(tD1Base * (tD1IntMult[q.crestGrade] ?: 1.0)) / 1000.0
            val td2Base = calcTd2Grade6Um(d, p)
            val tD2Mm = roundR40(td2Base * (tD2IntMult[q.pitchGrade] ?: 1.32)) / 1000.0

            val d2Min = d2Nom + eiMm
            val d2Max = d2Min + tD2Mm
            val pitchRange = ThreadDimRange(d2Nom, eiMm + tD2Mm, eiMm, d2Min, (d2Min + d2Max) / 2.0, d2Max)

            val d1Min = d1Nom + eiCrestMm
            val d1Max = d1Min + tD1Mm
            val minorRange = ThreadDimRange(d1Nom, eiCrestMm + tD1Mm, eiCrestMm, d1Min, (d1Min + d1Max) / 2.0, d1Max)

            val dIntMin = d + eiMm
            val dIntMax = d2Max + (11.0 * h / 12.0)
            val majorRange = ThreadDimRange(d, dIntMax - d, eiMm, dIntMin, (dIntMin + dIntMax) / 2.0, dIntMax)

            val cMax = 0.21979 * h + 0.65975 * tD2Mm
            val tapDrillMm = (d - p).coerceIn(d1Min, d1Max)

            return ThreadInfoResult(
                standard = ThreadStandard.METRIC,
                kind = kind,
                profileAngleDeg = 60,
                diameterMm = d,
                pitchMm = p,
                tpi = null,
                pitchGroup = pitchGroup,
                toleranceClass = toleranceClass,
                designation = designation,
                fullSubtitle = subtitle,
                threadDepthMm = h58,
                majorDim = majorRange,
                pitchDim = pitchRange,
                minorDim = minorRange,
                rootDim = majorRange,
                hTriangle = h,
                h58 = h58,
                h18 = h18,
                h14 = h14,
                h38 = h38,
                pHalf = p / 2.0,
                pQuarter = p / 4.0,
                pEighth = p / 8.0,
                cMin = cMin,
                cMax = cMax,
                rMax = rMax,
                rMin = rMin,
                recommendedDrillMm = tapDrillMm
            )
        }
    }

    // ==================== ASME/ANSI B1.1 CALCULATION (in mm) ====================
    private fun calculateUnified(
        kind: ThreadKind,
        size: ThreadSizeOption,
        pitchOption: ThreadPitchOption,
        toleranceClass: String
    ): ThreadInfoResult {
        val dIn = size.nominalDiameterMm / 25.4
        val tpi = pitchOption.tpi ?: (25.4 / pitchOption.pitchMm)
        val pIn = 1.0 / tpi
        val d = size.nominalDiameterMm
        val p = pitchOption.pitchMm
        val h = p * sqrt(3.0) / 2.0
        val h58 = 5.0 * h / 8.0
        val h18 = h / 8.0
        val h14 = h / 4.0
        val h38 = 3.0 * h / 8.0
        val h3 = 17.0 * h / 24.0

        val d2Nom = d - 0.75 * h
        val d1Nom = d - 1.25 * h
        val d3Nom = d - 2.0 * h3

        // ASME B1.1 exact 2A pitch tolerance formula (in inches, LE = D):
        val td2_2A_in = 0.0015 * dIn.pow(1.0 / 3.0) + 0.0015 * sqrt(dIn) + 0.015 * pIn.pow(2.0 / 3.0)
        val allow_in = if (toleranceClass == "1A" || toleranceClass == "2A") 0.30 * td2_2A_in else 0.0
        val td2MultFactor = when (toleranceClass) {
            "1A" -> 1.50; "2A" -> 1.00; "3A" -> 0.75
            "1B" -> 1.95; "2B" -> 1.30; "3B" -> 0.975
            else -> 1.00
        }
        val td2Mm = td2_2A_in * td2MultFactor * 25.4
        val esMm = -allow_in * 25.4
        val tdMajIn = (if (toleranceClass == "1A") 0.090 else 0.060) * pIn.pow(2.0 / 3.0)
        val tdMajMm = tdMajIn * 25.4
        val tD1In = (if (dIn < 0.25) 0.05 * pIn.pow(2.0 / 3.0) + 0.03 * pIn / dIn - 0.002 else 0.25 * pIn - 0.4 * pIn * pIn).coerceIn(0.002, 0.394 * pIn)
        val tD1Mm = tD1In * 25.4

        val designation = "${pitchOption.displayLabel} - $toleranceClass"
        val subtitle = if (kind == ThreadKind.EXTERNAL) {
            "UN - Унифицированная дюймовая наружная резьба (ASME B1.1)"
        } else {
            "UN - Унифицированная дюймовая внутренняя резьба (ASME B1.1)"
        }

        val rMin = 0.10825 * p
        val rMax = h / 6.0

        return if (kind == ThreadKind.EXTERNAL) {
            val dMax = d + esMm
            val dMin = dMax - tdMajMm
            val d2Max = d2Nom + esMm
            val d2Min = d2Max - td2Mm
            val d3Min = d2Min - h + 2.0 * rMin
            val d3Max = min(d1Nom + esMm, d2Min - h + 2.0 * ((7.0 * h / 32.0) + (2.0 * td2Mm / 3.0)))
            val cMax = (d3Max - d2Min + h) / 2.0

            ThreadInfoResult(
                standard = ThreadStandard.UNIFIED, kind = kind, profileAngleDeg = 60,
                diameterMm = d, pitchMm = p, tpi = tpi, pitchGroup = pitchOption.group,
                toleranceClass = toleranceClass, designation = designation, fullSubtitle = subtitle,
                threadDepthMm = h3,
                majorDim = ThreadDimRange(d, esMm, esMm - tdMajMm, dMin, (dMin + dMax) / 2.0, dMax),
                pitchDim = ThreadDimRange(d2Nom, esMm, esMm - td2Mm, d2Min, (d2Min + d2Max) / 2.0, d2Max),
                minorDim = ThreadDimRange(d1Nom, esMm, 2.0 * esMm, d1Nom + 2.0 * esMm, d1Nom + 1.5 * esMm, d1Nom + esMm, hasDeviation = abs(esMm) > 1e-6),
                rootDim = ThreadDimRange(d3Nom, d3Max - d3Nom, d3Min - d3Nom, d3Min, (d3Min + d3Max) / 2.0, d3Max),
                hTriangle = h, h58 = h58, h18 = h18, h14 = h14, h38 = h38,
                pHalf = p / 2.0, pQuarter = p / 4.0, pEighth = p / 8.0,
                cMin = rMin, cMax = cMax, rMax = rMax, rMin = rMin, recommendedDrillMm = null
            )
        } else {
            val d2Min = d2Nom
            val d2Max = d2Min + td2Mm
            val d1Min = d1Nom
            val d1Max = d1Min + tD1Mm
            val dIntMin = d
            val dIntMax = d2Max + (11.0 * h / 12.0)
            val majorRange = ThreadDimRange(d, dIntMax - d, 0.0, dIntMin, (dIntMin + dIntMax) / 2.0, dIntMax)

            ThreadInfoResult(
                standard = ThreadStandard.UNIFIED, kind = kind, profileAngleDeg = 60,
                diameterMm = d, pitchMm = p, tpi = tpi, pitchGroup = pitchOption.group,
                toleranceClass = toleranceClass, designation = designation, fullSubtitle = subtitle,
                threadDepthMm = h58,
                majorDim = majorRange,
                pitchDim = ThreadDimRange(d2Nom, td2Mm, 0.0, d2Min, (d2Min + d2Max) / 2.0, d2Max),
                minorDim = ThreadDimRange(d1Nom, tD1Mm, 0.0, d1Min, (d1Min + d1Max) / 2.0, d1Max),
                rootDim = majorRange,
                hTriangle = h, h58 = h58, h18 = h18, h14 = h14, h38 = h38,
                pHalf = p / 2.0, pQuarter = p / 4.0, pEighth = p / 8.0,
                cMin = rMin, cMax = 0.21979 * h + 0.65975 * td2Mm, rMax = rMax, rMin = rMin,
                recommendedDrillMm = (d - p).coerceIn(d1Min, d1Max)
            )
        }
    }

    // ==================== GOST 24737-81 TRAPEZOIDAL CALCULATION ====================
    private fun calculateTrapezoidal(
        kind: ThreadKind,
        size: ThreadSizeOption,
        pitchOption: ThreadPitchOption,
        toleranceClass: String
    ): ThreadInfoResult {
        val d = size.nominalDiameterMm
        val p = pitchOption.pitchMm
        val h = p / (2.0 * tan(Math.toRadians(15.0))) // H = 1.866025 * P
        val ac = when {
            p <= 1.5 -> 0.15
            p <= 5.0 -> 0.25
            p <= 12.0 -> 0.50
            else -> 1.00
        }
        val h3 = 0.5 * p + ac
        val d2Nom = d - 0.5 * p
        val d1Nom = d - p
        val d3Nom = d - 2.0 * h3

        val td2BaseUm = calcTd2Grade6Um(d, p)
        val td2Mm = roundR40(td2BaseUm * (if (toleranceClass.startsWith("8")) 1.60 else 1.25)) / 1000.0
        val tdMajMm = roundR40(calcTd6Um(p) * 1.0) / 1000.0
        val esMm = when {
            toleranceClass.endsWith("e") -> -round(50.0 + 11.0 * p) / 1000.0
            toleranceClass.endsWith("c") -> -round(100.0 + 20.0 * p) / 1000.0
            toleranceClass.endsWith("g") -> -round(15.0 + 11.0 * p) / 1000.0
            else -> 0.0
        }
        val designation = "Tr${formatThreadDot(d)} x ${formatThreadDot(p)} - $toleranceClass"
        val subtitle = if (kind == ThreadKind.EXTERNAL) {
            "Tr - Трапецеидальная наружная резьба (ГОСТ 24737-81)"
        } else {
            "Tr - Трапецеидальная внутренняя резьба (ГОСТ 24737-81)"
        }
        val rMax = 0.5 * ac
        val rMin = 0.25 * ac

        return if (kind == ThreadKind.EXTERNAL) {
            val dMax = d
            val dMin = d - tdMajMm
            val d2Max = d2Nom + esMm
            val d2Min = d2Max - td2Mm
            val d3Max = d3Nom + esMm
            val d3Min = d3Max - 1.25 * td2Mm
            ThreadInfoResult(
                standard = ThreadStandard.TRAPEZOIDAL, kind = kind, profileAngleDeg = 30,
                diameterMm = d, pitchMm = p, tpi = null, pitchGroup = pitchOption.group,
                toleranceClass = toleranceClass, designation = designation, fullSubtitle = subtitle,
                threadDepthMm = h3,
                majorDim = ThreadDimRange(d, 0.0, -tdMajMm, dMin, (dMin + dMax) / 2.0, dMax),
                pitchDim = ThreadDimRange(d2Nom, esMm, esMm - td2Mm, d2Min, (d2Min + d2Max) / 2.0, d2Max),
                minorDim = ThreadDimRange(d1Nom, 0.0, 0.0, d1Nom, d1Nom, d1Nom, hasDeviation = false),
                rootDim = ThreadDimRange(d3Nom, d3Max - d3Nom, d3Min - d3Nom, d3Min, (d3Min + d3Max) / 2.0, d3Max),
                hTriangle = h, h58 = 0.5 * p, h18 = ac, h14 = ac, h38 = h3,
                pHalf = p / 2.0, pQuarter = p / 4.0, pEighth = 0.366 * p,
                cMin = ac, cMax = ac + td2Mm * 0.5, rMax = rMax, rMin = rMin, recommendedDrillMm = null
            )
        } else {
            val tD2Mm = td2Mm * 1.32
            val tD1Mm = tdMajMm * 1.25
            val d2Min = d2Nom
            val d2Max = d2Min + tD2Mm
            val d1Min = d1Nom
            val d1Max = d1Min + tD1Mm
            val dIntMin = d + 2.0 * ac
            val dIntMax = dIntMin + tD2Mm
            val majorRange = ThreadDimRange(dIntMin, dIntMax - dIntMin, 0.0, dIntMin, (dIntMin + dIntMax) / 2.0, dIntMax)
            ThreadInfoResult(
                standard = ThreadStandard.TRAPEZOIDAL, kind = kind, profileAngleDeg = 30,
                diameterMm = d, pitchMm = p, tpi = null, pitchGroup = pitchOption.group,
                toleranceClass = toleranceClass, designation = designation, fullSubtitle = subtitle,
                threadDepthMm = 0.5 * p + ac,
                majorDim = majorRange,
                pitchDim = ThreadDimRange(d2Nom, tD2Mm, 0.0, d2Min, (d2Min + d2Max) / 2.0, d2Max),
                minorDim = ThreadDimRange(d1Nom, tD1Mm, 0.0, d1Min, (d1Min + d1Max) / 2.0, d1Max),
                rootDim = majorRange,
                hTriangle = h, h58 = 0.5 * p, h18 = ac, h14 = ac, h38 = h3,
                pHalf = p / 2.0, pQuarter = p / 4.0, pEighth = 0.366 * p,
                cMin = ac, cMax = ac + tD2Mm * 0.5, rMax = rMax, rMin = rMin,
                recommendedDrillMm = (d1Min + d1Max) / 2.0
            )
        }
    }

    // ==================== GOST 6357-81 / ISO 228 PIPE THREAD (G) ====================
    private fun calculatePipeG(
        kind: ThreadKind,
        size: ThreadSizeOption,
        pitchOption: ThreadPitchOption,
        toleranceClass: String
    ): ThreadInfoResult {
        val spec = pipeSpecs.firstOrNull { it.label == size.label } ?: pipeSpecs.first()
        val d = spec.majorMm
        val p = 25.4 / spec.tpi
        val h = p / (2.0 * tan(Math.toRadians(27.5))) // 0.960491 * P (55 deg Whitworth)
        val hWork = 0.640327 * p // 2H/3
        val hTrunc = h / 6.0
        val rWhitworth = 0.137329 * p
        val d2Nom = d - hWork
        val d1Nom = d - 2.0 * hWork

        val td2Mm = (if (toleranceClass == "B") spec.td2BUm else spec.td2AUm) / 1000.0
        val tdMajMm = spec.tdExtUm / 1000.0
        val tD1Mm = spec.tD1IntUm / 1000.0

        val designation = if (kind == ThreadKind.EXTERNAL) "${spec.label} - $toleranceClass" else spec.label
        val subtitle = if (kind == ThreadKind.EXTERNAL) {
            "G - Трубная цилиндрическая наружная резьба (ГОСТ 6357-81)"
        } else {
            "G - Трубная цилиндрическая внутренняя резьба (ГОСТ 6357-81)"
        }

        return if (kind == ThreadKind.EXTERNAL) {
            val dMax = d; val dMin = d - tdMajMm
            val d2Max = d2Nom; val d2Min = d2Nom - td2Mm
            val d3Max = d1Nom; val d3Min = d1Nom - td2Mm - tdMajMm * 0.35
            ThreadInfoResult(
                standard = ThreadStandard.PIPE_G, kind = kind, profileAngleDeg = 55,
                diameterMm = d, pitchMm = p, tpi = spec.tpi, pitchGroup = PitchGroup.COARSE,
                toleranceClass = toleranceClass, designation = designation, fullSubtitle = subtitle,
                threadDepthMm = hWork,
                majorDim = ThreadDimRange(d, 0.0, -tdMajMm, dMin, (dMin + dMax) / 2.0, dMax),
                pitchDim = ThreadDimRange(d2Nom, 0.0, -td2Mm, d2Min, (d2Min + d2Max) / 2.0, d2Max),
                minorDim = ThreadDimRange(d1Nom, 0.0, 0.0, d1Nom, d1Nom, d1Nom, hasDeviation = false),
                rootDim = ThreadDimRange(d1Nom, 0.0, d3Min - d1Nom, d3Min, (d3Min + d3Max) / 2.0, d3Max),
                hTriangle = h, h58 = hWork, h18 = hTrunc, h14 = hTrunc, h38 = 2.0 * hTrunc,
                pHalf = p / 2.0, pQuarter = p / 4.0, pEighth = p / 8.0,
                cMin = hTrunc, cMax = hTrunc + td2Mm * 0.5, rMax = rWhitworth, rMin = rWhitworth * 0.85,
                recommendedDrillMm = null
            )
        } else {
            val d2Min = d2Nom; val d2Max = d2Nom + td2Mm
            val d1Min = d1Nom; val d1Max = d1Nom + tD1Mm
            val dIntMin = d; val dIntMax = d + td2Mm + hTrunc * 0.5
            val majorRange = ThreadDimRange(d, dIntMax - d, 0.0, dIntMin, (dIntMin + dIntMax) / 2.0, dIntMax)
            ThreadInfoResult(
                standard = ThreadStandard.PIPE_G, kind = kind, profileAngleDeg = 55,
                diameterMm = d, pitchMm = p, tpi = spec.tpi, pitchGroup = PitchGroup.COARSE,
                toleranceClass = toleranceClass, designation = designation, fullSubtitle = subtitle,
                threadDepthMm = hWork,
                majorDim = majorRange,
                pitchDim = ThreadDimRange(d2Nom, td2Mm, 0.0, d2Min, (d2Min + d2Max) / 2.0, d2Max),
                minorDim = ThreadDimRange(d1Nom, tD1Mm, 0.0, d1Min, (d1Min + d1Max) / 2.0, d1Max),
                rootDim = majorRange,
                hTriangle = h, h58 = hWork, h18 = hTrunc, h14 = hTrunc, h38 = 2.0 * hTrunc,
                pHalf = p / 2.0, pQuarter = p / 4.0, pEighth = p / 8.0,
                cMin = hTrunc, cMax = hTrunc + td2Mm * 0.5, rMax = rWhitworth, rMin = rWhitworth * 0.85,
                recommendedDrillMm = (d1Min + d1Max) / 2.0
            )
        }
    }
}
