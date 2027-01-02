package com.example.vista

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.net.Uri
import android.os.Build
import android.view.TextureView
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.R
import com.example.datos.AlmacenPreferencias
import com.example.datos.PerfilCompresion
import com.example.datos.UtilidadMultimedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToLong

@OptIn(UnstableApi::class)
@Composable
fun EditorVideoPantalla(
    uriVideo: Uri,
    perfilInicial: PerfilCompresion = PerfilCompresion.EQUILIBRADO,
    alCambiarPerfil: (PerfilCompresion) -> Unit = {},
    alConfirmar: (Uri) -> Unit,
    alSubirOriginal: () -> Unit,
    alCancelar: () -> Unit,
    alMostrarError: (String) -> Unit
) {
    val contexto = LocalContext.current
    val densidad = LocalDensity.current
    val mensajeErrorCargar = stringResource(R.string.video_editor_error_cargar)
    val mensajeErrorExportar = stringResource(R.string.video_editor_error_exportar)

    var cargandoMeta by remember(uriVideo) { mutableStateOf(true) }
    var primerFrameListo by remember(uriVideo) { mutableStateOf(false) }
    var duracionMs by remember(uriVideo) { mutableLongStateOf(0L) }
    var pesoOriginalBytes by remember(uriVideo) { mutableLongStateOf(0L) }
    var perfilCompresion by remember(perfilInicial) { mutableStateOf(perfilInicial) }
    var videoAncho by remember(uriVideo) { mutableIntStateOf(0) }
    var videoAlto by remember(uriVideo) { mutableIntStateOf(0) }
    var inicioMs by remember(uriVideo) { mutableLongStateOf(0L) }
    var finMs by remember(uriVideo) { mutableLongStateOf(0L) }
    var sliderInicioMs by remember(uriVideo) { mutableLongStateOf(0L) }
    var sliderFinMs by remember(uriVideo) { mutableLongStateOf(0L) }
    var posicionActualMs by remember(uriVideo) { mutableLongStateOf(0L) }

    var herramienta by remember { mutableStateOf(HerramientaVideo.CORTAR) }
    var proporcion by remember { mutableStateOf(ProporcionVideo.ORIGINAL) }
    var rotacionGrados by remember { mutableIntStateOf(0) }
    var silenciarAudio by remember { mutableStateOf(false) }
    var filtro by remember { mutableStateOf(FiltroVideo.ORIGINAL) }

    var textos by remember(uriVideo) { mutableStateOf<List<TextoVideo>>(emptyList()) }
    var textoSeleccionadoId by remember(uriVideo) { mutableStateOf<Int?>(null) }
    var siguienteIdTexto by remember(uriVideo) { mutableIntStateOf(1) }

    var reproduciendo by remember { mutableStateOf(true) }
    var exportando by remember { mutableStateOf(false) }
    var progresoExport by remember { mutableIntStateOf(-1) }
    var errorExportacion by remember { mutableStateOf(false) }
    var errorReproduccion by remember { mutableStateOf(false) }
    var transformerActivo by remember { mutableStateOf<Transformer?>(null) }
    var archivoSalidaActivo by remember { mutableStateOf<File?>(null) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    val exoPlayer = remember(contexto) {
        ExoPlayer.Builder(contexto).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = true
        }
    }

    LaunchedEffect(uriVideo) {
        cargandoMeta = true
        errorReproduccion = false
        primerFrameListo = false
        val (meta, peso) = withContext(Dispatchers.IO) {
            obtenerMetadatosVideo(contexto, uriVideo) to UtilidadMultimedia.obtenerTamanoArchivoBytes(contexto, uriVideo)
        }
        pesoOriginalBytes = peso
        if (meta.duracionMs > 0L) {
            duracionMs = meta.duracionMs
            inicioMs = 0L
            finMs = meta.duracionMs
            sliderInicioMs = 0L
            sliderFinMs = meta.duracionMs
        }
        if (meta.ancho > 0 && meta.alto > 0) {
            val rotado = meta.rotacionMeta % 180 != 0
            videoAncho = if (rotado) meta.alto else meta.ancho
            videoAlto = if (rotado) meta.ancho else meta.alto
        }
        cargandoMeta = false
    }

    LaunchedEffect(uriVideo) {
        exoPlayer.setMediaItem(MediaItem.fromUri(uriVideo))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(silenciarAudio) {
        exoPlayer.volume = if (silenciarAudio) 0f else 1f
    }

    LaunchedEffect(reproduciendo, exportando) {
        exoPlayer.playWhenReady = reproduciendo && !exportando
    }

    // Bucle suave dentro del recorte [inicioMs, finMs] y sincronía de textos en vivo
    LaunchedEffect(inicioMs, finMs, duracionMs, exportando, exoPlayer) {
        while (!exportando) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            posicionActualMs = pos
            if (duracionMs > 0L && finMs > inicioMs) {
                if (pos < inicioMs - 80L || pos >= finMs) {
                    exoPlayer.seekTo(inicioMs)
                    posicionActualMs = inicioMs
                }
            }
            delay(100)
        }
    }

    LaunchedEffect(exportando, transformerActivo) {
        val transformer = transformerActivo ?: return@LaunchedEffect
        val titular = ProgressHolder()
        while (exportando) {
            val estado = transformer.getProgress(titular)
            progresoExport = if (estado == Transformer.PROGRESS_STATE_AVAILABLE) {
                titular.progress.coerceIn(0, 100)
            } else {
                -1
            }
            delay(200)
        }
    }

    DisposableEffect(exoPlayer) {
        val oyente = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                primerFrameListo = true
                errorReproduccion = false
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val rotado = videoSize.unappliedRotationDegrees % 180 != 0
                    videoAncho = if (rotado) videoSize.height else videoSize.width
                    videoAlto = if (rotado) videoSize.width else videoSize.height
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && duracionMs <= 0L) {
                    val d = exoPlayer.duration
                    if (d > 0L) {
                        duracionMs = d
                        inicioMs = 0L
                        finMs = d
                        sliderInicioMs = 0L
                        sliderFinMs = d
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!exportando) {
                    reproduciendo = isPlaying
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                errorReproduccion = true
                alMostrarError(mensajeErrorCargar)
            }
        }
        exoPlayer.addListener(oyente)
        onDispose {
            exoPlayer.removeListener(oyente)
            textureViewRef?.let { exoPlayer.clearVideoTextureView(it) }
            exoPlayer.release()
            transformerActivo?.cancel()
            transformerActivo = null
        }
    }

    val colorMatrixFiltro = remember(filtro) { crearColorMatrixFiltroVideo(filtro) }
    val textosRef = rememberUpdatedState(textos)
    val seleccionadoIdRef = rememberUpdatedState(textoSeleccionadoId)
    val herramientaRef = rememberUpdatedState(herramienta)
    val posicionActualRef = rememberUpdatedState(posicionActualMs)
    val textoPorDefecto = stringResource(R.string.video_texto_por_defecto)

    val actualizarTextoSeleccionado: ((TextoVideo) -> TextoVideo) -> Unit = { transform ->
        val idSel = textoSeleccionadoId
        if (idSel != null) {
            textos = textos.map { if (it.id == idSel) transform(it) else it }
        }
    }

    val cancelarExportacion: () -> Unit = {
        transformerActivo?.cancel()
        transformerActivo = null
        archivoSalidaActivo?.delete()
        archivoSalidaActivo = null
        exportando = false
        progresoExport = -1
        exoPlayer.playWhenReady = reproduciendo
    }

    val iniciarExportacion: () -> Unit = {
        if (!exportando) {
            errorExportacion = false
            exportando = true
            progresoExport = 0
            exoPlayer.pause()

            val carpeta = File(contexto.cacheDir, "fotos_camara").apply { mkdirs() }
            val archivo = File.createTempFile("video_editado_", ".mp4", carpeta)
            archivoSalidaActivo = archivo

            val mediaItem = construirMediaItemRecortado(uriVideo, inicioMs, finMs, duracionMs)
            val efectosExport = construirEfectosVideo(
                proporcion = proporcion,
                rotacionGrados = rotacionGrados,
                filtro = filtro,
                textos = textos,
                inicioTrimMs = inicioMs
            )
            val editado = EditedMediaItem.Builder(mediaItem)
                .setRemoveAudio(silenciarAudio)
                .setEffects(Effects(emptyList(), efectosExport))
                .build()

            val encoderFactory = DefaultEncoderFactory.Builder(contexto)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder()
                        .setBitrate(perfilCompresion.bitrateVideoMaxBps)
                        .setiFrameIntervalSeconds(2f)
                        .build()
                )
                .setRequestedAudioEncoderSettings(
                    AudioEncoderSettings.Builder()
                        .setBitrate(perfilCompresion.bitrateAudioBps)
                        .build()
                )
                .setEnableFallback(true)
                .build()

            val transformer = Transformer.Builder(contexto)
                .setEncoderFactory(encoderFactory)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        transformerActivo = null
                        exportando = false
                        progresoExport = 100
                        val uriFinal = FileProvider.getUriForFile(
                            contexto,
                            "${contexto.packageName}.proveedor_archivos",
                            archivo
                        )
                        alConfirmar(uriFinal)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        transformerActivo = null
                        archivo.delete()
                        archivoSalidaActivo = null
                        exportando = false
                        progresoExport = -1
                        errorExportacion = true
                        exoPlayer.playWhenReady = reproduciendo
                        alMostrarError(mensajeErrorExportar)
                    }
                })
                .build()

            transformerActivo = transformer
            transformer.start(editado, archivo.absolutePath)
        }
    }

    BackHandler {
        if (exportando) cancelarExportacion() else alCancelar()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("editor_video_pantalla"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Barra superior
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = alCancelar,
                        enabled = !exportando,
                        modifier = Modifier.testTag("video_editor_cancelar")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.editor_cancelar),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Text(
                        text = stringResource(R.string.video_editor_titulo),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Button(
                        onClick = iniciarExportacion,
                        enabled = !exportando && !errorReproduccion,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("video_editor_usar")
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.video_editor_usar))
                    }
                }

                // Área principal: vista previa fija (>= 50%) y panel inferior acotado (<= 50%) con scroll interno
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val altoDisponibleDp = maxHeight.value
                    val maxPanelInferiorDp = calcularAltoMaximoPanelInferiorDp(altoDisponibleDp).dp

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Vista previa TextureView + capa de textos temporizados
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(Color.Black)
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                    val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val ratioVideoOriginal = if (videoAncho > 0 && videoAlto > 0) {
                        videoAncho.toFloat() / videoAlto.toFloat()
                    } else {
                        16f / 9f
                    }
                    val geometria = remember(maxW, maxH, ratioVideoOriginal, rotacionGrados, proporcion.ratio) {
                        calcularGeometriaPreviewVideo(
                            maxW = maxW,
                            maxH = maxH,
                            ratioVideoSinRotar = ratioVideoOriginal,
                            rotacionGrados = rotacionGrados,
                            ratioRecorte = proporcion.ratio
                        )
                    }

                    val frameWDp = with(densidad) { geometria.frameW.toDp() }
                    val frameHDp = with(densidad) { geometria.frameH.toDp() }
                    val drawWDp = with(densidad) { geometria.drawW.toDp() }
                    val drawHDp = with(densidad) { geometria.drawH.toDp() }

                    Box(
                        modifier = Modifier
                            .size(width = frameWDp, height = frameHDp)
                            .clipToBounds()
                            .pointerInput(geometria.frameW, geometria.frameH) {
                                detectTapGestures { punto ->
                                    val visibles = textosRef.value.filter {
                                        MotorEditorVideo.estaTextoVisible(it, posicionActualRef.value)
                                    }
                                    val elegido = MotorEditorVideo.encontrarTextoVideoEnPunto(
                                        textos = visibles,
                                        px = punto.x,
                                        py = punto.y,
                                        ancho = geometria.frameW,
                                        alto = geometria.frameH
                                    ) ?: if (herramientaRef.value == HerramientaVideo.TEXTO) {
                                        val sel = textosRef.value.firstOrNull { it.id == seleccionadoIdRef.value }
                                        if (sel != null) {
                                            MotorEditorVideo.encontrarTextoVideoEnPunto(
                                                textos = listOf(sel),
                                                px = punto.x,
                                                py = punto.y,
                                                ancho = geometria.frameW,
                                                alto = geometria.frameH
                                            )
                                        } else null
                                    } else null
                                    if (elegido != null) {
                                        textoSeleccionadoId = elegido.id
                                        herramienta = HerramientaVideo.TEXTO
                                    }
                                }
                            }
                            .pointerInput(geometria.frameW, geometria.frameH) {
                                detectDragGestures { cambio, arrastre ->
                                    if (herramientaRef.value != HerramientaVideo.TEXTO) return@detectDragGestures
                                    val idSel = seleccionadoIdRef.value ?: return@detectDragGestures
                                    val capa = textosRef.value.firstOrNull { it.id == idSel } ?: return@detectDragGestures
                                    if (capa.texto.isBlank()) return@detectDragGestures
                                    cambio.consume()
                                    val dx = arrastre.x / geometria.frameW.coerceAtLeast(1f)
                                    val dy = arrastre.y / geometria.frameH.coerceAtLeast(1f)
                                    textos = textosRef.value.map { item ->
                                        if (item.id == idSel) {
                                            item.copy(
                                                centroX = (item.centroX + dx).coerceIn(0.05f, 0.95f),
                                                centroY = (item.centroY + dy).coerceIn(0.05f, 0.95f)
                                            )
                                        } else {
                                            item
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                TextureView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    textureViewRef = this
                                    exoPlayer.setVideoTextureView(this)
                                }
                            },
                            update = { view ->
                                if (textureViewRef !== view) {
                                    textureViewRef = view
                                    exoPlayer.setVideoTextureView(view)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    aplicarFiltroRenderEffect(view, colorMatrixFiltro)
                                }
                            },
                            onRelease = { view ->
                                exoPlayer.clearVideoTextureView(view)
                                if (textureViewRef === view) textureViewRef = null
                            },
                            modifier = Modifier
                                .requiredSize(width = drawWDp, height = drawHDp)
                                .graphicsLayer { rotationZ = rotacionGrados.toFloat() }
                        )

                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && filtro != FiltroVideo.ORIGINAL) {
                            val colorRespaldo = when (filtro) {
                                FiltroVideo.BLANCO_Y_NEGRO -> Color(0x66808080)
                                FiltroVideo.CONTRASTE -> Color(0x28000000)
                                FiltroVideo.CALIDO -> Color(0x33FF9800)
                                FiltroVideo.FRIO -> Color(0x332196F3)
                                FiltroVideo.ORIGINAL -> Color.Transparent
                            }
                            Box(modifier = Modifier.fillMaxSize().background(colorRespaldo))
                        }

                        // Textos en vivo sobre el marco recortado exacto
                        val visiblesAhora = remember(textos, posicionActualMs) {
                            textos.filter { MotorEditorVideo.estaTextoVisible(it, posicionActualMs) }
                        }
                        val textoSeleccionado = remember(textos, textoSeleccionadoId) {
                            textos.firstOrNull { it.id == textoSeleccionadoId }
                        }
                        val seleccionadoFueraRango = herramienta == HerramientaVideo.TEXTO &&
                            textoSeleccionado != null &&
                            textoSeleccionado.texto.isNotBlank() &&
                            !MotorEditorVideo.estaTextoVisible(textoSeleccionado, posicionActualMs)

                        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                            drawIntoCanvas { canvas ->
                                MotorEditorVideo.renderizarTextosVideoEnCanvas(
                                    canvas = canvas.nativeCanvas,
                                    ancho = size.width,
                                    alto = size.height,
                                    textos = visiblesAhora,
                                    alfa = 255
                                )
                                if (seleccionadoFueraRango && textoSeleccionado != null) {
                                    MotorEditorVideo.renderizarTextosVideoEnCanvas(
                                        canvas = canvas.nativeCanvas,
                                        ancho = size.width,
                                        alto = size.height,
                                        textos = listOf(textoSeleccionado),
                                        alfa = 125
                                    )
                                }
                            }
                            if (herramienta == HerramientaVideo.TEXTO && textoSeleccionado != null && textoSeleccionado.texto.isNotBlank()) {
                                MotorEditorVideo.calcularCajaTextoNormalizada(
                                    textoSeleccionado, size.width, size.height
                                )?.let { r ->
                                    drawRect(
                                        color = Color.White.copy(alpha = 0.9f),
                                        topLeft = Offset(r.left, r.top),
                                        size = Size(r.width(), r.height()),
                                        style = Stroke(
                                            width = 1.5.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if ((cargandoMeta || !primerFrameListo) && !errorReproduccion) {
                        CircularProgressIndicator(color = Color.White)
                    }

                    val etiquetaAjustes = buildList {
                        if (proporcion != ProporcionVideo.ORIGINAL) add(stringResource(proporcion.etiquetaRes))
                        if (rotacionGrados % 360 != 0) add("${((rotacionGrados % 360) + 360) % 360}°")
                        if (filtro != FiltroVideo.ORIGINAL) add(stringResource(filtro.etiquetaRes))
                        if (silenciarAudio) add(stringResource(R.string.video_editor_silenciar))
                        val cantTextos = textos.count { it.texto.isNotBlank() }
                        if (cantTextos > 0) add("$cantTextos ${stringResource(R.string.editor_tab_texto)}")
                    }.joinToString(" · ")

                    val etiquetaSuperior = if (herramienta == HerramientaVideo.TEXTO) {
                        stringResource(R.string.editor_pista_texto)
                    } else {
                        etiquetaAjustes
                    }

                    if (etiquetaSuperior.isNotEmpty()) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 6.dp)
                        ) {
                            Text(
                                text = etiquetaSuperior,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (errorReproduccion) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = mensajeErrorCargar,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = alSubirOriginal,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White)
                            ) {
                                Text(stringResource(R.string.video_editor_subir_original), color = Color.White)
                            }
                        }
                    }
                }

                if (errorExportacion && !exportando) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.video_editor_error_exportar),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = iniciarExportacion,
                                modifier = Modifier.testTag("video_editor_reintentar")
                            ) { Text(stringResource(R.string.video_editor_reintentar)) }
                            TextButton(
                                onClick = alSubirOriginal,
                                modifier = Modifier.testTag("video_editor_subir_original")
                            ) { Text(stringResource(R.string.video_editor_subir_original)) }
                        }
                    }
                }

                        // Panel inferior acotado al 50% del área útil; contenido con scroll y pestañas fijas
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxPanelInferiorDp)
                                .testTag("video_editor_panel_inferior"),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    when (herramienta) {
                                        HerramientaVideo.CORTAR -> PanelCortarVideo(
                                            duracionMs = duracionMs,
                                            sliderInicioMs = sliderInicioMs,
                                            sliderFinMs = sliderFinMs,
                                            posicionActualMs = posicionActualMs,
                                            reproduciendo = reproduciendo,
                                            alAlternarPlay = { reproduciendo = !reproduciendo },
                                            alCambiarRango = { ini, fin ->
                                                sliderInicioMs = ini
                                                sliderFinMs = fin
                                            },
                                            alFinalizarRango = {
                                                inicioMs = sliderInicioMs
                                                finMs = sliderFinMs
                                                exoPlayer.seekTo(sliderInicioMs)
                                                posicionActualMs = sliderInicioMs
                                            }
                                        )
                                        HerramientaVideo.FORMATO -> PanelFormatoVideo(
                                            proporcion = proporcion,
                                            silenciarAudio = silenciarAudio,
                                            perfilCompresion = perfilCompresion,
                                            duracionRecorteMs = (finMs - inicioMs).coerceAtLeast(if (duracionMs > 0L) duracionMs else 0L),
                                            pesoOriginalBytes = pesoOriginalBytes,
                                            alElegirProporcion = { proporcion = it },
                                            alRotar = { rotacionGrados = (rotacionGrados + 90) % 360 },
                                            alAlternarSilencio = { silenciarAudio = !silenciarAudio },
                                            alElegirPerfil = { nuevo ->
                                                perfilCompresion = nuevo
                                                alCambiarPerfil(nuevo)
                                            }
                                        )
                                        HerramientaVideo.FILTROS -> Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FiltroVideo.entries.forEach { opcion ->
                                                FilterChip(
                                                    selected = filtro == opcion,
                                                    onClick = { filtro = opcion },
                                                    label = { Text(stringResource(opcion.etiquetaRes)) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                                    ),
                                                    modifier = Modifier.testTag("video_filtro_${opcion.name.lowercase()}")
                                                )
                                            }
                                        }
                                        HerramientaVideo.TEXTO -> PanelTextoVideo(
                                            textos = textos,
                                            textoSeleccionadoId = textoSeleccionadoId,
                                            inicioTotalMs = inicioMs,
                                            finTotalMs = max(inicioMs + 1000L, if (finMs > inicioMs) finMs else duracionMs),
                                            posicionActualMs = posicionActualMs,
                                            reproduciendo = reproduciendo,
                                            alAlternarPlay = { reproduciendo = !reproduciendo },
                                            alBuscarTiempo = { destinoMs ->
                                                val clamped = destinoMs.coerceIn(
                                                    inicioMs.coerceAtLeast(0L),
                                                    max(inicioMs, if (finMs > inicioMs) finMs else duracionMs)
                                                )
                                                exoPlayer.seekTo(clamped)
                                                posicionActualMs = clamped
                                            },
                                            alAgregar = {
                                                val limiteFin = max(inicioMs + 1000L, if (finMs > inicioMs) finMs else duracionMs)
                                                val nuevo = MotorEditorVideo.crearTextoVideoInicial(
                                                    id = siguienteIdTexto,
                                                    posicionActualMs = posicionActualMs,
                                                    inicioPermitidoMs = inicioMs,
                                                    finPermitidoMs = limiteFin,
                                                    duracionTotalMs = max(duracionMs, limiteFin),
                                                    indiceExistente = textos.size,
                                                    textoInicial = textoPorDefecto
                                                )
                                                siguienteIdTexto++
                                                textos = textos + nuevo
                                                textoSeleccionadoId = nuevo.id
                                                exoPlayer.seekTo(nuevo.inicioMs)
                                                posicionActualMs = nuevo.inicioMs
                                            },
                                            alSeleccionar = { id ->
                                                textoSeleccionadoId = id
                                                textos.firstOrNull { it.id == id }?.let { sel ->
                                                    exoPlayer.seekTo(sel.inicioMs)
                                                    posicionActualMs = sel.inicioMs
                                                }
                                            },
                                            alCambiarTexto = { nuevo ->
                                                actualizarTextoSeleccionado { it.copy(texto = nuevo) }
                                            },
                                            alCambiarColor = { color ->
                                                actualizarTextoSeleccionado { it.copy(colorArgb = color) }
                                            },
                                            alCambiarEscala = { escala ->
                                                actualizarTextoSeleccionado { it.copy(escala = escala) }
                                            },
                                            alActualizarRango = { id, ini, fin ->
                                                textos = textos.map { if (it.id == id) it.copy(inicioMs = ini, finMs = fin) else it }
                                            },
                                            alQuitar = {
                                                val idSel = textoSeleccionadoId
                                                val restantes = textos.filterNot { it.id == idSel }
                                                textos = restantes
                                                textoSeleccionadoId = restantes.lastOrNull()?.id
                                            }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    TabVideo(
                                        icono = Icons.Outlined.ContentCut,
                                        etiqueta = stringResource(R.string.video_editor_tab_cortar),
                                        seleccionado = herramienta == HerramientaVideo.CORTAR,
                                        etiquetaPrueba = "video_tab_cortar",
                                        modifier = Modifier.weight(1f),
                                        alPulsar = { herramienta = HerramientaVideo.CORTAR }
                                    )
                                    TabVideo(
                                        icono = Icons.Outlined.AspectRatio,
                                        etiqueta = stringResource(R.string.video_editor_tab_formato),
                                        seleccionado = herramienta == HerramientaVideo.FORMATO,
                                        etiquetaPrueba = "video_tab_formato",
                                        modifier = Modifier.weight(1f),
                                        alPulsar = { herramienta = HerramientaVideo.FORMATO }
                                    )
                                    TabVideo(
                                        icono = Icons.Outlined.AutoAwesome,
                                        etiqueta = stringResource(R.string.video_editor_tab_filtros),
                                        seleccionado = herramienta == HerramientaVideo.FILTROS,
                                        etiquetaPrueba = "video_tab_filtros",
                                        modifier = Modifier.weight(1f),
                                        alPulsar = { herramienta = HerramientaVideo.FILTROS }
                                    )
                                    TabVideo(
                                        icono = Icons.Outlined.TextFields,
                                        etiqueta = stringResource(R.string.editor_tab_texto),
                                        seleccionado = herramienta == HerramientaVideo.TEXTO,
                                        etiquetaPrueba = "video_tab_texto",
                                        modifier = Modifier.weight(1f),
                                        alPulsar = { herramienta = HerramientaVideo.TEXTO }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (exportando) {
                OverlayExportandoVideo(
                    progresoExport = progresoExport,
                    alCancelar = cancelarExportacion
                )
            }
        }
    }
}

@Composable
private fun PanelCortarVideo(
    duracionMs: Long,
    sliderInicioMs: Long,
    sliderFinMs: Long,
    posicionActualMs: Long,
    reproduciendo: Boolean,
    alAlternarPlay: () -> Unit,
    alCambiarRango: (Long, Long) -> Unit,
    alFinalizarRango: () -> Unit
) {
    val maxDur = duracionMs.coerceAtLeast(1000L).toFloat()
    val rangoActual = sliderInicioMs.toFloat().coerceIn(0f, maxDur)..sliderFinMs.toFloat().coerceIn(0f, maxDur)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${formatearTiempoMs(sliderInicioMs)} - ${formatearTiempoMs(sliderFinMs)} (${formatearTiempoMs(posicionActualMs)})",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        IconButton(
            onClick = alAlternarPlay,
            modifier = Modifier.testTag("video_editor_play_pause")
        ) {
            Icon(
                imageVector = if (reproduciendo) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = stringResource(
                    if (reproduciendo) R.string.video_editor_pausar else R.string.video_editor_reproducir
                )
            )
        }
    }
    if (duracionMs > 1000L) {
        RangeSlider(
            value = rangoActual,
            onValueChange = { nuevo ->
                val ini = nuevo.start.toLong().coerceAtLeast(0L)
                val fin = nuevo.endInclusive.toLong().coerceAtMost(duracionMs)
                if (fin - ini >= 1000L) alCambiarRango(ini, fin)
            },
            onValueChangeFinished = alFinalizarRango,
            valueRange = 0f..maxDur,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("video_editor_rango_corte")
        )
    }
}

@Composable
private fun PanelFormatoVideo(
    proporcion: ProporcionVideo,
    silenciarAudio: Boolean,
    perfilCompresion: PerfilCompresion,
    duracionRecorteMs: Long,
    pesoOriginalBytes: Long,
    alElegirProporcion: (ProporcionVideo) -> Unit,
    alRotar: () -> Unit,
    alAlternarSilencio: () -> Unit,
    alElegirPerfil: (PerfilCompresion) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ProporcionVideo.entries.forEach { opcion ->
            FilterChip(
                selected = proporcion == opcion,
                onClick = { alElegirProporcion(opcion) },
                label = { Text(stringResource(opcion.etiquetaRes)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("video_ratio_${opcion.name.lowercase()}")
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = alRotar,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("video_editor_rotar")
        ) {
            Icon(Icons.Outlined.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.video_editor_rotar))
        }
        FilterChip(
            selected = silenciarAudio,
            onClick = alAlternarSilencio,
            label = { Text(stringResource(R.string.video_editor_silenciar)) },
            leadingIcon = {
                Icon(
                    imageVector = if (silenciarAudio) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.testTag("video_editor_silenciar")
        )
    }
    if (duracionRecorteMs > 0L) {
        val estimado = AlmacenPreferencias.estimarPesoVideoBytes(
            duracionMs = duracionRecorteMs,
            bitrateVideoBps = perfilCompresion.bitrateVideoMaxBps,
            bitrateAudioBps = if (silenciarAudio) 0 else perfilCompresion.bitrateAudioBps
        )
        Text(
            text = if (pesoOriginalBytes > 0L) {
                stringResource(
                    R.string.compresion_peso_original_estimado,
                    AlmacenPreferencias.formatearPesoBytes(pesoOriginalBytes),
                    AlmacenPreferencias.formatearPesoBytes(estimado)
                )
            } else {
                stringResource(
                    R.string.compresion_peso_estimado,
                    AlmacenPreferencias.formatearPesoBytes(estimado)
                )
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    SelectorPerfilCompresion(
        seleccionado = perfilCompresion,
        alElegir = alElegirPerfil
    )
}

@Composable
private fun PanelTextoVideo(
    textos: List<TextoVideo>,
    textoSeleccionadoId: Int?,
    inicioTotalMs: Long,
    finTotalMs: Long,
    posicionActualMs: Long,
    reproduciendo: Boolean,
    alAlternarPlay: () -> Unit,
    alBuscarTiempo: (Long) -> Unit,
    alAgregar: () -> Unit,
    alSeleccionar: (Int) -> Unit,
    alCambiarTexto: (String) -> Unit,
    alCambiarColor: (Int) -> Unit,
    alCambiarEscala: (Float) -> Unit,
    alActualizarRango: (id: Int, nuevoInicioMs: Long, nuevoFinMs: Long) -> Unit,
    alQuitar: () -> Unit
) {
    val sel = textos.firstOrNull { it.id == textoSeleccionadoId }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = alAgregar,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("video_texto_agregar")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.video_texto_agregar_en, formatearTiempoMs(posicionActualMs)))
            }
            IconButton(
                onClick = alAlternarPlay,
                modifier = Modifier.testTag("video_texto_play_pause")
            ) {
                Icon(
                    imageVector = if (reproduciendo) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = stringResource(
                        if (reproduciendo) R.string.video_editor_pausar else R.string.video_editor_reproducir
                    )
                )
            }
        }

        LineaTiempoTexto(
            textos = textos,
            textoSeleccionadoId = textoSeleccionadoId,
            inicioTotalMs = inicioTotalMs,
            finTotalMs = finTotalMs,
            posicionActualMs = posicionActualMs,
            alBuscarTiempo = alBuscarTiempo,
            alSeleccionarTexto = alSeleccionar,
            alActualizarRango = alActualizarRango
        )

        if (sel == null) {
            Text(
                text = stringResource(R.string.video_texto_lista_vacia),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val durSeg = ((sel.finMs - sel.inicioMs).coerceAtLeast(0L) / 1000.0).roundToLong().coerceAtLeast(1L)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(
                        R.string.video_texto_tiempo,
                        formatearTiempoMs(sel.inicioMs),
                        formatearTiempoMs(sel.finMs),
                        durSeg
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (sel.texto.isNotBlank() && !MotorEditorVideo.estaTextoVisible(sel, posicionActualMs)) {
                    Text(
                        text = stringResource(R.string.video_texto_fuera_rango),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedTextField(
                value = sel.texto,
                onValueChange = alCambiarTexto,
                placeholder = { Text(stringResource(R.string.video_texto_pista)) },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_texto_campo")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    MotorEditorImagen.paletaColoresArgb.forEach { colorArgb ->
                        val activo = sel.colorArgb == colorArgb
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { alCambiarColor(colorArgb) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (activo) 28.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorArgb))
                                    .border(
                                        width = if (activo) 2.5.dp else 1.dp,
                                        color = if (activo) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
                TextButton(
                    onClick = alQuitar,
                    modifier = Modifier.testTag("video_texto_quitar")
                ) {
                    Text(stringResource(R.string.video_texto_quitar))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.editor_texto_tamano),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Slider(
                    value = sel.escala,
                    onValueChange = alCambiarEscala,
                    valueRange = 0.6f..2.2f,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun OverlayExportandoVideo(
    progresoExport: Int,
    alCancelar: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .testTag("video_editor_overlay_exportando"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (progresoExport in 0..100) {
                        stringResource(R.string.video_editor_exportando, progresoExport)
                    } else {
                        stringResource(R.string.video_editor_exportando_indet)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                if (progresoExport in 0..100) {
                    LinearProgressIndicator(
                        progress = { progresoExport / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                OutlinedButton(
                    onClick = alCancelar,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("video_editor_cancelar_exportacion")
                ) {
                    Text(stringResource(R.string.video_editor_cancelar_exportacion))
                }
            }
        }
    }
}

@Composable
private fun TabVideo(
    icono: ImageVector,
    etiqueta: String,
    seleccionado: Boolean,
    etiquetaPrueba: String,
    modifier: Modifier = Modifier,
    alPulsar: () -> Unit
) {
    val fondo = if (seleccionado) MaterialTheme.colorScheme.primary else Color.Transparent
    val tinta = if (seleccionado) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = alPulsar,
        shape = RoundedCornerShape(12.dp),
        color = fondo,
        modifier = modifier
            .height(48.dp)
            .testTag(etiquetaPrueba)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icono, contentDescription = etiqueta, tint = tinta, modifier = Modifier.size(18.dp))
            Text(text = etiqueta, style = MaterialTheme.typography.labelSmall, color = tinta)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun aplicarFiltroRenderEffect(view: TextureView, matriz: ColorMatrix?) {
    val efecto = matriz?.let {
        RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(it))
    }
    view.setRenderEffect(efecto)
}

internal const val FRACCION_MAX_PANEL_VIDEO = 0.5f

/**
 * Calcula el alto máximo permitido para el panel inferior del editor de video
 * asegurando que la vista previa superior conserve siempre al menos el 50% disponible.
 */
internal fun calcularAltoMaximoPanelInferiorDp(altoDisponibleDp: Float): Float {
    if (altoDisponibleDp <= 0f) return 0f
    return altoDisponibleDp * FRACCION_MAX_PANEL_VIDEO
}
