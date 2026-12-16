package com.dokandar.core.domain.repository

/** A contact the owner picked in the system picker (F02). Either part may be missing. */
data class PickedContact(val name: String?, val phone: String?)

/**
 * F02 / US-03: reads the one phone row the system contact picker returned. The picker grants
 * temporary access to that row only, so the app never needs READ_CONTACTS.
 */
interface ContactReader {
    /** [uri] is the picker's result URI as a string. Null if the row cannot be read. */
    suspend fun read(uri: String): PickedContact?
}

/** Tech spec §Photos: party and entry photos, compressed and kept under filesDir/photos. */
interface PhotoStore {
    /**
     * Copies the picked image at [uri], scaled to at most 1280 px and compressed to at most
     * 300 KB (R-L1). Returns the path to store, relative to filesDir, or null if it cannot be read.
     */
    suspend fun import(uri: String): String?

    /** The absolute file path for a stored relative path, for showing the photo. */
    fun file(relativePath: String): String

    /**
     * A fresh content URI in the cache for the camera app to write into (TakePicture). The app
     * needs no CAMERA permission this way. Pass the same URI to [import] once the picture is taken;
     * older camera files are cleared on the next call. Null if the cache cannot be written.
     */
    suspend fun cameraTarget(): String?
}
