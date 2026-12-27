package com.wishbuddy

import com.wishbuddy.data.buddy.daysUntil
import com.wishbuddy.data.buddy.nextOccurrence
import com.wishbuddy.data.buddy.shouldRemind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OccasionTest {
    private val today = LocalDate.parse("2027-03-10")

    @Test
    fun yearlyDateRollsToNextYearOncePassed() {
        assertEquals(0L, daysUntil(LocalDate.parse("1990-03-10"), true, today))
        assertEquals(LocalDate.parse("2028-03-09"), nextOccurrence(LocalDate.parse("1990-03-09"), true, today))
        assertEquals(LocalDate.parse("2028-02-29"), nextOccurrence(LocalDate.parse("2000-02-29"), true, today))
        assertEquals(LocalDate.parse("2027-02-28"), nextOccurrence(LocalDate.parse("2000-02-29"), true, LocalDate.parse("2027-01-01")))
    }

    @Test
    fun oneTimeDateEndsAfterItPasses() {
        assertNull(daysUntil(LocalDate.parse("2027-03-09"), false, today))
        assertEquals(3L, daysUntil(LocalDate.parse("2027-03-13"), false, today))
    }

    @Test
    fun remindsOnChosenDayAndOnTheDay() {
        assertTrue(shouldRemind(3, 3))
        assertTrue(shouldRemind(0, 3))
        assertTrue(!shouldRemind(2, 3) && !shouldRemind(null, 0))
    }
}
