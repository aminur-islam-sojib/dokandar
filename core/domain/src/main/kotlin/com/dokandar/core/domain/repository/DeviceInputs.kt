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

    /** Removes a stored photo for good (the R-D2 purge). A missing file is not an error. */
    suspend fun delete(relativePath: String)
}

/** How a receipt card value is coloured: দিলাম / পাবো in the gave colour, পেলাম / দেবো in the got colour. */
enum class ReceiptTone { PLAIN, GAVE, GOT, MUTED }

/** One label / value line. [strong] values are semibold; a note is not. */
data class ReceiptRow(
    val label: String,
    val value: String,
    val tone: ReceiptTone = ReceiptTone.PLAIN,
    val strong: Boolean = true,
)

/**
 * S08's receipt card as already-formatted text, for drawing as an image (US-06 অন্যান্য). Always
 * drawn on white paper, whatever the app theme.
 */
data class ReceiptCard(
    val shopName: String,
    val shopPhone: String?,
    /** The small "রসিদ" tag. */
    val tag: String,
    /** "প্রাণ · ১৫ ডিসেম্বর, বিকাল ৪:১০". */
    val subtitle: String,
    val rows: List<ReceiptRow>,
    val totalLabel: String,
    val totalValue: String,
    val totalTone: ReceiptTone,
    val footer: String,
)

/** Tech spec §Sharing: draws [ReceiptCard] into a PNG under cacheDir/receipts. */
interface ReceiptImages {
    /** A content URI another app can read, or null if the image could not be made. */
    suspend fun render(card: ReceiptCard): String?
}
