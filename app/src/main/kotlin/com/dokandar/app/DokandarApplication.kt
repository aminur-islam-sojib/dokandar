package com.dokandar.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.dokandar.core.platform.PurgeWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * WorkManager starts on first use with Hilt's worker factory, so workers get their dependencies
 * injected (tech spec §Workers). Its startup initializer is removed in the manifest.
 */
@HiltAndroidApp
class DokandarApplication :
    Application(),
    Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        // R-D2: the recycle bin empties items older than 30 days once a day.
        PurgeWorker.schedule(this)
    }
}
