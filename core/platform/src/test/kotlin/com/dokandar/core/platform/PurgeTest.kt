package com.dokandar.core.platform

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.dokandar.core.domain.model.DeletedItem
import com.dokandar.core.domain.model.RestoreResult
import com.dokandar.core.domain.repository.RecycleBinRepository
import com.dokandar.core.domain.rules.DAY_MILLIS
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PurgeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private class FakeBin(private val photos: List<String>) : RecycleBinRepository {
        var cutoff: Long? = null

        override fun observe(businessId: String): Flow<List<DeletedItem>> = emptyFlow()

        override suspend fun restore(item: DeletedItem) = RestoreResult.Ok

        override suspend fun delete(item: DeletedItem) = true

        override suspend fun purge(before: Long, businessId: String?): List<String> {
            cutoff = before
            return photos
        }
    }

    private fun photo(name: String) = File(context.filesDir, "photos/$name").apply {
        parentFile?.mkdirs()
        writeText("jpeg")
    }

    @Test
    fun purgerUsesThirtyDayCutoffAndDeletesReturnedPhotos() = runTest {
        val gone = photo("gone.jpg")
        val kept = photo("kept.jpg")
        val bin = FakeBin(listOf("photos/gone.jpg", "photos/missing.jpg"))
        val now = 40 * DAY_MILLIS

        val removed = BinPurger(bin, AndroidPhotoStore(context)) { now }.run()

        assertEquals(10 * DAY_MILLIS, bin.cutoff)
        assertEquals(2, removed)
        assertFalse(gone.exists())
        assertTrue(kept.exists())
    }

    @Test
    fun photoDeleteStaysInsidePhotosFolder() = runTest {
        val outside = File(context.filesDir, "db_key_like.bin").apply { writeText("secret") }
        val store = AndroidPhotoStore(context)
        store.delete("photos/../db_key_like.bin")
        store.delete("../files/db_key_like.bin")
        assertTrue(outside.exists())
    }

    @Test
    fun scheduleKeepsOneDailyPurge() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        PurgeWorker.schedule(context)
        PurgeWorker.schedule(context)
        val infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(PurgeWorker.NAME).get()
        assertEquals(1, infos.size)
        assertEquals(WorkInfo.State.ENQUEUED, infos.single().state)
        assertEquals(DAY_MILLIS, infos.single().periodicityInfo?.repeatIntervalMillis)
    }

    @Test
    fun workerRunsThePurgeAndSucceeds() = runTest {
        val bin = FakeBin(emptyList())
        val purger = BinPurger(bin, AndroidPhotoStore(context)) { 31 * DAY_MILLIS }
        val worker = TestListenableWorkerBuilder<PurgeWorker>(context)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ) = PurgeWorker(appContext, workerParameters, purger)
                },
            )
            .build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
        assertEquals(DAY_MILLIS, bin.cutoff)
    }
}
