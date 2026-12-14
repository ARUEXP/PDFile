package com.smartpdf.reader.model

import android.graphics.Color
import android.graphics.PointF

enum class ToolMode {
    VIEW,
    SELECT_TEXT,
    PEN,
    HIGHLIGHTER,
    TEXT_NOTE,
    SIGNATURE,
    SHAPE_RECTANGLE
}

data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1.0f
)

data class InkingStroke(
    val id: String = java.util.UUID.randomUUID().toString(),
    val points: List<StrokePoint>,
    val color: Int = Color.BLACK,
    val strokeWidth: Float = 4f,
    val isHighlighter: Boolean = false,
    val alpha: Float = 1.0f
)

data class TextAnnotation(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String,
    val x: Float,
    val y: Float,
    val fontSize: Float = 16f,
    val textColor: Int = Color.WHITE,
    val backgroundColor: Int = 0x88000000.toInt()
)

data class SignatureStamp(
    val id: String = java.util.UUID.randomUUID().toString(),
    val points: List<List<StrokePoint>>,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val color: Int = Color.BLUE
)

data class PageAnnotations(
    val pageIndex: Int,
    val strokes: MutableList<InkingStroke> = mutableListOf(),
    val textNotes: MutableList<TextAnnotation> = mutableListOf(),
    val signatures: MutableList<SignatureStamp> = mutableListOf()
)
