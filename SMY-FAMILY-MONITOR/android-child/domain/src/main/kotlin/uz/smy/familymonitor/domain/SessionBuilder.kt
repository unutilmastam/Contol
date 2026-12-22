package uz.smy.familymonitor.domain

/**
 * Android hodisalaridan ilova oldingi planda turgan oraliqlarni tiklaydi.
 *
 * - Bitta ilova ichida oynadan oynaga o'tish bitta sessiya hisoblanadi.
 * - Ekran o'chsa yoki telefon o'chirilsa, ochiq sessiyalar yopiladi.
 * - Telefon kutilmaganda o'chib qolsa (SHUTDOWN yo'q), sessiya oxirgi ma'lum hodisada yopiladi.
 * - Boshlanishi noma'lum sessiya taxmin qilinmaydi, tashlab yuboriladi.
 */
object SessionBuilder {
    private const val MERGE_GAP_MS = 1_000L

    private class Foreground(val startedAt: Long) {
        val resumed = mutableSetOf<String>()

        /** PAUSED bo'lgan, lekin STOPPED hali kelmagan oynalar soni (sinf bo'yicha). */
        val awaitingStop = mutableMapOf<String, Int>()
    }

    fun build(events: List<UsageEvent>, now: Long): List<UsageSession> {
        val active = linkedMapOf<String, Foreground>()
        val sessions = mutableListOf<UsageSession>()
        var lastTimestamp = 0L

        fun close(packageName: String, at: Long) {
            val foreground = active.remove(packageName) ?: return
            if (at > foreground.startedAt) sessions += UsageSession(packageName, foreground.startedAt, at)
        }

        fun closeAll(at: Long) = active.keys.toList().forEach { close(it, at) }

        for (event in events) {
            val at = event.timestamp
            when (event.type) {
                UsageEventType.RESUMED ->
                    active.getOrPut(event.packageName) { Foreground(at) }.resumed += event.className

                UsageEventType.PAUSED -> active[event.packageName]?.let {
                    it.resumed -= event.className
                    it.awaitingStop.merge(event.className, 1, Int::plus)
                    if (it.resumed.isEmpty()) close(event.packageName, at)
                }

                UsageEventType.STOPPED -> active[event.packageName]?.let {
                    // Odatda STOPPED avvalroq PAUSED bo'lgan oynaga tegishli. PAUSED siz kelsa, oyna halokat bilan yopilgan.
                    val waiting = it.awaitingStop[event.className] ?: 0
                    if (waiting > 0) {
                        it.awaitingStop[event.className] = waiting - 1
                    } else {
                        it.resumed -= event.className
                        if (it.resumed.isEmpty()) close(event.packageName, at)
                    }
                }

                UsageEventType.SCREEN_OFF, UsageEventType.SHUTDOWN -> closeAll(at)
                UsageEventType.STARTUP -> closeAll(lastTimestamp)
            }
            lastTimestamp = at
        }
        closeAll(now)
        return merge(sessions)
    }

    private fun merge(sessions: List<UsageSession>): List<UsageSession> =
        sessions.groupBy { it.packageName }.values.flatMap { own ->
            own.sortedBy { it.startedAt }.fold(mutableListOf<UsageSession>()) { merged, next ->
                val last = merged.lastOrNull()
                if (last != null && next.startedAt - last.endedAt <= MERGE_GAP_MS) {
                    merged[merged.lastIndex] = last.copy(endedAt = maxOf(last.endedAt, next.endedAt))
                } else {
                    merged += next
                }
                merged
            }
        }.sortedBy { it.startedAt }
}
