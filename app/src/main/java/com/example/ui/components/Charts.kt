package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CategoryBreakdown
import com.example.data.model.DailyFlowPoint
import com.example.ui.theme.LedgerTheme
import com.example.util.BengaliFormat

@Composable
fun CategoryDonutChart(
    items: List<CategoryBreakdown>,
    totalAmount: Double,
    centerLabel: String,
    useBengaliDigits: Boolean,
    modifier: Modifier = Modifier
) {
    var revealed by remember(items) { mutableStateOf(false) }
    LaunchedEffect(items) { revealed = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 650),
        label = "donutSweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier.size(190.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(180.dp)) {
            val strokePx = 24.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Background track
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx)
            )

            if (items.isNotEmpty() && totalAmount > 0.0) {
                var startAngle = -90f
                val gap = if (items.size > 1) 2.5f else 0f
                items.forEach { item ->
                    val rawSweep = (item.percentage / 100f) * 360f * sweepProgress
                    val adjustedSweep = (rawSweep - gap).coerceAtLeast(1f)
                    drawArc(
                        color = item.category.accentColor,
                        startAngle = startAngle + gap / 2f,
                        sweepAngle = adjustedSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                    startAngle += rawSweep
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = BengaliFormat.formatTaka(totalAmount, useBengaliDigits),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun WeeklyIncomeExpenseBarChart(
    points: List<DailyFlowPoint>,
    modifier: Modifier = Modifier
) {
    val semantic = LedgerTheme.colors
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val maxVal = remember(points) {
        points.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1.0) ?: 1.0
    }
    var revealed by remember(points) { mutableStateOf(false) }
    LaunchedEffect(points) { revealed = true }
    val growth by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "barGrowth"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = semantic.income, label = "আয়")
            LegendDot(color = semantic.expense, label = "খরচ")
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val chartHeight = size.height
            // Horizontal guide lines
            for (i in 0..2) {
                val y = chartHeight * (i / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (points.isNotEmpty()) {
                val groupWidth = size.width / points.size
                val barWidth = (groupWidth * 0.28f).coerceIn(6.dp.toPx(), 16.dp.toPx())
                val gap = 4.dp.toPx()

                points.forEachIndexed { idx, pt ->
                    val centerX = groupWidth * idx + groupWidth / 2f
                    val incomeH = ((pt.income / maxVal).toFloat() * (chartHeight - 6.dp.toPx()) * growth)
                        .coerceAtLeast(if (pt.income > 0) 4.dp.toPx() else 0f)
                    val expenseH = ((pt.expense / maxVal).toFloat() * (chartHeight - 6.dp.toPx()) * growth)
                        .coerceAtLeast(if (pt.expense > 0) 4.dp.toPx() else 0f)

                    if (incomeH > 0f) {
                        drawRoundRect(
                            color = semantic.income,
                            topLeft = Offset(centerX - barWidth - gap / 2f, chartHeight - incomeH),
                            size = Size(barWidth, incomeH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    if (expenseH > 0f) {
                        drawRoundRect(
                            color = semantic.expense,
                            topLeft = Offset(centerX + gap / 2f, chartHeight - expenseH),
                            size = Size(barWidth, expenseH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { pt ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
