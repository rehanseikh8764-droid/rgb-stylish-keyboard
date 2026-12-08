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
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream

object ScreenshotClipboardHelper {

    private const val PREF_CLIP_HISTORY = "clip_history"
    private const val PREF_LAST_IMAGE_CLIP_URI = "last_image_clip_uri"

    fun loadClipHistory(context: Context): MutableList<String> {
        val result = mutableListOf<String>()
        try {
            val jsonStr = KeyboardPrefs.prefs(context).getString(PREF_CLIP_HISTORY, null) ?: return result
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val item = arr.optString(i)
                if (item.isNotBlank()) result.add(item)
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun saveClipHistory(context: Context, items: List<String>) {
        try {
            val arr = JSONArray()
            for (item in items) arr.put(item)
            KeyboardPrefs.prefs(context).edit().putString(PREF_CLIP_HISTORY, arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun addClipItem(context: Context, text: String): MutableList<String> {
        val trimmed = text.trim()
        val list = loadClipHistory(context)
        if (trimmed.isEmpty()) return list
        list.remove(trimmed)
        list.add(0, trimmed)
        if (list.size > 25) {
            list.subList(25, list.size).clear()
        }
        saveClipHistory(context, list)
        return list
    }

    fun removeClipItem(context: Context, item: String): MutableList<String> {
        val list = loadClipHistory(context)
        list.remove(item)
        saveClipHistory(context, list)
        return list
    }

    fun clearClipHistory(context: Context): MutableList<String> {
        saveClipHistory(context, emptyList())
        return mutableListOf()
    }

    /**
     * Reads current system clipboard.
     * - If an image MIME URI is present on clipboard (such as a newly taken screenshot or copied image),
     *   caches it in FileProvider and surfaces it as the active Recent Screenshot Pill.
     * - If text is present, adds it to clean clipboard history.
     */
    fun syncPrimaryClip(context: Context): MutableList<String> {
        val list = loadClipHistory(context)
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return list
            val clip = cm.primaryClip ?: return list
            if (clip.itemCount <= 0) return list

            val desc = clip.description
            val hasImageDescMime = desc != null && (0 until desc.mimeTypeCount).any { idx ->
                desc.getMimeType(idx).startsWith("image/", ignoreCase = true)
            }

            for (i in 0 until clip.itemCount) {
                val item = clip.getItemAt(i)
                val uri = item.uri ?: item.text?.toString()?.trim()?.takeIf {
                    it.startsWith("content://") && it.contains("image", ignoreCase = true)
                }?.let { Uri.parse(it) }

                if (uri != null) {
                    val resolverMime = try {
                        context.contentResolver.getType(uri)
                    } catch (_: Exception) {
                        null
                    }
                    val looksLikeImage = hasImageDescMime ||
                        resolverMime?.startsWith("image/", ignoreCase = true) == true ||
                        isDecodableImageUri(context, uri)

                    if (looksLikeImage) {
                        val uriStr = uri.toString()
                        val prevSeen = KeyboardPrefs.prefs(context).getString(PREF_LAST_IMAGE_CLIP_URI, null)
                        if (uriStr != prevSeen) {
                            val cached = cachePickedImageAsScreenshot(context, uri, "Screenshot")
                            if (cached != null) {
                                KeyboardPrefs.prefs(context).edit().putString(PREF_LAST_IMAGE_CLIP_URI, uriStr).apply()
                            }
                        }
                        return list
                    }
                }
            }

            val firstText = clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
            if (!firstText.isNullOrEmpty()) {
                return addClipItem(context, firstText)
            }
        } catch (_: Exception) {
        }
        return list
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

    fun cachePickedImageAsScreenshot(
        context: Context,
        sourceUri: Uri,
        label: String = "Screenshot"
    ): Uri? {
        return try {
            val dir = File(context.cacheDir, "shared_screenshots").apply { mkdirs() }
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(4)?.forEach { it.delete() }

            val outFile = File(dir, "screenshot_${System.currentTimeMillis()}.png")
            var bmp: Bitmap? = null
            try {
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    bmp = BitmapFactory.decodeStream(input)
                }
            } catch (_: Exception) {
            }
            if (bmp == null) {
                try {
                    context.contentResolver.openAssetFileDescriptor(sourceUri, "r")?.use { afd ->
                        afd.createInputStream().use { input ->
                            bmp = BitmapFactory.decodeStream(input)
                        }
                    }
                } catch (_: Exception) {
                }
            }
            val decoded = bmp ?: return null
            FileOutputStream(outFile).use { fos ->
                decoded.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            decoded.recycle()

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            KeyboardPrefs.setRecentScreenshot(context, contentUri.toString(), label)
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
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(4)?.forEach { it.delete() }

            val outFile = File(dir, "screenshot_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            KeyboardPrefs.setRecentScreenshot(context, contentUri.toString(), label)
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

        // 1. Try direct rich-content commit (WhatsApp, Keep Notes, Messages, Telegram, etc.)
        if (ic != null && editorInfo != null) {
            val mimeTypes = EditorInfoCompat.getContentMimeTypes(editorInfo)
            val supportsImage = mimeTypes.any {
                it.equals("image/png", ignoreCase = true) ||
                    it.equals("image/jpeg", ignoreCase = true) ||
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
                        ClipDescription("Screenshot", arrayOf("image/png")),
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

        // 2. Fallback: put URI on clipboard so user can paste/share into any app
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newUri(context.contentResolver, "Screenshot", uri))
            KeyboardPrefs.prefs(context).edit().putString(PREF_LAST_IMAGE_CLIP_URI, uriString).apply()
            "Copied Image!"
        } catch (_: Exception) {
            "Ready to Share"
        }
    }
}
