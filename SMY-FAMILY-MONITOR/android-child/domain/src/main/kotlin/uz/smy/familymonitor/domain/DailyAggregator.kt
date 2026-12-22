package uz.smy.familymonitor.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object DailyAggregator {
    /**
     * Sessiyalarni mahalliy kunlarga bo'lib jamlaydi; yarim tundan o'tgan sessiya ikki kunga taqsimlanadi.
     *
     * @param knownSince Android qaytargan eng birinchi hodisa vaqti. Undan oldin boshlangan kun to'liq emas.
     */
    fun aggregate(sessions: List<UsageSession>, zone: ZoneId, knownSince: Long): List<DailyStat> {
        val result = linkedMapOf<Pair<LocalDate, String>, DailyStat>()
        for (session in sessions) {
            var start = session.startedAt
            while (start < session.endedAt) {
                val date = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
                val end = minOf(session.endedAt, startOfDay(date.plusDays(1), zone))
                val old = result[date to session.packageName]
                result[date to session.packageName] = DailyStat(
                    date = date,
                    packageName = session.packageName,
                    totalMs = (old?.totalMs ?: 0) + (end - start),
                    firstUsedAt = minOf(old?.firstUsedAt ?: start, start),
                    lastUsedAt = maxOf(old?.lastUsedAt ?: end, end),
                    isComplete = startOfDay(date, zone) >= knownSince,
                )
                start = end
            }
        }
        return result.values.toList()
    }

    fun startOfDay(date: LocalDate, zone: ZoneId): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()
}
