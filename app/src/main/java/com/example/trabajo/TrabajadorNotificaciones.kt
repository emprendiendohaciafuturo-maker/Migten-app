package com.example.trabajo

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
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
        if (resultado is ResultadoNotificaciones.Exito) {
            GestorNotificacionesSistema.procesarYNotificar(applicationContext, resultado)
        }
        return Result.success()
    }

    companion object {
        fun programarRevisionPeriodica(contexto: Context) {
            val restricciones = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val peticion = PeriodicWorkRequestBuilder<TrabajadorNotificaciones>(
                ConstantesMigten.INTERVALO_TRABAJO_MINUTOS,
                TimeUnit.MINUTES
            )
                .setConstraints(restricciones)
                .build()

            WorkManager.getInstance(contexto).enqueueUniquePeriodicWork(
                ConstantesMigten.NOMBRE_TRABAJO_PERIODICO,
                ExistingPeriodicWorkPolicy.UPDATE,
                peticion
            )
        }
    }
}
