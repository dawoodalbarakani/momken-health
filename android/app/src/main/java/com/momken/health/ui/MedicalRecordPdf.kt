package com.momken.health.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.momken.health.auth.MedicalRecord
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

private const val PDF_PAGE_WIDTH = 595
private const val PDF_PAGE_HEIGHT = 842
private const val PDF_LEFT = 44f
private const val PDF_TEXT_WIDTH = 507

fun createMedicalRecordPdf(context: Context, record: MedicalRecord, language: String): File {
    val content = medicalRecordPdfContent(record, language)
    val directory = File(context.cacheDir, "medical-records").apply { mkdirs() }
    val safeId = record.id.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "record" }
    val revision = listOf(record.title, record.recordType, record.facility, record.clinician, record.date, record.summary)
        .joinToString("|").hashCode().toUInt().toString(16)
    val output = File(directory, "$safeId-$revision.pdf")
    val document = PdfDocument()
    var pageNumber = 0
    var page = newPage(document, ++pageNumber)
    var canvas = page.canvas
    var y = 46f

    fun beginNextPage() {
        document.finishPage(page)
        page = newPage(document, ++pageNumber)
        canvas = page.canvas
        y = 48f
        canvas.drawText("MOMKEN HEALTH", PDF_LEFT, y, brandPaint())
        y += 24f
        canvas.drawLine(PDF_LEFT, y, PDF_PAGE_WIDTH - PDF_LEFT, y, linePaint())
        y += 24f
    }

    fun drawBlock(text: String, size: Float, bold: Boolean = false, color: Int = Color.rgb(35, 43, 55), gap: Float = 9f) {
        if (text.isBlank()) return
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, PDF_TEXT_WIDTH.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
            .setIncludePad(true)
            .build()
        if (y + layout.height > PDF_PAGE_HEIGHT - 55f && y > 100f) beginNextPage()
        canvas.save()
        canvas.translate(PDF_LEFT, y)
        layout.draw(canvas)
        canvas.restore()
        y += layout.height + gap
    }

    try {
        canvas.drawText("MOMKEN HEALTH", PDF_LEFT, y, brandPaint())
        y += 26f
        canvas.drawText(
            if (language == "ar") "الملف الصحي الإلكتروني" else "Digital Health Record",
            PDF_LEFT, y, smallMutedPaint()
        )
        y += 18f
        canvas.drawLine(PDF_LEFT, y, PDF_PAGE_WIDTH - PDF_LEFT, y, linePaint())
        y += 25f
        drawBlock(content.disclaimer, 9f, color = Color.rgb(155, 75, 42), gap = 16f)
        drawBlock(content.typeLabel.uppercase(), 10f, bold = true, color = Color.rgb(65, 100, 135), gap = 5f)
        drawBlock(content.title, 20f, bold = true, color = Color.rgb(25, 35, 48), gap = 18f)
        drawField(canvas, "DATE / التاريخ", content.date, y).also { y = it }
        drawField(canvas, "FACILITY / الجهة الطبية", content.facility, y).also { y = it }
        drawField(canvas, "CLINICIAN / المختص", content.clinician, y).also { y = it }
        y += 10f
        drawBlock(if (language == "ar") "التفاصيل والنتائج" else "Details and findings", 13f, bold = true, color = Color.rgb(30, 55, 78), gap = 8f)
        val summaryChunks = content.summary.chunkedByWords(520)
        summaryChunks.forEach { drawBlock(it, 11f, color = Color.rgb(55, 62, 72), gap = 8f) }
        y += 14f
        drawBlock(
            if (language == "ar") "تم إنشاء هذا الملف محلياً بواسطة Momken Health لأغراض العرض. تحقق دائماً من مقدم الرعاية للحصول على المستند المعتمد." else "Generated locally by Momken Health for display purposes. Always contact the healthcare provider for the authoritative document.",
            9f,
            color = Color.rgb(105, 110, 118),
            gap = 0f
        )
        document.finishPage(page)
        FileOutputStream(output).use(document::writeTo)
    } finally {
        document.close()
    }
    return output
}

private fun drawField(canvas: Canvas, label: String, value: String, startY: Float): Float {
    val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(112, 120, 130)
        textSize = 8.5f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(38, 47, 58)
        textSize = 11f
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    canvas.drawText(label, PDF_LEFT, startY, labelPaint)
    val layout = StaticLayout.Builder.obtain(value, 0, value.length, valuePaint, PDF_TEXT_WIDTH.toInt())
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
        .setIncludePad(true)
        .build()
    canvas.save()
    canvas.translate(PDF_LEFT, startY + 6f)
    layout.draw(canvas)
    canvas.restore()
    return startY + layout.height + 20f
}

private fun newPage(document: PdfDocument, number: Int): PdfDocument.Page =
    document.startPage(PdfDocument.PageInfo.Builder(PDF_PAGE_WIDTH, PDF_PAGE_HEIGHT, number).create())

private fun brandPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(34, 54, 76)
    textSize = 17f
    typeface = Typeface.create("sans-serif", Typeface.BOLD)
}

private fun smallMutedPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(110, 120, 132)
    textSize = 9f
}

private fun linePaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.rgb(220, 225, 231)
    strokeWidth = 1f
}

private fun String.chunkedByWords(maxLength: Int): List<String> {
    if (length <= maxLength) return listOf(this)
    val result = mutableListOf<String>()
    var current = StringBuilder()
    split(Regex("\\s+")).forEach { word ->
        if (current.isNotEmpty() && current.length + word.length + 1 > maxLength) {
            result += current.toString()
            current = StringBuilder()
        }
        if (current.isNotEmpty()) current.append(' ')
        current.append(word)
    }
    if (current.isNotEmpty()) result += current.toString()
    return result
}

fun renderMedicalRecordPdfPreview(file: File, targetWidth: Int = 1000): Bitmap? {
    if (!file.exists()) return null
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            if (renderer.pageCount == 0) return null
            renderer.openPage(0).use { page ->
                val targetHeight = (targetWidth.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                Canvas(bitmap).drawColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                return bitmap
            }
        }
    }
}

fun shareMedicalRecordPdf(context: Context, file: File, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = android.content.ClipData.newUri(context.contentResolver, title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

fun printMedicalRecordPdf(context: Context, file: File, title: String) {
    val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    manager.print(
        title,
        object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, oldAttributes != newAttributes)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal.isCanceled) {
                    callback.onWriteCancelled()
                    return
                }
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output -> input.copyTo(output) }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (error: Exception) {
                    callback.onWriteFailed(error.message)
                }
            }
        },
        PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setResolution(PrintAttributes.Resolution("momken", "Default", 300, 300))
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
    )
}
