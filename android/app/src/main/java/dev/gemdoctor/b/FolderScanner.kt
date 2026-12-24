package dev.gemdoctor.b

import android.content.ContentResolver
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document

class FolderScanner(
    private val resolver: ContentResolver,
    private val tree: Uri,
    private val handler: Handler,
    private val changed: () -> Unit,
) {
    private data class Folder(val id: String, val name: String, val insideMedia: Boolean, val modified: Long)

    private class Listing(val modified: Long, val subfolders: List<Folder>) {
        var dirty = false
        var watch: Cursor? = null
    }

    private val listings = HashMap<String, Listing>()

    private val columns = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_SIZE,
        Document.COLUMN_LAST_MODIFIED,
    )

    fun scan(full: Boolean, found: (MediaFile) -> Unit) {
        val id = DocumentsContract.getTreeDocumentId(tree)
        val name = id.substringAfterLast('/').substringAfterLast(':')
        val root = Folder(id, name, WatchRules.isMediaFolder(name), UNKNOWN)
        list(root, watched = true, full, found)
    }

    fun stat(file: MediaFile): MediaFile? = runCatching {
        resolver.query(uri(file.id), columns, null, null, null)?.use {
            if (it.moveToFirst()) file.copy(size = it.getLong(3), modified = it.getLong(4)) else null
        }
    }.getOrNull()

    fun uri(id: String): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)

    fun close() {
        listings.values.forEach { it.watch?.close() }
        listings.clear()
    }

    private fun list(folder: Folder, watched: Boolean, full: Boolean, found: (MediaFile) -> Unit) {
        val previous = listings[folder.id]
        val unchanged = previous != null && !previous.dirty && folder.modified != UNKNOWN &&
            previous.modified == folder.modified && previous.subfolders.isEmpty()
        if (unchanged && !full) return

        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder.id)
        val cursor = checkNotNull(resolver.query(children, columns, null, null, null))
        val subfolders = ArrayList<Folder>()
        try {
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1) ?: continue
                val modified = cursor.getLong(4)
                if (cursor.getString(2) == Document.MIME_TYPE_DIR) {
                    if (WatchRules.shouldEnter(name, folder.insideMedia)) {
                        val media = folder.insideMedia || WatchRules.isMediaFolder(name)
                        subfolders.add(Folder(id, name, media, modified))
                    }
                } else if (folder.insideMedia) {
                    found(MediaFile(id, name, folder.name, cursor.getLong(3), modified))
                }
            }
        } catch (error: Exception) {
            cursor.close()
            throw error
        }

        val listing = Listing(folder.modified, subfolders)
        if (watched && folder.insideMedia) {
            cursor.registerContentObserver(observer(folder.id))
            listing.watch = cursor
        } else {
            cursor.close()
        }
        previous?.watch?.close()
        listings[folder.id] = listing

        val newest = subfolders.sortedByDescending { it.modified }.take(WATCHED_SUBFOLDERS).map { it.id }.toSet()
        for (child in subfolders) {
            val watchChild = !folder.insideMedia || child.id in newest
            runCatching { list(child, watchChild, full, found) }
        }
    }

    private fun observer(id: String) = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            listings[id]?.dirty = true
            changed()
        }
    }

    private companion object {
        const val UNKNOWN = -1L
        const val WATCHED_SUBFOLDERS = 2
    }
}
