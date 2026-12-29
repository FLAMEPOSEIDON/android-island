package com.androidisland.app

import android.app.Application
import com.androidisland.app.data.SettingsRepository
import com.androidisland.app.state.IslandStateManager

class IslandApplication : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        settingsRepository = SettingsRepository(this)
        IslandStateManager.init(this, settingsRepository)
    }

    companion object {
        @Volatile
        lateinit var instance: IslandApplication
            private set
    }
}
