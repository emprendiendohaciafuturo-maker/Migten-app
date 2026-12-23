package com.example.datos

import android.net.Uri

object ConstantesMigten {
    const val URL_PRINCIPAL = "https://www.migten.com"
    const val URL_SIN_WWW = "https://migten.com"
    const val URL_NOTIFICACIONES = "https://www.migten.com/notificaciones/contar"
    const val URL_ACTUALIZACION = "https://www.migten.com/aplicacion/actualizacion"
    const val NOMBRE_COOKIE_SESION = "migten.sesion"

    val HOSTS_PERMITIDOS = setOf("migten.com", "www.migten.com")

    const val CANAL_NOTIFICACIONES_ID = "migten_notificaciones_v2"
    const val NOTIFICACION_ID = 1001
    const val NOMBRE_TRABAJO_PERIODICO = "trabajo_notificaciones_migten_v2"
    const val NOMBRE_TRABAJO_INMEDIATO = "trabajo_notificaciones_migten_salida"
    const val EXTRA_URL_DESTINO = "extra_url_destino"

    const val INTERVALO_SONDEO_ACTIVO_MS = 60_000L
    const val INTERVALO_TRABAJO_MINUTOS = 15L
    const val RETRASO_VERIFICACION_SALIDA_MIN = 1L

    const val USER_AGENT_ESTANDAR =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    fun esUrlMigten(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val esquema = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return (esquema == "https" || esquema == "http") && host in HOSTS_PERMITIDOS
    }

    fun normalizarUrlMigten(url: String?): String {
        if (!esUrlMigten(url)) return URL_PRINCIPAL
        val uri = Uri.parse(url)
        return if (uri.scheme.equals("http", ignoreCase = true)) {
            uri.buildUpon().scheme("https").build().toString()
        } else {
            uri.toString()
        }
    }
}
