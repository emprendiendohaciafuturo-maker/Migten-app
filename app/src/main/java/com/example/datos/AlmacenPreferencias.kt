package com.example.datos

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

import com.example.R
import java.util.Locale

enum class PerfilCompresion(
    val etiquetaRes: Int,
    val maxDimImagen: Int,
    val calidadJpeg: Int,
    val bitrateAudioVideoBps: Int,
    val bitrateAudioBps: Int,
    val bitrateVideoMaxBps: Int
) {
    LIGERO(
        etiquetaRes = R.string.compresion_ligero,
        maxDimImagen = 1080,
        calidadJpeg = 72,
        bitrateAudioVideoBps = 260_000,
        bitrateAudioBps = 80_000,
        bitrateVideoMaxBps = 900_000
    ),
    EQUILIBRADO(
        etiquetaRes = R.string.compresion_equilibrado,
        maxDimImagen = 1440,
        calidadJpeg = 84,
        bitrateAudioVideoBps = 420_000,
        bitrateAudioBps = 96_000,
        bitrateVideoMaxBps = 1_600_000
    ),
    ALTA(
        etiquetaRes = R.string.compresion_alta,
        maxDimImagen = 2048,
        calidadJpeg = 92,
        bitrateAudioVideoBps = 750_000,
        bitrateAudioBps = 128_000,
        bitrateVideoMaxBps = 2_800_000
    );

    companion object {
        fun desdeNombre(nombre: String?): PerfilCompresion {
            return entries.firstOrNull { it.name == nombre } ?: EQUILIBRADO
        }
    }
}

private val Context.almacenDatos by preferencesDataStore(name = "preferencias_migten")

object AlmacenPreferencias {
    private val CLAVE_ULTIMO_CONTEO_TEXTO = stringPreferencesKey("ultimo_conteo_notificaciones_texto")
    private val CLAVE_COOKIES_RESPALDO = stringPreferencesKey("cookies_sesion_migten_respaldo")
    private val CLAVE_USER_AGENT = stringPreferencesKey("user_agent_webview")
    private val CLAVE_AVISO_BATERIA_MOSTRADO = booleanPreferencesKey("aviso_bateria_mostrado")
    private val CLAVE_ELIMINAR_EXIF = booleanPreferencesKey("eliminar_exif_al_subir")
    private val CLAVE_BLOQUEO_APP = booleanPreferencesKey("bloqueo_app_activo")
    private val CLAVE_PERFIL_COMPRESION = stringPreferencesKey("perfil_compresion")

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

    suspend fun obtenerEliminarExif(contexto: Context): Boolean {
        return contexto.almacenDatos.data
            .map { prefs -> prefs[CLAVE_ELIMINAR_EXIF] ?: true }
            .first()
    }

    suspend fun guardarEliminarExif(contexto: Context, activo: Boolean) {
        contexto.almacenDatos.edit { prefs ->
            prefs[CLAVE_ELIMINAR_EXIF] = activo
        }
    }

    suspend fun obtenerBloqueoActivo(contexto: Context): Boolean {
        return contexto.almacenDatos.data
            .map { prefs -> prefs[CLAVE_BLOQUEO_APP] ?: false }
            .first()
    }

    suspend fun guardarBloqueoActivo(contexto: Context, activo: Boolean) {
        contexto.almacenDatos.edit { prefs ->
            prefs[CLAVE_BLOQUEO_APP] = activo
        }
    }

    suspend fun obtenerPerfilCompresion(contexto: Context): PerfilCompresion {
        return contexto.almacenDatos.data
            .map { prefs -> PerfilCompresion.desdeNombre(prefs[CLAVE_PERFIL_COMPRESION]) }
            .first()
    }

    suspend fun guardarPerfilCompresion(contexto: Context, perfil: PerfilCompresion) {
        contexto.almacenDatos.edit { prefs ->
            prefs[CLAVE_PERFIL_COMPRESION] = perfil.name
        }
    }

    fun estimarPesoVideoBytes(
        duracionMs: Long,
        bitrateVideoBps: Int,
        bitrateAudioBps: Int
    ): Long {
        if (duracionMs <= 0L) return 0L
        val seg = duracionMs.toDouble() / 1000.0
        val bits = (bitrateVideoBps.coerceAtLeast(0).toDouble() + bitrateAudioBps.coerceAtLeast(0).toDouble()) * seg
        // Factor pequeño de sobrecarga del contenedor MP4
        return (bits / 8.0 * 1.03).toLong().coerceAtLeast(1L)
    }

    fun estimarPesoImagenBytes(
        anchoPx: Int,
        altoPx: Int,
        perfil: PerfilCompresion
    ): Long {
        if (anchoPx <= 0 || altoPx <= 0) return 0L
        val escala = minOf(1.0, perfil.maxDimImagen.toDouble() / maxOf(anchoPx, altoPx).toDouble())
        val pixeles = (anchoPx * escala) * (altoPx * escala)
        val bpp = when (perfil) {
            PerfilCompresion.LIGERO -> 0.52
            PerfilCompresion.EQUILIBRADO -> 0.85
            PerfilCompresion.ALTA -> 1.35
        }
        return (pixeles * bpp / 8.0).toLong().coerceAtLeast(4096L)
    }

    fun formatearPesoBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes.toDouble() / 1024.0
        if (kb < 1024.0) {
            return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        }
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
