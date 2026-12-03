package com.cnc.calculator.logic

import com.cnc.calculator.model.ConverterCategory
import com.cnc.calculator.model.UnitDef

object ConverterLogic {

    private val unitTable = ConverterCategory.entries.associateWith(::definitionsFor)

    fun unitsFor(category: ConverterCategory): List<UnitDef> = unitTable.getValue(category)

    private fun definitionsFor(category: ConverterCategory): List<UnitDef> = when (category) {
        ConverterCategory.AREA -> listOf(
            UnitDef("acre", "Акры", "ac", 4046.8564224),
            UnitDef("sqm", "Квадратные метры", "m²", 1.0),
            UnitDef("sqmm", "Квадратные миллиметры", "mm²", 0.000001),
            UnitDef("sqcm", "Квадратные сантиметры", "cm²", 0.0001),
            UnitDef("sqkm", "Квадратные километры", "km²", 1_000_000.0),
            UnitDef("ha", "Гектары", "ha", 10_000.0),
            UnitDef("sqin", "Квадратные дюймы", "in²", 0.00064516),
            UnitDef("sqft", "Квадратные футы", "ft²", 0.09290304)
        )
        ConverterCategory.LENGTH -> listOf(
            UnitDef("mm", "Миллиметры", "mm", 0.001),
            UnitDef("in", "Дюймы", "in", 0.0254),
            UnitDef("cm", "Сантиметры", "cm", 0.01),
            UnitDef("m", "Метры", "m", 1.0),
            UnitDef("km", "Километры", "km", 1000.0),
            UnitDef("um", "Микрометры", "µm", 0.000001),
            UnitDef("ft", "Футы", "ft", 0.3048),
            UnitDef("yd", "Ярды", "yd", 0.9144),
            UnitDef("mi", "Мили", "mi", 1609.344)
        )
        ConverterCategory.TEMPERATURE -> listOf(
            UnitDef("c", "Цельсий", "°C"),
            UnitDef("f", "Фаренгейт", "°F"),
            UnitDef("k", "Кельвин", "K")
        )
        ConverterCategory.VOLUME -> listOf(
            UnitDef("l", "Литры", "L", 1.0),
            UnitDef("ml", "Миллилитры", "mL", 0.001),
            UnitDef("m3", "Кубические метры", "m³", 1000.0),
            UnitDef("cm3", "Кубические сантиметры", "cm³", 0.001),
            UnitDef("in3", "Кубические дюймы", "in³", 0.016387064),
            UnitDef("gal", "Галлоны (США)", "gal", 3.785411784),
            UnitDef("pt", "Пинты (США)", "pt", 0.473176473)
        )
        ConverterCategory.MASS -> listOf(
            UnitDef("kg", "Килограммы", "kg", 1.0),
            UnitDef("g", "Граммы", "g", 0.001),
            UnitDef("mg", "Миллиграммы", "mg", 0.000001),
            UnitDef("t", "Тонны", "t", 1000.0),
            UnitDef("lb", "Фунты", "lb", 0.45359237),
            UnitDef("oz", "Унции", "oz", 0.028349523125)
        )
        ConverterCategory.DATA -> listOf(
            UnitDef("mb", "Мебибайты", "MiB", 1048576.0),
            UnitDef("gb", "Гибибайты", "GiB", 1073741824.0),
            UnitDef("kb", "Кибибайты", "KiB", 1024.0),
            UnitDef("b", "Байты", "B", 1.0),
            UnitDef("tb", "Тебибайты", "TiB", 1099511627776.0),
            UnitDef("bit", "Биты", "bit", 0.125),
            UnitDef("tb_si", "Терабайты", "ТБ", 1000000000000.0),
            UnitDef("gb_si", "Гигабайты", "ГБ", 1000000000.0),
            UnitDef("mb_si", "Мегабайты", "МБ", 1000000.0),
            UnitDef("kb_si", "Килобайты", "КБ", 1000.0),
        )
        ConverterCategory.SPEED -> listOf(
            UnitDef("m_min", "Метры в минуту", "m/min", 1.0 / 60.0),
            UnitDef("m_s", "Метры в секунду", "m/s", 1.0),
            UnitDef("km_h", "Километры в час", "km/h", 1.0 / 3.6),
            UnitDef("ft_min", "Футы в минуту", "ft/min", 0.3048 / 60.0),
            UnitDef("mph", "Мили в час", "mph", 0.44704),
            UnitDef("kn", "Узлы", "kn", 0.5144444444)
        )
        ConverterCategory.TIME -> listOf(
            UnitDef("s", "Секунды", "с", 1.0),
            UnitDef("min", "Минуты", "мин", 60.0),
            UnitDef("h", "Часы", "ч", 3600.0),
            UnitDef("d", "Сутки", "сут", 86400.0),
            UnitDef("wk", "Недели", "нед", 604800.0),
            UnitDef("ms", "Миллисекунды", "мс", 0.001)
        )
        ConverterCategory.TIPS -> emptyList()
    }

    fun convert(
        category: ConverterCategory,
        value: Double,
        from: UnitDef,
        to: UnitDef
    ): Double {
        if (from.id == to.id) return value
        if (category == ConverterCategory.TEMPERATURE) {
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
        val baseValue = value * from.toBaseFactor
        return baseValue / to.toBaseFactor
    }

    fun parseUserInput(text: String): Double? {
        val cleaned = text.replace(" ", "").replace("\u00A0", "").replace("−", "-").replace(",", ".")
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == ".") return 0.0
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}
