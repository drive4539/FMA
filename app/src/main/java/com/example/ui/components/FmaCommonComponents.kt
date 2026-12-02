package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyFormatter
import com.example.core.LocalStrings
import com.example.data.local.WalletType
import com.example.ui.theme.LocalFmaColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun FmaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    val border = BorderStroke(1.dp, LocalFmaColors.current.cardBorder.copy(alpha = 0.7f))
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = if (LocalFmaColors.current.isDark) 0.dp else 1.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    } else {
        Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = if (LocalFmaColors.current.isDark) 0.dp else 1.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun AmountText(
    poisha: Long,
    currencySymbol: String,
    privacyMode: Boolean,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    showSign: Boolean = false,
    modifier: Modifier = Modifier
) {
    Text(
        text = CurrencyFormatter.formatPoisha(poisha, currencySymbol, privacyMode, showSign),
        style = style.copy(fontFamily = MonoFontFamily),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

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
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    FmaCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                FilledTonalButton(onClick = onAction) {
                    Text(actionLabel)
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
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = s.confirmDeleteTitle) },
        title = { Text(s.confirmDeleteTitle) },
        text = { Text(s.confirmDeleteMessage) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text(s.delete)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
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
