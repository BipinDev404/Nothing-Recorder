package com.example

import android.app.Application
import android.content.Context
import com.example.data.media.RecordingsRepository
import com.example.data.preferences.SettingsRepository
import com.example.recorder.RecorderNotificationHelper

class AppContainer(context: Context) {
    val settingsRepository = SettingsRepository(context)
    val recordingsRepository = RecordingsRepository(context)
}

class NothingRecorderApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        RecorderNotificationHelper.createChannels(this)
    }
}
