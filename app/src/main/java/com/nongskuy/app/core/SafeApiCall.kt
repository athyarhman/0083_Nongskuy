package com.nongskuy.app.core

import com.nongskuy.app.data.model.ApiEnvelope
import com.nongskuy.app.data.model.EmptyEnvelope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Pembungkus pemanggilan API.
 *
 * Mengubah setiap kemungkinan hasil (sukses, gagal validasi, token habis,
 * jaringan putus) menjadi [ApiResult] sehingga ViewModel tidak perlu
 * menangani exception sama sekali.
 */
object SafeApiCall {

    private val errorJson = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun <T> call(block: suspend () -> ApiEnvelope<T>): ApiResult<T> {
        return try {
            val envelope = block()
            val data = envelope.data
            when {
                envelope.success && data != null -> ApiResult.Success(data)
                envelope.success -> ApiResult.Failure("Server tidak mengembalikan data")
                else -> ApiResult.Failure(
                    message = envelope.message.ifBlank { "Permintaan gagal diproses" },
                    errors = envelope.errors.map { FieldError(it.field, it.message) },
                )
            }
        } catch (error: Throwable) {
            handleThrowable(error)
        }
    }

    /** Khusus endpoint yang tidak mengembalikan data (hapus, logout). */
    suspend fun action(block: suspend () -> EmptyEnvelope): ApiResult<Unit> {
        return try {
            val envelope = block()
            if (envelope.success) {
                ApiResult.Success(Unit)
            } else {
                ApiResult.Failure(envelope.message.ifBlank { "Aksi gagal diproses" })
            }
        } catch (error: Throwable) {
            handleThrowable(error)
        }
    }

    private fun handleThrowable(error: Throwable): ApiResult.Failure = when (error) {
        is HttpException -> {
            val body = runCatching { error.response()?.errorBody()?.string() }.getOrNull()
            val parsed = parseErrorBody(body)
            ApiResult.Failure(
                message = parsed.first,
                errors = parsed.second,
                httpCode = error.code(),
            )
        }

        is UnknownHostException -> ApiResult.Failure(
            "Server Nongskuy tidak ditemukan. Pastikan backend sudah berjalan " +
                "(cd backend, lalu npm start) dan alamat API benar.",
        )

        is SocketTimeoutException -> ApiResult.Failure(
            "Server tidak merespons dalam batas waktu. Pastikan backend berjalan di port 3000 " +
                "dan dapat dijangkau dari emulator/perangkat.",
        )

        is IOException -> ApiResult.Failure(
            "Koneksi ke server gagal. Periksa apakah backend berjalan dan jaringan tersedia.",
        )

        else -> ApiResult.Failure(
            "Terjadi kesalahan tak terduga: ${error.message ?: error::class.simpleName}",
        )
    }

    /**
     * Membaca body error dari server: { success:false, message, errors[] }.
     * Bila bentuknya tidak dikenali, pesan cadangan ditampilkan.
     */
    private fun parseErrorBody(body: String?): Pair<String, List<FieldError>> {
        if (body.isNullOrBlank()) {
            return "Permintaan ditolak oleh server" to emptyList()
        }
        return runCatching {
            val root = errorJson.parseToJsonElement(body).jsonObject
            val message = root["message"]?.jsonPrimitive?.contentOrNull
                ?: "Permintaan ditolak oleh server"

            val errors = root["errors"]
                ?.takeIf { it is kotlinx.serialization.json.JsonArray }
                ?.jsonArray
                ?.mapNotNull { element ->
                    val item: JsonObject = element.jsonObject
                    val field = item["field"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val fieldMessage = item["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (fieldMessage.isBlank()) null else FieldError(field, fieldMessage)
                }
                .orEmpty()

            message to errors
        }.getOrElse {
            "Permintaan ditolak oleh server" to emptyList()
        }
    }
}
