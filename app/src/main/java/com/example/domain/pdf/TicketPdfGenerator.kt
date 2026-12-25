package com.example.domain.pdf

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.TicketEntity
import com.example.domain.model.PdfTemplate
import com.example.domain.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.coroutines.coroutineContext

data class PdfGenerationRequest(
    val wifiName: String,
    val folderPrefix: String,
    val duration: String,
    val currency: String,
    val price: String,
    val tickets: List<TicketEntity>,
    val template: PdfTemplate = PdfTemplate.A4_50,
    val isDuplicata: Boolean = false,
    val fileNameSuffix: String = "",
    val saveToTempCache: Boolean = false,
    val pageNumberOffset: Int = 0,
    val showBrandFooter: Boolean = true,
    val contactPhone: String = "",
    val instructions: String = "",
    val hotspotUrl: String = "",
    val logoPath: String = "",
)

data class PdfProgress(
    val currentPage: Int,
    val totalPages: Int,
    val processedTickets: Int,
    val totalTickets: Int,
) {
    val fraction: Float
        get() = if (totalPages > 0) currentPage.toFloat() / totalPages.toFloat() else 0f
}

data class PdfGenerationResult(
    val uri: Uri,
    val fileName: String,
    val relativeLocation: String,
    val pageCount: Int,
    val ticketCount: Int,
    val createdAt: Long,
)

open class TicketPdfGenerator(private val context: Context) {

    companion object {
        private const val MM_TO_PT = 72f / 25.4f
        private const val A4_WIDTH_PT = 595 // 209.9 mm
        private const val A4_HEIGHT_PT = 842 // 297.0 mm

        /**
         * Disables standard ligatures (liga), contextual ligatures (clig),
         * and contextual alternates (calt) so voucher codes like "rgzff3d" and "re7fhff"
         * are never merged into ligature glyphs and extract identically from the PDF.
         */
        const val CODE_FONT_FEATURE_SETTINGS = "'liga' off, 'clig' off, 'calt' off"
        const val BRAND_FOOTER_TEXT = "AESOLTEC AFRIQUE — +226 54 94 78 78"

        fun loadCodeTypeface(context: Context): Typeface {
            val base = runCatching {
                ResourcesCompat.getFont(context, R.font.jetbrains_mono)
            }.getOrNull()
            return if (base != null) {
                Typeface.create(base, Typeface.BOLD)
            } else {
                Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        }

        fun createCodePaint(context: Context): Paint {
            return Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = loadCodeTypeface(context)
                fontFeatureSettings = CODE_FONT_FEATURE_SETTINGS
                textAlign = Paint.Align.CENTER
            }
        }
    }

    open suspend fun generate(
        request: PdfGenerationRequest,
        onProgress: (PdfProgress) -> Unit = {},
    ): PdfGenerationResult = withContext(Dispatchers.Default) {
        require(request.tickets.isNotEmpty()) { "Aucun ticket à générer dans le PDF." }

        val template = request.template
        val totalTickets = request.tickets.size
        val pages = request.tickets.chunked(template.ticketsPerPage)
        val totalPages = pages.size
        val now = System.currentTimeMillis()
        val fileName = FormatUtils.buildPdfFileName(
            wifiName = request.wifiName,
            duration = request.duration,
            timestampMillis = now,
            suffix = request.fileNameSuffix,
        )

        val document = PdfDocument()
        try {
            val paints = createPaints()
            val logoBitmap = loadScaledLogo(request.logoPath)

            try {
                pages.forEachIndexed { pageIdx, pageTickets ->
                    coroutineContext.ensureActive()

                    val pageInfo = PdfDocument.PageInfo.Builder(
                        A4_WIDTH_PT,
                        A4_HEIGHT_PT,
                        pageIdx + 1 + request.pageNumberOffset
                    ).create()
                    val page = document.startPage(pageInfo)

                    drawPage(
                        canvas = page.canvas,
                        pageTickets = pageTickets,
                        pageIndex = pageIdx,
                        totalPages = totalPages,
                        request = request,
                        paints = paints,
                        logoBitmap = logoBitmap,
                    )

                    document.finishPage(page)

                    onProgress(
                        PdfProgress(
                            currentPage = pageIdx + 1,
                            totalPages = totalPages,
                            processedTickets = minOf((pageIdx + 1) * template.ticketsPerPage, totalTickets),
                            totalTickets = totalTickets,
                        )
                    )
                }
            } finally {
                logoBitmap?.recycle()
            }

            val saved = saveDocument(
                document = document,
                folderPrefix = FormatUtils.sanitizeFileSegment(request.folderPrefix.ifBlank { request.wifiName }, "Wifi"),
                fileName = fileName,
                saveToTempCache = request.saveToTempCache,
            )

            PdfGenerationResult(
                uri = saved.first,
                fileName = fileName,
                relativeLocation = saved.second,
                pageCount = totalPages,
                ticketCount = totalTickets,
                createdAt = now,
            )
        } finally {
            document.close()
        }
    }

    private class TicketPaints(context: Context) {
        val codeMonoTypeface: Typeface = loadCodeTypeface(context)

        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(32, 38, 37)
            style = Paint.Style.STROKE
            strokeWidth = 0.65f
        }
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(25, 32, 31)
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
        }
        val priceBoxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 65, 63)
            style = Paint.Style.STROKE
            strokeWidth = 0.55f
        }
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(90, 100, 98)
            style = Paint.Style.STROKE
            strokeWidth = 0.5f
        }
        val cutGuide = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(190, 196, 194)
            style = Paint.Style.STROKE
            strokeWidth = 0.35f
            pathEffect = DashPathEffect(floatArrayOf(2.5f, 2.5f), 0f)
        }
        val wifiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(25, 32, 31)
            typeface = codeMonoTypeface
            fontFeatureSettings = CODE_FONT_FEATURE_SETTINGS
            textAlign = Paint.Align.RIGHT
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(80, 90, 88)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val codePaint = createCodePaint(context)
        val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 110, 108)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 6.2f
        }
        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 190, 62, 18)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 72f
            textAlign = Paint.Align.CENTER
        }
        val duplicataBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(190, 62, 18)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 7.5f
            textAlign = Paint.Align.CENTER
        }
    }

    private fun createPaints(): TicketPaints = TicketPaints(context)

    private fun loadScaledLogo(logoPath: String): Bitmap? {
        if (logoPath.isBlank()) return null
        return runCatching {
            val file = File(logoPath)
            if (!file.exists() || !file.isFile) return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            val maxDim = 96
            var sample = 1
            while ((opts.outWidth / sample) > maxDim * 2 || (opts.outHeight / sample) > maxDim * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
        }.getOrNull()
    }

    internal fun drawPageForCanvas(
        canvas: Canvas,
        pageTickets: List<TicketEntity>,
        pageIndex: Int,
        totalPages: Int,
        request: PdfGenerationRequest,
    ) {
        drawPage(
            canvas = canvas,
            pageTickets = pageTickets,
            pageIndex = pageIndex,
            totalPages = totalPages,
            request = request,
            paints = createPaints(),
            logoBitmap = null,
        )
    }

    private fun drawPage(
        canvas: Canvas,
        pageTickets: List<TicketEntity>,
        pageIndex: Int,
        totalPages: Int,
        request: PdfGenerationRequest,
        paints: TicketPaints,
        logoBitmap: Bitmap? = null,
    ) {
        val template = request.template
        val marginPt = template.marginMm * MM_TO_PT
        val gapPt = template.gapMm * MM_TO_PT
        val ticketW = template.ticketWidthMm * MM_TO_PT
        val ticketH = template.ticketHeightMm * MM_TO_PT

        // Crisp white page background
        canvas.drawColor(Color.WHITE)

        // Subtle header/footer metadata strictly within margin safe band
        val headerY = marginPt - 5f
        if (headerY > 7f) {
            var headerLeftX = marginPt
            if (logoBitmap != null) {
                val logoH = 10f
                val ratio = if (logoBitmap.height > 0) logoBitmap.width.toFloat() / logoBitmap.height.toFloat() else 1f
                val logoW = (logoH * ratio).coerceIn(6f, 22f)
                val dest = RectF(marginPt, headerY - logoH + 2f, marginPt + logoW, headerY + 2f)
                canvas.drawBitmap(logoBitmap, null, dest, null)
                headerLeftX += logoW + 4f
            }
            val headerExtras = buildList {
                add("${request.wifiName} — ${request.duration}")
                if (request.contactPhone.isNotBlank()) add("Tél: ${request.contactPhone.trim()}")
                if (request.hotspotUrl.isNotBlank()) add(request.hotspotUrl.trim())
            }.joinToString("  •  ")
            paints.metaPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(
                headerExtras,
                headerLeftX,
                headerY,
                paints.metaPaint,
            )
            if (request.isDuplicata) {
                canvas.drawText("DUPLICATA", A4_WIDTH_PT / 2f, headerY, paints.duplicataBadgePaint)
            }
            paints.metaPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(
                "Page ${pageIndex + 1}/$totalPages",
                A4_WIDTH_PT - marginPt,
                headerY,
                paints.metaPaint,
            )
        }

        // Draw each ticket card
        val rect = RectF()
        pageTickets.forEachIndexed { idx, ticket ->
            val col = idx % template.columns
            val row = idx / template.columns
            val left = marginPt + col * (ticketW + gapPt)
            val top = marginPt + row * (ticketH + gapPt)
            rect.set(left, top, left + ticketW, top + ticketH)

            drawTicketCard(
                canvas = canvas,
                bounds = rect,
                wifiName = request.wifiName,
                number = ticket.number,
                code = ticket.code,
                priceLine = buildPriceLine(request.duration, request.currency, request.price),
                paints = paints,
                isCompact = template == PdfTemplate.A4_80,
                isLarge = template == PdfTemplate.A4_30,
            )
        }

        // Subtle footer line strictly within bottom margin safe band
        val footerY = A4_HEIGHT_PT - 6f
        paints.metaPaint.textAlign = Paint.Align.LEFT
        val leftFooter = buildString {
            append("Imprimer à 100 %")
            if (request.instructions.isNotBlank()) {
                append(" • ")
                append(request.instructions.trim().take(48))
            }
        }
        canvas.drawText(
            leftFooter,
            marginPt,
            footerY,
            paints.metaPaint,
        )
        if (request.showBrandFooter) {
            paints.metaPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                BRAND_FOOTER_TEXT,
                A4_WIDTH_PT / 2f,
                footerY,
                paints.metaPaint,
            )
        }
        paints.metaPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            "${request.tickets.size} ticket(s)",
            A4_WIDTH_PT - marginPt,
            footerY,
            paints.metaPaint,
        )

        // Optional DUPLICATA diagonal watermark
        if (request.isDuplicata) {
            canvas.save()
            canvas.rotate(-34f, A4_WIDTH_PT / 2f, A4_HEIGHT_PT / 2f)
            canvas.drawText("DUPLICATA", A4_WIDTH_PT / 2f, A4_HEIGHT_PT / 2f + 22f, paints.watermarkPaint)
            canvas.restore()
        }
    }

    private fun drawTicketCard(
        canvas: Canvas,
        bounds: RectF,
        wifiName: String,
        number: Int,
        code: String,
        priceLine: String,
        paints: TicketPaints,
        isCompact: Boolean,
        isLarge: Boolean,
    ) {
        val w = bounds.width()
        val h = bounds.height()
        val corner = if (isCompact) 2f else 3f

        // Outer border
        canvas.drawRoundRect(bounds, corner, corner, paints.outerBorder)

        val padH = if (isCompact) 3.2f else 4.2f
        val innerLeft = bounds.left + padH
        val innerRight = bounds.right - padH
        val innerW = innerRight - innerLeft

        // Proportional vertical layout (guarantees zero clipping across 30 / 50 / 80 templates)
        val headerBottom = bounds.top + h * 0.24f
        val dividerY = headerBottom + h * 0.02f
        val labelY = dividerY + h * 0.14f
        val codeBoxTop = dividerY + h * 0.19f
        val codeBoxBottom = dividerY + h * 0.49f
        val priceBoxTop = codeBoxBottom + h * 0.055f
        val priceBoxBottom = bounds.bottom - h * 0.065f

        // 1. Header row: Wi-Fi name (bold, left) and [n] (right)
        val numText = "[$number]"
        val baseHeaderSize = when {
            isLarge -> 10.5f
            isCompact -> 5.8f
            else -> 7.2f
        }
        val minHeaderSize = if (isCompact) 3.4f else 4.0f

        paints.numberPaint.textSize = fitTextSize(paints.numberPaint, numText, innerW * 0.34f, baseHeaderSize * 0.92f, minHeaderSize)
        val numWidth = paints.numberPaint.measureText(numText)
        val maxWifiWidth = (innerW - numWidth - 3.5f).coerceAtLeast(10f)

        paints.wifiPaint.textSize = fitTextSize(paints.wifiPaint, wifiName, maxWifiWidth, baseHeaderSize, minHeaderSize)
        val headerTextY = bounds.top + (headerBottom - bounds.top) * 0.56f + textVerticalCenterOffset(paints.wifiPaint)

        canvas.save()
        canvas.clipRect(innerLeft, bounds.top, innerRight, headerBottom)
        canvas.drawText(wifiName, innerLeft, headerTextY, paints.wifiPaint)
        canvas.drawText(numText, innerRight, headerTextY, paints.numberPaint)
        canvas.restore()

        // 2. Divider line
        canvas.drawLine(innerLeft, dividerY, innerRight, dividerY, paints.divider)

        // 3. "Code Ticket" label
        val baseLabelSize = when {
            isLarge -> 7.8f
            isCompact -> 4.3f
            else -> 5.4f
        }
        paints.labelPaint.textSize = fitTextSize(paints.labelPaint, "Code Ticket", innerW, baseLabelSize, 3.2f)
        canvas.drawText("Code Ticket", bounds.centerX(), labelY, paints.labelPaint)

        // 4. Voucher Code inside first bordered frame
        val codeRect = RectF(innerLeft, codeBoxTop, innerRight, codeBoxBottom)
        canvas.drawRoundRect(codeRect, 2f, 2f, paints.boxBorder)

        val baseCodeSize = when {
            isLarge -> 14.5f
            isCompact -> 7.2f
            else -> 10.0f
        }
        val maxCodeW = (codeRect.width() - 4.5f).coerceAtLeast(8f)
        val maxCodeH = (codeRect.height() - 2f).coerceAtLeast(5f)
        var codeSize = fitTextSize(paints.codePaint, code, maxCodeW, baseCodeSize, 3.5f)
        while (codeSize > 3.5f && (paints.codePaint.descent() - paints.codePaint.ascent()) > maxCodeH) {
            codeSize -= 0.4f
            paints.codePaint.textSize = codeSize
        }
        val codeTextY = codeRect.centerY() + textVerticalCenterOffset(paints.codePaint)
        canvas.save()
        canvas.clipRect(codeRect)
        canvas.drawText(code, codeRect.centerX(), codeTextY, paints.codePaint)
        canvas.restore()

        // 5. "durée devise prix" inside second bordered frame
        val priceRect = RectF(innerLeft, priceBoxTop, innerRight, priceBoxBottom)
        canvas.drawRoundRect(priceRect, 2f, 2f, paints.priceBoxBorder)

        val basePriceSize = when {
            isLarge -> 9.8f
            isCompact -> 5.0f
            else -> 6.8f
        }
        val maxPriceW = (priceRect.width() - 4f).coerceAtLeast(8f)
        val maxPriceH = (priceRect.height() - 1.5f).coerceAtLeast(4f)
        var priceSize = fitTextSize(paints.pricePaint, priceLine, maxPriceW, basePriceSize, 3.2f)
        while (priceSize > 3.2f && (paints.pricePaint.descent() - paints.pricePaint.ascent()) > maxPriceH) {
            priceSize -= 0.3f
            paints.pricePaint.textSize = priceSize
        }
        val priceTextY = priceRect.centerY() + textVerticalCenterOffset(paints.pricePaint)
        canvas.save()
        canvas.clipRect(priceRect)
        canvas.drawText(priceLine, priceRect.centerX(), priceTextY, paints.pricePaint)
        canvas.restore()
    }

    private fun buildPriceLine(duration: String, currency: String, price: String): String {
        return listOf(duration.trim(), currency.trim(), price.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifEmpty { "—" }
    }

    private fun fitTextSize(
        paint: Paint,
        text: String,
        maxWidth: Float,
        startSize: Float,
        minSize: Float,
    ): Float {
        var size = startSize
        paint.textSize = size
        while (size > minSize && paint.measureText(text) > maxWidth) {
            size -= 0.3f
            paint.textSize = size
        }
        return size
    }

    private fun textVerticalCenterOffset(paint: Paint): Float {
        return -(paint.descent() + paint.ascent()) / 2f
    }

    private suspend fun saveDocument(
        document: PdfDocument,
        folderPrefix: String,
        fileName: String,
        saveToTempCache: Boolean,
    ): Pair<Uri, String> = withContext(Dispatchers.IO) {
        if (saveToTempCache) {
            val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { document.writeTo(it) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            return@withContext uri to "Temporaire/$fileName"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relativePath = "${Environment.DIRECTORY_DOCUMENTS}/Ticket/$folderPrefix/"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { stream ->
                        document.writeTo(stream)
                    } ?: error("Impossible d'ouvrir le flux d'écriture MediaStore.")
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return@withContext uri to "Documents/Ticket/$folderPrefix/$fileName"
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            }
        }

        // Fallback for API 24-28 or restricted MediaStore
        val docsRoot = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        val folder = File(docsRoot, "Ticket/$folderPrefix").apply { mkdirs() }
        val file = File(folder, fileName)
        FileOutputStream(file).use { out: OutputStream -> document.writeTo(out) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        uri to "Documents/Ticket/$folderPrefix/$fileName"
    }
}
