package com.wishbuddy.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [StickerEntity::class, ProjectEntity::class, WishTypeEntity::class, BuddyEntity::class],
    version = 1,
)
abstract class WishBuddyDatabase : RoomDatabase() {
    abstract fun stickerDao(): StickerDao
    abstract fun projectDao(): ProjectDao
    abstract fun buddyDao(): BuddyDao

    object SeedWishTypes : Callback() {
        private val keys = listOf(
            "birthday", "wedding_anniversary", "relationship_anniversary", "marriage",
            "friendship_day", "graduation", "work_anniversary",
        )

        override fun onCreate(db: SupportSQLiteDatabase) {
            keys.forEach { db.execSQL("INSERT INTO wish_types (builtInKey) VALUES (?)", arrayOf<Any>(it)) }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): WishBuddyDatabase =
        androidx.room.Room.databaseBuilder(context, WishBuddyDatabase::class.java, "wishbuddy.db")
            .addCallback(WishBuddyDatabase.SeedWishTypes)
            .build()

    @Provides
    fun stickerDao(db: WishBuddyDatabase) = db.stickerDao()

    @Provides
    fun projectDao(db: WishBuddyDatabase) = db.projectDao()

    @Provides
    fun buddyDao(db: WishBuddyDatabase) = db.buddyDao()
}
