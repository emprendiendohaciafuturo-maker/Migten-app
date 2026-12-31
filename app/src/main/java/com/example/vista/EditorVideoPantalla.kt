package com.example.vista

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RotateRight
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
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private enum class HerramientaVideo {
    CORTAR,
    FORMATO,
    FILTROS
}

private enum class ProporcionVideo(val ratio: Float?, val etiquetaRes: Int) {
    ORIGINAL(null, R.string.video_editor_proporcion_original),
    CUADRADA(1f, R.string.editor_proporcion_cuadrada),
    CUATRO_TERCIOS(4f / 3f, R.string.editor_proporcion_4_3),
    DIECISEIS_NOVENOS(16f / 9f, R.string.editor_proporcion_16_9),
    NUEVE_DIECISEIS(9f / 16f, R.string.editor_proporcion_9_16)
}

private enum class FiltroVideo(val etiquetaRes: Int) {
    ORIGINAL(R.string.editor_efecto_original),
    BLANCO_Y_NEGRO(R.string.editor_efecto_bn),
    CONTRASTE(R.string.editor_efecto_contraste),
    CALIDO(R.string.editor_efecto_calido),
    FRIO(R.string.editor_efecto_frio)
}

@OptIn(UnstableApi::class)
@Composable
fun EditorVideoPantalla(
    uriVideo: Uri,
    alConfirmar: (Uri) -> Unit,
    alSubirOriginal: () -> Unit,
    alCancelar: () -> Unit,
    alMostrarError: (String) -> Unit
) {
    val contexto = LocalContext.current
    val mensajeErrorCargar = stringResource(R.string.video_editor_error_cargar)
    val mensajeErrorExportar = stringResource(R.string.video_editor_error_exportar)

    var cargandoMeta by remember(uriVideo) { mutableStateOf(true) }
    var duracionMs by remember(uriVideo) { mutableLongStateOf(0L) }
    var inicioMs by remember(uriVideo) { mutableLongStateOf(0L) }
    var finMs by remember(uriVideo) { mutableLongStateOf(0L) }
    var sliderInicioMs by remember(uriVideo) { mutableLongStateOf(0L) }
    var sliderFinMs by remember(uriVideo) { mutableLongStateOf(0L) }

    var herramienta by remember { mutableStateOf(HerramientaVideo.CORTAR) }
    var proporcion by remember { mutableStateOf(ProporcionVideo.ORIGINAL) }
    var rotacionGrados by remember { mutableIntStateOf(0) }
    var silenciarAudio by remember { mutableStateOf(false) }
    var filtro by remember { mutableStateOf(FiltroVideo.ORIGINAL) }

    var reproduciendo by remember { mutableStateOf(true) }
    var exportando by remember { mutableStateOf(false) }
    var progresoExport by remember { mutableIntStateOf(-1) }
    var errorExportacion by remember { mutableStateOf(false) }
    var transformerActivo by remember { mutableStateOf<Transformer?>(null) }
    var archivoSalidaActivo by remember { mutableStateOf<File?>(null) }

    val exoPlayer = remember(contexto) {
        ExoPlayer.Builder(contexto).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = true
        }
    }

    LaunchedEffect(uriVideo) {
        cargandoMeta = true
        val dur = withContext(Dispatchers.IO) {
            obtenerDuracionVideoMs(contexto, uriVideo)
        }
        if (dur > 0L) {
            duracionMs = dur
            inicioMs = 0L
            finMs = dur
            sliderInicioMs = 0L
            sliderFinMs = dur
        } else {
            alMostrarError(mensajeErrorCargar)
        }
        cargandoMeta = false
    }

    val listaEfectos = remember(proporcion, rotacionGrados, filtro) {
        construirEfectosVideo(proporcion, rotacionGrados, filtro)
    }

    LaunchedEffect(uriVideo, inicioMs, finMs, listaEfectos, cargandoMeta) {
        if (cargandoMeta) return@LaunchedEffect
        val item = construirMediaItemRecortado(uriVideo, inicioMs, finMs, duracionMs)
        exoPlayer.setVideoEffects(listaEfectos)
        exoPlayer.setMediaItem(item)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = reproduciendo
    }

    LaunchedEffect(silenciarAudio) {
        exoPlayer.volume = if (silenciarAudio) 0f else 1f
    }

    LaunchedEffect(reproduciendo, exportando) {
        exoPlayer.playWhenReady = reproduciendo && !exportando
    }

    // Monitorear progreso de exportación de Media3 Transformer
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
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!exportando) {
                    reproduciendo = isPlaying
                }
            }
        }
        exoPlayer.addListener(oyente)
        onDispose {
            exoPlayer.removeListener(oyente)
            exoPlayer.release()
            transformerActivo?.cancel()
            transformerActivo = null
        }
    }

    val cancelarExportacion: () -> Unit = {
        transformerActivo?.cancel()
        transformerActivo = null
        archivoSalidaActivo?.delete()
        archivoSalidaActivo = null
        exportando = false
        progresoExport = -1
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
            val editado = EditedMediaItem.Builder(mediaItem)
                .setRemoveAudio(silenciarAudio)
                .setEffects(Effects(emptyList(), listaEfectos))
                .build()

            val transformer = Transformer.Builder(contexto)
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
                        alMostrarError(mensajeErrorExportar)
                    }
                })
                .build()

            transformerActivo = transformer
            transformer.start(editado, archivo.absolutePath)
        }
    }

    BackHandler {
        if (exportando) {
            cancelarExportacion()
        } else {
            alCancelar()
        }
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
                        enabled = !cargandoMeta && !exportando,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("video_editor_usar")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.video_editor_usar))
                    }
                }

                // Vista previa de video con ExoPlayer + efectos en vivo
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (cargandoMeta) {
                        CircularProgressIndicator(color = Color.White)
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = false
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Banner de error con reintento o subir original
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
                            ) {
                                Text(stringResource(R.string.video_editor_reintentar))
                            }
                            TextButton(
                                onClick = alSubirOriginal,
                                modifier = Modifier.testTag("video_editor_subir_original")
                            ) {
                                Text(stringResource(R.string.video_editor_subir_original))
                            }
                        }
                    }
                }

                // Panel inferior de controles
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (herramienta) {
                            HerramientaVideo.CORTAR -> {
                                val maxDur = duracionMs.coerceAtLeast(1000L).toFloat()
                                val rangoActual = sliderInicioMs.toFloat().coerceIn(0f, maxDur)..sliderFinMs.toFloat().coerceIn(0f, maxDur)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${formatearTiempoMs(sliderInicioMs)} - ${formatearTiempoMs(sliderFinMs)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    IconButton(
                                        onClick = { reproduciendo = !reproduciendo },
                                        modifier = Modifier.testTag("video_editor_play_pause")
                                    ) {
                                        Icon(
                                            imageVector = if (reproduciendo) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                            contentDescription = stringResource(
                                                if (reproduciendo) R.string.video_editor_pausar
                                                else R.string.video_editor_reproducir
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
                                            if (fin - ini >= 1000L) {
                                                sliderInicioMs = ini
                                                sliderFinMs = fin
                                            }
                                        },
                                        onValueChangeFinished = {
                                            inicioMs = sliderInicioMs
                                            finMs = sliderFinMs
                                        },
                                        valueRange = 0f..maxDur,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("video_editor_rango_corte")
                                    )
                                }
                            }
                            HerramientaVideo.FORMATO -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ProporcionVideo.entries.forEach { opcion ->
                                        FilterChip(
                                            selected = proporcion == opcion,
                                            onClick = { proporcion = opcion },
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
                                        onClick = { rotacionGrados = (rotacionGrados + 90) % 360 },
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
                                        onClick = { silenciarAudio = !silenciarAudio },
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
                            }
                            HerramientaVideo.FILTROS -> {
                                Row(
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
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        }
                    }
                }
            }

            // Superposición de progreso de exportación con cancelación
            if (exportando) {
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
                                onClick = cancelarExportacion,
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

@OptIn(UnstableApi::class)
private fun construirEfectosVideo(
    proporcion: ProporcionVideo,
    rotacionGrados: Int,
    filtro: FiltroVideo
): List<Effect> {
    val efectos = mutableListOf<Effect>()
    if (rotacionGrados % 360 != 0) {
        efectos.add(
            ScaleAndRotateTransformation.Builder()
                .setRotationDegrees((360 - (rotacionGrados % 360)) % 360f)
                .build()
        )
    }
    proporcion.ratio?.let { ratio ->
        efectos.add(
            Presentation.createForAspectRatio(ratio, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
        )
    }
    when (filtro) {
        FiltroVideo.ORIGINAL -> Unit
        FiltroVideo.BLANCO_Y_NEGRO -> efectos.add(RgbFilter.createGrayscaleFilter())
        FiltroVideo.CONTRASTE -> efectos.add(Contrast(0.35f))
        FiltroVideo.CALIDO -> efectos.add(
            RgbAdjustment.Builder()
                .setRedScale(1.12f)
                .setGreenScale(1.02f)
                .setBlueScale(0.86f)
                .build()
        )
        FiltroVideo.FRIO -> efectos.add(
            RgbAdjustment.Builder()
                .setRedScale(0.88f)
                .setGreenScale(0.98f)
                .setBlueScale(1.14f)
                .build()
        )
    }
    return efectos
}

private fun construirMediaItemRecortado(
    uri: Uri,
    inicioMs: Long,
    finMs: Long,
    duracionTotalMs: Long
): MediaItem {
    val builder = MediaItem.Builder().setUri(uri)
    if (duracionTotalMs > 0L && (inicioMs > 0L || finMs < duracionTotalMs)) {
        builder.setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(inicioMs.coerceAtLeast(0L))
                .setEndPositionMs(finMs.coerceAtMost(duracionTotalMs))
                .build()
        )
    }
    return builder.build()
}

private fun obtenerDuracionVideoMs(contexto: android.content.Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(contexto, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Throwable) {
        0L
    } finally {
        runCatching { retriever.release() }
    }
}

internal fun formatearTiempoMs(ms: Long): String {
    val totalSeg = (ms.coerceAtLeast(0L)) / 1000L
    val min = totalSeg / 60L
    val seg = totalSeg % 60L
    return String.format(Locale.US, "%02d:%02d", min, seg)
}
