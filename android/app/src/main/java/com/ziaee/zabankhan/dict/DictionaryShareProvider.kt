package com.ziaee.zabankhan.dict

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException

/**
 * Serves downloaded dictionary shards to the sibling app (Zabankhan / Zabankhan Dictionary), so a pack
 * downloaded by one is not downloaded again by the other. Guarded by a signature permission.
 */
class DictionaryShareProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        context?.applicationContext?.let { appContext = it }
        return true
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("read only")
        val root = File(requireNotNull(context).filesDir, "own-dictionary").canonicalFile
        val file = File(root, uri.path.orEmpty().removePrefix("/")).canonicalFile
        // Only .json files inside the dictionary root; canonical paths block "../" escapes.
        if (!file.path.startsWith(root.path + File.separator) || file.extension != "json" || !file.isFile) {
            throw FileNotFoundException(uri.toString())
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri) = "application/json"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0

    companion object {
        private lateinit var appContext: Context
        private val peers = listOf("com.ziaee.zabankhan.dictionaryshare", "com.ziaee.zabankhan.debug.dictionaryshare")

        /** Reads [path] (relative to the dictionary root) from the first installed sibling app that has it. */
        suspend fun readPeer(path: String): String? = withContext(Dispatchers.IO) {
            if (!::appContext.isInitialized) return@withContext null
            peers.firstNotNullOfOrNull { authority ->
                try {
                    appContext.contentResolver.openInputStream(Uri.parse("content://$authority/$path"))
                        ?.use { it.readBytes().decodeToString() }
                } catch (_: Exception) { null } // not installed, not same signer, or file missing
            }
        }
    }
}
