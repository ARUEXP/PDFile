package com.smartpdf.reader.ui.components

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Clean & Minimal Keyboard Text Editing Toolbar:
 * - Type Text with Keyboard
 * - Clear Edits
 * - Done
 */
@Composable
fun EditToolbar(
    modifier: Modifier = Modifier,
    hasEdits: Boolean,
    onAddText: () -> Unit,
    onClearAll: () -> Unit,
    onCloseEdit: () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF0D0D0D).copy(alpha = 0.95f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF262626)),
        tonalElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onAddText,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.TextFields, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Type Text", color = Color.Black, style = MaterialTheme.typography.labelMedium)
            }

            // Clear All Edits
            IconButton(
                onClick = onClearAll,
                enabled = hasEdits,
                modifier = Modifier.clip(CircleShape)
            ) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Clear",
                    tint = if (hasEdits) Color(0xFFFF5252) else Color(0xFF444444)
                )
            }

            VerticalDivider(
                modifier = Modifier
                    .height(20.dp)
                    .padding(horizontal = 4.dp),
                color = Color(0xFF333333)
            )

            // Close
            IconButton(onClick = onCloseEdit) {
                Icon(Icons.Default.Check, contentDescription = "Done", tint = Color(0xFF69F0AE))
            }
        }
    }
}
