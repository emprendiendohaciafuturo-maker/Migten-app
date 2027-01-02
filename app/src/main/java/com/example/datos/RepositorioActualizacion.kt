package com.example.datos

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class InfoActualizacion(
    val versionNueva: String,
    val fechaLanzamiento: String,
    val versionActual: String,
    val cambios: String = ""
)

object RepositorioActualizacion {
    private val clienteHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    suspend fun consultarActualizacionDisponible(
        versionInstalada: String = BuildConfig.VERSION_NAME
    ): InfoActualizacion? = withContext(Dispatchers.IO) {
        val peticion = Request.Builder()
            .url(ConstantesMigten.URL_ACTUALIZACION)
            .header("Accept", "application/json, text/plain, */*")
            .header("User-Agent", ConstantesMigten.USER_AGENT_ESTANDAR)
            .get()
            .build()

        runCatching {
            clienteHttp.newCall(peticion).execute().use { respuesta ->
                if (!respuesta.isSuccessful) return@withContext null
                val cuerpo = respuesta.body?.string()?.trim().orEmpty()
                if (!cuerpo.startsWith("{")) return@withContext null
                analizarRespuestaActualizacion(cuerpo, versionInstalada)
            }
        }.getOrNull()
    }

    internal fun analizarRespuestaActualizacion(
        cuerpoJson: String,
        versionInstalada: String
    ): InfoActualizacion? {
        val raiz = runCatching { JSONObject(cuerpoJson) }.getOrNull() ?: return null
        val estado = raiz.optString("estado", "").trim()
        if (!estado.equals("bien", ignoreCase = true)) return null

        val aplicacion = raiz.optJSONObject("aplicacion") ?: return null
        val hayActualizacion = aplicacion.optString("actualizacion", "no").trim()
        if (!hayActualizacion.equals("si", ignoreCase = true)) return null

        val versionNueva = aplicacion.optString("version", "").trim()
        if (versionNueva.isEmpty()) return null
        if (versionNueva.equals(versionInstalada.trim(), ignoreCase = true)) return null

        val fecha = aplicacion.optString("fecha", "").trim()
        val cambios = if (aplicacion.isNull("cambios")) {
            ""
        } else {
            aplicacion.optString("cambios", "").trim()
        }
        return InfoActualizacion(
            versionNueva = versionNueva,
            fechaLanzamiento = fecha,
            versionActual = versionInstalada.trim(),
            cambios = cambios
        )
    }
}
