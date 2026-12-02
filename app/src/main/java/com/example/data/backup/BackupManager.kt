package com.example.data.backup

import com.example.core.SecurityCrypto
import com.example.data.local.*
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID

@JsonClass(generateAdapter = true)
data class FullBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val wallets: List<WalletEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val quickActions: List<QuickActionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val loanPayments: List<LoanPaymentEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val savingsContributions: List<SavingsContributionEntity> = emptyList(),
    val depositPlans: List<DepositPlanEntity> = emptyList(),
    val depositInstallments: List<DepositInstallmentEntity> = emptyList(),
    val recurringTransactions: List<RecurringTransactionEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList()
) {
    fun totalRecords(): Int =
        wallets.size + categories.size + transactions.size + quickActions.size +
            budgets.size + loans.size + loanPayments.size + savingsGoals.size +
            savingsContributions.size + depositPlans.size + depositInstallments.size +
            recurringTransactions.size + reminders.size
}

data class RestoreSummary(
    val importedRecords: Int,
    val skippedDuplicates: Int,
    val backupTimestamp: Long
)

class BackupManager(
    private val db: FmaDatabase
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(FullBackupPayload::class.java)
    private val httpClient = OkHttpClient()

    suspend fun createSnapshot(): FullBackupPayload = withContext(Dispatchers.IO) {
        FullBackupPayload(
            schemaVersion = 1,
            exportedAt = System.currentTimeMillis(),
            wallets = db.walletDao().getAllOnce(),
            categories = db.categoryDao().getAllOnce(),
            transactions = db.transactionDao().getAllOnce(),
            quickActions = db.quickActionDao().getAllOnce(),
            budgets = db.budgetDao().getAllOnce(),
            loans = db.loanDao().getAllLoansOnce(),
            loanPayments = db.loanDao().getAllPaymentsOnce(),
            savingsGoals = db.savingsDao().getAllGoalsOnce(),
            savingsContributions = db.savingsDao().getAllContributionsOnce(),
            depositPlans = db.depositDao().getAllPlansOnce(),
            depositInstallments = db.depositDao().getAllInstallmentsOnce(),
            recurringTransactions = db.automationDao().getAllRecurringOnce(),
            reminders = db.automationDao().getAllRemindersOnce()
        )
    }

    suspend fun serializeToJson(): String {
        val payload = createSnapshot()
        return adapter.toJson(payload)
    }

    suspend fun exportEncryptedBackup(passphrase: String): ByteArray {
        val json = serializeToJson()
        val encrypted = SecurityCrypto.encryptBackup(json, passphrase)
        val checksum = SecurityCrypto.sha256Hex(json)
        val payload = adapter.fromJson(json)
        db.automationDao().upsertBackupMetadata(
            BackupMetadataEntity(
                id = "local_latest",
                provider = BackupProvider.LOCAL,
                lastBackupAt = System.currentTimeMillis(),
                status = "SUCCESS",
                recordCount = payload?.totalRecords() ?: 0,
                checksum = checksum
            )
        )
        return encrypted
    }

    suspend fun restoreFromEncrypted(
        encryptedBytes: ByteArray,
        passphrase: String,
        replaceExisting: Boolean = false
    ): RestoreSummary {
        val json = SecurityCrypto.decryptBackup(encryptedBytes, passphrase)
        return restoreFromJson(json, replaceExisting)
    }

    suspend fun restoreFromJson(
        json: String,
        replaceExisting: Boolean = false
    ): RestoreSummary = withContext(Dispatchers.IO) {
        val payload = adapter.fromJson(json)
            ?: throw IllegalArgumentException("Invalid backup JSON structure.")
        require(payload.schemaVersion >= 1) { "Unsupported backup schema version." }

        if (replaceExisting) {
            db.walletDao().deleteAll()
            db.categoryDao().deleteAll()
            db.transactionDao().deleteAll()
            db.quickActionDao().deleteAll()
            db.budgetDao().deleteAll()
            db.loanDao().deleteAllLoans()
            db.loanDao().deleteAllPayments()
            db.savingsDao().deleteAllGoals()
            db.savingsDao().deleteAllContributions()
            db.depositDao().deleteAllPlans()
            db.depositDao().deleteAllInstallments()
            db.automationDao().deleteAllRecurring()
            db.automationDao().deleteAllReminders()
        }

        val existingTxIds = db.transactionDao().getAllOnce().map { it.id }.toHashSet()
        val existingRefs = db.transactionDao().getAllOnce().mapNotNull { it.referenceId }.toHashSet()
        var skipped = 0

        val filteredTxs = payload.transactions.filter { tx ->
            val duplicateById = !replaceExisting && existingTxIds.contains(tx.id)
            val duplicateByRef = !replaceExisting && !tx.referenceId.isNullOrBlank() && existingRefs.contains(tx.referenceId)
            if (duplicateById || duplicateByRef) {
                skipped++
                false
            } else true
        }

        // Safe conflict resolution: only upsert records without blindly overwriting newer local transactions
        db.walletDao().upsertAll(payload.wallets)
        db.categoryDao().upsertAll(payload.categories)
        db.transactionDao().upsertAll(filteredTxs)
        db.quickActionDao().upsertAll(payload.quickActions)
        db.budgetDao().upsertAll(payload.budgets)
        db.loanDao().upsertAllLoans(payload.loans)
        db.loanDao().upsertAllPayments(payload.loanPayments)
        db.savingsDao().upsertAllGoals(payload.savingsGoals)
        db.savingsDao().upsertAllContributions(payload.savingsContributions)
        db.depositDao().upsertAllPlans(payload.depositPlans)
        db.depositDao().upsertAllInstallments(payload.depositInstallments)
        db.automationDao().upsertAllRecurring(payload.recurringTransactions)
        db.automationDao().upsertAllReminders(payload.reminders)

        if (db.categoryDao().getAllOnce().isEmpty()) {
            FmaDatabase.seedDefaults(db)
        }

        RestoreSummary(
            importedRecords = payload.totalRecords() - skipped,
            skippedDuplicates = skipped,
            backupTimestamp = payload.exportedAt
        )
    }

    /**
     * Uploads an AES-256-GCM encrypted backup to the user's hidden Google Drive appDataFolder.
     * Requires a valid user-authorized OAuth2 Bearer access token with `drive.appdata` scope.
     */
    suspend fun uploadEncryptedToGoogleDrive(
        accessToken: String,
        passphrase: String
    ): Result<BackupMetadataEntity> = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Google Drive authorization token is not configured. Link your Drive token or use local encrypted backup.")
            )
        }
        return@withContext try {
            val json = serializeToJson()
            val encryptedBytes = SecurityCrypto.encryptBackup(json, passphrase)
            val checksum = SecurityCrypto.sha256Hex(json)
            val payload = adapter.fromJson(json)

            // Check if backup file already exists in appDataFolder
            val existingFileId = findDriveBackupFileId(accessToken)
            val metadataJson = JSONObject().apply {
                put("name", "fma_encrypted_backup.fmaenc")
                if (existingFileId == null) {
                    put("parents", listOf("appDataFolder"))
                }
            }.toString()

            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addPart(
                    metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType())
                )
                .addPart(
                    encryptedBytes.toRequestBody("application/octet-stream".toMediaType())
                )
                .build()

            val url = if (existingFileId != null) {
                "https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=multipart"
            } else {
                "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"
            }

            val reqBuilder = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $accessToken")
            val request = if (existingFileId != null) {
                reqBuilder.patch(body).build()
            } else {
                reqBuilder.post(body).build()
            }

            val response = httpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                val failMeta = BackupMetadataEntity(
                    id = "drive_latest",
                    provider = BackupProvider.GOOGLE_DRIVE,
                    lastBackupAt = System.currentTimeMillis(),
                    status = "FAILED",
                    recordCount = 0,
                    checksum = checksum,
                    errorMessage = "HTTP ${response.code}: ${errBody.take(120)}"
                )
                db.automationDao().upsertBackupMetadata(failMeta)
                return@withContext Result.failure(IllegalStateException("Drive sync failed (HTTP ${response.code})."))
            }

            val meta = BackupMetadataEntity(
                id = "drive_latest",
                provider = BackupProvider.GOOGLE_DRIVE,
                lastBackupAt = System.currentTimeMillis(),
                status = "SYNCED",
                recordCount = payload?.totalRecords() ?: 0,
                checksum = checksum,
                errorMessage = null
            )
            db.automationDao().upsertBackupMetadata(meta)
            Result.success(meta)
        } catch (e: Exception) {
            val failMeta = BackupMetadataEntity(
                id = "drive_latest",
                provider = BackupProvider.GOOGLE_DRIVE,
                lastBackupAt = System.currentTimeMillis(),
                status = "OFFLINE_ERROR",
                recordCount = 0,
                checksum = "",
                errorMessage = e.localizedMessage
            )
            db.automationDao().upsertBackupMetadata(failMeta)
            Result.failure(e)
        }
    }

    suspend fun restoreEncryptedFromGoogleDrive(
        accessToken: String,
        passphrase: String
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Google Drive authorization token is required to restore from Drive.")
            )
        }
        return@withContext try {
            val fileId = findDriveBackupFileId(accessToken)
                ?: return@withContext Result.failure(IllegalStateException("No encrypted backup found in Google Drive appDataFolder."))

            val request = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(IllegalStateException("Drive download failed (HTTP ${response.code})."))
            }
            val bytes = response.body?.bytes()
                ?: return@withContext Result.failure(IllegalStateException("Empty Drive backup response."))
            val summary = restoreFromEncrypted(bytes, passphrase, replaceExisting = false)
            Result.success(summary)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun findDriveBackupFileId(accessToken: String): String? {
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=name%3D'fma_encrypted_backup.fmaenc'&fields=files(id,name,modifiedTime)")
            .addHeader("Authorization", "Bearer $accessToken")
            .get()
            .build()
        val response = httpClient.newCall(request).execute()
        if (!response.isSuccessful) return null
        val json = JSONObject(response.body?.string() ?: return null)
        val files = json.optJSONArray("files") ?: return null
        return if (files.length() > 0) files.getJSONObject(0).getString("id") else null
    }
}
