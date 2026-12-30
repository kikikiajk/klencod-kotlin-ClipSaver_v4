package com.clipsaver.app

import android.app.Application

class ClipSaverApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // تجهيز قناة الإشعارات مبكراً وتسخين المحرك بالخلفية عند الإمكان
        DownloadNotifier(this).ensureChannels()
        EngineHolder.warmUp(this)
    }
}
