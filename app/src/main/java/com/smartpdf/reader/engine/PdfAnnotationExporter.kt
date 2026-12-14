package com.smartpdf.reader.engine

import android.graphics.*
import android.graphics.pdf.PdfDocument
import com.smartpdf.reader.model.InkingStroke
import com.smartpdf.reader.model.PageAnnotations
import com.smartpdf.reader.model.SignatureStamp
import com.smartpdf.reader.model.TextAnnotation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * PDF Annotation exporter and flattener.
 * Combines original PDF pages and annotations into standard PDF documents.
 */
object PdfAnnotationExporter {

    suspend fun exportAnnotatedPdf(
        renderedPages: List<Bitmap>,
        annotationsMap: Map<Int, PageAnnotations>,
        outputStream: OutputStream
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()

            for (pageIndex in renderedPages.indices) {
                val bitmap = renderedPages[pageIndex]
                val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, pageIndex + 1).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas

                // Draw base page bitmap
                canvas.drawBitmap(bitmap, 0f, 0f, null)

                // Draw annotations for this page
                val annotations = annotationsMap[pageIndex]
                if (annotations != null) {
                    renderAnnotationsToCanvas(canvas, annotations)
                }

                document.finishPage(page)
            }

            document.writeTo(outputStream)
            document.close()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun renderAnnotationsToCanvas(canvas: Canvas, annotations: PageAnnotations) {
        // Draw strokes (pen & highlighter)
        val strokePaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        for (stroke in annotations.strokes) {
            if (stroke.points.size < 2) continue

            strokePaint.color = stroke.color
            strokePaint.strokeWidth = stroke.strokeWidth
            if (stroke.isHighlighter) {
                strokePaint.alpha = (stroke.alpha * 128).toInt()
                strokePaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            } else {
                strokePaint.alpha = (stroke.alpha * 255).toInt()
                strokePaint.xfermode = null
            }

            val path = Path()
            path.moveTo(stroke.points[0].x, stroke.points[0].y)

            for (i in 1 until stroke.points.size) {
                val p0 = stroke.points[i - 1]
                val p1 = stroke.points[i]
                path.quadTo(p0.x, p0.y, (p0.x + p1.x) / 2, (p0.y + p1.y) / 2)
            }
            canvas.drawPath(path, strokePaint)
        }

        // Draw Signatures
        val sigPaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 3.5f
            xfermode = null
        }

        for (sig in annotations.signatures) {
            sigPaint.color = sig.color
            canvas.save()
            canvas.translate(sig.x, sig.y)
            for (line in sig.points) {
                if (line.size < 2) continue
                val sigPath = Path()
                sigPath.moveTo(line[0].x, line[0].y)
                for (i in 1 until line.size) {
                    sigPath.lineTo(line[i].x, line[i].y)
                }
                canvas.drawPath(sigPath, sigPaint)
            }
            canvas.restore()
        }

        // Draw Text Annotations
        val textPaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        }
        val bgPaint = Paint().apply {
            style = Paint.Style.FILL
        }

        for (textNote in annotations.textNotes) {
            textPaint.textSize = textNote.fontSize
            textPaint.color = textNote.textColor

            val textWidth = textPaint.measureText(textNote.text)
            val textHeight = textNote.fontSize * 1.2f

            bgPaint.color = textNote.backgroundColor
            val rect = RectF(
                textNote.x - 8f,
                textNote.y - textHeight - 4f,
                textNote.x + textWidth + 8f,
                textNote.y + 8f
            )
            canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
            canvas.drawText(textNote.text, textNote.x, textNote.y, textPaint)
        }
    }
}
