package com.cnc.calculator.ui.screens.workshop

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.data.MaterialGroupId
import com.cnc.calculator.data.MaterialInfo
import com.cnc.calculator.data.MaterialsDatabase
import com.cnc.calculator.ui.theme.AppThemeState
import com.cnc.calculator.logic.MathEvaluator
import com.cnc.calculator.ui.components.BackChevronIcon

private enum class MaterialDetailTab(val title: String) {
    COMPOSITION("Состав и свойства"),
    SECRETS("Секреты обработки"),
    HISTORY("История и справка")
}

@Composable
fun WorkshopMaterialsScreen(isDarkTheme: Boolean) {
    val accentId = AppThemeState.accentColorId
    val palette = remember(isDarkTheme, accentId) { workshopPalette(isDarkTheme) }

    var selectedGroup by remember { mutableStateOf<MaterialGroupId?>(null) }
    var selectedMaterial by remember { mutableStateOf<MaterialInfo?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    BackHandler(enabled = selectedMaterial != null || selectedGroup != null) {
        when {
            selectedMaterial != null -> selectedMaterial = null
            selectedGroup != null -> selectedGroup = null
        }
    }

    when {
        selectedMaterial != null -> {
            MaterialDetailView(
                material = selectedMaterial!!,
                palette = palette,
                onBack = { selectedMaterial = null }
            )
        }
        selectedGroup != null -> {
            MaterialGroupListView(
                group = selectedGroup!!,
                palette = palette,
                onSelectMaterial = { selectedMaterial = it },
                onBack = { selectedGroup = null }
            )
        }
        else -> {
            val query = searchQuery.trim().lowercase()
            val searchMatches = remember(query) {
                if (query.isEmpty()) emptyList()
                else MaterialsDatabase.allMaterials.filter {
                    it.name.lowercase().contains(query) ||
                        it.analogs.lowercase().contains(query) ||
                        it.group.title.lowercase().contains(query)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.bg)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(palette.card)
                        .border(1.dp, palette.border, RoundedCornerShape(13.dp))
                        .padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.5.sp),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.weight(1f).clearFocusOnKeyboardDismiss(),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) {
                                Text("Поиск сплава (45, 30ХГСА, 12Х18, БрБ2, Д16Т...)", color = palette.textMuted, fontSize = 13.5.sp)
                            }
                            inner()
                        }
                    )
                    if (searchQuery.isNotEmpty()) {
                        Text(
                            text = "✕",
                            color = palette.textSecondary,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { searchQuery = "" }
                                .padding(4.dp)
                        )
                    }
                }

                if (query.isNotEmpty()) {
                    if (searchMatches.isEmpty()) {
                        WsCard(palette = palette) {
                            Text("Сплав «$searchQuery» не найден.", fontSize = 14.sp, color = palette.textSecondary)
                        }
                    } else {
                        searchMatches.forEach { mat ->
                            MaterialRowCard(mat, palette) { selectedMaterial = mat }
                        }
                    }
                } else {
                    MaterialsDatabase.groups.forEach { grp ->
                        val count = remember(grp) { MaterialsDatabase.materialsInGroup(grp).size }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(142.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                                .clickable { selectedGroup = grp }
                        ) {
                            Image(
                                painter = painterResource(id = grp.imageRes),
                                contentDescription = grp.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.08f),
                                                Color.Black.copy(alpha = 0.78f)
                                            )
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = grp.title,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 10.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "$count марок",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White.copy(alpha = 0.92f)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun MaterialGroupListView(
    group: MaterialGroupId,
    palette: WorkshopPalette,
    onSelectMaterial: (MaterialInfo) -> Unit,
    onBack: () -> Unit
) {
    val materials = remember(group) { MaterialsDatabase.materialsInGroup(group) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            Image(
                painter = painterResource(id = group.imageRes),
                contentDescription = group.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.82f)
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .padding(10.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.48f))
                    .clickable(onClick = onBack)
                    .align(Alignment.TopStart),
                contentAlignment = Alignment.Center
            ) {
                BackChevronIcon(color = Color.White, modifier = Modifier.size(20.dp))
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(group.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("${materials.size} марок", fontSize = 13.sp, color = Color.White.copy(alpha = 0.85f))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            materials.forEachIndexed { idx, mat ->
                MaterialRowCard(mat, palette, rank = idx + 1) { onSelectMaterial(mat) }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun MaterialRowCard(
    mat: MaterialInfo,
    palette: WorkshopPalette,
    rank: Int? = null,
    onClick: () -> Unit
) {
    WsCard(
        palette = palette,
        modifier = Modifier.clickable(onClick = onClick),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (rank != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(palette.accentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$rank", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mat.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = mat.analogs,
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${MathEvaluator.formatNumber(mat.densityGcm3, 2)} г/см³",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent
                )
                Text(
                    text = mat.meltingPointC.substringBefore(" "),
                    fontSize = 11.sp,
                    color = palette.textMuted
                )
            }
        }
    }
}

@Composable
private fun MaterialDetailView(
    material: MaterialInfo,
    palette: WorkshopPalette,
    onBack: () -> Unit
) {
    var activeTab by remember { mutableStateOf(MaterialDetailTab.COMPOSITION) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.card)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                BackChevronIcon(color = palette.textPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(material.name, fontSize = 17.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text(material.analogs, fontSize = 12.sp, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.card)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MaterialDetailTab.entries.forEach { tab ->
                WsChip(
                    text = tab.title,
                    selected = activeTab == tab,
                    palette = palette,
                    onClick = { activeTab = tab },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        HorizontalDivider(color = palette.border)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                MaterialDetailTab.COMPOSITION -> {
                    WsCard(palette = palette) {
                        Text("Основные свойства", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        WsKeyValueRow(
                            label = "Плотность",
                            value = "${MathEvaluator.formatNumber(material.densityGcm3, 2)} г/см³ (${(material.densityGcm3 * 1000).toInt()} кг/м³)",
                            palette = palette,
                            valueColor = palette.accent,
                            boldValue = true
                        )
                        WsKeyValueRow(
                            label = "Температура плавления",
                            value = material.meltingPointC,
                            palette = palette,
                            boldValue = true
                        )
                        WsKeyValueRow(
                            label = "Свариваемость",
                            value = material.weldability,
                            palette = palette,
                            valueColor = palette.blue,
                            boldValue = true,
                            showDivider = false
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = material.weldabilityNote,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = palette.textSecondary
                        )
                    }

                    WsCard(palette = palette) {
                        Text(
                            text = "Химический состав (таблица Менделеева)",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        material.composition.forEachIndexed { idx, el ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(min = 44.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(palette.accentSoft)
                                        .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = el.symbol,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accent
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(el.elementName, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
                                        Text(el.percentText, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(palette.cardAlt)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(el.visualShare.coerceIn(0.03f, 1f))
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(palette.accent)
                                        )
                                    }
                                }
                            }
                            if (idx < material.composition.lastIndex) {
                                HorizontalDivider(color = palette.border.copy(alpha = 0.45f), thickness = 0.6.dp)
                            }
                        }
                    }
                }

                MaterialDetailTab.SECRETS -> {
                    MachiningTipCard("Токарю (Токарная обработка)", palette.accent, material.turningTips, palette)
                    MachiningTipCard("Фрезеровщику (Фрезерование)", palette.blue, material.millingTips, palette)
                    MachiningTipCard("Сверловщику (Сверление и резьба)", palette.orange, material.drillingTips, palette)
                }

                MaterialDetailTab.HISTORY -> {
                    val dossier = remember(material.id) { buildRichMaterialDossier(material) }
                    WsCard(palette = palette) {
                        Text(
                            text = "История создания и металлургия",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = material.historyAndInfo,
                            fontSize = 14.sp,
                            lineHeight = 21.5.sp,
                            color = palette.textPrimary
                        )
                    }
                    WsCard(palette = palette) {
                        Text(
                            text = "Термообработка, структура и эксплуатационные свойства",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.blue
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = dossier.heatTreatAndStructure,
                            fontSize = 13.8.sp,
                            lineHeight = 21.sp,
                            color = palette.textPrimary
                        )
                    }
                    WsCard(palette = palette) {
                        Text(
                            text = "Где применяется на практике и аналоги",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = dossier.applicationsAndAnalogs,
                            fontSize = 13.8.sp,
                            lineHeight = 21.sp,
                            color = palette.textPrimary
                        )
                    }
                    WsCard(palette = palette) {
                        Text(
                            text = "Контроль качества, хранение и типичные ошибки в цеху",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.orange
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = dossier.shopControlAndPitfalls,
                            fontSize = 13.8.sp,
                            lineHeight = 21.sp,
                            color = palette.textPrimary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun MachiningTipCard(
    roleTitle: String,
    accentColor: Color,
    body: String,
    palette: WorkshopPalette
) {
    WsCard(palette = palette) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(roleTitle, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = accentColor)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            fontSize = 13.8.sp,
            lineHeight = 20.5.sp,
            color = palette.textPrimary
        )
    }
}

private data class RichMaterialDossier(
    val heatTreatAndStructure: String,
    val applicationsAndAnalogs: String,
    val shopControlAndPitfalls: String
)

private fun buildRichMaterialDossier(m: MaterialInfo): RichMaterialDossier {
    val leadElements = m.composition.take(4).joinToString(", ") { "${it.elementName} (${it.symbol}: ${it.percentText})" }
    val heatTreat = when (m.group) {
        MaterialGroupId.CARBON_STEEL ->
            "Конструкционная сталь ${m.name} относится к железоуглеродистым сплавам (основа: $leadElements) с плотностью ${MathEvaluator.formatNumber(m.densityGcm3, 2)} г/см³ и диапазоном плавления ${m.meltingPointC}.\n\n" +
                "• В состоянии поставки (горячекатаный или калиброванный прокат после нормализации/отжига) структура представляет собой ферритно-перлитную матрицу — деталь стабильно держит геометрию при черновой и чистовой обработке.\n" +
                "• Термическое упрочнение: малоуглеродистые марки (<0,25% C) упрочняют химико-термической обработкой (цементация / нитроцементация на глубину 0,5–1,5 мм с закалкой до 58–62 HRC). Среднеуглеродистые и легированные марки (0,30–0,65% C) подвергают объёмному улучшению (закалка в масле/воде + высокий отпуск 520–620 °C до 28–36 HRC) либо поверхностной закалке ТВЧ рабочих шеек до 48–56 HRC.\n" +
                "• Свариваемость (${m.weldability}): ${m.weldabilityNote}"
        MaterialGroupId.STAINLESS_STEEL ->
            "Коррозионностойкая сталь ${m.name} (состав: $leadElements) защищена от ржавчины самовосстанавливающейся пассивной плёнкой оксида хрома Cr₂O₃ толщиной несколько нанометров (плотность ${MathEvaluator.formatNumber(m.densityGcm3, 2)} г/см³, плавление ${m.meltingPointC}).\n\n" +
                "• Теплопроводность нержавеющих сталей в 2,5–3 раза ниже углеродистых, а коэффициент линейного теплового расширения у аустенитных марок в 1,5 раза выше — поэтому тонкие и длинные детали легко «ведёт» при локальном перегреве.\n" +
                "• Аустенитные марки (18-10, 316) не закаливаются нагревом, но мгновенно упрочняются пластическим наклёпом. Мартенситные марки (12Х13–95Х18, 14Х17Н2) закаливаются в масле/на воздухе и требуют отпуска для снятия хрупкости.\n" +
                "• Свариваемость (${m.weldability}): ${m.weldabilityNote}"
        MaterialGroupId.TOOL_STEEL ->
            "Инструментальная сталь ${m.name} (состав: $leadElements, плотность ${MathEvaluator.formatNumber(m.densityGcm3, 2)} г/см³, плавление ${m.meltingPointC}) разработана для работы под высокими контактными давлениями и абразивным износом.\n\n" +
                "• Поставляется в отожжённом состоянии на зернистый перлит (180–255 HB) — это единственное состояние, при котором её экономично обрабатывать лезвийным инструментом.\n" +
                "• После механической обработки с припуском (обычно 0,25–0,5 мм на сторону под шлифовку или твёрдое точение CBN) деталь закаливают с многоступенчатым подогревом и обязательно подвергают 1–3-кратному отпуску для превращения остаточного аустенита и стабилизации размеров.\n" +
                "• Свариваемость (${m.weldability}): ${m.weldabilityNote}"
        MaterialGroupId.ALUMINUM ->
            "Алюминиевый сплав ${m.name} (основа: $leadElements) обладает малой плотностью ${MathEvaluator.formatNumber(m.densityGcm3, 2)} г/см³ (почти в 3 раза легче стали!), высокой теплопроводностью и температурой плавления ${m.meltingPointC}.\n\n" +
                "• Термоупрочняемые сплавы (Д16Т, В95Т1, АД31Т, АК4-1, АК6) набирают прочность за счёт закалки и естественного (Т) или искусственного (Т1/Т6) старения — при повторном нагреве выше 180–200 °C прочность безвозвратно падает.\n" +
                "• Магналии (АМг2–АМг6) и АМц не упрочняются термообработкой, зато не теряют прочность в зоне сварных швов и прекрасно сопротивляются коррозии в морской воде.\n" +
                "• Защитно-декоративное анодирование (холодное твёрдое до 50 мкм или цветное) резко повышает износостойкость поверхности и защищает от гальванической коррозии в паре со стальным крепежом."
        MaterialGroupId.COPPER_BRASS_BRONZE ->
            "Медный сплав ${m.name} (состав: $leadElements, плотность ${MathEvaluator.formatNumber(m.densityGcm3, 2)} г/см³, плавление ${m.meltingPointC}) сочетает высокую тепло- и электропроводность с коррозионной стойкостью и антифрикционными качествами.\n\n" +
                "• В отличие от сталей, большинство бронз и латуней немагнитны и не дают искры при ударе, что делает их незаменимыми во взрывоопасных производствах, точной электронике и морской технике.\n" +
                "• Бериллиевые и алюминиевые бронзы способны к термическому упрочнению (дисперсионному старению / закалке), достигая твёрдости 30–42 HRC. Свинцовые латуни и оловянные бронзы работают как самосмазывающиеся пары трения со стальными валами.\n" +
                "• Свариваемость / пайка (${m.weldability}): ${m.weldabilityNote}"
        MaterialGroupId.TITANIUM_HEAT ->
            "Спецсплав ${m.name} (состав: $leadElements, плотность ${MathEvaluator.formatNumber(m.densityGcm3, 2)} г/см³, плавление ${m.meltingPointC}) относится к классу аэрокосмических и жаропрочных материалов.\n\n" +
                "• Титановые сплавы имеют удельную прочность выше легированных сталей, модуль упругости примерно вдвое ниже стали (отсюда «пружинение» детали под резцом) и экстремально низкую теплопроводность — тепло почти не уходит в заготовку и концентрируется на режущей кромке.\n" +
                "• При нагреве выше 450–500 °C титан активно поглощает кислород и азот из воздуха, образуя хрупкий «альфа-слой» — поэтому сварка и термообработка выполняются строго в аргоне или вакууме.\n" +
                "• Свариваемость (${m.weldability}): ${m.weldabilityNote}"
        MaterialGroupId.CAST_IRON ->
            "Чугун ${m.name} (состав: $leadElements, плотность ${MathEvaluator.formatNumber(m.densityGcm3, 2)} г/см³, плавление ${m.meltingPointC}) — литейный железоуглеродистый сплав с содержанием углерода свыше 2,14%.\n\n" +
                "• Форма включений графита полностью определяет механику: пластинчатый графит (СЧ15–СЧ25) гасит вибрации и обеспечивает отличное скольжение, но хрупок на растяжение; шаровидный графит (ВЧ50) сочетает литейные свойства с прочностью стали; хлопьевидный (КЧ35-10) держит удары.\n" +
                "• Для снятия внутренних литейных напряжений ответственные отливки (станины, корпуса редукторов) проходят искусственное старение (отжиг 520–560 °C) после черновой обдирки и перед чистовым проходом."
        MaterialGroupId.POLYMERS ->
            "Инженерный полимер ${m.name} (основа: $leadElements, плотность ${MathEvaluator.formatNumber(m.densityGcm3, 2)} г/см³, теплостойкость/плавление: ${m.meltingPointC}) заменяет цветные металлы и стали в узлах трения, изоляции и химзащиты.\n\n" +
                "• Коэффициент теплового расширения пластиков в 5–10 раз выше, чем у стали, а теплопроводность в сотни раз ниже — даже слабый перегрев при резании «раздувает» размер, а после остывания деталь садится в минус.\n" +
                "• Полимеры чувствительны к остаточным напряжениям в толстых плитах и прутках: для ответственных посадок с допуском точнее ±0,03 мм рекомендуется промежуточный отжиг/выдержка 12–24 часа после черновой обработки."
    }

    val apps = "Международные и близкие аналоги: ${m.analogs}.\n\n" +
        "• Типовые детали ЧПУ: валы, втулки, фланцы, корпусные детали, переходники, крышки, резьбовые штуцеры и ответственные узлы в соответствии с классом материала.\n" +
        "• При подборе замены по чертежу всегда сверяйте три параметра: предел текучести (σ₀,₂), рабочую температуру узла и требования к коррозионной стойкости или термообработке.\n" +
        "• Если деталь работает в паре трения, избегайте одноимённых материалов без смазки (например, нержавейка по нержавейке или титан по титану мгновенно дают задир и «схватывание» резьбы)."

    val pitfalls = "• Входной контроль заготовки: перед запуском серии на ЧПУ проверяйте биение прутка, отсутствие обезуглероженного слоя (на инструментальных и пружинных сталях снимайте не менее 1–1,5 мм на сторону) и литейной корки.\n" +
        "• Температурная стабильность: точные размеры (IT6–IT7 и резьбы 6g/6H) обязательно измеряйте только после остывания детали до цеховой температуры (~20 °C), особенно на алюминии, нержавейке, титане и пластиках.\n" +
        "• Хранение и маркировка: храните обрезки ${m.name} с чёткой несмываемой маркировкой на торце — пересортица между внешне похожими марками (например, Сталь 20 / 45 / 40Х или Д16Т / АМг6) является самой частой причиной брака и поломок инструмента."

    return RichMaterialDossier(
        heatTreatAndStructure = heatTreat,
        applicationsAndAnalogs = apps,
        shopControlAndPitfalls = pitfalls
    )
}
