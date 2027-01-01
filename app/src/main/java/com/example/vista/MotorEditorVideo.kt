package com.example.vista

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import com.example.R
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

const val DURACION_MIN_TEXTO_VIDEO_MS = 1000L

enum class HerramientaVideo {
    CORTAR,
    FORMATO,
    FILTROS,
    TEXTO
}

enum class ProporcionVideo(val ratio: Float?, val etiquetaRes: Int) {
    ORIGINAL(null, R.string.video_editor_proporcion_original),
    CUADRADA(1f, R.string.editor_proporcion_cuadrada),
    CUATRO_TERCIOS(4f / 3f, R.string.editor_proporcion_4_3),
    DIECISEIS_NOVENOS(16f / 9f, R.string.editor_proporcion_16_9),
    NUEVE_DIECISEIS(9f / 16f, R.string.editor_proporcion_9_16)
}

enum class FiltroVideo(val etiquetaRes: Int) {
    ORIGINAL(R.string.editor_efecto_original),
    BLANCO_Y_NEGRO(R.string.editor_efecto_bn),
    CONTRASTE(R.string.editor_efecto_contraste),
    CALIDO(R.string.editor_efecto_calido),
    FRIO(R.string.editor_efecto_frio)
}

data class TextoVideo(
    val id: Int,
    val texto: String = "",
    val colorArgb: Int = AndroidColor.WHITE,
    val escala: Float = 1.0f,
    val centroX: Float = 0.5f,
    val centroY: Float = 0.5f,
    val inicioMs: Long = 0L,
    val finMs: Long = DURACION_MIN_TEXTO_VIDEO_MS
)

data class MetadatosVideo(
    val duracionMs: Long = 0L,
    val ancho: Int = 0,
    val alto: Int = 0,
    val rotacionMeta: Int = 0
)

internal data class GeometriaPreviewVideo(
    val frameW: Float,
    val frameH: Float,
    val drawW: Float,
    val drawH: Float
)

object MotorEditorVideo {

    fun estaTextoVisible(capa: TextoVideo, tiempoMs: Long): Boolean {
        if (capa.texto.isBlank()) return false
        return tiempoMs in capa.inicioMs..capa.finMs
    }

    fun normalizarRangoTexto(
        inicioMs: Long,
        finMs: Long,
        duracionMaxMs: Long
    ): Pair<Long, Long> {
        if (duracionMaxMs <= 0L) return 0L to DURACION_MIN_TEXTO_VIDEO_MS
        val minDur = minOf(DURACION_MIN_TEXTO_VIDEO_MS, duracionMaxMs)
        var ini = inicioMs.coerceIn(0L, duracionMaxMs)
        var fin = finMs.coerceIn(0L, duracionMaxMs)
        if (fin - ini < minDur) {
            if (ini + minDur <= duracionMaxMs) {
                fin = ini + minDur
            } else {
                fin = duracionMaxMs
                ini = (fin - minDur).coerceAtLeast(0L)
            }
        }
        return ini to fin
    }

    private val posicionesYEscalonadas = floatArrayOf(0.50f, 0.30f, 0.70f, 0.22f, 0.78f)

    fun crearTextoVideoInicial(
        id: Int,
        posicionActualMs: Long,
        inicioPermitidoMs: Long,
        finPermitidoMs: Long,
        duracionTotalMs: Long,
        indiceExistente: Int = 0,
        textoInicial: String = ""
    ): TextoVideo {
        val durMax = max(duracionTotalMs, finPermitidoMs)
        val inicioBase = posicionActualMs.coerceIn(
            inicioPermitidoMs.coerceAtLeast(0L),
            max(inicioPermitidoMs, finPermitidoMs)
        )
        val durDeseada = 3000L
        val finDeseado = minOf(inicioBase + durDeseada, max(inicioBase + DURACION_MIN_TEXTO_VIDEO_MS, finPermitidoMs))
        val (ini, fin) = normalizarRangoTexto(inicioBase, finDeseado, durMax)
        val centroY = posicionesYEscalonadas[indiceExistente.coerceAtLeast(0) % posicionesYEscalonadas.size]
        return TextoVideo(
            id = id,
            texto = textoInicial,
            colorArgb = AndroidColor.WHITE,
            escala = 1.0f,
            centroX = 0.5f,
            centroY = centroY,
            inicioMs = ini,
            finMs = fin
        )
    }

    fun encontrarTextoVideoEnPunto(
        textos: List<TextoVideo>,
        px: Float,
        py: Float,
        ancho: Float,
        alto: Float,
        margenExtraPx: Float = 16f
    ): TextoVideo? {
        return textos.asReversed().firstOrNull { capa ->
            val caja = calcularCajaTextoNormalizada(capa, ancho, alto) ?: return@firstOrNull false
            px in (caja.left - margenExtraPx)..(caja.right + margenExtraPx) &&
                py in (caja.top - margenExtraPx)..(caja.bottom + margenExtraPx)
        }
    }

    fun tiempoAPosicionNorm(
        tiempoMs: Long,
        inicioTotalMs: Long,
        finTotalMs: Long
    ): Float {
        val span = (finTotalMs - inicioTotalMs).coerceAtLeast(1L).toFloat()
        return ((tiempoMs - inicioTotalMs).toFloat() / span).coerceIn(0f, 1f)
    }

    fun posicionNormATiempo(
        fraccion: Float,
        inicioTotalMs: Long,
        finTotalMs: Long
    ): Long {
        val safeFin = max(inicioTotalMs, finTotalMs)
        val span = (safeFin - inicioTotalMs).coerceAtLeast(0L)
        return inicioTotalMs + (span * fraccion.coerceIn(0f, 1f)).toLong()
    }

    fun desplazarBloqueTiempo(
        inicioMs: Long,
        finMs: Long,
        deltaMs: Long,
        minTotalMs: Long,
        maxTotalMs: Long
    ): Pair<Long, Long> {
        val spanTotal = (maxTotalMs - minTotalMs).coerceAtLeast(0L)
        val duracion = (finMs - inicioMs).coerceIn(minOf(DURACION_MIN_TEXTO_VIDEO_MS, spanTotal), spanTotal)
        val nuevoInicio = (inicioMs + deltaMs).coerceIn(minTotalMs, (maxTotalMs - duracion).coerceAtLeast(minTotalMs))
        return nuevoInicio to (nuevoInicio + duracion).coerceAtMost(maxTotalMs)
    }

    fun redimensionarInicioBloque(
        nuevoInicioMs: Long,
        finMs: Long,
        minTotalMs: Long,
        maxTotalMs: Long
    ): Pair<Long, Long> {
        val spanTotal = (maxTotalMs - minTotalMs).coerceAtLeast(0L)
        val minDur = minOf(DURACION_MIN_TEXTO_VIDEO_MS, spanTotal)
        val finSeguro = finMs.coerceIn(minTotalMs + minDur, maxTotalMs)
        val iniSeguro = nuevoInicioMs.coerceIn(minTotalMs, (finSeguro - minDur).coerceAtLeast(minTotalMs))
        return iniSeguro to finSeguro
    }

    fun redimensionarFinBloque(
        inicioMs: Long,
        nuevoFinMs: Long,
        minTotalMs: Long,
        maxTotalMs: Long
    ): Pair<Long, Long> {
        val spanTotal = (maxTotalMs - minTotalMs).coerceAtLeast(0L)
        val minDur = minOf(DURACION_MIN_TEXTO_VIDEO_MS, spanTotal)
        val iniSeguro = inicioMs.coerceIn(minTotalMs, (maxTotalMs - minDur).coerceAtLeast(minTotalMs))
        val finSeguro = nuevoFinMs.coerceIn((iniSeguro + minDur).coerceAtMost(maxTotalMs), maxTotalMs)
        return iniSeguro to finSeguro
    }

    fun calcularTamanoOverlaySeguro(
        anchoVideo: Int,
        altoVideo: Int,
        maxDim: Int = 1280
    ): Pair<Int, Int> {
        val w = max(2, anchoVideo)
        val h = max(2, altoVideo)
        val mayor = max(w, h)
        if (mayor <= maxDim) return w to h
        val escala = maxDim.toFloat() / mayor.toFloat()
        return max(2, (w * escala).roundToInt()) to max(2, (h * escala).roundToInt())
    }

    /**
     * Dibuja los textos de video con exactamente la misma tipografía, centrado real
     * y fondo proporcional que el editor de imágenes.
     */
    fun renderizarTextosVideoEnCanvas(
        canvas: Canvas,
        ancho: Float,
        alto: Float,
        textos: List<TextoVideo>,
        alfa: Int = 255
    ) {
        textos.forEach { capa ->
            val texto = capa.texto.trim()
            if (texto.isEmpty()) return@forEach
            val tamTexto = MotorEditorImagen.calcularTamanoTexto(ancho, alto, capa.escala)
            val colorTexto = AndroidColor.argb(
                ((AndroidColor.alpha(capa.colorArgb) * alfa) / 255).coerceIn(0, 255),
                AndroidColor.red(capa.colorArgb),
                AndroidColor.green(capa.colorArgb),
                AndroidColor.blue(capa.colorArgb)
            )
            val pincelTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorTexto
                textSize = tamTexto
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                setShadowLayer(
                    tamTexto * 0.14f,
                    0f,
                    tamTexto * 0.05f,
                    AndroidColor.argb(((180 * alfa) / 255).coerceIn(0, 255), 0, 0, 0)
                )
            }
            val (cx, cy) = MotorEditorImagen.calcularCentroTextoPixel(
                capa.centroX,
                capa.centroY,
                ancho,
                alto
            )
            val lineas = texto.split('\n')
            val metricas = pincelTexto.fontMetrics
            val altoLinea = (metricas.descent - metricas.ascent) * 1.12f
            val altoBloque = altoLinea * lineas.size
            val maxAnchoLinea = lineas.maxOfOrNull { pincelTexto.measureText(it) } ?: 0f

            val padH = tamTexto * 0.42f
            val padV = tamTexto * 0.24f
            val rectFondo = RectF(
                cx - maxAnchoLinea / 2f - padH,
                cy - altoBloque / 2f - padV,
                cx + maxAnchoLinea / 2f + padH,
                cy + altoBloque / 2f + padV
            )
            val radioFondo = tamTexto * 0.30f
            val alphaFondoBase = if (capa.colorArgb == AndroidColor.BLACK) 175 else 135
            val pincelFondo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (capa.colorArgb == AndroidColor.BLACK) {
                    AndroidColor.argb(((alphaFondoBase * alfa) / 255).coerceIn(0, 255), 255, 255, 255)
                } else {
                    AndroidColor.argb(((alphaFondoBase * alfa) / 255).coerceIn(0, 255), 0, 0, 0)
                }
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(rectFondo, radioFondo, radioFondo, pincelFondo)

            val inicioCentroY = cy - altoBloque / 2f + altoLinea / 2f
            val correccionCentro = -(metricas.ascent + metricas.descent) / 2f
            lineas.forEachIndexed { idx, linea ->
                val yBase = inicioCentroY + idx * altoLinea + correccionCentro
                canvas.drawText(linea, cx, yBase, pincelTexto)
            }
        }
    }

    fun calcularCajaTextoNormalizada(
        capa: TextoVideo,
        ancho: Float,
        alto: Float
    ): RectF? {
        val texto = capa.texto.trim()
        if (texto.isEmpty()) return null
        val tamTexto = MotorEditorImagen.calcularTamanoTexto(ancho, alto, capa.escala)
        val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamTexto
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val (cx, cy) = MotorEditorImagen.calcularCentroTextoPixel(
            capa.centroX,
            capa.centroY,
            ancho,
            alto
        )
        val lineas = texto.split('\n')
        val metricas = pincel.fontMetrics
        val altoLinea = (metricas.descent - metricas.ascent) * 1.12f
        val altoBloque = altoLinea * lineas.size
        val maxAnchoLinea = lineas.maxOfOrNull { pincel.measureText(it) } ?: 0f
        val padH = tamTexto * 0.42f
        val padV = tamTexto * 0.24f
        return RectF(
            cx - maxAnchoLinea / 2f - padH,
            cy - altoBloque / 2f - padV,
            cx + maxAnchoLinea / 2f + padH,
            cy + altoBloque / 2f + padV
        )
    }

    @OptIn(UnstableApi::class)
    fun crearOverlayTextosVideo(
        textos: List<TextoVideo>,
        inicioTrimMs: Long
    ): OverlayEffect? {
        val activos = textos.filter { it.texto.isNotBlank() }
        if (activos.isEmpty()) return null

        val overlay = object : BitmapOverlay() {
            private var videoW = 720
            private var videoH = 1280
            private var bmpW = 720
            private var bmpH = 1280
            private var bitmapLienzo: Bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
            private var canvasLienzo: Canvas = Canvas(bitmapLienzo)
            private var ultimaClaveIds: List<Int>? = null
            private var ajustesOverlay: OverlaySettings = OverlaySettings.Builder().build()

            override fun configure(videoSize: Size) {
                super.configure(videoSize)
                videoW = max(2, videoSize.width)
                videoH = max(2, videoSize.height)
                val (ow, oh) = calcularTamanoOverlaySeguro(videoW, videoH, maxDim = 1280)
                bmpW = ow
                bmpH = oh
                bitmapLienzo = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                canvasLienzo = Canvas(bitmapLienzo)
                ultimaClaveIds = null
                val sx = videoW.toFloat() / bmpW.toFloat()
                val sy = videoH.toFloat() / bmpH.toFloat()
                ajustesOverlay = OverlaySettings.Builder()
                    .setScale(sx, sy)
                    .build()
            }

            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                val tiempoVideoMs = (presentationTimeUs.coerceAtLeast(0L) / 1000L) + inicioTrimMs.coerceAtLeast(0L)
                val visibles = activos.filter { estaTextoVisible(it, tiempoVideoMs) }
                val clave = visibles.map { it.id }
                if (clave != ultimaClaveIds) {
                    canvasLienzo.drawColor(AndroidColor.TRANSPARENT, PorterDuff.Mode.CLEAR)
                    if (visibles.isNotEmpty()) {
                        renderizarTextosVideoEnCanvas(
                            canvas = canvasLienzo,
                            ancho = bmpW.toFloat(),
                            alto = bmpH.toFloat(),
                            textos = visibles
                        )
                    }
                    ultimaClaveIds = clave
                }
                return bitmapLienzo
            }

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                return ajustesOverlay
            }
        }
        return OverlayEffect(listOf(overlay))
    }
}

internal fun crearColorMatrixFiltroVideo(filtro: FiltroVideo): ColorMatrix? {
    return when (filtro) {
        FiltroVideo.ORIGINAL -> null
        FiltroVideo.BLANCO_Y_NEGRO -> ColorMatrix().apply { setSaturation(0f) }
        FiltroVideo.CONTRASTE -> {
            val c = 1.35f
            val t = (-0.5f * c + 0.5f) * 255f
            ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        FiltroVideo.CALIDO -> ColorMatrix(
            floatArrayOf(
                1.12f, 0f, 0f, 0f, 0f,
                0f, 1.02f, 0f, 0f, 0f,
                0f, 0f, 0.86f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        FiltroVideo.FRIO -> ColorMatrix(
            floatArrayOf(
                0.88f, 0f, 0f, 0f, 0f,
                0f, 0.98f, 0f, 0f, 0f,
                0f, 0f, 1.14f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
}

internal fun calcularGeometriaPreviewVideo(
    maxW: Float,
    maxH: Float,
    ratioVideoSinRotar: Float,
    rotacionGrados: Int,
    ratioRecorte: Float?
): GeometriaPreviewVideo {
    val safeRatio = ratioVideoSinRotar.takeIf { it.isFinite() && it > 0.01f } ?: (16f / 9f)
    val intercambiaEjes = ((rotacionGrados % 180) + 180) % 180 != 0
    val ratioRotado = if (intercambiaEjes) 1f / safeRatio else safeRatio
    val ratioMarco = ratioRecorte ?: ratioRotado

    val frameW: Float
    val frameH: Float
    if (maxW / maxH > ratioMarco) {
        frameH = maxH
        frameW = maxH * ratioMarco
    } else {
        frameW = maxW
        frameH = maxW / ratioMarco
    }

    val reqVisualW = if (intercambiaEjes) frameH else frameW
    val reqVisualH = if (intercambiaEjes) frameW else frameH
    val drawW = max(reqVisualW, reqVisualH * safeRatio)
    val drawH = drawW / safeRatio

    return GeometriaPreviewVideo(
        frameW = frameW,
        frameH = frameH,
        drawW = drawW,
        drawH = drawH
    )
}

@OptIn(UnstableApi::class)
internal fun construirEfectosVideo(
    proporcion: ProporcionVideo,
    rotacionGrados: Int,
    filtro: FiltroVideo,
    textos: List<TextoVideo> = emptyList(),
    inicioTrimMs: Long = 0L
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
    // El texto se aplica SIEMPRE al final para no ser rotado, recortado ni filtrado
    MotorEditorVideo.crearOverlayTextosVideo(textos, inicioTrimMs)?.let { overlay ->
        efectos.add(overlay)
    }
    return efectos
}

internal fun construirMediaItemRecortado(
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

internal fun obtenerMetadatosVideo(contexto: Context, uri: Uri): MetadatosVideo {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(contexto, uri)
        val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        val ancho = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val alto = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        MetadatosVideo(duracionMs = dur, ancho = ancho, alto = alto, rotacionMeta = rot)
    } catch (_: Throwable) {
        MetadatosVideo()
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
