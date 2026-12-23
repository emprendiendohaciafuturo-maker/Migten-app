package com.example.trabajo

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.datos.ConstantesMigten
import com.example.datos.GestorNotificacionesSistema
import com.example.datos.RepositorioNotificaciones
import com.example.datos.ResultadoNotificaciones
import java.util.concurrent.TimeUnit

class TrabajadorNotificaciones(
    contexto: Context,
    parametros: WorkerParameters
) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val resultado = RepositorioNotificaciones.consultarSinLeer(applicationContext)
        return when (resultado) {
            is ResultadoNotificaciones.Exito -> {
                GestorNotificacionesSistema.procesarYNotificar(applicationContext, resultado)
                Result.success()
            }
            ResultadoNotificaciones.Error -> {
                if (runAttemptCount < 3) Result.retry() else Result.success()
            }
            ResultadoNotificaciones.SinSesion -> Result.success()
        }
    }

    companion object {
        private val restriccionesRed: Constraints
            get() = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

        fun programarRevisionPeriodica(contexto: Context) {
            val peticion = PeriodicWorkRequestBuilder<TrabajadorNotificaciones>(
                ConstantesMigten.INTERVALO_TRABAJO_MINUTOS,
                TimeUnit.MINUTES
            )
                .setConstraints(restriccionesRed)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(contexto).enqueueUniquePeriodicWork(
                ConstantesMigten.NOMBRE_TRABAJO_PERIODICO,
                ExistingPeriodicWorkPolicy.KEEP,
                peticion
            )
        }

        fun programarRevisionAlSalir(contexto: Context) {
            val peticion = OneTimeWorkRequestBuilder<TrabajadorNotificaciones>()
                .setInitialDelay(ConstantesMigten.RETRASO_VERIFICACION_SALIDA_MIN, TimeUnit.MINUTES)
                .setConstraints(restriccionesRed)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(contexto).enqueueUniqueWork(
                ConstantesMigten.NOMBRE_TRABAJO_INMEDIATO,
                ExistingWorkPolicy.REPLACE,
                peticion
            )
        }
    }
}
