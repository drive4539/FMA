package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyFormatter
import com.example.core.LocalStrings
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.FmaRadius
import com.example.ui.theme.FmaSpacing
import com.example.ui.theme.TabularFigureStyle
import com.example.ui.theme.fmaColors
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
    val colors = MaterialTheme.fmaColors
    val s = LocalStrings.current
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(360),
        label = "bar_anim"
    )
    if (points.isEmpty()) return

    val maxVal = points.maxOf { max(it.incomePoisha, it.expensePoisha) }.coerceAtLeast(100L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.lg)) {
                LegendDot(color = colors.income, label = s.income)
                LegendDot(color = colors.expense, label = s.expense)
            }
            Text(
                text = CurrencyFormatter.formatCompact(maxVal, currencySymbol, privacyMode),
                style = MaterialTheme.typography.labelSmall.merge(TabularFigureStyle),
                color = colors.secondaryText
            )
        }
        Spacer(modifier = Modifier.height(FmaSpacing.md))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
        ) {
            val count = points.size
            val groupWidth = size.width / count
            val barWidth = (groupWidth * 0.28f).coerceAtMost(20.dp.toPx())
            val gap = (barWidth * 0.28f)
            val chartHeight = size.height - 6.dp.toPx()

            for (i in 0..3) {
                val y = chartHeight * (i / 3f)
                drawLine(
                    color = colors.border.copy(alpha = 0.65f),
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
                    color = colors.income,
                    topLeft = Offset(centerX - barWidth - gap / 2f, chartHeight - incH),
                    size = Size(barWidth, incH.coerceAtLeast(3f)),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = colors.expense,
                    topLeft = Offset(centerX + gap / 2f, chartHeight - expH),
                    size = Size(barWidth, expH.coerceAtLeast(3f)),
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
                    color = colors.secondaryText,
                    textAlign = TextAlign.Center,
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
    val colors = MaterialTheme.fmaColors
    val lineColor = colors.accent
    if (valuesPoisha.size < 2) return

    val minVal = valuesPoisha.minOf { it.second }
    val maxVal = valuesPoisha.maxOf { it.second }
    val range = (maxVal - minVal).coerceAtLeast(100L)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            val stepX = size.width / (valuesPoisha.size - 1).coerceAtLeast(1)
            val padY = 12.dp.toPx()
            val usableH = (size.height - padY * 2).coerceAtLeast(10f)

            for (i in 0..2) {
                val y = padY + usableH * (i / 2f)
                drawLine(
                    color = colors.border.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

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
                    colors = listOf(lineColor.copy(alpha = 0.24f), lineColor.copy(alpha = 0.0f))
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            coords.forEach { pt ->
                drawCircle(color = colors.surface, radius = 5.dp.toPx(), center = pt)
                drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = pt)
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
                color = colors.secondaryText
            )
            Text(
                text = CurrencyFormatter.formatCompact(valuesPoisha.last().second, currencySymbol, privacyMode),
                style = MaterialTheme.typography.labelSmall.merge(TabularFigureStyle),
                fontWeight = FontWeight.SemiBold,
                color = lineColor
            )
            Text(
                text = valuesPoisha.last().first,
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText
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
    val colors = MaterialTheme.fmaColors
    val total = slices.sumOf { it.amountPoisha }.coerceAtLeast(1L)
    var selectedId by remember { mutableStateOf<String?>(null) }
    val activeSlice = slices.firstOrNull { it.id == selectedId }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val stackVertically = maxWidth < 330.dp
        val donutBox: @Composable () -> Unit = {
            Box(
                modifier = Modifier.size(144.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    val strokeW = 22.dp.toPx()
                    var startAngle = -90f
                    slices.forEach { slice ->
                        val sweep = (slice.amountPoisha.toFloat() / total.toFloat()) * 360f
                        val isSelected = selectedId == null || selectedId == slice.id
                        drawArc(
                            color = if (isSelected) slice.color else slice.color.copy(alpha = 0.25f),
                            startAngle = startAngle,
                            sweepAngle = (sweep - 2.2f).coerceAtLeast(1.2f),
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        startAngle += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = activeSlice?.label ?: "Total",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 80.dp)
                    )
                    Text(
                        text = CurrencyFormatter.formatCompact(
                            activeSlice?.amountPoisha ?: total,
                            currencySymbol,
                            privacyMode
                        ),
                        style = MaterialTheme.typography.titleSmall.merge(TabularFigureStyle),
                        fontWeight = FontWeight.Bold,
                        color = colors.primaryText
                    )
                }
            }
        }

        val legendList: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slices.take(6).forEach { slice ->
                    val pct = (slice.amountPoisha.toDouble() / total.toDouble() * 100.0).toInt()
                    val isSelected = selectedId == slice.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FmaRadius.xs))
                            .background(if (isSelected) colors.elevatedSurface else Color.Transparent)
                            .clickable {
                                selectedId = if (selectedId == slice.id) null else slice.id
                            }
                            .padding(vertical = 4.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(slice.color)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = slice.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall.merge(TabularFigureStyle),
                            fontWeight = FontWeight.SemiBold,
                            color = colors.secondaryText
                        )
                    }
                }
            }
        }

        if (stackVertically) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FmaSpacing.md)
            ) {
                donutBox()
                legendList(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.lg)
            ) {
                donutBox()
                legendList(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val colors = MaterialTheme.fmaColors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
    }
}

fun chartColorAt(index: Int): Color = ChartPalette[index % ChartPalette.size]
