package com.wishbuddy.data.buddy

import android.content.Context
import com.wishbuddy.data.local.BuddyDao
import com.wishbuddy.data.local.BuddyEntity
import com.wishbuddy.data.local.WishTypeEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** A buddy with their wish type and how many days remain ([days] is null once a one-time date passed). */
data class Buddy(val entity: BuddyEntity, val type: WishTypeEntity, val days: Long?)

@Singleton
class BuddyRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: BuddyDao,
) {
    val wishTypes: Flow<List<WishTypeEntity>> = dao.observeWishTypes()

    // Days remaining must roll over at midnight while the app stays open.
    private val today: Flow<LocalDate> = flow {
        while (true) {
            emit(LocalDate.now())
            delay(60_000)
        }
    }

    /** Soonest first; past one-time occasions last. */
    val buddies: Flow<List<Buddy>> = combine(dao.observeAll(), wishTypes, today) { rows, types, date ->
        val byId = types.associateBy { it.id }
        rows.mapNotNull { row ->
            byId[row.wishTypeId]?.let { type ->
                Buddy(row, type, daysUntil(LocalDate.parse(row.date), row.isRecurring, date))
            }
        }.sortedBy { it.days ?: Long.MAX_VALUE }
    }

    suspend fun addWishType(name: String): Long = dao.insertWishType(WishTypeEntity(name = name))

    suspend fun save(buddy: BuddyEntity) {
        dao.upsert(buddy)
        if (buddy.reminderEnabled) checkRemindersNow(context)
    }

    suspend fun delete(buddy: BuddyEntity) {
        dao.delete(buddy.id)
        buddy.photoPath?.let { File(it).delete() }
    }
}
