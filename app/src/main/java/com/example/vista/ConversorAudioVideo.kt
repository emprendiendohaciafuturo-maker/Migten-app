package com.example.vista

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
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
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

const val ANCHO_AUDIO_VIDEO = 848
const val ALTO_AUDIO_VIDEO = 480
const val FPS_AUDIO_VIDEO = 30

object MotorAudioVideo {

    /**
     * Calcula alturas normalizadas [0.1..1.0] de barras de ecualizador simétricas
     * de forma determinista a partir del tiempo de reproducción en segundos.
     */
    fun calcularBarrasEcualizador(tiempoSeg: Float, cantidad: Int = 20): List<Float> {
        val total = cantidad.coerceAtLeast(2)
        val t = tiempoSeg.takeIf { it.isFinite() && it >= 0f } ?: 0f
        val mitad = (total - 1) / 2f
        return List(total) { idx ->
            val distCentro = abs(idx - mitad) / max(1f, mitad)
            val envolvente = (1f - distCentro * 0.55f).coerceIn(0.35f, 1f)
            val fase = idx * 0.65f
            val onda1 = 0.5f + 0.5f * sin((t * 5.2f) + fase).toFloat()
            val onda2 = 0.5f + 0.5f * sin((t * 2.7f) - fase * 1.4f).toFloat()
            val valor = (0.14f + (0.62f * onda1 + 0.24f * onda2) * envolvente)
            valor.coerceIn(0.1f, 1f)
        }
    }

    /**
     * Devuelve pares (radioNormalizado, alfa) en [0..1] para ondas concéntricas suaves.
     */
    fun calcularOndas(tiempoSeg: Float, cantidad: Int = 3): List<Pair<Float, Float>> {
        val total = cantidad.coerceAtLeast(1)
        val t = tiempoSeg.takeIf { it.isFinite() && it >= 0f } ?: 0f
        val ciclo = 2.8f
        return List(total) { idx ->
            val fase = ((t / ciclo) + (idx.toFloat() / total.toFloat())) % 1f
            val radioNorm = (0.15f + fase * 0.85f).coerceIn(0f, 1f)
            val alfa = ((1f - fase) * 0.42f).coerceIn(0f, 1f)
            radioNorm to alfa
        }
    }

    /**
     * Dibuja el fotograma 16:9 monocromático sobre fondo negro puro con ondas,
     * barras de ecualizador, logo de Migten e ícono de música.
     */
    fun dibujarVisualAudioVideo(
        canvas: Canvas,
        ancho: Float,
        alto: Float,
        tiempoSeg: Float,
        logoBitmap: Bitmap?
    ) {
        canvas.drawColor(AndroidColor.BLACK)

        val cx = ancho / 2f
        val cy = alto / 2f
        val ref = minOf(ancho, alto)

        // Ondas concéntricas suaves en blanco/gris
        val radioMinOnda = ref * 0.16f
        val radioMaxOnda = ref * 0.56f
        val pincelOnda = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (ref * 0.0045f).coerceAtLeast(1.5f)
        }
        calcularOndas(tiempoSeg, cantidad = 3).forEach { (radioNorm, alfa) ->
            val r = radioMinOnda + (radioMaxOnda - radioMinOnda) * radioNorm
            pincelOnda.color = AndroidColor.argb((alfa * 255f).toInt().coerceIn(0, 255), 255, 255, 255)
            canvas.drawCircle(cx, cy, r, pincelOnda)
        }

        // Barras de ecualizador simétricas a ambos lados del logo
        val barrasPorLado = 10
        val alturas = calcularBarrasEcualizador(tiempoSeg, cantidad = barrasPorLado * 2)
        val tamLogo = ref * 0.25f
        val gapLogo = ref * 0.065f
        val anchoBarra = ref * 0.016f
        val espacioBarra = ref * 0.018f
        val alturaMaxBarra = ref * 0.26f
        val pincelBarra = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        // Lado izquierdo
        for (i in 0 until barrasPorLado) {
            val h = alturaMaxBarra * alturas[i]
            val dist = (barrasPorLado - 1 - i)
            val xCentro = cx - tamLogo / 2f - gapLogo - dist * (anchoBarra + espacioBarra) - anchoBarra / 2f
            val tono = (175 + (alturas[i] * 80f).toInt()).coerceIn(140, 255)
            pincelBarra.color = AndroidColor.argb(235, tono, tono, tono)
            val rect = RectF(xCentro - anchoBarra / 2f, cy - h / 2f, xCentro + anchoBarra / 2f, cy + h / 2f)
            canvas.drawRoundRect(rect, anchoBarra / 2f, anchoBarra / 2f, pincelBarra)
        }

        // Lado derecho
        for (i in 0 until barrasPorLado) {
            val h = alturaMaxBarra * alturas[barrasPorLado + i]
            val xCentro = cx + tamLogo / 2f + gapLogo + i * (anchoBarra + espacioBarra) + anchoBarra / 2f
            val tono = (175 + (alturas[barrasPorLado + i] * 80f).toInt()).coerceIn(140, 255)
            pincelBarra.color = AndroidColor.argb(235, tono, tono, tono)
            val rect = RectF(xCentro - anchoBarra / 2f, cy - h / 2f, xCentro + anchoBarra / 2f, cy + h / 2f)
            canvas.drawRoundRect(rect, anchoBarra / 2f, anchoBarra / 2f, pincelBarra)
        }

        // Contenedor central del logo de Migten
        val rectLogo = RectF(
            cx - tamLogo / 2f,
            cy - tamLogo / 2f,
            cx + tamLogo / 2f,
            cy + tamLogo / 2f
        )
        val radioEsquina = tamLogo * 0.22f
        val pincelFondoLogo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(18, 18, 18)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rectLogo, radioEsquina, radioEsquina, pincelFondoLogo)

        if (logoBitmap != null && !logoBitmap.isRecycled) {
            val pad = tamLogo * 0.14f
            val dest = RectF(
                rectLogo.left + pad,
                rectLogo.top + pad,
                rectLogo.right - pad,
                rectLogo.bottom - pad
            )
            val pathClip = Path().apply {
                addRoundRect(rectLogo, radioEsquina, radioEsquina, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(pathClip)
            canvas.drawBitmap(logoBitmap, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        val pincelBordeLogo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.argb(210, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = (ref * 0.005f).coerceAtLeast(1.5f)
        }
        canvas.drawRoundRect(rectLogo, radioEsquina, radioEsquina, pincelBordeLogo)

        // Insignia circular con ícono de nota musical en la esquina inferior derecha del logo
        val radioBadge = tamLogo * 0.21f
        val bx = rectLogo.right - radioBadge * 0.35f
        val by = rectLogo.bottom - radioBadge * 0.35f
        val pincelBadgeFondo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            style = Paint.Style.FILL
        }
        val pincelBadgeBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.BLACK
            style = Paint.Style.STROKE
            strokeWidth = (ref * 0.006f).coerceAtLeast(2f)
        }
        canvas.drawCircle(bx, by, radioBadge, pincelBadgeFondo)
        canvas.drawCircle(bx, by, radioBadge, pincelBadgeBorde)

        dibujarNotaMusical(canvas, bx, by, radioBadge * 1.05f, AndroidColor.BLACK)
    }

    private fun dibujarNotaMusical(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        tamano: Float,
        color: Int
    ) {
        val trazo = (tamano * 0.14f).coerceAtLeast(1.5f)
        val pincelTrazo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = trazo
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val pincelRelleno = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        val cabezaR = tamano * 0.18f
        val stemX = cx + tamano * 0.08f
        val topY = cy - tamano * 0.36f
        val botY = cy + tamano * 0.20f

        canvas.drawLine(stemX, botY, stemX, topY, pincelTrazo)
        val bandera = Path().apply {
            moveTo(stemX, topY)
            cubicTo(
                stemX + tamano * 0.32f, topY + tamano * 0.08f,
                stemX + tamano * 0.34f, topY + tamano * 0.28f,
                stemX + tamano * 0.14f, topY + tamano * 0.38f
            )
        }
        canvas.drawPath(bandera, pincelTrazo)
        canvas.save()
        canvas.rotate(-22f, stemX - cabezaR * 0.85f, botY + cabezaR * 0.25f)
        val ovalo = RectF(
            stemX - cabezaR * 1.95f,
            botY - cabezaR * 0.55f,
            stemX + cabezaR * 0.15f,
            botY + cabezaR * 0.95f
        )
        canvas.drawOval(ovalo, pincelRelleno)
        canvas.restore()
    }
}

@OptIn(UnstableApi::class)
@Composable
fun AudioAVideoPantalla(
    uriAudio: Uri,
    perfilInicial: PerfilCompresion = PerfilCompresion.EQUILIBRADO,
    alCambiarPerfil: (PerfilCompresion) -> Unit = {},
    alConfirmar: (Uri) -> Unit,
    alCancelar: () -> Unit,
    alMostrarError: (String) -> Unit
) {
    val contexto = LocalContext.current
    val mensajeErrorCargar = stringResource(R.string.audio_video_error_cargar)
    val mensajeErrorExportar = stringResource(R.string.audio_video_error_exportar)
    val nombreGenerico = stringResource(R.string.audio_video_archivo_generico)

    var cargandoMeta by remember(uriAudio) { mutableStateOf(true) }
    var nombreArchivo by remember(uriAudio) { mutableStateOf(nombreGenerico) }
    var uriAudioLocal by remember(uriAudio) { mutableStateOf<Uri?>(null) }
    var archivoAudioTemp by remember(uriAudio) { mutableStateOf<File?>(null) }
    var duracionMs by remember(uriAudio) { mutableLongStateOf(0L) }
    var pesoOriginalBytes by remember(uriAudio) { mutableLongStateOf(0L) }
    var perfilCompresion by remember(perfilInicial) { mutableStateOf(perfilInicial) }
    var posicionActualMs by remember(uriAudio) { mutableLongStateOf(0L) }
    var reproduciendo by remember { mutableStateOf(true) }
    var errorCarga by remember(uriAudio) { mutableStateOf(false) }

    var exportando by remember { mutableStateOf(false) }
    var progresoExport by remember { mutableIntStateOf(-1) }
    var errorExportacion by remember { mutableStateOf(false) }
    var tiempoAnimSeg by remember { mutableFloatStateOf(0f) }

    var liberado by remember { mutableStateOf(false) }
    var transformerActivo by remember { mutableStateOf<Transformer?>(null) }
    var archivoSalidaActivo by remember { mutableStateOf<File?>(null) }
    var archivoFondoActivo by remember { mutableStateOf<File?>(null) }

    val logoBitmap = remember(contexto) {
        runCatching { BitmapFactory.decodeResource(contexto.resources, R.drawable.logo_migten) }.getOrNull()
    }

    val exoPlayer = remember(contexto) {
        runCatching {
            ExoPlayer.Builder(contexto).build().apply {
                repeatMode = Player.REPEAT_MODE_ALL
                playWhenReady = true
            }
        }.getOrNull()
    }

    LaunchedEffect(uriAudio) {
        cargandoMeta = true
        errorCarga = false
        val resultado = withContext(Dispatchers.IO) {
            val n = runCatching { UtilidadMultimedia.obtenerNombreArchivo(contexto, uriAudio) }
                .getOrNull()?.takeIf { it.isNotBlank() } ?: nombreGenerico
            val p = runCatching { UtilidadMultimedia.obtenerTamanoArchivoBytes(contexto, uriAudio) }
                .getOrDefault(0L)
            val copiaLocal = copiarAudioATemporal(contexto, uriAudio)
            val uriFuente = if (copiaLocal != null) Uri.fromFile(copiaLocal) else uriAudio
            val d = obtenerDuracionAudioMs(contexto, uriFuente).let { dur ->
                if (dur > 0L) dur else obtenerDuracionAudioMs(contexto, uriAudio)
            }
            Triple(Triple(n, d, p), copiaLocal, uriFuente)
        }
        nombreArchivo = resultado.first.first
        if (resultado.first.second > 0L) duracionMs = resultado.first.second
        pesoOriginalBytes = resultado.first.third
        archivoAudioTemp = resultado.second
        uriAudioLocal = resultado.third
        cargandoMeta = false
    }

    LaunchedEffect(uriAudioLocal, exoPlayer) {
        val fuente = uriAudioLocal ?: return@LaunchedEffect
        val player = exoPlayer ?: return@LaunchedEffect
        if (liberado) return@LaunchedEffect
        runCatching {
            player.setMediaItem(MediaItem.fromUri(fuente))
            player.prepare()
            player.playWhenReady = true
        }.onFailure {
            errorCarga = true
            alMostrarError(mensajeErrorCargar)
        }
    }

    LaunchedEffect(reproduciendo, exportando, exoPlayer) {
        val player = exoPlayer ?: return@LaunchedEffect
        if (!liberado) {
            runCatching { player.playWhenReady = reproduciendo && !exportando }
        }
    }

    LaunchedEffect(exportando, reproduciendo, exoPlayer) {
        var ultimoNs = 0L
        while (!exportando && !liberado) {
            exoPlayer?.let { player ->
                runCatching { posicionActualMs = player.currentPosition.coerceAtLeast(0L) }
            }
            withFrameNanos { ns ->
                if (ultimoNs != 0L && reproduciendo) {
                    tiempoAnimSeg += ((ns - ultimoNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                }
                ultimoNs = ns
            }
        }
    }

    LaunchedEffect(exportando, transformerActivo) {
        val transformer = transformerActivo ?: return@LaunchedEffect
        val titular = ProgressHolder()
        while (exportando) {
            val estado = runCatching { transformer.getProgress(titular) }
                .getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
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
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (liberado) return
                if (playbackState == Player.STATE_READY && duracionMs <= 0L) {
                    val d = exoPlayer?.duration ?: 0L
                    if (d > 0L) duracionMs = d
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!exportando && !liberado) reproduciendo = isPlaying
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!liberado) {
                    errorCarga = true
                    alMostrarError(mensajeErrorCargar)
                }
            }
        }
        exoPlayer?.addListener(oyente)
        onDispose {
            liberado = true
            runCatching { exoPlayer?.removeListener(oyente) }
            runCatching { exoPlayer?.release() }
            runCatching { transformerActivo?.cancel() }
            transformerActivo = null
            runCatching { archivoFondoActivo?.delete() }
            archivoFondoActivo = null
            runCatching { archivoAudioTemp?.delete() }
            archivoAudioTemp = null
        }
    }

    val cancelarExportacion: () -> Unit = {
        runCatching { transformerActivo?.cancel() }
        transformerActivo = null
        runCatching { archivoSalidaActivo?.delete() }
        archivoSalidaActivo = null
        runCatching { archivoFondoActivo?.delete() }
        archivoFondoActivo = null
        exportando = false
        progresoExport = -1
        if (!liberado) {
            runCatching { exoPlayer?.playWhenReady = reproduciendo }
        }
    }

    val iniciarConversion: () -> Unit = {
        if (!exportando && duracionMs > 0L) {
            errorExportacion = false
            exportando = true
            progresoExport = 0
            if (!liberado) {
                runCatching { exoPlayer?.pause() }
            }

            val limpiarYFallar = { archivoF: File?, archivoS: File? ->
                transformerActivo = null
                runCatching { archivoF?.delete() }
                runCatching { archivoS?.delete() }
                archivoFondoActivo = null
                archivoSalidaActivo = null
                exportando = false
                progresoExport = -1
                errorExportacion = true
                if (!liberado) {
                    runCatching { exoPlayer?.playWhenReady = reproduciendo }
                }
                alMostrarError(mensajeErrorExportar)
            }

            var archivoFondo: File? = null
            var archivoSalida: File? = null
            try {
                val carpeta = File(contexto.cacheDir, "fotos_camara").apply { mkdirs() }
                archivoFondo = File.createTempFile("fondo_audio_", ".png", carpeta)
                archivoSalida = File.createTempFile("audio_video_", ".mp4", carpeta)
                archivoFondoActivo = archivoFondo
                archivoSalidaActivo = archivoSalida

                val bmp = Bitmap.createBitmap(ANCHO_AUDIO_VIDEO, ALTO_AUDIO_VIDEO, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(AndroidColor.BLACK)
                FileOutputStream(archivoFondo).use { salida ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, salida)
                }
                bmp.recycle()

                val durSeguraMs = duracionMs.coerceAtLeast(1000L)
                val logoExport = logoBitmap?.takeIf { !it.isRecycled }
                    ?.let { runCatching { it.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() }
                val overlayAnimado = crearOverlayAnimadoAudioVideo(logoExport)
                val fuenteAudioFinal = uriAudioLocal ?: uriAudio

                val itemVisual = MediaItem.Builder()
                    .setUri(Uri.fromFile(archivoFondo))
                    .setImageDurationMs(durSeguraMs)
                    .build()
                val visualEditado = EditedMediaItem.Builder(itemVisual)
                    .setFrameRate(FPS_AUDIO_VIDEO)
                    .setEffects(Effects(emptyList(), listOf(overlayAnimado)))
                    .build()
                val secuenciaVisual = EditedMediaItemSequence(visualEditado)

                val audioEditado = EditedMediaItem.Builder(MediaItem.fromUri(fuenteAudioFinal))
                    .setRemoveVideo(true)
                    .build()
                val secuenciaAudio = EditedMediaItemSequence(audioEditado)

                val composicion = Composition.Builder(listOf(secuenciaVisual, secuenciaAudio)).build()

                val encoderFactory = DefaultEncoderFactory.Builder(contexto)
                    .setRequestedVideoEncoderSettings(
                        VideoEncoderSettings.Builder()
                            .setBitrate(perfilCompresion.bitrateAudioVideoBps)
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

                val salidaFinalRef = archivoSalida
                val fondoRef = archivoFondo

                val transformer = Transformer.Builder(contexto)
                    .setEncoderFactory(encoderFactory)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            transformerActivo = null
                            runCatching { fondoRef.delete() }
                            archivoFondoActivo = null
                            exportando = false
                            progresoExport = 100
                            val uriFinal = runCatching {
                                FileProvider.getUriForFile(
                                    contexto,
                                    "${contexto.packageName}.proveedor_archivos",
                                    salidaFinalRef
                                )
                            }.getOrNull()
                            if (uriFinal != null) {
                                alConfirmar(uriFinal)
                            } else {
                                limpiarYFallar(null, salidaFinalRef)
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            limpiarYFallar(fondoRef, salidaFinalRef)
                        }
                    })
                    .build()

                transformerActivo = transformer
                transformer.start(composicion, archivoSalida.absolutePath)
            } catch (_: Throwable) {
                limpiarYFallar(archivoFondo, archivoSalida)
            }
        }
    }

    BackHandler {
        if (exportando) cancelarExportacion() else alCancelar()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("audio_video_pantalla"),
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
                        modifier = Modifier.testTag("audio_video_cancelar")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.audio_video_cancelar),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = stringResource(R.string.audio_video_titulo),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.size(48.dp))
                }

                // Vista previa 16:9 sobre fondo negro
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                    ) {
                        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                            drawIntoCanvas { canvas ->
                                MotorAudioVideo.dibujarVisualAudioVideo(
                                    canvas = canvas.nativeCanvas,
                                    ancho = size.width,
                                    alto = size.height,
                                    tiempoSeg = tiempoAnimSeg,
                                    logoBitmap = logoBitmap
                                )
                            }
                        }
                        if (cargandoMeta && !errorCarga) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.align(Alignment.Center)
                            )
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
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = mensajeErrorExportar,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = iniciarConversion,
                                modifier = Modifier.testTag("audio_video_reintentar")
                            ) {
                                Text(stringResource(R.string.audio_video_reintentar))
                            }
                        }
                    }
                }

                // Panel inferior con datos del audio y botón de creación
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MusicNote,
                                contentDescription = nombreArchivo,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nombreArchivo,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.audio_video_formato_480),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { reproduciendo = !reproduciendo },
                                enabled = !exportando && !errorCarga,
                                modifier = Modifier.testTag("audio_video_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (reproduciendo) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = stringResource(
                                        if (reproduciendo) R.string.video_editor_pausar else R.string.video_editor_reproducir
                                    )
                                )
                            }
                        }

                        if (duracionMs > 0L) {
                            val estimadoBytes = AlmacenPreferencias.estimarPesoVideoBytes(
                                duracionMs = duracionMs,
                                bitrateVideoBps = perfilCompresion.bitrateAudioVideoBps,
                                bitrateAudioBps = perfilCompresion.bitrateAudioBps
                            )
                            Text(
                                text = if (pesoOriginalBytes > 0L) {
                                    stringResource(
                                        R.string.compresion_peso_original_estimado,
                                        AlmacenPreferencias.formatearPesoBytes(pesoOriginalBytes),
                                        AlmacenPreferencias.formatearPesoBytes(estimadoBytes)
                                    )
                                } else {
                                    stringResource(
                                        R.string.compresion_peso_estimado,
                                        AlmacenPreferencias.formatearPesoBytes(estimadoBytes)
                                    )
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        SelectorPerfilCompresion(
                            seleccionado = perfilCompresion,
                            alElegir = { nuevo ->
                                perfilCompresion = nuevo
                                alCambiarPerfil(nuevo)
                            }
                        )

                        if (duracionMs > 0L) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinearProgressIndicator(
                                    progress = {
                                        (posicionActualMs.toFloat() / duracionMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = formatearTiempoMs(posicionActualMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatearTiempoMs(duracionMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = iniciarConversion,
                            enabled = !exportando && !cargandoMeta && !errorCarga && duracionMs > 0L,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("audio_video_crear")
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.audio_video_crear))
                        }
                    }
                }
            }

            if (exportando) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.78f))
                        .testTag("audio_video_overlay_exportando"),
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
                                    stringResource(R.string.audio_video_generando, progresoExport)
                                } else {
                                    stringResource(R.string.audio_video_generando_indet)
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
                                    .testTag("audio_video_cancelar_exportacion")
                            ) {
                                Text(stringResource(R.string.audio_video_cancelar))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun crearOverlayAnimadoAudioVideo(logoBitmap: Bitmap?): OverlayEffect {
    val overlay = object : BitmapOverlay() {
        private val bitmapLienzo = Bitmap.createBitmap(
            ANCHO_AUDIO_VIDEO,
            ALTO_AUDIO_VIDEO,
            Bitmap.Config.ARGB_8888
        )
        private val canvasLienzo = Canvas(bitmapLienzo)
        private val ajustes = OverlaySettings.Builder().build()
        private var ultimoTiempoUs = Long.MIN_VALUE

        override fun getBitmap(presentationTimeUs: Long): Bitmap {
            if (presentationTimeUs != ultimoTiempoUs) {
                val tiempoSeg = (presentationTimeUs.coerceAtLeast(0L)) / 1_000_000f
                MotorAudioVideo.dibujarVisualAudioVideo(
                    canvas = canvasLienzo,
                    ancho = ANCHO_AUDIO_VIDEO.toFloat(),
                    alto = ALTO_AUDIO_VIDEO.toFloat(),
                    tiempoSeg = tiempoSeg,
                    logoBitmap = logoBitmap
                )
                ultimoTiempoUs = presentationTimeUs
            }
            return bitmapLienzo
        }

        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = ajustes
    }
    return OverlayEffect(listOf(overlay))
}

private fun copiarAudioATemporal(contexto: Context, uriOrigen: Uri): File? {
    if (uriOrigen.scheme == "file") return null
    return runCatching {
        val carpeta = File(contexto.cacheDir, "fotos_camara").apply { mkdirs() }
        val mime = contexto.contentResolver.getType(uriOrigen).orEmpty()
        val extension = android.webkit.MimeTypeMap.getSingleton()
            .getExtensionFromMimeType(mime)
            ?.takeIf { it.isNotBlank() }
            ?: "m4a"
        val destino = File.createTempFile("audio_origen_", ".$extension", carpeta)
        contexto.contentResolver.openInputStream(uriOrigen)?.use { entrada ->
            FileOutputStream(destino).use { salida -> entrada.copyTo(salida) }
        } ?: run {
            destino.delete()
            return null
        }
        if (destino.length() <= 0L) {
            destino.delete()
            null
        } else {
            destino
        }
    }.getOrNull()
}

private fun obtenerDuracionAudioMs(contexto: Context, uri: Uri): Long {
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
