package com.dokandar.core.platform

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dokandar.core.domain.repository.PhotoStore
import com.dokandar.core.domain.repository.RecycleBinRepository
import com.dokandar.core.domain.rules.purgeCutoff
import com.dokandar.core.domain.util.NowMillis
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** R-D2: removes for good what has been in the recycle bin for more than 30 days, and its photos. */
class BinPurger @Inject constructor(
    private val bin: RecycleBinRepository,
    private val photos: PhotoStore,
    private val now: NowMillis,
) {
    /** Returns how many photo files were removed. */
    suspend fun run(): Int {
        val paths = bin.purge(purgeCutoff(now()))
        paths.forEach { photos.delete(it) }
        return paths.size
    }
}

/** Runs [BinPurger] once a day. Made by Hilt's worker factory, which the app gives WorkManager. */
@HiltWorker
class PurgeWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val purger: BinPurger,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = runCatching { purger.run() }.fold({ Result.success() }, { Result.retry() })

    companion object {
        const val NAME = "recycle-bin-purge"

        /** Safe to call on every start: an already scheduled purge is kept. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<PurgeWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
