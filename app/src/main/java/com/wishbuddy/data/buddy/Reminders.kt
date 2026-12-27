package com.wishbuddy.data.buddy

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.wishbuddy.MainActivity
import com.wishbuddy.R
import com.wishbuddy.data.repository.AppLanguage
import com.wishbuddy.data.repository.SettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.util.concurrent.TimeUnit

const val EXTRA_BUDDY = "com.wishbuddy.extra.BUDDY"
private const val CHANNEL = "occasions"
private const val EARLIEST_HOUR = 8

/** Built-in wish types are translated here; custom ones keep the name the user typed. */
fun Context.wishTypeName(key: String?, custom: String?): String = when (key) {
    "birthday" -> getString(R.string.type_birthday)
    "wedding_anniversary" -> getString(R.string.type_wedding_anniversary)
    "relationship_anniversary" -> getString(R.string.type_relationship_anniversary)
    "marriage" -> getString(R.string.type_marriage)
    "friendship_day" -> getString(R.string.type_friendship_day)
    "graduation" -> getString(R.string.type_graduation)
    "work_anniversary" -> getString(R.string.type_work_anniversary)
    else -> custom.orEmpty()
}

/** Every few hours is enough for a date, and survives reboots without a receiver. */
fun scheduleReminders(context: Context) {
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        CHANNEL,
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<ReminderWorker>(3, TimeUnit.HOURS).build(),
    )
}

fun checkRemindersNow(context: Context) {
    WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<ReminderWorker>().build())
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun buddies(): BuddyRepository
    }

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (LocalTime.now().hour < EARLIEST_HOUR) return Result.success()
        val allowed = Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return Result.success()

        val repository = EntryPointAccessors.fromApplication(context, Dependencies::class.java).buddies()
        val due = repository.buddies.first().filter { it.entity.reminderEnabled && shouldRemind(it.days, it.entity.reminderDaysBefore) }
        if (due.isEmpty()) return Result.success()

        // The worker has no activity, so the in-app language has to be applied by hand.
        val language = SettingsRepository(context).settings.first().language
        val text = if (language == AppLanguage.SYSTEM) context else context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language.tag)) },
        )
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, text.getString(R.string.channel_occasions), NotificationManager.IMPORTANCE_DEFAULT))
        val sent = context.getSharedPreferences(CHANNEL, Context.MODE_PRIVATE)
        val today = LocalDate.now().toString()
        for (buddy in due) {
            val key = buddy.entity.id.toString()
            if (sent.getString(key, null) == today) continue
            val occasion = text.wishTypeName(buddy.type.builtInKey, buddy.type.name)
            val message = if (buddy.days == 0L) text.getString(R.string.remind_today, buddy.entity.name, occasion)
            else text.getString(R.string.remind_soon, buddy.entity.name, occasion, buddy.days!!.toInt())
            val open = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_BUDDY, buddy.entity.id)
            val tap = PendingIntent.getActivity(context, buddy.entity.id.toInt(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            manager.notify(
                buddy.entity.id.toInt(),
                NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_bell).setContentTitle(text.getString(R.string.app_name))
                    .setContentText(message).setStyle(NotificationCompat.BigTextStyle().bigText(message))
                    .setContentIntent(tap).setAutoCancel(true).build(),
            )
            sent.edit().putString(key, today).apply()
        }
        return Result.success()
    }
}
