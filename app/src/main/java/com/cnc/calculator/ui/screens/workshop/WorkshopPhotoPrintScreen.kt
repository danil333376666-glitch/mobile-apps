package com.cnc.calculator.ui.screens.workshop

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.R
import com.cnc.calculator.data.PrintPhoto
import com.cnc.calculator.data.PrintPhotoFiles
import com.cnc.calculator.logic.PRINT_DPI
import com.cnc.calculator.logic.PrintSize
import com.cnc.calculator.logic.printPlacement
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.min
import kotlin.math.roundToInt

private enum class PaperFormat(val title: String, val size: PrintSize?) {
    PHOTO_10("10×15", PrintSize(100, 150)),
    PHOTO_13("13×18", PrintSize(130, 180)),
    A4("А4", PrintSize(210, 297)),
    CUSTOM("Свой", null)
}

@Composable
internal fun WorkshopPhotoPrintScreen(isDarkTheme: Boolean) {
    val palette = workshopPalette(isDarkTheme)
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var orientedPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    var readyExport by rememberSaveable { mutableStateOf<String?>(null) }
    var format by rememberSaveable { mutableStateOf(PaperFormat.PHOTO_10) }
    var landscape by rememberSaveable { mutableStateOf(false) }
    var fill by rememberSaveable { mutableStateOf(true) }
    var width by rememberSaveable { mutableStateOf("100") }
    var height by rememberSaveable { mutableStateOf("150") }
    var focusX by rememberSaveable { mutableFloatStateOf(0.5f) }
    var focusY by rememberSaveable { mutableFloatStateOf(0.5f) }
    var photo by remember { mutableStateOf<PrintPhoto?>(null) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val openPhoto = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selected = uri.toString()
            focusX = 0.5f
            focusY = 0.5f
            status = null
        }
    }
    val savePhoto = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { destination ->
        val file = readyExport?.let(::File)
        readyExport = null
        if (destination != null && file != null) {
            saving = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        resolver.openOutputStream(destination)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                            ?: throw IOException("Could not save")
                    }
                    status = "Фотография сохранена."
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    status = "Не удалось сохранить фотографию. Выберите другой файл."
                } finally {
                    file.delete()
                    saving = false
                }
            }
        } else {
            file?.delete()
            saving = false
        }
    }

    LaunchedEffect(selected) {
        photo = null
        val source = selected ?: return@LaunchedEffect
        loading = true
        try {
            val decoded = withContext(Dispatchers.IO) { PrintPhotoFiles.preview(resolver, Uri.parse(source)) }
            photo = decoded
            if (orientedPhoto != source) {
                if (format != PaperFormat.CUSTOM) landscape = decoded.width > decoded.height
                orientedPhoto = source
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            status = "Не удалось открыть фотографию. Выберите другой файл."
        } finally {
            loading = false
        }
    }

    val customWidth = width.toIntOrNull()?.takeIf { it in 20..350 }
    val customHeight = height.toIntOrNull()?.takeIf { it in 20..350 }
    val base = format.size
    val paper = when {
        base != null && landscape -> PrintSize(base.heightMm, base.widthMm)
        base != null -> base
        customWidth != null && customHeight != null -> PrintSize(customWidth, customHeight)
        else -> null
    }

    fun exportPhoto() {
        val source = selected ?: return
        val size = paper ?: return
        val exportFill = fill
        val exportX = focusX
        val exportY = focusY
        saving = true
        status = null
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    PrintPhotoFiles.prepare(resolver, Uri.parse(source), context.cacheDir, size, exportFill, exportX, exportY)
                }
                readyExport = file.absolutePath
                savePhoto.launch("фото-${size.widthMm}x${size.heightMm}.jpg")
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                readyExport?.let { File(it).delete() }
                readyExport = null
                status = "Не удалось подготовить JPEG. Попробуйте другое фото или формат."
            } finally {
                saving = false
            }
        }
    }

    EverydayScreen(palette) {
        val current = photo
        if (current != null && paper != null) {
            PrintPreview(current, paper, fill, focusX, focusY) { x, y ->
                focusX = (focusX - x).coerceIn(0f, 1f)
                focusY = (focusY - y).coerceIn(0f, 1f)
            }
            if (fill) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Перетащите фото внутри рамки", color = palette.textSecondary, fontSize = 12.sp,
                        modifier = Modifier.weight(1f).padding(top = 12.dp))
                    TextButton(onClick = { focusX = 0.5f; focusY = 0.5f }) { Text("По центру") }
                }
            }
        } else if (current == null && !loading) {
            Image(painterResource(R.drawable.life_print), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(18.dp)))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { openPhoto.launch(arrayOf("image/*")) }, enabled = !loading && !saving,
                modifier = Modifier.weight(1f)) {
                Text(if (loading) "Открываю фото…" else if (current == null) "Выбрать фото" else "Заменить фото")
            }
            if (current != null) {
                Button(
                    onClick = ::exportPhoto,
                    enabled = paper != null && !saving && readyExport == null,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) { Text(if (saving) "Готовлю JPEG…" else "Сохранить JPEG") }
            }
        }
        status?.let { EverydayNote(it, palette) }

        if (current != null) {
            WsCard(palette) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Формат печати", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                    EverydayOptions(PaperFormat.entries, format, { it.title }, palette) { format = it }
                    if (format == PaperFormat.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WsNumberField("Ширина", width, { width = it }, "мм", palette, Modifier.weight(1f), wholeNumbersOnly = true)
                            WsNumberField("Высота", height, { height = it }, "мм", palette, Modifier.weight(1f), wholeNumbersOnly = true)
                        }
                        if (paper == null) EverydayNote("Введите ширину и высоту от 20 до 350 мм.", palette)
                    } else {
                        EverydayOptions(listOf(false, true), landscape, { if (it) "Горизонтально" else "Вертикально" }, palette) { landscape = it }
                    }
                    EverydayOptions(listOf(true, false), fill, { if (it) "Обрезать" else "С полями" }, palette) { fill = it }
                }
            }
            if (paper != null) {
                val placement = printPlacement(current.width.toFloat(), current.height.toFloat(),
                    paper.widthMm.toFloat(), paper.heightMm.toFloat(), fill, focusX, focusY)
                val sourceDpi = (current.width / placement.width * 25.4f).roundToInt()
                EverydayResult("Качество исходника в этом формате", "$sourceDpi dpi", palette) {
                    WsKeyValueRow("Размер отпечатка", paper.label, palette)
                    WsKeyValueRow("Файл JPEG при $PRINT_DPI dpi", "${paper.widthPx}×${paper.heightPx} px", palette, showDivider = false)
                    if (sourceDpi < 250) EverydayNote("Для более чёткого результата выберите меньший формат или фото крупнее.", palette)
                }
            }
        }
    }
}

@Composable
private fun PrintPreview(
    photo: PrintPhoto,
    paper: PrintSize,
    fill: Boolean,
    focusX: Float,
    focusY: Float,
    onShift: (Float, Float) -> Unit
) {
    val bitmap = remember(photo.bitmap) { photo.bitmap.asImageBitmap() }
    val shift by rememberUpdatedState(onShift)
    Canvas(
        Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF171D29))
            .semantics { contentDescription = "Предпросмотр кадра для печати" }
            .pointerInput(bitmap, paper, fill) {
                if (!fill) return@pointerInput
                detectDragGestures { change, delta ->
                    val frame = printFrame(size.width.toFloat(), size.height.toFloat(), paper)
                    val placement = printPlacement(bitmap.width.toFloat(), bitmap.height.toFloat(),
                        frame.width, frame.height, true, 0.5f, 0.5f)
                    val excessWidth = placement.width - frame.width
                    val excessHeight = placement.height - frame.height
                    change.consume()
                    shift(
                        if (excessWidth > 1f) delta.x / excessWidth else 0f,
                        if (excessHeight > 1f) delta.y / excessHeight else 0f
                    )
                }
            }
    ) {
        val frame = printFrame(size.width, size.height, paper)
        val left = (size.width - frame.width) / 2
        val top = (size.height - frame.height) / 2
        val placement = printPlacement(bitmap.width.toFloat(), bitmap.height.toFloat(), frame.width, frame.height, fill, focusX, focusY)
        drawRect(Color.White, Offset(left, top), frame)
        drawImage(
            bitmap,
            dstOffset = IntOffset((left + placement.left).roundToInt(), (top + placement.top).roundToInt()),
            dstSize = IntSize(placement.width.roundToInt().coerceAtLeast(1), placement.height.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.Medium
        )
        val mask = Color(0xAD101521)
        drawRect(mask, size = Size(size.width, top))
        drawRect(mask, Offset(0f, top + frame.height), Size(size.width, top))
        drawRect(mask, Offset(0f, top), Size(left, frame.height))
        drawRect(mask, Offset(left + frame.width, top), Size(left, frame.height))
        if (fill) {
            val grid = Color.White.copy(alpha = 0.32f)
            for (part in 1..2) {
                val x = left + frame.width * part / 3
                val y = top + frame.height * part / 3
                drawLine(grid, Offset(x, top), Offset(x, top + frame.height), 1.dp.toPx())
                drawLine(grid, Offset(left, y), Offset(left + frame.width, y), 1.dp.toPx())
            }
        }
        drawRect(Color.White, Offset(left, top), frame, style = Stroke(1.5.dp.toPx()))
    }
}

private fun printFrame(width: Float, height: Float, paper: PrintSize): Size {
    val scale = min(width * 0.90f / paper.widthMm, height * 0.86f / paper.heightMm)
    return Size(paper.widthMm * scale, paper.heightMm * scale)
}
