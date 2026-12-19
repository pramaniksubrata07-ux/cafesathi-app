package com.example.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.PassportLayout
import com.example.data.ResizePreset
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class LoadedSourceImage(
    val uri: Uri,
    val fileName: String,
    val originalBytes: Long,
    val originalWidth: Int,
    val originalHeight: Int,
    val bitmap: Bitmap
)

data class CompressedImageResult(
    val jpegBytes: ByteArray,
    val previewBitmap: Bitmap,
    val sizeBytes: Int,
    val width: Int,
    val height: Int,
    val qualityUsed: Int,
    val meetsTarget: Boolean
) {
    val sizeKb: Double get() = sizeBytes / 1024.0
}

data class PassportSheetResult(
    val jpegBytes: ByteArray,
    val previewBitmap: Bitmap,
    val widthPx: Int,
    val heightPx: Int,
    val sizeBytes: Int,
    val photoCount: Int
) {
    val sizeKb: Double get() = sizeBytes / 1024.0
}

sealed interface SaveResult {
    data class Saved(val locationLabel: String) : SaveResult
    data object NeedsSafFallback : SaveResult
    data class Error(val message: String) : SaveResult
}

object ImageProcessor {

    fun loadImageFromUri(context: Context, uri: Uri, maxDimension: Int = 1800): LoadedSourceImage {
        val resolver = context.contentResolver
        var fileName = "image.jpg"
        var fileSize = 0L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        fileName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        fileSize = cursor.getLong(sizeIdx)
                    }
                }
            }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw IllegalStateException("Could not open selected image")

        val rawW = bounds.outWidth.coerceAtLeast(1)
        val rawH = bounds.outHeight.coerceAtLeast(1)

        var inSampleSize = 1
        val largest = max(rawW, rawH)
        while (largest / inSampleSize > maxDimension * 1.5) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: throw IllegalStateException("Could not decode image")

        val rotation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        val oriented = if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        // If OpenableColumns.SIZE was missing, approximate via raw stream count
        if (fileSize <= 0L) {
            fileSize = runCatching {
                resolver.openInputStream(uri)?.use { it.readBytes().size.toLong() } ?: 0L
            }.getOrDefault(0L)
        }

        return LoadedSourceImage(
            uri = uri,
            fileName = fileName,
            originalBytes = fileSize,
            originalWidth = if (rotation == 90f || rotation == 270f) rawH else rawW,
            originalHeight = if (rotation == 90f || rotation == 270f) rawW else rawH,
            bitmap = oriented
        )
    }

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        val normalized = ((degrees % 360f) + 360f) % 360f
        if (normalized == 0f) return source
        val matrix = Matrix().apply { postRotate(normalized) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun compressForPreset(
        source: Bitmap,
        rotationDegrees: Int,
        preset: ResizePreset,
        customMinKb: Int,
        customMaxKb: Int,
        enhanceContrast: Boolean,
        cropToPresetAspect: Boolean
    ): CompressedImageResult {
        val minKb = if (preset == ResizePreset.CUSTOM) customMinKb.coerceAtLeast(5) else preset.minKb
        val maxKb = if (preset == ResizePreset.CUSTOM) customMaxKb.coerceAtLeast(minKb + 2) else preset.maxKb

        val rotated = if (rotationDegrees % 360 != 0) {
            rotateBitmap(source, rotationDegrees.toFloat())
        } else {
            source
        }

        val targetW = if (preset == ResizePreset.CUSTOM) {
            min(rotated.width, 1200)
        } else {
            preset.targetWidth ?: rotated.width
        }
        val targetH = if (preset == ResizePreset.CUSTOM) {
            ((rotated.height.toFloat() / rotated.width.toFloat()) * targetW).roundToInt().coerceAtLeast(1)
        } else {
            preset.targetHeight ?: rotated.height
        }

        var working = renderToWhiteCanvas(
            source = rotated,
            targetWidth = targetW,
            targetHeight = targetH,
            centerCrop = cropToPresetAspect && preset != ResizePreset.CUSTOM,
            enhanceSignature = enhanceContrast && preset.isSignature,
            brightnessBoost = if (enhanceContrast && !preset.isSignature) 14f else 0f
        )

        val minBytes = minKb * 1024
        val maxBytes = maxKb * 1024

        var bestBytes = ByteArray(0)
        var bestQuality = 85

        // Try binary search across quality, and scale down if even low quality exceeds maxBytes
        var attempt = 0
        while (attempt < 6) {
            var low = 10
            var high = 100
            var candidateBytes: ByteArray? = null
            var candidateQuality = 10

            while (low <= high) {
                val mid = (low + high) / 2
                val encoded = encodeJpeg(working, mid)
                if (encoded.size <= maxBytes) {
                    candidateBytes = encoded
                    candidateQuality = mid
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }

            if (candidateBytes != null) {
                bestBytes = candidateBytes
                bestQuality = candidateQuality
                // If we landed comfortably inside [minBytes, maxBytes], stop!
                if (bestBytes.size >= minBytes || attempt >= 2) break
                // If below minBytes on custom/small photo, upscale slightly once so we get better sharpness
                if (working.width < 1400 && working.height < 1400 && preset == ResizePreset.CUSTOM) {
                    val upscaled = Bitmap.createScaledBitmap(
                        working,
                        (working.width * 1.25f).roundToInt(),
                        (working.height * 1.25f).roundToInt(),
                        true
                    )
                    if (upscaled !== working) working.recycle()
                    working = upscaled
                    attempt++
                    continue
                }
                break
            } else {
                // Even quality 10 exceeded maxBytes; scale down dimensions by 20%
                val encodedMin = encodeJpeg(working, 10)
                bestBytes = encodedMin
                bestQuality = 10
                val nextW = (working.width * 0.8f).roundToInt().coerceAtLeast(100)
                val nextH = (working.height * 0.8f).roundToInt().coerceAtLeast(80)
                if (nextW == working.width && nextH == working.height) break
                val scaled = Bitmap.createScaledBitmap(working, nextW, nextH, true)
                if (scaled !== working) working.recycle()
                working = scaled
                attempt++
            }
        }

        if (rotated !== source) {
            rotated.recycle()
        }

        val finalBitmap = BitmapFactory.decodeByteArray(bestBytes, 0, bestBytes.size) ?: working
        val meetsTarget = bestBytes.size in minBytes..maxBytes ||
            (bestBytes.size <= maxBytes && preset.minKb <= 10)

        return CompressedImageResult(
            jpegBytes = bestBytes,
            previewBitmap = finalBitmap,
            sizeBytes = bestBytes.size,
            width = finalBitmap.width,
            height = finalBitmap.height,
            qualityUsed = bestQuality,
            meetsTarget = bestBytes.size <= maxBytes && bestBytes.size >= (minBytes * 0.85).toInt()
        )
    }

    fun generatePassportSheet(
        source: Bitmap,
        layout: PassportLayout,
        addBlackBorder: Boolean,
        addCutGuides: Boolean,
        brightnessBoost: Float,
        forPreviewOnly: Boolean = false
    ): PassportSheetResult {
        val scale = if (forPreviewOnly) {
            min(1f, 960f / max(layout.sheetWidthPx, layout.sheetHeightPx).toFloat())
        } else {
            1f
        }

        val sheetW = (layout.sheetWidthPx * scale).roundToInt().coerceAtLeast(300)
        val sheetH = (layout.sheetHeightPx * scale).roundToInt().coerceAtLeast(300)
        val output = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)

        val outerMarginX = (sheetW * 0.04f)
        val outerMarginY = (sheetH * 0.045f)
        val gapX = (sheetW * 0.024f)
        val gapY = (sheetH * 0.024f)

        val availW = sheetW - outerMarginX * 2 - gapX * (layout.cols - 1)
        val availH = sheetH - outerMarginY * 2 - gapY * (layout.rows - 1)

        // Standard Indian passport photo aspect ratio: 3.5cm x 4.5cm = 0.7778
        val passportRatio = 3.5f / 4.5f
        val maxCellW = availW / layout.cols
        val maxCellH = availH / layout.rows

        val cellW: Float
        val cellH: Float
        if (maxCellW / maxCellH > passportRatio) {
            cellH = maxCellH
            cellW = cellH * passportRatio
        } else {
            cellW = maxCellW
            cellH = cellW / passportRatio
        }

        val totalGridW = cellW * layout.cols + gapX * (layout.cols - 1)
        val totalGridH = cellH * layout.rows + gapY * (layout.rows - 1)
        val startX = (sheetW - totalGridW) / 2f
        val startY = (sheetH - totalGridH) / 2f

        val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (brightnessBoost != 0f) {
                colorFilter = ColorMatrixColorFilter(createBrightnessContrastMatrix(brightnessBoost, 1.04f))
            }
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#0F172A")
            strokeWidth = max(1.5f, 3.5f * scale)
        }

        val cutGuidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#94A3B8")
            strokeWidth = max(1f, 2f * scale)
            pathEffect = DashPathEffect(floatArrayOf(12f * scale, 10f * scale), 0f)
        }

        val srcRect = calculateCenterCropSrcRect(source.width, source.height, cellW / cellH)

        // Draw subtle cut guide lines along gaps
        if (addCutGuides) {
            for (c in 1 until layout.cols) {
                val x = startX + c * cellW + (c - 0.5f) * gapX
                canvas.drawLine(x, outerMarginY * 0.4f, x, sheetH - outerMarginY * 0.4f, cutGuidePaint)
            }
            for (r in 1 until layout.rows) {
                val y = startY + r * cellH + (r - 0.5f) * gapY
                canvas.drawLine(outerMarginX * 0.4f, y, sheetW - outerMarginX * 0.4f, y, cutGuidePaint)
            }
        }

        // Draw passport photos
        for (r in 0 until layout.rows) {
            for (c in 0 until layout.cols) {
                val left = startX + c * (cellW + gapX)
                val top = startY + r * (cellH + gapY)
                val dst = RectF(left, top, left + cellW, top + cellH)
                canvas.drawBitmap(source, srcRect, dst, photoPaint)
                if (addBlackBorder) {
                    canvas.drawRect(dst, borderPaint)
                }
            }
        }

        val quality = if (forPreviewOnly) 85 else 95
        val bytes = encodeJpeg(output, quality)

        return PassportSheetResult(
            jpegBytes = bytes,
            previewBitmap = output,
            widthPx = layout.sheetWidthPx,
            heightPx = layout.sheetHeightPx,
            sizeBytes = bytes.size,
            photoCount = layout.cols * layout.rows
        )
    }

    private fun renderToWhiteCanvas(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        centerCrop: Boolean,
        enhanceSignature: Boolean,
        brightnessBoost: Float
    ): Bitmap {
        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (enhanceSignature) {
            // High-contrast grayscale-ish punch so ink pops against bright white paper
            val matrix = ColorMatrix().apply {
                setSaturation(0.15f)
                postConcat(createBrightnessContrastMatrix(22f, 1.55f))
            }
            paint.colorFilter = ColorMatrixColorFilter(matrix)
        } else if (brightnessBoost != 0f) {
            paint.colorFilter = ColorMatrixColorFilter(createBrightnessContrastMatrix(brightnessBoost, 1.06f))
        }

        val targetRatio = targetWidth.toFloat() / targetHeight.toFloat()
        if (centerCrop) {
            val srcRect = calculateCenterCropSrcRect(source.width, source.height, targetRatio)
            val dstRect = RectF(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat())
            canvas.drawBitmap(source, srcRect, dstRect, paint)
        } else {
            val srcRatio = source.width.toFloat() / source.height.toFloat()
            val drawW: Float
            val drawH: Float
            if (srcRatio > targetRatio) {
                drawW = targetWidth.toFloat()
                drawH = drawW / srcRatio
            } else {
                drawH = targetHeight.toFloat()
                drawW = drawH * srcRatio
            }
            val left = (targetWidth - drawW) / 2f
            val top = (targetHeight - drawH) / 2f
            val dstRect = RectF(left, top, left + drawW, top + drawH)
            canvas.drawBitmap(source, null, dstRect, paint)
        }
        return output
    }

    private fun calculateCenterCropSrcRect(srcW: Int, srcH: Int, targetRatio: Float): Rect {
        val srcRatio = srcW.toFloat() / srcH.toFloat()
        return if (srcRatio > targetRatio) {
            val cropW = (srcH * targetRatio).roundToInt()
            val left = ((srcW - cropW) / 2f).roundToInt()
            Rect(left, 0, left + cropW, srcH)
        } else {
            val cropH = (srcW / targetRatio).roundToInt()
            // Bias slightly toward top so heads/faces aren't cropped off
            val top = ((srcH - cropH) * 0.25f).roundToInt().coerceAtLeast(0)
            Rect(0, top, srcW, (top + cropH).coerceAtMost(srcH))
        }
    }

    private fun createBrightnessContrastMatrix(brightness: Float, contrast: Float): ColorMatrix {
        val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
        return ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    private fun encodeJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(5, 100), out)
        return out.toByteArray()
    }

    fun saveJpegToGallery(context: Context, jpegBytes: ByteArray, fileName: String): SaveResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return SaveResult.NeedsSafFallback
        }
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CafeSathi")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return SaveResult.Error("Could not create output file in Gallery")
            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(jpegBytes)
                stream.flush()
            } ?: return SaveResult.Error("Could not write image data")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            SaveResult.Saved("Pictures/CafeSathi/$fileName")
        }.getOrElse { err ->
            SaveResult.Error(err.localizedMessage ?: "Failed to save image")
        }
    }

    fun shareJpeg(context: Context, jpegBytes: ByteArray, fileName: String, title: String) {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportsDir, fileName)
        FileOutputStream(file).use {
            it.write(jpegBytes)
            it.flush()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openWhatsAppUpdate(
        context: Context,
        phoneRaw: String,
        customerName: String,
        serviceName: String,
        status: String,
        dueAmount: Double,
        tokenNo: Int = 0,
        template: com.example.data.WhatsAppTemplate = if (status == "Completed") {
            com.example.data.WhatsAppTemplate.READY
        } else {
            com.example.data.WhatsAppTemplate.FORM_SUBMITTED
        },
        shopName: String = "CafeSathi Partner Desk"
    ): Boolean {
        val digits = phoneRaw.filter { it.isDigit() }
        val indianNumber = when {
            digits.length == 10 -> "91$digits"
            digits.length == 12 && digits.startsWith("91") -> digits
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            else -> return false
        }

        val tokenPrefix = if (tokenNo > 0) "Token #$tokenNo • " else ""
        val message = when (template) {
            com.example.data.WhatsAppTemplate.FORM_SUBMITTED -> """
                নমস্কার $customerName,
                $tokenPrefix$serviceName — আপনার ফর্মটি সফলভাবে সাবমিট হয়েছে (Form Submitted ✅)।
                বকেয়া পরিমাণ: ₹${formatMoney(dueAmount)}
                ধন্যবাদ!
                - $shopName
            """.trimIndent()

            com.example.data.WhatsAppTemplate.DOC_MISSING -> """
                নমস্কার $customerName,
                $tokenPrefix$serviceName — আপনার আবেদনের জন্য কিছু ডকুমেন্ট বাকি আছে (Document Missing ⚠️)। অনুগ্রহ করে দ্রুত পাঠান বা দোকানে যোগাযোগ করুন।
                - $shopName
            """.trimIndent()

            com.example.data.WhatsAppTemplate.PAYMENT_DUE -> """
                নমস্কার $customerName,
                $tokenPrefix$serviceName — আপনার বকেয়া পেমেন্ট: ₹${formatMoney(dueAmount)} (Payment Due 🔔)। অনুগ্রহ করে সুবিধামতো পরিশোধ করুন।
                - $shopName
            """.trimIndent()

            com.example.data.WhatsAppTemplate.READY -> """
                নমস্কার $customerName,
                $tokenPrefix$serviceName — আপনার অ্যাডমিট কার্ড / প্রিন্ট কপি তৈরি আছে (Ready ✅)। অনুগ্রহ করে সংগ্রহ করুন।
                ${if (dueAmount > 0.0) "বকেয়া: ₹${formatMoney(dueAmount)}" else "পেমেন্ট: সম্পূর্ণ পরিশোধিত ✅"}
                - $shopName
            """.trimIndent()
        }

        val encoded = Uri.encode(message)
        val uri = Uri.parse("https://wa.me/$indianNumber?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openExternalUrl(context: Context, rawUrl: String): Boolean {
        val safeUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun formatMoney(amount: Double): String {
        return if (amount % 1.0 == 0.0) {
            amount.toLong().toString()
        } else {
            String.format("%.2f", amount)
        }
    }

    fun formatKb(bytes: Long): String {
        val kb = bytes / 1024.0
        return if (kb >= 1024.0) {
            String.format("%.2f MB", kb / 1024.0)
        } else {
            String.format("%.1f KB", kb)
        }
    }
}
