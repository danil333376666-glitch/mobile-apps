package com.cnc.calculator.logic

import com.cnc.calculator.model.ToolId
import com.cnc.calculator.model.UnitDef
import java.math.BigInteger
import kotlin.math.*

object ToolsMathEngine {

    /**
     * Returns unit definitions for ALL 20 unit & currency converters in the 2nd tab.
     * Returns null if the tool uses a specialized calculator UI instead of a 2-unit converter.
     */
    fun extendedUnitsFor(toolId: ToolId): List<UnitDef>? = when (toolId) {
        ToolId.UNIT_ACCELERATION -> listOf(
            UnitDef("m_s2", "Метры/с²", "м/с²", 1.0),
            UnitDef("g", "Ускорение своб. падения", "g", 9.80665),
            UnitDef("ft_s2", "Футы/с²", "ft/s²", 0.3048),
            UnitDef("cm_s2", "Гал (см/с²)", "см/с²", 0.01),
            UnitDef("km_hs", "км/ч в секунду", "км/(ч·с)", 1.0 / 3.6)
        )
        ToolId.UNIT_ANGLE -> listOf(
            UnitDef("deg", "Градусы", "°", 1.0),
            UnitDef("rad", "Радианы", "рад", 180.0 / PI),
            UnitDef("grad", "Грады", "grad", 0.9),
            UnitDef("arcmin", "Угловые минуты", "′", 1.0 / 60.0),
            UnitDef("arcsec", "Угловые секунды", "″", 1.0 / 3600.0),
            UnitDef("rev", "Обороты", "об", 360.0)
        )
        ToolId.UNIT_AREA -> listOf(
            UnitDef("sqm", "Квадратные метры", "м²", 1.0),
            UnitDef("sqcm", "Квадратные сантиметры", "см²", 0.0001),
            UnitDef("sqmm", "Квадратные миллиметры", "мм²", 0.000001),
            UnitDef("ha", "Гектары", "га", 10_000.0),
            UnitDef("are", "Сотки (ары)", "ар", 100.0),
            UnitDef("sqkm", "Квадратные километры", "км²", 1_000_000.0),
            UnitDef("acre", "Акры", "ac", 4046.8564224),
            UnitDef("sqin", "Квадратные дюймы", "in²", 0.00064516),
            UnitDef("sqft", "Квадратные футы", "ft²", 0.09290304)
        )
        ToolId.UNIT_COOKING -> listOf(
            UnitDef("ml", "Миллилитры", "мл", 1.0),
            UnitDef("tsp", "Чайная ложка", "ч.л.", 5.0),
            UnitDef("tbsp", "Столовая ложка", "ст.л.", 15.0),
            UnitDef("cup_ru", "Стакан (250 мл)", "стак.", 250.0),
            UnitDef("cup_us", "Чашка (США)", "cup", 236.5882365),
            UnitDef("fl_oz", "Жидкая унция", "fl oz", 29.5735296),
            UnitDef("l", "Литры", "л", 1000.0)
        )
        ToolId.UNIT_STORAGE -> listOf(
            UnitDef("gb", "Гибибайты", "GiB", 1073741824.0),
            UnitDef("mb", "Мебибайты", "MiB", 1048576.0),
            UnitDef("kb", "Кибибайты", "KiB", 1024.0),
            UnitDef("b", "Байты", "Б", 1.0),
            UnitDef("tb", "Тебибайты", "TiB", 1099511627776.0),
            UnitDef("bit", "Биты", "бит", 0.125),
            UnitDef("tb_si", "Терабайты", "ТБ", 1000000000000.0),
            UnitDef("gb_si", "Гигабайты", "ГБ", 1000000000.0),
            UnitDef("mb_si", "Мегабайты", "МБ", 1000000.0),
            UnitDef("kb_si", "Килобайты", "КБ", 1000.0),
        )
        ToolId.UNIT_DATA_TRANSFER -> listOf(
            UnitDef("mbps", "Мегабит/с", "Мбит/с", 1_000_000.0),
            UnitDef("mbs", "Мегабайт/с", "МБ/с", 8_000_000.0),
            UnitDef("kbps", "Килобит/с", "Кбит/с", 1_000.0),
            UnitDef("kbs", "Килобайт/с", "КБ/с", 8_000.0),
            UnitDef("gbps", "Гигабит/с", "Гбит/с", 1_000_000_000.0),
            UnitDef("gbs", "Гигабайт/с", "ГБ/с", 8_000_000_000.0)
        )
        ToolId.UNIT_ENERGY -> listOf(
            UnitDef("j", "Джоули", "Дж", 1.0),
            UnitDef("kj", "Килоджоули", "кДж", 1000.0),
            UnitDef("cal", "Калории", "кал", 4.184),
            UnitDef("kcal", "Килокалории", "ккал", 4184.0),
            UnitDef("wh", "Ватт-часы", "Вт·ч", 3600.0),
            UnitDef("kwh", "Киловатт-часы", "кВт·ч", 3_600_000.0),
            UnitDef("btu", "BTU", "BTU", 1055.05585)
        )
        ToolId.UNIT_FORCE -> listOf(
            UnitDef("n", "Ньютоны", "Н", 1.0),
            UnitDef("kn", "Килоньютоны", "кН", 1000.0),
            UnitDef("kgf", "Килограмм-сила", "кгс", 9.80665),
            UnitDef("lbf", "Фунт-сила", "lbf", 4.4482216),
            UnitDef("dyn", "Дины", "дин", 0.00001)
        )
        ToolId.UNIT_FUEL -> listOf(
            UnitDef("l_100km", "Литров на 100 км", "л/100км", 1.0),
            UnitDef("km_l", "Километров на литр", "км/л", 1.0),
            UnitDef("mpg_us", "Миль на галлон (США)", "MPG (US)", 1.0),
            UnitDef("mpg_uk", "Миль на галлон (UK)", "MPG (UK)", 1.0)
        )
        ToolId.UNIT_LENGTH -> listOf(
            UnitDef("mm", "Миллиметры", "мм", 0.001),
            UnitDef("in", "Дюймы", "in", 0.0254),
            UnitDef("cm", "Сантиметры", "см", 0.01),
            UnitDef("m", "Метры", "м", 1.0),
            UnitDef("km", "Километры", "км", 1000.0),
            UnitDef("um", "Микрометры", "мкм", 0.000001),
            UnitDef("ft", "Футы", "ft", 0.3048),
            UnitDef("yd", "Ярды", "yd", 0.9144),
            UnitDef("mi", "Мили", "mi", 1609.344)
        )
        ToolId.UNIT_POWER -> listOf(
            UnitDef("kw", "Киловатты", "кВт", 1000.0),
            UnitDef("hp_m", "Лошадиные силы (метрич.)", "л.с.", 735.49875),
            UnitDef("w", "Ватты", "Вт", 1.0),
            UnitDef("hp_i", "Лошадиные силы (мех.)", "hp", 745.699872),
            UnitDef("mw", "Мегаватты", "МВт", 1_000_000.0)
        )
        ToolId.UNIT_PRESSURE -> listOf(
            UnitDef("bar", "Бар", "бар", 100_000.0),
            UnitDef("mpa", "Мегапаскали", "МПа", 1_000_000.0),
            UnitDef("kpa", "Килопаскали", "кПа", 1000.0),
            UnitDef("pa", "Паскали", "Па", 1.0),
            UnitDef("atm", "Атмосферы (физ.)", "атм", 101_325.0),
            UnitDef("psi", "Фунты на кв. дюйм", "PSI", 6894.75729),
            UnitDef("mmhg", "мм рт. ст.", "мм рт.ст.", 133.322368)
        )
        ToolId.UNIT_SPEED -> listOf(
            UnitDef("km_h", "Километры в час", "км/ч", 1.0 / 3.6),
            UnitDef("m_s", "Метры в секунду", "м/с", 1.0),
            UnitDef("m_min", "Метры в минуту", "м/мин", 1.0 / 60.0),
            UnitDef("mph", "Мили в час", "mph", 0.44704),
            UnitDef("ft_min", "Футы в минуту", "ft/min", 0.3048 / 60.0),
            UnitDef("kn", "Узлы", "узл", 0.5144444444)
        )
        ToolId.UNIT_TEMPERATURE -> listOf(
            UnitDef("c", "Цельсий", "°C", 1.0),
            UnitDef("f", "Фаренгейт", "°F", 1.0),
            UnitDef("k", "Кельвин", "K", 1.0)
        )
        ToolId.UNIT_TIME -> listOf(
            UnitDef("min", "Минуты", "мин", 60.0),
            UnitDef("s", "Секунды", "с", 1.0),
            UnitDef("h", "Часы", "ч", 3600.0),
            UnitDef("d", "Сутки", "сут", 86400.0),
            UnitDef("wk", "Недели", "нед", 604800.0),
            UnitDef("ms", "Миллисекунды", "мс", 0.001)
        )
        ToolId.UNIT_TORQUE -> listOf(
            UnitDef("nm", "Ньютон-метры", "Н·м", 1.0),
            UnitDef("kgfm", "Килограмм-сила·метр", "кгс·м", 9.80665),
            UnitDef("lbft", "Фунт-сила·фут", "lbf·ft", 1.35581795),
            UnitDef("lbin", "Фунт-сила·дюйм", "lbf·in", 0.11298483),
            UnitDef("ncm", "Ньютон-сантиметры", "Н·см", 0.01)
        )
        ToolId.UNIT_VOLUME -> listOf(
            UnitDef("l", "Литры", "л", 1.0),
            UnitDef("ml", "Миллилитры", "мл", 0.001),
            UnitDef("m3", "Кубические метры", "м³", 1000.0),
            UnitDef("cm3", "Кубические сантиметры", "см³", 0.001),
            UnitDef("in3", "Кубические дюймы", "in³", 0.016387064),
            UnitDef("gal", "Галлоны (США)", "gal", 3.785411784),
            UnitDef("pt", "Пинты (США)", "pt", 0.473176473)
        )
        ToolId.UNIT_FLOW -> listOf(
            UnitDef("l_min", "Литров в минуту", "л/мин", 1.0 / 60.0),
            UnitDef("l_s", "Литров в секунду", "л/с", 1.0),
            UnitDef("m3_h", "Куб. метров в час", "м³/ч", 1000.0 / 3600.0),
            UnitDef("m3_s", "Куб. метров в секунду", "м³/с", 1000.0),
            UnitDef("gpm", "Галлонов/мин (США)", "GPM", 3.785411784 / 60.0)
        )
        ToolId.UNIT_WEIGHT -> listOf(
            UnitDef("kg", "Килограммы", "кг", 1.0),
            UnitDef("g", "Граммы", "г", 0.001),
            UnitDef("mg", "Миллиграммы", "мг", 0.000001),
            UnitDef("t", "Тонны", "т", 1000.0),
            UnitDef("lb", "Фунты", "lb", 0.45359237),
            UnitDef("oz", "Унции", "oz", 0.028349523125)
        )
        ToolId.FIN_CURRENCY -> listOf(
            UnitDef("rub", "Российский рубль", "₽", Double.NaN),
            UnitDef("usd", "Доллар США", "$", Double.NaN),
            UnitDef("eur", "Евро", "€", Double.NaN),
            UnitDef("cny", "Китайский юань", "¥", Double.NaN),
            UnitDef("gbp", "Фунт стерлингов", "£", Double.NaN),
            UnitDef("kzt", "Казахстанский тенге", "₸", Double.NaN),
            UnitDef("byn", "Белорусский рубль", "Br", Double.NaN),
            UnitDef("try", "Турецкая лира", "₺", Double.NaN),
            UnitDef("aed", "Дирхам ОАЭ", "AED", Double.NaN)
        )
        else -> null
    }

    fun convertExtended(toolId: ToolId, value: Double, from: UnitDef, to: UnitDef): Double {
        if (toolId == ToolId.UNIT_FUEL && value <= 0.0) return Double.NaN
        if (from.id == to.id) return value
        if (toolId == ToolId.UNIT_TEMPERATURE) {
            val celsius = when (from.id) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                "k" -> value - 273.15
                else -> value
            }
            return when (to.id) {
                "c" -> celsius
                "f" -> celsius * 9.0 / 5.0 + 32.0
                "k" -> celsius + 273.15
                else -> celsius
            }
        }
        if (toolId == ToolId.UNIT_FUEL) {
            val lPer100 = when (from.id) {
                "l_100km" -> value
                "km_l" -> 100.0 / value
                "mpg_us" -> 235.214583 / value
                "mpg_uk" -> 282.480936 / value
                else -> value
            }
            return when (to.id) {
                "l_100km" -> lPer100
                "km_l" -> 100.0 / lPer100
                "mpg_us" -> 235.214583 / lPer100
                "mpg_uk" -> 282.480936 / lPer100
                else -> lPer100
            }
        }
        return (value * from.toBaseFactor) / to.toBaseFactor
    }

    fun gcd(a: Long, b: Long): BigInteger = a.toBigInteger().gcd(b.toBigInteger())

    fun lcm(a: Long, b: Long): BigInteger {
        if (a == 0L || b == 0L) return BigInteger.ZERO
        return (a.toBigInteger() / gcd(a, b) * b.toBigInteger()).abs()
    }

    // These Miller–Rabin witnesses are deterministic throughout the unsigned 64-bit range.
    private val witnesses = longArrayOf(2, 325, 9375, 28178, 450775, 9780504, 1795265022)

    private fun isPrime(n: BigInteger): Boolean {
        if (n < 2.toBigInteger()) return false
        if (!n.testBit(0)) return n == 2.toBigInteger()
        val minusOne = n - BigInteger.ONE
        val shifts = minusOne.lowestSetBit
        val odd = minusOne.shiftRight(shifts)
        return witnesses.all { witness ->
            val base = witness.toBigInteger().mod(n)
            if (base.signum() == 0) return@all true
            var residue = base.modPow(odd, n)
            if (residue == BigInteger.ONE || residue == minusOne) return@all true
            repeat(shifts - 1) {
                residue = (residue * residue).mod(n)
                if (residue == minusOne) return@all true
            }
            false
        }
    }

    // Pollard's rho avoids testing every integer up to sqrt(n) for large semiprimes.
    private fun findFactor(n: BigInteger, checkActive: () -> Unit): BigInteger {
        if (!n.testBit(0)) return 2.toBigInteger()
        var c = BigInteger.ONE
        while (true) {
            fun step(x: BigInteger) = (x * x + c).mod(n)
            var slow = 2.toBigInteger()
            var fast = slow
            var divisor = BigInteger.ONE
            while (divisor == BigInteger.ONE) {
                checkActive()
                slow = step(slow)
                fast = step(step(fast))
                divisor = (slow - fast).gcd(n)
            }
            if (divisor != n) return divisor
            c += BigInteger.ONE
        }
    }

    fun primeFactors(n: Long, checkActive: () -> Unit = {}): List<Long> {
        if (n < 2) return emptyList()
        val result = mutableListOf<Long>()
        fun collect(value: BigInteger) {
            checkActive()
            if (isPrime(value)) {
                result.add(value.toLong())
            } else {
                val factor = findFactor(value, checkActive)
                collect(factor)
                collect(value / factor)
            }
        }
        collect(n.toBigInteger())
        return result.sorted()
    }

    fun factorialBig(n: Int): BigInteger {
        if (n < 0) return BigInteger.ZERO
        var acc = BigInteger.ONE
        for (i in 2..n) {
            acc = acc.multiply(BigInteger.valueOf(i.toLong()))
        }
        return acc
    }

    fun toRoman(num: Int): String {
        if (num !in 1..3999) return "Введите от 1 до 3999"
        val vals = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
        val syms = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
        var n = num
        val sb = StringBuilder()
        for (i in vals.indices) {
            while (n >= vals[i]) {
                sb.append(syms[i])
                n -= vals[i]
            }
        }
        return sb.toString()
    }

    fun fromRoman(raw: String): Int? {
        val s = raw.trim().uppercase()
        if (s.isEmpty()) return null
        val map = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
        var total = 0
        var prev = 0
        for (i in s.lastIndex downTo 0) {
            val v = map[s[i]] ?: return null
            if (v < prev) total -= v else total += v
            prev = v
        }
        return if (total in 1..3999 && toRoman(total) == s) total else null
    }
}
