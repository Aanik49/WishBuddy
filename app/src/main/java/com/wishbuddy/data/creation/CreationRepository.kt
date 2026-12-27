package com.wishbuddy.data.creation

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.wishbuddy.data.local.ProjectDao
import com.wishbuddy.data.local.ProjectEntity
import com.wishbuddy.data.local.ProjectType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private const val MAX_PHOTO = 1024

enum class ExportFormat(val extension: String, val mimeType: String) {
    PNG("png", "image/png"), WEBP("webp", "image/webp"), JPEG("jpg", "image/jpeg")
}

@Singleton
class CreationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: ProjectDao,
) {
    val renderer = DesignRenderer(context)
    val projects = dao.observeAll()

    suspend fun load(id: Long): ProjectEntity? = dao.find(id)

    /** Renders the file and stores the editable project beside it. Returns the project id. */
    suspend fun save(id: Long, title: String, design: Design, format: ExportFormat, draft: Boolean): Long = withContext(Dispatchers.IO) {
        val old = if (id == 0L) null else dao.find(id)
        val folder = File(context.filesDir, "creations").apply { mkdirs() }
        val file = File(folder, "wish_${System.currentTimeMillis()}.${format.extension}")
        val bitmap = Bitmap.createBitmap(design.width, design.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // JPEG has no transparency; without this, empty areas would turn black.
        if (format == ExportFormat.JPEG) canvas.drawColor(Color.WHITE)
        renderer.draw(canvas, design.width, design)
        file.outputStream().use { out ->
            val type = when {
                format == ExportFormat.PNG -> Bitmap.CompressFormat.PNG
                format == ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Bitmap.CompressFormat.WEBP_LOSSLESS
                else -> @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
            }
            if (!bitmap.compress(type, if (format == ExportFormat.JPEG) 92 else 100, out)) throw IOException("Could not encode the picture")
        }
        val now = System.currentTimeMillis()
        val newId = dao.upsert(
            ProjectEntity(
                id = old?.id ?: 0, title = old?.title ?: title, type = if (design.poster) ProjectType.POSTER else ProjectType.STICKER, isDraft = draft,
                isFavorite = old?.isFavorite ?: false, dataJson = design.toJson(), exportPath = file.absolutePath,
                createdAt = old?.createdAt ?: now, updatedAt = now,
            ),
        )
        old?.exportPath?.let { File(it).delete() }
        // Upsert returns -1 when it updated an existing row.
        old?.id ?: newId
    }

    suspend fun rename(id: Long, title: String) = dao.rename(id, title)

    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    suspend fun delete(project: ProjectEntity) = withContext(Dispatchers.IO) {
        dao.delete(project.id)
        project.exportPath?.let { File(it).delete() }
        Unit
    }

    fun shareUri(path: String): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", File(path))

    /** Android 10+ only; no permission needed. */
    suspend fun saveToGallery(path: String): Unit = withContext(Dispatchers.IO) {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        val file = File(path)
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Images.Media.MIME_TYPE, if (file.extension == "jpg") "image/jpeg" else "image/${file.extension}")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Wish Buddy")
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("MediaStore refused the image")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("Cannot open $uri")
            output.use { out -> file.inputStream().use { it.copyTo(out) } }
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    /** Copies a picked photo, scaled down, into private storage so the project can be reopened later. */
    // shortcut: ignores EXIF rotation; add androidx.exifinterface if photos arrive sideways.
    suspend fun importPhoto(uri: Uri): String = withContext(Dispatchers.IO) {
        fun open() = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_PHOTO) sample *= 2
        val bitmap = open().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: throw IOException("Not an image")
        val folder = File(context.filesDir, "photos").apply { mkdirs() }
        val file = File(folder, "photo_${System.currentTimeMillis()}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file.absolutePath
    }
}
