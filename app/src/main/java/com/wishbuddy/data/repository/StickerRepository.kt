package com.wishbuddy.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.wishbuddy.data.local.StickerDao
import com.wishbuddy.data.local.StickerEntity
import com.wishbuddy.data.local.StickerFormat
import com.wishbuddy.data.local.StickerLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** No UI types here, so the keyboard can reuse it. */
@Singleton
class StickerRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: StickerDao,
) {
    val stickers: Flow<List<Sticker>> = flow {
        val popular = importCatalog()
        emitAll(
            dao.observeAll().map { rows ->
                rows.map {
                    Sticker(
                        it.id, it.name, it.category, it.language, it.assetPath, it.format, it.tags,
                        it.isFavorite, it.id in popular, it.createdAt, it.lastUsedAt,
                    )
                }
            },
        )
    }.flowOn(Dispatchers.IO)

    /** Returns the ids marked popular. */
    private suspend fun importCatalog(): Set<String> {
        val json = JSONArray(context.assets.open("stickers/catalog.json").bufferedReader().use { it.readText() })
        val popular = mutableSetOf<String>()
        // shortcut: only new ids are inserted; update changed metadata too once a released catalog changes.
        dao.insertNew(
            List(json.length()) { index ->
                val item = json.getJSONObject(index)
                val id = item.getString("id")
                if (item.getBoolean("trending")) popular += id
                StickerEntity(
                    id = id,
                    name = item.getString("name"),
                    category = item.getString("category"),
                    language = StickerLanguage.valueOf(item.getString("language")),
                    assetPath = "stickers/${item.getString("file")}",
                    format = StickerFormat.valueOf(item.getString("format")),
                    tags = item.getString("tags"),
                    createdAt = index.toLong(),
                )
            },
        )
        return popular
    }

    suspend fun setFavorite(id: String, favorite: Boolean) = dao.setFavorite(id, favorite)

    suspend fun markUsed(id: String) = dao.markUsed(id, System.currentTimeMillis())

    /** A content URI other apps can read, for sharing and the clipboard. */
    suspend fun shareUri(sticker: Sticker, asPng: Boolean = false): Uri = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        val name = sticker.assetPath.substringAfterLast('/')
        val file = File(folder, if (asPng) "${name.substringBeforeLast('.')}.png" else name)
        context.assets.open(sticker.assetPath).use { input ->
            file.outputStream().use { output ->
                if (asPng) {
                    val bitmap = BitmapFactory.decodeStream(input) ?: throw IOException("Cannot read ${sticker.assetPath}")
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                } else {
                    input.copyTo(output)
                }
            }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    /** Android 10+ only: adds the sticker to Pictures/Wish Buddy without any permission. */
    suspend fun saveToGallery(sticker: Sticker): Unit = withContext(Dispatchers.IO) {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, sticker.assetPath.substringAfterLast('/'))
            put(MediaStore.Images.Media.MIME_TYPE, sticker.mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Wish Buddy")
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("MediaStore refused the image")
        try {
            write(sticker, uri)
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    /** Writes into a location the user picked (Android 9 and older). */
    suspend fun write(sticker: Sticker, target: Uri): Unit = withContext(Dispatchers.IO) {
        val output = context.contentResolver.openOutputStream(target) ?: throw IOException("Cannot open $target")
        output.use { out -> context.assets.open(sticker.assetPath).use { it.copyTo(out) } }
    }

    fun cacheBytes(): Long = context.cacheDir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    suspend fun clearCache(): Unit = withContext(Dispatchers.IO) {
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }
}
