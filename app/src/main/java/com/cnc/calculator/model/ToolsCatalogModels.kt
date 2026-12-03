package com.cnc.calculator.model

import androidx.annotation.DrawableRes
import com.cnc.calculator.R

enum class ToolSection(val title: String) {
    ALGEBRA("Алгебра"),
    GEOMETRY("Геометрия"),
    UNIT_CONVERTERS("Конвертеры единиц"),
    FINANCE("Финансы"),
    HEALTH("Здоровье"),
    DATE_TIME("Дата и время"),
    OTHER("Другое")
}

enum class ToolId {
    // Алгебра (9)
    ALG_PERCENT,
    ALG_AVERAGE,
    ALG_PROPORTION,
    ALG_RATIO,
    ALG_EQUATIONS,
    ALG_GCD_LCM,
    ALG_COMBINATIONS,
    ALG_PRIME,
    ALG_RANDOM,
    // Геометрия (2)
    GEO_SHAPES,
    GEO_BODIES,
    // Конвертеры единиц (22)
    UNIT_ACCELERATION,
    UNIT_ANGLE,
    UNIT_AREA,
    UNIT_COOKING,
    UNIT_STORAGE,
    UNIT_DATA_TRANSFER,
    UNIT_ENERGY,
    UNIT_FORCE,
    UNIT_FUEL,
    UNIT_LENGTH,
    UNIT_NUMBASE,
    UNIT_POWER,
    UNIT_PRESSURE,
    UNIT_RING,
    UNIT_ROMAN,
    UNIT_SHOE,
    UNIT_SPEED,
    UNIT_TEMPERATURE,
    UNIT_TIME,
    UNIT_TORQUE,
    UNIT_VOLUME,
    UNIT_FLOW,
    UNIT_WEIGHT,
    // Финансы (6)
    FIN_CURRENCY,
    FIN_UNIT_PRICE,
    FIN_TAX,
    FIN_TIP,
    FIN_LOAN,
    FIN_INTEREST,
    // Здоровье (3)
    HEALTH_BMI,
    HEALTH_CALORIES,
    HEALTH_BODYFAT,
    // Дата и время (3)
    DT_AGE,
    DT_ADD_SUB,
    DT_INTERVAL,
    // Другое (2)
    OTHER_FUEL_COST,
    OTHER_OHM
}

data class CatalogTool(
    val id: ToolId,
    val title: String,
    val section: ToolSection,
    @DrawableRes val iconRes: Int,
    val linkedPrimaryCategory: ConverterCategory? = null
)

object ToolsCatalogRegistry {
    val allTools: List<CatalogTool> = listOf(
        // --- Алгебра ---
        CatalogTool(ToolId.ALG_PERCENT, "Процент", ToolSection.ALGEBRA, R.drawable.ic_tool_alg_percent),
        CatalogTool(ToolId.ALG_AVERAGE, "Среднее", ToolSection.ALGEBRA, R.drawable.ic_tool_alg_average),
        CatalogTool(ToolId.ALG_PROPORTION, "Пропорция", ToolSection.ALGEBRA, R.drawable.ic_tool_alg_proportion),
        CatalogTool(ToolId.ALG_RATIO, "Соотношение", ToolSection.ALGEBRA, R.drawable.ic_tool_alg_ratio),
        CatalogTool(ToolId.ALG_EQUATIONS, "Уравнения", ToolSection.ALGEBRA, R.drawable.ic_tool_alg_equations),
        CatalogTool(ToolId.ALG_COMBINATIONS, "Комбинации", ToolSection.ALGEBRA, R.drawable.ic_tool_alg_combinations),
        CatalogTool(ToolId.ALG_PRIME, "Проверка простых чисел", ToolSection.ALGEBRA, R.drawable.ic_tool_alg_prime),
        CatalogTool(ToolId.ALG_RANDOM, "Генератор чисел", ToolSection.ALGEBRA, R.drawable.ic_tool_alg_random),
        CatalogTool(ToolId.ALG_GCD_LCM, "НОД & НОК", ToolSection.ALGEBRA, R.drawable.ic_tool_alg_gcd_lcm),

        // --- Геометрия ---
        CatalogTool(ToolId.GEO_SHAPES, "Формы", ToolSection.GEOMETRY, R.drawable.ic_tool_geo_shapes),
        CatalogTool(ToolId.GEO_BODIES, "Тела", ToolSection.GEOMETRY, R.drawable.ic_tool_geo_bodies),

        // --- Конвертеры единиц ---
        CatalogTool(ToolId.UNIT_ACCELERATION, "Ускорение", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_acceleration),
        CatalogTool(ToolId.UNIT_ANGLE, "Угол", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_angle),
        CatalogTool(ToolId.UNIT_AREA, "Площадь", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_area, ConverterCategory.AREA),
        CatalogTool(ToolId.UNIT_COOKING, "Кулинария", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_cooking),
        CatalogTool(ToolId.UNIT_STORAGE, "Хранение данных", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_storage, ConverterCategory.DATA),
        CatalogTool(ToolId.UNIT_DATA_TRANSFER, "Передача данных", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_data_transfer),
        CatalogTool(ToolId.UNIT_ENERGY, "Энергия", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_energy),
        CatalogTool(ToolId.UNIT_FORCE, "Сила", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_force),
        CatalogTool(ToolId.UNIT_FUEL, "Топливо", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_fuel),
        CatalogTool(ToolId.UNIT_LENGTH, "Длина", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_length, ConverterCategory.LENGTH),
        CatalogTool(ToolId.UNIT_NUMBASE, "Числовая база", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_numbase),
        CatalogTool(ToolId.UNIT_POWER, "Мощность", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_power),
        CatalogTool(ToolId.UNIT_PRESSURE, "Давление", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_pressure),
        CatalogTool(ToolId.UNIT_RING, "Размер кольца", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_ring),
        CatalogTool(ToolId.UNIT_ROMAN, "Римские цифры", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_roman),
        CatalogTool(ToolId.UNIT_SHOE, "Размер обуви", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_shoe),
        CatalogTool(ToolId.UNIT_SPEED, "Скорость", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_speed, ConverterCategory.SPEED),
        CatalogTool(ToolId.UNIT_TEMPERATURE, "Температура", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_temperature, ConverterCategory.TEMPERATURE),
        CatalogTool(ToolId.UNIT_TIME, "Время", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_time, ConverterCategory.TIME),
        CatalogTool(ToolId.UNIT_TORQUE, "Крутящий момент", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_torque),
        CatalogTool(ToolId.UNIT_VOLUME, "Объём", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_volume, ConverterCategory.VOLUME),
        CatalogTool(ToolId.UNIT_FLOW, "Объемный расход", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_flow),
        CatalogTool(ToolId.UNIT_WEIGHT, "Вес", ToolSection.UNIT_CONVERTERS, R.drawable.ic_tool_unit_weight, ConverterCategory.MASS),

        // --- Финансы ---
        CatalogTool(ToolId.FIN_CURRENCY, "Конвертер валют", ToolSection.FINANCE, R.drawable.ic_tool_fin_currency),
        CatalogTool(ToolId.FIN_UNIT_PRICE, "Цена за единицу", ToolSection.FINANCE, R.drawable.ic_tool_fin_unit_price),
        CatalogTool(ToolId.FIN_TAX, "Налог с продаж", ToolSection.FINANCE, R.drawable.ic_tool_fin_tax),
        CatalogTool(ToolId.FIN_TIP, "Чаевые", ToolSection.FINANCE, R.drawable.ic_tool_fin_tip, ConverterCategory.TIPS),
        CatalogTool(ToolId.FIN_LOAN, "Кредит", ToolSection.FINANCE, R.drawable.ic_tool_fin_loan),
        CatalogTool(ToolId.FIN_INTEREST, "Процент", ToolSection.FINANCE, R.drawable.ic_tool_fin_interest),

        // --- Здоровье ---
        CatalogTool(ToolId.HEALTH_BMI, "Индекс массы тела", ToolSection.HEALTH, R.drawable.ic_tool_health_bmi),
        CatalogTool(ToolId.HEALTH_CALORIES, "Сжигание калорий", ToolSection.HEALTH, R.drawable.ic_tool_health_calories),
        CatalogTool(ToolId.HEALTH_BODYFAT, "Телесный жир", ToolSection.HEALTH, R.drawable.ic_tool_health_bodyfat),

        // --- Дата и время ---
        CatalogTool(ToolId.DT_AGE, "Калькулятор возраста", ToolSection.DATE_TIME, R.drawable.ic_tool_dt_age),
        CatalogTool(ToolId.DT_ADD_SUB, "Сложить и вычесть", ToolSection.DATE_TIME, R.drawable.ic_tool_dt_add_sub),
        CatalogTool(ToolId.DT_INTERVAL, "Интервал времени", ToolSection.DATE_TIME, R.drawable.ic_tool_dt_interval),

        // --- Другое ---
        CatalogTool(ToolId.OTHER_FUEL_COST, "Расход топлива", ToolSection.OTHER, R.drawable.ic_tool_other_fuel_cost),
        CatalogTool(ToolId.OTHER_OHM, "Закон Ома", ToolSection.OTHER, R.drawable.ic_tool_other_ohm)
    )

    fun toolForPrimaryCategory(category: ConverterCategory): CatalogTool? {
        return allTools.firstOrNull { it.linkedPrimaryCategory == category }
    }
}
