package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.*
import com.example.data.ai.BudgetSuggestionItem
import com.example.data.local.BudgetPeriod
import com.example.data.local.CategoryEntity
import com.example.data.local.CategoryType
import com.example.domain.BudgetHealthStatus
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.PlanningUiState
import kotlin.math.roundToLong

@Composable
fun BudgetsScreen(
    state: PlanningUiState,
    aiBudgetState: AiTaskState<List<BudgetSuggestionItem>>,
    onSaveBudget: (String?, String?, BudgetPeriod, Long, Long, Long, Long, Int) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onRequestAiSuggestions: () -> Unit,
    onResetAiSuggestions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode
    val isBn = state.settings.language == AppLanguage.BN
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }

    var showCreateSheet by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = FmaSpacing.screenHorizontal,
            end = FmaSpacing.screenHorizontal,
            top = FmaSpacing.md,
            bottom = FmaSpacing.bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FmaSpacing.md)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FMAButton(
                    text = s.createBudget,
                    icon = Icons.Rounded.Add,
                    onClick = { showCreateSheet = true },
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_budget_btn")
                )
                FMAOutlinedButton(
                    text = s.aiBudgetSuggestions,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = {
                        showAiSheet = true
                        onRequestAiSuggestions()
                    },
                    contentColor = colors.accent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_budget_suggest_btn")
                )
            }
        }

        if (state.budgetProgress.isEmpty()) {
            item {
                FMAEmptyState(
                    icon = Icons.Rounded.PieChart,
                    title = s.navBudgets,
                    subtitle = "Set an overall monthly budget or category limits with live spending warnings.",
                    actionLabel = s.createBudget,
                    onAction = { showCreateSheet = true }
                )
            }
        } else {
            items(state.budgetProgress, key = { it.budget.id }) { bp ->
                val cat = bp.budget.categoryId?.let { categoryMap[it] }
                val title = if (cat == null) s.overallMonthlyBudget else if (isBn) cat.nameBn else cat.nameEn
                val (badgeLabel, badgeBg, badgeFg) = when (bp.status) {
                    BudgetHealthStatus.EXCEEDED -> Triple(s.budgetExceeded, colors.expenseContainer, colors.expense)
                    BudgetHealthStatus.NEAR_LIMIT -> Triple(s.nearBudgetLimit, colors.warningContainer, colors.warning)
                    BudgetHealthStatus.NORMAL -> Triple(s.normalSpending, colors.incomeContainer, colors.income)
                }

                FMACard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primaryText
                            )
                            Text(
                                text = "${DateTimeUtils.formatDate(bp.budget.startDate, state.settings.dateFormat)} – ${DateTimeUtils.formatDate(bp.budget.endDate, state.settings.dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        StatusBadge(label = badgeLabel, containerColor = badgeBg, contentColor = badgeFg)
                    }
                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    LinearProgressIndicator(
                        progress = { (bp.utilizationPercent / 100f).coerceIn(0f, 1f) },
                        color = badgeFg,
                        trackColor = colors.elevatedSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("${s.utilized}: ${bp.utilizationPercent.toInt()}%", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            FMAAmountText(poisha = bp.spentPoisha, currencySymbol = sym, privacyMode = privacy, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(s.dailyLimit, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            FMAAmountText(poisha = bp.dailyAllowancePoisha, currencySymbol = sym, privacyMode = privacy, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(s.remaining, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            FMAAmountText(
                                poisha = bp.remainingPoisha,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                color = if (bp.remainingPoisha < 0) colors.expense else colors.income,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(FmaSpacing.xs))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { onDeleteBudget(bp.budget.id) },
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.expense)
                        ) {
                            Text(s.delete)
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateBudgetSheet(
            categories = state.categories.filter { it.type == CategoryType.EXPENSE },
            currencySymbol = sym,
            language = state.settings.language,
            onSave = { catId, period, start, end, limit, daily, warn ->
                onSaveBudget(null, catId, period, start, end, limit, daily, warn)
                showCreateSheet = false
            },
            onDismiss = { showCreateSheet = false }
        )
    }

    if (showAiSheet) {
        FMABottomSheet(
            title = s.aiBudgetSuggestions,
            onDismiss = {
                onResetAiSuggestions()
                showAiSheet = false
            }
        ) {
            FMACard(containerColor = colors.warningContainer, borderColor = colors.warning.copy(alpha = 0.35f)) {
                Text(
                    text = s.aiEstimateDisclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.warning
                )
            }

            when (aiBudgetState) {
                is AiTaskState.Loading -> {
                    FMALoadingState(message = "Analyzing spending history...")
                }
                is AiTaskState.Error -> {
                    FMAErrorState(
                        message = aiBudgetState.message,
                        onRetry = onRequestAiSuggestions
                    )
                }
                is AiTaskState.Success -> {
                    val monthRange = DateTimeUtils.resolveRange(DateRangeFilter.THIS_MONTH)
                    aiBudgetState.data.forEach { item ->
                        FMACard(containerColor = colors.elevatedSurface) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.categoryName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.primaryText)
                                FMAAmountText(
                                    poisha = (item.suggestedMonthlyLimitTaka * 100).roundToLong(),
                                    currencySymbol = sym,
                                    privacyMode = privacy,
                                    color = colors.accent,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(item.rationale, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            Spacer(modifier = Modifier.height(FmaSpacing.sm))
                            val cat = state.categories.firstOrNull { it.nameEn.equals(item.categoryName, ignoreCase = true) }
                            FMAButton(
                                text = s.add,
                                onClick = {
                                    val limitPoisha = (item.suggestedMonthlyLimitTaka * 100).roundToLong()
                                    onSaveBudget(null, cat?.id, BudgetPeriod.MONTHLY, monthRange.first, monthRange.second, limitPoisha, limitPoisha / 30L, 80)
                                },
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateBudgetSheet(
    categories: List<CategoryEntity>,
    currencySymbol: String,
    language: AppLanguage,
    onSave: (String?, BudgetPeriod, Long, Long, Long, Long, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    var selectedCatId by remember { mutableStateOf<String?>(null) }
    val period = BudgetPeriod.MONTHLY
    var limitText by remember { mutableStateOf("") }
    var warnText by remember { mutableStateOf("80") }
    var catExpanded by remember { mutableStateOf(false) }
    val limitPoisha = CurrencyFormatter.parseInputToPoisha(limitText) ?: 0L

    FMABottomSheet(
        title = s.createBudget,
        onDismiss = onDismiss
    ) {
        ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
            val label = selectedCatId?.let { id ->
                categories.firstOrNull { it.id == id }?.let { if (language == AppLanguage.BN) it.nameBn else it.nameEn }
            } ?: s.overallMonthlyBudget
            OutlinedTextField(
                value = label,
                onValueChange = {},
                readOnly = true,
                label = { Text(s.category) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catExpanded) },
                shape = RoundedCornerShape(FmaRadius.sm),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.border
                ),
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(s.overallMonthlyBudget) },
                    onClick = { selectedCatId = null; catExpanded = false }
                )
                categories.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(if (language == AppLanguage.BN) cat.nameBn else cat.nameEn) },
                        onClick = { selectedCatId = cat.id; catExpanded = false }
                    )
                }
            }
        }
        FMAInputField(
            value = limitText,
            onValueChange = { limitText = it },
            label = "${s.budgetLimit} ($currencySymbol)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.testTag("budget_limit_input")
        )
        FMAInputField(
            value = warnText,
            onValueChange = { warnText = it },
            label = "Warning Threshold (%)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
        ) {
            FMAOutlinedButton(text = s.cancel, onClick = onDismiss, modifier = Modifier.weight(1f))
            FMAButton(
                text = s.save,
                onClick = {
                    val (start, end) = DateTimeUtils.resolveRange(DateRangeFilter.THIS_MONTH)
                    val daily = limitPoisha / DateTimeUtils.daysInMonth(System.currentTimeMillis()).coerceAtLeast(1)
                    onSave(selectedCatId, period, start, end, limitPoisha, daily, warnText.toIntOrNull() ?: 80)
                },
                enabled = limitPoisha > 0L,
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier
                    .weight(1f)
                    .testTag("budget_save_btn")
            )
        }
    }
}
