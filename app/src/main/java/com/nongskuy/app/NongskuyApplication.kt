package com.nongskuy.app

import android.app.Application
import com.nongskuy.app.core.AppContainer

/**
 * Titik awal aplikasi.
 * Menyiapkan seluruh dependensi sebelum Activity pertama dijalankan.
 */
class NongskuyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        AppContainer.initialize(this)
    }
}
