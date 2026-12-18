package com.example.datos

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.webkit.CookieManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface ResultadoNotificaciones {
    data class Exito(
        val estado: String,
        val textoCantidad: String,
        val esCero: Boolean
    ) : ResultadoNotificaciones

    data object SinSesion : ResultadoNotificaciones
    data object Error : ResultadoNotificaciones
}

object RepositorioNotificaciones {
    private val clienteHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    fun leerCookiesDeWebView(): String? {
        val gestor = runCatching { CookieManager.getInstance() }.getOrNull() ?: return null
        val candidatos = listOf(
            gestor.getCookie(ConstantesMigten.URL_PRINCIPAL),
            gestor.getCookie(ConstantesMigten.URL_SIN_WWW),
            gestor.getCookie(ConstantesMigten.URL_NOTIFICACIONES)
        ).filterNotNull()

        for (cadena in candidatos) {
            if (contieneCookieSesion(cadena)) {
                return cadena
            }
        }
        return null
    }

    fun contieneCookieSesion(cadenaCookies: String?): Boolean {
        if (cadenaCookies.isNullOrBlank()) return false
        return cadenaCookies.split(";")
            .map { it.trim() }
            .any { par ->
                par.startsWith("${ConstantesMigten.NOMBRE_COOKIE_SESION}=") &&
                    par.substringAfter("=").isNotBlank()
            }
    }

    suspend fun sincronizarSesionDesdeWebView(contexto: Context) {
        val cookiesWebView = leerCookiesDeWebView()
        if (cookiesWebView != null) {
            AlmacenPreferencias.guardarCookiesRespaldo(contexto, cookiesWebView)
        }
    }

    suspend fun obtenerCookiesConSesion(contexto: Context): String? {
        val cookiesWebView = leerCookiesDeWebView()
        if (cookiesWebView != null) {
            AlmacenPreferencias.guardarCookiesRespaldo(contexto, cookiesWebView)
            return cookiesWebView
        }
        val respaldo = AlmacenPreferencias.obtenerCookiesRespaldo(contexto)
        return if (contieneCookieSesion(respaldo)) respaldo else null
    }

    suspend fun consultarSinLeer(contexto: Context): ResultadoNotificaciones =
        withContext(Dispatchers.IO) {
            val cookies = obtenerCookiesConSesion(contexto)
                ?: return@withContext ResultadoNotificaciones.SinSesion

            val peticion = Request.Builder()
                .url(ConstantesMigten.URL_NOTIFICACIONES)
                .header("Cookie", cookies)
                .header("Accept", "application/json, text/plain, */*")
                .header("User-Agent", ConstantesMigten.USER_AGENT_ESTANDAR)
                .header("Referer", ConstantesMigten.URL_PRINCIPAL)
                .header("X-Requested-With", "XMLHttpRequest")
                .get()
                .build()

            runCatching {
                clienteHttp.newCall(peticion).execute().use { respuesta ->
                    if (respuesta.code in 300..399) {
                        return@withContext ResultadoNotificaciones.SinSesion
                    }
                    if (!respuesta.isSuccessful) {
                        return@withContext ResultadoNotificaciones.Error
                    }
                    val cuerpo = respuesta.body?.string()?.trim().orEmpty()
                    if (cuerpo.isEmpty() || !cuerpo.startsWith("{")) {
                        return@withContext ResultadoNotificaciones.Error
                    }
                    val json = JSONObject(cuerpo)
                    val estado = json.optString("estado", "error").trim()
                    val valorBruto = json.opt("notificaciones")
                    val textoNormalizado = normalizarCantidad(valorBruto)
                    val esCero = textoNormalizado == "0"
                    ResultadoNotificaciones.Exito(
                        estado = estado,
                        textoCantidad = textoNormalizado,
                        esCero = esCero
                    )
                }
            }.getOrElse {
                ResultadoNotificaciones.Error
            }
        }

    internal fun normalizarCantidad(valorBruto: Any?): String {
        return when (valorBruto) {
            null, JSONObject.NULL -> "0"
            is Number -> valorBruto.toInt().coerceAtLeast(0).toString()
            is String -> {
                val limpio = valorBruto.trim()
                if (limpio.isEmpty()) {
                    "0"
                } else {
                    val entero = limpio.toIntOrNull()
                    if (entero != null) entero.coerceAtLeast(0).toString() else limpio
                }
            }
            else -> "0"
        }
    }
}

object GestorNotificacionesSistema {

    fun crearCanal(contexto: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nombre = contexto.getString(R.string.canal_notificaciones_nombre)
            val descripcion = contexto.getString(R.string.canal_notificaciones_descripcion)
            val canal = NotificationChannel(
                ConstantesMigten.CANAL_NOTIFICACIONES_ID,
                nombre,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = descripcion
            }
            val gestor = contexto.getSystemService(NotificationManager::class.java)
            gestor?.createNotificationChannel(canal)
        }
    }

    fun tienePermisoNotificaciones(contexto: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            contexto,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun procesarYNotificar(contexto: Context, resultado: ResultadoNotificaciones) {
        if (resultado !is ResultadoNotificaciones.Exito) return
        if (!resultado.estado.equals("bien", ignoreCase = true)) return

        val ultimoConteo = AlmacenPreferencias.obtenerUltimoConteo(contexto)

        if (resultado.esCero) {
            if (ultimoConteo != "0") {
                AlmacenPreferencias.guardarUltimoConteo(contexto, "0")
            }
            NotificationManagerCompat.from(contexto).cancel(ConstantesMigten.NOTIFICACION_ID)
            return
        }

        if (resultado.textoCantidad == ultimoConteo) return

        // Verificar permiso antes de guardar el conteo para no perder la primera alerta
        if (!tienePermisoNotificaciones(contexto)) return

        val mostrada = mostrarNotificacion(contexto, resultado.textoCantidad)
        if (mostrada) {
            AlmacenPreferencias.guardarUltimoConteo(contexto, resultado.textoCantidad)
        }
    }

    private fun mostrarNotificacion(contexto: Context, textoCantidad: String): Boolean {
        if (!tienePermisoNotificaciones(contexto)) return false

        crearCanal(contexto)

        val intento = Intent(contexto, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ConstantesMigten.EXTRA_URL_DESTINO, ConstantesMigten.URL_PRINCIPAL)
        }
        val pendiente = PendingIntent.getActivity(
            contexto,
            ConstantesMigten.NOTIFICACION_ID,
            intento,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val texto = if (textoCantidad == "1") {
            contexto.getString(R.string.notificacion_texto_singular)
        } else {
            contexto.getString(R.string.notificacion_texto_plural, textoCantidad)
        }

        val notificacion = NotificationCompat.Builder(contexto, ConstantesMigten.CANAL_NOTIFICACIONES_ID)
            .setSmallIcon(R.drawable.ic_notificacion_migten)
            .setContentTitle(contexto.getString(R.string.notificacion_titulo))
            .setContentText(texto)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendiente)
            .build()

        return runCatching {
            NotificationManagerCompat.from(contexto)
                .notify(ConstantesMigten.NOTIFICACION_ID, notificacion)
            true
        }.getOrDefault(false)
    }
}
