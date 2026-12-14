package com.smartpdf.reader.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.smartpdf.reader.model.DarkModeEngine

/**
 * 3 Rows x 2 Columns Grid More Options Menu with smooth open/close scale+fade animation.
 */
@Composable
fun MoreOptionsMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    isAutoScrolling: Boolean,
    onSavePdf: () -> Unit,
    onToggleAutoScroll: () -> Unit,
    onOpenReorder: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val transitionState = remember { MutableTransitionState(false) }
    transitionState.targetState = expanded

    if (transitionState.currentState || transitionState.targetState) {
        Popup(
            alignment = Alignment.TopEnd,
            offset = androidx.compose.ui.unit.IntOffset(-16, 120),
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true, dismissOnClickOutside = true)
        ) {
            AnimatedVisibility(
                visibleState = transitionState,
                enter = fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.85f,
                    transformOrigin = TransformOrigin(1f, 0f),
                    animationSpec = tween(180)
                ),
                exit = fadeOut(tween(140)) + scaleOut(
                    targetScale = 0.85f,
                    transformOrigin = TransformOrigin(1f, 0f),
                    animationSpec = tween(140)
                )
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF0F0F0F),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF282828)),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .wrapContentSize()
                        .padding(8.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        // Row 1 (2 columns): Save PDF, Auto-Scroll
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onSavePdf,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF191919))
                                    .border(1.dp, Color(0xFF2E2E2E), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.SaveAlt,
                                    contentDescription = "Save PDF",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            IconButton(
                                onClick = onToggleAutoScroll,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (isAutoScrolling) Color(0xFF64B5F6) else Color(0xFF191919))
                                    .border(1.dp, if (isAutoScrolling) Color(0xFF64B5F6) else Color(0xFF2E2E2E), CircleShape)
                            ) {
                                Icon(
                                    if (isAutoScrolling) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Auto-Scroll",
                                    tint = if (isAutoScrolling) Color.Black else Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // Row 2 (2 columns): Page Reorder, Search Text
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onOpenReorder,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF191919))
                                    .border(1.dp, Color(0xFF2E2E2E), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.SwapVert,
                                    contentDescription = "Reorder Pages",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            IconButton(
                                onClick = onOpenSearch,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF191919))
                                    .border(1.dp, Color(0xFF2E2E2E), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = "Search Text",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RenamePdfDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(currentName.removeSuffix(".pdf")) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0D0D0D),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF262626)),
            modifier = Modifier.padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Rename Document",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "Enter a new filename for this PDF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color(0xFF333333)
                    ),
                    modifier = Modifier.fillMaxWidth()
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
                        onClick = {
                            if (text.isNotBlank()) {
                                onConfirm(text.trim())
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Save", color = Color.Black)
                    }
                }
            }
        }
    }
}
