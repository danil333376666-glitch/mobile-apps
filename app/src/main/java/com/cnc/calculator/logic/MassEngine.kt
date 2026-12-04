package com.cnc.calculator.logic

import androidx.annotation.DrawableRes
import com.cnc.calculator.R
import kotlin.math.PI
import kotlin.math.sqrt

enum class StockProfile(val title: String, val shortTitle: String) {
    ROUND_BAR("Пруток (круг)", "Пруток"),
    ROUND_TUBE("Труба круглая", "Труба"),
    RECTANGLE("Прямоугольник / Плита", "Плита"),
    HEXAGON("Шестигранник", "6-гранник"),
    SQUARE("Квадрат", "Квадрат"),
    RECT_TUBE("Труба профильная", "Проф. труба")
}

enum class WeightBadgeTier(
    val minKg: Double,
    val label: String,
    val comparisonHint: String,
    @DrawableRes val imageRes: Int
) {
    PAPERCLIP(0.0, "Скрепка", "< 1,5 г — невесомо, как скрепка", R.drawable.wb_paperclip),
    FEATHER(0.0015, "Пушинка", "1,5–5 г — легче птичьего пера", R.drawable.wb_feather),
    WASHER(0.005, "Шайба М10", "5–10 г — как стальная шайба", R.drawable.wb_washer),
    COIN(0.010, "Монета", "10–22 г — как крупная монета", R.drawable.wb_coin),
    HEX_NUT(0.022, "Гайка М16", "22–50 г — как стальная гайка", R.drawable.wb_hex_nut),
    BOLT(0.050, "Болт М20", "50–110 г — как массивный болт", R.drawable.wb_bolt),
    APPLE(0.110, "Яблоко", "110–180 г — как спелое яблоко", R.drawable.wb_apple),
    SMARTPHONE(0.180, "Смартфон", "180–280 г — как смартфон", R.drawable.wb_smartphone),
    MUG(0.280, "Кружка", "280–420 г — как керамическая кружка", R.drawable.wb_mug),
    WRENCH(0.420, "Гаечный ключ", "420–650 г — как ключ на 27–30", R.drawable.wb_wrench),
    HAMMER(0.650, "Молоток", "0,65–0,95 кг — как слесарный молоток", R.drawable.wb_hammer),
    WATER_BOTTLE(0.950, "Бутылка 1 л", "0,95–1,4 кг — как литр воды", R.drawable.wb_water_bottle),
    LAPTOP(1.400, "Ноутбук", "1,4–2,4 кг — как рабочий ноутбук", R.drawable.wb_laptop),
    BRICK(2.400, "Кирпич", "2,4–3,8 кг — как красный кирпич", R.drawable.wb_brick),
    DUMBBELL(3.800, "Гантель", "3,8–6,5 кг — как спортивная гантель", R.drawable.wb_dumbbell),
    WATERMELON(6.500, "Арбуз", "6,5–10,5 кг — как спелый арбуз", R.drawable.wb_watermelon),
    BICYCLE(10.5, "Велосипед", "10,5–14,5 кг — как горный велосипед", R.drawable.wb_bicycle),
    KETTLEBELL(14.5, "Гиря 16 кг", "14,5–20 кг — как пудовая гиря", R.drawable.wb_kettlebell),
    SUITCASE(20.0, "Чемодан", "20–28 кг — как гружёный чемодан", R.drawable.wb_suitcase),
    CEMENT_BAG(28.0, "Мешок цемента", "28–45 кг — как мешок цемента", R.drawable.wb_cement_bag),
    ANVIL_VISE(45.0, "Наковальня", "45–65 кг — как кузнечная наковальня", R.drawable.wb_anvil),
    WASHING_MACHINE(65.0, "Стиральная машина", "65–88 кг — как стиральная машина", R.drawable.wb_washing_machine),
    FRIDGE(88.0, "Холодильник", "88–115 кг — как крупный холодильник", R.drawable.wb_fridge),
    SCOOTER(115.0, "Скутер", "115–155 кг — как городской скутер", R.drawable.wb_scooter),
    ENGINE_V6(155.0, "Двигатель V6", "155–195 кг — как мотор автомобиля", R.drawable.wb_engine_v6),
    DRUM_BARREL(195.0, "Бочка 200 л", "195–250 кг — как полная бочка масла", R.drawable.wb_oil_drum),
    MOTORCYCLE(250.0, "Мотоцикл", "250–330 кг — как тяжёлый байк", R.drawable.wb_motorcycle),
    ATV(330.0, "Квадроцикл", "330–460 кг — как полноприводный ATV", R.drawable.wb_atv),
    GRAND_PIANO(460.0, "Рояль", "460–750 кг — как концертный рояль", R.drawable.wb_grand_piano),
    COMPACT_CAR(750.0, "Малолитражка", "0,75–1,2 т — как компактный авто", R.drawable.wb_compact_car),
    SEDAN_CAR(1200.0, "Легковой авто", "1,2–1,9 т — как легковая машина", R.drawable.wb_sedan_car),
    SUV_CAR(1900.0, "Внедорожник", "1,9–2,8 т — как тяжёлый внедорожник", R.drawable.wb_suv_car),
    CNC_LATHE(2800.0, "Станок Haas ST10", "2,8–4,5 т — как токарный станок ЧПУ", R.drawable.wb_cnc_lathe),
    TRACTOR(4500.0, "Трактор", "4,5–8 т — как сельхоз трактор", R.drawable.wb_tractor),
    TRUCK(8000.0, "Грузовик", "8–16 т — как гружёный самосвал", R.drawable.wb_truck),
    EXCAVATOR(16000.0, "Экскаватор", "16–32 т — как гусеничный экскаватор", R.drawable.wb_excavator),
    BULLDOZER(32000.0, "Бульдозер", "32–65 т — как тяжёлый бульдозер", R.drawable.wb_bulldozer),
    LOCOMOTIVE(65000.0, "Локомотив", "65–160 т — как ж/д локомотив", R.drawable.wb_locomotive),
    AIRLINER(160000.0, "Авиалайнер", "160–700 т — как пассажирский лайнер", R.drawable.wb_airliner),
    CARGO_SHIP(700000.0, "Сухогруз", "свыше 700 т — как морское судно", R.drawable.wb_cargo_ship);

    companion object {
        fun forWeightKg(kg: Double): WeightBadgeTier {
            val safe = kg.coerceAtLeast(0.0)
            var matched = PAPERCLIP
            for (tier in entries) {
                if (safe >= tier.minKg) matched = tier else break
            }
            return matched
        }
    }
}

data class MassCalculationResult(
    val singleVolumeCm3: Double,
    val singleWeightKg: Double,
    val totalWeightKg: Double,
    val quantity: Int,
    val weightPerMeterKg: Double,
    val badgeTier: WeightBadgeTier
)

object MassEngine {

    fun calculate(
        profile: StockProfile,
        densityGcm3: Double,
        dimA: Double,
        dimB: Double,
        dimC: Double,
        lengthMm: Double,
        quantity: Int
    ): MassCalculationResult? {
        if (!densityGcm3.isFinite() || densityGcm3 <= 0.0) return null
        if (!lengthMm.isFinite() || lengthMm <= 0.0 || quantity <= 0) return null
        if (!dimA.isFinite() || dimA <= 0.0) return null

        val areaMm2: Double = when (profile) {
            StockProfile.ROUND_BAR -> PI * dimA * dimA / 4.0
            StockProfile.ROUND_TUBE -> {
                if (!dimB.isFinite() || dimB <= 0.0 || dimB * 2.0 >= dimA) return null
                PI * (dimA - dimB) * dimB
            }
            StockProfile.RECTANGLE -> {
                if (!dimB.isFinite() || dimB <= 0.0) return null
                dimA * dimB
            }
            StockProfile.HEXAGON -> (sqrt(3.0) / 2.0) * dimA * dimA
            StockProfile.SQUARE -> dimA * dimA
            StockProfile.RECT_TUBE -> {
                if (!dimB.isFinite() || dimB <= 0.0) return null
                if (!dimC.isFinite() || dimC <= 0.0) return null
                if (dimC * 2.0 >= dimA || dimC * 2.0 >= dimB) return null
                2.0 * dimC * (dimA - dimC) + 2.0 * dimC * (dimB - dimC)
            }
        }

        val volumeCm3 = (areaMm2 / 1000.0) * lengthMm
        val singleKg = volumeCm3 * (densityGcm3 / 1000.0)
        val totalKg = singleKg * quantity
        val perMeterKg = areaMm2 * (densityGcm3 / 1000.0)
        if (!volumeCm3.isFinite() || !totalKg.isFinite() || !perMeterKg.isFinite() || totalKg <= 0.0) return null

        return MassCalculationResult(
            singleVolumeCm3 = volumeCm3,
            singleWeightKg = singleKg,
            totalWeightKg = totalKg,
            quantity = quantity,
            weightPerMeterKg = perMeterKg,
            badgeTier = WeightBadgeTier.forWeightKg(totalKg)
        )
    }

    fun formatMassSmart(kg: Double): String {
        return when {
            kg < 0.001 -> "${MathEvaluator.formatNumber(kg * 1000.0, 3)} г"
            kg < 1.0 -> "${MathEvaluator.formatNumber(kg * 1000.0, 1)} г"
            kg < 1000.0 -> "${MathEvaluator.formatNumber(kg, 3)} кг"
            else -> "${MathEvaluator.formatNumber(kg / 1000.0, 3)} т"
        }
    }
}
