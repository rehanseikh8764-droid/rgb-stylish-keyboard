package com.example

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

enum class ClipEntryType {
    TEXT,
    IMAGE
}

data class ClipEntry(
    val id: String,
    val type: ClipEntryType,
    val text: String = "",
    val imageUri: String = "",
    val label: String = "Screenshot",
    val pinned: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

object ScreenshotClipboardHelper {

    private const val PREF_CLIP_HISTORY = "clip_history"
    private const val PREF_CLIP_ENTRIES_V2 = "clip_entries_v2"
    private const val PREF_LAST_IMAGE_CLIP_URI = "last_image_clip_uri"
    private const val PREF_LAST_TEXT_CLIP = "last_text_clip"
    private const val PREF_DISMISSED_CLIP_TEXT = "dismissed_clip_text"
    private const val PREF_DISMISSED_CLIP_URI = "dismissed_clip_uri"
    private const val MAX_UNPINNED_ENTRIES = 40

    private fun sortedEntries(items: List<ClipEntry>): MutableList<ClipEntry> {
        return items
            .sortedWith(
                compareByDescending<ClipEntry> { it.pinned }
                    .thenByDescending { it.timestamp }
            )
            .toMutableList()
    }

    private fun enforceUnpinnedLimit(items: List<ClipEntry>): MutableList<ClipEntry> {
        val sorted = sortedEntries(items)
        val pinned = sorted.filter { it.pinned }
        val unpinned = sorted.filterNot { it.pinned }.take(MAX_UNPINNED_ENTRIES)
        return (pinned + unpinned).toMutableList()
    }

    fun loadClipEntries(context: Context): MutableList<ClipEntry> {
        val result = mutableListOf<ClipEntry>()
        val prefs = KeyboardPrefs.prefs(context)
        try {
            val v2Str = prefs.getString(PREF_CLIP_ENTRIES_V2, null)
            if (v2Str != null) {
                val arr = JSONArray(v2Str)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { "clip_${i}_${obj.optLong("ts")}" }
                    val type = if (obj.optString("type") == ClipEntryType.IMAGE.name) ClipEntryType.IMAGE else ClipEntryType.TEXT
                    val text = obj.optString("text")
                    val imageUri = obj.optString("imageUri")
                    val label = obj.optString("label", "Screenshot")
                    val pinned = obj.optBoolean("pinned", false)
                    val ts = obj.optLong("ts", System.currentTimeMillis())

                    if (type == ClipEntryType.TEXT && text.isNotBlank()) {
                        result.add(ClipEntry(id, ClipEntryType.TEXT, text = text, pinned = pinned, timestamp = ts))
                    } else if (type == ClipEntryType.IMAGE && imageUri.isNotBlank()) {
                        if (isLocalScreenshotAccessible(context, imageUri)) {
                            result.add(ClipEntry(id, ClipEntryType.IMAGE, imageUri = imageUri, label = label, pinned = pinned, timestamp = ts))
                        }
                    }
                }
                return sortedEntries(result)
            }

            // One-time migration from legacy string-only clipboard history
            val legacyStr = prefs.getString(PREF_CLIP_HISTORY, null)
            if (legacyStr != null) {
                val arr = JSONArray(legacyStr)
                val now = System.currentTimeMillis()
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotBlank()) {
                        result.add(
                            ClipEntry(
                                id = "txt_${now - i}_$i",
                                type = ClipEntryType.TEXT,
                                text = item,
                                pinned = false,
                                timestamp = now - i
                            )
                        )
                    }
                }
                saveClipEntries(context, result)
            }
        } catch (_: Exception) {
        }
        return sortedEntries(result)
    }

    private fun isLocalScreenshotAccessible(context: Context, uriStr: String): Boolean {
        return try {
            val uri = Uri.parse(uriStr)
            if (uri.authority == "${context.packageName}.fileprovider") {
                val name = uri.lastPathSegment ?: return false
                val file = File(File(context.cacheDir, "shared_screenshots"), name)
                file.exists() && file.length() > 0L
            } else {
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun saveClipEntries(context: Context, items: List<ClipEntry>) {
        try {
            val normalized = enforceUnpinnedLimit(items)
            val arr = JSONArray()
            val legacyArr = JSONArray()
            for (item in normalized) {
                arr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("type", item.type.name)
                        .put("text", item.text)
                        .put("imageUri", item.imageUri)
                        .put("label", item.label)
                        .put("pinned", item.pinned)
                        .put("ts", item.timestamp)
                )
                if (item.type == ClipEntryType.TEXT && item.text.isNotBlank()) {
                    legacyArr.put(item.text)
                }
            }
            KeyboardPrefs.prefs(context).edit()
                .putString(PREF_CLIP_ENTRIES_V2, arr.toString())
                .putString(PREF_CLIP_HISTORY, legacyArr.toString())
                .apply()
        } catch (_: Exception) {
        }
    }

    fun loadClipHistory(context: Context): MutableList<String> {
        return loadClipEntries(context)
            .filter { it.type == ClipEntryType.TEXT && it.text.isNotBlank() }
            .map { it.text }
            .toMutableList()
    }

    fun addClipItem(context: Context, text: String): MutableList<String> {
        addTextClip(context, text)
        return loadClipHistory(context)
    }

    fun addTextClip(context: Context, text: String): MutableList<ClipEntry> {
        val trimmed = text.trim()
        val list = loadClipEntries(context)
        if (trimmed.isEmpty()) return list

        val prefs = KeyboardPrefs.prefs(context)
        prefs.edit()
            .remove(PREF_DISMISSED_CLIP_TEXT)
            .putString(PREF_LAST_TEXT_CLIP, trimmed)
            .apply()

        val existingIdx = list.indexOfFirst { it.type == ClipEntryType.TEXT && it.text == trimmed }
        val now = System.currentTimeMillis()
        if (existingIdx >= 0) {
            val prev = list.removeAt(existingIdx)
            list.add(0, prev.copy(timestamp = now))
        } else {
            list.add(
                0,
                ClipEntry(
                    id = "txt_${now}_${trimmed.hashCode()}",
                    type = ClipEntryType.TEXT,
                    text = trimmed,
                    pinned = false,
                    timestamp = now
                )
            )
        }
        val final = enforceUnpinnedLimit(list)
        saveClipEntries(context, final)
        return final
    }

    fun addImageClip(
        context: Context,
        imageUri: String,
        label: String = "Screenshot"
    ): MutableList<ClipEntry> {
        val list = loadClipEntries(context)
        if (imageUri.isBlank()) return list

        KeyboardPrefs.prefs(context).edit()
            .remove(PREF_DISMISSED_CLIP_URI)
            .apply()

        val existingIdx = list.indexOfFirst { it.type == ClipEntryType.IMAGE && it.imageUri == imageUri }
        val now = System.currentTimeMillis()
        if (existingIdx >= 0) {
            val prev = list.removeAt(existingIdx)
            list.add(0, prev.copy(label = label, timestamp = now))
        } else {
            list.add(
                0,
                ClipEntry(
                    id = "img_${now}_${imageUri.hashCode()}",
                    type = ClipEntryType.IMAGE,
                    imageUri = imageUri,
                    label = label,
                    pinned = false,
                    timestamp = now
                )
            )
        }
        val final = enforceUnpinnedLimit(list)
        saveClipEntries(context, final)
        return final
    }

    fun togglePinEntry(context: Context, entryId: String): MutableList<ClipEntry> {
        val list = loadClipEntries(context)
        val idx = list.indexOfFirst { it.id == entryId }
        if (idx >= 0) {
            val cur = list[idx]
            list[idx] = cur.copy(pinned = !cur.pinned)
            val final = sortedEntries(list)
            saveClipEntries(context, final)
            return final
        }
        return list
    }

    fun pinEntries(context: Context, entryIds: Set<String>, pinned: Boolean): MutableList<ClipEntry> {
        val list = loadClipEntries(context)
        var changed = false
        for (i in list.indices) {
            if (list[i].id in entryIds && list[i].pinned != pinned) {
                list[i] = list[i].copy(pinned = pinned)
                changed = true
            }
        }
        if (changed) {
            val final = sortedEntries(list)
            saveClipEntries(context, final)
            return final
        }
        return list
    }

    fun removeClipEntry(context: Context, entryId: String): MutableList<ClipEntry> {
        return removeClipEntries(context, setOf(entryId))
    }

    fun removeClipEntries(context: Context, entryIds: Set<String>): MutableList<ClipEntry> {
        if (entryIds.isEmpty()) return loadClipEntries(context)
        val list = loadClipEntries(context)
        val removed = list.filter { it.id in entryIds }
        if (removed.isEmpty()) return list

        val remaining = list.filterNot { it.id in entryIds }.toMutableList()
        val recentSc = KeyboardPrefs.getRecentScreenshotUri(context)
        val prefsEditor = KeyboardPrefs.prefs(context).edit()

        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val primaryText = getPrimaryClipTextSafe(context, cm)
        val primaryUri = getPrimaryClipUriSafe(cm)

        var shouldClearSystemClip = false
        for (entry in removed) {
            if (entry.type == ClipEntryType.IMAGE) {
                if (recentSc == entry.imageUri) {
                    KeyboardPrefs.clearRecentScreenshot(context)
                }
                if (primaryUri != null && (primaryUri == entry.imageUri || primaryUri == KeyboardPrefs.prefs(context).getString(PREF_LAST_IMAGE_CLIP_URI, null))) {
                    prefsEditor.putString(PREF_DISMISSED_CLIP_URI, primaryUri)
                    shouldClearSystemClip = true
                }
                deleteLocalFileIfUnreferenced(context, entry.imageUri, remaining)
            } else if (entry.type == ClipEntryType.TEXT) {
                if (!primaryText.isNullOrEmpty() && primaryText == entry.text) {
                    prefsEditor.putString(PREF_DISMISSED_CLIP_TEXT, primaryText)
                    shouldClearSystemClip = true
                }
            }
        }

        prefsEditor.apply()
        if (shouldClearSystemClip) {
            clearPrimaryClipSafe(cm)
        }

        val final = sortedEntries(remaining)
        saveClipEntries(context, final)
        return final
    }

    fun removeClipItem(context: Context, item: String): MutableList<String> {
        val list = loadClipEntries(context)
        val match = list.firstOrNull { it.type == ClipEntryType.TEXT && it.text == item }
        if (match != null) {
            removeClipEntry(context, match.id)
        }
        return loadClipHistory(context)
    }

    fun clearAllClips(context: Context, includePinned: Boolean = false): MutableList<ClipEntry> {
        val list = loadClipEntries(context)
        val remaining = if (includePinned) mutableListOf() else list.filter { it.pinned }.toMutableList()
        val removed = if (includePinned) list else list.filterNot { it.pinned }

        val prefs = KeyboardPrefs.prefs(context)
        val prefsEditor = prefs.edit()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

        getPrimaryClipTextSafe(context, cm)?.let { curTxt ->
            val removesCurrentText = includePinned || remaining.none { it.type == ClipEntryType.TEXT && it.text == curTxt }
            if (removesCurrentText) {
                prefsEditor.putString(PREF_DISMISSED_CLIP_TEXT, curTxt)
            }
        }
        getPrimaryClipUriSafe(cm)?.let { curUri ->
            val removesCurrentUri = includePinned || remaining.none { it.type == ClipEntryType.IMAGE && it.imageUri == curUri }
            if (removesCurrentUri) {
                prefsEditor.putString(PREF_DISMISSED_CLIP_URI, curUri)
            }
        }
        prefsEditor.apply()

        val recentSc = KeyboardPrefs.getRecentScreenshotUri(context)
        if (recentSc != null && (includePinned || removed.any { it.imageUri == recentSc })) {
            KeyboardPrefs.clearRecentScreenshot(context)
        }

        for (entry in removed) {
            if (entry.type == ClipEntryType.IMAGE) {
                deleteLocalFileIfUnreferenced(context, entry.imageUri, remaining)
            }
        }

        if (includePinned || remaining.isEmpty()) {
            clearPrimaryClipSafe(cm)
        }

        val final = sortedEntries(remaining)
        saveClipEntries(context, final)
        return final
    }

    fun clearClipHistory(context: Context): MutableList<String> {
        clearAllClips(context, includePinned = true)
        return mutableListOf()
    }

    private fun deleteLocalFileIfUnreferenced(context: Context, imageUri: String, remaining: List<ClipEntry>) {
        if (remaining.any { it.imageUri == imageUri }) return
        try {
            val uri = Uri.parse(imageUri)
            if (uri.authority == "${context.packageName}.fileprovider") {
                val name = uri.lastPathSegment ?: return
                val file = File(File(context.cacheDir, "shared_screenshots"), name)
                if (file.exists()) file.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun getPrimaryClipTextSafe(context: Context, cm: ClipboardManager?): String? {
        return try {
            val clip = cm?.primaryClip ?: return null
            if (clip.itemCount <= 0) return null
            clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    private fun getPrimaryClipUriSafe(cm: ClipboardManager?): String? {
        return try {
            val clip = cm?.primaryClip ?: return null
            if (clip.itemCount <= 0) return null
            for (i in 0 until clip.itemCount) {
                val u = clip.getItemAt(i).uri
                if (u != null) return u.toString()
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun clearPrimaryClipSafe(cm: ClipboardManager?) {
        if (cm == null) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                cm.clearPrimaryClip()
            } else {
                cm.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Reads current system clipboard + linked SAF Screenshots folders.
     * - Respects dismissed/cleared clips so deleted items NEVER reappear.
     * - Saves newly captured screenshots into persistent clipboard entries AND updates the top bar chip.
     */
    fun syncAllScreenshotSources(context: Context): MutableList<ClipEntry> {
        syncFromSafScreenshotTrees(context)
        return syncPrimaryClipEntries(context)
    }

    private fun extractItemCandidateUris(item: ClipData.Item): List<Uri> {
        val out = mutableListOf<Uri>()
        item.uri?.let { out.add(it) }
        item.intent?.let { intent ->
            intent.data?.let { out.add(it) }
            @Suppress("DEPRECATION")
            val stream = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (stream != null) out.add(stream)
        }
        val html = item.htmlText
        if (!html.isNullOrBlank()) {
            val match = Regex("""src\s*=\s*["'](content://[^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
            match?.groupValues?.getOrNull(1)?.let { src ->
                runCatching { Uri.parse(src) }.getOrNull()?.let { out.add(it) }
            }
        }
        val txt = item.text?.toString()?.trim()
        if (!txt.isNullOrBlank() && txt.startsWith("content://") &&
            (txt.contains("image", ignoreCase = true) ||
                txt.contains("screenshot", ignoreCase = true) ||
                txt.contains("media", ignoreCase = true) ||
                txt.contains("smartcapture", ignoreCase = true))
        ) {
            runCatching { Uri.parse(txt) }.getOrNull()?.let { out.add(it) }
        }
        return out.distinct()
    }

    fun syncPrimaryClipEntries(context: Context): MutableList<ClipEntry> {
        var list = loadClipEntries(context)
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return list
            val clip = cm.primaryClip ?: return list
            if (clip.itemCount <= 0) return list

            val prefs = KeyboardPrefs.prefs(context)
            val dismissedUri = prefs.getString(PREF_DISMISSED_CLIP_URI, null)
            val dismissedText = prefs.getString(PREF_DISMISSED_CLIP_TEXT, null)

            val desc = clip.description
            val hasImageDescMime = desc != null && (0 until desc.mimeTypeCount).any { idx ->
                desc.getMimeType(idx).startsWith("image/", ignoreCase = true)
            }

            for (i in 0 until clip.itemCount) {
                val item = clip.getItemAt(i)
                val uris = extractItemCandidateUris(item)
                for (uri in uris) {
                    val uriStr = uri.toString()
                    if (uriStr == dismissedUri) {
                        return list
                    }

                    val resolverMime = try {
                        context.contentResolver.getType(uri)
                    } catch (_: Exception) {
                        null
                    }
                    val looksLikeImage = hasImageDescMime ||
                        resolverMime?.startsWith("image/", ignoreCase = true) == true ||
                        isDecodableImageUri(context, uri)

                    if (looksLikeImage) {
                        val prevSeen = prefs.getString(PREF_LAST_IMAGE_CLIP_URI, null)
                        if (uriStr != prevSeen) {
                            val cached = cachePickedImageAsScreenshot(context, uri, "Screenshot")
                            if (cached != null) {
                                prefs.edit()
                                    .putString(PREF_LAST_IMAGE_CLIP_URI, uriStr)
                                    .remove(PREF_DISMISSED_CLIP_URI)
                                    .apply()
                                list = loadClipEntries(context)
                            }
                        }
                        return list
                    }
                }
            }

            val firstText = clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
            if (!firstText.isNullOrEmpty()) {
                if (firstText == dismissedText) {
                    return list
                }
                val lastSyncedText = prefs.getString(PREF_LAST_TEXT_CLIP, null)
                val alreadyExists = list.any { it.type == ClipEntryType.TEXT && it.text == firstText }
                if (firstText != lastSyncedText || !alreadyExists) {
                    return addTextClip(context, firstText)
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun syncFromSafScreenshotTrees(context: Context, onFirstGrant: Boolean = false): Boolean {
        val treeUris = KeyboardPrefs.getScreenshotTreeUris(context)
        if (treeUris.isEmpty()) return false

        val prefs = KeyboardPrefs.prefs(context)
        val seenRaw = prefs.getString(KeyboardPrefs.KEY_SEEN_SAF_DOC_IDS, "") ?: ""
        val seenKeys = seenRaw.split("\u001F").filter { it.isNotBlank() }.toMutableList()
        val seenSet = seenKeys.toMutableSet()
        val nowMs = System.currentTimeMillis()
        val lastSyncMs = prefs.getLong(KeyboardPrefs.KEY_LAST_SAF_SYNC_MS, 0L)
        val recencyFloor = when {
            onFirstGrant -> nowMs - 3 * 60_000L
            lastSyncMs > 0L -> (lastSyncMs - 15_000L).coerceAtLeast(nowMs - 24 * 60 * 60_000L)
            else -> nowMs - 10 * 60_000L
        }

        data class SafImageCandidate(val docId: String, val docUri: Uri, val lastMod: Long, val key: String)
        val newCandidates = mutableListOf<SafImageCandidate>()

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE
        )

        fun scanFolderDoc(treeUri: Uri, folderDocId: String, allowSubdir: Boolean) {
            try {
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderDocId)
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    if (idCol < 0 || mimeCol < 0) return@use

                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(idCol) ?: continue
                        val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                        val mime = cursor.getString(mimeCol) ?: ""
                        val lastMod = if (modCol >= 0) cursor.getLong(modCol) else 0L
                        val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 1L

                        if (allowSubdir && mime == DocumentsContract.Document.MIME_TYPE_DIR &&
                            name.equals("Screenshots", ignoreCase = true)
                        ) {
                            scanFolderDoc(treeUri, docId, false)
                            continue
                        }

                        if (!mime.startsWith("image/", ignoreCase = true)) continue
                        if (size <= 0L) continue
                        if (name.startsWith(".pending", ignoreCase = true) ||
                            name.startsWith(".trashed", ignoreCase = true) ||
                            name.endsWith(".tmp", ignoreCase = true)
                        ) continue
                        if (lastMod > 0L && lastMod < recencyFloor) continue

                        val uniqueKey = "$docId|$lastMod"
                        if (uniqueKey !in seenSet) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            newCandidates.add(SafImageCandidate(docId, docUri, lastMod, uniqueKey))
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        for (treeStr in treeUris) {
            try {
                val treeUri = Uri.parse(treeStr)
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                scanFolderDoc(treeUri, rootDocId, allowSubdir = true)
            } catch (_: Exception) {
            }
        }

        if (newCandidates.isEmpty()) {
            prefs.edit().putLong(KeyboardPrefs.KEY_LAST_SAF_SYNC_MS, nowMs).apply()
            return false
        }

        var importedAny = false
        val ordered = newCandidates.sortedBy { it.lastMod }.takeLast(3)
        for (cand in ordered) {
            val cached = cachePickedImageAsScreenshot(context, cand.docUri, "Screenshot")
            if (cached != null) {
                importedAny = true
            }
            if (cand.key !in seenSet) {
                seenKeys.add(cand.key)
                seenSet.add(cand.key)
            }
        }
        val trimmedSeen = seenKeys.takeLast(80)
        prefs.edit()
            .putString(KeyboardPrefs.KEY_SEEN_SAF_DOC_IDS, trimmedSeen.joinToString("\u001F"))
            .putLong(KeyboardPrefs.KEY_LAST_SAF_SYNC_MS, nowMs)
            .apply()
        return importedAny
    }

    fun extractImageUrisFromIntent(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val action = intent.action
        val out = mutableListOf<Uri>()
        if (action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            val single = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (single != null) out.add(single)
        } else if (action == Intent.ACTION_SEND_MULTIPLE) {
            @Suppress("DEPRECATION")
            val list = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            if (list != null) out.addAll(list)
        }
        return out
    }

    fun syncPrimaryClip(context: Context): MutableList<String> {
        return syncPrimaryClipEntries(context)
            .filter { it.type == ClipEntryType.TEXT && it.text.isNotBlank() }
            .map { it.text }
            .toMutableList()
    }

    private fun isDecodableImageUri(context: Context, uri: Uri): Boolean {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
            opts.outWidth > 0 && opts.outHeight > 0
        } catch (_: Exception) {
            false
        }
    }

    private fun pruneUnreferencedScreenshotFiles(context: Context, dir: File) {
        try {
            val activeNames = loadClipEntries(context)
                .asSequence()
                .filter { it.type == ClipEntryType.IMAGE }
                .mapNotNull { runCatching { Uri.parse(it.imageUri).lastPathSegment }.getOrNull() }
                .toMutableSet()
            KeyboardPrefs.getRecentScreenshotUri(context)?.let { rec ->
                runCatching { Uri.parse(rec).lastPathSegment }.getOrNull()?.let { activeNames.add(it) }
            }

            val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
            var unreferencedCount = 0
            for (file in files) {
                if (file.name !in activeNames) {
                    unreferencedCount++
                    if (unreferencedCount > 5) {
                        file.delete()
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun cachePickedImageAsScreenshot(
        context: Context,
        sourceUri: Uri,
        label: String = "Screenshot"
    ): Uri? {
        return try {
            // Skip re-copying if sourceUri is already one of our cached FileProvider URIs
            if (sourceUri.authority == "${context.packageName}.fileprovider") {
                val uriStr = sourceUri.toString()
                addImageClip(context, uriStr, label)
                KeyboardPrefs.setRecentScreenshot(context, uriStr, label)
                return sourceUri
            }

            // Validate image bounds quickly without decoding full bitmap into RAM
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            } ?: context.contentResolver.openAssetFileDescriptor(sourceUri, "r")?.use { afd ->
                afd.createInputStream().use { input ->
                    BitmapFactory.decodeStream(input, null, bounds)
                }
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null
            }

            val mime = bounds.outMimeType ?: context.contentResolver.getType(sourceUri) ?: "image/png"
            val ext = if (mime.contains("jpeg", ignoreCase = true) || mime.contains("jpg", ignoreCase = true)) "jpg" else "png"

            val dir = File(context.cacheDir, "shared_screenshots").apply { mkdirs() }
            pruneUnreferencedScreenshotFiles(context, dir)

            val outFile = File(dir, "screenshot_${System.currentTimeMillis()}.$ext")
            var copied = false
            try {
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(outFile).use { fos ->
                        input.copyTo(fos)
                        copied = true
                    }
                }
            } catch (_: Exception) {
            }
            if (!copied) {
                try {
                    context.contentResolver.openAssetFileDescriptor(sourceUri, "r")?.use { afd ->
                        afd.createInputStream().use { input ->
                            FileOutputStream(outFile).use { fos ->
                                input.copyTo(fos)
                                copied = true
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }
            if (!copied || !outFile.exists() || outFile.length() <= 0L) {
                outFile.delete()
                return null
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val uriStr = contentUri.toString()
            addImageClip(context, uriStr, label)
            KeyboardPrefs.setRecentScreenshot(context, uriStr, label)
            contentUri
        } catch (_: Exception) {
            null
        }
    }

    fun saveBitmapAsScreenshot(
        context: Context,
        bitmap: Bitmap,
        label: String = "Screenshot"
    ): Uri? {
        return try {
            val dir = File(context.cacheDir, "shared_screenshots").apply { mkdirs() }
            pruneUnreferencedScreenshotFiles(context, dir)

            val outFile = File(dir, "screenshot_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val uriStr = contentUri.toString()
            addImageClip(context, uriStr, label)
            KeyboardPrefs.setRecentScreenshot(context, uriStr, label)
            contentUri
        } catch (_: Exception) {
            null
        }
    }

    fun loadThumbnail(context: Context, uriString: String?, maxDimPx: Int = 140): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(uriString)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
            var sample = 1
            val w = opts.outWidth
            val h = opts.outHeight
            if (w > 0 && h > 0) {
                while (w / sample > maxDimPx * 2 && h / sample > maxDimPx * 2) {
                    sample *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun commitScreenshotToApp(
        context: Context,
        ic: InputConnection?,
        editorInfo: EditorInfo?,
        uriString: String
    ): String {
        val uri = try {
            Uri.parse(uriString)
        } catch (_: Exception) {
            return "Invalid image"
        }

        val mime = context.contentResolver.getType(uri) ?: if (uriString.endsWith(".jpg", ignoreCase = true)) "image/jpeg" else "image/png"

        if (ic != null && editorInfo != null) {
            val mimeTypes = EditorInfoCompat.getContentMimeTypes(editorInfo)
            val supportsImage = mimeTypes.any {
                it.equals("image/png", ignoreCase = true) ||
                    it.equals("image/jpeg", ignoreCase = true) ||
                    it.equals("image/jpg", ignoreCase = true) ||
                    it.equals("image/*", ignoreCase = true) ||
                    it.equals("*/*", ignoreCase = true)
            }
            if (supportsImage) {
                try {
                    val pkg = editorInfo.packageName
                    if (!pkg.isNullOrBlank()) {
                        context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val info = InputContentInfoCompat(
                        uri,
                        ClipDescription("Screenshot", arrayOf(mime)),
                        null
                    )
                    val flags = if (Build.VERSION.SDK_INT >= 25) {
                        InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
                    } else 0
                    val ok = InputConnectionCompat.commitContent(ic, editorInfo, info, flags, null)
                    if (ok) {
                        return "Uploaded!"
                    }
                } catch (_: Exception) {
                }
            }
        }

        // Fallback: place URI on system clipboard without triggering dismiss lock
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            KeyboardPrefs.prefs(context).edit()
                .putString(PREF_LAST_IMAGE_CLIP_URI, uriString)
                .remove(PREF_DISMISSED_CLIP_URI)
                .apply()
            cm?.setPrimaryClip(ClipData.newUri(context.contentResolver, "Screenshot", uri))
            "Copied Image!"
        } catch (_: Exception) {
            "Ready to Share"
        }
    }
}
