package com.momentum.app

import android.app.Application

class MomentumApplication : Application() {
    lateinit var container: com.momentum.app.di.AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = com.momentum.app.di.AppContainer(this)
    }
}
