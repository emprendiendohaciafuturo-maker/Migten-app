package com.example.vista

import android.app.Application
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.datos.AlmacenPreferencias
import com.example.datos.ConstantesMigten
import com.example.datos.GestorNotificacionesSistema
import com.example.datos.InfoActualizacion
import com.example.datos.RepositorioActualizacion
import com.example.datos.RepositorioNotificaciones
import com.example.datos.UtilidadMultimedia
import com.example.red.MonitorConexion
import com.example.trabajo.TrabajadorNotificaciones
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class EstadoCarga {
    Cargando,
    MostrandoWeb,
    SinConexion
}

data class SolicitudArchivo(
    val permiteMultiples: Boolean,
    val tiposAceptados: List<String>
)

data class EstadoInterfaz(
    val estadoCarga: EstadoCarga = EstadoCarga.Cargando,
    val progresoCarga: Int = 0,
    val estaRecargando: Boolean = false,
    val urlActual: String = ConstantesMigten.URL_PRINCIPAL,
    val puedeVolver: Boolean = false,
    val solicitudArchivo: SolicitudArchivo? = null,
    val imagenPendienteElegirEdicion: Uri? = null,
    val imagenEnEdicion: Uri? = null,
    val videoPendienteElegirEdicion: Uri? = null,
    val videoEnEdicion: Uri? = null,
    val audioParaConvertir: Uri? = null,
    val urlImagenParaDescargar: String? = null,
    val actualizacionDisponible: InfoActualizacion? = null
)

class ControladorPrincipal(aplicacion: Application) : AndroidViewModel(aplicacion) {
    private val monitorConexion = MonitorConexion(aplicacion)

    private val _estado = MutableStateFlow(
        EstadoInterfaz(
            estadoCarga = if (monitorConexion.verificarConexionActual()) {
                EstadoCarga.Cargando
            } else {
                EstadoCarga.SinConexion
            }
        )
    )
    val estado: StateFlow<EstadoInterfaz> = _estado.asStateFlow()

    private val _eventoRecargar = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val eventoRecargar: SharedFlow<Unit> = _eventoRecargar.asSharedFlow()

    private val _eventoCargarUrl = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val eventoCargarUrl: SharedFlow<String> = _eventoCargarUrl.asSharedFlow()

    private var callbackArchivoPendiente: ValueCallback<Array<Uri>>? = null
    private var trabajoSondeo: Job? = null
    private var cargaInicialCompletada = false
    private var actualizacionConsultada = false

    init {
        observarConexion()
        consultarActualizacionSiAplica()
    }

    private fun observarConexion() {
        viewModelScope.launch {
            monitorConexion.hayConexion.collect { conectado ->
                if (!conectado) {
                    _estado.update { actual ->
                        actual.copy(
                            estadoCarga = EstadoCarga.SinConexion,
                            estaRecargando = false
                        )
                    }
                } else {
                    consultarActualizacionSiAplica()
                    if (_estado.value.estadoCarga == EstadoCarga.SinConexion) {
                        _estado.update { actual ->
                            actual.copy(
                                estadoCarga = if (cargaInicialCompletada) EstadoCarga.MostrandoWeb else EstadoCarga.Cargando,
                                progresoCarga = 0
                            )
                        }
                        _eventoCargarUrl.tryEmit(_estado.value.urlActual)
                    }
                }
            }
        }
    }

    private fun consultarActualizacionSiAplica() {
        if (actualizacionConsultada) return
        if (!monitorConexion.verificarConexionActual()) return
        actualizacionConsultada = true
        viewModelScope.launch {
            val info = RepositorioActualizacion.consultarActualizacionDisponible()
            if (info != null) {
                _estado.update { it.copy(actualizacionDisponible = info) }
            }
        }
    }

    fun descartarAvisoActualizacion() {
        _estado.update { it.copy(actualizacionDisponible = null) }
    }

    fun guardarUserAgentWebView(userAgent: String?) {
        if (userAgent.isNullOrBlank()) return
        viewModelScope.launch {
            AlmacenPreferencias.guardarUserAgent(getApplication(), userAgent)
        }
    }

    fun sincronizarSesionEnPausa() {
        viewModelScope.launch {
            RepositorioNotificaciones.sincronizarSesionDesdeWebView(
                contexto = getApplication(),
                limpiarSiAusente = false
            )
        }
    }

    fun alPasarASegundoPlano() {
        val contexto = getApplication<Application>()
        viewModelScope.launch {
            RepositorioNotificaciones.sincronizarSesionDesdeWebView(
                contexto = contexto,
                limpiarSiAusente = false
            )
        }
        TrabajadorNotificaciones.programarRevisionPeriodica(contexto)
        TrabajadorNotificaciones.programarRevisionAlSalir(contexto)
    }

    fun iniciarSondeoActivo() {
        if (trabajoSondeo?.isActive == true) return
        trabajoSondeo = viewModelScope.launch {
            while (isActive) {
                if (monitorConexion.verificarConexionActual()) {
                    verificarNotificacionesAhora()
                }
                delay(ConstantesMigten.INTERVALO_SONDEO_ACTIVO_MS)
            }
        }
    }

    fun detenerSondeoActivo() {
        trabajoSondeo?.cancel()
        trabajoSondeo = null
    }

    fun alConcederPermisoNotificaciones() {
        if (monitorConexion.verificarConexionActual()) {
            verificarNotificacionesAhora()
        }
    }

    fun verificarNotificacionesAhora() {
        viewModelScope.launch {
            val contexto = getApplication<Application>()
            RepositorioNotificaciones.sincronizarSesionDesdeWebView(
                contexto = contexto,
                limpiarSiAusente = false
            )
            val resultado = RepositorioNotificaciones.consultarSinLeer(contexto)
            GestorNotificacionesSistema.procesarYNotificar(contexto, resultado)
        }
    }

    fun mostrarMenuDescargaImagen(urlImagen: String) {
        if (urlImagen.isBlank()) return
        _estado.update { it.copy(urlImagenParaDescargar = urlImagen) }
    }

    fun cerrarMenuDescargaImagen() {
        _estado.update { it.copy(urlImagenParaDescargar = null) }
    }

    fun establecerUrlInicial(url: String?) {
        val urlDestino = ConstantesMigten.normalizarUrlMigten(url)
        _estado.update { it.copy(urlActual = urlDestino) }
    }

    fun navegarAUrl(url: String?) {
        val urlDestino = ConstantesMigten.normalizarUrlMigten(url)
        val conectado = monitorConexion.verificarConexionActual()
        _estado.update {
            it.copy(
                urlActual = urlDestino,
                estadoCarga = if (!conectado) {
                    EstadoCarga.SinConexion
                } else if (!cargaInicialCompletada) {
                    EstadoCarga.Cargando
                } else {
                    EstadoCarga.MostrandoWeb
                }
            )
        }
        if (conectado) {
            _eventoCargarUrl.tryEmit(urlDestino)
        }
    }

    fun reintentarConexion() {
        if (!monitorConexion.verificarConexionActual()) {
            _estado.update { it.copy(estadoCarga = EstadoCarga.SinConexion, estaRecargando = false) }
            return
        }
        consultarActualizacionSiAplica()
        _estado.update {
            it.copy(
                estadoCarga = if (cargaInicialCompletada) EstadoCarga.MostrandoWeb else EstadoCarga.Cargando,
                progresoCarga = 0
            )
        }
        _eventoCargarUrl.tryEmit(_estado.value.urlActual)
    }

    fun solicitarRecargaManual() {
        if (!monitorConexion.verificarConexionActual()) {
            _estado.update { it.copy(estadoCarga = EstadoCarga.SinConexion, estaRecargando = false) }
            return
        }
        _estado.update { it.copy(estaRecargando = true) }
        _eventoRecargar.tryEmit(Unit)
    }

    fun actualizarProgreso(progreso: Int) {
        _estado.update { it.copy(progresoCarga = progreso.coerceIn(0, 100)) }
    }

    fun alFinalizarPagina(url: String?, puedeVolver: Boolean) {
        runCatching { CookieManager.getInstance().flush() }
        cargaInicialCompletada = true
        val urlFinal = if (ConstantesMigten.esUrlMigten(url)) url!! else _estado.value.urlActual
        val conectado = monitorConexion.verificarConexionActual()
        _estado.update {
            it.copy(
                estadoCarga = if (conectado) EstadoCarga.MostrandoWeb else EstadoCarga.SinConexion,
                progresoCarga = 100,
                estaRecargando = false,
                urlActual = urlFinal,
                puedeVolver = puedeVolver
            )
        }
        viewModelScope.launch {
            RepositorioNotificaciones.sincronizarSesionDesdeWebView(
                contexto = getApplication(),
                limpiarSiAusente = ConstantesMigten.esUrlMigten(urlFinal)
            )
            if (conectado) {
                verificarNotificacionesAhora()
            }
        }
    }

    fun actualizarHistorial(puedeVolver: Boolean) {
        _estado.update { it.copy(puedeVolver = puedeVolver) }
    }

    fun alFallarCargaPrincipal() {
        _estado.update {
            it.copy(
                estadoCarga = EstadoCarga.SinConexion,
                estaRecargando = false
            )
        }
    }

    fun registrarSelectorArchivo(
        callback: ValueCallback<Array<Uri>>,
        parametros: WebChromeClient.FileChooserParams?
    ) {
        callbackArchivoPendiente?.onReceiveValue(null)
        callbackArchivoPendiente = callback
        val permiteMultiples =
            parametros?.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
        val tipos = parametros?.acceptTypes
            ?.flatMap { it.split(",") }
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        _estado.update {
            it.copy(
                solicitudArchivo = SolicitudArchivo(
                    permiteMultiples = permiteMultiples,
                    tiposAceptados = tipos
                ),
                imagenPendienteElegirEdicion = null,
                imagenEnEdicion = null,
                videoPendienteElegirEdicion = null,
                videoEnEdicion = null,
                audioParaConvertir = null
            )
        }
    }

    fun procesarArchivosSeleccionados(uris: Array<Uri>) {
        if (uris.isEmpty()) {
            cancelarFlujoArchivo()
            return
        }
        val contexto = getApplication<Application>()
        if (uris.size == 1 && UtilidadMultimedia.esImagenEditable(contexto, uris[0])) {
            _estado.update {
                it.copy(
                    solicitudArchivo = null,
                    imagenPendienteElegirEdicion = uris[0],
                    videoPendienteElegirEdicion = null
                )
            }
        } else if (uris.size == 1 && UtilidadMultimedia.esVideo(contexto, uris[0])) {
            _estado.update {
                it.copy(
                    solicitudArchivo = null,
                    imagenPendienteElegirEdicion = null,
                    videoPendienteElegirEdicion = uris[0],
                    audioParaConvertir = null
                )
            }
        } else {
            entregarArchivosDirectos(uris)
        }
    }

    fun abrirEditorImagen() {
        val uri = _estado.value.imagenPendienteElegirEdicion ?: return
        _estado.update {
            it.copy(
                imagenPendienteElegirEdicion = null,
                imagenEnEdicion = uri
            )
        }
    }

    fun subirImagenSinEditar() {
        val uri = _estado.value.imagenPendienteElegirEdicion
        if (uri != null) {
            entregarArchivosDirectos(arrayOf(uri))
        } else {
            cancelarFlujoArchivo()
        }
    }

    fun entregarImagenEditada(uriEditada: Uri) {
        entregarArchivosDirectos(arrayOf(uriEditada))
    }

    fun abrirEditorVideo() {
        val uri = _estado.value.videoPendienteElegirEdicion ?: return
        _estado.update {
            it.copy(
                videoPendienteElegirEdicion = null,
                videoEnEdicion = uri
            )
        }
    }

    fun subirVideoSinEditar() {
        val uri = _estado.value.videoPendienteElegirEdicion ?: _estado.value.videoEnEdicion
        if (uri != null) {
            entregarArchivosDirectos(arrayOf(uri))
        } else {
            cancelarFlujoArchivo()
        }
    }

    fun entregarVideoEditado(uriEditada: Uri) {
        entregarArchivosDirectos(arrayOf(uriEditada))
    }

    fun iniciarConversionAudio(uriAudio: Uri) {
        _estado.update {
            it.copy(
                solicitudArchivo = null,
                imagenPendienteElegirEdicion = null,
                imagenEnEdicion = null,
                videoPendienteElegirEdicion = null,
                videoEnEdicion = null,
                audioParaConvertir = uriAudio
            )
        }
    }

    fun entregarAudioComoVideo(uriMp4: Uri) {
        entregarArchivosDirectos(arrayOf(uriMp4))
    }

    private fun entregarArchivosDirectos(uris: Array<Uri>) {
        callbackArchivoPendiente?.onReceiveValue(uris)
        callbackArchivoPendiente = null
        _estado.update {
            it.copy(
                solicitudArchivo = null,
                imagenPendienteElegirEdicion = null,
                imagenEnEdicion = null,
                videoPendienteElegirEdicion = null,
                videoEnEdicion = null,
                audioParaConvertir = null
            )
        }
    }

    fun cancelarFlujoArchivo() {
        callbackArchivoPendiente?.onReceiveValue(null)
        callbackArchivoPendiente = null
        _estado.update {
            it.copy(
                solicitudArchivo = null,
                imagenPendienteElegirEdicion = null,
                imagenEnEdicion = null,
                videoPendienteElegirEdicion = null,
                videoEnEdicion = null,
                audioParaConvertir = null
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        callbackArchivoPendiente?.onReceiveValue(null)
        callbackArchivoPendiente = null
        detenerSondeoActivo()
        monitorConexion.liberar()
    }
}
