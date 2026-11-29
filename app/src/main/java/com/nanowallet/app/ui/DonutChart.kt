package com.nanowallet.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Ring chart: one coloured arc per category, its icon + share placed around the ring,
 * and [center] content (period net / totals) in the hole. Pure Canvas, no chart library.
 */
@Composable
fun DonutChart(
    slices: List<CategorySlice>,
    animationKey: Any,
    modifier: Modifier = Modifier,
    center: @Composable () -> Unit,
) {
    // Sweep-in animation only when the view changes (period, expenses/income), not on every new
    // record, so live parsing doesn't make the ring flicker. Short = snappy.
    val progress = remember { Animatable(0f) }
    LaunchedEffect(animationKey, slices.isEmpty()) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 450, easing = FastOutSlowInEasing))
    }
    val track = MaterialTheme.colorScheme.surfaceVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        val full = maxWidth
        val iconSize = 34.dp
        val ringDiameter = full * 0.58f
        val stroke = 26.dp
        val labelRadius = ringDiameter / 2 + stroke / 2 + 26.dp

        Canvas(Modifier.size(ringDiameter)) {
            val sw = stroke.toPx()
            val inset = sw / 2
            val arcSize = Size(size.width - sw, size.height - sw)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(sw))
            if (slices.isEmpty()) return@Canvas
            val gap = if (slices.size > 1) 1.6f else 0f
            var start = -90f
            slices.forEach { s ->
                val sweep = 360f * s.share * progress.value
                if (sweep > gap) {
                    drawArc(
                        color = Categories.of(s.key).color,
                        startAngle = start + gap / 2,
                        sweepAngle = sweep - gap,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(sw, cap = StrokeCap.Butt),
                    )
                }
                start += sweep
            }
        }

        // Category icons + percentages around the ring. Skip tiny / crowded slices so labels never overlap.
        var start = -90.0
        var lastShownMid = Double.NEGATIVE_INFINITY
        var firstShownMid = Double.NaN
        slices.forEach { s ->
            val sweep = 360.0 * s.share
            val mid = start + sweep / 2
            start += sweep
            if (s.share < 0.035f || abs(mid - lastShownMid) < 26.0) return@forEach
            if (!firstShownMid.isNaN() && firstShownMid + 360.0 - mid < 26.0) return@forEach // wraps onto the first label
            if (firstShownMid.isNaN()) firstShownMid = mid
            lastShownMid = mid
            val rad = Math.toRadians(mid)
            val info = Categories.of(s.key)
            Column(
                Modifier.offset(x = labelRadius * cos(rad).toFloat(), y = labelRadius * sin(rad).toFloat() + 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(iconSize).clip(CircleShape).background(info.color),
                    contentAlignment = Alignment.Center,
                ) { Icon(info.icon, info.label, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(19.dp)) }
                Text(
                    "${(s.share * 100).roundToInt()}%",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = labelColor,
                )
            }
        }

        Box(Modifier.size(ringDiameter - stroke * 2), contentAlignment = Alignment.Center) { center() }
    }
}
