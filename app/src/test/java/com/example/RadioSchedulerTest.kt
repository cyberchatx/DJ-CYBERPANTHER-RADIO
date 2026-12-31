package com.example

import com.example.data.AdminAccessPolicy
import com.example.data.RadioCalendarDate
import com.example.data.RadioScheduler
import com.example.data.RadioTrack
import com.example.data.TrackCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioSchedulerTest {

    private val regular = RadioTrack(
        id = "reg",
        title = "SCHWIIZ IM BASS",
        artist = "DJ Cyberpanther",
        fileName = "schwiiz_im_bass.mp3",
        category = TrackCategory.REGULAR,
    )
    private val christmas = RadioTrack(
        id = "xmas",
        title = "REINDEER RAVE",
        artist = "DJ Cyberpanther",
        fileName = "reindeer_rave.mp3",
        category = TrackCategory.CHRISTMAS,
    )
    private val newYear = RadioTrack(
        id = "nye",
        title = "New Year mix",
        artist = "DJ Cyberpanther",
        fileName = "new_year_mix.mp3",
        category = TrackCategory.NEW_YEAR_EXCLUSIVE,
        maxDailyPlays = 4,
    )

    @Test
    fun regularTrackPlaysAllYear() {
        val july = RadioCalendarDate(2026, 7, 15)
        val nov = RadioCalendarDate(2026, 11, 30)
        val dec = RadioCalendarDate(2026, 12, 31)
        assertTrue(RadioScheduler.evaluate(regular, july, 0).isPlayableNow)
        assertTrue(RadioScheduler.evaluate(regular, nov, 0).isPlayableNow)
        assertTrue(RadioScheduler.evaluate(regular, dec, 0).isPlayableNow)
    }

    @Test
    fun christmasTrackOnlyPlaysInDecember() {
        assertFalse(RadioScheduler.evaluate(christmas, RadioCalendarDate(2026, 11, 30), 0).isPlayableNow)
        assertFalse(RadioScheduler.evaluate(christmas, RadioCalendarDate(2026, 1, 1), 0).isPlayableNow)
        assertTrue(RadioScheduler.evaluate(christmas, RadioCalendarDate(2026, 12, 1), 0).isPlayableNow)
        assertTrue(RadioScheduler.evaluate(christmas, RadioCalendarDate(2026, 12, 24), 0).isPlayableNow)
        assertTrue(RadioScheduler.evaluate(christmas, RadioCalendarDate(2026, 12, 31), 0).isPlayableNow)
    }

    @Test
    fun newYearMixOnlyPlaysOnDec31AndMaxFourTimes() {
        assertFalse(RadioScheduler.evaluate(newYear, RadioCalendarDate(2026, 12, 30), 0).isPlayableNow)
        assertFalse(RadioScheduler.evaluate(newYear, RadioCalendarDate(2026, 1, 1), 0).isPlayableNow)

        val dec31 = RadioCalendarDate(2026, 12, 31)
        assertTrue(RadioScheduler.evaluate(newYear, dec31, 0).isPlayableNow)
        assertTrue(RadioScheduler.evaluate(newYear, dec31, 3).isPlayableNow)
        assertFalse(RadioScheduler.evaluate(newYear, dec31, 4).isPlayableNow)
        assertFalse(RadioScheduler.evaluate(newYear, dec31, 5).isPlayableNow)
    }

    @Test
    fun eligibleListMatchesDateAndQuota() {
        val all = listOf(regular, christmas, newYear)
        assertEquals(listOf("reg"), RadioScheduler.eligibleTracks(all, RadioCalendarDate(2026, 8, 10), emptyMap()).map { it.id })
        assertEquals(listOf("reg", "xmas"), RadioScheduler.eligibleTracks(all, RadioCalendarDate(2026, 12, 15), emptyMap()).map { it.id })
        assertEquals(listOf("reg", "xmas", "nye"), RadioScheduler.eligibleTracks(all, RadioCalendarDate(2026, 12, 31), mapOf("nye" to 2)).map { it.id })
        assertEquals(listOf("reg", "xmas"), RadioScheduler.eligibleTracks(all, RadioCalendarDate(2026, 12, 31), mapOf("nye" to 4)).map { it.id })
    }

    @Test
    fun adminEmailPolicyStrictlyChecksExactVerifiedEmail() {
        assertTrue(AdminAccessPolicy.isAuthorizedAdminEmail("KBDJCYBERPANTHER@gmail.com", true))
        assertTrue(AdminAccessPolicy.isAuthorizedAdminEmail("kbdjcyberpanther@gmail.com", true))
        assertFalse(AdminAccessPolicy.isAuthorizedAdminEmail("KBDJCYBERPANTHER@gmail.com", false))
        assertFalse(AdminAccessPolicy.isAuthorizedAdminEmail("other@gmail.com", true))
        assertFalse(AdminAccessPolicy.isAuthorizedAdminEmail(null, true))
    }

    @Test
    fun liveBroadcastIsDeterministicAcrossDevicesAndRespectsOverride() {
        val t1 = regular.copy(durationMs = 100_000L)
        val t2 = christmas.copy(durationMs = 100_000L)
        val ny = newYear.copy(durationMs = 60_000L)
        val all = listOf(t1, t2, ny)

        val dec15 = com.example.data.RadioCalendarDate(2026, 12, 15)
        val now = 1_797_300_045_000L
        val deviceA = com.example.data.LiveBroadcastEngine.resolveNow(now, all, dec15, null)
        val deviceB = com.example.data.LiveBroadcastEngine.resolveNow(now, all, dec15, null)
        assertEquals(deviceA?.track?.id, deviceB?.track?.id)
        assertEquals(deviceA?.offsetMs, deviceB?.offsetMs)

        // Admin override jumps all listeners to exact elapsed ms
        val override = com.example.data.LiveBroadcastState(
            trackId = t2.id,
            startedAtMs = now - 12_500L,
            durationMs = 100_000L,
            sequence = 1L,
            dateKey = dec15.toDateKey(),
            mode = com.example.data.BroadcastMode.ADMIN_OVERRIDE,
        )
        val overridden = com.example.data.LiveBroadcastEngine.resolveNow(now, all, dec15, override)
        assertEquals(t2.id, overridden?.track?.id)
        assertEquals(12_500, overridden?.offsetMs)
        assertTrue(overridden?.isAdminOverride == true)
    }

    @Test
    fun liveBroadcastSchedulesNewYearMixOnlyInsideFourDec31Slots() {
        val all = listOf(regular.copy(durationMs = 100_000L), newYear.copy(durationMs = 120_000L))
        val dec31 = com.example.data.RadioCalendarDate(2026, 12, 31)
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(2026, java.util.Calendar.DECEMBER, 31, 9, 0, 30)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val insideSlot = com.example.data.LiveBroadcastEngine.resolveNow(cal.timeInMillis, all, dec31, null)
        assertEquals(newYear.id, insideSlot?.track?.id)
        assertTrue(insideSlot?.isNewYearSlot == true)
        assertEquals(1, insideSlot?.newYearSlotIndex)
        assertEquals(30_000, insideSlot?.offsetMs)
    }
}
