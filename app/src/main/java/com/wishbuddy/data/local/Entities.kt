package com.wishbuddy.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class StickerLanguage { BANGLA, ENGLISH, MIXED, NONE }

enum class StickerFormat { PNG, WEBP, GIF }

enum class ProjectType { STICKER, POSTER, GIF, VIDEO }

@Entity(tableName = "stickers", indices = [Index("category"), Index("language")])
data class StickerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val language: StickerLanguage,
    val assetPath: String,
    val format: StickerFormat,
    val tags: String,
    val isFavorite: Boolean = false,
    val createdAt: Long,
    val lastUsedAt: Long? = null,
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: ProjectType,
    val isDraft: Boolean,
    val isFavorite: Boolean = false,
    val dataJson: String,
    val exportPath: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Built-in types have a [builtInKey] the UI translates; custom ones have a [name]. */
@Entity(tableName = "wish_types")
data class WishTypeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String? = null,
    val builtInKey: String? = null,
)

@Entity(
    tableName = "buddies",
    foreignKeys = [
        ForeignKey(
            entity = WishTypeEntity::class,
            parentColumns = ["id"],
            childColumns = ["wishTypeId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("wishTypeId")],
)
data class BuddyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val photoPath: String? = null,
    val wishTypeId: Long,
    /** ISO yyyy-MM-dd, so the day never shifts with the time zone. */
    val date: String,
    val isRecurring: Boolean,
    val notes: String = "",
    val reminderEnabled: Boolean = false,
    val reminderDaysBefore: Int = 0,
)
