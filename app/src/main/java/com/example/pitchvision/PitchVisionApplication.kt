package com.example.pitchvision

import android.app.Application
import com.example.pitchvision.di.AppContainer

class PitchVisionApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
