package com.cnc.calculator.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import com.cnc.calculator.logic.PRINT_DPI
import com.cnc.calculator.logic.PrintSize
import com.cnc.calculator.logic.printPlacement
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal data class PrintPhoto(val bitmap: Bitmap, val width: Int, val height: Int)

internal object PrintPhotoFiles {
    fun preview(resolver: ContentResolver, uri: Uri): PrintPhoto = decode(resolver, uri, 1500, 2_250_000)

    fun prepare(
        resolver: ContentResolver,
        uri: Uri,
        cache: File,
        paper: PrintSize,
        fill: Boolean,
        focusX: Float,
        focusY: Float
    ): File {
        val source = decode(resolver, uri, 6000, 11_000_000).bitmap
        val file = File.createTempFile("photo-print-", ".jpg", cache)
        try {
            val bitmap = Bitmap.createBitmap(paper.widthPx, paper.heightPx, Bitmap.Config.ARGB_8888)
            try {
                val frame = printPlacement(
                    source.width.toFloat(), source.height.toFloat(), bitmap.width.toFloat(), bitmap.height.toFloat(),
                    fill, focusX, focusY
                )
                Canvas(bitmap).apply {
                    drawColor(Color.WHITE)
                    drawBitmap(source, null, RectF(frame.left, frame.top, frame.left + frame.width, frame.top + frame.height),
                        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                }
                file.outputStream().use {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 96, it)) throw IOException("JPEG encoder failed")
                }
            } finally {
                bitmap.recycle()
            }
            ExifInterface(file.absolutePath).apply {
                setAttribute(ExifInterface.TAG_X_RESOLUTION, "$PRINT_DPI/1")
                setAttribute(ExifInterface.TAG_Y_RESOLUTION, "$PRINT_DPI/1")
                setAttribute(ExifInterface.TAG_RESOLUTION_UNIT, "2")
                saveAttributes()
            }
            writeJfifDensity(file)
            return file
        } catch (error: Exception) {
            file.delete()
            throw error
        } finally {
            source.recycle()
        }
    }

    private fun decode(resolver: ContentResolver, uri: Uri, maxEdge: Int, maxPixels: Int): PrintPhoto {
        if (Build.VERSION.SDK_INT >= 28) return decodeModern(resolver, uri, maxEdge, maxPixels)
        return decodeLegacy(resolver, uri, maxEdge, maxPixels)
    }

    @RequiresApi(28)
    private fun decodeModern(resolver: ContentResolver, uri: Uri, maxEdge: Int, maxPixels: Int): PrintPhoto {
        var width = 0
        var height = 0
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            width = info.size.width
            height = info.size.height
            val scale = decodeScale(width, height, maxEdge, maxPixels)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            if (scale < 1.0) {
                decoder.setTargetSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
            }
        }
        return PrintPhoto(bitmap, width, height)
    }

    private fun decodeLegacy(resolver: ContentResolver, uri: Uri, maxEdge: Int, maxPixels: Int): PrintPhoto {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) throw IOException("Image has invalid dimensions")
        val scale = decodeScale(width, height, maxEdge, maxPixels)
        var sample = 1
        while (sample * scale < 1.0) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Image could not be decoded")
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
        }.getOrNull()
        val matrix = Matrix().apply {
            when (orientation) {
                2 -> setScale(-1f, 1f)
                3 -> setRotate(180f)
                4 -> setScale(1f, -1f)
                5 -> { setRotate(90f); postScale(-1f, 1f) }
                6 -> setRotate(90f)
                7 -> { setRotate(-90f); postScale(-1f, 1f) }
                8 -> setRotate(-90f)
            }
        }
        val bitmap = if (matrix.isIdentity) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (bitmap !== raw) raw.recycle()
        return if (orientation != null && orientation in 5..8) PrintPhoto(bitmap, height, width) else PrintPhoto(bitmap, width, height)
    }

    private fun decodeScale(width: Int, height: Int, maxEdge: Int, maxPixels: Int): Double =
        min(1.0, min(maxEdge.toDouble() / max(width, height), sqrt(maxPixels / (width.toDouble() * height))))

    private fun writeJfifDensity(file: File) {
        RandomAccessFile(file, "rw").use { jpeg ->
            if (jpeg.readUnsignedShort() != 0xFFD8) return
            while (jpeg.filePointer + 4 <= jpeg.length()) {
                val marker = jpeg.readUnsignedShort()
                if (marker == 0xFFDA || marker == 0xFFD9) return
                val length = jpeg.readUnsignedShort()
                val payload = jpeg.filePointer
                val next = payload + length - 2
                if (length < 2 || next > jpeg.length()) return
                if (marker == 0xFFE0 && length >= 16 && jpeg.readInt() == 0x4A464946 && jpeg.readByte() == 0.toByte()) {
                    // Some print tools use JFIF density instead of EXIF resolution.
                    jpeg.seek(payload + 7)
                    jpeg.writeByte(1)
                    jpeg.writeShort(PRINT_DPI)
                    jpeg.writeShort(PRINT_DPI)
                    return
                }
                jpeg.seek(next)
            }
        }
    }
}
