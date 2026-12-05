package com.cnc.calculator.ui.screens.workshop

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.cnc.calculator.R
import org.json.JSONObject
import kotlin.math.min

internal data class CountryOutline(val width: Int, val height: Int, val rings: List<IntArray>)

internal fun loadCountryOutlines(context: Context): Map<String, CountryOutline> {
    val data = context.resources.openRawResource(R.raw.world_time_country_shapes).bufferedReader().use { it.readText() }
    val countries = JSONObject(data).getJSONObject("countries")
    return countries.keys().asSequence().associateWith { key ->
        val entry = countries.getJSONArray(key)
        val rings = (2 until entry.length()).map { index ->
            val ring = entry.getJSONArray(index)
            IntArray(ring.length()) { ring.getInt(it) }
        }
        CountryOutline(entry.getInt(0), entry.getInt(1), rings)
    }
}

private data class CityArtworkColors(val background: Color, val horizon: Color, val land: Color, val light: Color)

private val cityPalettes = listOf(
    CityArtworkColors(Color(0xFF112E46), Color(0xFF296485), Color(0xFF6A9EAE), Color(0xFFA8DEDE)),
    CityArtworkColors(Color(0xFF2D244F), Color(0xFF624378), Color(0xFF9078B0), Color(0xFFD8B6E9)),
    CityArtworkColors(Color(0xFF133C3B), Color(0xFF2A7368), Color(0xFF73A78D), Color(0xFFC9DC92)),
    CityArtworkColors(Color(0xFF33273A), Color(0xFF834F55), Color(0xFFB47879), Color(0xFFF4BB9F)),
    CityArtworkColors(Color(0xFF202F58), Color(0xFF475B9E), Color(0xFF8092C4), Color(0xFFBCDBF8)),
    CityArtworkColors(Color(0xFF3A2D35), Color(0xFF8A6655), Color(0xFFBE9872), Color(0xFFF9D7A6))
)

private fun cityColors(countryCode: String): CityArtworkColors {
    val index = when (countryCode) {
        "RU" -> 0
        "GB" -> 1
        "US" -> 4
        "JP" -> 3
        else -> (countryCode.hashCode() and Int.MAX_VALUE) % cityPalettes.size
    }
    return cityPalettes[index]
}

@Composable
internal fun CountryTimeArtwork(countryCode: String, outline: CountryOutline?, evening: Boolean, modifier: Modifier) {
    val palette = remember(countryCode) { cityColors(countryCode) }
    val country = remember(outline) {
        outline?.let {
            Path().apply {
                for (ring in it.rings) {
                    moveTo(ring[0].toFloat(), ring[1].toFloat())
                    for (index in 2 until ring.size step 2) {
                        lineTo(ring[index].toFloat(), ring[index + 1].toFloat())
                    }
                    close()
                }
            }
        }
    }

    Canvas(modifier) {
        val lightCenter = Offset(size.width * 0.83f, size.height * 0.42f)
        val horizon = if (evening) palette.horizon.copy(alpha = 0.58f) else palette.horizon
        drawRect(Brush.horizontalGradient(listOf(palette.background, palette.background, horizon)))
        drawCircle(
            brush = Brush.radialGradient(listOf(palette.light.copy(alpha = if (evening) 0.18f else 0.31f), Color.Transparent),
                center = lightCenter, radius = size.height),
            radius = size.height,
            center = lightCenter
        )

        val line = palette.light.copy(alpha = 0.16f)
        val grid = 25.dp.toPx()
        var x = size.width % grid
        while (x <= size.width) {
            drawLine(line, Offset(x, 0f), Offset(x, size.height), 0.65.dp.toPx())
            x += grid
        }
        var y = size.height % grid
        while (y <= size.height) {
            drawLine(line, Offset(0f, y), Offset(size.width, y), 0.65.dp.toPx())
            y += grid
        }
        drawCircle(line, radius = size.height * 0.43f, center = lightCenter, style = Stroke(1.dp.toPx()))
        drawCircle(line, radius = size.height * 0.63f, center = lightCenter, style = Stroke(1.dp.toPx()))

        val sun = Offset(size.width * 0.64f, size.height * 0.22f)
        val radius = 8.dp.toPx()
        drawCircle(palette.light.copy(alpha = 0.66f), radius, sun)
        if (evening) drawCircle(palette.background, radius * 0.83f, sun + Offset(radius * 0.39f, -radius * 0.35f))

        if (country != null && outline != null) {
            val factor = min(size.width * 0.48f / outline.width, size.height * 0.76f / outline.height)
            val shiftX = size.width * 0.76f - outline.width * factor / 2
            val shiftY = (size.height - outline.height * factor) / 2
            translate(shiftX, shiftY) {
                scale(factor, pivot = Offset.Zero) {
                    translate(4.dp.toPx() / factor, 6.dp.toPx() / factor) {
                        drawPath(country, color = Color(0x990B1224))
                    }
                    drawPath(country, Brush.verticalGradient(
                        listOf(palette.light.copy(alpha = 0.9f), palette.land),
                        startY = 0f, endY = outline.height.toFloat()
                    ))
                    drawPath(country, palette.light, style = Stroke(1.dp.toPx() / factor))
                }
            }
        }
        drawRect(Brush.horizontalGradient(
            0f to palette.background,
            0.36f to palette.background.copy(alpha = 0.93f),
            0.69f to palette.background.copy(alpha = 0f),
            1f to palette.background.copy(alpha = 0f)
        ))
    }
}
