package com.wishbuddy.data.buddy

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The next time an occasion falls on or after [today]; null when a one-time date has passed. */
fun nextOccurrence(date: LocalDate, recurring: Boolean, today: LocalDate): LocalDate? {
    if (!recurring || !date.isBefore(today)) return date.takeUnless { it.isBefore(today) }
    // Counting from the original date keeps 29 February on the 29th in leap years.
    val years = (today.year - date.year).toLong()
    val thisYear = date.plusYears(years)
    return if (thisYear.isBefore(today)) date.plusYears(years + 1) else thisYear
}

fun daysUntil(date: LocalDate, recurring: Boolean, today: LocalDate): Long? =
    nextOccurrence(date, recurring, today)?.let { ChronoUnit.DAYS.between(today, it) }

/** Remind on the chosen day ahead and again on the day itself. */
fun shouldRemind(days: Long?, daysBefore: Int) = days == 0L || days == daysBefore.toLong()
