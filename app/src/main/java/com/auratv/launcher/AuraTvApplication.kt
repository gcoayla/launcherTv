package com.auratv.launcher

import android.app.Application
import com.auratv.launcher.safety.CrashRecoveryStore

class AuraTvApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashRecoveryStore.recordLaunchStart(this)

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                CrashRecoveryStore.recordUncaughtException(applicationContext, throwable)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }
}
