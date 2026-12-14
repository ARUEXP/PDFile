package com.smartpdf.reader.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.smartpdf.reader.model.PageAnnotations
import com.smartpdf.reader.model.TextAnnotation

@Composable
fun AnnotationCanvasOverlay(
    modifier: Modifier = Modifier,
    pageIndex: Int,
    annotations: PageAnnotations,
    isEditing: Boolean,
    onTapCoordinates: (Offset) -> Unit = {}
) {
    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isEditing) {
                    if (isEditing) {
                        detectTapGestures { offset ->
                            onTapCoordinates(offset)
                        }
                    }
                }
        ) {
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                style = android.graphics.Paint.Style.FILL
            }
            val bgPaint = android.graphics.Paint().apply {
                style = android.graphics.Paint.Style.FILL
            }

            for (note in annotations.textNotes) {
                paint.textSize = note.fontSize
                paint.color = note.textColor

                val textWidth = paint.measureText(note.text)
                val textHeight = note.fontSize * 1.25f

                bgPaint.color = note.backgroundColor
                val rect = android.graphics.RectF(
                    note.x - 8f,
                    note.y - textHeight + 4f,
                    note.x + textWidth + 8f,
                    note.y + 10f
                )
                drawContext.canvas.nativeCanvas.drawRoundRect(rect, 6f, 6f, bgPaint)
                drawContext.canvas.nativeCanvas.drawText(note.text, note.x, note.y, paint)
            }
        }
    }
}

@Composable
fun TextFormattingDialog(
    initialText: String = "",
    onDismiss: () -> Unit,
    onConfirm: (text: String, isBold: Boolean, isItalic: Boolean, fontSize: Float, color: Int) -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    var isBold by remember { mutableStateOf(false) }
    var isItalic by remember { mutableStateOf(false) }
    var fontSize by remember { mutableFloatStateOf(24f) }
    var selectedColor by remember { mutableIntStateOf(AndroidColor.WHITE) }

    val colorOptions = listOf(
        AndroidColor.WHITE,
        AndroidColor.YELLOW,
        AndroidColor.CYAN,
        AndroidColor.parseColor("#FF5252"),
        AndroidColor.parseColor("#69F0AE")
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0D0D0D),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF262626)),
            modifier = Modifier.padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Type Text", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Enter text with keyboard") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row {
                        IconButton(
                            onClick = { isBold = !isBold },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isBold) Color(0xFF333333) else Color.Transparent)
                        ) {
                            Icon(Icons.Default.FormatBold, contentDescription = "Bold", tint = Color.White)
                        }
                        IconButton(
                            onClick = { isItalic = !isItalic },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isItalic) Color(0xFF333333) else Color.Transparent)
                        ) {
                            Icon(Icons.Default.FormatItalic, contentDescription = "Italic", tint = Color.White)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Size: ${fontSize.toInt()}", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(onClick = { if (fontSize > 12f) fontSize -= 4f }) {
                            Icon(Icons.Default.Remove, contentDescription = "Smaller", tint = Color.White)
                        }
                        IconButton(onClick = { if (fontSize < 64f) fontSize += 4f }) {
                            Icon(Icons.Default.Add, contentDescription = "Larger", tint = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    for (c in colorOptions) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (selectedColor == c) 2.dp else 0.dp,
                                    color = Color.White,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = c }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (text.isNotBlank()) {
                                onConfirm(text, isBold, isItalic, fontSize, selectedColor)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White)
                    ) {
                        Text("Insert", color = Color.Black)
                    }
                }
            }
        }
    }
}
