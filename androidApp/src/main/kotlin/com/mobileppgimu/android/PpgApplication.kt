package com.mobileppgimu.android

import android.app.Application
import com.mobileppgimu.AppContainer
import com.mobileppgimu.createAppContainer

/** Süreç boyunca tek olan nesne. Activity yeniden oluşturulsa bile veritabanı bağlantısı tek kalır. */
class PpgApplication : Application() {
    val container: AppContainer by lazy { createAppContainer(this) }
}