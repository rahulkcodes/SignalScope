package com.signalscope.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signalscope.app.util.SignalColorBucket
import com.signalscope.app.util.SignalConverter

@Composable
fun CircularGauge(percent: Int?, modifier: Modifier = Modifier) {
    val boundedPercent = percent?.coerceIn(0, 100)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val textColor = MaterialTheme.colorScheme.onSurface
    val animated by animateFloatAsState(
        targetValue = boundedPercent?.toFloat() ?: 0f,
        animationSpec = tween(durationMillis = 220),
        label = "gaugeAnim"
    )
    val color = when (SignalConverter.percentToColorBucket(boundedPercent ?: 0)) {
        SignalColorBucket.GREEN -> Color(0xFF2ECC71)
        SignalColorBucket.YELLOW -> Color(0xFFF1C40F)
        SignalColorBucket.ORANGE -> Color(0xFFE67E22)
        SignalColorBucket.RED -> Color(0xFFE74C3C)
    }

    Box(modifier = modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(220.dp)) {
            val stroke = Stroke(width = 22f, cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = stroke,
                size = Size(size.width - stroke.width, size.height - stroke.width),
                topLeft = androidx.compose.ui.geometry.Offset(stroke.width / 2, stroke.width / 2)
            )
            if (boundedPercent != null) {
                drawArc(
                    color = color,
                    startAngle = 135f,
                    sweepAngle = 270f * (animated / 100f),
                    useCenter = false,
                    style = stroke,
                    size = Size(size.width - stroke.width, size.height - stroke.width),
                    topLeft = androidx.compose.ui.geometry.Offset(stroke.width / 2, stroke.width / 2)
                )
            }
        }
        Text(
            text = boundedPercent?.let { "${animated.toInt()}%" } ?: "N/A",
            fontSize = 44.sp,
            color = textColor
        )
    }
}
