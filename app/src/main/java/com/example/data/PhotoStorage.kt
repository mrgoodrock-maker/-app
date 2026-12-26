package com.example.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object PhotoStorage {

    data class SavedPhoto(
        val absolutePath: String,
        val fileName: String,
    )

    private fun photosDir(context: Context): File =
        File(context.filesDir, "survey_photos").apply { mkdirs() }

    private fun captureCacheDir(context: Context): File =
        File(context.cacheDir, "camera_captures").apply { mkdirs() }

    fun createCameraOutputUri(context: Context): Pair<Uri, File> {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val file = File(captureCacheDir(context), "ECO_${stamp}_${UUID.randomUUID().toString().take(4)}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return uri to file
    }

    fun copyUriToInternal(context: Context, sourceUri: Uri): SavedPhoto? = runCatching {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "ECO_${stamp}_${UUID.randomUUID().toString().take(4)}.jpg"
        val dest = File(photosDir(context), fileName)
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        if (dest.length() == 0L) {
            dest.delete()
            return null
        }
        SavedPhoto(absolutePath = dest.absolutePath, fileName = fileName)
    }.getOrNull()

    fun copyFileToInternal(context: Context, sourceFile: File): SavedPhoto? = runCatching {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return null
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "ECO_${stamp}_${UUID.randomUUID().toString().take(4)}.jpg"
        val dest = File(photosDir(context), fileName)
        sourceFile.inputStream().use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        }
        sourceFile.delete()
        SavedPhoto(absolutePath = dest.absolutePath, fileName = fileName)
    }.getOrNull()

    fun existingFile(path: String): File? {
        if (path.isBlank()) return null
        val f = File(path)
        return if (f.exists() && f.isFile) f else null
    }
}
