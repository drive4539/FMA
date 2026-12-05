package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyFormatter
import com.example.core.DateTimeUtils
import com.example.core.LocalStrings
import com.example.data.local.*
import com.example.ui.theme.*

// ==================================================
// CARDS & CONTAINERS
// ==================================================

@Composable
fun FMACard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.fmaColors.surface,
    borderColor: Color = MaterialTheme.fmaColors.border,
    contentPadding: PaddingValues = PaddingValues(FmaSpacing.cardPadding),
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.fmaColors.isDark
    val border = BorderStroke(FmaDimensions.borderThin, borderColor.copy(alpha = if (isDark) 0.9f else 0.85f))
    val shape = RoundedCornerShape(FmaRadius.lg)
    val elevation = if (isDark) FmaElevation.none else FmaElevation.subtle

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = elevation)
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = elevation)
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun FmaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.fmaColors.surface,
    content: @Composable ColumnScope.() -> Unit
) = FMACard(
    modifier = modifier,
    onClick = onClick,
    containerColor = containerColor,
    content = content
)

// ==================================================
// HERO BALANCE CARD
// ==================================================

@Composable
fun FMABalanceCard(
    title: String,
    balancePoisha: Long,
    currencySymbol: String,
    currencyCode: String,
    privacyMode: Boolean,
    onTogglePrivacy: () -> Unit,
    periodIncomePoisha: Long,
    periodExpensePoisha: Long,
    netWorthPoisha: Long,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fmaColors
    val s = LocalStrings.current
    val gradient = Brush.linearGradient(
        colors = if (colors.isDark) {
            listOf(Color(0xFF1A2B44), Color(0xFF132238), Color(0xFF112936))
        } else {
            listOf(Color(0xFF14243A), Color(0xFF1A304D), Color(0xFF163D49))
        }
    )

    val netPeriod = periodIncomePoisha - periodExpensePoisha
    val netPositive = netPeriod >= 0L

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FmaRadius.xl),
        border = BorderStroke(
            width = FmaDimensions.borderThin,
            color = if (colors.isDark) colors.border else Color.White.copy(alpha = 0.08f)
        ),
        shadowElevation = if (colors.isDark) 0.dp else 4.dp
    ) {
        Box(
            modifier = Modifier
                .background(gradient)
                .padding(horizontal = FmaSpacing.xl, vertical = FmaSpacing.xl)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = currencyCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.92f),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onTogglePrivacy,
                        modifier = Modifier
                            .size(FmaDimensions.minTouchTarget)
                            .testTag("hero_privacy_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (privacyMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (privacyMode) s.showBalance else s.hideBalance,
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                FMAAmountText(
                    poisha = balancePoisha,
                    currencySymbol = currencySymbol,
                    privacyMode = privacyMode,
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.totalNetWorth,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        FMAAmountText(
                            poisha = netWorthPoisha,
                            currencySymbol = currencySymbol,
                            privacyMode = privacyMode,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }

                    Surface(
                        color = (if (netPositive) colors.accent else colors.expense).copy(alpha = 0.22f),
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (netPositive) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                tint = if (netPositive) Color(0xFF6EF3C6) else Color(0xFFFFA6AF),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${s.netFlow}: ${
                                    CurrencyFormatter.formatCompact(
                                        netPeriod,
                                        currencySymbol,
                                        privacyMode
                                    )
                                }",
                                style = MaterialTheme.typography.labelSmall.merge(TabularFigureStyle),
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==================================================
// SECTION HEADER & TYPOGRAPHY HELPERS
// ==================================================

@Composable
fun FMASectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fmaColors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) = FMASectionHeader(title = title, actionLabel = actionLabel, onAction = onAction, modifier = modifier)

@Composable
fun FMAAmountText(
    poisha: Long,
    currencySymbol: String,
    privacyMode: Boolean,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.fmaColors.primaryText,
    showSign: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val formatted = if (compact) {
        CurrencyFormatter.formatCompact(poisha, currencySymbol, privacyMode)
    } else {
        CurrencyFormatter.formatPoisha(poisha, currencySymbol, privacyMode, showSign)
    }
    Text(
        text = formatted,
        style = style.merge(TabularFigureStyle),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun AmountText(
    poisha: Long,
    currencySymbol: String,
    privacyMode: Boolean,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.fmaColors.primaryText,
    showSign: Boolean = false,
    modifier: Modifier = Modifier
) = FMAAmountText(
    poisha = poisha,
    currencySymbol = currencySymbol,
    privacyMode = privacyMode,
    style = style,
    color = color,
    showSign = showSign,
    modifier = modifier
)

// ==================================================
// BUTTONS & INPUTS
// ==================================================

@Composable
fun FMAButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = RoundedCornerShape(FmaRadius.sm),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = FmaSpacing.lg, vertical = FmaSpacing.md),
        modifier = modifier.heightIn(min = FmaDimensions.buttonHeight)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = contentColor
            )
            Spacer(modifier = Modifier.width(FmaSpacing.sm))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(FmaSpacing.sm))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FMAOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    contentColor: Color = MaterialTheme.fmaColors.primaryText
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(FmaRadius.sm),
        border = BorderStroke(FmaDimensions.borderThin, MaterialTheme.fmaColors.border),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = FmaSpacing.lg, vertical = FmaSpacing.md),
        modifier = modifier.heightIn(min = FmaDimensions.buttonHeight)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(FmaSpacing.sm))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FMAInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    errorText: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val colors = MaterialTheme.fmaColors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = colors.secondaryText) } },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        isError = errorText != null,
        supportingText = errorText?.let { { Text(it, color = colors.expense) } },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        enabled = enabled,
        readOnly = readOnly,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(FmaRadius.sm),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.border,
            focusedLabelColor = colors.accent,
            unfocusedLabelColor = colors.secondaryText,
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface
        ),
        modifier = modifier.fillMaxWidth()
    )
}

// ==================================================
// TRANSACTIONS & WALLETS ITEMS
// ==================================================

@Composable
fun FMATransactionItem(
    tx: TransactionEntity,
    category: CategoryEntity?,
    wallet: WalletEntity?,
    targetWallet: WalletEntity?,
    isBengali: Boolean,
    currencySymbol: String,
    privacyMode: Boolean,
    use12Hour: Boolean,
    timeZoneId: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCardContainer: Boolean = true
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    val title = tx.description.ifBlank {
        when (tx.type) {
            TransactionType.INCOME -> if (isBengali) category?.nameBn ?: s.income else category?.nameEn ?: s.income
            TransactionType.EXPENSE -> if (isBengali) category?.nameBn ?: s.expense else category?.nameEn ?: s.expense
            TransactionType.TRANSFER -> "${wallet?.name.orEmpty()} → ${targetWallet?.name.orEmpty()}"
            TransactionType.CREDIT_PAYMENT -> "${s.creditPayment}: ${targetWallet?.name.orEmpty()}"
            TransactionType.LOAN_REPAYMENT -> s.loanRepayment
            TransactionType.SAVINGS_TRANSFER -> s.savingsTransfer
        }
    }

    val amtColor = when (tx.type) {
        TransactionType.INCOME -> colors.income
        TransactionType.EXPENSE -> colors.expense
        else -> colors.savings
    }
    val signedPoisha = when (tx.type) {
        TransactionType.INCOME -> tx.amountPoisha
        TransactionType.EXPENSE -> -tx.amountPoisha
        else -> tx.amountPoisha
    }
    val showSign = tx.type == TransactionType.INCOME || tx.type == TransactionType.EXPENSE

    val iconTint = category?.let { Color(it.colorHex) } ?: amtColor
    val iconContainer = when (tx.type) {
        TransactionType.INCOME -> colors.incomeContainer
        TransactionType.EXPENSE -> category?.let { Color(it.colorHex).copy(alpha = 0.14f) } ?: colors.expenseContainer
        else -> colors.savingsContainer
    }
    val icon = when (tx.type) {
        TransactionType.TRANSFER, TransactionType.CREDIT_PAYMENT -> Icons.Rounded.SwapHoriz
        TransactionType.LOAN_REPAYMENT -> Icons.Rounded.Handshake
        TransactionType.SAVINGS_TRANSFER -> Icons.Rounded.Savings
        else -> categoryIconForKey(category?.iconKey ?: "category")
    }

    val catLabel = if (isBengali) category?.nameBn else category?.nameEn
    val timeLabel = DateTimeUtils.formatTime(tx.timestamp, use12Hour, timeZoneId)
    val subtitle = buildString {
        append(catLabel ?: wallet?.name ?: s.other)
        if (!catLabel.isNullOrBlank() && wallet != null) {
            append(" • ${wallet.name}")
        }
        append(" • $timeLabel")
    }

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(FmaDimensions.txIconContainer)
                    .clip(RoundedCornerShape(FmaRadius.sm))
                    .background(iconContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(FmaSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(FmaSpacing.sm))
            FMAAmountText(
                poisha = signedPoisha,
                currencySymbol = currencySymbol,
                privacyMode = privacyMode,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = amtColor,
                showSign = showSign
            )
        }
    }

    if (showCardContainer) {
        FMACard(
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = FmaSpacing.lg, vertical = FmaSpacing.md),
            modifier = modifier.fillMaxWidth()
        ) {
            rowContent()
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = FmaSpacing.lg, vertical = FmaSpacing.md)
        ) {
            rowContent()
        }
    }
}

@Composable
fun FMAWalletCard(
    wallet: WalletEntity,
    balancePoisha: Long,
    currencySymbol: String,
    privacyMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    val brandAccent = Color(wallet.colorHex)
    val isCredit = wallet.type == WalletType.CREDIT_CARD
    val outstanding = if (isCredit) (-balancePoisha).coerceAtLeast(0L) else 0L
    val utilization = if (isCredit && wallet.creditLimitPoisha > 0L) {
        (outstanding.toFloat() / wallet.creditLimitPoisha.toFloat()).coerceIn(0f, 1f)
    } else 0f

    FMACard(
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(FmaRadius.sm))
                    .background(brandAccent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = walletTypeIcon(wallet.type),
                    contentDescription = wallet.name,
                    tint = brandAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(FmaSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = wallet.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(walletTypeLabel(wallet.type))
                        if (wallet.maskedNumber.isNotBlank()) {
                            append(" •••• ${wallet.maskedNumber}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!compact) {
                Spacer(modifier = Modifier.width(FmaSpacing.sm))
                Column(horizontalAlignment = Alignment.End) {
                    FMAAmountText(
                        poisha = if (isCredit) outstanding else balancePoisha,
                        currencySymbol = currencySymbol,
                        privacyMode = privacyMode,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isCredit && outstanding > 0L) colors.expense else colors.primaryText
                    )
                    if (isCredit) {
                        Text(
                            text = s.outstandingBalance,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                    }
                }
            }
        }

        if (compact) {
            Spacer(modifier = Modifier.height(FmaSpacing.md))
            FMAAmountText(
                poisha = if (isCredit) outstanding else balancePoisha,
                currencySymbol = currencySymbol,
                privacyMode = privacyMode,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isCredit && outstanding > 0L) colors.expense else colors.primaryText
            )
            if (isCredit) {
                Text(
                    text = s.outstandingBalance,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText
                )
            }
        }

        if (isCredit && wallet.creditLimitPoisha > 0L && !compact) {
            Spacer(modifier = Modifier.height(FmaSpacing.md))
            LinearProgressIndicator(
                progress = { utilization },
                color = when {
                    utilization >= 0.85f -> colors.expense
                    utilization >= 0.60f -> colors.warning
                    else -> colors.accent
                },
                trackColor = colors.elevatedSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${s.availableCredit}: ${
                        CurrencyFormatter.formatCompact(
                            (wallet.creditLimitPoisha - outstanding).coerceAtLeast(0L),
                            currencySymbol,
                            privacyMode
                        )
                    }",
                    style = MaterialTheme.typography.labelSmall.merge(TabularFigureStyle),
                    color = colors.secondaryText
                )
                Text(
                    text = "${s.paymentDueDay}: ${wallet.paymentDueDay}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText
                )
            }
        }
    }
}

// ==================================================
// BOTTOM SHEET & NAVIGATION HELPERS
// ==================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FMABottomSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.fmaColors
    val s = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.primaryText,
        shape = RoundedCornerShape(topStart = FmaRadius.sheet, topEnd = FmaRadius.sheet),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.border)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = FmaSpacing.sheetPadding)
                .padding(bottom = FmaSpacing.xl)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.primaryText
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(FmaDimensions.minTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = s.close,
                        tint = colors.secondaryText
                    )
                }
            }
            Spacer(modifier = Modifier.height(FmaSpacing.md))
            HorizontalDivider(color = colors.border)
            Spacer(modifier = Modifier.height(FmaSpacing.lg))

            if (scrollable) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(FmaSpacing.md),
                    content = content
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(FmaSpacing.md),
                    content = content
                )
            }
        }
    }
}

@Composable
fun FMASelectorRow(
    items: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fmaColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
    ) {
        items.forEach { (key, label) ->
            val selected = key == selectedKey
            FilterChip(
                selected = selected,
                onClick = { onSelect(key) },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = if (colors.isDark) colors.accent else MaterialTheme.colorScheme.primary,
                    selectedLabelColor = if (colors.isDark) colors.onAccent else MaterialTheme.colorScheme.onPrimary,
                    containerColor = colors.surface,
                    labelColor = colors.secondaryText
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = colors.border,
                    selectedBorderColor = Color.Transparent
                )
            )
        }
    }
}

// ==================================================
// STATUS BADGES, EMPTY, LOADING, ERROR STATES
// ==================================================

@Composable
fun StatusBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = CircleShape,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun FMAEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fmaColors
    FMACard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = FmaSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colors.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = colors.accent,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(FmaSpacing.md))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.primaryText,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(FmaSpacing.lg))
                FMAButton(
                    text = actionLabel,
                    onClick = onAction,
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) = FMAEmptyState(
    icon = icon,
    title = title,
    subtitle = subtitle,
    actionLabel = actionLabel,
    onAction = onAction,
    modifier = modifier
)

@Composable
fun FMALoadingState(
    message: String? = null,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    FMACard(
        containerColor = colors.elevatedSurface,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = FmaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = colors.accent
            )
            Text(
                text = message ?: s.loadingLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.primaryText
            )
        }
    }
}

@Composable
fun FMAErrorState(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    FMACard(
        containerColor = colors.expenseContainer,
        borderColor = colors.expense.copy(alpha = 0.35f),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = colors.expense,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.expense,
                modifier = Modifier.weight(1f)
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text(
                        text = s.retry,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.expense,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        icon = {
            Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription = s.confirmDeleteTitle,
                tint = colors.expense
            )
        },
        title = { Text(s.confirmDeleteTitle, color = colors.primaryText) },
        text = { Text(s.confirmDeleteMessage, color = colors.secondaryText) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = colors.expense, contentColor = Color.White),
                shape = RoundedCornerShape(FmaRadius.sm)
            ) {
                Text(s.delete)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel, color = colors.secondaryText) }
        }
    )
}

fun walletTypeIcon(type: WalletType): ImageVector = when (type) {
    WalletType.CASH -> Icons.Rounded.Payments
    WalletType.BANK_ACCOUNT -> Icons.Rounded.AccountBalance
    WalletType.BKASH, WalletType.NAGAD, WalletType.ROCKET -> Icons.Rounded.PhoneAndroid
    WalletType.CREDIT_CARD, WalletType.DEBIT_CARD, WalletType.PREPAID_CARD -> Icons.Rounded.CreditCard
    WalletType.OTHER -> Icons.Rounded.AccountBalanceWallet
}

fun walletTypeLabel(type: WalletType): String = when (type) {
    WalletType.CASH -> "Cash"
    WalletType.BANK_ACCOUNT -> "Bank Account"
    WalletType.BKASH -> "bKash"
    WalletType.NAGAD -> "Nagad"
    WalletType.ROCKET -> "Rocket"
    WalletType.CREDIT_CARD -> "Credit Card"
    WalletType.DEBIT_CARD -> "Debit Card"
    WalletType.PREPAID_CARD -> "Prepaid Card"
    WalletType.OTHER -> "Other"
}

fun categoryIconForKey(key: String): ImageVector = when (key) {
    "work" -> Icons.Rounded.Work
    "store" -> Icons.Rounded.Store
    "laptop" -> Icons.Rounded.LaptopMac
    "trending_up" -> Icons.Rounded.TrendingUp
    "gift" -> Icons.Rounded.CardGiftcard
    "home" -> Icons.Rounded.Home
    "attach_money" -> Icons.Rounded.AttachMoney
    "restaurant", "cafe", "fastfood" -> Icons.Rounded.Restaurant
    "commute" -> Icons.Rounded.DirectionsBus
    "shopping_bag" -> Icons.Rounded.ShoppingBag
    "bolt" -> Icons.Rounded.Bolt
    "medical" -> Icons.Rounded.MedicalServices
    "school" -> Icons.Rounded.School
    "movie" -> Icons.Rounded.Movie
    "family" -> Icons.Rounded.FamilyRestroom
    "flight" -> Icons.Rounded.Flight
    "receipt" -> Icons.Rounded.ReceiptLong
    "spa" -> Icons.Rounded.Spa
    else -> Icons.Rounded.Category
}
