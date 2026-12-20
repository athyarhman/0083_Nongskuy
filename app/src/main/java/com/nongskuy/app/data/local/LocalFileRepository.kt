package com.nongskuy.app.data.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.nongskuy.app.core.ApiResult
import com.nongskuy.app.core.DateTimeUtils
import com.nongskuy.app.data.model.HangoutPlan
import com.nongskuy.app.data.model.PlanParticipant
import com.nongskuy.app.data.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Penyimpanan file lokal (memenuhi persyaratan "simpan dan baca file lokal").
 *
 * File disimpan di penyimpanan internal aplikasi: `files/exports/<nama>.txt`.
 * Lokasi ini tidak memerlukan izin tambahan dan tidak akan terhapus saat
 * cache dibersihkan.
 */
class LocalFileRepository(private val context: Context) {

    /** Satu berkas yang tersimpan di penyimpanan lokal. */
    data class LocalFileEntry(
        val name: String,
        val path: String,
        val sizeBytes: Long,
        val lastModified: Long,
    ) {
        val sizeLabel: String
            get() = when {
                sizeBytes < 1024 -> "$sizeBytes B"
                sizeBytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", sizeBytes / 1024.0)
                else -> String.format(Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0))
            }
    }

    private val exportDirectory: File
        get() = File(context.filesDir, EXPORT_FOLDER).apply { if (!exists()) mkdirs() }

    /** Menulis teks menjadi berkas baru di penyimpanan internal. */
    suspend fun saveText(fileName: String, content: String): ApiResult<LocalFileEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = sanitizeFileName(fileName)
                val file = File(exportDirectory, safeName)
                file.writeText(content)
                file.toEntry()
            }.fold(
                onSuccess = { ApiResult.Success(it) },
                onFailure = { ApiResult.Failure("Gagal menyimpan file: ${it.message}") },
            )
        }

    /** Membaca kembali isi berkas yang tersimpan. */
    suspend fun readText(entry: LocalFileEntry): ApiResult<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(entry.path)
            if (!file.exists()) error("File tidak ditemukan")
            file.readText()
        }.fold(
            onSuccess = { ApiResult.Success(it) },
            onFailure = { ApiResult.Failure("Gagal membaca file: ${it.message}") },
        )
    }

    /** Daftar seluruh berkas, terbaru lebih dulu. */
    suspend fun listFiles(): List<LocalFileEntry> = withContext(Dispatchers.IO) {
        exportDirectory.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.map { it.toEntry() }
            .orEmpty()
    }

    /** Menghapus satu berkas. */
    suspend fun delete(entry: LocalFileEntry): ApiResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(entry.path)
            if (!file.exists()) error("File sudah tidak ada")
            if (!file.delete()) error("File tidak dapat dihapus")
        }.fold(
            onSuccess = { ApiResult.Success(Unit) },
            onFailure = { ApiResult.Failure("Gagal menghapus file: ${it.message}") },
        )
    }

    /**
     * Menyimpan salinan berkas ke lokasi pilihan pengguna
     * (mis. folder Download) memakai Storage Access Framework.
     */
    suspend fun copyToUri(entry: LocalFileEntry, destination: Uri): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val content = File(entry.path).readText()
                context.contentResolver.openOutputStream(destination)?.use { stream ->
                    stream.write(content.toByteArray())
                } ?: error("Tujuan penyimpanan tidak dapat dibuka")
            }.fold(
                onSuccess = { ApiResult.Success(Unit) },
                onFailure = { ApiResult.Failure("Gagal menyalin file: ${it.message}") },
            )
        }

    /** Intent untuk membagikan berkas lewat aplikasi lain (WhatsApp, Drive, dsb). */
    fun shareIntent(entry: LocalFileEntry): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            File(entry.path),
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, entry.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, "Bagikan ${entry.name}")
    }

    /**
     * Menyusun laporan teks dari detail rencana nongkrong lalu menyimpannya.
     * Ini contoh nyata fitur "simpan file lokal" yang terhubung dengan data
     * dari REST API.
     */
    suspend fun exportPlanDetail(
        plan: HangoutPlan,
        participants: List<PlanParticipant>,
        currentUser: User?,
    ): ApiResult<LocalFileEntry> {
        val approved = participants.filter { it.isApproved }
        val pending = participants.filter { it.isPending }

        val content = buildString {
            appendLine("====================================================")
            appendLine("            DETAIL RENCANA NONGKRONG")
            appendLine("                 Nongskuy Yogyakarta")
            appendLine("====================================================")
            appendLine()
            appendLine("Judul        : ${plan.title}")
            appendLine("Kafe         : ${plan.cafeName ?: "-"}")
            appendLine("Alamat       : ${plan.cafeAddress ?: "-"}")
            appendLine("Jadwal       : ${DateTimeUtils.formatDateTime(plan.scheduledAt)}")
            appendLine("Status       : ${plan.status}")
            appendLine(
                "Peserta      : ${plan.approvedCount}/${plan.maxParticipants} " +
                    "(sisa ${plan.remainingSlots} tempat)",
            )
            appendLine("Pembuat      : ${plan.hostName ?: "-"}")
            appendLine("Preferensi   : ${plan.genderPreference}")
            appendLine()
            appendLine("Deskripsi:")
            appendLine(plan.description?.takeIf { it.isNotBlank() } ?: "(tidak ada deskripsi)")
            appendLine()
            appendLine("--- Peserta Disetujui (${approved.size}) ---")
            if (approved.isEmpty()) {
                appendLine("(belum ada peserta yang disetujui)")
            } else {
                approved.forEachIndexed { index, participant ->
                    appendLine("${index + 1}. ${participant.userName ?: "Pengguna"} " +
                        "(${participant.userEmail ?: "-"})")
                    participant.note?.takeIf { it.isNotBlank() }?.let { appendLine("   Catatan: $it") }
                }
            }
            appendLine()
            appendLine("--- Menunggu Persetujuan (${pending.size}) ---")
            if (pending.isEmpty()) {
                appendLine("(tidak ada permintaan baru)")
            } else {
                pending.forEachIndexed { index, participant ->
                    appendLine("${index + 1}. ${participant.userName ?: "Pengguna"}")
                }
            }
            appendLine()
            if (plan.cafeLatitude != null && plan.cafeLongitude != null) {
                appendLine("Lokasi kafe:")
                appendLine("https://maps.google.com/?q=${plan.cafeLatitude},${plan.cafeLongitude}")
                appendLine()
            }
            appendLine("----------------------------------------------------")
            appendLine("Diekspor oleh : ${currentUser?.name ?: "Pengguna Nongskuy"}")
            appendLine("Waktu ekspor  : ${SimpleDateFormat("dd MMMM yyyy HH:mm", Locale("id", "ID")).format(Date())}")
            appendLine("Aplikasi      : Nongskuy v1.0 (Android)")
            appendLine("----------------------------------------------------")
        }

        val fileName = "rencana-${plan.id}-${plan.title.take(24)}.txt"
        return saveText(fileName, content)
    }

    private fun File.toEntry() = LocalFileEntry(
        name = name,
        path = absolutePath,
        sizeBytes = length(),
        lastModified = lastModified(),
    )

    private fun sanitizeFileName(rawName: String): String {
        val cleaned = rawName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
        val base = cleaned.ifBlank { "nongskuy-${System.currentTimeMillis()}" }
        return if (base.endsWith(".txt")) base else "$base.txt"
    }

    private companion object {
        const val EXPORT_FOLDER = "exports"
    }
}
