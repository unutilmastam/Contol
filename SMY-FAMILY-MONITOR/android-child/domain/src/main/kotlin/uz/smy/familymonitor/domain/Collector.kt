package uz.smy.familymonitor.domain

/** Bitta ma'lumot manbai. Har doim haqiqiy holatni qaytaradi. */
interface Collector {
    val module: Module

    /** Faqat ruxsat va moslikni tekshiradi, hech narsa o'qimaydi. */
    fun check(): ModuleReport

    /** Yangi ma'lumotni o'qib, mahalliy bazaga va navbatga yozadi. */
    suspend fun collect(): ModuleReport
}
