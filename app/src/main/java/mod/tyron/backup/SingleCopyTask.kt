package mod.tyron.backup

import android.annotation.SuppressLint
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import pro.sketchware.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

class SingleCopyTask(private val context: Context, private val callback: CallBackTask) {

    interface CallBackTask {
        fun onCopyPreExecute()
        fun onCopyProgressUpdate(progress: Int)
        fun onCopyPostExecute(path: String, success: Boolean, error: String)
    }

    fun copyFile(uri: Uri) {
        CoroutineScope(Dispatchers.Main).launch {
            callback.onCopyPreExecute()
            val result = withContext(Dispatchers.IO) {
                copyFileInBackground(uri)
            }
            callback.onCopyPostExecute(result.first, result.second, result.third)
        }
    }

    @SuppressLint("Range")
    private fun copyFileInBackground(uri: Uri): Triple<String, Boolean, String> {
        var pathPlusName = ""
        var errorReason = ""
        var success = false
        var copiedFile: File? = null

        try {
            val folder = context.cacheDir
            val fileName = safeFileName(uri)
            val extension = fileName.substringAfterLast('.', "").lowercase()
            if (extension !in ALLOWED_EXTENSIONS) {
                throw IOException(context.getString(R.string.ui_import_unsupported_type))
            }
            val file = File(folder, fileName)
            val canonicalFolder = folder.canonicalPath + File.separator
            if (!file.canonicalPath.startsWith(canonicalFolder)) {
                throw IOException(context.getString(R.string.ui_import_invalid_name))
            }
            copiedFile = file

            val returnCursor: Cursor? = context.contentResolver.query(uri, null, null, null, null)
            val inputStream: InputStream = context.contentResolver.openInputStream(uri)
                ?: throw IOException(context.getString(R.string.ui_import_open_failed))
            val size = returnCursor?.use {
                if (it.moveToFirst()) {
                    when (uri.scheme) {
                        "content" -> {
                            val sizeIndex = it.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIndex != -1 && !it.isNull(sizeIndex)) {
                                it.getLong(sizeIndex)
                            } else {
                                -1L
                            }
                        }
                        "file" -> uri.path?.let { path -> File(path).length() } ?: -1L
                        else -> -1L
                    }
                } else -1L
            } ?: -1L

            if (size == 0L) throw IOException(context.getString(R.string.ui_import_empty_file))
            if (size > MAX_IMPORT_BYTES) throw IOException(context.getString(R.string.ui_import_too_large))

            pathPlusName = file.absolutePath

            inputStream.use { input ->
                BufferedInputStream(input).use { bis ->
                    FileOutputStream(file).use { fos ->
                        val data = ByteArray(8192)
                        var total: Long = 0
                        var count: Int
                        while (bis.read(data).also { count = it } != -1) {
                            total += count
                            if (total > MAX_IMPORT_BYTES) {
                                throw IOException(context.getString(R.string.ui_import_too_large))
                            }
                            if (size != -1L) {
                                callback.onCopyProgressUpdate((total * 100 / size).toInt())
                            }
                            fos.write(data, 0, count)
                        }
                        fos.flush()
                    }
                }
            }
            success = true
        } catch (e: Exception) {
            copiedFile?.delete()
            errorReason = e.message ?: context.getString(R.string.ui_import_open_failed)
        }

        return Triple(pathPlusName, success, errorReason)
    }

    private fun safeFileName(uri: Uri): String {
        val raw = getFileName(uri)
        val base = raw.substringAfterLast('/').substringAfterLast('\\').replace("\u0000", "").trim()
        return if (base.isEmpty() || base == "." || base == "..") "backup.swb" else base
    }

    private companion object {
        private const val MAX_IMPORT_BYTES = 2L * 1024 * 1024 * 1024
        private val ALLOWED_EXTENSIONS = setOf("swb", "zip")
    }

    @SuppressLint("Range")
    private fun getFileName(uri: Uri): String {
        var result: String? = null
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    result = it.getString(it.getColumnIndex(OpenableColumns.DISPLAY_NAME))
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) {
                result = result?.substring(cut + 1)
            }
        }
        return result ?: "unknown"
    }
}
