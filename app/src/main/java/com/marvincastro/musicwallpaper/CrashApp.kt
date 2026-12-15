package com.marvincastro.musicwallpaper

import android.app.Application
import android.os.Build
import android.util.Log
import java.io.File

class CrashApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val system = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            File(filesDir, "error.txt").writeText(
                "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n\n" +
                        Log.getStackTraceString(e)
            )
            system?.uncaughtException(thread, e)
        }
    }
}