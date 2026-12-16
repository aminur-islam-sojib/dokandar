package com.dokandar.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dokandar.core.data.db.DokandarDatabase
import com.dokandar.core.data.db.entity.BusinessEntity
import com.dokandar.core.data.security.DatabaseKeyStore
import java.io.File
import kotlinx.coroutines.test.runTest
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Run on a device or emulator: ./gradlew :core:data:connectedDebugAndroidTest */
@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun passphraseSurvivesRestartAndIsNeverStoredPlain() {
        val file = File(context.noBackupFilesDir, "test_key.bin").apply { delete() }
        val first = DatabaseKeyStore(file, keyAlias = "test_db_key").passphrase()
        val again = DatabaseKeyStore(file, keyAlias = "test_db_key").passphrase()

        assertEquals(32, first.size)
        assertArrayEquals(first, again)
        assertFalse(file.readBytes().toList().windowed(first.size).any { it == first.toList() })
    }

    @Test
    fun databaseFileIsNotPlainSqlite() = runTest {
        System.loadLibrary("sqlcipher")
        val name = "encryption_test.db"
        context.deleteDatabase(name)
        val db = Room.databaseBuilder(context, DokandarDatabase::class.java, name)
            .openHelperFactory(SupportOpenHelperFactory("test-passphrase".toByteArray()))
            .build()
        db.businessDao().insert(BusinessEntity("b", "মায়ের দোয়া স্টোর", null, null, null, null, 0, 0))
        db.close()

        val header = context.getDatabasePath(name).readBytes().copyOfRange(0, 16)
        assertFalse(String(header, Charsets.US_ASCII).startsWith("SQLite format 3"))
    }
}
