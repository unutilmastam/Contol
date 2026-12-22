package uz.smy.familymonitor.core

import java.net.URI

object ServerUrl {
    /**
     * Foydalanuvchi yozgan manzilni "https://host[:port][/yo'l]/" ko'rinishiga keltiradi.
     * HTTPS bo'lmagan yoki noto'g'ri manzil uchun null.
     */
    fun normalize(input: String, allowHttp: Boolean = false): String? {
        val text = input.trim()
        val withScheme = if ("://" in text) text else "https://$text"
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && !(allowHttp && scheme == "http")) return null
        val host = uri.host ?: return null
        if (uri.userInfo != null) return null
        val port = if (uri.port == -1) "" else ":${uri.port}"
        return "$scheme://${host.lowercase()}$port${uri.path.orEmpty().trimEnd('/')}/"
    }
}
