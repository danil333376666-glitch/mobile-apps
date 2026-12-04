package com.cnc.calculator.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.data.CurrencyRateRepository
import com.cnc.calculator.data.SavedCurrencyRates
import com.cnc.calculator.logic.ConverterLogic
import com.cnc.calculator.logic.MathEvaluator
import com.cnc.calculator.logic.ToolsMathEngine
import com.cnc.calculator.model.CatalogTool
import com.cnc.calculator.model.ToolId
import com.cnc.calculator.model.UnitDef
import com.cnc.calculator.ui.components.*
import com.cnc.calculator.ui.screens.workshop.clearFocusOnKeyboardDismiss
import com.cnc.calculator.ui.theme.*
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit
import kotlin.math.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.math.BigInteger
import kotlin.random.Random
import kotlin.random.nextLong

@Composable
fun ToolDetailScreen(
    tool: CatalogTool,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit
) {
    val extendedUnits = remember(tool.id) { ToolsMathEngine.extendedUnitsFor(tool.id) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
            .pointerInput(Unit) { /* Keep taps on this panel above the calculator. */ }
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
    ) {
        // Header with icon + title
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "Назад" }
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                BackChevronIcon(color = TextPrimary, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Image(
                painter = painterResource(id = tool.iconRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tool.title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tool.section.title,
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = if (isFavorite) "Убрать из избранного" else "Добавить в избранное" }
                    .clickable(role = Role.Button, onClick = onToggleFavorite),
                contentAlignment = Alignment.Center
            ) {
                if (isFavorite) {
                    StarFilledIcon(color = androidx.compose.ui.graphics.Color(0xFFF0B418), modifier = Modifier.size(22.dp))
                } else {
                    StarOutlineIcon(color = TextSecondary, modifier = Modifier.size(22.dp))
                }
            }
        }

        HorizontalDivider(color = DividerLight, thickness = 1.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (extendedUnits != null) {
                ExtendedUnitConverterBody(toolId = tool.id, units = extendedUnits)
            } else {
                SpecializedToolBody(toolId = tool.id)
            }
        }
    }
}

// =========================================================================
// 1. EXTENDED UNIT & CURRENCY CONVERTER BODY (12 converters)
// =========================================================================
@Composable
private fun ExtendedUnitConverterBody(toolId: ToolId, units: List<UnitDef>) {
    var topIdx by rememberSaveable(toolId) { mutableIntStateOf(0) }
    var botIdx by rememberSaveable(toolId) { mutableIntStateOf(1.coerceAtMost(units.lastIndex)) }
    var inputStr by rememberSaveable(toolId) { mutableStateOf("1") }

    val isCurrency = toolId == ToolId.FIN_CURRENCY
    val context = LocalContext.current
    val repository = remember(context, isCurrency) {
        if (isCurrency) CurrencyRateRepository(context.applicationContext) else null
    }
    var rateRefresh by remember { mutableIntStateOf(0) }
    var savedRates by remember { mutableStateOf<SavedCurrencyRates?>(null) }
    var loadingRates by remember { mutableStateOf(isCurrency) }
    var rateError by remember { mutableStateOf(false) }
    LaunchedEffect(repository, rateRefresh) {
        if (repository == null) return@LaunchedEffect
        loadingRates = true
        rateError = false
        val cached = withContext(Dispatchers.IO) { repository.readCache() }
        savedRates = cached
        if (rateRefresh > 0 || cached?.isRecent(System.currentTimeMillis()) != true) {
            try {
                savedRates = withContext(Dispatchers.IO) { repository.refresh() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                rateError = true
            }
        }
        loadingRates = false
    }

    val fromUnit = units[topIdx.coerceIn(units.indices)]
    val toUnit = units[botIdx.coerceIn(units.indices)]
    val amount = if (isCurrency) inputStr.filterNot(Char::isWhitespace).replace(',', '.')
        .toDoubleOrNull()?.takeIf(Double::isFinite) else parseD(inputStr)
    val converted = when {
        amount == null -> null
        !isCurrency -> ToolsMathEngine.convertExtended(toolId, amount, fromUnit, toUnit)
        fromUnit.id == toUnit.id -> amount
        else -> savedRates?.rates?.convert(amount, fromUnit.id, toUnit.id)
    }
    val convertedStr = converted?.takeIf(Double::isFinite)?.let { MathEvaluator.formatNumber(it, maxFractionDigits = 6) }.orEmpty()
    val result = when {
        convertedStr.isNotEmpty() -> "$convertedStr ${toUnit.symbol}"
        isCurrency && amount != null && loadingRates -> "Загружаем официальный курс…"
        isCurrency && amount != null && savedRates == null -> "Курс пока недоступен"
        else -> "Проверьте значение"
    }

    ToolUnitSelectorCard(
        label = "Из",
        units = units,
        selectedIdx = topIdx,
        onSelect = { topIdx = it }
    )

    ToolInputCard(
        label = "Значение (${fromUnit.symbol})",
        value = inputStr,
        keyboardType = if (toolId == ToolId.UNIT_TEMPERATURE) KeyboardType.Text else KeyboardType.Decimal,
        onValueChange = { inputStr = it }
    )
    if (toolId == ToolId.UNIT_TEMPERATURE) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceWhite)
                    .border(1.dp, DividerLight, RoundedCornerShape(14.dp))
                    .clickable {
                        inputStr = if (inputStr.startsWith("-")) inputStr.drop(1) else "-$inputStr"
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text("+/− Знак", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            }
        }
    }

    // Swap units button
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceWhite)
                .border(1.dp, DividerLight, RoundedCornerShape(18.dp))
                .clickable {
                    val tmp = topIdx
                    topIdx = botIdx
                    botIdx = tmp
                }
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Text("⇅ Поменять единицы", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = AccentBlue)
        }
    }

    ToolUnitSelectorCard(
        label = "В",
        units = units,
        selectedIdx = botIdx,
        onSelect = { botIdx = it }
    )

    ToolResultCard(
        rows = listOf(
            "Результат (${toUnit.symbol})" to result
        ),
        copyValues = listOf(convertedStr)
    )

    if (isCurrency) {
        val date = savedRates?.rates?.date?.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        Text(
            text = when {
                rateError && date != null -> "Нет обновления. Сохранённый курс Банка России на $date"
                rateError -> "Не удалось получить курс Банка России"
                loadingRates && date != null -> "Обновляем курс. Показаны данные на $date"
                loadingRates -> "Загружаем данные Банка России"
                date != null -> "Официальный курс Банка России на $date"
                else -> "Курс Банка России пока недоступен"
            },
            fontSize = 12.sp,
            color = TextSecondary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        TextButton(onClick = { rateRefresh++ }, enabled = !loadingRates) { Text("Обновить курс") }
    }
}

@Composable
private fun ToolUnitSelectorCard(
    label: String,
    units: List<UnitDef>,
    selectedIdx: Int,
    onSelect: (Int) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selected = units[selectedIdx.coerceIn(units.indices)]

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceWhite)
            .clickable { expanded = true }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(label, fontSize = 12.sp, color = TextMuted)
                Spacer(modifier = Modifier.height(2.dp))
                Text("${selected.name} (${selected.symbol})", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            }
            SmallDropdownTriangle(color = TextSecondary, sizeDp = 10.dp)
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = SurfaceWhite
        ) {
            units.forEachIndexed { idx, u ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${u.name} (${u.symbol})",
                            color = if (idx == selectedIdx) AccentGreen else TextPrimary,
                            fontWeight = if (idx == selectedIdx) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(idx)
                    }
                )
            }
        }
    }
}

// =========================================================================
// 2. ALL 27 SPECIALIZED CALCULATORS
// =========================================================================
@Composable
private fun SpecializedToolBody(toolId: ToolId) {
    when (toolId) {
        ToolId.ALG_PERCENT -> AlgPercentTool()
        ToolId.ALG_AVERAGE -> AlgAverageTool()
        ToolId.ALG_PROPORTION -> AlgProportionTool()
        ToolId.ALG_RATIO -> AlgRatioTool()
        ToolId.ALG_EQUATIONS -> AlgEquationsTool()
        ToolId.ALG_GCD_LCM -> AlgGcdLcmTool()
        ToolId.ALG_COMBINATIONS -> AlgCombinationsTool()
        ToolId.ALG_PRIME -> AlgPrimeTool()
        ToolId.ALG_RANDOM -> AlgRandomTool()
        ToolId.GEO_SHAPES -> GeoShapesTool()
        ToolId.GEO_BODIES -> GeoBodiesTool()
        ToolId.UNIT_NUMBASE -> NumberBaseTool()
        ToolId.UNIT_ROMAN -> RomanNumeralTool()
        ToolId.UNIT_RING -> RingSizeTool()
        ToolId.UNIT_SHOE -> ShoeSizeTool()
        ToolId.FIN_UNIT_PRICE -> FinUnitPriceTool()
        ToolId.FIN_TAX -> FinTaxTool()
        ToolId.FIN_TIP -> FinTipTool()
        ToolId.FIN_LOAN -> FinLoanTool()
        ToolId.FIN_INTEREST -> FinInterestTool()
        ToolId.HEALTH_BMI -> HealthBmiTool()
        ToolId.HEALTH_CALORIES -> HealthCaloriesTool()
        ToolId.HEALTH_BODYFAT -> HealthBodyFatTool()
        ToolId.DT_AGE -> DateAgeTool()
        ToolId.DT_ADD_SUB -> DateAddSubTool()
        ToolId.DT_INTERVAL -> DateIntervalTool()
        ToolId.OTHER_FUEL_COST -> OtherFuelCostTool()
        ToolId.OTHER_OHM -> OtherOhmTool()
        else -> Unit
    }
}

// ---------- ALGEBRA ----------
@Composable
private fun AlgPercentTool() {
    var base by rememberSaveable { mutableStateOf("1000") }
    var pct by rememberSaveable { mutableStateOf("20") }
    val b = parseD(base)
    val p = parseD(pct)
    val part = b * p / 100.0
    val added = b + part
    val sub = b - part
    val ratio = if (b != 0.0) (p / b) * 100.0 else 0.0

    ToolInputCard("Число", base) { base = it }
    ToolInputCard("Процент (%)", pct) { pct = it }
    ToolResultCard(
        rows = listOf(
            "$pct% от числа" to fmt(part),
            "Прибавить $pct%" to fmt(added),
            "Вычесть $pct%" to fmt(sub),
            "Сколько % составляет второе от первого" to "${fmt(ratio, 4)} %"
        ),
        copyValues = listOf(fmt(part), fmt(added), fmt(sub), fmt(ratio, 4))
    )
}

@Composable
private fun AlgAverageTool() {
    var numsText by rememberSaveable { mutableStateOf("10; 20; 35; 45") }
    ToolInputCard("Числа через пробел или точку с запятой", numsText, KeyboardType.Text) { numsText = it }
    val nums = remember(numsText) {
        numsText.trim().split(Regex("[;\\s]+")).map { parseD(it) }
    }
    if (nums.any { !it.isFinite() }) {
        Text("Введите числа, например 1,5; 2,5", color = TextSecondary)
        return
    }
    val count = nums.size
    val sum = nums.sum()
    val arith = if (count > 0) sum / count else 0.0
    val geom = if (count > 0 && nums.all { it > 0.0 }) exp(nums.sumOf { ln(it) } / count) else Double.NaN
    val harm = if (count > 0 && nums.all { it != 0.0 }) count / nums.sumOf { 1.0 / it } else Double.NaN
    val sorted = nums.sorted()
    val median = when {
        count == 0 -> 0.0
        count % 2 == 1 -> sorted[count / 2]
        else -> (sorted[count / 2 - 1] + sorted[count / 2]) / 2.0
    }

    ToolResultCard(
        rows = listOf(
            "Количество" to "$count",
            "Сумма" to fmt(sum),
            "Среднее арифметическое" to fmt(arith, 6),
            "Медиана" to fmt(median, 6),
            "Среднее геометрическое" to if (geom.isNaN()) "—" else fmt(geom, 6),
            "Среднее гармоническое" to if (harm.isNaN()) "—" else fmt(harm, 6)
        ),
        copyValues = listOf("$count", fmt(sum), fmt(arith, 6), fmt(median, 6), if (geom.isNaN()) "" else fmt(geom, 6), if (harm.isNaN()) "" else fmt(harm, 6))
    )
}

@Composable
private fun AlgProportionTool() {
    var a by rememberSaveable { mutableStateOf("2") }
    var b by rememberSaveable { mutableStateOf("5") }
    var c by rememberSaveable { mutableStateOf("8") }
    val va = parseD(a); val vb = parseD(b); val vc = parseD(c)
    val directX = if (va != 0.0) vb * vc / va else Double.NaN
    val inverseX = if (vc != 0.0) va * vb / vc else Double.NaN

    Text("A : B = C : X", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
    ToolInputCard("A", a) { a = it }
    ToolInputCard("B", b) { b = it }
    ToolInputCard("C", c) { c = it }
    ToolResultCard(
        rows = listOf(
            "Прямая пропорция (X)" to if (directX.isNaN()) "Ошибка" else fmt(directX, 6),
            "Обратная пропорция (X)" to if (inverseX.isNaN()) "Ошибка" else fmt(inverseX, 6)
        ),
        copyValues = listOf(if (directX.isNaN()) "" else fmt(directX, 6), if (inverseX.isNaN()) "" else fmt(inverseX, 6))
    )
}

@Composable
private fun AlgRatioTool() {
    var a by rememberSaveable { mutableStateOf("1920") }
    var b by rememberSaveable { mutableStateOf("1080") }
    val la = a.trim().toLongOrNull()
    val lb = b.trim().toLongOrNull()
    ToolInputCard("Первое число (A)", a, KeyboardType.Number) { a = it }
    ToolInputCard("Второе число (B)", b, KeyboardType.Number) { b = it }
    if (la == null || lb == null) {
        Text("Введите два целых числа", color = TextSecondary)
        return
    }
    val g = ToolsMathEngine.gcd(la, lb)
    val divisor = g.max(BigInteger.ONE)
    val sa = la.toBigInteger() / divisor
    val sb = lb.toBigInteger() / divisor
    val dec = if (lb != 0L) la.toDouble() / lb.toDouble() else Double.NaN

    ToolResultCard(
        rows = listOf(
            "Упрощённое соотношение" to "$sa : $sb",
            "Коэффициент (A / B)" to fmt(dec, 6),
            "Общий делитель (НОД)" to "$g"
        ),
        copyValues = listOf("$sa:$sb", fmt(dec, 6), "$g")
    )
}

@Composable
private fun AlgEquationsTool() {
    var isQuad by rememberSaveable { mutableStateOf(true) }
    var a by rememberSaveable { mutableStateOf("1") }
    var b by rememberSaveable { mutableStateOf("-5") }
    var c by rememberSaveable { mutableStateOf("6") }

    ModeChipsRow(listOf("Квадратное (ax²+bx+c=0)", "Линейное (ax+b=0)"), if (isQuad) 0 else 1) {
        isQuad = it == 0
    }
    ToolInputCard("Коэффициент a", a) { a = it }
    ToolInputCard("Коэффициент b", b) { b = it }
    if (isQuad) ToolInputCard("Коэффициент c", c) { c = it }

    val va = parseD(a); val vb = parseD(b); val vc = parseD(c)
    if (!isQuad) {
        val xStr = if (va != 0.0) fmt(-vb / va, 6) else if (vb == 0.0) "Любое число" else "Нет решения"
        ToolResultCard(listOf("Корень x" to xStr), listOf(xStr))
    } else {
        if (va == 0.0) {
            val xStr = if (vb != 0.0) fmt(-vc / vb, 6) else if (vc == 0.0) "Любое число" else "Нет решения"
            ToolResultCard(listOf("Линейный корень x" to xStr), listOf(xStr))
        } else {
            val disc = vb * vb - 4.0 * va * vc
            val rows = when {
                disc > 0.0 -> {
                    val x1 = (-vb + sqrt(disc)) / (2.0 * va)
                    val x2 = (-vb - sqrt(disc)) / (2.0 * va)
                    listOf("Дискриминант D" to fmt(disc, 4), "x₁" to fmt(x1, 6), "x₂" to fmt(x2, 6))
                }
                disc == 0.0 -> {
                    val x = -vb / (2.0 * va)
                    listOf("Дискриминант D" to "0", "Корень x" to fmt(x, 6))
                }
                else -> {
                    val re = -vb / (2.0 * va)
                    val im = sqrt(-disc) / (2.0 * abs(va))
                    listOf("Дискриминант D" to fmt(disc, 4), "x₁,₂ (комплекс.)" to "${fmt(re, 4)} ± ${fmt(im, 4)}i")
                }
            }
            ToolResultCard(rows, rows.map { it.second })
        }
    }
}

@Composable
private fun AlgGcdLcmTool() {
    var a by rememberSaveable { mutableStateOf("24") }
    var b by rememberSaveable { mutableStateOf("36") }
    val la = a.trim().toLongOrNull()
    val lb = b.trim().toLongOrNull()
    ToolInputCard("Число A", a, KeyboardType.Number) { a = it }
    ToolInputCard("Число B", b, KeyboardType.Number) { b = it }
    if (la == null || lb == null) {
        Text("Введите два целых числа", color = TextSecondary)
        return
    }
    val g = ToolsMathEngine.gcd(la, lb)
    val l = ToolsMathEngine.lcm(la, lb)

    ToolResultCard(
        rows = listOf("НОД (наиб. общий делитель)" to "$g", "НОК (наим. общее кратное)" to "$l"),
        copyValues = listOf("$g", "$l")
    )
}

@Composable
private fun AlgCombinationsTool() {
    var nStr by rememberSaveable { mutableStateOf("10") }
    var kStr by rememberSaveable { mutableStateOf("3") }
    val n = nStr.trim().toIntOrNull() ?: -1
    val k = kStr.trim().toIntOrNull() ?: -1
    val valid = n in 0..100 && k in 0..n
    val comb = if (valid) ToolsMathEngine.factorialBig(n).divide(
        ToolsMathEngine.factorialBig(k).multiply(ToolsMathEngine.factorialBig(n - k))
    ).toString() else "—"
    val perm = if (valid) ToolsMathEngine.factorialBig(n).divide(
        ToolsMathEngine.factorialBig(n - k)
    ).toString() else "—"

    ToolInputCard("Всего элементов (n, до 100)", nStr, KeyboardType.Number) { nStr = it }
    ToolInputCard("Выборка (k ≤ n)", kStr, KeyboardType.Number) { kStr = it }
    ToolResultCard(
        rows = listOf(
            "Сочетания C(n, k)" to comb,
            "Размещения P(n, k)" to perm
        ),
        copyValues = listOf(comb, perm)
    )
}

@Composable
private fun AlgPrimeTool() {
    var nStr by rememberSaveable { mutableStateOf("97") }
    val n = nStr.trim().toLongOrNull()
    val decomposition = key(n) {
        produceState<List<Long>?>(null) {
            if (n != null) value = withContext(Dispatchers.Default) {
                ToolsMathEngine.primeFactors(n) { ensureActive() }
            }
        }.value
    }
    val status = when {
        n == null -> "Введите целое число"
        n < 2 -> "Не является простым"
        decomposition == null -> "Вычисление…"
        decomposition.size == 1 -> "Простое число"
        else -> "Составное число"
    }
    val factors = decomposition?.takeIf { it.isNotEmpty() }
        ?.groupingBy { it }?.eachCount()?.entries?.joinToString(" × ") { (prime, count) ->
            if (count == 1) "$prime" else "$prime^$count"
        } ?: "—"

    ToolInputCard("Целое число", nStr, KeyboardType.Number) { nStr = it }
    ToolResultCard(
        rows = listOf("Статус" to status, "Простые множители" to factors),
        copyValues = listOf(if (decomposition == null) "" else status, if (decomposition.isNullOrEmpty()) "" else factors)
    )
}

@Composable
private fun AlgRandomTool() {
    var minStr by rememberSaveable { mutableStateOf("1") }
    var maxStr by rememberSaveable { mutableStateOf("100") }
    var result by rememberSaveable { mutableStateOf("—") }

    ToolInputCard("Минимум", minStr, KeyboardType.Number) { minStr = it }
    ToolInputCard("Максимум", maxStr, KeyboardType.Number) { maxStr = it }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AccentGreen)
            .clickable {
                val lo = minStr.trim().toLongOrNull()
                val hi = maxStr.trim().toLongOrNull()
                if (lo == null || hi == null) {
                    result = "Введите целые числа"
                    return@clickable
                }
                val a = minOf(lo, hi)
                val b = maxOf(lo, hi)
                result = Random.nextLong(a..b).toString()
            }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("Сгенерировать число", color = PureWhite, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }

    ToolResultCard(listOf("Случайное число" to result), listOf(result))
}

// ---------- GEOMETRY ----------
@Composable
private fun GeoShapesTool() {
    val shapes = listOf("Круг", "Прямоугольник", "Треугольник", "Трапеция")
    var shapeIdx by rememberSaveable { mutableIntStateOf(0) }
    var p1 by rememberSaveable { mutableStateOf("10") }
    var p2 by rememberSaveable { mutableStateOf("6") }
    var p3 by rememberSaveable { mutableStateOf("8") }

    ModeChipsRow(shapes, shapeIdx) { shapeIdx = it }
    val v1 = parseD(p1); val v2 = parseD(p2); val v3 = parseD(p3)

    when (shapeIdx) {
        0 -> {
            ToolInputCard("Радиус (R)", p1) { p1 = it }
            val area = PI * v1 * v1
            val perim = 2.0 * PI * v1
            ToolResultCard(
                listOf("Площадь S" to fmt(area, 4), "Длина окружности C" to fmt(perim, 4), "Диаметр D" to fmt(v1 * 2.0, 4)),
                listOf(fmt(area, 4), fmt(perim, 4), fmt(v1 * 2.0, 4))
            )
        }
        1 -> {
            ToolInputCard("Сторона a", p1) { p1 = it }
            ToolInputCard("Сторона b", p2) { p2 = it }
            val area = v1 * v2; val perim = 2.0 * (v1 + v2); val diag = hypot(v1, v2)
            ToolResultCard(
                listOf("Площадь S" to fmt(area, 4), "Периметр P" to fmt(perim, 4), "Диагональ d" to fmt(diag, 4)),
                listOf(fmt(area, 4), fmt(perim, 4), fmt(diag, 4))
            )
        }
        2 -> {
            ToolInputCard("Сторона a", p1) { p1 = it }
            ToolInputCard("Сторона b", p2) { p2 = it }
            ToolInputCard("Сторона c", p3) { p3 = it }
            val s = (v1 + v2 + v3) / 2.0
            val disc = s * (s - v1) * (s - v2) * (s - v3)
            val areaStr = if (disc >= 0.0) fmt(sqrt(disc), 4) else "Несуществующий"
            ToolResultCard(
                listOf("Площадь S (Герон)" to areaStr, "Периметр P" to fmt(v1 + v2 + v3, 4)),
                listOf(areaStr, fmt(v1 + v2 + v3, 4))
            )
        }
        else -> {
            ToolInputCard("Основание a", p1) { p1 = it }
            ToolInputCard("Основание b", p2) { p2 = it }
            ToolInputCard("Высота h", p3) { p3 = it }
            val area = (v1 + v2) * v3 / 2.0
            ToolResultCard(listOf("Площадь S" to fmt(area, 4)), listOf(fmt(area, 4)))
        }
    }
}

@Composable
private fun GeoBodiesTool() {
    val bodies = listOf("Цилиндр", "Конус", "Сфера", "Куб / Блок")
    var idx by rememberSaveable { mutableIntStateOf(0) }
    var p1 by rememberSaveable { mutableStateOf("10") }
    var p2 by rememberSaveable { mutableStateOf("20") }
    var p3 by rememberSaveable { mutableStateOf("15") }

    ModeChipsRow(bodies, idx) { idx = it }
    val v1 = parseD(p1); val v2 = parseD(p2); val v3 = parseD(p3)

    when (idx) {
        0 -> {
            ToolInputCard("Радиус R", p1) { p1 = it }
            ToolInputCard("Высота H", p2) { p2 = it }
            val vol = PI * v1 * v1 * v2
            val surf = 2.0 * PI * v1 * (v1 + v2)
            ToolResultCard(listOf("Объём V" to fmt(vol, 4), "Площадь поверхн. S" to fmt(surf, 4)), listOf(fmt(vol, 4), fmt(surf, 4)))
        }
        1 -> {
            ToolInputCard("Радиус R", p1) { p1 = it }
            ToolInputCard("Высота H", p2) { p2 = it }
            val vol = PI * v1 * v1 * v2 / 3.0
            val l = hypot(v1, v2)
            val surf = PI * v1 * (v1 + l)
            ToolResultCard(
                listOf("Объём V" to fmt(vol, 4), "Площадь поверхн. S" to fmt(surf, 4), "Образующая L" to fmt(l, 4)),
                listOf(fmt(vol, 4), fmt(surf, 4), fmt(l, 4))
            )
        }
        2 -> {
            ToolInputCard("Радиус R", p1) { p1 = it }
            val vol = 4.0 / 3.0 * PI * v1.pow(3)
            val surf = 4.0 * PI * v1 * v1
            ToolResultCard(listOf("Объём V" to fmt(vol, 4), "Площадь поверхн. S" to fmt(surf, 4)), listOf(fmt(vol, 4), fmt(surf, 4)))
        }
        else -> {
            ToolInputCard("Длина a", p1) { p1 = it }
            ToolInputCard("Ширина b", p2) { p2 = it }
            ToolInputCard("Высота c", p3) { p3 = it }
            val vol = v1 * v2 * v3
            val surf = 2.0 * (v1 * v2 + v2 * v3 + v1 * v3)
            ToolResultCard(listOf("Объём V" to fmt(vol, 4), "Площадь поверхн. S" to fmt(surf, 4)), listOf(fmt(vol, 4), fmt(surf, 4)))
        }
    }
}

// ---------- SPECIAL CONVERTERS ----------
@Composable
private fun NumberBaseTool() {
    val bases = listOf("DEC (10)" to 10, "HEX (16)" to 16, "BIN (2)" to 2, "OCT (8)" to 8)
    var baseIdx by rememberSaveable { mutableIntStateOf(0) }
    var raw by rememberSaveable { mutableStateOf("255") }

    ModeChipsRow(bases.map { it.first }, baseIdx) { baseIdx = it }
    ToolInputCard("Число (${bases[baseIdx].first})", raw, KeyboardType.Text) { raw = it }

    val parsed = raw.trim().toLongOrNull(bases[baseIdx].second)
    val dec = parsed?.toString(10) ?: "—"
    val hex = parsed?.toString(16)?.uppercase() ?: "—"
    val bin = parsed?.toString(2) ?: "—"
    val oct = parsed?.toString(8) ?: "—"

    ToolResultCard(
        rows = listOf("DEC (10)" to dec, "HEX (16)" to hex, "BIN (2)" to bin, "OCT (8)" to oct),
        copyValues = listOf(dec, hex, bin, oct)
    )
}

@Composable
private fun RomanNumeralTool() {
    var decStr by rememberSaveable { mutableStateOf("2026") }
    var romStr by rememberSaveable { mutableStateOf("MMXXVI") }

    ToolInputCard("Арабское число (1–3999)", decStr, KeyboardType.Number) {
        decStr = it
        val n = it.trim().toIntOrNull()
        romStr = if (n != null && n in 1..3999) ToolsMathEngine.toRoman(n) else ""
    }
    ToolInputCard("Римское число (I, V, X, L, C, D, M)", romStr, KeyboardType.Text) {
        romStr = it.uppercase()
        val n = ToolsMathEngine.fromRoman(it)
        decStr = n?.toString().orEmpty()
    }
    val validN = decStr.trim().toIntOrNull()
    val resRoman = if (validN != null) ToolsMathEngine.toRoman(validN) else "—"
    ToolResultCard(listOf("Римская запись" to resRoman), listOf(resRoman))
}

@Composable
private fun RingSizeTool() {
    var diamStr by rememberSaveable { mutableStateOf("17,5") }
    val diam = parseD(diamStr).coerceIn(13.0, 24.0)
    val circ = diam * PI
    val us = ((diam - 11.63) / 0.8128).coerceAtLeast(1.0)
    val eu = circ

    ToolInputCard("Внутренний диаметр (мм / размер РФ)", diamStr) { diamStr = it }
    ToolResultCard(
        rows = listOf(
            "РФ (внутр. диаметр)" to "${fmt(diam, 1)} мм",
            "Окружность / EU" to "${fmt(eu, 1)} мм",
            "Размер США (US)" to fmt(us, 1)
        ),
        copyValues = listOf(fmt(diam, 1), fmt(eu, 1), fmt(us, 1))
    )
}

@Composable
private fun ShoeSizeTool() {
    var cmStr by rememberSaveable { mutableStateOf("26,5") }
    val cm = parseD(cmStr).coerceIn(15.0, 35.0)
    val eu = (cm + 1.5) * 1.5
    val ru = eu - 1.0
    val usM = (cm - 18.0) * 1.18 + 1.0
    val uk = (usM - 1.0).coerceAtLeast(1.0)

    ToolInputCard("Длина стопы (см)", cmStr) { cmStr = it }
    ToolResultCard(
        rows = listOf(
            "Размер РФ" to fmt(ru, 1),
            "Европа (EU)" to fmt(eu, 1),
            "США (US муж.)" to fmt(usM, 1),
            "Великобритания (UK)" to fmt(uk, 1)
        ),
        copyValues = listOf(fmt(ru, 1), fmt(eu, 1), fmt(usM, 1), fmt(uk, 1))
    )
}

// ---------- FINANCE ----------
@Composable
private fun FinUnitPriceTool() {
    var price1 by rememberSaveable { mutableStateOf("180") }
    var qty1 by rememberSaveable { mutableStateOf("450") }
    var price2 by rememberSaveable { mutableStateOf("320") }
    var qty2 by rememberSaveable { mutableStateOf("900") }

    val u1 = if (parseD(qty1) > 0) parseD(price1) / parseD(qty1) else 0.0
    val u2 = if (parseD(qty2) > 0) parseD(price2) / parseD(qty2) else 0.0
    val better = when {
        !u1.isFinite() || !u2.isFinite() || u1 <= 0 || u2 <= 0 -> "—"
        u1 < u2 -> "Товар 1 выгоднее на ${fmt((1.0 - u1 / u2) * 100.0, 1)}%"
        u2 < u1 -> "Товар 2 выгоднее на ${fmt((1.0 - u2 / u1) * 100.0, 1)}%"
        else -> "Одинаковая цена"
    }

    ToolInputCard("Товар 1: Цена", price1) { price1 = it }
    ToolInputCard("Товар 1: Вес / кол-во", qty1) { qty1 = it }
    ToolInputCard("Товар 2: Цена", price2) { price2 = it }
    ToolInputCard("Товар 2: Вес / кол-во", qty2) { qty2 = it }
    ToolResultCard(
        rows = listOf(
            "Цена за 1 ед. (Товар 1)" to fmt(u1, 4),
            "Цена за 1 ед. (Товар 2)" to fmt(u2, 4),
            "Выгода" to better
        ),
        copyValues = listOf(fmt(u1, 4), fmt(u2, 4), better)
    )
}

@Composable
private fun FinTaxTool() {
    var price by rememberSaveable { mutableStateOf("10000") }
    var rate by rememberSaveable { mutableStateOf("20") }
    val p = parseD(price); val r = parseD(rate)
    val taxAdd = p * r / 100.0
    val totalWithTax = p + taxAdd
    val taxInside = p * r / (100.0 + r)

    ToolInputCard("Сумма", price) { price = it }
    ToolInputCard("Ставка налога / НДС (%)", rate) { rate = it }
    ToolResultCard(
        rows = listOf(
            "Налог сверху" to fmt(taxAdd, 2),
            "Итого с налогом" to fmt(totalWithTax, 2),
            "В том числе НДС (из суммы)" to fmt(taxInside, 2)
        ),
        copyValues = listOf(fmt(taxAdd, 2), fmt(totalWithTax, 2), fmt(taxInside, 2))
    )
}

@Composable
private fun FinLoanTool() {
    var amount by rememberSaveable { mutableStateOf("500000") }
    var rate by rememberSaveable { mutableStateOf("18") }
    var months by rememberSaveable { mutableStateOf("24") }
    val p = parseD(amount)
    val m = months.trim().toIntOrNull() ?: 0
    val rMonth = parseD(rate) / 100.0 / 12.0
    val monthly = when {
        m <= 0 || p < 0 || rMonth < 0 -> Double.NaN
        rMonth == 0.0 -> p / m
        else -> p * rMonth / -expm1(-m * ln1p(rMonth))
    }
    val total = monthly * m
    val overpay = total - p

    ToolInputCard("Сумма кредита", amount) { amount = it }
    ToolInputCard("Ставка (% годовых)", rate) { rate = it }
    ToolInputCard("Срок (месяцев)", months, KeyboardType.Number) { months = it }
    ToolResultCard(
        rows = listOf(
            "Ежемесячный платёж" to fmt(monthly, 2),
            "Общая выплата" to fmt(total, 2),
            "Переплата" to fmt(overpay, 2)
        ),
        copyValues = listOf(fmt(monthly, 2), fmt(total, 2), fmt(overpay, 2))
    )
}

@Composable
private fun FinInterestTool() {
    var principal by rememberSaveable { mutableStateOf("100000") }
    var rate by rememberSaveable { mutableStateOf("16") }
    var years by rememberSaveable { mutableStateOf("3") }
    val p = parseD(principal); val r = parseD(rate) / 100.0; val t = parseD(years)
    val simple = p * (1.0 + r * t)
    val compound = p * (1.0 + r / 12.0).pow(12.0 * t)

    ToolInputCard("Начальная сумма", principal) { principal = it }
    ToolInputCard("Годовая ставка (%)", rate) { rate = it }
    ToolInputCard("Срок (лет)", years) { years = it }
    ToolResultCard(
        rows = listOf(
            "Простые проценты (итого)" to fmt(simple, 2),
            "Сложные (ежемес. капит.)" to fmt(compound, 2),
            "Доход (сложный)" to fmt(compound - p, 2)
        ),
        copyValues = listOf(fmt(simple, 2), fmt(compound, 2), fmt(compound - p, 2))
    )
}


@Composable
private fun FinTipTool() {
    var bill by rememberSaveable { mutableStateOf("1500") }
    var pct by rememberSaveable { mutableStateOf("10") }
    var people by rememberSaveable { mutableStateOf("2") }

    val presets = listOf("5%", "10%", "15%", "20%")
    val presetIdx = listOf("5", "10", "15", "20").indexOf(pct.trim())

    ToolInputCard("Сумма счёта", bill) { bill = it }
    ToolInputCard("Чаевые (%)", pct) { pct = it }
    ModeChipsRow(presets, presetIdx) { idx ->
        pct = listOf("5", "10", "15", "20")[idx]
    }
    ToolInputCard("Количество человек", people, KeyboardType.Number) { people = it }

    val b = parseD(bill)
    val p = parseD(pct)
    val ppl = (people.trim().toIntOrNull() ?: 1).coerceAtLeast(1)
    val tip = b * p / 100.0
    val total = b + tip
    val perPerson = total / ppl

    ToolResultCard(
        rows = listOf(
            "Сумма чаевых" to "${fmt(tip, 2)} ₽",
            "Итого к оплате" to "${fmt(total, 2)} ₽",
            "С каждого ($ppl чел.)" to "${fmt(perPerson, 2)} ₽"
        ),
        copyValues = listOf(fmt(tip, 2), fmt(total, 2), fmt(perPerson, 2))
    )
}

// ---------- HEALTH ----------
@Composable
private fun HealthBmiTool() {
    var weight by rememberSaveable { mutableStateOf("75") }
    var height by rememberSaveable { mutableStateOf("178") }
    val w = parseD(weight); val h = parseD(height) / 100.0
    val bmi = if (h > 0.0) w / (h * h) else 0.0
    val cat = when {
        !bmi.isFinite() || bmi <= 0.0 -> "—"
        bmi < 18.5 -> "Недостаточный вес"
        bmi < 25.0 -> "Норма"
        bmi < 30.0 -> "Избыточный вес"
        else -> "Ожирение"
    }

    ToolInputCard("Вес (кг)", weight) { weight = it }
    ToolInputCard("Рост (см)", height) { height = it }
    ToolResultCard(
        rows = listOf("Индекс массы тела (ИМТ)" to fmt(bmi, 1), "Категория" to cat),
        copyValues = listOf(fmt(bmi, 1), cat)
    )
}

@Composable
private fun HealthCaloriesTool() {
    val activities = listOf("Ходьба (3.5 MET)" to 3.5, "Бег (9.8 MET)" to 9.8, "Велосипед (7.5 MET)" to 7.5, "Силовая (6.0 MET)" to 6.0)
    var actIdx by rememberSaveable { mutableIntStateOf(0) }
    var weight by rememberSaveable { mutableStateOf("75") }
    var mins by rememberSaveable { mutableStateOf("45") }

    ModeChipsRow(activities.map { it.first }, actIdx) { actIdx = it }
    ToolInputCard("Вес (кг)", weight) { weight = it }
    ToolInputCard("Длительность (минут)", mins, KeyboardType.Number) { mins = it }

    val kcal = activities[actIdx].second * 3.5 * parseD(weight) / 200.0 * parseD(mins)
    ToolResultCard(listOf("Сожжено калорий" to "${fmt(kcal, 0)} ккал"), listOf(fmt(kcal, 0)))
}

@Composable
private fun HealthBodyFatTool() {
    var isMale by rememberSaveable { mutableStateOf(true) }
    var height by rememberSaveable { mutableStateOf("178") }
    var waist by rememberSaveable { mutableStateOf("84") }
    var neck by rememberSaveable { mutableStateOf("39") }
    var hip by rememberSaveable { mutableStateOf("95") }

    ModeChipsRow(listOf("Мужчина", "Женщина"), if (isMale) 0 else 1) { isMale = it == 0 }
    ToolInputCard("Рост (см)", height) { height = it }
    ToolInputCard("Талия (см)", waist) { waist = it }
    ToolInputCard("Шея (см)", neck) { neck = it }
    if (!isMale) ToolInputCard("Бёдра (см)", hip) { hip = it }

    val h = parseD(height); val w = parseD(waist); val n = parseD(neck); val hp = parseD(hip)
    val bf = try {
        if (isMale && w > n && h > 0) {
            495.0 / (1.0324 - 0.19077 * log10(w - n) + 0.15456 * log10(h)) - 450.0
        } else if (!isMale && (w + hp) > n && h > 0) {
            495.0 / (1.29579 - 0.35004 * log10(w + hp - n) + 0.22100 * log10(h)) - 450.0
        } else Double.NaN
    } catch (_: Exception) { Double.NaN }

    val resStr = if (bf.isNaN() || bf.isInfinite() || bf < 0) "Проверьте замеры" else "${fmt(bf, 1)} %"
    ToolResultCard(listOf("Процент жира (US Navy)" to resStr), listOf(resStr))
}

// ---------- DATE & TIME ----------
@Composable
private fun DateAgeTool() {
    var day by rememberSaveable { mutableStateOf("15") }
    var month by rememberSaveable { mutableStateOf("6") }
    var year by rememberSaveable { mutableStateOf("1995") }

    ToolInputCard("День рождения (1–31)", day, KeyboardType.Number) { day = it }
    ToolInputCard("Месяц (1–12)", month, KeyboardType.Number) { month = it }
    ToolInputCard("Год (например 1995)", year, KeyboardType.Number) { year = it }

    val rows = remember(day, month, year) {
        try {
            val birth = LocalDate.of(year.trim().toInt(), month.trim().toInt(), day.trim().toInt())
            val today = LocalDate.now()
            require(!birth.isAfter(today) && birth.year > 0)
            val p = Period.between(birth, today)
            val totalDays = ChronoUnit.DAYS.between(birth, today)
            listOf(
                "Возраст" to "${p.years} лет, ${p.months} мес., ${p.days} дн.",
                "Всего прожито дней" to MathEvaluator.groupThousands(abs(totalDays).toString())
            )
        } catch (_: Exception) {
            listOf("Возраст" to "Введите корректную дату")
        }
    }
    ToolResultCard(rows, rows.map { it.second })
}

@Composable
private fun DateAddSubTool() {
    var isAdd by rememberSaveable { mutableStateOf(true) }
    var daysStr by rememberSaveable { mutableStateOf("30") }
    var monthsStr by rememberSaveable { mutableStateOf("0") }
    var yearsStr by rememberSaveable { mutableStateOf("0") }

    ModeChipsRow(listOf("Прибавить (+)", "Вычесть (−)"), if (isAdd) 0 else 1) { isAdd = it == 0 }
    ToolInputCard("Дней", daysStr, KeyboardType.Number) { daysStr = it }
    ToolInputCard("Месяцев", monthsStr, KeyboardType.Number) { monthsStr = it }
    ToolInputCard("Лет", yearsStr, KeyboardType.Number) { yearsStr = it }

    val formatted = runCatching {
        val today = LocalDate.now()
        val years = yearsStr.trim().toLong()
        val months = monthsStr.trim().toLong()
        val days = daysStr.trim().toLong()
        val target = if (isAdd) today.plusYears(years).plusMonths(months).plusDays(days)
            else today.minusYears(years).minusMonths(months).minusDays(days)
        "%02d.%02d.%04d".format(target.dayOfMonth, target.monthValue, target.year)
    }.getOrElse { "Проверьте срок" }

    ToolResultCard(listOf("Итоговая дата (от сегодня)" to formatted), listOf(formatted))
}

@Composable
private fun DateIntervalTool() {
    var d1 by rememberSaveable { mutableStateOf("01.01.2026") }
    var d2 by rememberSaveable { mutableStateOf("01.12.2026") }

    ToolInputCard("Начальная дата (ДД.ММ.ГГГГ)", d1, KeyboardType.Text) { d1 = it }
    ToolInputCard("Конечная дата (ДД.ММ.ГГГГ)", d2, KeyboardType.Text) { d2 = it }

    val rows = remember(d1, d2) {
        try {
            fun parseDate(s: String): LocalDate {
                val pts = s.trim().split(".", "-", "/")
                require(pts.size == 3)
                return LocalDate.of(pts[2].toInt(), pts[1].toInt(), pts[0].toInt())
            }
            val a = parseDate(d1); val b = parseDate(d2)
            val days = abs(ChronoUnit.DAYS.between(a, b))
            val weeks = days / 7
            val remDays = days % 7
            listOf(
                "Разница в днях" to "$days дн.",
                "В неделях" to "$weeks нед. $remDays дн.",
                "В часах" to "${days * 24} ч"
            )
        } catch (_: Exception) {
            listOf("Интервал" to "Формат: ДД.ММ.ГГГГ")
        }
    }
    ToolResultCard(rows, rows.map { it.second })
}

// ---------- OTHER ----------
@Composable
private fun OtherFuelCostTool() {
    var dist by rememberSaveable { mutableStateOf("350") }
    var cons by rememberSaveable { mutableStateOf("8,5") }
    var price by rememberSaveable { mutableStateOf("60") }

    val liters = parseD(dist) * parseD(cons) / 100.0
    val cost = liters * parseD(price)

    ToolInputCard("Расстояние (км)", dist) { dist = it }
    ToolInputCard("Расход (л / 100 км)", cons) { cons = it }
    ToolInputCard("Цена топлива за 1 л", price) { price = it }
    ToolResultCard(
        rows = listOf(
            "Потребуется топлива" to "${fmt(liters, 2)} л",
            "Стоимость поездки" to "${fmt(cost, 2)} ₽"
        ),
        copyValues = listOf(fmt(liters, 2), fmt(cost, 2))
    )
}

@Composable
private fun OtherOhmTool() {
    val modes = listOf("Найти I и P (по U, R)", "Найти U и P (по I, R)", "Найти R и P (по U, I)")
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var v1Str by rememberSaveable { mutableStateOf("24") }
    var v2Str by rememberSaveable { mutableStateOf("12") }

    ModeChipsRow(modes, mode) { mode = it }
    val a = parseD(v1Str); val b = parseD(v2Str)

    when (mode) {
        0 -> {
            ToolInputCard("Напряжение U (В)", v1Str) { v1Str = it }
            ToolInputCard("Сопротивление R (Ом)", v2Str) { v2Str = it }
            val i = if (b != 0.0) a / b else Double.NaN
            val p = a * i
            ToolResultCard(listOf("Ток I" to "${fmt(i, 4)} А", "Мощность P" to "${fmt(p, 4)} Вт"), listOf(fmt(i, 4), fmt(p, 4)))
        }
        1 -> {
            ToolInputCard("Ток I (А)", v1Str) { v1Str = it }
            ToolInputCard("Сопротивление R (Ом)", v2Str) { v2Str = it }
            val u = a * b; val p = u * a
            ToolResultCard(listOf("Напряжение U" to "${fmt(u, 4)} В", "Мощность P" to "${fmt(p, 4)} Вт"), listOf(fmt(u, 4), fmt(p, 4)))
        }
        else -> {
            ToolInputCard("Напряжение U (В)", v1Str) { v1Str = it }
            ToolInputCard("Ток I (А)", v2Str) { v2Str = it }
            val r = if (b != 0.0) a / b else Double.NaN
            val p = a * b
            ToolResultCard(listOf("Сопротивление R" to "${fmt(r, 4)} Ом", "Мощность P" to "${fmt(p, 4)} Вт"), listOf(fmt(r, 4), fmt(p, 4)))
        }
    }
}

// =========================================================================
// SHARED REUSABLE UI HELPERS FOR TOOLS
// =========================================================================
private fun parseD(s: String): Double =
    if (s.any(Char::isDigit)) ConverterLogic.parseUserInput(s) ?: Double.NaN else Double.NaN
private fun fmt(v: Double, digits: Int = 4): String = MathEvaluator.formatNumber(v, digits)

@Composable
private fun ModeChipsRow(items: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(2).forEachIndexed { rowIdx, pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { colIdx, label ->
                    val idx = rowIdx * 2 + colIdx
                    val selected = idx == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) AccentGreenTint else SurfaceWhite)
                            .border(1.dp, if (selected) AccentGreen else DividerLight, RoundedCornerShape(14.dp))
                            .clickable { onSelect(idx) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) AccentGreenPressedText else TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ToolInputCard(
    label: String,
    value: String,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    onValueChange: (String) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceWhite)
            .border(1.dp, if (focused) AccentGreen else DividerLight, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(text = label, fontSize = 12.5.sp, color = TextSecondary)
        Spacer(modifier = Modifier.height(6.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Normal, color = TextPrimary),
            cursorBrush = SolidColor(AccentGreen),
            modifier = Modifier.fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = label }
        )
    }
}

@Composable
private fun ToolResultCard(
    rows: List<Pair<String, String>>,
    copyValues: List<String>
) {
    val view = LocalView.current
    val clipboardController = LocalClipboardPopupController.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceWhite)
            .border(1.dp, DividerLight, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEachIndexed { idx, (label, value) ->
            var rowBounds by remember { mutableStateOf(Rect.Zero) }
            val copyVal = copyValues.getOrNull(idx).orEmpty()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { rowBounds = it.boundsInRoot() }
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = copyVal.isNotEmpty()) {
                        if (AppThemeState.hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        clipboardController?.show(
                            copyText = copyVal,
                            anchorBoundsInRoot = rowBounds,
                            onPaste = null
                        )
                    }
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    color = TextSecondary
                )
                Text(
                    text = value,
                    fontSize = if (idx == 0) 24.sp else 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (idx == 0) AccentGreenPressedText else TextPrimary
                )
            }
            if (idx < rows.lastIndex) {
                HorizontalDivider(color = DividerLight.copy(alpha = 0.6f), thickness = 1.dp)
            }
        }
    }
}
