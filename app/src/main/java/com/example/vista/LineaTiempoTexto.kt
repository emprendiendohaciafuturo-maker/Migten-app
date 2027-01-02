package com.example.vista

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private enum class ModoArrastreBloque {
    NINGUNO,
    MOVER,
    INICIO,
    FIN
}

@Composable
fun LineaTiempoTexto(
    textos: List<TextoVideo>,
    textoSeleccionadoId: Int?,
    inicioTotalMs: Long,
    finTotalMs: Long,
    posicionActualMs: Long,
    alBuscarTiempo: (Long) -> Unit,
    alSeleccionarTexto: (Int) -> Unit,
    alActualizarRango: (id: Int, nuevoInicioMs: Long, nuevoFinMs: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val densidad = LocalDensity.current
    val safeInicio = inicioTotalMs.coerceAtLeast(0L)
    val safeFin = max(safeInicio + 1000L, finTotalMs)
    val duracionSpanMs = (safeFin - safeInicio).coerceAtLeast(1000L)

    val colorReglaFondo = MaterialTheme.colorScheme.surfaceVariant
    val colorBorde = MaterialTheme.colorScheme.outline
    val colorPlayhead = MaterialTheme.colorScheme.primary
    val colorMarca = MaterialTheme.colorScheme.onSurfaceVariant
    val colorEtiquetaTiempo = MaterialTheme.colorScheme.onSurfaceVariant
    val colorBloqueSel = MaterialTheme.colorScheme.primary
    val colorTextoSel = MaterialTheme.colorScheme.onPrimary
    val colorBloqueNormal = MaterialTheme.colorScheme.surfaceVariant
    val colorTextoNormal = MaterialTheme.colorScheme.onSurface

    val alBuscarRef = rememberUpdatedState(alBuscarTiempo)
    val safeInicioRef = rememberUpdatedState(safeInicio)
    val safeFinRef = rememberUpdatedState(safeFin)
    val estadoScrollPistas = rememberScrollState()

    val indiceSeleccionado = remember(textos, textoSeleccionadoId) {
        textos.indexOfFirst { it.id == textoSeleccionadoId }
    }
    val altoPistaPx = with(densidad) { ALTO_PISTA_TIMELINE_DP.dp.toPx() }
    val separacionPistaPx = with(densidad) { ESPACIO_PISTAS_TIMELINE_DP.dp.toPx() }
    val altoVentanaPx = with(densidad) { ALTO_VENTANA_DOS_PISTAS_DP.dp.toPx() }

    LaunchedEffect(indiceSeleccionado, textos.size) {
        if (indiceSeleccionado >= 0 && textos.size > MAX_PISTAS_VISIBLES_TIMELINE) {
            val destino = calcularOffsetScrollPistaPx(
                indice = indiceSeleccionado,
                totalPistas = textos.size,
                altoPistaPx = altoPistaPx,
                separacionPx = separacionPistaPx,
                altoVentanaPx = altoVentanaPx
            )
            estadoScrollPistas.animateScrollTo(destino)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_linea_tiempo"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colorReglaFondo.copy(alpha = 0.55f))
                .border(1.dp, colorBorde, RoundedCornerShape(10.dp))
        ) {
            val anchoPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val fraccionPlayhead = MotorEditorVideo.tiempoAPosicionNorm(posicionActualMs, safeInicio, safeFin)
            val playheadXPx = (fraccionPlayhead * anchoPx).roundToInt()

            Box(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Regla superior de tiempo (tocar o arrastrar para mover el cabezal)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .background(colorReglaFondo)
                            .testTag("video_timeline_regla")
                            .pointerInput(safeInicio, safeFin, anchoPx) {
                                detectTapGestures { offset ->
                                    val t = MotorEditorVideo.posicionNormATiempo(
                                        offset.x / anchoPx,
                                        safeInicioRef.value,
                                        safeFinRef.value
                                    )
                                    alBuscarRef.value(t)
                                }
                            }
                            .pointerInput(safeInicio, safeFin, anchoPx) {
                                detectHorizontalDragGestures { cambio, _ ->
                                    cambio.consume()
                                    val t = MotorEditorVideo.posicionNormATiempo(
                                        cambio.position.x / anchoPx,
                                        safeInicioRef.value,
                                        safeFinRef.value
                                    )
                                    alBuscarRef.value(t)
                                }
                            }
                    ) {
                        val pasoMs = remember(duracionSpanMs) { calcularPasoMarcasMs(duracionSpanMs) }
                        val marcas = remember(safeInicio, safeFin, pasoMs) {
                            buildList {
                                var t = safeInicio
                                while (t <= safeFin) {
                                    add(t)
                                    t += pasoMs
                                }
                                if (lastOrNull() != safeFin) add(safeFin)
                            }
                        }

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Línea base
                            drawLine(
                                color = colorBorde,
                                start = Offset(0f, size.height - 1f),
                                end = Offset(size.width, size.height - 1f),
                                strokeWidth = 1.dp.toPx()
                            )
                            val totalSub = (duracionSpanMs / (pasoMs / 2L).coerceAtLeast(500L)).coerceIn(4L, 60L).toInt()
                            for (i in 0..totalSub) {
                                val x = (i.toFloat() / totalSub.toFloat()) * size.width
                                val esMayor = i % 2 == 0
                                drawLine(
                                    color = colorMarca.copy(alpha = if (esMayor) 0.7f else 0.35f),
                                    start = Offset(x, size.height - if (esMayor) 10.dp.toPx() else 5.dp.toPx()),
                                    end = Offset(x, size.height),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                        }

                        val maxEtiquetas = 5
                        val saltoEtiqueta = if (marcas.size <= maxEtiquetas) 1 else (marcas.size - 1 + maxEtiquetas - 2) / (maxEtiquetas - 1)
                        marcas.forEachIndexed { idx, t ->
                            val mostrar = idx == 0 || idx == marcas.lastIndex || idx % saltoEtiqueta == 0
                            if (!mostrar) return@forEachIndexed
                            val frac = MotorEditorVideo.tiempoAPosicionNorm(t, safeInicio, safeFin)
                            val xPx = (frac * anchoPx).roundToInt()
                            val anchoEstPx = with(densidad) { 40.dp.roundToPx() }
                            val offsetX = when (idx) {
                                0 -> with(densidad) { 4.dp.roundToPx() }
                                marcas.lastIndex -> (anchoPx.roundToInt() - anchoEstPx - with(densidad) { 4.dp.roundToPx() }).coerceAtLeast(0)
                                else -> (xPx - anchoEstPx / 2).coerceIn(0, (anchoPx.roundToInt() - anchoEstPx).coerceAtLeast(0))
                            }
                            Text(
                                text = formatearTiempoMs(t),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorEtiquetaTiempo,
                                modifier = Modifier
                                    .offset { IntOffset(offsetX, with(densidad) { 3.dp.roundToPx() }) }
                            )
                        }
                    }

                    // Pistas apiladas de textos (máximo 2 visibles con scroll interno)
                    if (textos.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = ALTO_VENTANA_DOS_PISTAS_DP.dp)
                                .verticalScroll(estadoScrollPistas)
                                .padding(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(ESPACIO_PISTAS_TIMELINE_DP.dp)
                        ) {
                            textos.forEachIndexed { indice, capa ->
                                val seleccionado = capa.id == textoSeleccionadoId
                                val etiqueta = capa.texto.trim().take(16).ifEmpty {
                                    stringResource(R.string.video_texto_etiqueta_item, indice + 1)
                                }
                                PistaBloqueTexto(
                                    capa = capa,
                                    etiqueta = etiqueta,
                                    seleccionado = seleccionado,
                                    inicioTotalMs = safeInicio,
                                    finTotalMs = safeFin,
                                    anchoPx = anchoPx,
                                    colorBloque = if (seleccionado) colorBloqueSel else colorBloqueNormal,
                                    colorTexto = if (seleccionado) colorTextoSel else colorTextoNormal,
                                    colorBorde = if (seleccionado) colorBloqueSel else colorBorde,
                                    alSeleccionar = {
                                        alSeleccionarTexto(capa.id)
                                        alBuscarTiempo(capa.inicioMs.coerceIn(safeInicio, safeFin))
                                    },
                                    alActualizar = { ini, fin ->
                                        alActualizarRango(capa.id, ini, fin)
                                    },
                                    alMoverCabezal = alBuscarTiempo
                                )
                            }
                        }
                    }
                }

                // Línea vertical del cabezal sincronizada en regla y pistas
                Box(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((playheadXPx - 1).coerceAtLeast(0), 0) }
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(colorPlayhead)
                    )
                }
            }
        }

        Text(
            text = if (textos.size > MAX_PISTAS_VISIBLES_TIMELINE) {
                stringResource(R.string.video_timeline_mas_pistas, textos.size)
            } else {
                stringResource(R.string.video_timeline_ayuda)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("video_timeline_estado_pistas")
        )
    }
}

@Composable
private fun PistaBloqueTexto(
    capa: TextoVideo,
    etiqueta: String,
    seleccionado: Boolean,
    inicioTotalMs: Long,
    finTotalMs: Long,
    anchoPx: Float,
    colorBloque: Color,
    colorTexto: Color,
    colorBorde: Color,
    alSeleccionar: () -> Unit,
    alActualizar: (Long, Long) -> Unit,
    alMoverCabezal: (Long) -> Unit
) {
    val densidad = LocalDensity.current
    val duracionTotal = (finTotalMs - inicioTotalMs).coerceAtLeast(1L)
    val fracIni = MotorEditorVideo.tiempoAPosicionNorm(capa.inicioMs, inicioTotalMs, finTotalMs)
    val fracFin = MotorEditorVideo.tiempoAPosicionNorm(capa.finMs, inicioTotalMs, finTotalMs)

    val anchoMinPx = with(densidad) { 44.dp.toPx() }
    val xIniPx = (fracIni * anchoPx).roundToInt()
    val anchoBloquePx = max(anchoMinPx, (fracFin - fracIni) * anchoPx).roundToInt()
        .coerceAtMost(anchoPx.roundToInt().coerceAtLeast(1))
    val xSeguroPx = xIniPx.coerceIn(0, (anchoPx.roundToInt() - anchoBloquePx).coerceAtLeast(0))

    val anchoAsaPx = with(densidad) { 18.dp.toPx() }
    var modoArrastre by remember { mutableStateOf(ModoArrastreBloque.NINGUNO) }
    var inicioBase by remember { mutableStateOf(capa.inicioMs) }
    var finBase by remember { mutableStateOf(capa.finMs) }
    var acumuladoPx by remember { mutableStateOf(0f) }

    val capaRef = rememberUpdatedState(capa)
    val anchoBloqueRef = rememberUpdatedState(anchoBloquePx.toFloat())
    val alActualizarRef = rememberUpdatedState(alActualizar)
    val alSeleccionarRef = rememberUpdatedState(alSeleccionar)
    val alMoverCabezalRef = rememberUpdatedState(alMoverCabezal)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 0.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(xSeguroPx, 0) }
                .width(with(densidad) { anchoBloquePx.toDp() })
                .height(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colorBloque)
                .border(
                    width = if (seleccionado) 1.5.dp else 1.dp,
                    color = colorBorde,
                    shape = RoundedCornerShape(8.dp)
                )
                .testTag("video_timeline_bloque_${capa.id}")
                .pointerInput(capa.id) {
                    detectTapGestures {
                        alSeleccionarRef.value()
                    }
                }
                .pointerInput(capa.id, inicioTotalMs, finTotalMs, anchoPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            alSeleccionarRef.value()
                            inicioBase = capaRef.value.inicioMs
                            finBase = capaRef.value.finMs
                            acumuladoPx = 0f
                            val bw = anchoBloqueRef.value
                            modoArrastre = when {
                                bw > anchoAsaPx * 2.2f && offset.x <= anchoAsaPx -> ModoArrastreBloque.INICIO
                                bw > anchoAsaPx * 2.2f && offset.x >= bw - anchoAsaPx -> ModoArrastreBloque.FIN
                                else -> ModoArrastreBloque.MOVER
                            }
                        },
                        onDragEnd = { modoArrastre = ModoArrastreBloque.NINGUNO },
                        onDragCancel = { modoArrastre = ModoArrastreBloque.NINGUNO },
                        onHorizontalDrag = { cambio, dragAmount ->
                            cambio.consume()
                            acumuladoPx += dragAmount
                            val deltaMs = ((acumuladoPx / anchoPx) * duracionTotal.toFloat()).roundToLong()
                            val (nuevoIni, nuevoFin) = when (modoArrastre) {
                                ModoArrastreBloque.MOVER -> MotorEditorVideo.desplazarBloqueTiempo(
                                    inicioBase, finBase, deltaMs, inicioTotalMs, finTotalMs
                                )
                                ModoArrastreBloque.INICIO -> MotorEditorVideo.redimensionarInicioBloque(
                                    inicioBase + deltaMs, finBase, inicioTotalMs, finTotalMs
                                )
                                ModoArrastreBloque.FIN -> MotorEditorVideo.redimensionarFinBloque(
                                    inicioBase, finBase + deltaMs, inicioTotalMs, finTotalMs
                                )
                                ModoArrastreBloque.NINGUNO -> inicioBase to finBase
                            }
                            alActualizarRef.value(nuevoIni, nuevoFin)
                            val focoMs = if (modoArrastre == ModoArrastreBloque.FIN) nuevoFin else nuevoIni
                            alMoverCabezalRef.value(focoMs)
                        }
                    )
                }
        ) {
            // Asa izquierda
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(8.dp)
                    .fillMaxHeight()
                    .background(colorTexto.copy(alpha = if (seleccionado) 0.18f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(colorTexto.copy(alpha = 0.7f))
                )
            }

            // Etiqueta central
            Text(
                text = etiqueta,
                style = MaterialTheme.typography.labelMedium,
                color = colorTexto,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 12.dp)
            )

            // Asa derecha
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(8.dp)
                    .fillMaxHeight()
                    .background(colorTexto.copy(alpha = if (seleccionado) 0.18f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(colorTexto.copy(alpha = 0.7f))
                )
            }
        }
    }
}

private fun calcularPasoMarcasMs(duracionMs: Long): Long {
    return when {
        duracionMs <= 10_000L -> 2_000L
        duracionMs <= 30_000L -> 5_000L
        duracionMs <= 60_000L -> 10_000L
        duracionMs <= 180_000L -> 30_000L
        else -> 60_000L
    }
}

internal const val MAX_PISTAS_VISIBLES_TIMELINE = 2
internal const val ALTO_PISTA_TIMELINE_DP = 48f
internal const val ESPACIO_PISTAS_TIMELINE_DP = 2f
internal const val ALTO_VENTANA_DOS_PISTAS_DP = 102f

/**
 * Calcula el desplazamiento vertical en píxeles para mostrar la pista seleccionada
 * dentro de la ventana fija de 2 pistas visibles, acotado al rango desplazable.
 */
internal fun calcularOffsetScrollPistaPx(
    indice: Int,
    totalPistas: Int,
    altoPistaPx: Float,
    separacionPx: Float,
    altoVentanaPx: Float
): Int {
    if (totalPistas <= MAX_PISTAS_VISIBLES_TIMELINE || indice <= 0) return 0
    val paso = (altoPistaPx + separacionPx).coerceAtLeast(1f)
    val altoTotal = (totalPistas * altoPistaPx) + ((totalPistas - 1).coerceAtLeast(0) * separacionPx)
    val maxScroll = (altoTotal - altoVentanaPx).coerceAtLeast(0f)
    val indiceSeguro = indice.coerceIn(0, totalPistas - 1)
    val posicionPista = indiceSeguro * paso
    return (posicionPista - altoVentanaPx + altoPistaPx).coerceIn(0f, maxScroll).roundToInt()
}
