package com.nongskuy.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nongskuy.app.ui.NongskuyApp
import com.nongskuy.app.ui.theme.NongskuyTheme

/**
 * Satu-satunya Activity pada aplikasi.
 *
 * Seluruh perpindahan halaman dilakukan oleh Navigation Compose di dalam
 * [NongskuyApp], sesuai ketentuan "multi-page app hanya memakai Navigator Compose".
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NongskuyTheme {
                NongskuyApp()
            }
        }
    }
}
