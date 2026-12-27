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

fun mimeType(path: String) = when (val extension = path.substringAfterLast('.')) {
    "jpg" -> "image/jpeg"
    "mp4" -> "video/mp4"
    else -> "image/$extension"
}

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

    private val exporter = MotionExporter(renderer)

    /** The picture that stands for a creation: the file itself, or the still saved beside a video. */
    fun thumbnail(path: String) = if (path.endsWith(".mp4")) "$path.png" else path

    private fun remove(path: String) {
        File(path).delete()
        if (path.endsWith(".mp4")) File(thumbnail(path)).delete()
    }

    /**
     * Encodes an animated design as GIF or MP4, or only its still for a draft, and records it.
     * A cancelled or failed export leaves no file behind.
     */
    suspend fun saveMotion(id: Long, title: String, design: Design, draft: Boolean, progress: (Float) -> Unit): Pair<Long, String> =
        withContext(Dispatchers.Default) {
            val old = if (id == 0L) null else dao.find(id)
            val folder = File(context.filesDir, "creations").apply { mkdirs() }
            val extension = if (draft) "png" else if (design.video) "mp4" else "gif"
            val file = File(folder, "wish_${System.currentTimeMillis()}.$extension")
            try {
                if (draft) {
                    still(design, file)
                } else if (design.video) {
                    exporter.video(design, file, progress)
                    still(design, File(thumbnail(file.absolutePath)))
                } else {
                    exporter.gif(design, file, progress)
                }
                record(old, title, design, file.absolutePath, draft) to file.absolutePath
            } catch (e: Throwable) {
                remove(file.absolutePath)
                throw e
            }
        }

    private fun still(design: Design, file: File) {
        val width = 540
        val bitmap = Bitmap.createBitmap(width, (width / design.ratio).toInt(), Bitmap.Config.ARGB_8888)
        renderer.draw(Canvas(bitmap).apply { drawColor(Color.WHITE) }, width, design)
        file.outputStream().use { if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("Could not encode the picture") }
    }

    private suspend fun record(old: ProjectEntity?, title: String, design: Design, path: String, draft: Boolean): Long {
        val now = System.currentTimeMillis()
        val newId = dao.upsert(
            ProjectEntity(
                id = old?.id ?: 0, title = old?.title ?: title, type = typeOf(design), isDraft = draft,
                isFavorite = old?.isFavorite ?: false, dataJson = design.toJson(), exportPath = path,
                createdAt = old?.createdAt ?: now, updatedAt = now,
            ),
        )
        old?.exportPath?.let(::remove)
        // Upsert returns -1 when it updated an existing row.
        return old?.id ?: newId
    }

    private fun typeOf(design: Design) = when {
        design.video -> ProjectType.VIDEO
        design.animated -> ProjectType.GIF
        design.poster -> ProjectType.POSTER
        else -> ProjectType.STICKER
    }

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
        record(old, title, design, file.absolutePath, draft)
    }

    suspend fun rename(id: Long, title: String) = dao.rename(id, title)

    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    suspend fun delete(project: ProjectEntity) = withContext(Dispatchers.IO) {
        dao.delete(project.id)
        project.exportPath?.let(::remove)
        Unit
    }

    fun shareUri(path: String): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", File(path))

    /** Android 10+ only; no permission needed. */
    suspend fun saveToGallery(path: String): Unit = withContext(Dispatchers.IO) {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        val file = File(path)
        val video = file.extension == "mp4"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType(path))
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES}/Wish Buddy")
        }
        val resolver = context.contentResolver
        val collection = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val uri = resolver.insert(collection, values) ?: throw IOException("MediaStore refused the file")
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
