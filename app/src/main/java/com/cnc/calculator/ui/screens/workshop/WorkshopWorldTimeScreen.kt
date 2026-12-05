package com.cnc.calculator.ui.screens.workshop

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.R
import com.cnc.calculator.data.ClockCity
import com.cnc.calculator.data.WorldClockCities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

private val cityLocale = Locale.forLanguageTag("ru-RU")
private val hourFormatter = DateTimeFormatter.ofPattern("HH:mm", cityLocale)
private val clockDateFormatter = DateTimeFormatter.ofPattern("EEE, d MMMM", cityLocale)
private const val LAST_QUARTER = 23 * 60 + 45

@Composable
internal fun WorkshopWorldTimeScreen(isDarkTheme: Boolean) {
    val palette = workshopPalette(isDarkTheme)
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("workshop_world_time", Context.MODE_PRIVATE) }
    var cities by remember {
        mutableStateOf(preferences.getString("cities", null)?.let(::readCityNames) ?: WorldClockCities.defaults)
    }
    var addingCity by rememberSaveable { mutableStateOf(false) }
    var compareDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var compareMinute by rememberSaveable { mutableIntStateOf(0) }
    var now by remember { mutableStateOf(Instant.now()) }
    val outlines by produceState<Map<String, CountryOutline>>(emptyMap(), context) {
        value = withContext(Dispatchers.IO) { loadCountryOutlines(context) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(60_000 - now.toEpochMilli() % 60_000)
        }
    }

    fun storeCities(names: List<String>) {
        cities = names
        preferences.edit().putString("cities", JSONArray(names).toString()).apply()
    }

    val deviceZone = ZoneId.systemDefault()
    val localNow = now.atZone(deviceZone)
    val referenceDay = compareDay?.let(LocalDate::ofEpochDay) ?: localNow.toLocalDate()
    val displayedMinute = if (compareDay == null) localNow.hour * 60 + localNow.minute else compareMinute
    val pickedTime = LocalTime.of(displayedMinute / 60, displayedMinute % 60)
    val reference = if (compareDay == null) localNow else referenceDay.atTime(pickedTime).atZone(deviceZone)

    fun shiftDay(days: Long) {
        compareDay = referenceDay.plusDays(days).toEpochDay()
        compareMinute = displayedMinute
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(palette.bg),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item("reference") { ReferenceClock(reference, compareDay == null, { compareDay = null }) }

        item("comparison") { WsCard(palette) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { shiftDay(-1) }, modifier = Modifier.semantics { contentDescription = "Предыдущий день" }) { Text("‹") }
                Text(referenceDay.format(clockDateFormatter), fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                TextButton(onClick = { shiftDay(1) }, modifier = Modifier.semantics { contentDescription = "Следующий день" }) { Text("›") }
            }
            Slider(
                value = displayedMinute.coerceAtMost(LAST_QUARTER).toFloat(),
                onValueChange = { value ->
                    compareDay = referenceDay.toEpochDay()
                    compareMinute = ((value / 15).roundToInt() * 15).coerceIn(0, LAST_QUARTER)
                },
                valueRange = 0f..LAST_QUARTER.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = palette.blue,
                    activeTrackColor = palette.blue,
                    inactiveTrackColor = palette.cardAlt
                ),
                modifier = Modifier.semantics {
                    contentDescription = "Время на шкале"
                    stateDescription = hourFormatter.format(pickedTime)
                }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00:00", "06:00", "12:00", "18:00", "23:45").forEach {
                    Text(it, color = palette.textSecondary, fontSize = 11.sp)
                }
            }
            if (reference.toLocalTime().withSecond(0).withNano(0) != pickedTime) {
                Spacer(Modifier.height(8.dp))
                EverydayNote("Из-за перевода часов выбранное время сдвинуто до ${reference.format(hourFormatter)}.", palette)
            }
        } }

        item("add-city") {
            OutlinedButton(
                onClick = { addingCity = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Добавить город", fontWeight = FontWeight.SemiBold) }
        }
        if (cities.isEmpty()) {
            item("empty") { EverydayNote("Добавьте города, время в которых хотите сравнить.", palette) }
        }
        items(cities.mapNotNull(WorldClockCities.byName::get), key = { it.name }) { city ->
            val cityTime = reference.withZoneSameInstant(city.zoneId)
            CityClock(city, cityTime, reference, outlines[city.countryCode]) { storeCities(cities - city.name) }
        }
    }

    if (addingCity) {
        CityPicker(cities, palette, { addingCity = false }) { city ->
            storeCities(cities + city.name)
            addingCity = false
        }
    }
}

@Composable
private fun ReferenceClock(time: ZonedDateTime, live: Boolean, onNow: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF131C39))) {
        Image(
            painterResource(R.drawable.world_time_hero), contentDescription = null,
            contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(0f to Color(0xD6121936), 0.53f to Color(0x87121936), 1f to Color(0x12121936))
            )
        )
        Column(
            Modifier.fillMaxWidth(0.75f).heightIn(min = 156.dp).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(if (live) "Местное время сейчас" else "Выбранное местное время",
                fontSize = 13.sp, color = Color(0xFFDEE7FF))
            Text(time.format(hourFormatter), fontSize = 51.sp, lineHeight = 55.sp, letterSpacing = (-1.6).sp,
                fontWeight = FontWeight.Bold, color = Color.White, style = clockDigits)
            Text(timeLabel(time), fontSize = 12.sp, color = Color(0xFFDEE7FF))
        }
        if (!live) {
            TextButton(
                onClick = onNow,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    .background(Color(0xC11A2244), RoundedCornerShape(12.dp))
            ) { Text("Сейчас", color = Color.White) }
        }
    }
}

private val clockDigits = TextStyle(fontFeatureSettings = "tnum")

@Composable
private fun CityClock(
    city: ClockCity,
    time: ZonedDateTime,
    reference: ZonedDateTime,
    outline: CountryOutline?,
    onRemove: () -> Unit
) {
    val offsetMinutes = (time.offset.totalSeconds - reference.offset.totalSeconds) / 60
    val dayOffset = ChronoUnit.DAYS.between(reference.toLocalDate(), time.toLocalDate())
    val marker = when (dayOffset) {
        -1L -> " • день раньше"
        0L -> ""
        1L -> " • день позже"
        else -> " • ${if (dayOffset > 0) "+" else "−"}${kotlin.math.abs(dayOffset)} дн."
    }
    val relative = if (offsetMinutes == 0) "Совпадает с местным" else "${formatOffset(offsetMinutes)} к местному"
    val mutedWhite = Color(0xFFDCE7F4)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp))) {
        CountryTimeArtwork(city.countryCode, outline, time.hour !in 7..18, Modifier.matchParentSize())
        Column(
            Modifier.fillMaxWidth(0.64f).heightIn(min = 151.dp).padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(city.name, fontSize = 17.sp, lineHeight = 19.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(city.countryName, fontSize = 12.sp, lineHeight = 14.sp, color = mutedWhite)
            Text(
                time.format(hourFormatter), fontSize = 38.sp, lineHeight = 41.sp, letterSpacing = (-1).sp,
                fontWeight = FontWeight.Bold, color = Color.White, style = clockDigits
            )
            Text(timeLabel(time) + marker, fontSize = 11.sp, lineHeight = 14.sp, color = mutedWhite)
            Text(relative, fontSize = 11.sp, lineHeight = 14.sp, color = mutedWhite)
        }
        TextButton(
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 4.dp)
                .widthIn(min = 44.dp).semantics { contentDescription = "Убрать ${city.name}" },
            contentPadding = PaddingValues(horizontal = 9.dp)
        ) {
            Text("×", fontSize = 21.sp, color = Color.White,
                modifier = Modifier.background(Color(0x770D1428), RoundedCornerShape(10.dp)).padding(horizontal = 7.dp))
        }
    }
}

@Composable
private fun CityPicker(selected: List<String>, palette: WorkshopPalette, onClose: () -> Unit, onAdd: (ClockCity) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val available = remember(query, selected) {
        val needle = query.trim().replace('ё', 'е', ignoreCase = true)
        WorldClockCities.cities.filter {
            it.name !in selected && (it.name.replace('ё', 'е', ignoreCase = true).contains(needle, ignoreCase = true) ||
                it.countryName.replace('ё', 'е', ignoreCase = true).contains(needle, ignoreCase = true) ||
                it.zoneId.id.replace('_', ' ').contains(needle, ignoreCase = true))
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Добавить город") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(
                    query, { query = it }, singleLine = true,
                    label = { Text("Город или страна") }, modifier = Modifier.fillMaxWidth()
                )
                if (available.isEmpty()) {
                    EverydayNote("Нет подходящих городов.", palette)
                } else {
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(available, key = { it.name }) { city ->
                            Column(Modifier.fillMaxWidth().clickable { onAdd(city) }.padding(vertical = 10.dp)) {
                                Text(city.name, color = palette.textPrimary)
                                Text(city.countryName, fontSize = 12.sp, color = palette.textSecondary)
                            }
                            HorizontalDivider(color = palette.border)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Закрыть") } }
    )
}

private fun readCityNames(source: String): List<String> = runCatching {
    val array = JSONArray(source)
    (0 until array.length()).map(array::optString).filter { it in WorldClockCities.byName }.distinct()
}.getOrDefault(WorldClockCities.defaults)

private fun timeLabel(time: ZonedDateTime): String {
    val offset = time.offset.id.replace("Z", "+00:00")
    return "${time.format(clockDateFormatter)} · UTC$offset"
}

private fun formatOffset(minutes: Int): String {
    val absolute = kotlin.math.abs(minutes)
    val hours = absolute / 60
    val remainder = absolute % 60
    val sign = if (minutes > 0) "+" else "−"
    return if (remainder == 0) "$sign$hours ч" else "$sign$hours ч $remainder мин"
}
