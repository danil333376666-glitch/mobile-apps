package com.cnc.calculator.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.cnc.calculator.data.IsoMaterialGroup
import com.cnc.calculator.data.ReferenceCategory
import com.cnc.calculator.data.ReferenceItem
import com.cnc.calculator.data.WorkshopReferenceData
import com.cnc.calculator.ui.components.SearchLoupeIcon
import com.cnc.calculator.ui.screens.workshop.WorkshopPalette
import com.cnc.calculator.ui.screens.workshop.WsCard
import com.cnc.calculator.ui.screens.workshop.clearFocusOnKeyboardDismiss
import com.cnc.calculator.ui.screens.workshop.workshopPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkshopReferenceTab(
    isDarkTheme: Boolean,
    modifier: Modifier,
    onTabStripPositioned: (LayoutCoordinates) -> Unit
) {
    val palette = workshopPalette(isDarkTheme)
    val categories = ReferenceCategory.entries
    val tabs = remember { categories.filterNot { it == ReferenceCategory.SHOP_PRACTICE } }
    var category by rememberSaveable { mutableStateOf(ReferenceCategory.ALL) }
    val categoryScrollState = rememberSaveableStateHolder()
    var query by rememberSaveable { mutableStateOf("") }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }

    val index = remember {
        WorkshopReferenceData.items.associateWith {
            val fields = listOf(it.title, it.formula, it.plainExplanation, it.example, it.category.title)
            val groups = it.isoGroups.map { group -> "${group.code} ${group.colorName} ${group.description}" }
            (fields + groups).joinToString(" ").lowercase().replace('ё', 'е')
        }
    }
    val results = remember(query) {
        val words = query.lowercase().replace('ё', 'е').trim().split(Regex("\\s+")).filter(String::isNotBlank)
        index.filterValues { text -> words.all { it in text } }.keys.groupBy { it.category }
    }

    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp).clearFocusOnKeyboardDismiss(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.card, unfocusedContainerColor = palette.card,
                focusedBorderColor = palette.accent, unfocusedBorderColor = palette.border
            ),
            placeholder = { Text("Формула, обозначение или операция", fontSize = 13.sp) },
            leadingIcon = { SearchLoupeIcon(palette.textSecondary, Modifier.size(19.dp)) },
            trailingIcon = if (query.isBlank()) null else {
                { IconButton(onClick = { query = "" }) { Text("×", fontSize = 21.sp) } }
            }
        )
        val selected = tabs.indexOf(category)
        SecondaryScrollableTabRow(
            selectedTabIndex = selected,
            modifier = Modifier.fillMaxWidth().onGloballyPositioned(onTabStripPositioned),
            containerColor = Color.Transparent,
            edgePadding = 12.dp,
            indicator = { TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(selected), color = palette.accent) },
            divider = { HorizontalDivider(color = palette.border) }
        ) {
            tabs.forEach { tab ->
                Tab(
                    selected = category == tab,
                    onClick = { category = tab },
                    text = { Text(tab.shortTitle, maxLines = 1) },
                    selectedContentColor = palette.accent,
                    unselectedContentColor = palette.textSecondary
                )
            }
        }

        categoryScrollState.SaveableStateProvider(category.name) {
            val visibleCategories = if (category == ReferenceCategory.ALL) categories else listOf(category)
            val sections = visibleCategories.mapNotNull { section -> results[section]?.let { section to it } }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (sections.isEmpty()) {
                    item {
                        WsCard(palette) {
                            Text("В этом разделе совпадений нет", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                            if (category != ReferenceCategory.ALL) {
                                TextButton(onClick = { category = ReferenceCategory.ALL }) {
                                    Text("Искать во всех разделах")
                                }
                            }
                        }
                    }
                }
                sections.forEach { (section, references) ->
                    item(key = section.name) {
                        Text(
                            section.title, color = palette.textSecondary, fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                    items(references, key = { it.id }) { reference ->
                        ReferenceArticle(reference, expandedId == reference.id, palette) {
                            expandedId = if (expandedId == reference.id) null else reference.id
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReferenceArticle(reference: ReferenceItem, expanded: Boolean, palette: WorkshopPalette, onToggle: () -> Unit) {
    WsCard(palette) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(reference.title, Modifier.weight(1f), color = palette.textPrimary, fontSize = 16.sp,
                lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
            Text(if (expanded) "−" else "+", color = palette.accent, fontSize = 23.sp)
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(palette.accentSoft)
                .clickable(onClick = onToggle).padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (reference.isoGroups.isEmpty()) {
                reference.formula.split(Regex("\\s*(?:\\||•|→)\\s*")).forEach { expression ->
                    ReferenceEquation(expression, palette.textPrimary, palette.accent)
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    reference.isoGroups.forEach { IsoGroupBadge(it) }
                }
            }
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                ReferenceParagraph("Как применять", reference.plainExplanation, palette)
                reference.isoGroups.forEach { group ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IsoGroupBadge(group)
                        Text(group.description, color = palette.textPrimary, fontSize = 14.sp, lineHeight = 21.sp)
                    }
                }
                if (reference.example.isNotBlank()) {
                    Column(Modifier.fillMaxWidth().background(palette.cardAlt, RoundedCornerShape(10.dp)).padding(10.dp)) {
                        ReferenceParagraph("Пример", reference.example, palette)
                    }
                }
                if (reference.tip.isNotBlank()) ReferenceParagraph("Практика", reference.tip, palette)
            }
        }
    }
}

@Composable
private fun IsoGroupBadge(group: IsoMaterialGroup) {
    val background = Color(group.colorArgb)
    Box(
        modifier = Modifier.size(30.dp).background(background, RoundedCornerShape(6.dp))
            .clearAndSetSemantics { contentDescription = "${group.code}, ${group.colorName}" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            group.code,
            color = if (background.luminance() > 0.18f) Color.Black else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun ReferenceParagraph(title: String, text: String, palette: WorkshopPalette) {
    Text(title, color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Text(text, color = palette.textPrimary, fontSize = 14.sp, lineHeight = 21.sp)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReferenceEquation(expression: String, ink: Color, accent: Color) {
    val fraction = remember(expression) { referenceFraction(expression) }
    if (fraction == null) {
        Text(formulaText(expression), color = ink, fontSize = 15.sp, lineHeight = 20.sp,
            fontWeight = FontWeight.Medium)
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(formulaText(fraction.first), Modifier.align(Alignment.CenterVertically),
                color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Column(Modifier.align(Alignment.CenterVertically).width(IntrinsicSize.Max),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formulaText(fraction.second), Modifier.padding(horizontal = 4.dp),
                    color = ink, fontSize = 15.sp, textAlign = TextAlign.Center)
                HorizontalDivider(color = accent)
                Text(formulaText(fraction.third), Modifier.padding(horizontal = 4.dp),
                    color = ink, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

internal fun referenceFraction(expression: String): Triple<String, String, String>? {
    val equals = expression.indexOfFirst { it == '=' || it == '≈' }
    if (equals < 0) return null
    val right = expression.substring(equals + 1).trim()
    var depth = 0
    var division = -1
    right.forEachIndexed { index, character ->
        when (character) {
            '(' -> depth++
            ')' -> depth--
            '÷' -> if (depth == 0) {
                if (division >= 0) return null
                division = index
            }
            '+', '−', '×' -> if (depth == 0) return null
        }
    }
    if (division < 0 || depth != 0) return null
    fun stripOuter(value: String): String {
        val text = value.trim()
        if (!text.startsWith('(') || !text.endsWith(')')) return text
        var level = 0
        text.forEachIndexed { index, ch ->
            if (ch == '(') level++
            if (ch == ')') level--
            if (level == 0 && index < text.lastIndex) return text
        }
        return text.substring(1, text.lastIndex)
    }
    val numerator = stripOuter(right.substring(0, division))
    val denominator = stripOuter(right.substring(division + 1))
    if (numerator.isBlank() || denominator.isBlank()) return null
    return Triple(expression.substring(0, equals + 1).trim(), numerator, denominator)
}

private val subscript = Regex("""_([\p{L}\d]+)""")
private val commonSymbols = Regex("""\b(Vc|Vf|fz|ap|kc|Pt|h3|d3|D1)\b""")

private fun formulaText(expression: String) = buildAnnotatedString {
    val text = commonSymbols.replace(expression) { match ->
        match.value.first() + "_" + match.value.drop(1)
    }
    var before = 0
    subscript.findAll(text).forEach { match ->
        append(text.substring(before, match.range.first))
        pushStyle(SpanStyle(baselineShift = BaselineShift.Subscript, fontSize = 0.78.em, fontFamily = FontFamily.SansSerif))
        append(match.groupValues[1])
        pop()
        before = match.range.last + 1
    }
    append(text.substring(before))
}
