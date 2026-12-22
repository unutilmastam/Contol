package uz.smy.familymonitor.core

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID

object DeviceIdentity {
    /**
     * ANDROID_ID dan olingan, orqaga qaytarib bo'lmaydigan identifikator. Ilova qayta o'rnatilganda o'zgarmaydi,
     * shu sabab qayta ulangan telefonning tarixi davom etadi. Bu parol emas: kirish huquqini faqat token beradi.
     */
    @SuppressLint("HardwareIds")
    fun uuid(context: Context): String {
        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?: return UUID.randomUUID().toString()
        val hash = ByteBuffer.wrap(MessageDigest.getInstance("SHA-256").digest("smy:$androidId".toByteArray()))
        // Standart UUID (v4) ko'rinishiga keltirish uchun versiya va variant bitlari qo'yiladi
        val high = (hash.long and 0xF000L.inv()) or 0x4000L
        val low = (hash.long and 0x3FFFFFFFFFFFFFFFL) or Long.MIN_VALUE
        return UUID(high, low).toString()
    }
}
