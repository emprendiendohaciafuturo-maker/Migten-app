package com.example.vista

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.datos.PerfilCompresion
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class HerramientaEditor {
    RECORTAR,
    ROTAR,
    TEXTO,
    IMAGEN,
    FIGURAS,
    DIBUJO,
    PIXELADO,
    EFECTOS
}

enum class TipoFigura(val etiquetaRes: Int) {
    RECTANGULO(R.string.editor_figura_rectangulo),
    CIRCULO(R.string.editor_figura_circulo),
    LINEA(R.string.editor_figura_linea),
    FLECHA(R.string.editor_figura_flecha)
}

data class FiguraImagen(
    val tipo: TipoFigura,
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val colorArgb: Int = AndroidColor.WHITE,
    val relleno: Boolean = false,
    val grosorNorm: Float = 0.012f
)

enum class ProporcionRecorte(val ratio: Float?, val etiquetaRes: Int) {
    LIBRE(null, R.string.editor_proporcion_libre),
    CUADRADA(1f, R.string.editor_proporcion_cuadrada),
    CUATRO_TERCIOS(4f / 3f, R.string.editor_proporcion_4_3),
    DIECISEIS_NOVENOS(16f / 9f, R.string.editor_proporcion_16_9),
    NUEVE_DIECISEIS(9f / 16f, R.string.editor_proporcion_9_16)
}

enum class EfectoImagen(val etiquetaRes: Int) {
    ORIGINAL(R.string.editor_efecto_original),
    BLANCO_Y_NEGRO(R.string.editor_efecto_bn),
    CONTRASTE(R.string.editor_efecto_contraste),
    SEPIA(R.string.editor_efecto_sepia),
    FRIO(R.string.editor_efecto_frio),
    CALIDO(R.string.editor_efecto_calido),
    LUMINOSO(R.string.editor_efecto_luminoso)
}

data class RectNormalizado(
    val izq: Float = 0f,
    val arriba: Float = 0f,
    val der: Float = 1f,
    val abajo: Float = 1f
) {
    val ancho: Float get() = (der - izq).coerceAtLeast(0.01f)
    val alto: Float get() = (abajo - arriba).coerceAtLeast(0.01f)
}

enum class PuntoArrastre {
    NINGUNO,
    SUP_IZQ,
    SUP_DER,
    INF_IZQ,
    INF_DER,
    CENTRO
}

data class PuntoNormalizado(
    val x: Float,
    val y: Float
)

data class TrazoLibre(
    val puntos: List<PuntoNormalizado>,
    val colorArgb: Int,
    val grosorNorm: Float
)

data class TrazoPixelado(
    val puntos: List<PuntoNormalizado>,
    val grosorNorm: Float
)

data class ImagenSuperpuesta(
    val uriTexto: String,
    val centroX: Float = 0.5f,
    val centroY: Float = 0.5f,
    val escala: Float = 0.35f
)

data class TextoImagen(
    val id: Int,
    val texto: String = "",
    val colorArgb: Int = AndroidColor.WHITE,
    val escala: Float = 1.0f,
    val centroX: Float = 0.5f,
    val centroY: Float = 0.5f
)

data class EstadoEdicionImagen(
    val rotacionGrados: Int = 0,
    val voltearHorizontal: Boolean = false,
    val voltearVertical: Boolean = false,
    val proporcion: ProporcionRecorte = ProporcionRecorte.LIBRE,
    val recorte: RectNormalizado = RectNormalizado(),
    val efecto: EfectoImagen = EfectoImagen.ORIGINAL,
    val textos: List<TextoImagen> = emptyList(),
    val figuras: List<FiguraImagen> = emptyList(),
    val trazosLibres: List<TrazoLibre> = emptyList(),
    val trazosPixelados: List<TrazoPixelado> = emptyList(),
    val imagenSuperpuesta: ImagenSuperpuesta? = null
)

class HistorialEditor(
    estadoInicial: EstadoEdicionImagen = EstadoEdicionImagen(),
    private val maxPasos: Int = 30
) {
    private val pilaDeshacer = ArrayDeque<EstadoEdicionImagen>()
    private val pilaRehacer = ArrayDeque<EstadoEdicionImagen>()

    var actual: EstadoEdicionImagen = estadoInicial
        private set

    val puedeDeshacer: Boolean get() = pilaDeshacer.isNotEmpty()
    val puedeRehacer: Boolean get() = pilaRehacer.isNotEmpty()

    fun registrar(nuevo: EstadoEdicionImagen) {
        if (nuevo == actual) return
        pilaDeshacer.addLast(actual)
        while (pilaDeshacer.size > maxPasos) {
            pilaDeshacer.removeFirst()
        }
        pilaRehacer.clear()
        actual = nuevo
    }

    fun deshacer(): EstadoEdicionImagen {
        if (pilaDeshacer.isEmpty()) return actual
        pilaRehacer.addLast(actual)
        actual = pilaDeshacer.removeLast()
        return actual
    }

    fun rehacer(): EstadoEdicionImagen {
        if (pilaRehacer.isEmpty()) return actual
        pilaDeshacer.addLast(actual)
        actual = pilaRehacer.removeLast()
        return actual
    }
}

object MotorEditorImagen {

    val paletaColoresArgb: List<Int> = listOf(
        AndroidColor.WHITE,
        AndroidColor.BLACK,
        0xFFE53935.toInt(),
        0xFFFDD835.toInt(),
        0xFF1E88E5.toInt(),
        0xFF43A047.toInt()
    )

    private val desplazamientosVerticales = listOf(0.50f, 0.30f, 0.70f, 0.22f, 0.78f)

    fun crearTextoImagenInicial(
        id: Int,
        cantidadExistente: Int,
        recorte: RectNormalizado,
        textoInicial: String
    ): TextoImagen {
        val factorY = desplazamientosVerticales[cantidadExistente % desplazamientosVerticales.size]
        val cx = (recorte.izq + recorte.ancho * 0.5f).coerceIn(0.05f, 0.95f)
        val cy = (recorte.arriba + recorte.alto * factorY).coerceIn(0.05f, 0.95f)
        return TextoImagen(
            id = id,
            texto = textoInicial,
            colorArgb = AndroidColor.WHITE,
            escala = 1.0f,
            centroX = cx,
            centroY = cy
        )
    }

    fun mapearViewportAImagenNorm(
        vx: Float,
        vy: Float,
        recorte: RectNormalizado
    ): PuntoNormalizado {
        val nx = (recorte.izq + vx.coerceIn(0f, 1f) * recorte.ancho).coerceIn(0f, 1f)
        val ny = (recorte.arriba + vy.coerceIn(0f, 1f) * recorte.alto).coerceIn(0f, 1f)
        return PuntoNormalizado(nx, ny)
    }

    fun calcularTamanoTexto(ancho: Float, alto: Float, escalaTexto: Float): Float {
        return min(ancho, alto) * 0.065f * escalaTexto.coerceIn(0.6f, 2.2f)
    }

    fun calcularCentroTextoPixel(
        centroXNorm: Float,
        centroYNorm: Float,
        ancho: Float,
        alto: Float
    ): Pair<Float, Float> {
        val x = centroXNorm.coerceIn(0.05f, 0.95f) * ancho
        val y = centroYNorm.coerceIn(0.05f, 0.95f) * alto
        return x to y
    }

    fun calcularCajaTextoImagen(
        capa: TextoImagen,
        anchoCompleto: Float,
        altoCompleto: Float
    ): RectF? {
        val texto = capa.texto.trim()
        if (texto.isEmpty()) return null
        val tamTexto = calcularTamanoTexto(anchoCompleto, altoCompleto, capa.escala)
        val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamTexto
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val (cx, cy) = calcularCentroTextoPixel(
            capa.centroX,
            capa.centroY,
            anchoCompleto,
            altoCompleto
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

    fun encontrarTextoEnPunto(
        textos: List<TextoImagen>,
        pxCompleto: Float,
        pyCompleto: Float,
        anchoCompleto: Float,
        altoCompleto: Float,
        margenExtraPx: Float = 16f
    ): TextoImagen? {
        for (capa in textos.asReversed()) {
            val caja = calcularCajaTextoImagen(capa, anchoCompleto, altoCompleto) ?: continue
            val expandida = RectF(
                caja.left - margenExtraPx,
                caja.top - margenExtraPx,
                caja.right + margenExtraPx,
                caja.bottom + margenExtraPx
            )
            if (expandida.contains(pxCompleto, pyCompleto)) {
                return capa
            }
        }
        return null
    }

    fun calcularRectImagenSuperpuesta(
        capa: ImagenSuperpuesta,
        anchoOverlay: Int,
        altoOverlay: Int,
        anchoCanvas: Float,
        altoCanvas: Float
    ): RectF {
        val ratioOverlay = if (altoOverlay > 0) anchoOverlay.toFloat() / altoOverlay.toFloat() else 1f
        val base = min(anchoCanvas, altoCanvas) * capa.escala.coerceIn(0.12f, 0.9f)
        val w: Float
        val h: Float
        if (ratioOverlay >= 1f) {
            w = base
            h = base / ratioOverlay
        } else {
            h = base
            w = base * ratioOverlay
        }
        val cx = capa.centroX.coerceIn(0.05f, 0.95f) * anchoCanvas
        val cy = capa.centroY.coerceIn(0.05f, 0.95f) * altoCanvas
        return RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
    }

    fun detectarPuntoArrastre(
        px: Float,
        py: Float,
        izq: Float,
        arriba: Float,
        der: Float,
        abajo: Float,
        radioEsquina: Float
    ): PuntoArrastre {
        return when {
            abs(px - izq) <= radioEsquina && abs(py - arriba) <= radioEsquina -> PuntoArrastre.SUP_IZQ
            abs(px - der) <= radioEsquina && abs(py - arriba) <= radioEsquina -> PuntoArrastre.SUP_DER
            abs(px - izq) <= radioEsquina && abs(py - abajo) <= radioEsquina -> PuntoArrastre.INF_IZQ
            abs(px - der) <= radioEsquina && abs(py - abajo) <= radioEsquina -> PuntoArrastre.INF_DER
            px in izq..der && py in arriba..abajo -> PuntoArrastre.CENTRO
            else -> PuntoArrastre.NINGUNO
        }
    }

    fun actualizarRecorte(
        actual: RectNormalizado,
        punto: PuntoArrastre,
        dxNorm: Float,
        dyNorm: Float,
        ratioDeseado: Float?,
        ratioImagen: Float
    ): RectNormalizado {
        val minTam = 0.15f
        var izq = actual.izq
        var arriba = actual.arriba
        var der = actual.der
        var abajo = actual.abajo

        when (punto) {
            PuntoArrastre.CENTRO -> {
                val w = der - izq
                val h = abajo - arriba
                izq = (izq + dxNorm).coerceIn(0f, 1f - w)
                arriba = (arriba + dyNorm).coerceIn(0f, 1f - h)
                der = izq + w
                abajo = arriba + h
                return RectNormalizado(izq, arriba, der, abajo)
            }
            PuntoArrastre.SUP_IZQ -> {
                izq = (izq + dxNorm).coerceIn(0f, der - minTam)
                arriba = (arriba + dyNorm).coerceIn(0f, abajo - minTam)
            }
            PuntoArrastre.SUP_DER -> {
                der = (der + dxNorm).coerceIn(izq + minTam, 1f)
                arriba = (arriba + dyNorm).coerceIn(0f, abajo - minTam)
            }
            PuntoArrastre.INF_IZQ -> {
                izq = (izq + dxNorm).coerceIn(0f, der - minTam)
                abajo = (abajo + dyNorm).coerceIn(arriba + minTam, 1f)
            }
            PuntoArrastre.INF_DER -> {
                der = (der + dxNorm).coerceIn(izq + minTam, 1f)
                abajo = (abajo + dyNorm).coerceIn(arriba + minTam, 1f)
            }
            PuntoArrastre.NINGUNO -> return actual
        }

        if (ratioDeseado != null) {
            val anchoNorm = (der - izq).coerceAtLeast(minTam)
            val altoCalculado = (anchoNorm * ratioImagen) / ratioDeseado
            if (arriba + altoCalculado <= 1f && altoCalculado >= minTam) {
                abajo = arriba + altoCalculado
            } else {
                val altoNorm = (abajo - arriba).coerceAtLeast(minTam)
                val anchoCalculado = (altoNorm * ratioDeseado) / ratioImagen
                if (izq + anchoCalculado <= 1f && anchoCalculado >= minTam) {
                    der = izq + anchoCalculado
                } else {
                    return actual
                }
            }
        }

        return RectNormalizado(izq, arriba, der, abajo)
    }

    fun ajustarARatio(ratioDeseado: Float, ratioImagen: Float): RectNormalizado {
        var w = 0.85f
        var h = (w * ratioImagen) / ratioDeseado
        if (h > 0.85f) {
            h = 0.85f
            w = (h * ratioDeseado) / ratioImagen
        }
        w = w.coerceIn(0.15f, 1f)
        h = h.coerceIn(0.15f, 1f)
        val izq = (1f - w) / 2f
        val arriba = (1f - h) / 2f
        return RectNormalizado(izq, arriba, izq + w, arriba + h)
    }

    fun crearMatrizEfecto(efecto: EfectoImagen): ColorMatrix? {
        return when (efecto) {
            EfectoImagen.ORIGINAL -> null
            EfectoImagen.BLANCO_Y_NEGRO -> ColorMatrix().apply { setSaturation(0f) }
            EfectoImagen.CONTRASTE -> {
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
            EfectoImagen.SEPIA -> ColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            EfectoImagen.FRIO -> ColorMatrix(
                floatArrayOf(
                    0.92f, 0f, 0f, 0f, 0f,
                    0f, 0.98f, 0f, 0f, 5f,
                    0f, 0f, 1.15f, 0f, 18f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            EfectoImagen.CALIDO -> ColorMatrix(
                floatArrayOf(
                    1.12f, 0f, 0f, 0f, 12f,
                    0f, 1.03f, 0f, 0f, 6f,
                    0f, 0f, 0.88f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            EfectoImagen.LUMINOSO -> ColorMatrix(
                floatArrayOf(
                    1.05f, 0f, 0f, 0f, 26f,
                    0f, 1.05f, 0f, 0f, 26f,
                    0f, 0f, 1.05f, 0f, 26f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
    }

    fun transformarBitmap(
        origen: Bitmap,
        rotacionGrados: Int,
        voltearHorizontal: Boolean,
        voltearVertical: Boolean
    ): Bitmap {
        val rotNorm = ((rotacionGrados % 360) + 360) % 360
        if (rotNorm == 0 && !voltearHorizontal && !voltearVertical) return origen
        val matriz = Matrix().apply {
            val sx = if (voltearHorizontal) -1f else 1f
            val sy = if (voltearVertical) -1f else 1f
            if (sx != 1f || sy != 1f) postScale(sx, sy)
            if (rotNorm != 0) postRotate(rotNorm.toFloat())
        }
        return runCatching {
            Bitmap.createBitmap(origen, 0, 0, origen.width, origen.height, matriz, true)
        }.getOrDefault(origen)
    }

    fun generarBitmapPixelado(origen: Bitmap, efecto: EfectoImagen): Bitmap {
        val bloqueMin = 30
        val ratio = origen.width.toFloat() / max(1, origen.height).toFloat()
        val anchoPeq: Int
        val altoPeq: Int
        if (ratio >= 1f) {
            altoPeq = max(6, bloqueMin)
            anchoPeq = max(6, (altoPeq * ratio).roundToInt())
        } else {
            anchoPeq = max(6, bloqueMin)
            altoPeq = max(6, (anchoPeq / ratio).roundToInt())
        }
        val reducido = Bitmap.createScaledBitmap(origen, anchoPeq, altoPeq, true)
        val matriz = crearMatrizEfecto(efecto) ?: return reducido
        val resultado = Bitmap.createBitmap(anchoPeq, altoPeq, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(resultado)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matriz) }
        canvas.drawBitmap(reducido, 0f, 0f, paint)
        return resultado
    }

    fun renderizarCapasEnCanvas(
        canvas: Canvas,
        ancho: Float,
        alto: Float,
        estado: EstadoEdicionImagen,
        bitmapPixelado: Bitmap?,
        bitmapSuperpuesto: Bitmap?,
        trazoLibreActivo: TrazoLibre? = null,
        trazoPixeladoActivo: TrazoPixelado? = null,
        figuraActiva: FiguraImagen? = null
    ) {
        val minDim = min(ancho, alto)

        val todosPixelados = if (trazoPixeladoActivo != null) {
            estado.trazosPixelados + trazoPixeladoActivo
        } else {
            estado.trazosPixelados
        }
        if (todosPixelados.isNotEmpty() && bitmapPixelado != null) {
            val shader = BitmapShader(
                bitmapPixelado,
                Shader.TileMode.CLAMP,
                Shader.TileMode.CLAMP
            )
            val matrizShader = Matrix().apply {
                setScale(
                    ancho / max(1, bitmapPixelado.width).toFloat(),
                    alto / max(1, bitmapPixelado.height).toFloat()
                )
            }
            shader.setLocalMatrix(matrizShader)
            val pincelPixel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = shader
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                isFilterBitmap = false
            }
            todosPixelados.forEach { trazo ->
                if (trazo.puntos.isEmpty()) return@forEach
                pincelPixel.strokeWidth = max(6f, trazo.grosorNorm * minDim)
                canvas.drawPath(construirRuta(trazo.puntos, ancho, alto), pincelPixel)
            }
        }

        val todosLibres = if (trazoLibreActivo != null) {
            estado.trazosLibres + trazoLibreActivo
        } else {
            estado.trazosLibres
        }
        if (todosLibres.isNotEmpty()) {
            val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            todosLibres.forEach { trazo ->
                if (trazo.puntos.isEmpty()) return@forEach
                pincel.color = trazo.colorArgb
                pincel.strokeWidth = max(2f, trazo.grosorNorm * minDim)
                canvas.drawPath(construirRuta(trazo.puntos, ancho, alto), pincel)
            }
        }

        val capaImg = estado.imagenSuperpuesta
        if (capaImg != null && bitmapSuperpuesto != null) {
            val rect = calcularRectImagenSuperpuesta(
                capa = capaImg,
                anchoOverlay = bitmapSuperpuesto.width,
                altoOverlay = bitmapSuperpuesto.height,
                anchoCanvas = ancho,
                altoCanvas = alto
            )
            val pincelImg = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(bitmapSuperpuesto, null, rect, pincelImg)
        }

        val todasFiguras = if (figuraActiva != null) {
            estado.figuras + figuraActiva
        } else {
            estado.figuras
        }
        todasFiguras.forEach { figura ->
            dibujarFigura(canvas, ancho, alto, figura)
        }

        estado.textos.forEach { capa ->
            val texto = capa.texto.trim()
            if (texto.isEmpty()) return@forEach
            val tamTexto = calcularTamanoTexto(ancho, alto, capa.escala)
            val pincelTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = capa.colorArgb
                textSize = tamTexto
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                setShadowLayer(
                    tamTexto * 0.14f,
                    0f,
                    tamTexto * 0.05f,
                    AndroidColor.argb(180, 0, 0, 0)
                )
            }
            val (cx, cy) = calcularCentroTextoPixel(capa.centroX, capa.centroY, ancho, alto)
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
            val pincelFondo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (capa.colorArgb == AndroidColor.BLACK) {
                    AndroidColor.argb(175, 255, 255, 255)
                } else {
                    AndroidColor.argb(135, 0, 0, 0)
                }
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(rectFondo, radioFondo, radioFondo, pincelFondo)

            val inicioCentroY = cy - altoBloque / 2f + altoLinea / 2f
            val correccionCentro = -(metricas.ascent + metricas.descent) / 2f
            lineas.forEachIndexed { idx, linea ->
                canvas.drawText(linea, cx, inicioCentroY + idx * altoLinea + correccionCentro, pincelTexto)
            }
        }
    }

    private fun construirRuta(puntos: List<PuntoNormalizado>, ancho: Float, alto: Float): Path {
        val ruta = Path()
        val p0 = puntos.first()
        val x0 = p0.x * ancho
        val y0 = p0.y * alto
        ruta.moveTo(x0, y0)
        if (puntos.size == 1) {
            ruta.lineTo(x0 + 0.5f, y0 + 0.5f)
            return ruta
        }
        for (i in 1 until puntos.size) {
            val prev = puntos[i - 1]
            val curr = puntos[i]
            val midX = (prev.x + curr.x) * 0.5f * ancho
            val midY = (prev.y + curr.y) * 0.5f * alto
            ruta.quadTo(prev.x * ancho, prev.y * alto, midX, midY)
        }
        val ultimo = puntos.last()
        ruta.lineTo(ultimo.x * ancho, ultimo.y * alto)
        return ruta
    }

    private fun dibujarFigura(canvas: Canvas, ancho: Float, alto: Float, figura: FiguraImagen) {
        val minDim = min(ancho, alto)
        val x1 = figura.x1 * ancho
        val y1 = figura.y1 * alto
        val x2 = figura.x2 * ancho
        val y2 = figura.y2 * alto
        val trazo = max(2f, figura.grosorNorm * minDim)
        val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = figura.colorArgb
            strokeWidth = trazo
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            style = if (figura.relleno && (figura.tipo == TipoFigura.RECTANGULO || figura.tipo == TipoFigura.CIRCULO)) {
                Paint.Style.FILL
            } else {
                Paint.Style.STROKE
            }
        }
        val izq = min(x1, x2)
        val arriba = min(y1, y2)
        val der = max(x1, x2)
        val abajo = max(y1, y2)
        when (figura.tipo) {
            TipoFigura.RECTANGULO -> canvas.drawRect(RectF(izq, arriba, der, abajo), pincel)
            TipoFigura.CIRCULO -> canvas.drawOval(RectF(izq, arriba, der, abajo), pincel)
            TipoFigura.LINEA -> canvas.drawLine(x1, y1, x2, y2, pincel)
            TipoFigura.FLECHA -> {
                canvas.drawLine(x1, y1, x2, y2, pincel)
                val angulo = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                val largoPunta = max(trazo * 3.8f, minDim * 0.045f)
                val apertura = 0.48
                val ax1 = x2 - (largoPunta * cos(angulo - apertura)).toFloat()
                val ay1 = y2 - (largoPunta * sin(angulo - apertura)).toFloat()
                val ax2 = x2 - (largoPunta * cos(angulo + apertura)).toFloat()
                val ay2 = y2 - (largoPunta * sin(angulo + apertura)).toFloat()
                canvas.drawLine(x2, y2, ax1, ay1, pincel)
                canvas.drawLine(x2, y2, ax2, ay2, pincel)
            }
        }
    }

    fun cargarBitmapEscalado(contexto: Context, uri: Uri, tamMax: Int): Bitmap? {
        return runCatching {
            val opcionesLimites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contexto.contentResolver.openInputStream(uri)?.use { flujo ->
                BitmapFactory.decodeStream(flujo, null, opcionesLimites)
            }
            val anchoOrig = opcionesLimites.outWidth
            val altoOrig = opcionesLimites.outHeight
            if (anchoOrig <= 0 || altoOrig <= 0) return null

            var muestra = 1
            while (anchoOrig / muestra > tamMax || altoOrig / muestra > tamMax) {
                muestra *= 2
            }

            val opcionesFinales = BitmapFactory.Options().apply {
                inSampleSize = muestra
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decodificado = contexto.contentResolver.openInputStream(uri)?.use { flujo ->
                BitmapFactory.decodeStream(flujo, null, opcionesFinales)
            } ?: return null

            val orientacion = contexto.contentResolver.openInputStream(uri)?.use { flujo ->
                ExifInterface(flujo).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val gradosExif = when (orientacion) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }

            if (gradosExif == 0f) {
                decodificado
            } else {
                val matriz = Matrix().apply { postRotate(gradosExif) }
                Bitmap.createBitmap(
                    decodificado, 0, 0,
                    decodificado.width, decodificado.height,
                    matriz, true
                )
            }
        }.getOrNull()
    }

    fun limpiarMetadatosExifYComprimir(
        contexto: Context,
        uriOrigen: Uri,
        perfil: PerfilCompresion
    ): Uri? {
        return runCatching {
            val limpio = cargarBitmapEscalado(contexto, uriOrigen, tamMax = perfil.maxDimImagen)
                ?: return null
            val carpeta = File(contexto.cacheDir, "fotos_camara").apply { mkdirs() }
            val archivo = File.createTempFile("limpia_", ".jpg", carpeta)
            FileOutputStream(archivo).use { salida ->
                limpio.compress(Bitmap.CompressFormat.JPEG, perfil.calidadJpeg, salida)
            }
            FileProvider.getUriForFile(
                contexto,
                "${contexto.packageName}.proveedor_archivos",
                archivo
            )
        }.getOrNull()
    }

    fun exportarImagenEditada(
        contexto: Context,
        uriOrigen: Uri,
        estado: EstadoEdicionImagen,
        bitmapSuperpuesto: Bitmap?,
        perfil: PerfilCompresion = PerfilCompresion.EQUILIBRADO
    ): Uri? {
        return runCatching {
            val base = cargarBitmapEscalado(contexto, uriOrigen, tamMax = perfil.maxDimImagen) ?: return null
            val transformado = transformarBitmap(
                base,
                estado.rotacionGrados,
                estado.voltearHorizontal,
                estado.voltearVertical
            )
            val lienzoCompleto = Bitmap.createBitmap(
                transformado.width,
                transformado.height,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(lienzoCompleto)
            val pincelBase = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                crearMatrizEfecto(estado.efecto)?.let { colorFilter = ColorMatrixColorFilter(it) }
            }
            canvas.drawBitmap(transformado, 0f, 0f, pincelBase)

            val bitmapPixelado = if (estado.trazosPixelados.isNotEmpty()) {
                generarBitmapPixelado(transformado, estado.efecto)
            } else {
                null
            }

            renderizarCapasEnCanvas(
                canvas = canvas,
                ancho = transformado.width.toFloat(),
                alto = transformado.height.toFloat(),
                estado = estado,
                bitmapPixelado = bitmapPixelado,
                bitmapSuperpuesto = bitmapSuperpuesto
            )

            val x = (estado.recorte.izq * lienzoCompleto.width).roundToInt()
                .coerceIn(0, lienzoCompleto.width - 1)
            val y = (estado.recorte.arriba * lienzoCompleto.height).roundToInt()
                .coerceIn(0, lienzoCompleto.height - 1)
            val w = (estado.recorte.ancho * lienzoCompleto.width).roundToInt()
                .coerceIn(1, lienzoCompleto.width - x)
            val h = (estado.recorte.alto * lienzoCompleto.height).roundToInt()
                .coerceIn(1, lienzoCompleto.height - y)

            val finalBitmap = Bitmap.createBitmap(lienzoCompleto, x, y, w, h)

            val carpeta = File(contexto.cacheDir, "fotos_camara").apply { mkdirs() }
            val archivo = File.createTempFile("editada_", ".jpg", carpeta)
            FileOutputStream(archivo).use { salida ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, perfil.calidadJpeg, salida)
            }
            FileProvider.getUriForFile(
                contexto,
                "${contexto.packageName}.proveedor_archivos",
                archivo
            )
        }.getOrNull()
    }
}
