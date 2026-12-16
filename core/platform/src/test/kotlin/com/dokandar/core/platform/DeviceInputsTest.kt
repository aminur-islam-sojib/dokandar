package com.dokandar.core.platform

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.dokandar.core.domain.repository.PickedContact
import com.dokandar.core.domain.repository.ReceiptCard
import com.dokandar.core.domain.repository.ReceiptRow
import com.dokandar.core.domain.repository.ReceiptTone
import com.dokandar.core.domain.rules.Limits
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Stands in for the contacts provider row the system picker hands back. */
class FakePickedRowProvider : ContentProvider() {
    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        s: String?,
        a: Array<out String>?,
        o: String?,
    ): Cursor = MatrixCursor(arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER)).apply {
        when (uri.lastPathSegment) {
            "1" -> addRow(arrayOf("রহিম ভাই", "+880 1711-000000"))
            "2" -> addRow(arrayOf<Any?>(" ", null))
        }
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0

    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeviceInputsTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    /**
     * FileProvider caches its paths per authority in a static map; Robolectric gives every test a
     * new data directory, so a path cached by an earlier test would point at the wrong cacheDir.
     */
    @Before
    fun clearFileProviderCache() {
        val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (cache.get(null) as MutableMap<*, *>).clear()
    }

    @Test
    fun contactReaderReadsNameAndNumberFromThePickedRow() = runBlocking {
        Robolectric.setupContentProvider(FakePickedRowProvider::class.java, "test.picked")
        val reader = AndroidContactReader(context)
        assertEquals(PickedContact("রহিম ভাই", "+880 1711-000000"), reader.read("content://test.picked/data/1"))
        assertEquals(PickedContact(null, null), reader.read("content://test.picked/data/2"))
        assertNull(reader.read("content://test.picked/data/9"))
        assertNull(reader.read("content://nobody.here/1"))
    }

    @Test
    fun bigNoisyPhotoIsScaledAndCompressedUnder300Kb() = runBlocking {
        val random = Random(7)
        val big = Bitmap.createBitmap(3000, 2000, Bitmap.Config.ARGB_8888)
        big.setPixels(IntArray(3000 * 2000) { random.nextInt() or (0xFF shl 24) }, 0, 3000, 0, 0, 3000, 2000)
        val source = File(context.cacheDir, "picked.png").apply {
            outputStream().use { big.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        val store = AndroidPhotoStore(context)
        val relative = checkNotNull(store.import(Uri.fromFile(source).toString()))
        assertTrue(relative, relative.startsWith("photos/") && relative.endsWith(".jpg"))
        val saved = File(store.file(relative))
        assertTrue("${saved.length()} bytes", saved.length() <= Limits.MAX_PHOTO_BYTES)
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(saved.path, opts)
        assertTrue("${opts.outWidth}×${opts.outHeight}", maxOf(opts.outWidth, opts.outHeight) <= 1280)
        // Aspect ratio kept.
        assertEquals(1.5f, opts.outWidth.toFloat() / opts.outHeight, 0.02f)
    }

    @Test
    fun smallPhotoKeepsItsSize() = runBlocking {
        val small = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF04765F.toInt()) }
        val source = File(context.cacheDir, "small.jpg").apply {
            outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        }
        val store = AndroidPhotoStore(context)
        val relative = store.import(Uri.fromFile(source).toString())!!
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(store.file(relative), opts)
        assertEquals(400, opts.outWidth)
        assertEquals(300, opts.outHeight)
    }

    @Test
    fun unreadablePhotoGivesNull() = runBlocking {
        val notImage = File(context.cacheDir, "note.txt").apply { writeText("hello") }
        assertNull(AndroidPhotoStore(context).import(Uri.fromFile(notImage).toString()))
        assertNull(AndroidPhotoStore(context).import(Uri.fromFile(File(context.cacheDir, "missing.jpg")).toString()))
    }

    @Test
    fun cameraPictureGoesThroughTheFileProviderAndIsSavedUnder300Kb() = runBlocking {
        val store = AndroidPhotoStore(context)
        val first = checkNotNull(store.cameraTarget())
        val target = checkNotNull(store.cameraTarget())
        assertTrue(target, target.startsWith("content://${AndroidPhotoStore.authority(context)}/camera/"))
        val cameraDir = File(context.cacheDir, "camera")
        // Only the newest target is kept.
        assertEquals(0, cameraDir.listFiles()!!.size)
        assertTrue(first != target)

        // Stand in for the camera app: write a large noisy picture to the URI it was handed.
        val random = Random(11)
        val shot = Bitmap.createBitmap(2400, 3200, Bitmap.Config.ARGB_8888)
        shot.setPixels(IntArray(2400 * 3200) { random.nextInt() or (0xFF shl 24) }, 0, 2400, 0, 0, 2400, 3200)
        context.contentResolver.openOutputStream(Uri.parse(target))!!.use {
            shot.compress(Bitmap.CompressFormat.JPEG, 100, it)
        }
        assertEquals(1, cameraDir.listFiles()!!.size)

        val relative = checkNotNull(store.import(target))
        val saved = File(store.file(relative))
        assertTrue("${saved.length()} bytes", saved.length() <= Limits.MAX_PHOTO_BYTES)
        assertTrue(saved.path.startsWith(context.filesDir.path))
    }

    @Test
    fun receiptImageIsAWidePngSharedThroughTheFileProvider() = runBlocking {
        val card = ReceiptCard(
            shopName = "সজীব স্টোর",
            shopPhone = "০১০০০-০০০০০০",
            tag = "রসিদ",
            subtitle = "প্রাণ · ১৬ ডিসেম্বর, বিকাল ৪:১০",
            rows = listOf(
                ReceiptRow("আগের ব্যালেন্স", "দেবো ৳৩০০", ReceiptTone.GOT),
                ReceiptRow("দিলাম", "৳৬০০", ReceiptTone.GAVE),
                ReceiptRow("পেলাম", "৳০"),
                ReceiptRow("বিবরণ", "মাল কেনা, জুস ও বিস্কুট; ক্ষ স্ট ন্ত"),
            ),
            totalLabel = "বর্তমান ব্যালেন্স",
            totalValue = "পাবো ৳৩০০",
            totalTone = ReceiptTone.GAVE,
            footer = "দোকানদার অ্যাপে তৈরি · একদম ফ্রি",
        )
        val images = AndroidReceiptImages(context)
        checkNotNull(images.render(card))
        val uri = checkNotNull(images.render(card))
        assertTrue(uri, uri.startsWith("content://${AndroidPhotoStore.authority(context)}/receipts/"))
        // Only the newest image is kept.
        val files = File(context.cacheDir, "receipts").listFiles()!!
        assertEquals(1, files.size)
        val png = context.contentResolver.openInputStream(Uri.parse(uri))!!.use { BitmapFactory.decodeStream(it) }
        assertEquals(1080, png.width)
        assertTrue("height ${png.height}", png.height in 700..2000)
        // White paper, whatever the theme.
        assertEquals(0xFFFFFFFF.toInt(), png.getPixel(30, png.height / 2))
        files[0].copyTo(File("build/receipt-sample.png"), overwrite = true)
        Unit
    }
}
