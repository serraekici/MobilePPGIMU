package com.mobileppgimu.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mobileppgimu.App

/** Android'in açtığı tek ekran. Ortak Compose arayüzünü ([App]) gösterir. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as PpgApplication).container
        setContent { App(container) }
    }
}