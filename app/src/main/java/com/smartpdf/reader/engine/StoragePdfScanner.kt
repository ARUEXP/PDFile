package com.smartpdf.reader.engine

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.LruCache
import com.smartpdf.reader.model.DarkModeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class PdfFileItem(
    val uri: Uri,
    val name: String,
    val displayTitle: String,
    val folderName: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val path: String
)

object StoragePdfScanner {

    private const val PREFS_NAME = "pdfile_library_prefs"
    private const val KEY_CUSTOM_FOLDERS = "custom_folders"
    private const val PREFIX_FOLDER_OVERRIDE = "folder_override_"
    private const val PREFIX_HEADING_CACHE = "heading_cache_"

    private val thumbnailCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    /**
     * Renders a small, cached Page 1 thumbnail in Smart OLED mode for explorer cards.
     */
    suspend fun loadPdfThumbnail(context: Context, uri: Uri, cacheKey: String): Bitmap? = withContext(Dispatchers.IO) {
        thumbnailCache.get(cacheKey)?.let { return@withContext it }
        try {
            val pfd: ParcelFileDescriptor? = if (uri.scheme == "file" && uri.path != null) {
                ParcelFileDescriptor.open(File(uri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                context.contentResolver.openFileDescriptor(uri, "r")
            }
            pfd?.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount > 0) {
                        val page = renderer.openPage(0)
                        val targetW = 240
                        val targetH = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * targetW).toInt().coerceIn(160, 360)
                        val raw = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        Canvas(raw).drawColor(Color.WHITE)
                        page.render(raw, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        thumbnailCache.put(cacheKey, raw)
                        return@withContext raw
                    }
                }
            }
        } catch (_: Exception) {}
        null
    }

    fun sharePdf(context: Context, uri: Uri, title: String) {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share $title"))
        } catch (_: Exception) {}
    }

    fun deletePdf(context: Context, uri: Uri, path: String): Boolean {
        return try {
            if (path.isNotBlank()) {
                val f = File(path)
                if (f.exists() && f.delete()) return true
            }
            context.contentResolver.delete(uri, null, null) > 0
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Finds groups of duplicate PDFs (same filename and byte size) sorted newest-first per group.
     */
    fun findDuplicateGroups(pdfs: List<PdfFileItem>): List<List<PdfFileItem>> {
        return pdfs.groupBy { "${it.name.lowercase()}_${it.sizeBytes}" }
            .values
            .filter { it.size > 1 }
            .map { group -> group.sortedByDescending { it.lastModified } }
    }

    fun getCustomFolders(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getStringSet(KEY_CUSTOM_FOLDERS, null)
        return if (raw.isNullOrEmpty()) {
            listOf("Study & Notes", "Exams & Papers", "Code & Tech", "Personal & Docs", "General")
        } else {
            raw.toList().sorted()
        }
    }

    fun saveCustomFolders(context: Context, folders: List<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_CUSTOM_FOLDERS, folders.toSet())
            .apply()
    }

    fun renameFolder(context: Context, oldName: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank() || oldName == trimmed) return
        val folders = getCustomFolders(context).toMutableList()
        val idx = folders.indexOf(oldName)
        if (idx != -1) {
            folders[idx] = trimmed
            saveCustomFolders(context, folders)
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for ((k, v) in prefs.all) {
            if (k.startsWith(PREFIX_FOLDER_OVERRIDE) && v == oldName) {
                editor.putString(k, trimmed)
            }
        }
        editor.apply()
    }

    fun deleteFolder(context: Context, folderName: String) {
        val folders = getCustomFolders(context).toMutableList()
        folders.remove(folderName)
        if (folders.isEmpty()) folders.add("General")
        saveCustomFolders(context, folders)
    }

    fun movePdfToFolder(context: Context, pdfKey: String, targetFolder: String) {
        val folders = getCustomFolders(context).toMutableList()
        if (!folders.contains(targetFolder)) {
            folders.add(targetFolder)
            saveCustomFolders(context, folders)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("$PREFIX_FOLDER_OVERRIDE$pdfKey", targetFolder)
            .apply()
    }

    fun isGenericFileName(name: String): Boolean {
        val base = name.removeSuffix(".pdf").trim()
        return base.startsWith("DOC-", ignoreCase = true) ||
            base.startsWith("IMG", ignoreCase = true) ||
            base.startsWith("Scan", ignoreCase = true) ||
            base.startsWith("Untitled", ignoreCase = true) ||
            base.startsWith("Document", ignoreCase = true) ||
            base.all { it.isDigit() || it == '-' || it == '_' }
    }

    fun categorizeFromText(text: String, fileName: String): String {
        val combined = "$fileName $text".lowercase()
        return when {
            combined.contains("exam") || combined.contains("question") || combined.contains("mse") ||
                combined.contains("paper") || combined.contains("assignment") || combined.contains("quiz") -> "Exams & Papers"
            combined.contains("code") || combined.contains("c++") || combined.contains("java") ||
                combined.contains("python") || combined.contains("algorithm") || combined.contains("struct") ||
                combined.contains("programming") -> "Code & Tech"
            combined.contains("lecture") || combined.contains("notes") || combined.contains("unit") ||
                combined.contains("chapter") || combined.contains("syllabus") -> "Study & Notes"
            combined.contains("invoice") || combined.contains("receipt") || combined.contains("bill") ||
                combined.contains("ticket") || combined.contains("resume") || combined.contains("cv") -> "Personal & Docs"
            else -> "General"
        }
    }

    private fun extractFirstHeadingCached(context: Context, uri: Uri, cacheKey: String): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getString("$PREFIX_HEADING_CACHE$cacheKey", null)?.let { return it }

        var heading = ""
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { doc ->
                    if (doc.numberOfPages > 0) {
                        val stripper = com.tom_roush.pdfbox.text.PDFTextStripper().apply {
                            startPage = 1
                            endPage = 1
                        }
                        val pageText = stripper.getText(doc) ?: ""
                        heading = pageText.lineSequence()
                            .map { it.trim() }
                            .firstOrNull { it.length >= 4 }
                            ?.take(48)
                            ?: ""
                    }
                }
            }
        } catch (_: Exception) {}

        prefs.edit().putString("$PREFIX_HEADING_CACHE$cacheKey", heading).apply()
        return heading
    }

    /**
     * Comprehensive, non-freezing storage scanner for PDFs.
     * Searches MediaStore (Documents and Downloads collections) and scans standard file system folders.
     */
    suspend fun scanStorageForPdfs(context: Context): List<PdfFileItem> = withContext(Dispatchers.IO) {
        val pdfList = mutableListOf<PdfFileItem>()
        val seenKeys = HashSet<String>()

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val validFolders = getCustomFolders(context).toSet()

        fun addIfNew(uri: Uri, name: String, sizeBytes: Long, lastModified: Long, path: String) {
            val key = if (path.isNotBlank()) path.lowercase() else "${name.lowercase()}_$sizeBytes"
            if (!seenKeys.contains(key) && sizeBytes > 0) {
                seenKeys.add(key)
                val heading = if (isGenericFileName(name)) {
                    extractFirstHeadingCached(context, uri, key)
                } else ""
                val displayTitle = heading.ifBlank { name.removeSuffix(".pdf") }
                val overrideFolder = prefs.getString("$PREFIX_FOLDER_OVERRIDE$key", null)
                val autoFolder = categorizeFromText(heading, name)
                val finalFolder = if (overrideFolder != null && validFolders.contains(overrideFolder)) {
                    overrideFolder
                } else if (validFolders.contains(autoFolder)) {
                    autoFolder
                } else {
                    validFolders.firstOrNull() ?: "General"
                }
                pdfList.add(PdfFileItem(uri, name, displayTitle, finalFolder, sizeBytes, lastModified, path))
            }
        }

        // 1. Query MediaStore Files table
        try {
            val queryUri = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.DATE_MODIFIED,
                MediaStore.Files.FileColumns.DATA
            )
            // Query for application/pdf OR files ending in .pdf
            val selection = "(${MediaStore.Files.FileColumns.MIME_TYPE} = ?) OR (${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.pdf') OR (${MediaStore.Files.FileColumns.DATA} LIKE '%.pdf')"
            val selectionArgs = arrayOf("application/pdf")
            val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

            context.contentResolver.query(queryUri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val rawName = cursor.getString(nameCol)
                    val size = cursor.getLong(sizeCol)
                    val date = cursor.getLong(dateCol) * 1000L
                    val path = if (dataCol != -1) cursor.getString(dataCol) ?: "" else ""
                    val name = rawName ?: File(path).name.ifBlank { "Document.pdf" }
                    val contentUri = ContentUris.withAppendedId(queryUri, id)

                    addIfNew(contentUri, name, size, date, path)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 2. Query MediaStore Downloads table on Android 10+ (API 29+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val dlUri = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val dlProj = arrayOf(
                    MediaStore.Downloads._ID,
                    MediaStore.Downloads.DISPLAY_NAME,
                    MediaStore.Downloads.SIZE,
                    MediaStore.Downloads.DATE_MODIFIED
                )
                val dlSelection = "(${MediaStore.Downloads.MIME_TYPE} = ?) OR (${MediaStore.Downloads.DISPLAY_NAME} LIKE '%.pdf')"
                val dlArgs = arrayOf("application/pdf")

                context.contentResolver.query(dlUri, dlProj, dlSelection, dlArgs, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_MODIFIED)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: "Download.pdf"
                        val size = cursor.getLong(sizeCol)
                        val date = cursor.getLong(dateCol) * 1000L
                        val contentUri = ContentUris.withAppendedId(dlUri, id)
                        addIfNew(contentUri, name, size, date, "")
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // 3. Direct Directory Traversal of Public/App Folders
        try {
            val root = Environment.getExternalStorageDirectory()
            val candidateDirs = listOf(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                File(root, "Download"),
                File(root, "Documents"),
                File(root, "WhatsApp/Media/WhatsApp Documents"),
                File(root, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents"),
                File(root, "Telegram/Telegram Documents"),
                File(root, "Books"),
                File(root, "DCIM")
            )

            for (dir in candidateDirs) {
                if (dir != null && dir.exists() && dir.isDirectory) {
                    scanDirDeep(dir, 0, 3) { f ->
                        addIfNew(Uri.fromFile(f), f.name, f.length(), f.lastModified(), f.absolutePath)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return@withContext pdfList.sortedByDescending { it.lastModified }
    }

    private fun scanDirDeep(dir: File, currentDepth: Int, maxDepth: Int, onPdfFound: (File) -> Unit) {
        if (currentDepth > maxDepth) return
        val files = dir.listFiles() ?: return
        for (f in files) {
            if (f.isFile && f.name.endsWith(".pdf", ignoreCase = true)) {
                onPdfFound(f)
            } else if (f.isDirectory && !f.name.startsWith(".") && f.name != "Android") {
                scanDirDeep(f, currentDepth + 1, maxDepth, onPdfFound)
            }
        }
    }
}

