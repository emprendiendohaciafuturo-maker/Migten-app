package com.example.vista

import android.app.Application
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.datos.AlmacenPreferencias
import com.example.datos.BibliotecaLocal
import com.example.datos.ConstantesMigten
import com.example.datos.GestorNotificacionesSistema
import com.example.datos.InfoActualizacion
import com.example.datos.PerfilCompresion
import com.example.datos.RepositorioActualizacion
import com.example.datos.RepositorioNotificaciones
import com.example.datos.TipoEntradaBiblioteca
import com.example.datos.UtilidadMultimedia
import com.example.red.MonitorConexion
import com.example.trabajo.TrabajadorNotificaciones
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val estadoEditorInicial: EstadoEdicionImagen = EstadoEdicionImagen(),
    val videoPendienteElegirEdicion: Uri? = null,
    val videoEnEdicion: Uri? = null,
    val audioParaConvertir: Uri? = null,
    val urlImagenParaDescargar: String? = null,
    val actualizacionDisponible: InfoActualizacion? = null,
    val mostrarAjustes: Boolean = false,
    val mostrarGaleria: Boolean = false,
    val mostrarCreadorImagen: Boolean = false,
    val mostrarCollage: Boolean = false,
    val urisCollageIniciales: List<Uri> = emptyList(),
    val eliminarExifAlSubir: Boolean = true,
    val bloqueoAppActivo: Boolean = false,
    val perfilCompresion: PerfilCompresion = PerfilCompresion.EQUILIBRADO,
    val appBloqueada: Boolean = false,
    val hayCallbackSubida: Boolean = false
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

    private val _eventoMensaje = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val eventoMensaje: SharedFlow<String> = _eventoMensaje.asSharedFlow()

    private var callbackArchivoPendiente: ValueCallback<Array<Uri>>? = null
    private var cargaInicialCompletada = false
    private var actualizacionConsultada = false
    private var preferenciasCargadas = false
    private var estuvoEnSegundoPlano = false

    init {
        cargarPreferencias()
        observarConexion()
        consultarActualizacionSiAplica()
    }

    private fun cargarPreferencias() {
        val contexto = getApplication<Application>()
        viewModelScope.launch {
            val exif = AlmacenPreferencias.obtenerEliminarExif(contexto)
            val bloqueo = AlmacenPreferencias.obtenerBloqueoActivo(contexto)
            val perfil = AlmacenPreferencias.obtenerPerfilCompresion(contexto)
            preferenciasCargadas = true
            _estado.update { actual ->
                actual.copy(
                    eliminarExifAlSubir = exif,
                    bloqueoAppActivo = bloqueo,
                    perfilCompresion = perfil,
                    appBloqueada = bloqueo
                )
            }
        }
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

    fun cambiarEliminarExif(activo: Boolean) {
        _estado.update { it.copy(eliminarExifAlSubir = activo) }
        viewModelScope.launch {
            AlmacenPreferencias.guardarEliminarExif(getApplication(), activo)
        }
    }

    fun cambiarBloqueoApp(activo: Boolean) {
        _estado.update { it.copy(bloqueoAppActivo = activo, appBloqueada = if (!activo) false else it.appBloqueada) }
        viewModelScope.launch {
            AlmacenPreferencias.guardarBloqueoActivo(getApplication(), activo)
        }
    }

    fun cambiarPerfilCompresion(perfil: PerfilCompresion) {
        _estado.update { it.copy(perfilCompresion = perfil) }
        viewModelScope.launch {
            AlmacenPreferencias.guardarPerfilCompresion(getApplication(), perfil)
        }
    }

    fun desbloquearApp() {
        estuvoEnSegundoPlano = false
        _estado.update { it.copy(appBloqueada = false) }
    }

    fun bloquearSiCorresponde() {
        if (preferenciasCargadas && _estado.value.bloqueoAppActivo && estuvoEnSegundoPlano) {
            estuvoEnSegundoPlano = false
            _estado.update { it.copy(appBloqueada = true) }
        }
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

    /**
     * Al salir a segundo plano se programa únicamente la tarea periódica de 15 minutos.
     */
    fun alPasarASegundoPlano() {
        estuvoEnSegundoPlano = true
        val contexto = getApplication<Application>()
        viewModelScope.launch {
            RepositorioNotificaciones.sincronizarSesionDesdeWebView(
                contexto = contexto,
                limpiarSiAusente = false
            )
        }
        TrabajadorNotificaciones.programarRevisionPeriodica(contexto)
    }

    fun alConcederPermisoNotificaciones() {
        TrabajadorNotificaciones.programarRevisionPeriodica(getApplication())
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

    fun abrirAjustes() {
        _estado.update { it.copy(solicitudArchivo = null, mostrarAjustes = true) }
    }

    fun cerrarAjustes() {
        _estado.update { it.copy(mostrarAjustes = false) }
        liberarCallbackSiFlujoTermino()
    }

    fun abrirGaleria() {
        _estado.update { it.copy(solicitudArchivo = null, mostrarGaleria = true) }
    }

    fun cerrarGaleria() {
        _estado.update { it.copy(mostrarGaleria = false) }
        liberarCallbackSiFlujoTermino()
    }

    fun abrirCreadorImagen() {
        _estado.update {
            it.copy(
                solicitudArchivo = null,
                mostrarGaleria = false,
                mostrarCreadorImagen = true
            )
        }
    }

    fun cerrarCreadorImagen() {
        _estado.update { it.copy(mostrarCreadorImagen = false) }
        liberarCallbackSiFlujoTermino()
    }

    fun abrirCollage(urisIniciales: List<Uri> = emptyList()) {
        _estado.update {
            it.copy(
                solicitudArchivo = null,
                mostrarGaleria = false,
                mostrarCollage = true,
                urisCollageIniciales = urisIniciales.take(4)
            )
        }
    }

    fun cerrarCollage() {
        _estado.update { it.copy(mostrarCollage = false, urisCollageIniciales = emptyList()) }
        liberarCallbackSiFlujoTermino()
    }

    private fun liberarCallbackSiFlujoTermino() {
        val actual = _estado.value
        val hayFlujoActivo = actual.solicitudArchivo != null ||
            actual.imagenPendienteElegirEdicion != null ||
            actual.imagenEnEdicion != null ||
            actual.videoPendienteElegirEdicion != null ||
            actual.videoEnEdicion != null ||
            actual.audioParaConvertir != null ||
            actual.mostrarCollage ||
            actual.mostrarCreadorImagen ||
            actual.mostrarGaleria ||
            actual.mostrarAjustes
        if (!hayFlujoActivo && (callbackArchivoPendiente != null || actual.hayCallbackSubida)) {
            runCatching { callbackArchivoPendiente?.onReceiveValue(null) }
            callbackArchivoPendiente = null
            _estado.update { it.copy(hayCallbackSubida = false) }
        }
    }

    fun abrirEditorConEstado(uri: Uri, estadoInicial: EstadoEdicionImagen) {
        _estado.update {
            it.copy(
                solicitudArchivo = null,
                mostrarCreadorImagen = false,
                mostrarCollage = false,
                mostrarGaleria = false,
                imagenPendienteElegirEdicion = null,
                imagenEnEdicion = uri,
                estadoEditorInicial = estadoInicial
            )
        }
    }

    fun guardarBorradorActual(uri: Uri, estadoEdicion: EstadoEdicionImagen, mensajeConfirmacion: String) {
        val contexto = getApplication<Application>()
        viewModelScope.launch {
            val guardado = withContext(Dispatchers.IO) {
                BibliotecaLocal.guardarBorradorImagen(
                    contexto = contexto,
                    uriOrigen = uri,
                    estado = estadoEdicion,
                    titulo = "Borrador ${System.currentTimeMillis() % 10000}"
                )
            }
            if (guardado != null) {
                _eventoMensaje.tryEmit(mensajeConfirmacion)
            }
        }
    }

    fun procesarCompartidoExterno(uris: List<Uri>, mimeType: String?) {
        if (uris.isEmpty()) return
        val contexto = getApplication<Application>()
        val mime = mimeType?.lowercase().orEmpty()
        when {
            uris.size >= 2 -> abrirCollage(uris.take(4))
            mime.startsWith("audio/") -> iniciarConversionAudio(uris.first())
            mime.startsWith("video/") || UtilidadMultimedia.esVideo(contexto, uris.first()) -> {
                _estado.update {
                    it.copy(
                        solicitudArchivo = null,
                        videoEnEdicion = uris.first()
                    )
                }
            }
            mime.startsWith("image/") || UtilidadMultimedia.esImagenEditable(contexto, uris.first()) -> {
                abrirEditorConEstado(uris.first(), EstadoEdicionImagen())
            }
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

    /**
     * Sincroniza cookies de sesión al terminar de cargar sin consultar la ruta de notificaciones.
     */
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
        runCatching { callbackArchivoPendiente?.onReceiveValue(null) }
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
                estadoEditorInicial = EstadoEdicionImagen(),
                videoPendienteElegirEdicion = null,
                videoEnEdicion = null,
                audioParaConvertir = null,
                hayCallbackSubida = true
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
                imagenEnEdicion = uri,
                estadoEditorInicial = EstadoEdicionImagen()
            )
        }
    }

    fun subirImagenSinEditar() {
        val uri = _estado.value.imagenPendienteElegirEdicion
        if (uri == null) {
            cancelarFlujoArchivo()
            return
        }
        val limpiarExif = _estado.value.eliminarExifAlSubir
        val perfil = _estado.value.perfilCompresion
        if (!limpiarExif) {
            entregarArchivosDirectos(arrayOf(uri))
            return
        }
        val contexto = getApplication<Application>()
        viewModelScope.launch {
            val uriLimpia = withContext(Dispatchers.IO) {
                MotorEditorImagen.limpiarMetadatosExifYComprimir(contexto, uri, perfil)
            } ?: uri
            entregarArchivosDirectos(arrayOf(uriLimpia))
        }
    }

    fun entregarImagenEditada(uriEditada: Uri) {
        registrarEnBiblioteca(uriEditada, "Imagen editada", "image/jpeg", "jpg")
        entregarArchivosDirectos(arrayOf(uriEditada))
    }

    fun entregarArchivoDesdeGaleria(uri: Uri) {
        entregarArchivosDirectos(arrayOf(uri))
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
        registrarEnBiblioteca(uriEditada, "Video editado", "video/mp4", "mp4")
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
        registrarEnBiblioteca(uriMp4, "Audio a video", "video/mp4", "mp4")
        entregarArchivosDirectos(arrayOf(uriMp4))
    }

    fun entregarCollage(uriCollage: Uri) {
        registrarEnBiblioteca(uriCollage, "Collage", "image/jpeg", "jpg")
        if (callbackArchivoPendiente != null) {
            entregarArchivosDirectos(arrayOf(uriCollage))
        } else {
            _estado.update {
                it.copy(
                    mostrarCollage = false,
                    urisCollageIniciales = emptyList(),
                    mostrarGaleria = true
                )
            }
        }
    }

    private fun registrarEnBiblioteca(
        uri: Uri,
        titulo: String,
        mimeType: String,
        extension: String
    ) {
        val contexto = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            BibliotecaLocal.registrarCopiaArchivo(
                contexto = contexto,
                uriOrigen = uri,
                tipo = TipoEntradaBiblioteca.CREADA,
                titulo = titulo,
                mimeType = mimeType,
                extension = extension
            )
        }
    }

    private fun entregarArchivosDirectos(uris: Array<Uri>) {
        val habiaCallback = callbackArchivoPendiente != null
        runCatching { callbackArchivoPendiente?.onReceiveValue(uris) }
        callbackArchivoPendiente = null
        _estado.update {
            it.copy(
                solicitudArchivo = null,
                imagenPendienteElegirEdicion = null,
                imagenEnEdicion = null,
                estadoEditorInicial = EstadoEdicionImagen(),
                videoPendienteElegirEdicion = null,
                videoEnEdicion = null,
                audioParaConvertir = null,
                mostrarCollage = false,
                mostrarCreadorImagen = false,
                mostrarGaleria = if (!habiaCallback && uris.isNotEmpty()) true else false,
                urisCollageIniciales = emptyList(),
                hayCallbackSubida = false
            )
        }
    }

    fun cancelarFlujoArchivo() {
        runCatching { callbackArchivoPendiente?.onReceiveValue(null) }
        callbackArchivoPendiente = null
        _estado.update {
            it.copy(
                solicitudArchivo = null,
                imagenPendienteElegirEdicion = null,
                imagenEnEdicion = null,
                estadoEditorInicial = EstadoEdicionImagen(),
                videoPendienteElegirEdicion = null,
                videoEnEdicion = null,
                audioParaConvertir = null,
                hayCallbackSubida = false
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { callbackArchivoPendiente?.onReceiveValue(null) }
        callbackArchivoPendiente = null
        monitorConexion.liberar()
    }
}
