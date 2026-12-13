package com.nongskuy.app.core

/**
 * Hasil pemanggilan data dari repository.
 *
 * ViewModel selalu menerima salah satu dari dua kondisi ini sehingga UI bisa
 * menampilkan state loading / sukses / gagal secara konsisten.
 */
sealed interface ApiResult<out T> {

    /** Data berhasil dimuat. */
    data class Success<T>(val data: T) : ApiResult<T>

    /**
     * Permintaan gagal.
     *
     * @param message pesan yang siap ditampilkan ke pengguna
     * @param errors kesalahan per-field dari validasi server
     * @param httpCode kode HTTP (null untuk kegagalan jaringan)
     */
    data class Failure(
        val message: String,
        val errors: List<FieldError> = emptyList(),
        val httpCode: Int? = null,
    ) : ApiResult<Nothing>

    val isSuccess: Boolean get() = this is Success

    fun getOrNull(): T? = (this as? Success)?.data
}

/** Kesalahan validasi pada satu field form. */
data class FieldError(val field: String, val message: String)

/** Mengubah hasil sukses tanpa mengubah hasil gagal. */
inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.Failure -> this
}

/** Menjalankan aksi bila sukses. */
inline fun <T> ApiResult<T>.onSuccess(action: (T) -> Unit): ApiResult<T> {
    if (this is ApiResult.Success) action(data)
    return this
}

/** Menjalankan aksi bila gagal. */
inline fun <T> ApiResult<T>.onFailure(action: (ApiResult.Failure) -> Unit): ApiResult<T> {
    if (this is ApiResult.Failure) action(this)
    return this
}
