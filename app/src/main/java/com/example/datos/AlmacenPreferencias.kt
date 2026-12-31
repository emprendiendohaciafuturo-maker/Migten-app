package com.example.datos

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.almacenDatos by preferencesDataStore(name = "preferencias_migten")

object AlmacenPreferencias {
    private val CLAVE_ULTIMO_CONTEO_TEXTO = stringPreferencesKey("ultimo_conteo_notificaciones_texto")
    private val CLAVE_COOKIES_RESPALDO = stringPreferencesKey("cookies_sesion_migten_respaldo")
    private val CLAVE_USER_AGENT = stringPreferencesKey("user_agent_webview")
    private val CLAVE_AVISO_BATERIA_MOSTRADO = booleanPreferencesKey("aviso_bateria_mostrado")

    suspend fun obtenerUltimoConteo(contexto: Context): String {
        return contexto.almacenDatos.data
            .map { prefs -> prefs[CLAVE_ULTIMO_CONTEO_TEXTO] ?: "0" }
            .first()
    }

    suspend fun guardarUltimoConteo(contexto: Context, valor: String) {
        val limpio = valor.trim().ifEmpty { "0" }
        contexto.almacenDatos.edit { prefs ->
            prefs[CLAVE_ULTIMO_CONTEO_TEXTO] = limpio
        }
    }

    suspend fun obtenerCookiesRespaldo(contexto: Context): String? {
        return contexto.almacenDatos.data
            .map { prefs -> prefs[CLAVE_COOKIES_RESPALDO]?.takeIf { it.isNotBlank() } }
            .first()
    }

    suspend fun guardarCookiesRespaldo(contexto: Context, cookies: String?) {
        contexto.almacenDatos.edit { prefs ->
            if (cookies.isNullOrBlank()) {
                prefs.remove(CLAVE_COOKIES_RESPALDO)
            } else {
                prefs[CLAVE_COOKIES_RESPALDO] = cookies
            }
        }
    }

    suspend fun obtenerUserAgent(contexto: Context): String? {
        return contexto.almacenDatos.data
            .map { prefs -> prefs[CLAVE_USER_AGENT]?.takeIf { it.isNotBlank() } }
            .first()
    }

    suspend fun guardarUserAgent(contexto: Context, userAgent: String?) {
        if (userAgent.isNullOrBlank()) return
        contexto.almacenDatos.edit { prefs ->
            prefs[CLAVE_USER_AGENT] = userAgent.trim()
        }
    }

    suspend fun yaSeMostroAvisoBateria(contexto: Context): Boolean {
        return contexto.almacenDatos.data
            .map { prefs -> prefs[CLAVE_AVISO_BATERIA_MOSTRADO] ?: false }
            .first()
    }

    suspend fun marcarAvisoBateriaMostrado(contexto: Context) {
        contexto.almacenDatos.edit { prefs ->
            prefs[CLAVE_AVISO_BATERIA_MOSTRADO] = true
        }
    }
}
