package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyFormatter
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.LocalFmaColors
import kotlin.math.max

data class BarComparisonPoint(
    val label: String,
    val incomePoisha: Long,
    val expensePoisha: Long
)

data class DonutSlice(
    val id: String,
    val label: String,
    val amountPoisha: Long,
    val color: Color
)

@Composable
fun IncomeExpenseBarChart(
    points: List<BarComparisonPoint>,
    currencySymbol: String,
    privacyMode: Boolean,
    modifier: Modifier = Modifier
) {
    val fmaColors = LocalFmaColors.current
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(550),
        label = "bar_anim"
    )
    if (points.isEmpty()) return

    val maxVal = points.maxOf { max(it.incomePoisha, it.expensePoisha) }.coerceAtLeast(100L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LegendDot(color = fmaColors.income, label = "Income")
            LegendDot(color = fmaColors.expense, label = "Expense")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        ) {
            val count = points.size
            val groupWidth = size.width / count
            val barWidth = (groupWidth * 0.28f).coerceAtMost(24.dp.toPx())
            val gap = (barWidth * 0.25f)
            val chartHeight = size.height - 8.dp.toPx()

            // Subtle horizontal grid lines
            for (i in 0..3) {
                val y = chartHeight * (i / 3f)
                drawLine(
                    color = fmaColors.cardBorder.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            points.forEachIndexed { idx, pt ->
                val centerX = groupWidth * idx + groupWidth / 2f
                val incH = (pt.incomePoisha.toFloat() / maxVal.toFloat()) * chartHeight * animProgress
                val expH = (pt.expensePoisha.toFloat() / maxVal.toFloat()) * chartHeight * animProgress

                drawRoundRect(
                    color = fmaColors.income,
                    topLeft = Offset(centerX - barWidth - gap / 2f, chartHeight - incH),
                    size = Size(barWidth, incH.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = fmaColors.expense,
                    topLeft = Offset(centerX + gap / 2f, chartHeight - expH),
                    size = Size(barWidth, expH.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun CashFlowLineChart(
    valuesPoisha: List<Pair<String, Long>>,
    currencySymbol: String,
    privacyMode: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val fmaColors = LocalFmaColors.current
    if (valuesPoisha.size < 2) return

    val minVal = valuesPoisha.minOf { it.second }
    val maxVal = valuesPoisha.maxOf { it.second }
    val range = (maxVal - minVal).coerceAtLeast(100L)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val stepX = size.width / (valuesPoisha.size - 1).coerceAtLeast(1)
            val padY = 12.dp.toPx()
            val usableH = (size.height - padY * 2).coerceAtLeast(10f)

            val coords = valuesPoisha.mapIndexed { idx, (_, value) ->
                val x = idx * stepX
                val norm = (value - minVal).toFloat() / range.toFloat()
                val y = size.height - padY - norm * usableH
                Offset(x, y)
            }

            val linePath = Path().apply {
                coords.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(primary.copy(alpha = 0.28f), primary.copy(alpha = 0.0f))
                )
            )
            drawPath(
                path = linePath,
                color = primary,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            coords.forEach { pt ->
                drawCircle(color = primary, radius = 4.dp.toPx(), center = pt)
                drawCircle(color = fmaColors.cardBorder, radius = 2.dp.toPx(), center = pt)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = valuesPoisha.first().first,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = CurrencyFormatter.formatCompact(valuesPoisha.last().second, currencySymbol, privacyMode),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = primary
            )
            Text(
                text = valuesPoisha.last().first,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ExpenseDonutChart(
    slices: List<DonutSlice>,
    currencySymbol: String,
    privacyMode: Boolean,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.amountPoisha }.coerceAtLeast(1L)
    var selectedId by remember { mutableStateOf<String?>(null) }
    val activeSlice = slices.firstOrNull { it.id == selectedId }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(148.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    val strokeW = 24.dp.toPx()
                    var startAngle = -90f
                    slices.forEach { slice ->
                        val sweep = (slice.amountPoisha.toFloat() / total.toFloat()) * 360f
                        val isSelected = selectedId == null || selectedId == slice.id
                        drawArc(
                            color = if (isSelected) slice.color else slice.color.copy(alpha = 0.28f),
                            startAngle = startAngle,
                            sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = activeSlice?.label ?: "Total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 84.dp)
                    )
                    Text(
                        text = CurrencyFormatter.formatCompact(
                            activeSlice?.amountPoisha ?: total,
                            currencySymbol,
                            privacyMode
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slices.take(6).forEachIndexed { idx, slice ->
                    val pct = (slice.amountPoisha.toDouble() / total.toDouble() * 100.0).toInt()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                selectedId = if (selectedId == slice.id) null else slice.id
                            }
                            .padding(vertical = 3.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(slice.color)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = slice.label,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun chartColorAt(index: Int): Color = ChartPalette[index % ChartPalette.size]
