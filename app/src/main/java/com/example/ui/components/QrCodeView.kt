package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal950
import com.example.v5.QrCodeEncoder
import com.example.v5.QrCodeMatrix

/**
 * In-app local QR code renderer (no external QR service, instant deterministic Canvas output).
 */
@Composable
fun QrCodeImage(
    payload: String,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp,
    moduleColor: Color = Charcoal950,
    backgroundColor: Color = Color.White
) {
    val matrix: QrCodeMatrix? = remember(payload) {
        if (payload.isBlank()) null else runCatching { QrCodeEncoder.encode(payload) }.getOrNull()
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .border(1.5.dp, AmberPrimary.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(14.dp)
            .semantics { contentDescription = contentDescriptionText },
        contentAlignment = Alignment.Center
    ) {
        if (matrix != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val n = matrix.size
                val cell = this.size.minDimension / n.toFloat()
                val offsetX = (this.size.width - cell * n) / 2f
                val offsetY = (this.size.height - cell * n) / 2f
                for (y in 0 until n) {
                    for (x in 0 until n) {
                        if (matrix.get(x, y)) {
                            drawRect(
                                color = moduleColor,
                                topLeft = Offset(offsetX + x * cell, offsetY + y * cell),
                                size = Size(cell + 0.35f, cell + 0.35f)
                            )
                        }
                    }
                }
            }
        }
    }
}
