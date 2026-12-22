package com.rgassistant.app

import android.app.Application
import com.rgassistant.app.controller.AssistantController
import com.rgassistant.app.data.settings.SettingsRepository

class RGAssistantApp : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var assistantController: AssistantController
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        assistantController = AssistantController(this, settingsRepository)
    }
}
