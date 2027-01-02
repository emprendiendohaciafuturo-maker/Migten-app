package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.datos.ConstantesMigten
import com.example.ui.theme.TemaMigten
import com.example.vista.ControladorPrincipal
import com.example.vista.PantallaMigten

class MainActivity : FragmentActivity() {
    private val controlador: ControladorPrincipal by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            procesarIntentEntrante(intent, esInicioFrio = true)
        }

        lifecycle.addObserver(
            LifecycleEventObserver { _, evento ->
                when (evento) {
                    Lifecycle.Event.ON_START -> controlador.bloquearSiCorresponde()
                    Lifecycle.Event.ON_PAUSE -> controlador.sincronizarSesionEnPausa()
                    Lifecycle.Event.ON_STOP -> controlador.alPasarASegundoPlano()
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
        procesarIntentEntrante(intent, esInicioFrio = false)
    }

    private fun procesarIntentEntrante(intent: Intent?, esInicioFrio: Boolean) {
        if (intent == null) return

        when (intent.action) {
            ACCION_CREAR_IMAGEN -> {
                controlador.abrirCreadorImagen()
                return
            }
            ACCION_GALERIA -> {
                controlador.abrirGaleria()
                return
            }
            ACCION_AJUSTES -> {
                controlador.abrirAjustes()
                return
            }
            Intent.ACTION_SEND -> {
                val uri = extraerStreamUri(intent)
                if (uri != null) {
                    controlador.procesarCompartidoExterno(listOf(uri), intent.type)
                }
                return
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = extraerMultipleStreamUris(intent)
                if (uris.isNotEmpty()) {
                    controlador.procesarCompartidoExterno(uris, intent.type)
                }
                return
            }
        }

        extraerUrlIntent(intent)?.let { url ->
            if (esInicioFrio) {
                controlador.establecerUrlInicial(url)
            } else {
                controlador.navegarAUrl(url)
            }
        }
    }

    private fun extraerStreamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }

    private fun extraerMultipleStreamUris(intent: Intent): List<Uri> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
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

    companion object {
        const val ACCION_CREAR_IMAGEN = "com.aistudio.migten.ACCION_CREAR_IMAGEN"
        const val ACCION_GALERIA = "com.aistudio.migten.ACCION_GALERIA"
        const val ACCION_AJUSTES = "com.aistudio.migten.ACCION_AJUSTES"
    }
}
