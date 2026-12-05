package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.core.BiometricHelper
import com.example.core.LocalStrings
import com.example.ui.theme.FmaDimensions
import com.example.ui.theme.FmaSpacing
import com.example.ui.theme.TabularFigureStyle
import com.example.ui.theme.fmaColors

@Composable
fun PinLockScreen(
    biometricEnabled: Boolean,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlock: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val colors = MaterialTheme.fmaColors
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val biometricAvailable = remember(context) { BiometricHelper.isBiometricAvailable(context) }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled && biometricAvailable && context is FragmentActivity) {
            BiometricHelper.authenticate(
                activity = context,
                title = s.appName,
                subtitle = s.unlockWithBiometrics,
                negativeButtonText = s.enterPin,
                onSuccess = onBiometricUnlock,
                onError = { errorMsg = it }
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = FmaSpacing.xl, vertical = FmaSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(colors.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = s.enterPin,
                    tint = colors.accent,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(FmaSpacing.lg))

            Text(
                text = s.appName,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colors.primaryText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = s.enterPin,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(FmaSpacing.xxl))

            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                repeat(4) { idx ->
                    val filled = idx < entered.length
                    val isError = errorMsg != null
                    val dotColor by animateColorAsState(
                        targetValue = when {
                            isError -> colors.expense
                            filled -> colors.accent
                            else -> colors.elevatedSurface
                        },
                        animationSpec = tween(160),
                        label = "pinDotColor"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (filled) 1.15f else 1f,
                        animationSpec = tween(160),
                        label = "pinDotScale"
                    )
                    Surface(
                        modifier = Modifier
                            .size(16.dp)
                            .scale(scale),
                        shape = CircleShape,
                        color = dotColor,
                        border = BorderStroke(
                            width = FmaDimensions.borderThin,
                            color = when {
                                isError -> colors.expense
                                filled -> colors.accent
                                else -> colors.border
                            }
                        )
                    ) {}
                }
            }

            Box(
                modifier = Modifier
                    .height(36.dp)
                    .padding(top = FmaSpacing.md),
                contentAlignment = Alignment.Center
            ) {
                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        color = colors.expense,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(FmaSpacing.lg))

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("BIO", "0", "DEL")
            )

            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    row.forEach { key ->
                        when (key) {
                            "BIO" -> {
                                if (biometricEnabled && biometricAvailable && context is FragmentActivity) {
                                    Surface(
                                        onClick = {
                                            BiometricHelper.authenticate(
                                                activity = context,
                                                title = s.appName,
                                                subtitle = s.unlockWithBiometrics,
                                                negativeButtonText = s.cancel,
                                                onSuccess = onBiometricUnlock,
                                                onError = { errorMsg = it }
                                            )
                                        },
                                        shape = CircleShape,
                                        color = colors.accentContainer,
                                        border = BorderStroke(FmaDimensions.borderThin, colors.accent.copy(alpha = 0.25f)),
                                        modifier = Modifier
                                            .size(72.dp)
                                            .testTag("biometric_unlock_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Fingerprint,
                                                contentDescription = s.unlockWithBiometrics,
                                                tint = colors.accent,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.size(72.dp))
                                }
                            }
                            "DEL" -> {
                                Surface(
                                    onClick = {
                                        if (entered.isNotEmpty()) {
                                            entered = entered.dropLast(1)
                                            errorMsg = null
                                        }
                                    },
                                    shape = CircleShape,
                                    color = colors.elevatedSurface,
                                    border = BorderStroke(FmaDimensions.borderThin, colors.border),
                                    modifier = Modifier
                                        .size(72.dp)
                                        .testTag("pin_backspace_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = "Backspace",
                                            tint = colors.primaryText,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                            else -> {
                                Surface(
                                    onClick = {
                                        if (entered.length < 4) {
                                            entered += key
                                            errorMsg = null
                                            if (entered.length == 4) {
                                                if (!onVerifyPin(entered)) {
                                                    errorMsg = "Incorrect PIN. Try again."
                                                    entered = ""
                                                }
                                            }
                                        }
                                    },
                                    shape = CircleShape,
                                    color = colors.surface,
                                    border = BorderStroke(FmaDimensions.borderThin, colors.border),
                                    shadowElevation = if (colors.isDark) 0.dp else 1.dp,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .testTag("pin_key_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.headlineSmall.merge(TabularFigureStyle),
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.primaryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
