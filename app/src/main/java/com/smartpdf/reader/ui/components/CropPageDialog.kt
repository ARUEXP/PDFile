package com.smartpdf.reader.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
fun CropPageDialog(
    pageNumber: Int,
    onDismiss: () -> Unit,
    onApplyCrop: (topTrim: Float, bottomTrim: Float) -> Unit
) {
    var bottomTrim by remember { mutableFloatStateOf(0.20f) }
    var topTrim by remember { mutableFloatStateOf(0f) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0D0D0D),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF262626)),
            modifier = Modifier.padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Crop Page $pageNumber",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "Trim empty white gaps at the bottom or top of the page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Bottom Gap Trim Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Trim Bottom Gap",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    Text(
                        text = "${(bottomTrim * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF64B5F6)
                    )
                }
                Slider(
                    value = bottomTrim,
                    onValueChange = { bottomTrim = it },
                    valueRange = 0f..0.60f,
                    steps = 11,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color(0xFF262626)
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Top Gap Trim Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Trim Top Gap",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    Text(
                        text = "${(topTrim * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF64B5F6)
                    )
                }
                Slider(
                    value = topTrim,
                    onValueChange = { topTrim = it },
                    valueRange = 0f..0.40f,
                    steps = 7,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color(0xFF262626)
                    )
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = Color(0xFF888888))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onApplyCrop(topTrim, bottomTrim) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Apply Crop", color = Color.Black)
                    }
                }
            }
        }
    }
}
