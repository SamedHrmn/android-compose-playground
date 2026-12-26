package com.samedhrmn.mentesebank.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.samedhrmn.mentesebank.ui.theme.Brand

/** The logo: two leaves and three knuckles. The outer knuckles belong to the left leaf. */
@Composable
fun HingeMark(modifier: Modifier = Modifier, size: Dp = 28.dp) {
    val left = MaterialTheme.colorScheme.onSurface
    val right = Brand.Brass
    Canvas(modifier.size(size)) {
        val u = this.size.width / 44f
        fun leaf(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) =
            drawRoundRect(color, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u))
        leaf(left, 0f, 2f, 17f, 40f, 3f)
        leaf(left, 12f, 2f, 10f, 13f, 2.5f)
        leaf(left, 12f, 29f, 10f, 13f, 2.5f)
        leaf(right, 24f, 2f, 20f, 40f, 3f)
        leaf(right, 19f, 17f, 10f, 10f, 2.5f)
    }
}

/** The seam between two panes, drawn as the hinge the app is named after. */
@Composable
fun HingeSeam(modifier: Modifier = Modifier) {
    val pin = MaterialTheme.colorScheme.outlineVariant
    val knuckle = Brand.Brass
    Canvas(modifier.fillMaxHeight().width(24.dp)) {
        val center = size.width / 2
        drawLine(pin, Offset(center, 0f), Offset(center, size.height), strokeWidth = 1.dp.toPx())
        val length = 28.dp.toPx()
        val gap = 4.dp.toPx()
        val top = (size.height - 3 * length - 2 * gap) / 2
        repeat(3) { index -> knuckle(knuckle, center, top + index * (length + gap), length) }
    }
}

private fun DrawScope.knuckle(color: Color, center: Float, y: Float, length: Float) {
    val width = 6.dp.toPx()
    drawRoundRect(color, Offset(center - width / 2, y), Size(width, length), CornerRadius(width / 2))
}
