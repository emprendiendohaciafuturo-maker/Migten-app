package com.example.vista

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.datos.AlmacenPreferencias
import com.example.datos.ConstantesMigten
import com.example.datos.InfoActualizacion
import com.example.datos.UtilidadMultimedia
import kotlinx.coroutines.launch
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaMigten(controlador: ControladorPrincipal) {
    val contexto = LocalContext.current
    val estado by controlador.estado.collectAsStateWithLifecycle()
    val estadoSnackbar = remember { SnackbarHostState() }
    val alcance = rememberCoroutineScope()
    var estaEnTope by remember { mutableStateOf(true) }

    var mostrarAvisoBateria by remember { mutableStateOf(false) }

    val verificarAvisoBateria: () -> Unit = {
        alcance.launch {
            val yaMostrado = AlmacenPreferencias.yaSeMostroAvisoBateria(contexto)
            if (!yaMostrado) {
                val energia = contexto.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val ignorando = energia?.isIgnoringBatteryOptimizations(contexto.packageName) ?: true
                if (!ignorando) {
                    mostrarAvisoBateria = true
                }
            }
        }
    }

    val lanzadorPermisoNotificaciones = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) {
            controlador.alConcederPermisoNotificaciones()
            verificarAvisoBateria()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val concedido = ContextCompat.checkSelfPermission(
                contexto,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!concedido) {
                lanzadorPermisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                verificarAvisoBateria()
            }
        } else {
            verificarAvisoBateria()
        }
    }

    val mensajeErrorEnlace = stringResource(R.string.error_abrir_enlace)
    val mensajeDescargaIniciada = stringResource(R.string.descarga_iniciada)
    val mensajeDescargaCompletada = stringResource(R.string.descarga_completada)
    val mensajeDescargaImagenIniciada = stringResource(R.string.descarga_imagen_iniciada)
    val mensajeDescargaImagenGuardada = stringResource(R.string.descarga_imagen_guardada)
    val mensajeDescargaError = stringResource(R.string.descarga_error)
    val mensajeBorradorGuardado = stringResource(R.string.editor_borrador_guardado)
    val tituloPromptBloqueo = stringResource(R.string.bloqueo_prompt_titulo)
    val subtituloPromptBloqueo = stringResource(R.string.bloqueo_prompt_subtitulo)

    var mostrarMenuRapido by remember { mutableStateOf(false) }

    val mostrarMensaje: (String) -> Unit = { texto ->
        alcance.launch { estadoSnackbar.showSnackbar(texto) }
    }

    val webView = remember(contexto) {
        crearWebViewMigten(
            contexto = contexto,
            alCambiarProgreso = { controlador.actualizarProgreso(it) },
            alFinalizar = { url, puedeVolver -> controlador.alFinalizarPagina(url, puedeVolver) },
            alActualizarHistorial = { puedeVolver -> controlador.actualizarHistorial(puedeVolver) },
            alFallarRedPrincipal = { controlador.alFallarCargaPrincipal() },
            alAbrirEnlaceExterno = { uri ->
                abrirEnlaceExterno(contexto, uri) {
                    mostrarMensaje(mensajeErrorEnlace)
                }
            },
            alSolicitarArchivo = { callback, params ->
                controlador.registrarSelectorArchivo(callback, params)
            },
            alCambiarTope = { enTope -> estaEnTope = enTope },
            alMostrarMensaje = mostrarMensaje,
            alMantenerImagen = { urlImagen ->
                controlador.mostrarMenuDescargaImagen(urlImagen)
            },
            alConocerUserAgent = { ua ->
                controlador.guardarUserAgentWebView(ua)
            },
            mensajeDescargaIniciada = mensajeDescargaIniciada,
            mensajeDescargaCompletada = mensajeDescargaCompletada,
            mensajeDescargaError = mensajeDescargaError
        )
    }

    DisposableEffect(webView) {
        if (estado.estadoCarga != EstadoCarga.SinConexion) {
            webView.loadUrl(estado.urlActual)
        }
        onDispose {
            webView.removeJavascriptInterface(PuenteWebMigten.NOMBRE_INTERFAZ)
            webView.stopLoading()
            webView.destroy()
        }
    }

    LaunchedEffect(Unit) {
        controlador.eventoRecargar.collect {
            webView.reload()
        }
    }

    LaunchedEffect(Unit) {
        controlador.eventoCargarUrl.collect { url ->
            webView.loadUrl(url)
        }
    }

    LaunchedEffect(Unit) {
        controlador.eventoMensaje.collect { mensaje ->
            estadoSnackbar.showSnackbar(mensaje)
        }
    }

    val editorVisible = estado.imagenEnEdicion != null ||
        estado.videoEnEdicion != null ||
        estado.audioParaConvertir != null ||
        estado.mostrarAjustes ||
        estado.mostrarGaleria ||
        estado.mostrarCreadorImagen ||
        estado.mostrarCollage ||
        estado.appBloqueada
    BackHandler(
        enabled = !editorVisible && estado.estadoCarga == EstadoCarga.MostrandoWeb && estado.puedeVolver
    ) {
        if (webView.canGoBack()) {
            webView.goBack()
        }
    }

    val estadoPull = rememberPullToRefreshState()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = estadoSnackbar) },
        containerColor = MaterialTheme.colorScheme.background
    ) { rellenoInterno ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(rellenoInterno)
                .pullToRefresh(
                    isRefreshing = estado.estaRecargando,
                    state = estadoPull,
                    enabled = estaEnTope && estado.estadoCarga == EstadoCarga.MostrandoWeb && !editorVisible,
                    onRefresh = { controlador.solicitarRecargaManual() }
                )
        ) {
            AndroidView(
                factory = { webView },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("webview_migten")
            )

            if (estado.estadoCarga == EstadoCarga.MostrandoWeb && estado.progresoCarga in 1..99) {
                LinearProgressIndicator(
                    progress = { estado.progresoCarga / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .align(Alignment.TopCenter),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            }

            PullToRefreshDefaults.Indicator(
                state = estadoPull,
                isRefreshing = estado.estaRecargando,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = MaterialTheme.colorScheme.surface,
                color = MaterialTheme.colorScheme.primary
            )

            AnimatedVisibility(
                visible = estado.estadoCarga == EstadoCarga.Cargando,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(280))
            ) {
                VistaCargando()
            }

            AnimatedVisibility(
                visible = estado.estadoCarga == EstadoCarga.SinConexion,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(220))
            ) {
                VistaSinConexion(
                    alReintentar = { controlador.reintentarConexion() }
                )
            }

            if (!editorVisible && estado.estadoCarga == EstadoCarga.MostrandoWeb && estado.solicitudArchivo == null) {
                SmallFloatingActionButton(
                    onClick = { mostrarMenuRapido = true },
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 20.dp)
                        .size(48.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .testTag("boton_menu_rapido")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.menu_rapido_titulo),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    if (mostrarMenuRapido) {
        MenuRapidoMigtenModal(
            alCrearImagen = {
                mostrarMenuRapido = false
                controlador.abrirCreadorImagen()
            },
            alCrearCollage = {
                mostrarMenuRapido = false
                controlador.abrirCollage()
            },
            alAbrirGaleria = {
                mostrarMenuRapido = false
                controlador.abrirGaleria()
            },
            alAbrirAjustes = {
                mostrarMenuRapido = false
                controlador.abrirAjustes()
            },
            alCerrar = { mostrarMenuRapido = false }
        )
    }

    val solicitudActiva = estado.solicitudArchivo
    if (solicitudActiva != null) {
        SelectorArchivoModal(
            solicitud = solicitudActiva,
            alSeleccionar = { uris -> controlador.procesarArchivosSeleccionados(uris) },
            alElegirAudioComoVideo = { uriAudio -> controlador.iniciarConversionAudio(uriAudio) },
            alCrearImagen = { controlador.abrirCreadorImagen() },
            alCrearCollage = { controlador.abrirCollage() },
            alAbrirGaleria = { controlador.abrirGaleria() },
            alAbrirAjustes = { controlador.abrirAjustes() },
            alCancelar = { controlador.cancelarFlujoArchivo() },
            alMostrarMensaje = mostrarMensaje
        )
    }

    if (estado.imagenPendienteElegirEdicion != null) {
        DialogoElegirEdicionImagen(
            alEditar = { controlador.abrirEditorImagen() },
            alSubirTalCual = { controlador.subirImagenSinEditar() },
            alCancelar = { controlador.cancelarFlujoArchivo() }
        )
    }

    val uriEditando = estado.imagenEnEdicion
    if (uriEditando != null) {
        EditorImagenPantalla(
            uriImagen = uriEditando,
            estadoInicial = estado.estadoEditorInicial,
            perfilInicial = estado.perfilCompresion,
            alCambiarPerfil = { controlador.cambiarPerfilCompresion(it) },
            alGuardarBorrador = { estadoEd ->
                controlador.guardarBorradorActual(uriEditando, estadoEd, mensajeBorradorGuardado)
            },
            alConfirmar = { uriEditada -> controlador.entregarImagenEditada(uriEditada) },
            alCancelar = { controlador.cancelarFlujoArchivo() },
            alMostrarError = mostrarMensaje
        )
    }

    if (estado.videoPendienteElegirEdicion != null) {
        DialogoElegirEdicionVideo(
            alEditar = { controlador.abrirEditorVideo() },
            alSubirTalCual = { controlador.subirVideoSinEditar() },
            alCancelar = { controlador.cancelarFlujoArchivo() }
        )
    }

    val uriVideoEditando = estado.videoEnEdicion
    if (uriVideoEditando != null) {
        EditorVideoPantalla(
            uriVideo = uriVideoEditando,
            perfilInicial = estado.perfilCompresion,
            alCambiarPerfil = { controlador.cambiarPerfilCompresion(it) },
            alConfirmar = { uriEditada -> controlador.entregarVideoEditado(uriEditada) },
            alSubirOriginal = { controlador.subirVideoSinEditar() },
            alCancelar = { controlador.cancelarFlujoArchivo() },
            alMostrarError = mostrarMensaje
        )
    }

    val uriAudioConvirtiendo = estado.audioParaConvertir
    if (uriAudioConvirtiendo != null) {
        AudioAVideoPantalla(
            uriAudio = uriAudioConvirtiendo,
            perfilInicial = estado.perfilCompresion,
            alCambiarPerfil = { controlador.cambiarPerfilCompresion(it) },
            alConfirmar = { uriMp4 -> controlador.entregarAudioComoVideo(uriMp4) },
            alCancelar = { controlador.cancelarFlujoArchivo() },
            alMostrarError = mostrarMensaje
        )
    }

    if (estado.mostrarCreadorImagen) {
        CreadorImagenPantalla(
            alAbrirEditor = { uriBase, estadoInicial ->
                controlador.abrirEditorConEstado(uriBase, estadoInicial)
            },
            alCerrar = { controlador.cerrarCreadorImagen() },
            alMostrarError = mostrarMensaje
        )
    }

    if (estado.mostrarCollage) {
        CollagePantalla(
            urisIniciales = estado.urisCollageIniciales,
            perfilInicial = estado.perfilCompresion,
            alCambiarPerfil = { controlador.cambiarPerfilCompresion(it) },
            alEditarCollage = { uriCollage ->
                controlador.abrirEditorConEstado(uriCollage, EstadoEdicionImagen())
            },
            alUsarCollage = { uriCollage -> controlador.entregarCollage(uriCollage) },
            alCerrar = { controlador.cerrarCollage() },
            alMostrarError = mostrarMensaje
        )
    }

    if (estado.mostrarGaleria) {
        GaleriaInternaPantalla(
            hayCallbackSubida = estado.hayCallbackSubida,
            alSubirArchivo = { uri, _ -> controlador.entregarArchivoDesdeGaleria(uri) },
            alRetomarBorrador = { uri, estadoBorrador ->
                controlador.abrirEditorConEstado(uri, estadoBorrador)
            },
            alCerrar = { controlador.cerrarGaleria() },
            alMostrarMensaje = mostrarMensaje
        )
    }

    if (estado.mostrarAjustes) {
        AjustesPantalla(
            eliminarExifActivo = estado.eliminarExifAlSubir,
            bloqueoActivo = estado.bloqueoAppActivo,
            perfilCompresion = estado.perfilCompresion,
            alCambiarExif = { controlador.cambiarEliminarExif(it) },
            alCambiarBloqueo = { controlador.cambiarBloqueoApp(it) },
            alCambiarPerfil = { controlador.cambiarPerfilCompresion(it) },
            alAbrirAjustesBateria = { abrirAjustesBateria(contexto) },
            alCerrar = { controlador.cerrarAjustes() },
            alMostrarMensaje = mostrarMensaje
        )
    }

    val urlImagenMenu = estado.urlImagenParaDescargar
    if (urlImagenMenu != null) {
        MenuImagenModal(
            alDescargar = {
                controlador.cerrarMenuDescargaImagen()
                descargarImagenDesdeUrl(
                    contexto = contexto,
                    webView = webView,
                    urlImagen = urlImagenMenu,
                    alMostrarMensaje = mostrarMensaje,
                    mensajeIniciada = mensajeDescargaImagenIniciada,
                    mensajeGuardada = mensajeDescargaImagenGuardada,
                    mensajeError = mensajeDescargaError
                )
            },
            alCancelar = { controlador.cerrarMenuDescargaImagen() }
        )
    }

    val infoActualizacion = estado.actualizacionDisponible
    if (infoActualizacion != null && !estado.appBloqueada) {
        DialogoActualizacionDisponible(
            info = infoActualizacion,
            alCerrar = { controlador.descartarAvisoActualizacion() }
        )
    }

    if (mostrarAvisoBateria && !editorVisible && infoActualizacion == null) {
        DialogoBateriaSegundoPlano(
            alAbrirAjustes = {
                mostrarAvisoBateria = false
                alcance.launch { AlmacenPreferencias.marcarAvisoBateriaMostrado(contexto) }
                abrirAjustesBateria(contexto)
            },
            alDescartar = {
                mostrarAvisoBateria = false
                alcance.launch { AlmacenPreferencias.marcarAvisoBateriaMostrado(contexto) }
            }
        )
    }

    if (estado.appBloqueada) {
        val solicitarDesbloqueo = {
            val actividad = contexto as? FragmentActivity
            if (actividad != null && GestorBloqueoApp.estaDisponible(contexto)) {
                GestorBloqueoApp.solicitarAutenticacion(
                    actividad = actividad,
                    titulo = tituloPromptBloqueo,
                    subtitulo = subtituloPromptBloqueo,
                    alExito = { controlador.desbloquearApp() }
                )
            } else {
                controlador.desbloquearApp()
            }
        }
        LaunchedEffect(Unit) {
            solicitarDesbloqueo()
        }
        PantallaBloqueoApp(alDesbloquear = solicitarDesbloqueo)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MenuRapidoMigtenModal(
    alCrearImagen: () -> Unit,
    alCrearCollage: () -> Unit,
    alAbrirGaleria: () -> Unit,
    alAbrirAjustes: () -> Unit,
    alCerrar: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = alCerrar,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.menu_rapido_titulo),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.menu_rapido_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            FilaMenuRapido(
                icono = Icons.Outlined.Brush,
                titulo = stringResource(R.string.opcion_crear_imagen),
                descripcion = stringResource(R.string.opcion_crear_imagen_desc),
                etiqueta = "rapido_crear_imagen",
                alPulsar = alCrearImagen
            )
            FilaMenuRapido(
                icono = Icons.Outlined.Collections,
                titulo = stringResource(R.string.opcion_crear_collage),
                descripcion = stringResource(R.string.opcion_crear_collage_desc),
                etiqueta = "rapido_crear_collage",
                alPulsar = alCrearCollage
            )
            FilaMenuRapido(
                icono = Icons.Outlined.Collections,
                titulo = stringResource(R.string.opcion_acceso_galeria),
                descripcion = stringResource(R.string.atajo_galeria_largo),
                etiqueta = "rapido_galeria",
                alPulsar = alAbrirGaleria
            )
            FilaMenuRapido(
                icono = Icons.Outlined.Settings,
                titulo = stringResource(R.string.opcion_acceso_ajustes),
                descripcion = stringResource(R.string.atajo_ajustes_largo),
                etiqueta = "rapido_ajustes",
                alPulsar = alAbrirAjustes
            )
        }
    }
}

@Composable
private fun FilaMenuRapido(
    icono: ImageVector,
    titulo: String,
    descripcion: String,
    etiqueta: String,
    alPulsar: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = alPulsar)
            .testTag(etiqueta),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icono,
                contentDescription = titulo,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = descripcion,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DialogoBateriaSegundoPlano(
    alAbrirAjustes: () -> Unit,
    alDescartar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = alDescartar,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = stringResource(R.string.bateria_titulo),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = stringResource(R.string.bateria_mensaje),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = alAbrirAjustes,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("boton_bateria_ajustes")
            ) {
                Text(stringResource(R.string.bateria_boton_ajustes))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = alDescartar,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("boton_bateria_ahora_no")
            ) {
                Text(
                    text = stringResource(R.string.bateria_boton_ahora_no),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    )
}

private fun abrirAjustesBateria(contexto: Context) {
    val intentoLista = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val abierto = runCatching {
        contexto.startActivity(intentoLista)
        true
    }.getOrDefault(false)

    if (!abierto) {
        runCatching {
            val intentoDetalles = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", contexto.packageName, null)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            contexto.startActivity(intentoDetalles)
        }
    }
}

@Composable
private fun DialogoActualizacionDisponible(
    info: InfoActualizacion,
    alCerrar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = stringResource(R.string.actualizacion_titulo),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.actualizacion_mensaje,
                        info.versionNueva,
                        info.fechaLanzamiento,
                        info.versionActual
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (info.cambios.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.actualizacion_cambios_titulo),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = info.cambios,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("actualizacion_cambios_texto")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = alCerrar,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("boton_actualizacion_entendido")
            ) {
                Text(stringResource(R.string.actualizacion_boton_entendido))
            }
        }
    )
}

@Composable
private fun VistaCargando() {
    val transicion = rememberInfiniteTransition(label = "pulso_logo")
    val escala by transicion.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "escala_logo"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("vista_cargando"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_migten),
                contentDescription = stringResource(R.string.desc_logo_migten),
                modifier = Modifier
                    .size(92.dp)
                    .scale(escala)
                    .clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Fit
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.cargando_titulo),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.cargando_subtitulo),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(28.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .widthIn(max = 160.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun VistaSinConexion(alReintentar: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("vista_sin_conexion"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WifiOff,
                        contentDescription = stringResource(R.string.desc_icono_sin_conexion),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = stringResource(R.string.sin_conexion_titulo),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.sin_conexion_mensaje),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(28.dp))
                Button(
                    onClick = alReintentar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("boton_reintentar"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.boton_reintentar),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun crearWebViewMigten(
    contexto: Context,
    alCambiarProgreso: (Int) -> Unit,
    alFinalizar: (String?, Boolean) -> Unit,
    alActualizarHistorial: (Boolean) -> Unit,
    alFallarRedPrincipal: () -> Unit,
    alAbrirEnlaceExterno: (Uri) -> Unit,
    alSolicitarArchivo: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams?) -> Unit,
    alCambiarTope: (Boolean) -> Unit,
    alMostrarMensaje: (String) -> Unit,
    alMantenerImagen: (String) -> Unit,
    alConocerUserAgent: (String?) -> Unit,
    mensajeDescargaIniciada: String,
    mensajeDescargaCompletada: String,
    mensajeDescargaError: String
): WebView {
    return WebView(contexto).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            allowContentAccess = true
            allowFileAccess = false
            javaScriptCanOpenWindowsAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }

        alConocerUserAgent(settings.userAgentString)

        val gestorCookies = CookieManager.getInstance()
        gestorCookies.setAcceptCookie(true)
        gestorCookies.setAcceptThirdPartyCookies(this, true)

        addJavascriptInterface(
            PuenteWebMigten(
                contexto = contexto,
                webView = this,
                alMostrarMensaje = alMostrarMensaje
            ),
            PuenteWebMigten.NOMBRE_INTERFAZ
        )

        setOnScrollChangeListener { _, _, scrollY, _, _ ->
            alCambiarTope(scrollY == 0)
        }

        setOnLongClickListener { vista ->
            val resultado = hitTestResult
            val tipo = resultado.type
            when (tipo) {
                WebView.HitTestResult.IMAGE_TYPE -> {
                    val urlImagen = resultado.extra
                    if (!urlImagen.isNullOrBlank()) {
                        vista.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        alMantenerImagen(urlImagen)
                        true
                    } else {
                        false
                    }
                }
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    val respaldo = resultado.extra
                    val manejador = Handler(Looper.getMainLooper()) { msg ->
                        val srcReal = msg.data?.getString("src")?.takeIf { it.isNotBlank() }
                        val finalUrl = srcReal ?: respaldo
                        if (!finalUrl.isNullOrBlank()) {
                            alMantenerImagen(finalUrl)
                        }
                        true
                    }
                    vista.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    requestFocusNodeHref(manejador.obtainMessage())
                    true
                }
                else -> false
            }
        }

        setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            if (url.isNullOrBlank()) return@DownloadListener
            when {
                url.startsWith("http://", ignoreCase = true) ||
                    url.startsWith("https://", ignoreCase = true) -> {
                    val iniciada = UtilidadMultimedia.iniciarDescargaHttp(
                        contexto = contexto,
                        url = url,
                        userAgent = userAgent ?: settings.userAgentString,
                        contentDisposition = contentDisposition,
                        mimeType = mimeType
                    )
                    alMostrarMensaje(if (iniciada) mensajeDescargaIniciada else mensajeDescargaError)
                }
                url.startsWith("data:", ignoreCase = true) -> {
                    val mimeExtraido = url.substringAfter("data:", "").substringBefore(";").ifBlank { mimeType }
                    val nombre = URLUtil.guessFileName(url, contentDisposition, mimeExtraido)
                    val ok = UtilidadMultimedia.guardarBase64EnDescargas(
                        contexto = contexto,
                        base64Crudo = url,
                        mimeType = mimeExtraido,
                        nombreSugerido = nombre
                    )
                    alMostrarMensaje(if (ok) mensajeDescargaCompletada else mensajeDescargaError)
                }
                url.startsWith("blob:", ignoreCase = true) -> {
                    val nombre = URLUtil.guessFileName(url, contentDisposition, mimeType)
                    val urlJs = JSONObject.quote(url)
                    val nombreJs = JSONObject.quote(nombre)
                    val mimeJs = JSONObject.quote(mimeType.orEmpty())
                    evaluateJavascript(
                        "if (window.__migtenDescargarBlob) { window.__migtenDescargarBlob($urlJs, $nombreJs, $mimeJs); }",
                        null
                    )
                }
                else -> alAbrirEnlaceExterno(Uri.parse(url))
            }
        })

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val urlTexto = uri.toString()
                if (ConstantesMigten.esUrlMigten(urlTexto)) {
                    return false
                }
                alAbrirEnlaceExterno(uri)
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                alActualizarHistorial(view?.canGoBack() == true)
                if (ConstantesMigten.esUrlMigten(url)) {
                    view?.evaluateJavascript(PuenteWebMigten.SCRIPT_INYECTOR, null)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (ConstantesMigten.esUrlMigten(url)) {
                    view?.evaluateJavascript(PuenteWebMigten.SCRIPT_INYECTOR, null)
                }
                alFinalizar(url, view?.canGoBack() == true)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    val codigo = error?.errorCode
                    if (codigo != ERROR_UNSUPPORTED_SCHEME) {
                        alFallarRedPrincipal()
                    }
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: android.webkit.RenderProcessGoneDetail?
            ): Boolean {
                alFallarRedPrincipal()
                return true
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                alCambiarProgreso(newProgress)
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null) return false
                alSolicitarArchivo(filePathCallback, fileChooserParams)
                return true
            }
        }
    }
}

private fun descargarImagenDesdeUrl(
    contexto: Context,
    webView: WebView,
    urlImagen: String,
    alMostrarMensaje: (String) -> Unit,
    mensajeIniciada: String,
    mensajeGuardada: String,
    mensajeError: String
) {
    when {
        urlImagen.startsWith("http://", ignoreCase = true) ||
            urlImagen.startsWith("https://", ignoreCase = true) -> {
            val iniciada = UtilidadMultimedia.iniciarDescargaImagen(
                contexto = contexto,
                url = urlImagen,
                userAgent = webView.settings.userAgentString
            )
            alMostrarMensaje(if (iniciada) mensajeIniciada else mensajeError)
        }
        urlImagen.startsWith("data:", ignoreCase = true) -> {
            val mimeExtraido = urlImagen.substringAfter("data:", "").substringBefore(";").ifBlank { "image/jpeg" }
            val nombre = UtilidadMultimedia.sugerirNombreImagen("imagen", mimeExtraido)
            val guardada = UtilidadMultimedia.guardarBase64EnDescargas(
                contexto = contexto,
                base64Crudo = urlImagen,
                mimeType = mimeExtraido,
                nombreSugerido = nombre
            )
            alMostrarMensaje(if (guardada) mensajeGuardada else mensajeError)
        }
        urlImagen.startsWith("blob:", ignoreCase = true) -> {
            val nombre = UtilidadMultimedia.sugerirNombreImagen("imagen", "image/jpeg")
            val urlJs = JSONObject.quote(urlImagen)
            val nombreJs = JSONObject.quote(nombre)
            val mimeJs = JSONObject.quote("image/jpeg")
            webView.evaluateJavascript(
                "if (window.__migtenDescargarBlob) { window.__migtenDescargarBlob($urlJs, $nombreJs, $mimeJs); }",
                null
            )
        }
        else -> alMostrarMensaje(mensajeError)
    }
}

private fun abrirEnlaceExterno(
    contexto: Context,
    uri: Uri,
    alFallar: () -> Unit
) {
    runCatching {
        val intento = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        contexto.startActivity(intento)
    }.onFailure {
        alFallar()
    }
}
