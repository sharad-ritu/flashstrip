package io.github.sharadritu.flashstrip

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.UUID

class PhotoStorage(private val context: Context) {
    fun newSourceFile(): File =
        File(context.cacheDir, "sources").apply { mkdirs() }.resolve("${UUID.randomUUID()}.jpg")

    fun importPhoto(uri: Uri): File {
        val file = newSourceFile()
        try {
            val stream =
                context.contentResolver.openInputStream(uri)
                    ?: throw IOException("The photo is unavailable.")
            stream.use { input -> file.outputStream().use { input.copyTo(it) } }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Choose a supported image." }
            return file
        } catch (error: Throwable) {
            file.delete()
            throw error
        }
    }

    fun save(bitmap: Bitmap): Uri {
        val name = "Flashstrip_${System.currentTimeMillis()}.png"
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.WIDTH, bitmap.width)
                put(MediaStore.Images.Media.HEIGHT, bitmap.height)
                if (Build.VERSION.SDK_INT >= 29) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Flashstrip",
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                } else {
                    @Suppress("DEPRECATION")
                    val folder =
                        File(
                            Environment.getExternalStoragePublicDirectory(
                                Environment.DIRECTORY_PICTURES,
                            ),
                            "Flashstrip",
                        )
                    if (!folder.exists() && !folder.mkdirs())
                        throw IOException("The gallery folder could not be created.")
                    @Suppress("DEPRECATION")
                    put(MediaStore.Images.Media.DATA, File(folder, name).path)
                }
            }
        val resolver = context.contentResolver
        val uri =
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("The gallery is unavailable.")
        try {
            val stream =
                resolver.openOutputStream(uri) ?: throw IOException("The photo could not be saved.")
            stream.use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            if (Build.VERSION.SDK_INT >= 29)
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                    null,
                    null,
                )
            return uri
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    fun shareIntent(bitmap: Bitmap): Intent {
        val directory = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(directory, "Flashstrip_${UUID.randomUUID()}.png")
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Flashstrip photo", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
