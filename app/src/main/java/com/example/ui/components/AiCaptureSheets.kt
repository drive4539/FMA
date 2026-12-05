package com.example.ui.components

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.AppLanguage
import com.example.core.CurrencyFormatter
import com.example.core.DateTimeUtils
import com.example.core.LocalStrings
import com.example.data.ai.ParsedReceiptResult
import com.example.data.ai.ParsedSmsResult
import com.example.data.local.*
import com.example.ui.theme.FmaRadius
import com.example.ui.theme.FmaSpacing
import com.example.ui.theme.fmaColors
import com.example.ui.viewmodel.AiTaskState
import java.io.File

@Composable
fun SmartSmsParserDialog(
    smsState: AiTaskState<ParsedSmsResult>,
    wallets: List<WalletEntity>,
    categories: List<CategoryEntity>,
    language: AppLanguage,
    currencySymbol: String,
    onParseSms: (String) -> Unit,
    onConfirmSave: (
        type: TransactionType,
        amountPoisha: Long,
        walletId: String,
        categoryId: String?,
        timestamp: Long,
        description: String,
        notes: String,
        referenceId: String?
    ) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    val activeWallets = wallets.filter { !it.isArchived }
    var rawSms by remember { mutableStateOf("") }

    FMABottomSheet(
        title = s.smartSmsParser,
        subtitle = "bKash, Nagad, Rocket, bank or card SMS",
        onDismiss = {
            onReset()
            onDismiss()
        }
    ) {
        FMAInputField(
            value = rawSms,
            onValueChange = { rawSms = it },
            label = s.pasteSmsHint,
            singleLine = false,
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.testTag("sms_input_field")
        )

        FMAButton(
            text = s.parseWithAi,
            onClick = { onParseSms(rawSms) },
            enabled = rawSms.isNotBlank(),
            isLoading = smsState is AiTaskState.Loading,
            icon = Icons.Rounded.AutoAwesome,
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("parse_sms_btn")
        )

        when (smsState) {
            is AiTaskState.Loading -> {
                FMALoadingState(message = s.loadingLabel)
            }
            is AiTaskState.Error -> {
                FMAErrorState(
                    message = smsState.message,
                    onRetry = if (rawSms.isNotBlank()) {
                        { onParseSms(rawSms) }
                    } else null
                )
            }
            is AiTaskState.Success -> {
                val parsed = smsState.data
                if (smsState.duplicateReferenceDetected) {
                    FMACard(
                        containerColor = colors.warningContainer,
                        borderColor = colors.warning.copy(alpha = 0.4f),
                        contentPadding = PaddingValues(FmaSpacing.md),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = colors.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = s.duplicateRefWarning,
                                color = colors.warning,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                var txType by remember(parsed) {
                    mutableStateOf(
                        when (parsed.transactionType.uppercase()) {
                            "INCOME" -> TransactionType.INCOME
                            "TRANSFER" -> TransactionType.TRANSFER
                            else -> TransactionType.EXPENSE
                        }
                    )
                }
                var amountText by remember(parsed) { mutableStateOf(String.format("%.2f", parsed.amountTaka)) }
                var desc by remember(parsed) { mutableStateOf(parsed.merchantOrSender) }
                var refId by remember(parsed) { mutableStateOf(parsed.referenceId) }
                var notes by remember(parsed) { mutableStateOf(parsed.notes) }

                val matchedWallet = activeWallets.firstOrNull {
                    it.name.contains(parsed.suggestedWalletHint, ignoreCase = true) ||
                        it.type.name.contains(parsed.suggestedWalletHint, ignoreCase = true)
                } ?: activeWallets.firstOrNull()
                var selectedWalletId by remember(parsed) { mutableStateOf(matchedWallet?.id ?: "") }

                val matchedCat = categories.firstOrNull {
                    it.nameEn.equals(parsed.suggestedCategoryName, ignoreCase = true)
                } ?: categories.firstOrNull {
                    it.type == if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                }
                var selectedCatId by remember(parsed) { mutableStateOf(matchedCat?.id) }

                FMACard(
                    containerColor = colors.elevatedSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = s.reviewAndConfirm,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.sm))

                    Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                        listOf(TransactionType.EXPENSE to s.expense, TransactionType.INCOME to s.income).forEach { (t, lbl) ->
                            val selected = txType == t
                            FilterChip(
                                selected = selected,
                                onClick = { txType = t },
                                label = { Text(lbl) },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (t == TransactionType.INCOME) colors.income else colors.expense,
                                    selectedLabelColor = androidx.compose.ui.graphics.Color.White,
                                    containerColor = colors.surface,
                                    labelColor = colors.secondaryText
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    FMAInputField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = "${s.amount} ($currencySymbol)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    FMAInputField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = s.description
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    FMAInputField(
                        value = refId,
                        onValueChange = { refId = it },
                        label = "Reference / TrxID"
                    )

                    if (activeWallets.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(FmaSpacing.sm))
                        Text(
                            text = s.wallet,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.secondaryText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
                        ) {
                            activeWallets.forEach { w ->
                                FilterChip(
                                    selected = selectedWalletId == w.id,
                                    onClick = { selectedWalletId = w.id },
                                    label = { Text(w.name, maxLines = 1) },
                                    shape = CircleShape
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    val parsedPoisha = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L
                    FMAButton(
                        text = s.confirm,
                        onClick = {
                            if (parsedPoisha > 0L && selectedWalletId.isNotBlank()) {
                                onConfirmSave(
                                    txType,
                                    parsedPoisha,
                                    selectedWalletId,
                                    selectedCatId,
                                    DateTimeUtils.parseIsoDateOrFallback(parsed.dateIso),
                                    desc,
                                    notes,
                                    refId.takeIf { it.isNotBlank() }
                                )
                                onReset()
                                onDismiss()
                            }
                        },
                        enabled = activeWallets.isNotEmpty() && parsedPoisha > 0L,
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_sms_save_btn")
                    )
                }
            }
            else -> Unit
        }
    }
}

@Composable
fun AiReceiptScannerDialog(
    receiptState: AiTaskState<ParsedReceiptResult>,
    wallets: List<WalletEntity>,
    categories: List<CategoryEntity>,
    currencySymbol: String,
    onScanBitmap: (Bitmap) -> Unit,
    onConfirmSave: (
        amountPoisha: Long,
        walletId: String,
        categoryId: String?,
        timestamp: Long,
        description: String,
        notes: String
    ) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val colors = MaterialTheme.fmaColors
    val activeWallets = wallets.filter { !it.isArchived }

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var localMediaError by remember { mutableStateOf<String?>(null) }

    fun loadScaledBitmap(uri: Uri): Bitmap? {
        return try {
            val maxDim = 1280
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                    decoder.isMutableRequired = true
                    val w = info.size.width
                    val h = info.size.height
                    if (w > 0 && h > 0) {
                        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h, 1f)
                        if (ratio < 1f) {
                            decoder.setTargetSize(
                                (w * ratio).toInt().coerceAtLeast(1),
                                (h * ratio).toInt().coerceAtLeast(1)
                            )
                        }
                    }
                }
            } else {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                var sampleSize = 1
                val w = boundsOpts.outWidth
                val h = boundsOpts.outHeight
                while (w / sampleSize > maxDim || h / sampleSize > maxDim) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val sampled = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return null
                val ratio = minOf(maxDim.toFloat() / sampled.width, maxDim.toFloat() / sampled.height, 1f)
                if (ratio < 1f) {
                    Bitmap.createScaledBitmap(
                        sampled,
                        (sampled.width * ratio).toInt().coerceAtLeast(1),
                        (sampled.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else sampled
            }
        } catch (_: Throwable) {
            localMediaError = "Could not load the selected image on this device."
            null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            localMediaError = null
            selectedBitmap = loadScaledBitmap(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = tempCameraUri
        if (success && uri != null) {
            localMediaError = null
            selectedBitmap = loadScaledBitmap(uri)
        }
    }

    FMABottomSheet(
        title = s.aiReceiptScanner,
        subtitle = s.receiptPrivacyNote,
        onDismiss = {
            onReset()
            onDismiss()
        }
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
            modifier = Modifier.fillMaxWidth()
        ) {
            FMAOutlinedButton(
                text = s.uploadReceiptPhoto,
                icon = Icons.Rounded.PhotoLibrary,
                onClick = {
                    try {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    } catch (_: ActivityNotFoundException) {
                        localMediaError = "No photo picker available on this device."
                    } catch (e: Exception) {
                        localMediaError = e.localizedMessage ?: "Unable to open photo picker."
                    }
                },
                modifier = Modifier.weight(1f)
            )
            FMAOutlinedButton(
                text = s.captureReceiptCamera,
                icon = Icons.Rounded.CameraAlt,
                onClick = {
                    try {
                        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
                        val file = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        tempCameraUri = uri
                        cameraLauncher.launch(uri)
                    } catch (_: ActivityNotFoundException) {
                        localMediaError = "No camera app available on this device."
                    } catch (e: Exception) {
                        localMediaError = e.localizedMessage ?: "Unable to open camera."
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        localMediaError?.let { err ->
            FMAErrorState(message = err)
        }

        selectedBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Receipt Preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(FmaRadius.md))
            )
            FMAButton(
                text = s.scanReceiptWithAi,
                onClick = { onScanBitmap(bmp) },
                isLoading = receiptState is AiTaskState.Loading,
                icon = Icons.Rounded.DocumentScanner,
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier.fillMaxWidth()
            )
        }

        when (receiptState) {
            is AiTaskState.Loading -> {
                FMALoadingState(message = s.loadingLabel)
            }
            is AiTaskState.Error -> {
                FMAErrorState(
                    message = receiptState.message,
                    onRetry = selectedBitmap?.let { bmp -> { onScanBitmap(bmp) } }
                )
            }
            is AiTaskState.Success -> {
                val parsed = receiptState.data
                var merchant by remember(parsed) { mutableStateOf(parsed.merchantName) }
                var totalText by remember(parsed) { mutableStateOf(String.format("%.2f", parsed.totalAmountTaka)) }
                var notes by remember(parsed) {
                    val itemsBlock = if (parsed.items.isNotEmpty()) parsed.items.joinToString(", ") else ""
                    mutableStateOf(listOf(parsed.notes, itemsBlock).filter { it.isNotBlank() }.joinToString(" | "))
                }
                var selectedWalletId by remember(parsed) { mutableStateOf(activeWallets.firstOrNull()?.id ?: "") }
                val matchedCat = categories.firstOrNull {
                    it.nameEn.equals(parsed.suggestedCategoryName, ignoreCase = true)
                } ?: categories.firstOrNull { it.type == CategoryType.EXPENSE }

                FMACard(
                    containerColor = colors.elevatedSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = s.reviewAndConfirm,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    FMAInputField(
                        value = merchant,
                        onValueChange = { merchant = it },
                        label = s.description
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    FMAInputField(
                        value = totalText,
                        onValueChange = { totalText = it },
                        label = "${s.amount} ($currencySymbol)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    FMAInputField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = s.extractedItems,
                        singleLine = false,
                        maxLines = 3
                    )

                    if (activeWallets.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(FmaSpacing.sm))
                        Text(
                            text = s.wallet,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.secondaryText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
                        ) {
                            activeWallets.forEach { w ->
                                FilterChip(
                                    selected = selectedWalletId == w.id,
                                    onClick = { selectedWalletId = w.id },
                                    label = { Text(w.name, maxLines = 1) },
                                    shape = CircleShape
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    val parsedPoisha = CurrencyFormatter.parseInputToPoisha(totalText) ?: 0L
                    FMAButton(
                        text = s.confirm,
                        onClick = {
                            if (parsedPoisha > 0L && selectedWalletId.isNotBlank()) {
                                onConfirmSave(
                                    parsedPoisha,
                                    selectedWalletId,
                                    matchedCat?.id,
                                    DateTimeUtils.parseIsoDateOrFallback(parsed.dateIso),
                                    merchant,
                                    notes
                                )
                                onReset()
                                onDismiss()
                            }
                        },
                        enabled = activeWallets.isNotEmpty() && parsedPoisha > 0L,
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            else -> Unit
        }
    }
}
