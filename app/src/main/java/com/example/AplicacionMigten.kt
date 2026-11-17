package com.example

import android.app.Application
import androidx.work.Configuration
import com.example.datos.GestorNotificacionesSistema
import com.example.trabajo.TrabajadorNotificaciones

class AplicacionMigten : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        GestorNotificacionesSistema.crearCanal(this)
        TrabajadorNotificaciones.programarRevisionPeriodica(this)
    }
}
