package com.cnc.calculator.ui.screens.workshop

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.logic.EverydayCalculations
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val russian = Locale.forLanguageTag("ru-RU")
private val dateFormat = DateTimeFormatter.ofPattern("d MMMM uuuu", russian)

internal fun BigDecimal.everydayText(digits: Int = 2): String =
    NumberFormat.getNumberInstance(russian).apply { maximumFractionDigits = digits }.format(this)

internal fun String.everydayNumber(): BigDecimal? = replace(',', '.').toBigDecimalOrNull()
internal fun String.positiveNumber(): BigDecimal? = everydayNumber()?.takeIf { it.signum() > 0 }

@Composable
internal fun EverydayScreen(palette: WorkshopPalette, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(palette.bg).imePadding().verticalScroll(rememberScrollState())
            .padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
internal fun EverydayResult(
    label: String,
    result: String,
    palette: WorkshopPalette,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    WsCard(palette) {
        Column(
            Modifier.fillMaxWidth().background(palette.accentSoft, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            Text(label, color = palette.textSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(3.dp))
            Text(result, color = palette.textPrimary, fontSize = 27.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
        }
        content()
    }
}

@Composable
internal fun EverydayNote(text: String, palette: WorkshopPalette) {
    Text(text, color = palette.textSecondary, fontSize = 13.sp, lineHeight = 19.sp)
}

@Composable
private fun EverydayInputCard(palette: WorkshopPalette, content: @Composable ColumnScope.() -> Unit) {
    WsCard(palette) {
        Column(verticalArrangement = Arrangement.spacedBy(11.dp), content = content)
    }
}

@Composable
internal fun <T> EverydayOptions(options: List<T>, selected: T, label: (T) -> String, palette: WorkshopPalette, onPick: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            WsChip(label(option), option == selected, palette, { onPick(option) }, Modifier.weight(1f))
        }
    }
}

private enum class PriceUnit(val title: String, val input: String, val per: String, val scale: Int) {
    WEIGHT("Вес", "г", "кг", 3), VOLUME("Объём", "мл", "л", 3), PIECES("Штуки", "шт", "шт", 0)
}

@Composable
internal fun WorkshopUnitPriceScreen(isDarkTheme: Boolean) {
    val palette = workshopPalette(isDarkTheme)
    var unit by rememberSaveable { mutableStateOf(PriceUnit.WEIGHT) }
    var priceA by rememberSaveable { mutableStateOf("") }
    var priceB by rememberSaveable { mutableStateOf("") }
    var amountA by rememberSaveable { mutableStateOf("") }
    var amountB by rememberSaveable { mutableStateOf("") }

    val firstPrice = priceA.everydayNumber()
    val secondPrice = priceB.everydayNumber()
    val firstAmount = amountA.positiveNumber()?.movePointLeft(unit.scale)
    val secondAmount = amountB.positiveNumber()?.movePointLeft(unit.scale)
    val comparison = if (firstPrice != null && secondPrice != null && firstAmount != null && secondAmount != null) {
        EverydayCalculations.comparePrices(firstPrice, firstAmount, secondPrice, secondAmount)
    } else null

    EverydayScreen(palette) {
        EverydayOptions(PriceUnit.entries, unit, { it.title }, palette) { newUnit ->
            if (unit != newUnit) {
                unit = newUnit
                amountA = ""
                amountB = ""
            }
        }
        PricePackage("Упаковка A", priceA, { priceA = it }, amountA, { amountA = it }, unit, palette)
        PricePackage("Упаковка B", priceB, { priceB = it }, amountB, { amountB = it }, unit, palette)
        if (comparison == null) {
            EverydayNote("Введите цену и количество в каждой упаковке.", palette)
        } else {
            val label = when {
                comparison.cheaper < 0 -> "Выгоднее упаковка A"
                comparison.cheaper > 0 -> "Выгоднее упаковка B"
                else -> "Одинаково выгодно"
            }
            val ratio = if (comparison.savingsPercent.signum() == 0) "0%" else "${comparison.savingsPercent.everydayText()}%"
            EverydayResult("Экономия на цене за ${unit.per}", ratio, palette) {
                Spacer(Modifier.height(6.dp))
                Text(label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                WsKeyValueRow("Упаковка A", "${comparison.firstRate.everydayText()} ₽/${unit.per}", palette)
                WsKeyValueRow("Упаковка B", "${comparison.secondRate.everydayText()} ₽/${unit.per}", palette, showDivider = false)
            }
        }
    }
}

@Composable
private fun PricePackage(
    title: String, price: String, setPrice: (String) -> Unit, amount: String, setAmount: (String) -> Unit,
    unit: PriceUnit, palette: WorkshopPalette
) {
    EverydayInputCard(palette) {
        Text(title, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WsNumberField("Цена", price, setPrice, "₽", palette, Modifier.weight(1f))
            WsNumberField(unit.title, amount, setAmount, unit.input, palette, Modifier.weight(1f),
                wholeNumbersOnly = unit == PriceUnit.PIECES)
        }
    }
}

private enum class RenovationMode(val title: String) { PAINT("Краска"), WALLPAPER("Обои"), FLOOR("Покрытие") }

@Composable
internal fun WorkshopRenovationScreen(isDarkTheme: Boolean) {
    val palette = workshopPalette(isDarkTheme)
    var mode by rememberSaveable { mutableStateOf(RenovationMode.PAINT) }
    val states = rememberSaveableStateHolder()

    EverydayScreen(palette) {
        EverydayOptions(RenovationMode.entries, mode, { it.title }, palette) { mode = it }
        states.SaveableStateProvider(mode.name) {
            when (mode) {
                RenovationMode.PAINT -> PaintEstimate(palette)
                RenovationMode.WALLPAPER -> WallpaperEstimate(palette)
                RenovationMode.FLOOR -> FloorEstimate(palette)
            }
        }
    }
}

@Composable
private fun PaintEstimate(palette: WorkshopPalette) {
    var perimeter by rememberSaveable { mutableStateOf("") }
    var height by rememberSaveable { mutableStateOf("") }
    var openings by rememberSaveable { mutableStateOf("0") }
    var coats by rememberSaveable { mutableStateOf("2") }
    var coverage by rememberSaveable { mutableStateOf("10") }
    var canSize by rememberSaveable { mutableStateOf("3") }
    var reserve by rememberSaveable { mutableStateOf("10") }

    EverydayInputCard(palette) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WsNumberField("Периметр стен", perimeter, { perimeter = it }, "м", palette, Modifier.weight(1f))
            WsNumberField("Высота стен", height, { height = it }, "м", palette, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WsNumberField("Окна и двери", openings, { openings = it }, "м²", palette, Modifier.weight(1f))
            WsNumberField("Слоёв", coats, { coats = it }, "шт", palette, Modifier.weight(1f), wholeNumbersOnly = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WsNumberField("Расход по этикетке", coverage, { coverage = it }, "м²/л", palette, Modifier.weight(1f))
            WsNumberField("Объём банки", canSize, { canSize = it }, "л", palette, Modifier.weight(1f))
        }
        WsNumberField("Запас", reserve, { reserve = it }, "%", palette)
    }
    val wallArea = (perimeter.positiveNumber() ?: BigDecimal.ZERO) * (height.positiveNumber() ?: BigDecimal.ZERO)
    val area = wallArea - (openings.everydayNumber() ?: BigDecimal.ZERO)
    val layers = coats.toIntOrNull()?.takeIf { it > 0 }
    val coverageRate = coverage.positiveNumber()
    val container = canSize.positiveNumber()
    if (area.signum() <= 0 || layers == null || coverageRate == null || container == null) {
        EverydayNote("Введите размеры стен, положительный расход, объём банки и количество слоёв. Площадь проёмов должна быть меньше площади стен.", palette)
        return
    }
    val withReserve = EverydayCalculations.withReserve(area, reserve.everydayNumber() ?: BigDecimal.ZERO)
    val liters = EverydayCalculations.ratio(withReserve * layers.toBigDecimal(), coverageRate)
    val packages = EverydayCalculations.paintPackages(withReserve, layers, coverageRate, container)
    EverydayResult("Банок краски", packages.everydayText(0), palette) {
        WsKeyValueRow("Площадь под покраску", "${area.everydayText()} м²", palette)
        WsKeyValueRow("Краски с запасом", "${liters.everydayText()} л", palette, showDivider = false)
    }
}

@Composable
private fun WallpaperEstimate(palette: WorkshopPalette) {
    var perimeter by rememberSaveable { mutableStateOf("") }
    var height by rememberSaveable { mutableStateOf("") }
    var rollWidth by rememberSaveable { mutableStateOf("0.53") }
    var rollLength by rememberSaveable { mutableStateOf("10.05") }
    var trim by rememberSaveable { mutableStateOf("0.1") }
    var repeat by rememberSaveable { mutableStateOf("0") }
    var reserve by rememberSaveable { mutableStateOf("10") }

    EverydayInputCard(palette) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WsNumberField("Периметр стен", perimeter, { perimeter = it }, "м", palette, Modifier.weight(1f))
            WsNumberField("Высота стен", height, { height = it }, "м", palette, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WsNumberField("Ширина рулона", rollWidth, { rollWidth = it }, "м", palette, Modifier.weight(1f))
            WsNumberField("Длина рулона", rollLength, { rollLength = it }, "м", palette, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WsNumberField("На подрезку", trim, { trim = it }, "м", palette, Modifier.weight(1f))
            WsNumberField("Повтор рисунка", repeat, { repeat = it }, "м", palette, Modifier.weight(1f))
        }
        WsNumberField("Запас", reserve, { reserve = it }, "%", palette)
        EverydayNote("Расчёт по целым полосам без вычета проёмов. Для прямой стыковки укажите шаг рисунка.", palette)
    }
    val room = perimeter.positiveNumber()
    val wallHeight = height.positiveNumber()
    val width = rollWidth.positiveNumber()
    val length = rollLength.positiveNumber()
    if (room == null || wallHeight == null || width == null || length == null) {
        EverydayNote("Введите периметр и высоту стен, ширину и длину рулона больше нуля.", palette)
        return
    }
    val rawStrip = wallHeight + (trim.everydayNumber() ?: BigDecimal.ZERO)
    val pattern = repeat.positiveNumber()
    val strip = if (pattern == null) rawStrip else EverydayCalculations.packages(rawStrip, pattern) * pattern
    val target = EverydayCalculations.withReserve(room, reserve.everydayNumber() ?: BigDecimal.ZERO)
    val rolls = EverydayCalculations.wallpaperRolls(target, strip, width, length)
    if (rolls == null) {
        EverydayNote("Длины рулона не хватает на одну полосу с учётом подрезки и рисунка.", palette)
    } else {
        EverydayResult("Рулонов обоев", rolls.everydayText(0), palette) {
            WsKeyValueRow("Длина одной полосы", "${strip.everydayText(3)} м", palette)
            WsKeyValueRow("Целых полос из рулона", length.divideToIntegralValue(strip).everydayText(0), palette, showDivider = false)
        }
    }
}

@Composable
private fun FloorEstimate(palette: WorkshopPalette) {
    var length by rememberSaveable { mutableStateOf("") }
    var width by rememberSaveable { mutableStateOf("") }
    var packageArea by rememberSaveable { mutableStateOf("2") }
    var reserve by rememberSaveable { mutableStateOf("10") }

    EverydayInputCard(palette) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WsNumberField("Длина участка", length, { length = it }, "м", palette, Modifier.weight(1f))
            WsNumberField("Ширина участка", width, { width = it }, "м", palette, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WsNumberField("В упаковке", packageArea, { packageArea = it }, "м²", palette, Modifier.weight(1f))
            WsNumberField("Запас", reserve, { reserve = it }, "%", palette, Modifier.weight(1f))
        }
        EverydayNote("Для плитки, ламината и других покрытий, продающихся упаковками.", palette)
    }
    val l = length.positiveNumber()
    val w = width.positiveNumber()
    val pack = packageArea.positiveNumber()
    if (l == null || w == null || pack == null) {
        EverydayNote("Введите размеры участка и площадь покрытия в упаковке.", palette)
        return
    }
    val area = l * w
    val target = EverydayCalculations.withReserve(area, reserve.everydayNumber() ?: BigDecimal.ZERO)
    EverydayResult("Упаковок покрытия", EverydayCalculations.packages(target, pack).everydayText(0), palette) {
        WsKeyValueRow("Площадь участка", "${area.everydayText()} м²", palette)
        WsKeyValueRow("С запасом", "${target.everydayText()} м²", palette, showDivider = false)
    }
}

private enum class DatesMode(val title: String) { BETWEEN("Между датами"), OFFSET("Через N дней") }

@Composable
internal fun WorkshopDatesScreen(isDarkTheme: Boolean) {
    val palette = workshopPalette(isDarkTheme)
    var mode by rememberSaveable { mutableStateOf(DatesMode.BETWEEN) }
    var startDay by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var endDay by rememberSaveable { mutableLongStateOf(LocalDate.now().plusDays(7).toEpochDay()) }
    var offset by rememberSaveable { mutableStateOf("30") }
    var subtract by rememberSaveable { mutableStateOf(false) }
    val start = LocalDate.ofEpochDay(startDay)
    val end = LocalDate.ofEpochDay(endDay)

    EverydayScreen(palette) {
        EverydayOptions(DatesMode.entries, mode, { it.title }, palette) { mode = it }
        EverydayInputCard(palette) {
            EverydayDateButton("Начальная дата", start, palette) { startDay = it.toEpochDay() }
            if (mode == DatesMode.BETWEEN) {
                EverydayDateButton("Конечная дата", end, palette) { endDay = it.toEpochDay() }
                EverydayNote("Разница в календарных днях. Одинаковые даты дают 0 дней.", palette)
            } else {
                EverydayOptions(listOf(false, true), subtract, { if (it) "Вычесть" else "Прибавить" }, palette) { subtract = it }
                WsNumberField("Количество дней", offset, { offset = it }, "дн.", palette, wholeNumbersOnly = true)
            }
        }
        if (mode == DatesMode.BETWEEN) {
            val difference = ChronoUnit.DAYS.between(start, end)
            val days = kotlin.math.abs(difference)
            EverydayResult("Между датами", "$days дн.", palette) {
                WsKeyValueRow("Недели и дни", "${days / 7} нед. ${days % 7} дн.", palette, showDivider = false)
                if (difference < 0) EverydayNote("Конечная дата раньше начальной.", palette)
            }
        } else {
            val days = offset.toLongOrNull()?.takeIf { it in 0..3_650_000 }
            if (days == null) {
                EverydayNote("Введите целое число дней от 0 до 3 650 000.", palette)
            } else {
                EverydayResult("Итоговая дата", start.plusDays(if (subtract) -days else days).format(dateFormat), palette)
            }
        }
    }
}

@Composable
private fun EverydayDateButton(label: String, date: LocalDate, palette: WorkshopPalette, onChoose: (LocalDate) -> Unit) {
    val context = LocalContext.current
    Column {
        Text(label, color = palette.textSecondary, fontSize = 13.sp)
        OutlinedButton(
            onClick = {
                DatePickerDialog(context, { _, year, month, day -> onChoose(LocalDate.of(year, month + 1, day)) },
                    date.year, date.monthValue - 1, date.dayOfMonth).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(date.format(dateFormat), color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun WorkshopTripCostScreen(isDarkTheme: Boolean) {
    val palette = workshopPalette(isDarkTheme)
    var distance by rememberSaveable { mutableStateOf("") }
    var consumption by rememberSaveable { mutableStateOf("8") }
    var price by rememberSaveable { mutableStateOf("") }
    var people by rememberSaveable { mutableStateOf("1") }
    var returnTrip by rememberSaveable { mutableStateOf(false) }

    EverydayScreen(palette) {
        EverydayOptions(listOf(false, true), returnTrip, { if (it) "Туда и обратно" else "В одну сторону" }, palette) { returnTrip = it }
        EverydayInputCard(palette) {
            WsNumberField("Расстояние в одну сторону", distance, { distance = it }, "км", palette)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WsNumberField("Расход топлива", consumption, { consumption = it }, "л/100 км", palette, Modifier.weight(1f))
                WsNumberField("Цена топлива", price, { price = it }, "₽/л", palette, Modifier.weight(1f))
            }
            WsNumberField("Сколько человек делят расходы", people, { people = it }, "чел.", palette, wholeNumbersOnly = true)
        }
        val oneWay = distance.positiveNumber()
        val fuelRate = consumption.positiveNumber()
        val fuelPrice = price.positiveNumber()
        val count = people.toIntOrNull()?.takeIf { it > 0 }
        if (oneWay == null || fuelRate == null || fuelPrice == null || count == null) {
            EverydayNote("Введите расстояние, расход, цену топлива и число участников.", palette)
        } else {
            val totalKm = if (returnTrip) oneWay * BigDecimal.valueOf(2) else oneWay
            val fuel = EverydayCalculations.fuelLiters(totalKm, fuelRate)
            val total = fuel * fuelPrice
            EverydayResult("Стоимость топлива", "${total.everydayText()} ₽", palette) {
                WsKeyValueRow("Расстояние", "${totalKm.everydayText()} км", palette)
                WsKeyValueRow("Топливо", "${fuel.everydayText()} л", palette)
                WsKeyValueRow("На человека", "${EverydayCalculations.ratio(total, count.toBigDecimal()).everydayText()} ₽",
                    palette, showDivider = false)
            }
        }
    }
}
