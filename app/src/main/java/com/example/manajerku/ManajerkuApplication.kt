package com.example.manajerku

import android.app.Application
import com.example.manajerku.di.AppContainer
import com.example.manajerku.di.DefaultAppContainer
import com.example.manajerku.utils.ThemeManager

class ManajerkuApplication : Application() {
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        ThemeManager.init(this)
        container = DefaultAppContainer(applicationContext)
    }
}
