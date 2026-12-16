package com.dokandar.core.platform

import android.content.Context
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.core.net.toUri
import com.dokandar.core.domain.repository.ContactReader
import com.dokandar.core.domain.repository.PickedContact
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Tech spec §Contact picker: the picker result points at one phone row and comes with temporary
 * read access to it, so this query works without READ_CONTACTS in the manifest.
 */
class AndroidContactReader @Inject constructor(@ApplicationContext private val context: Context) : ContactReader {
    override suspend fun read(uri: String): PickedContact? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.query(uri.toUri(), PROJECTION, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                PickedContact(
                    name = c.getString(c.getColumnIndexOrThrow(Phone.DISPLAY_NAME))?.trim()?.ifEmpty { null },
                    phone = c.getString(c.getColumnIndexOrThrow(Phone.NUMBER))?.trim()?.ifEmpty { null },
                )
            }
        }.getOrNull()
    }

    private companion object {
        val PROJECTION = arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER)
    }
}
