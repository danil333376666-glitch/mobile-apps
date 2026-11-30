package ru.cnchelper.calculator;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

record CatalogEntry(String id, String title, String group, int icon, Units.Category units, CatalogTool tool) {
    static final String ALGEBRA = "Алгебра", GEOMETRY = "Геометрия", UNITS = "Конвертеры единиц",
            MONEY = "Финансы", HEALTH = "Здоровье", DATE = "Дата и время", OTHER = "Другое";
    static final List<CatalogEntry> ALL = build();

    private CatalogEntry(Units.Category units, String title, String group, int icon) {
        this(units.name(), title, group, icon, units, null);
    }

    private CatalogEntry(CatalogTool tool, String title, String group, int icon) {
        this(tool.name(), title, group, icon, null, tool);
    }

    private static List<CatalogEntry> build() {
        List<CatalogEntry> entries = new ArrayList<>();
        java.util.Collections.addAll(entries,
                new CatalogEntry(CatalogTool.PERCENT, "Процент", ALGEBRA, R.drawable.icon_01_percent),
                new CatalogEntry(CatalogTool.MEAN, "Среднее", ALGEBRA, R.drawable.icon_02_average),
                new CatalogEntry(CatalogTool.PROPORTION, "Пропорция", ALGEBRA, R.drawable.icon_03_proportion),
                new CatalogEntry(CatalogTool.RATIO, "Соотношение", ALGEBRA, R.drawable.icon_04_ratio),
                new CatalogEntry(CatalogTool.EQUATION, "Уравнения", ALGEBRA, R.drawable.icon_05_equations),
                new CatalogEntry(CatalogTool.GCD, "НОД и НОК", ALGEBRA, R.drawable.icon_06_gcd_lcm),
                new CatalogEntry(CatalogTool.COMBINATIONS, "Комбинации", ALGEBRA, R.drawable.icon_07_combinations),
                new CatalogEntry(CatalogTool.PRIME, "Проверка простых чисел", ALGEBRA, R.drawable.icon_08_prime_check),
                new CatalogEntry(CatalogTool.RANDOM, "Генератор чисел", ALGEBRA, R.drawable.icon_09_random_numbers),
                new CatalogEntry(CatalogTool.SHAPES, "Формы", GEOMETRY, R.drawable.icon_10_shapes),
                new CatalogEntry(CatalogTool.SOLIDS, "Тела", GEOMETRY, R.drawable.icon_11_solids),
                new CatalogEntry(Units.Category.ACCELERATION, "Ускорение", UNITS, R.drawable.icon_12_acceleration),
                new CatalogEntry(Units.Category.ANGLE, "Угол", UNITS, R.drawable.icon_13_angle),
                new CatalogEntry(Units.Category.SURFACE_AREA, "Площадь", UNITS, R.drawable.icon_14_area),
                new CatalogEntry(Units.Category.KITCHEN, "Кулинария", UNITS, R.drawable.icon_15_cooking),
                new CatalogEntry(Units.Category.DATA_EXT, "Хранение данных", UNITS, R.drawable.icon_16_data_storage),
                new CatalogEntry(Units.Category.DATA_RATE, "Передача данных", UNITS, R.drawable.icon_17_data_transfer),
                new CatalogEntry(Units.Category.ENERGY, "Энергия", UNITS, R.drawable.icon_18_energy),
                new CatalogEntry(Units.Category.FORCE, "Сила", UNITS, R.drawable.icon_19_force),
                new CatalogEntry(Units.Category.FUEL, "Топливо", UNITS, R.drawable.icon_20_fuel),
                new CatalogEntry(Units.Category.LINEAR, "Длина", UNITS, R.drawable.icon_21_length),
                new CatalogEntry(CatalogTool.BASE, "Числовая база", UNITS, R.drawable.icon_22_number_base),
                new CatalogEntry(Units.Category.POWER, "Мощность", UNITS, R.drawable.icon_23_power),
                new CatalogEntry(Units.Category.PRESSURE, "Давление", UNITS, R.drawable.icon_24_pressure),
                new CatalogEntry(CatalogTool.RING, "Размер кольца", UNITS, R.drawable.icon_25_ring_size),
                new CatalogEntry(CatalogTool.ROMAN, "Римские цифры", UNITS, R.drawable.icon_26_roman_numerals),
                new CatalogEntry(CatalogTool.SHOE, "Размер обуви", UNITS, R.drawable.icon_27_shoe_size),
                new CatalogEntry(Units.Category.SPEED_EXT, "Скорость", UNITS, R.drawable.icon_28_speed),
                new CatalogEntry(Units.Category.TEMPERATURE_EXT, "Температура", UNITS, R.drawable.icon_29_temperature),
                new CatalogEntry(Units.Category.TIME_EXT, "Время", UNITS, R.drawable.icon_30_time),
                new CatalogEntry(Units.Category.TORQUE, "Крутящий момент", UNITS, R.drawable.icon_31_torque),
                new CatalogEntry(Units.Category.CAPACITY, "Объём", UNITS, R.drawable.icon_32_volume),
                new CatalogEntry(Units.Category.FLOW, "Объёмный расход", UNITS, R.drawable.icon_33_volume_flow),
                new CatalogEntry(Units.Category.MASS_EXT, "Вес", UNITS, R.drawable.icon_34_weight),
                new CatalogEntry(CatalogTool.CURRENCY, "Конвертер валют", MONEY, R.drawable.icon_35_currency_converter),
                new CatalogEntry(CatalogTool.UNIT_PRICE, "Цена за единицу", MONEY, R.drawable.icon_36_unit_price),
                new CatalogEntry(CatalogTool.TAX, "Налог с продаж", MONEY, R.drawable.icon_37_sales_tax),
                new CatalogEntry(Units.Category.TIPS, "Чаевые", MONEY, R.drawable.icon_38_tip),
                new CatalogEntry(CatalogTool.LOAN, "Кредит", MONEY, R.drawable.icon_39_loan),
                new CatalogEntry(CatalogTool.INTEREST, "Процент", MONEY, R.drawable.icon_40_interest),
                new CatalogEntry(CatalogTool.BMI, "Индекс массы тела", HEALTH, R.drawable.icon_41_bmi),
                new CatalogEntry(CatalogTool.CALORIES, "Сжигание калорий", HEALTH, R.drawable.icon_42_calories),
                new CatalogEntry(CatalogTool.FAT, "Телесный жир", HEALTH, R.drawable.icon_43_body_fat),
                new CatalogEntry(CatalogTool.AGE, "Калькулятор возраста", DATE, R.drawable.icon_44_age),
                new CatalogEntry(CatalogTool.DATE_SHIFT, "Сложить и вычесть", DATE, R.drawable.icon_45_date_add_subtract),
                new CatalogEntry(CatalogTool.INTERVAL, "Интервал времени", DATE, R.drawable.icon_46_time_interval),
                new CatalogEntry(CatalogTool.FUEL_TRIP, "Расход топлива", OTHER, R.drawable.icon_47_fuel_consumption),
                new CatalogEntry(CatalogTool.OHM, "Закон Ома", OTHER, R.drawable.icon_48_ohms_law));
        Set<Units.Category> present = new HashSet<>();
        for (CatalogEntry entry : entries) if (entry.units != null) present.add(entry.units);
        for (Units.Category unit : Units.Category.values()) {
            if (unit.group != null && !present.contains(unit)) {
                entries.add(new CatalogEntry(unit, unit.label, "Дополнительные единицы · " + unit.group.label,
                        ConverterCatalog.additionalIcon(unit)));
            }
        }
        return java.util.Collections.unmodifiableList(entries);
    }

    static CatalogEntry find(String id) {
        for (CatalogEntry entry : ALL) if (entry.id.equals(id)) return entry;
        return null;
    }
}
