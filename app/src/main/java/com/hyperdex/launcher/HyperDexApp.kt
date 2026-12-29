package com.hyperdex.launcher

import android.app.Application

class HyperDexApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        @Volatile
        lateinit var instance: HyperDexApp
            private set
    }
}
