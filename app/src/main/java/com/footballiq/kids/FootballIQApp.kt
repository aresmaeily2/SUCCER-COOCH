package com.footballiq.kids

import android.app.Application
import android.content.Context
import com.footballiq.kids.core.sound.SoundManager
import com.footballiq.kids.data.local.FootballIQDatabase
import com.footballiq.kids.data.repo.ContentRepository
import com.footballiq.kids.data.repo.ProfileRepository
import com.footballiq.kids.data.repo.ProgressRepository
import com.footballiq.kids.data.repo.SettingsRepository
import com.footballiq.kids.data.repo.TrainingRepository

/** Manual dependency container - no DI framework needed for the MVP. */
class AppContainer(context: Context) {
    val database: FootballIQDatabase = FootballIQDatabase.build(context)
    val contentRepository = ContentRepository(context)
    val settingsRepository = SettingsRepository(context)
    val soundManager = SoundManager(context, settingsRepository)
    val profileRepository = ProfileRepository(
        profileDao = database.profileDao(),
        skillProgressDao = database.skillProgressDao(),
        appStateDao = database.appStateDao(),
    )
    val trainingRepository = TrainingRepository(database)
    val progressRepository = ProgressRepository(database)
}

class FootballIQApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
