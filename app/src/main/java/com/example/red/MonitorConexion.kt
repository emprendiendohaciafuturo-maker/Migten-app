package com.example.red

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MonitorConexion(contexto: Context) {
    private val gestorConectividad =
        contexto.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _hayConexion = MutableStateFlow(verificarConexionActual())
    val hayConexion: StateFlow<Boolean> = _hayConexion.asStateFlow()

    private val escuchaRed = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _hayConexion.value = true
        }

        override fun onLost(network: Network) {
            _hayConexion.value = verificarConexionActual()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            val tieneInternet = networkCapabilities.hasCapability(
                NetworkCapabilities.NET_CAPABILITY_INTERNET
            )
            _hayConexion.value = tieneInternet || verificarConexionActual()
        }
    }

    init {
        runCatching {
            gestorConectividad.registerDefaultNetworkCallback(escuchaRed)
        }
    }

    fun verificarConexionActual(): Boolean {
        val redActiva = gestorConectividad.activeNetwork ?: return false
        val capacidades = gestorConectividad.getNetworkCapabilities(redActiva) ?: return false
        return capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun liberar() {
        runCatching {
            gestorConectividad.unregisterNetworkCallback(escuchaRed)
        }
    }
}
