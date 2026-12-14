package com.smartpdf.reader.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.smartpdf.reader.model.StrokePoint

@Composable
fun SignatureDialog(
    onDismiss: () -> Unit,
    onConfirm: (List<List<StrokePoint>>, Float, Float) -> Unit
) {
    val lines = remember { mutableStateListOf<List<StrokePoint>>() }
    val currentLine = remember { mutableStateListOf<StrokePoint>() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF1E1E1E),
            modifier = Modifier.padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Sign with Stylus or Finger",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(Color(0xFF121212), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFF333333), RoundedCornerShape(8.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentLine.clear()
                                    currentLine.add(StrokePoint(offset.x, offset.y))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentLine.add(StrokePoint(change.position.x, change.position.y))
                                },
                                onDragEnd = {
                                    if (currentLine.isNotEmpty()) {
                                        lines.add(currentLine.toList())
                                    }
                                    currentLine.clear()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        for (line in lines) {
                            if (line.size < 2) continue
                            val p = Path().apply {
                                moveTo(line[0].x, line[0].y)
                                for (i in 1 until line.size) {
                                    lineTo(line[i].x, line[i].y)
                                }
                            }
                            drawPath(
                                path = p,
                                color = Color(0xFF4FC3F7),
                                style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        if (currentLine.size > 1) {
                            val p = Path().apply {
                                moveTo(currentLine[0].x, currentLine[0].y)
                                for (i in 1 until currentLine.size) {
                                    lineTo(currentLine[i].x, currentLine[i].y)
                                }
                            }
                            drawPath(
                                path = p,
                                color = Color(0xFF4FC3F7),
                                style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = {
                        lines.clear()
                        currentLine.clear()
                    }) {
                        Text("Clear", color = Color(0xFFFF8A80))
                    }

                    Row {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = Color.Gray)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (lines.isNotEmpty()) {
                                    onConfirm(lines.toList(), 200f, 100f)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4FC3F7))
                        ) {
                            Text("Insert Stamp", color = Color.Black)
                        }
                    }
                }
            }
        }
    }
}
