package com.example.datos

import android.net.Uri

object ConstantesMigten {
    const val URL_PRINCIPAL = "https://www.migten.com"
    const val URL_NOTIFICACIONES = "https://www.migten.com/usuario/notificaciones-sin-leer"
    const val NOMBRE_COOKIE_SESION = "migten.sesion"

    val HOSTS_PERMITIDOS = setOf("migten.com", "www.migten.com")

    const val CANAL_NOTIFICACIONES_ID = "migten_notificaciones"
    const val NOTIFICACION_ID = 1001
    const val NOMBRE_TRABAJO_PERIODICO = "trabajo_notificaciones_migten"
    const val EXTRA_URL_DESTINO = "extra_url_destino"

    const val INTERVALO_SONDEO_ACTIVO_MS = 60_000L
    const val INTERVALO_TRABAJO_MINUTOS = 15L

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
