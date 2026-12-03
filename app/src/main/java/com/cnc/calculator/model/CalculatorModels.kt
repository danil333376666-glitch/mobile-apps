package com.cnc.calculator.model

enum class AppScreen {
    CALCULATOR,
    CONVERTER
}

data class HistoryItem(
    val id: Long,
    val expression: String,
    val result: String,
    val timestamp: Long = id
)

enum class KeySoundType {
    DIGIT,
    CLEAR,
    EQUAL
}

enum class ButtonGlowStyle {
    GREEN,
    RED,
    PRIMARY_GREEN,
    ORANGE
}

enum class ConverterCategory(val title: String) {
    AREA("Площадь"),
    LENGTH("Длина"),
    TEMPERATURE("Температура"),
    VOLUME("Объём"),
    MASS("Масса"),
    DATA("Данные"),
    SPEED("Скорость"),
    TIME("Время"),
    TIPS("Чаевые")
}

data class UnitDef(
    val id: String,
    val name: String,
    val symbol: String,
    val toBaseFactor: Double = 1.0
)

enum class TipField {
    BILL,
    PERCENT,
    PEOPLE
}
