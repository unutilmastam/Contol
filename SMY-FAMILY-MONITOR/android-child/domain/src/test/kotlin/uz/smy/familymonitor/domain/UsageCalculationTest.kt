package uz.smy.familymonitor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.smy.familymonitor.domain.UsageEventType.*
import java.time.LocalDate
import java.time.ZoneId

class UsageCalculationTest {
    private fun e(type: UsageEventType, at: Long, pkg: String = "", cls: String = "Main") = UsageEvent(type, at, pkg, cls)

    @Test fun simpleSession() = assertEquals(
        listOf(UsageSession("a", 1000, 5000)),
        SessionBuilder.build(listOf(e(RESUMED, 1000, "a"), e(PAUSED, 5000, "a"), e(STOPPED, 5200, "a")), 9000),
    )

    @Test fun activityTransitionInsideAppIsOneSession() = assertEquals(
        listOf(UsageSession("a", 1000, 9000)),
        SessionBuilder.build(
            listOf(e(RESUMED, 1000, "a", "A"), e(PAUSED, 4000, "a", "A"), e(RESUMED, 4080, "a", "B"), e(STOPPED, 4500, "a", "A"), e(PAUSED, 9000, "a", "B")), 20000,
        ),
    )

    @Test fun lateStopOfSameClassDoesNotCloseNewInstance() = assertEquals(
        listOf(UsageSession("a", 1000, 9000)),
        // Ikkinchi oyna birinchisi PAUSED bo'lishidan oldin ochilgan holat ham qamrab olinadi
        SessionBuilder.build(
            listOf(
                e(RESUMED, 1000, "a", "Root"), e(RESUMED, 1001, "a", "A"), e(PAUSED, 4000, "a", "A"), e(RESUMED, 4001, "a", "A"),
                e(STOPPED, 4500, "a", "A"), e(PAUSED, 5000, "a", "Root"), e(PAUSED, 9000, "a", "A"),
            ), 20000,
        ),
    )

    @Test fun crashWithoutPauseIsClosedByStop() = assertEquals(
        listOf(UsageSession("a", 1000, 3000)),
        SessionBuilder.build(listOf(e(RESUMED, 1000, "a"), e(STOPPED, 3000, "a"), e(RESUMED, 3500, "home")), 3500),
    )

    @Test fun screenOffClosesEverything() = assertEquals(
        listOf(UsageSession("a", 1000, 4000), UsageSession("b", 2000, 4000)),
        SessionBuilder.build(listOf(e(RESUMED, 1000, "a"), e(RESUMED, 2000, "b"), e(SCREEN_OFF, 4000), e(PAUSED, 4100, "a")), 90000),
    )

    @Test fun powerLossClosesAtLastKnownEvent() = assertEquals(
        listOf(UsageSession("a", 1000, 7000), UsageSession("b", 6000, 7000)),
        SessionBuilder.build(
            listOf(e(RESUMED, 1000, "a"), e(RESUMED, 6000, "b"), e(RESUMED, 7000, "b", "B2"), e(STARTUP, 900_000)), 1_000_000,
        ),
    )

    @Test fun openSessionEndsNowAndKeepsItsStart() {
        val events = listOf(e(RESUMED, 1000, "a"))
        assertEquals(listOf(UsageSession("a", 1000, 5000)), SessionBuilder.build(events, 5000))
        assertEquals(listOf(UsageSession("a", 1000, 8000)), SessionBuilder.build(events, 8000))
    }

    @Test fun unknownStartIsNotInvented() =
        assertTrue(SessionBuilder.build(listOf(e(PAUSED, 5000, "a"), e(STOPPED, 5100, "a")), 9000).isEmpty())

    @Test fun separateVisitsStaySeparate() = assertEquals(
        2, SessionBuilder.build(listOf(e(RESUMED, 0, "a"), e(PAUSED, 1000, "a"), e(RESUMED, 5000, "a"), e(PAUSED, 6000, "a")), 9000).size,
    )

    @Test fun sessionAcrossMidnightIsSplitByLocalDay() {
        val zone = ZoneId.of("Asia/Tashkent")
        val midnight = DailyAggregator.startOfDay(LocalDate.of(2026, 3, 10), zone)
        val stats = DailyAggregator.aggregate(listOf(UsageSession("a", midnight - 600_000, midnight + 60_000)), zone, midnight - 3_600_000)
        assertEquals(listOf(LocalDate.of(2026, 3, 9) to 600_000L, LocalDate.of(2026, 3, 10) to 60_000L), stats.map { it.date to it.totalMs })
        assertFalse("kun boshi noma'lum", stats[0].isComplete)
        assertTrue(stats[1].isComplete)
        assertEquals(midnight, stats[1].firstUsedAt)
    }

    @Test fun daylightSavingDayHas25Hours() {
        val zone = ZoneId.of("Europe/Berlin")
        val date = LocalDate.of(2026, 10, 25)
        val start = DailyAggregator.startOfDay(date, zone)
        val end = DailyAggregator.startOfDay(date.plusDays(1), zone)
        val stats = DailyAggregator.aggregate(listOf(UsageSession("a", start, end)), zone, 0)
        assertEquals(25 * 3_600_000L, stats.single().totalMs)
    }
}
