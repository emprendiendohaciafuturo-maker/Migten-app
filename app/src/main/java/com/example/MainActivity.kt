package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.datos.ConstantesMigten
import com.example.ui.theme.TemaMigten
import com.example.vista.ControladorPrincipal
import com.example.vista.PantallaMigten

class MainActivity : ComponentActivity() {
    private val controlador: ControladorPrincipal by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            extraerUrlIntent(intent)?.let { url ->
                controlador.establecerUrlInicial(url)
            }
        }

        lifecycle.addObserver(
            LifecycleEventObserver { _, evento ->
                when (evento) {
                    Lifecycle.Event.ON_START -> controlador.iniciarSondeoActivo()
                    Lifecycle.Event.ON_PAUSE -> controlador.sincronizarSesionEnPausa()
                    Lifecycle.Event.ON_STOP -> {
                        controlador.detenerSondeoActivo()
                        controlador.alPasarASegundoPlano()
                    }
                    else -> Unit
                }
            }
        )

        setContent {
            TemaMigten {
                PantallaMigten(controlador = controlador)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extraerUrlIntent(intent)?.let { url ->
            controlador.navegarAUrl(url)
        }
    }

    private fun extraerUrlIntent(intent: Intent?): String? {
        if (intent == null) return null
        val urlExtra = intent.getStringExtra(ConstantesMigten.EXTRA_URL_DESTINO)
        if (ConstantesMigten.esUrlMigten(urlExtra)) return urlExtra

        if (intent.action == Intent.ACTION_VIEW) {
            val urlData = intent.data?.toString()
            if (ConstantesMigten.esUrlMigten(urlData)) return urlData
        }
        return null
    }
}
