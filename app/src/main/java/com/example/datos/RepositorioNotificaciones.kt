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
    data class Exito(val estado: String, val cantidad: Int) : ResultadoNotificaciones
    data object SinSesion : ResultadoNotificaciones
    data object Error : ResultadoNotificaciones
}

object RepositorioNotificaciones {
    private val clienteHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun obtenerCookiesConSesion(): String? {
        val gestorCookies = runCatching { CookieManager.getInstance() }.getOrNull() ?: return null
        val cookies = gestorCookies.getCookie(ConstantesMigten.URL_PRINCIPAL) ?: return null
        val tieneSesion = cookies.split(";")
            .map { it.trim() }
            .any { par ->
                par.startsWith("${ConstantesMigten.NOMBRE_COOKIE_SESION}=") &&
                    par.substringAfter("=").isNotBlank()
            }
        return if (tieneSesion) cookies else null
    }

    suspend fun consultarSinLeer(): ResultadoNotificaciones = withContext(Dispatchers.IO) {
        val cookies = obtenerCookiesConSesion() ?: return@withContext ResultadoNotificaciones.SinSesion

        val peticion = Request.Builder()
            .url(ConstantesMigten.URL_NOTIFICACIONES)
            .header("Cookie", cookies)
            .header("Accept", "application/json")
            .get()
            .build()

        runCatching {
            clienteHttp.newCall(peticion).execute().use { respuesta ->
                if (!respuesta.isSuccessful) {
                    return@withContext ResultadoNotificaciones.Error
                }
                val cuerpo = respuesta.body?.string()?.trim().orEmpty()
                if (cuerpo.isEmpty()) {
                    return@withContext ResultadoNotificaciones.Error
                }
                val json = JSONObject(cuerpo)
                val estado = json.optString("estado", "error")
                val cantidad = json.optInt("notificaciones", 0).coerceAtLeast(0)
                ResultadoNotificaciones.Exito(estado = estado, cantidad = cantidad)
            }
        }.getOrElse {
            ResultadoNotificaciones.Error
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

    suspend fun procesarYNotificar(contexto: Context, resultado: ResultadoNotificaciones) {
        if (resultado !is ResultadoNotificaciones.Exito) return
        if (!resultado.estado.equals("bien", ignoreCase = true)) return

        val ultimoConteo = AlmacenPreferencias.obtenerUltimoConteo(contexto)
        val cantidad = resultado.cantidad

        if (cantidad == 0) {
            if (ultimoConteo != 0) {
                AlmacenPreferencias.guardarUltimoConteo(contexto, 0)
            }
            NotificationManagerCompat.from(contexto).cancel(ConstantesMigten.NOTIFICACION_ID)
            return
        }

        if (cantidad == ultimoConteo) return

        AlmacenPreferencias.guardarUltimoConteo(contexto, cantidad)
        mostrarNotificacion(contexto, cantidad)
    }

    private fun mostrarNotificacion(contexto: Context, cantidad: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permiso = ContextCompat.checkSelfPermission(
                contexto,
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (permiso != PackageManager.PERMISSION_GRANTED) return
        }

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

        val texto = if (cantidad == 1) {
            contexto.getString(R.string.notificacion_texto_singular)
        } else {
            contexto.getString(R.string.notificacion_texto_plural, cantidad)
        }

        val notificacion = NotificationCompat.Builder(contexto, ConstantesMigten.CANAL_NOTIFICACIONES_ID)
            .setSmallIcon(R.drawable.ic_notificacion_migten)
            .setContentTitle(contexto.getString(R.string.notificacion_titulo))
            .setContentText(texto)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendiente)
            .build()

        NotificationManagerCompat.from(contexto)
            .notify(ConstantesMigten.NOTIFICACION_ID, notificacion)
    }
}
