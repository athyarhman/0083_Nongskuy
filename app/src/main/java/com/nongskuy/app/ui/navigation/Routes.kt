package com.nongskuy.app.ui.navigation

/**
 * Daftar rute Navigation Compose.
 *
 * Seluruh perpindahan halaman memakai Navigation Compose (NavHost), sesuai
 * ketentuan pedoman "multi-page app hanya menggunakan Navigator Compose".
 *
 * Catatan: rute yang memiliki argumen opsional selalu dibangun dengan nilai
 * lengkap (memakai -1 sebagai penanda "kosong") agar pencocokan pola rute
 * tidak ambigu.
 */
object Routes {

    // ---------- Autentikasi ----------
    const val LOGIN = "login"
    const val REGISTER = "register"

    // ---------- Halaman utama ----------
    const val HOME = "home"
    const val CAFE_LIST = "cafes"
    const val PLAN_LIST = "plans"
    const val MY_REVIEWS = "reviews"
    const val PROFILE = "profile"

    // ---------- Detail & form ----------
    const val CAFE_DETAIL = "cafes/{cafeId}"
    const val CAFE_FORM = "cafes/form?cafeId={cafeId}"
    const val PLAN_DETAIL = "plans/{planId}"
    const val PLAN_FORM = "plans/form?planId={planId}&cafeId={cafeId}"
    const val PROFILE_EDIT = "profile/edit"
    const val LOCAL_FILES = "files"

    // ---------- Khusus admin ----------
    const val ADMIN_DASHBOARD = "admin"
    const val ADMIN_USERS = "admin/users"
    const val ADMIN_USER_FORM = "admin/users/form?userId={userId}"

    // ---------- Fungsi pembuat rute dengan argumen ----------
    fun cafeDetail(cafeId: Long) = "cafes/$cafeId"

    fun cafeForm(cafeId: Long? = null) = "cafes/form?cafeId=${cafeId ?: EMPTY_ID}"

    fun planDetail(planId: Long) = "plans/$planId"

    fun planForm(planId: Long? = null, cafeId: Long? = null) =
        "plans/form?planId=${planId ?: EMPTY_ID}&cafeId=${cafeId ?: EMPTY_ID}"

    fun adminUserForm(userId: Long? = null) = "admin/users/form?userId=${userId ?: EMPTY_ID}"

    /** Penanda argumen kosong pada rute opsional. */
    const val EMPTY_ID = -1L

    /** Rute yang menampilkan bottom navigation (halaman utama saja). */
    val topLevelRoutes = setOf(HOME, CAFE_LIST, PLAN_LIST, PROFILE, ADMIN_DASHBOARD)
}
