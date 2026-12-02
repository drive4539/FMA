package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import com.example.ui.theme.LocalFmaColors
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
    val fmaColors = LocalFmaColors.current
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode
    val isBn = state.settings.language == AppLanguage.BN
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.weight(1f).testTag("create_budget_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.createBudget)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.createBudget, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = {
                        showAiDialog = true
                        onRequestAiSuggestions()
                    },
                    modifier = Modifier.weight(1f).testTag("ai_budget_suggest_btn")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = s.aiBudgetSuggestions, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.aiBudgetSuggestions, maxLines = 1)
                }
            }
        }

        if (state.budgetProgress.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.PieChart,
                    title = s.navBudgets,
                    subtitle = "Set an overall monthly budget or category limits with live spending warnings.",
                    actionLabel = s.createBudget,
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(state.budgetProgress, key = { it.budget.id }) { bp ->
                val cat = bp.budget.categoryId?.let { categoryMap[it] }
                val title = if (cat == null) s.overallMonthlyBudget else if (isBn) cat.nameBn else cat.nameEn
                val (badgeLabel, badgeBg, badgeFg) = when (bp.status) {
                    BudgetHealthStatus.EXCEEDED -> Triple(s.budgetExceeded, fmaColors.expenseContainer, fmaColors.expense)
                    BudgetHealthStatus.NEAR_LIMIT -> Triple(s.nearBudgetLimit, fmaColors.warningContainer, fmaColors.warning)
                    BudgetHealthStatus.NORMAL -> Triple(s.normalSpending, fmaColors.incomeContainer, fmaColors.income)
                }

                FmaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${DateTimeUtils.formatDate(bp.budget.startDate, state.settings.dateFormat)} – ${DateTimeUtils.formatDate(bp.budget.endDate, state.settings.dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(label = badgeLabel, containerColor = badgeBg, contentColor = badgeFg)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (bp.utilizationPercent / 100f).coerceIn(0f, 1f) },
                        color = badgeFg,
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("${s.utilized}: ${bp.utilizationPercent.toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(poisha = bp.spentPoisha, currencySymbol = sym, privacyMode = privacy, style = MaterialTheme.typography.titleSmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(s.dailyLimit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(poisha = bp.dailyAllowancePoisha, currencySymbol = sym, privacyMode = privacy, style = MaterialTheme.typography.titleSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(s.remaining, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                poisha = bp.remainingPoisha,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                color = if (bp.remainingPoisha < 0) fmaColors.expense else fmaColors.income,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { onDeleteBudget(bp.budget.id) },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text(s.delete)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateBudgetDialog(
            categories = state.categories.filter { it.type == CategoryType.EXPENSE },
            currencySymbol = sym,
            language = state.settings.language,
            onSave = { catId, period, start, end, limit, daily, warn ->
                onSaveBudget(null, catId, period, start, end, limit, daily, warn)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    if (showAiDialog) {
        AlertDialog(
            onDismissRequest = {
                onResetAiSuggestions()
                showAiDialog = false
            },
            title = { Text(s.aiBudgetSuggestions) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = fmaColors.warningContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = s.aiEstimateDisclaimer,
                            style = MaterialTheme.typography.bodySmall,
                            color = fmaColors.warning,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    when (aiBudgetState) {
                        is AiTaskState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp))
                                Text("Analyzing spending history...")
                            }
                        }
                        is AiTaskState.Error -> {
                            Text(aiBudgetState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                        is AiTaskState.Success -> {
                            val monthRange = DateTimeUtils.resolveRange(DateRangeFilter.THIS_MONTH)
                            aiBudgetState.data.forEach { item ->
                                FmaCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(item.categoryName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = CurrencyFormatter.formatPoisha((item.suggestedMonthlyLimitTaka * 100).roundToLong(), sym, privacy),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(item.rationale, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    val cat = state.categories.firstOrNull { it.nameEn.equals(item.categoryName, ignoreCase = true) }
                                    TextButton(onClick = {
                                        val limitPoisha = (item.suggestedMonthlyLimitTaka * 100).roundToLong()
                                        onSaveBudget(null, cat?.id, BudgetPeriod.MONTHLY, monthRange.first, monthRange.second, limitPoisha, limitPoisha / 30L, 80)
                                    }) {
                                        Text(s.add)
                                    }
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onResetAiSuggestions()
                    showAiDialog = false
                }) { Text(s.close) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateBudgetDialog(
    categories: List<CategoryEntity>,
    currencySymbol: String,
    language: AppLanguage,
    onSave: (String?, BudgetPeriod, Long, Long, Long, Long, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var selectedCatId by remember { mutableStateOf<String?>(null) }
    var period by remember { mutableStateOf(BudgetPeriod.MONTHLY) }
    var limitText by remember { mutableStateOf("") }
    var warnText by remember { mutableStateOf("80") }
    var catExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.createBudget) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        modifier = Modifier.menuAnchor().fillMaxWidth()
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
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("${s.budgetLimit} ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("budget_limit_input")
                )
                OutlinedTextField(
                    value = warnText,
                    onValueChange = { warnText = it },
                    label = { Text("Warning Threshold (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val limitPoisha = CurrencyFormatter.parseInputToPoisha(limitText) ?: 0L
            Button(
                onClick = {
                    val (start, end) = DateTimeUtils.resolveRange(DateRangeFilter.THIS_MONTH)
                    val daily = limitPoisha / DateTimeUtils.daysInMonth(System.currentTimeMillis()).coerceAtLeast(1)
                    onSave(selectedCatId, period, start, end, limitPoisha, daily, warnText.toIntOrNull() ?: 80)
                },
                enabled = limitPoisha > 0L,
                modifier = Modifier.testTag("budget_save_btn")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
