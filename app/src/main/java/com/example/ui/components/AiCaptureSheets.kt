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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import com.example.ui.theme.LocalFmaColors
import com.example.ui.viewmodel.AiTaskState
import java.io.File
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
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
    val activeWallets = wallets.filter { !it.isArchived }
    var rawSms by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = {
            onReset()
            onDismiss()
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Sms, contentDescription = s.smartSmsParser, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(s.smartSmsParser)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = rawSms,
                    onValueChange = { rawSms = it },
                    label = { Text(s.pasteSmsHint) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("sms_input_field")
                )

                Button(
                    onClick = { onParseSms(rawSms) },
                    enabled = rawSms.isNotBlank() && smsState !is AiTaskState.Loading,
                    modifier = Modifier.fillMaxWidth().testTag("parse_sms_btn")
                ) {
                    if (smsState is AiTaskState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(s.parseWithAi)
                }

                when (smsState) {
                    is AiTaskState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = smsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    is AiTaskState.Success -> {
                        val parsed = smsState.data
                        if (smsState.duplicateReferenceDetected) {
                            Surface(
                                color = LocalFmaColors.current.warningContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = s.duplicateRefWarning,
                                    color = LocalFmaColors.current.warning,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Text(s.reviewAndConfirm, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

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

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(TransactionType.EXPENSE to s.expense, TransactionType.INCOME to s.income).forEach { (t, lbl) ->
                                FilterChip(selected = txType == t, onClick = { txType = t }, label = { Text(lbl) })
                            }
                        }

                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text("${s.amount} ($currencySymbol)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = desc,
                            onValueChange = { desc = it },
                            label = { Text(s.description) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = refId,
                            onValueChange = { refId = it },
                            label = { Text("Reference / TrxID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (activeWallets.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                activeWallets.take(3).forEach { w ->
                                    FilterChip(
                                        selected = selectedWalletId == w.id,
                                        onClick = { selectedWalletId = w.id },
                                        label = { Text(w.name, maxLines = 1) }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val poisha = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L
                                if (poisha > 0L && selectedWalletId.isNotBlank()) {
                                    onConfirmSave(
                                        txType,
                                        poisha,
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
                            enabled = activeWallets.isNotEmpty() && (CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L) > 0L,
                            modifier = Modifier.fillMaxWidth().testTag("confirm_sms_save_btn")
                        ) {
                            Text(s.confirm)
                        }
                    }
                    else -> Unit
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = {
                onReset()
                onDismiss()
            }) { Text(s.close) }
        }
    )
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

    AlertDialog(
        onDismissRequest = {
            onReset()
            onDismiss()
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DocumentScanner, contentDescription = s.aiReceiptScanner, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(s.aiReceiptScanner)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = s.receiptPrivacyNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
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
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = s.uploadReceiptPhoto, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.uploadReceiptPhoto, maxLines = 1)
                    }
                    OutlinedButton(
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
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = s.captureReceiptCamera, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.captureReceiptCamera, maxLines = 1)
                    }
                }

                localMediaError?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                selectedBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Receipt Preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                    Button(
                        onClick = { onScanBitmap(bmp) },
                        enabled = receiptState !is AiTaskState.Loading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (receiptState is AiTaskState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(s.scanReceiptWithAi)
                    }
                }

                when (receiptState) {
                    is AiTaskState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = receiptState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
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

                        Text(s.reviewAndConfirm, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        OutlinedTextField(
                            value = merchant,
                            onValueChange = { merchant = it },
                            label = { Text(s.description) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = totalText,
                            onValueChange = { totalText = it },
                            label = { Text("${s.amount} ($currencySymbol)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text(s.extractedItems) },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (activeWallets.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                activeWallets.take(3).forEach { w ->
                                    FilterChip(
                                        selected = selectedWalletId == w.id,
                                        onClick = { selectedWalletId = w.id },
                                        label = { Text(w.name, maxLines = 1) }
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = {
                                val poisha = CurrencyFormatter.parseInputToPoisha(totalText) ?: 0L
                                if (poisha > 0L && selectedWalletId.isNotBlank()) {
                                    onConfirmSave(
                                        poisha,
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
                            enabled = activeWallets.isNotEmpty() && (CurrencyFormatter.parseInputToPoisha(totalText) ?: 0L) > 0L,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.confirm)
                        }
                    }
                    else -> Unit
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = {
                onReset()
                onDismiss()
            }) { Text(s.close) }
        }
    )
}
