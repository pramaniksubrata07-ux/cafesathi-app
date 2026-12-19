package com.example.utils

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.CustomerEntry
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PdfResult(
    val bytes: ByteArray,
    val pageCount: Int,
    val fileName: String
) {
    val sizeKb: Double get() = bytes.size / 1024.0
}

enum class PosterTheme(val label: String, val startColor: Int, val endColor: Int, val accentColor: Int) {
    ROYAL_BLUE("Royal Blue", Color.parseColor("#1E3A8A"), Color.parseColor("#2563EB"), Color.parseColor("#FDE047")),
    EMERALD("Emerald Seva", Color.parseColor("#064E3B"), Color.parseColor("#059669"), Color.parseColor("#FEF08A")),
    DEEP_SLATE("Modern Dark", Color.parseColor("#0F172A"), Color.parseColor("#334155"), Color.parseColor("#38BDF8"))
}

object PdfAndPrintToolkit {

    private fun copyUriToTempFile(context: Context, uri: Uri, tag: String): File {
        val tempFile = File(context.cacheDir, "tmp_${tag}_${System.nanoTime()}.pdf")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Could not read selected PDF")
        return tempFile
    }

    fun countPdfPages(context: Context, uri: Uri): Int {
        val temp = copyUriToTempFile(context, uri, "count")
        return try {
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        } finally {
            temp.delete()
        }
    }

    fun mergePdfs(context: Context, uris: List<Uri>): PdfResult {
        require(uris.size >= 2) { "Select at least 2 PDF files to merge" }
        val doc = PdfDocument()
        var globalPageNum = 1
        try {
            for (uri in uris) {
                val temp = copyUriToTempFile(context, uri, "merge")
                try {
                    ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            for (i in 0 until renderer.pageCount) {
                                renderer.openPage(i).use { page ->
                                    val w = (page.width * 2).coerceAtLeast(595)
                                    val h = (page.height * 2).coerceAtLeast(842)
                                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                    val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, globalPageNum++).create()
                                    val outPage = doc.startPage(pageInfo)
                                    outPage.canvas.drawBitmap(bmp, null, RectF(0f, 0f, page.width.toFloat(), page.height.toFloat()), null)
                                    doc.finishPage(outPage)
                                    bmp.recycle()
                                }
                            }
                        }
                    }
                } finally {
                    temp.delete()
                }
            }
            val out = ByteArrayOutputStream()
            doc.writeTo(out)
            return PdfResult(out.toByteArray(), globalPageNum - 1, "cafesathi_merged_${System.currentTimeMillis() / 1000}.pdf")
        } finally {
            doc.close()
        }
    }

    fun splitPdfRange(context: Context, uri: Uri, fromPage1Based: Int, toPage1Based: Int): PdfResult {
        val temp = copyUriToTempFile(context, uri, "split")
        val doc = PdfDocument()
        var outNum = 1
        try {
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val startIdx = (fromPage1Based - 1).coerceIn(0, renderer.pageCount - 1)
                    val endIdx = (toPage1Based - 1).coerceIn(startIdx, renderer.pageCount - 1)
                    for (i in startIdx..endIdx) {
                        renderer.openPage(i).use { page ->
                            val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, outNum++).create()
                            val outPage = doc.startPage(pageInfo)
                            outPage.canvas.drawBitmap(bmp, null, RectF(0f, 0f, page.width.toFloat(), page.height.toFloat()), null)
                            doc.finishPage(outPage)
                            bmp.recycle()
                        }
                    }
                }
            }
            val out = ByteArrayOutputStream()
            doc.writeTo(out)
            return PdfResult(out.toByteArray(), outNum - 1, "cafesathi_split_${fromPage1Based}_to_${toPage1Based}.pdf")
        } finally {
            doc.close()
            temp.delete()
        }
    }

    fun compressPdfToTargetKb(context: Context, uri: Uri, targetKb: Int): PdfResult {
        val temp = copyUriToTempFile(context, uri, "compress")
        val targetBytes = targetKb.coerceIn(40, 2000) * 1024
        try {
            var bestBytes = ByteArray(0)
            var totalPages = 0
            val scales = listOf(1.3f, 1.0f, 0.78f, 0.6f)
            val qualities = listOf(68, 48, 34, 24)

            for (attempt in scales.indices) {
                val scale = scales[attempt]
                val quality = qualities[attempt]
                val doc = PdfDocument()
                try {
                    ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            totalPages = renderer.pageCount
                            for (i in 0 until renderer.pageCount) {
                                renderer.openPage(i).use { page ->
                                    val rw = (page.width * scale).roundToInt().coerceAtLeast(320)
                                    val rh = (page.height * scale).roundToInt().coerceAtLeast(320)
                                    val bmp = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                    // Re-encode through JPEG to achieve dramatic size drop
                                    val jpegStream = ByteArrayOutputStream()
                                    bmp.compress(Bitmap.CompressFormat.JPEG, quality, jpegStream)
                                    bmp.recycle()
                                    val jpegBytes = jpegStream.toByteArray()
                                    val compressedBmp = android.graphics.BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)

                                    val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                                    val outPage = doc.startPage(pageInfo)
                                    if (compressedBmp != null) {
                                        outPage.canvas.drawBitmap(
                                            compressedBmp,
                                            null,
                                            RectF(0f, 0f, page.width.toFloat(), page.height.toFloat()),
                                            null
                                        )
                                        compressedBmp.recycle()
                                    }
                                    doc.finishPage(outPage)
                                }
                            }
                        }
                    }
                    val out = ByteArrayOutputStream()
                    doc.writeTo(out)
                    bestBytes = out.toByteArray()
                    if (bestBytes.size <= targetBytes) break
                } finally {
                    doc.close()
                }
            }
            return PdfResult(bestBytes, totalPages, "cafesathi_compressed_${targetKb}kb.pdf")
        } finally {
            temp.delete()
        }
    }

    fun rotateAndReorderPdf(
        context: Context,
        uri: Uri,
        rotationDegrees: Int,
        reverseOrder: Boolean
    ): PdfResult {
        val temp = copyUriToTempFile(context, uri, "rotate")
        val doc = PdfDocument()
        var outNum = 1
        try {
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val indices = if (reverseOrder) {
                        (renderer.pageCount - 1 downTo 0).toList()
                    } else {
                        (0 until renderer.pageCount).toList()
                    }
                    val normRot = ((rotationDegrees % 360) + 360) % 360
                    for (i in indices) {
                        renderer.openPage(i).use { page ->
                            val raw = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                            raw.eraseColor(Color.WHITE)
                            page.render(raw, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val finalBmp = if (normRot != 0) {
                                val matrix = Matrix().apply { postRotate(normRot.toFloat()) }
                                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                                    if (it !== raw) raw.recycle()
                                }
                            } else raw

                            val outW = if (normRot == 90 || normRot == 270) page.height else page.width
                            val outH = if (normRot == 90 || normRot == 270) page.width else page.height
                            val pageInfo = PdfDocument.PageInfo.Builder(outW, outH, outNum++).create()
                            val outPage = doc.startPage(pageInfo)
                            outPage.canvas.drawBitmap(finalBmp, null, RectF(0f, 0f, outW.toFloat(), outH.toFloat()), null)
                            doc.finishPage(outPage)
                            finalBmp.recycle()
                        }
                    }
                }
            }
            val out = ByteArrayOutputStream()
            doc.writeTo(out)
            return PdfResult(out.toByteArray(), outNum - 1, "cafesathi_edited_${System.currentTimeMillis() / 1000}.pdf")
        } finally {
            doc.close()
            temp.delete()
        }
    }

    fun savePdfToDownloads(context: Context, pdfBytes: ByteArray, fileName: String): SaveResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return SaveResult.NeedsSafFallback
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/CafeSathi")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return SaveResult.Error("Could not create PDF in Downloads")
            resolver.openOutputStream(uri)?.use {
                it.write(pdfBytes)
                it.flush()
            } ?: return SaveResult.Error("Failed writing PDF bytes")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            SaveResult.Saved("Downloads/CafeSathi/$fileName")
        }.getOrElse { SaveResult.Error(it.localizedMessage ?: "PDF save failed") }
    }

    fun shareFile(context: Context, bytes: ByteArray, fileName: String, mimeType: String, title: String) {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportsDir, fileName)
        FileOutputStream(file).use {
            it.write(bytes)
            it.flush()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    // --- PVC / ID Card Print Layout (A4 300 DPI, CR80 exact ratio: 85.6mm x 53.98mm) ---
    fun generatePvcIdSheet(
        frontBitmap: Bitmap?,
        backBitmap: Bitmap?,
        cardTypeLabel: String,
        copies: Int,
        addCutMarks: Boolean,
        forPreviewOnly: Boolean = false
    ): PassportSheetResult {
        val fullW = 2480
        val fullH = 3508
        val scale = if (forPreviewOnly) 0.38f else 1f
        val w = (fullW * scale).roundToInt()
        val h = (fullH * scale).roundToInt()

        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)

        // Exact CR80 card size at 300 DPI: 1011 x 638 px
        val cardW = (1011 * scale)
        val cardH = (638 * scale)
        val gapX = 110 * scale
        val gapY = 120 * scale
        val startX = (w - (cardW * 2 + gapX)) / 2f
        val startY = 230 * scale

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 36f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 26f * scale
            textAlign = Paint.Align.CENTER
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#0F172A")
            strokeWidth = max(1.2f, 3f * scale)
        }
        val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#94A3B8")
            strokeWidth = max(1f, 2f * scale)
            pathEffect = DashPathEffect(floatArrayOf(14f * scale, 10f * scale), 0f)
        }
        val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
        }

        canvas.drawText("$cardTypeLabel — A4 Print Layout (CR80 • 85.6×54mm)", w / 2f, 115f * scale, headerPaint)
        canvas.drawText("FRONT", startX + cardW / 2f, startY - 26f * scale, labelPaint)
        canvas.drawText("BACK", startX + cardW + gapX + cardW / 2f, startY - 26f * scale, labelPaint)

        val safeCopies = copies.coerceIn(1, 4)
        for (row in 0 until safeCopies) {
            val top = startY + row * (cardH + gapY)
            val frontRect = RectF(startX, top, startX + cardW, top + cardH)
            val backRect = RectF(startX + cardW + gapX, top, startX + cardW * 2 + gapX, top + cardH)

            if (frontBitmap != null) {
                canvas.drawBitmap(frontBitmap, centerCropRect(frontBitmap.width, frontBitmap.height, cardW / cardH), frontRect, null)
            } else {
                canvas.drawRoundRect(frontRect, 20f * scale, 20f * scale, placeholderPaint)
                canvas.drawText("Front Side", frontRect.centerX(), frontRect.centerY(), labelPaint)
            }

            if (backBitmap != null) {
                canvas.drawBitmap(backBitmap, centerCropRect(backBitmap.width, backBitmap.height, cardW / cardH), backRect, null)
            } else {
                canvas.drawRoundRect(backRect, 20f * scale, 20f * scale, placeholderPaint)
                canvas.drawText("Back Side", backRect.centerX(), backRect.centerY(), labelPaint)
            }

            canvas.drawRect(frontRect, borderPaint)
            canvas.drawRect(backRect, borderPaint)

            if (addCutMarks) {
                val pad = 28f * scale
                // Subtle horizontal fold/cut guide across sheet
                canvas.drawLine(startX - pad, top - pad / 2f, startX + cardW * 2 + gapX + pad, top - pad / 2f, cutPaint)
                val midX = startX + cardW + gapX / 2f
                canvas.drawLine(midX, top - pad / 2f, midX, top + cardH + pad / 2f, cutPaint)
            }
        }

        val out = ByteArrayOutputStream()
        output.compress(Bitmap.CompressFormat.JPEG, if (forPreviewOnly) 82 else 95, out)
        val bytes = out.toByteArray()
        return PassportSheetResult(bytes, output, fullW, fullH, bytes.size, safeCopies * 2)
    }

    // --- WhatsApp Status & Shop Poster Generator ---
    fun generateShopPoster(
        shopName: String,
        phone: String,
        address: String,
        upiNote: String,
        headline: String,
        subheadline: String,
        feeLine: String,
        lastDateLine: String,
        theme: PosterTheme,
        statusFormat: Boolean,
        logoBitmap: Bitmap?,
        badgeText: String = "FORM FILL-UP & SERVICES",
        badgeColor: Int? = null
    ): PassportSheetResult {
        val w = 1080
        val h = if (statusFormat) 1920 else 1080
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Crisp gradient backdrop
        val bgPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), theme.startColor, theme.endColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Soft geometric decorative circles
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(24, 255, 255, 255) }
        canvas.drawCircle(w * 0.9f, h * 0.12f, w * 0.36f, circlePaint)
        canvas.drawCircle(w * 0.08f, h * 0.85f, w * 0.32f, circlePaint)

        // Inner white card container
        val cardMargin = 72f
        val cardTop = if (statusFormat) 300f else 120f
        val cardBottom = if (statusFormat) 1520f else 840f
        val cardRect = RectF(cardMargin, cardTop, w - cardMargin, cardBottom)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(248, 255, 255, 255) }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)

        // Top tag pill (live countdown urgency badge)
        val tagRect = RectF(w / 2f - 280f, cardTop + 56f, w / 2f + 280f, cardTop + 124f)
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeColor ?: theme.endColor }
        canvas.drawRoundRect(tagRect, 34f, 34f, tagPaint)
        val tagTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 29f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(badgeText.ifBlank { "FORM FILL-UP & SERVICES" }.take(28), w / 2f, tagRect.centerY() + 10f, tagTextPaint)

        // Headline (wrapped cleanly)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = if (statusFormat) 68f else 56f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        var curY = drawCenteredWrappedText(canvas, headline.ifBlank { "Online Exam Form Open" }, w / 2f, cardTop + 235f, (w - 220).toFloat(), titlePaint, 1.22f)

        // Subheadline
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = if (statusFormat) 38f else 32f
            textAlign = Paint.Align.CENTER
        }
        curY = drawCenteredWrappedText(
            canvas,
            subheadline.ifBlank { "Photo Resize • PDF Scan • Fast Submission" },
            w / 2f,
            curY + 34f,
            (w - 240).toFloat(),
            subPaint,
            1.3f
        )

        // Info badge strip (Last Date + Fee)
        val badgeTop = max(curY + 40f, cardRect.centerY() + 20f)
        val badgeH = 128f
        val leftBadge = RectF(cardMargin + 50f, badgeTop, w / 2f - 18f, badgeTop + badgeH)
        val rightBadge = RectF(w / 2f + 18f, badgeTop, w - cardMargin - 50f, badgeTop + badgeH)

        val warnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF3C7") }
        val okPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DBEAFE") }
        canvas.drawRoundRect(leftBadge, 24f, 24f, warnPaint)
        canvas.drawRoundRect(rightBadge, 24f, 24f, okPaint)

        val smallLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bigVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 31f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText("LAST DATE", leftBadge.centerX(), leftBadge.top + 46f, smallLabel)
        canvas.drawText(lastDateLine.ifBlank { "Apply Early" }.take(18), leftBadge.centerX(), leftBadge.top + 92f, bigVal)
        canvas.drawText("FEES / INFO", rightBadge.centerX(), rightBadge.top + 46f, smallLabel)
        canvas.drawText(feeLine.ifBlank { "Govt + Minimal" }.take(18), rightBadge.centerX(), rightBadge.top + 92f, bigVal)

        // Docs reminder line
        val docNotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#059669")
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Bring: Aadhaar • Marksheet • Photo & Sign", w / 2f, cardBottom - 90f, docNotePaint)

        // Shop Footer Branding
        val footerCenterY = if (statusFormat) 1690f else 945f
        if (logoBitmap != null) {
            val logoSize = 110f
            val logoRect = RectF(cardMargin, footerCenterY - 55f, cardMargin + logoSize, footerCenterY + 55f)
            canvas.drawBitmap(logoBitmap, null, logoRect, null)
        }

        val shopTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentColor
            textSize = 50f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val shopSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText(shopName.ifBlank { "My Cyber Cafe" }, w / 2f, footerCenterY - 12f, shopTitlePaint)
        val contactLine = listOfNotNull(
            phone.takeIf { it.isNotBlank() }?.let { "📞 $it" },
            address.takeIf { it.isNotBlank() }
        ).joinToString("  •  ").ifBlank { "Fast & Reliable Online Seva Kendra" }
        canvas.drawText(contactLine.take(56), w / 2f, footerCenterY + 38f, shopSubPaint)

        if (upiNote.isNotBlank()) {
            canvas.drawText("UPI: ${upiNote.take(40)}", w / 2f, footerCenterY + 82f, shopSubPaint)
        }

        // Top watermark bar
        val topBrand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(shopName.ifBlank { "CafeSathi Partner Desk" }.uppercase(), w / 2f, if (statusFormat) 200f else 78f, topBrand)

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        val bytes = out.toByteArray()
        return PassportSheetResult(bytes, bitmap, w, h, bytes.size, 1)
    }

    private fun drawCenteredWrappedText(
        canvas: Canvas,
        text: String,
        cx: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineHeightMult: Float
    ): Float {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = ""
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = word
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        var y = startY
        for (line in lines.take(4)) {
            canvas.drawText(line, cx, y, paint)
            y += paint.textSize * lineHeightMult
        }
        return y
    }

    private fun centerCropRect(srcW: Int, srcH: Int, targetRatio: Float): Rect {
        val srcRatio = srcW.toFloat() / srcH.toFloat()
        return if (srcRatio > targetRatio) {
            val cropW = (srcH * targetRatio).roundToInt()
            val left = ((srcW - cropW) / 2f).roundToInt()
            Rect(left, 0, left + cropW, srcH)
        } else {
            val cropH = (srcW / targetRatio).roundToInt()
            val top = ((srcH - cropH) / 2f).roundToInt()
            Rect(0, top, srcW, top + cropH)
        }
    }

    fun buildCustomersCsv(entries: List<CustomerEntry>): String {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val sb = StringBuilder()
        sb.appendLine("Token,Name,Phone,Service,Category,Total(INR),Paid(INR),Due(INR),Status,DocStatus,DeliveryMode,Notes,CreatedAt")
        for (c in entries) {
            val dateStr = c.createdAt?.toDate()?.let { df.format(it) } ?: ""
            val cols = listOf(
                c.tokenNo.toString(),
                c.name,
                c.phone,
                c.serviceName,
                c.serviceCategory,
                ImageProcessor.formatMoney(c.totalCharge),
                ImageProcessor.formatMoney(c.paidAmount),
                ImageProcessor.formatMoney(c.dueAmount),
                c.status,
                c.docStatus,
                c.deliveryMode,
                c.notes,
                dateStr
            ).joinToString(",") { raw ->
                "\"${raw.replace("\"", "\"\"").replace("\n", " ")}\""
            }
            sb.appendLine(cols)
        }
        return sb.toString()
    }
}
