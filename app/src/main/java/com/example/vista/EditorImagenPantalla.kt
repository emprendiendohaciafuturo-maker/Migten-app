package com.example.vista

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.datos.AlmacenPreferencias
import com.example.datos.PerfilCompresion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EditorImagenPantalla(
    uriImagen: Uri,
    estadoInicial: EstadoEdicionImagen = EstadoEdicionImagen(),
    perfilInicial: PerfilCompresion = PerfilCompresion.EQUILIBRADO,
    alCambiarPerfil: (PerfilCompresion) -> Unit = {},
    alGuardarBorrador: ((EstadoEdicionImagen) -> Unit)? = null,
    alConfirmar: (Uri) -> Unit,
    alCancelar: () -> Unit,
    alMostrarError: (String) -> Unit
) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val densidad = LocalDensity.current

    val mensajeErrorCargar = stringResource(R.string.editor_error_cargar)
    val mensajeErrorGuardar = stringResource(R.string.editor_error_guardar)
    val mensajeErrorOverlay = stringResource(R.string.editor_imagen_error_cargar)
    val textoPorDefecto = stringResource(R.string.editor_texto_por_defecto)

    var bitmapOriginal by remember(uriImagen) { mutableStateOf<Bitmap?>(null) }
    var cargando by remember(uriImagen) { mutableStateOf(true) }
    var guardando by remember { mutableStateOf(false) }
    var mostrarDialogoSalir by remember { mutableStateOf(false) }
    var perfilCompresion by remember(perfilInicial) { mutableStateOf(perfilInicial) }

    val historial = remember(uriImagen, estadoInicial) { HistorialEditor(estadoInicial = estadoInicial) }
    var estadoEdicion by remember(uriImagen, estadoInicial) { mutableStateOf(historial.actual) }
    var revisionHistorial by remember(uriImagen, estadoInicial) { mutableIntStateOf(0) }

    var herramientaActiva by remember(uriImagen, estadoInicial) {
        mutableStateOf(
            if (estadoInicial.textos.isNotEmpty() || estadoInicial.figuras.isNotEmpty()) {
                HerramientaEditor.TEXTO
            } else {
                HerramientaEditor.RECORTAR
            }
        )
    }
    var textoSeleccionadoId by remember(uriImagen, estadoInicial) {
        mutableStateOf(estadoInicial.textos.firstOrNull()?.id)
    }
    var siguienteIdTexto by remember(uriImagen, estadoInicial) {
        mutableIntStateOf((estadoInicial.textos.maxOfOrNull { it.id } ?: 0) + 1)
    }
    var bitmapSuperpuesto by remember(uriImagen) { mutableStateOf<Bitmap?>(null) }

    var colorPincelArgb by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var grosorPincelNorm by remember { mutableFloatStateOf(0.014f) }
    var grosorPixelNorm by remember { mutableFloatStateOf(0.06f) }

    var tipoFiguraActiva by remember { mutableStateOf(TipoFigura.RECTANGULO) }
    var colorFiguraArgb by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var figuraRelleno by remember { mutableStateOf(false) }
    var grosorFiguraNorm by remember { mutableFloatStateOf(0.012f) }

    var trazoLibreActivo by remember { mutableStateOf<TrazoLibre?>(null) }
    var trazoPixeladoActivo by remember { mutableStateOf<TrazoPixelado?>(null) }
    var figuraActiva by remember { mutableStateOf<FiguraImagen?>(null) }

    val registrarEstado: (EstadoEdicionImagen) -> Unit = { nuevo ->
        historial.registrar(nuevo)
        estadoEdicion = historial.actual
        revisionHistorial++
    }

    val ejecutarDeshacer: () -> Unit = {
        estadoEdicion = historial.deshacer()
        revisionHistorial++
        if (textoSeleccionadoId != null && estadoEdicion.textos.none { it.id == textoSeleccionadoId }) {
            textoSeleccionadoId = estadoEdicion.textos.lastOrNull()?.id
        }
    }

    val ejecutarRehacer: () -> Unit = {
        estadoEdicion = historial.rehacer()
        revisionHistorial++
        if (textoSeleccionadoId != null && estadoEdicion.textos.none { it.id == textoSeleccionadoId }) {
            textoSeleccionadoId = estadoEdicion.textos.lastOrNull()?.id
        }
    }

    val puedeDeshacer = remember(revisionHistorial) { historial.puedeDeshacer }
    val puedeRehacer = remember(revisionHistorial) { historial.puedeRehacer }

    val lanzadorOverlay = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            alcance.launch {
                val bmp = withContext(Dispatchers.IO) {
                    MotorEditorImagen.cargarBitmapEscalado(contexto, uri, tamMax = 1024)
                }
                if (bmp != null) {
                    bitmapSuperpuesto = bmp
                    val r = estadoEdicion.recorte
                    registrarEstado(
                        estadoEdicion.copy(
                            imagenSuperpuesta = ImagenSuperpuesta(
                                uriTexto = uri.toString(),
                                centroX = r.izq + r.ancho * 0.5f,
                                centroY = r.arriba + r.alto * 0.5f
                            )
                        )
                    )
                } else {
                    alMostrarError(mensajeErrorOverlay)
                }
            }
        }
    }

    LaunchedEffect(uriImagen) {
        cargando = true
        val cargado = withContext(Dispatchers.IO) {
            MotorEditorImagen.cargarBitmapEscalado(contexto, uriImagen, tamMax = 1600)
        }
        if (cargado != null) {
            bitmapOriginal = cargado
        } else {
            alMostrarError(mensajeErrorCargar)
            alCancelar()
        }
        cargando = false
    }

    val uriOverlayActual = estadoEdicion.imagenSuperpuesta?.uriTexto
    LaunchedEffect(uriOverlayActual) {
        if (uriOverlayActual == null) {
            bitmapSuperpuesto = null
        } else if (bitmapSuperpuesto == null) {
            bitmapSuperpuesto = withContext(Dispatchers.IO) {
                MotorEditorImagen.cargarBitmapEscalado(contexto, Uri.parse(uriOverlayActual), tamMax = 1024)
            }
        }
    }

    val intentarSalir: () -> Unit = {
        if (!guardando) {
            if (alGuardarBorrador != null && historial.puedeDeshacer) {
                mostrarDialogoSalir = true
            } else {
                alCancelar()
            }
        }
    }

    BackHandler(enabled = !guardando) { intentarSalir() }

    val bitmapTransformado = remember(
        bitmapOriginal,
        estadoEdicion.rotacionGrados,
        estadoEdicion.voltearHorizontal,
        estadoEdicion.voltearVertical
    ) {
        val base = bitmapOriginal ?: return@remember null
        MotorEditorImagen.transformarBitmap(
            origen = base,
            rotacionGrados = estadoEdicion.rotacionGrados,
            voltearHorizontal = estadoEdicion.voltearHorizontal,
            voltearVertical = estadoEdicion.voltearVertical
        )
    }

    val bitmapPixelado = remember(bitmapTransformado, estadoEdicion.efecto) {
        val base = bitmapTransformado ?: return@remember null
        MotorEditorImagen.generarBitmapPixelado(base, estadoEdicion.efecto)
    }

    val filtroPaint = remember(estadoEdicion.efecto) {
        MotorEditorImagen.crearMatrizEfecto(estadoEdicion.efecto)?.let {
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(it)
            }
        } ?: Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }

    val estadoActualRef = rememberUpdatedState(estadoEdicion)
    val herramientaRef = rememberUpdatedState(herramientaActiva)
    val seleccionadoIdRef = rememberUpdatedState(textoSeleccionadoId)
    val colorPincelRef = rememberUpdatedState(colorPincelArgb)
    val grosorPincelRef = rememberUpdatedState(grosorPincelNorm)
    val grosorPixelRef = rememberUpdatedState(grosorPixelNorm)
    val tipoFiguraRef = rememberUpdatedState(tipoFiguraActiva)
    val colorFiguraRef = rememberUpdatedState(colorFiguraArgb)
    val figuraRellenoRef = rememberUpdatedState(figuraRelleno)
    val grosorFiguraRef = rememberUpdatedState(grosorFiguraNorm)

    val pistaModo = when (herramientaActiva) {
        HerramientaEditor.RECORTAR -> R.string.editor_pista_recortar
        HerramientaEditor.ROTAR -> R.string.editor_pista_rotar
        HerramientaEditor.TEXTO -> R.string.editor_pista_texto
        HerramientaEditor.IMAGEN -> R.string.editor_pista_imagen
        HerramientaEditor.FIGURAS -> R.string.editor_pista_figuras
        HerramientaEditor.DIBUJO -> R.string.editor_pista_dibujo
        HerramientaEditor.PIXELADO -> R.string.editor_pista_pixelado
        HerramientaEditor.EFECTOS -> R.string.editor_pista_efectos
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("editor_imagen_pantalla"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Barra superior: Cancelar | Deshacer | Rehacer | Usar imagen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = intentarSalir,
                    enabled = !guardando,
                    modifier = Modifier.testTag("editor_boton_cancelar")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.editor_cancelar),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = ejecutarDeshacer,
                        enabled = puedeDeshacer && !guardando,
                        modifier = Modifier.testTag("editor_boton_deshacer")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = stringResource(R.string.editor_deshacer),
                            tint = if (puedeDeshacer) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.outline
                        )
                    }
                    IconButton(
                        onClick = ejecutarRehacer,
                        enabled = puedeRehacer && !guardando,
                        modifier = Modifier.testTag("editor_boton_rehacer")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Redo,
                            contentDescription = stringResource(R.string.editor_rehacer),
                            tint = if (puedeRehacer) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.outline
                        )
                    }
                }

                Button(
                    onClick = {
                        if (guardando) return@Button
                        guardando = true
                        val snapshot = estadoEdicion
                        val overlayBmp = bitmapSuperpuesto
                        val perfilSnap = perfilCompresion
                        alcance.launch {
                            val uriEditada = withContext(Dispatchers.IO) {
                                MotorEditorImagen.exportarImagenEditada(
                                    contexto = contexto,
                                    uriOrigen = uriImagen,
                                    estado = snapshot,
                                    bitmapSuperpuesto = overlayBmp,
                                    perfil = perfilSnap
                                )
                            }
                            guardando = false
                            if (uriEditada != null) alConfirmar(uriEditada) else alMostrarError(mensajeErrorGuardar)
                        }
                    },
                    enabled = !cargando && !guardando && bitmapTransformado != null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("editor_boton_confirmar")
                ) {
                    if (guardando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.editor_enviar))
                    }
                }
            }

            // Vista previa: completa en Recortar; recortada exactamente en el resto de herramientas
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (cargando || bitmapTransformado == null) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                } else {
                    val mostrarRecorteVisual = herramientaActiva != HerramientaEditor.RECORTAR
                    val rectVista = if (mostrarRecorteVisual) estadoEdicion.recorte else RectNormalizado()
                    val ratioImagenCompleta =
                        bitmapTransformado.width.toFloat() / bitmapTransformado.height.toFloat()
                    val ratioViewport = ratioImagenCompleta * (rectVista.ancho / rectVista.alto)

                    val maxW = constraints.maxWidth.toFloat()
                    val maxH = constraints.maxHeight.toFloat()
                    val (anchoPx, altoPx) = if (maxW / maxH > ratioViewport) {
                        (maxH * ratioViewport) to maxH
                    } else {
                        maxW to (maxW / ratioViewport)
                    }
                    // Escala de la imagen completa cuando se proyecta en el viewport actual
                    val anchoCompletoPx = anchoPx / rectVista.ancho
                    val altoCompletoPx = altoPx / rectVista.alto
                    val offsetXCompletoPx = -rectVista.izq * anchoCompletoPx
                    val offsetYCompletoPx = -rectVista.arriba * altoCompletoPx

                    val anchoDp = with(densidad) { anchoPx.toDp() }
                    val altoDp = with(densidad) { altoPx.toDp() }
                    val radioEsquinaPx = with(densidad) { 28.dp.toPx() }
                    var puntoActivo by remember { mutableStateOf(PuntoArrastre.NINGUNO) }
                    var borradorEstado by remember { mutableStateOf<EstadoEdicionImagen?>(null) }

                    Box(
                        modifier = Modifier
                            .size(width = anchoDp, height = altoDp)
                            .pointerInput(anchoPx, altoPx, rectVista, mostrarRecorteVisual) {
                                detectTapGestures { toque ->
                                    val actual = estadoActualRef.value
                                    val pxComp = toque.x / rectVista.ancho + rectVista.izq * anchoCompletoPx
                                    val pyComp = toque.y / rectVista.alto + rectVista.arriba * altoCompletoPx
                                    val pX = toque.x - offsetXCompletoPx
                                    val pY = toque.y - offsetYCompletoPx
                                    val tocado = MotorEditorImagen.encontrarTextoEnPunto(
                                        textos = actual.textos,
                                        pxCompleto = if (mostrarRecorteVisual) pX else pxComp,
                                        pyCompleto = if (mostrarRecorteVisual) pY else pyComp,
                                        anchoCompleto = anchoCompletoPx,
                                        altoCompleto = altoCompletoPx,
                                        margenExtraPx = 20f
                                    )
                                    if (tocado != null) {
                                        textoSeleccionadoId = tocado.id
                                        herramientaActiva = HerramientaEditor.TEXTO
                                    }
                                }
                            }
                            .pointerInput(anchoPx, altoPx, ratioImagenCompleta, rectVista, mostrarRecorteVisual) {
                                detectDragGestures(
                                    onDragStart = { inicio ->
                                        val actual = estadoActualRef.value
                                        val pNorm = MotorEditorImagen.mapearViewportAImagenNorm(
                                            inicio.x / anchoPx,
                                            inicio.y / altoPx,
                                            rectVista
                                        )
                                        when (herramientaRef.value) {
                                            HerramientaEditor.RECORTAR -> {
                                                val r = actual.recorte
                                                puntoActivo = MotorEditorImagen.detectarPuntoArrastre(
                                                    px = inicio.x,
                                                    py = inicio.y,
                                                    izq = r.izq * anchoPx,
                                                    arriba = r.arriba * altoPx,
                                                    der = r.der * anchoPx,
                                                    abajo = r.abajo * altoPx,
                                                    radioEsquina = radioEsquinaPx
                                                )
                                                borradorEstado = actual
                                            }
                                            HerramientaEditor.TEXTO -> {
                                                val pCompX = inicio.x - offsetXCompletoPx
                                                val pCompY = inicio.y - offsetYCompletoPx
                                                val tocado = MotorEditorImagen.encontrarTextoEnPunto(
                                                    actual.textos, pCompX, pCompY, anchoCompletoPx, altoCompletoPx, 24f
                                                )
                                                if (tocado != null) {
                                                    textoSeleccionadoId = tocado.id
                                                }
                                                borradorEstado = actual
                                            }
                                            HerramientaEditor.IMAGEN -> borradorEstado = actual
                                            HerramientaEditor.FIGURAS -> {
                                                figuraActiva = FiguraImagen(
                                                    tipo = tipoFiguraRef.value,
                                                    x1 = pNorm.x,
                                                    y1 = pNorm.y,
                                                    x2 = pNorm.x,
                                                    y2 = pNorm.y,
                                                    colorArgb = colorFiguraRef.value,
                                                    relleno = figuraRellenoRef.value,
                                                    grosorNorm = grosorFiguraRef.value
                                                )
                                            }
                                            HerramientaEditor.DIBUJO -> {
                                                trazoLibreActivo = TrazoLibre(
                                                    puntos = listOf(pNorm),
                                                    colorArgb = colorPincelRef.value,
                                                    grosorNorm = grosorPincelRef.value
                                                )
                                            }
                                            HerramientaEditor.PIXELADO -> {
                                                trazoPixeladoActivo = TrazoPixelado(
                                                    puntos = listOf(pNorm),
                                                    grosorNorm = grosorPixelRef.value
                                                )
                                            }
                                            else -> Unit
                                        }
                                    },
                                    onDrag = { cambio, arrastre ->
                                        cambio.consume()
                                        val actual = estadoActualRef.value
                                        val pNorm = MotorEditorImagen.mapearViewportAImagenNorm(
                                            cambio.position.x / anchoPx,
                                            cambio.position.y / altoPx,
                                            rectVista
                                        )
                                        val dxComp = arrastre.x / anchoCompletoPx
                                        val dyComp = arrastre.y / altoCompletoPx
                                        when (herramientaRef.value) {
                                            HerramientaEditor.RECORTAR -> {
                                                if (puntoActivo != PuntoArrastre.NINGUNO) {
                                                    val nuevoRecorte = MotorEditorImagen.actualizarRecorte(
                                                        actual = actual.recorte,
                                                        punto = puntoActivo,
                                                        dxNorm = arrastre.x / anchoPx,
                                                        dyNorm = arrastre.y / altoPx,
                                                        ratioDeseado = actual.proporcion.ratio,
                                                        ratioImagen = ratioImagenCompleta
                                                    )
                                                    estadoEdicion = actual.copy(recorte = nuevoRecorte)
                                                }
                                            }
                                            HerramientaEditor.TEXTO -> {
                                                val idSel = seleccionadoIdRef.value
                                                if (idSel != null) {
                                                    estadoEdicion = actual.copy(
                                                        textos = actual.textos.map { capa ->
                                                            if (capa.id == idSel) {
                                                                capa.copy(
                                                                    centroX = (capa.centroX + dxComp).coerceIn(0.05f, 0.95f),
                                                                    centroY = (capa.centroY + dyComp).coerceIn(0.05f, 0.95f)
                                                                )
                                                            } else capa
                                                        }
                                                    )
                                                }
                                            }
                                            HerramientaEditor.IMAGEN -> {
                                                val capa = actual.imagenSuperpuesta
                                                if (capa != null) {
                                                    estadoEdicion = actual.copy(
                                                        imagenSuperpuesta = capa.copy(
                                                            centroX = (capa.centroX + dxComp).coerceIn(0.05f, 0.95f),
                                                            centroY = (capa.centroY + dyComp).coerceIn(0.05f, 0.95f)
                                                        )
                                                    )
                                                }
                                            }
                                            HerramientaEditor.FIGURAS -> {
                                                figuraActiva = figuraActiva?.copy(x2 = pNorm.x, y2 = pNorm.y)
                                            }
                                            HerramientaEditor.DIBUJO -> {
                                                trazoLibreActivo = trazoLibreActivo?.let {
                                                    it.copy(puntos = it.puntos + pNorm)
                                                }
                                            }
                                            HerramientaEditor.PIXELADO -> {
                                                trazoPixeladoActivo = trazoPixeladoActivo?.let {
                                                    it.copy(puntos = it.puntos + pNorm)
                                                }
                                            }
                                            else -> Unit
                                        }
                                    },
                                    onDragEnd = {
                                        when (herramientaRef.value) {
                                            HerramientaEditor.RECORTAR,
                                            HerramientaEditor.TEXTO,
                                            HerramientaEditor.IMAGEN -> {
                                                val antes = borradorEstado
                                                val despues = estadoEdicion
                                                if (antes != null && antes != despues) {
                                                    estadoEdicion = antes
                                                    historial.registrar(despues)
                                                    estadoEdicion = historial.actual
                                                    revisionHistorial++
                                                }
                                                borradorEstado = null
                                                puntoActivo = PuntoArrastre.NINGUNO
                                            }
                                            HerramientaEditor.FIGURAS -> {
                                                figuraActiva?.let { fig ->
                                                    val dx = kotlin.math.abs(fig.x2 - fig.x1)
                                                    val dy = kotlin.math.abs(fig.y2 - fig.y1)
                                                    if (dx > 0.015f || dy > 0.015f) {
                                                        val actual = estadoActualRef.value
                                                        registrarEstado(actual.copy(figuras = actual.figuras + fig))
                                                    }
                                                }
                                                figuraActiva = null
                                            }
                                            HerramientaEditor.DIBUJO -> {
                                                trazoLibreActivo?.let { trazo ->
                                                    if (trazo.puntos.isNotEmpty()) {
                                                        val actual = estadoActualRef.value
                                                        registrarEstado(actual.copy(trazosLibres = actual.trazosLibres + trazo))
                                                    }
                                                }
                                                trazoLibreActivo = null
                                            }
                                            HerramientaEditor.PIXELADO -> {
                                                trazoPixeladoActivo?.let { trazo ->
                                                    if (trazo.puntos.isNotEmpty()) {
                                                        val actual = estadoActualRef.value
                                                        registrarEstado(actual.copy(trazosPixelados = actual.trazosPixelados + trazo))
                                                    }
                                                }
                                                trazoPixeladoActivo = null
                                            }
                                            else -> Unit
                                        }
                                    },
                                    onDragCancel = {
                                        trazoLibreActivo = null
                                        trazoPixeladoActivo = null
                                        figuraActiva = null
                                        borradorEstado = null
                                        puntoActivo = PuntoArrastre.NINGUNO
                                    }
                                )
                            }
                    ) {
                        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                            drawIntoCanvas { canvas ->
                                val nc = canvas.nativeCanvas
                                nc.save()
                                nc.clipRect(0f, 0f, size.width, size.height)
                                nc.translate(offsetXCompletoPx, offsetYCompletoPx)
                                nc.drawBitmap(
                                    bitmapTransformado,
                                    null,
                                    RectF(0f, 0f, anchoCompletoPx, altoCompletoPx),
                                    filtroPaint
                                )
                                MotorEditorImagen.renderizarCapasEnCanvas(
                                    canvas = nc,
                                    ancho = anchoCompletoPx,
                                    alto = altoCompletoPx,
                                    estado = estadoEdicion,
                                    bitmapPixelado = bitmapPixelado,
                                    bitmapSuperpuesto = bitmapSuperpuesto,
                                    trazoLibreActivo = trazoLibreActivo,
                                    trazoPixeladoActivo = trazoPixeladoActivo,
                                    figuraActiva = figuraActiva
                                )
                                nc.restore()
                            }

                            // Guía punteada en texto seleccionado
                            if (herramientaActiva == HerramientaEditor.TEXTO) {
                                estadoEdicion.textos.firstOrNull { it.id == textoSeleccionadoId }?.let { sel ->
                                    MotorEditorImagen.calcularCajaTextoImagen(sel, anchoCompletoPx, altoCompletoPx)?.let { r ->
                                        drawRect(
                                            color = Color.White.copy(alpha = 0.92f),
                                            topLeft = Offset(r.left + offsetXCompletoPx, r.top + offsetYCompletoPx),
                                            size = Size(r.width(), r.height()),
                                            style = Stroke(
                                                width = 1.8.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                            )
                                        )
                                    }
                                }
                            }

                            // Guía punteada en imagen superpuesta
                            val capaImg = estadoEdicion.imagenSuperpuesta
                            val bmpImg = bitmapSuperpuesto
                            if (herramientaActiva == HerramientaEditor.IMAGEN && capaImg != null && bmpImg != null) {
                                val r = MotorEditorImagen.calcularRectImagenSuperpuesta(
                                    capaImg, bmpImg.width, bmpImg.height, anchoCompletoPx, altoCompletoPx
                                )
                                drawRect(
                                    color = Color.White.copy(alpha = 0.92f),
                                    topLeft = Offset(r.left + offsetXCompletoPx, r.top + offsetYCompletoPx),
                                    size = Size(r.width(), r.height()),
                                    style = Stroke(
                                        width = 1.8.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                    )
                                )
                            }

                            // Marco de recorte en pestaña Recortar
                            if (herramientaActiva == HerramientaEditor.RECORTAR) {
                                val r = estadoEdicion.recorte
                                val izq = r.izq * size.width
                                val arriba = r.arriba * size.height
                                val der = r.der * size.width
                                val abajo = r.abajo * size.height
                                val sombra = Color.Black.copy(alpha = 0.56f)

                                drawRect(sombra, Offset.Zero, Size(size.width, arriba))
                                drawRect(sombra, Offset(0f, abajo), Size(size.width, size.height - abajo))
                                drawRect(sombra, Offset(0f, arriba), Size(izq, abajo - arriba))
                                drawRect(sombra, Offset(der, arriba), Size(size.width - der, abajo - arriba))

                                drawRect(
                                    color = Color.White,
                                    topLeft = Offset(izq, arriba),
                                    size = Size(der - izq, abajo - arriba),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                                val wTercio = (der - izq) / 3f
                                val hTercio = (abajo - arriba) / 3f
                                val gridColor = Color.White.copy(alpha = 0.45f)
                                for (i in 1..2) {
                                    drawLine(gridColor, Offset(izq + wTercio * i, arriba), Offset(izq + wTercio * i, abajo), 1.dp.toPx())
                                    drawLine(gridColor, Offset(izq, arriba + hTercio * i), Offset(der, arriba + hTercio * i), 1.dp.toPx())
                                }
                                val radioManija = 7.dp.toPx()
                                listOf(
                                    Offset(izq, arriba),
                                    Offset(der, arriba),
                                    Offset(izq, abajo),
                                    Offset(der, abajo)
                                ).forEach { esquina -> drawCircle(Color.White, radius = radioManija, center = esquina) }
                            }
                        }
                    }

                    // Etiqueta discreta con la acción activa + peso estimado
                    val pesoEst = bitmapTransformado.let { bmp ->
                        val wRec = (bmp.width * estadoEdicion.recorte.ancho).toInt().coerceAtLeast(1)
                        val hRec = (bmp.height * estadoEdicion.recorte.alto).toInt().coerceAtLeast(1)
                        AlmacenPreferencias.estimarPesoImagenBytes(wRec, hRec, perfilCompresion)
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 4.dp)
                    ) {
                        Text(
                            text = "${stringResource(pistaModo)} · ~${AlmacenPreferencias.formatearPesoBytes(pesoEst)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Panel inferior
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val ratioActual = bitmapTransformado?.let {
                        it.width.toFloat() / it.height.toFloat()
                    } ?: 1f

                    when (herramientaActiva) {
                        HerramientaEditor.RECORTAR -> PanelRecortar(
                            proporcion = estadoEdicion.proporcion,
                            alCambiarProporcion = { nueva ->
                                val nuevoRecorte = if (nueva.ratio != null) {
                                    MotorEditorImagen.ajustarARatio(nueva.ratio, ratioActual)
                                } else {
                                    estadoEdicion.recorte
                                }
                                registrarEstado(estadoEdicion.copy(proporcion = nueva, recorte = nuevoRecorte))
                            },
                            alRestablecer = {
                                registrarEstado(
                                    estadoEdicion.copy(
                                        proporcion = ProporcionRecorte.LIBRE,
                                        recorte = RectNormalizado()
                                    )
                                )
                            }
                        )
                        HerramientaEditor.ROTAR -> PanelRotarYVoltear(
                            volteadoH = estadoEdicion.voltearHorizontal,
                            volteadoV = estadoEdicion.voltearVertical,
                            alRotarIzq = {
                                registrarEstado(
                                    estadoEdicion.copy(
                                        rotacionGrados = (estadoEdicion.rotacionGrados - 90) % 360,
                                        recorte = RectNormalizado()
                                    )
                                )
                            },
                            alRotarDer = {
                                registrarEstado(
                                    estadoEdicion.copy(
                                        rotacionGrados = (estadoEdicion.rotacionGrados + 90) % 360,
                                        recorte = RectNormalizado()
                                    )
                                )
                            },
                            alVoltearH = {
                                registrarEstado(estadoEdicion.copy(voltearHorizontal = !estadoEdicion.voltearHorizontal))
                            },
                            alVoltearV = {
                                registrarEstado(estadoEdicion.copy(voltearVertical = !estadoEdicion.voltearVertical))
                            }
                        )
                        HerramientaEditor.TEXTO -> PanelMultiTextoImagen(
                            textos = estadoEdicion.textos,
                            textoSeleccionadoId = textoSeleccionadoId,
                            alAgregar = {
                                val nuevo = MotorEditorImagen.crearTextoImagenInicial(
                                    id = siguienteIdTexto,
                                    cantidadExistente = estadoEdicion.textos.size,
                                    recorte = estadoEdicion.recorte,
                                    textoInicial = textoPorDefecto
                                )
                                siguienteIdTexto++
                                textoSeleccionadoId = nuevo.id
                                registrarEstado(estadoEdicion.copy(textos = estadoEdicion.textos + nuevo))
                            },
                            alSeleccionar = { textoSeleccionadoId = it },
                            alCambiarTexto = { textoNuevo ->
                                val idSel = textoSeleccionadoId ?: return@PanelMultiTextoImagen
                                estadoEdicion = estadoEdicion.copy(
                                    textos = estadoEdicion.textos.map { if (it.id == idSel) it.copy(texto = textoNuevo) else it }
                                )
                            },
                            alCambiarColor = { color ->
                                val idSel = textoSeleccionadoId ?: return@PanelMultiTextoImagen
                                registrarEstado(
                                    estadoEdicion.copy(
                                        textos = estadoEdicion.textos.map { if (it.id == idSel) it.copy(colorArgb = color) else it }
                                    )
                                )
                            },
                            alCambiarEscala = { escala ->
                                val idSel = textoSeleccionadoId ?: return@PanelMultiTextoImagen
                                estadoEdicion = estadoEdicion.copy(
                                    textos = estadoEdicion.textos.map { if (it.id == idSel) it.copy(escala = escala) else it }
                                )
                            },
                            alConfirmarCambio = {
                                historial.registrar(estadoEdicion)
                                estadoEdicion = historial.actual
                                revisionHistorial++
                            },
                            alQuitar = {
                                val idSel = textoSeleccionadoId ?: return@PanelMultiTextoImagen
                                val restantes = estadoEdicion.textos.filterNot { it.id == idSel }
                                textoSeleccionadoId = restantes.lastOrNull()?.id
                                registrarEstado(estadoEdicion.copy(textos = restantes))
                            }
                        )
                        HerramientaEditor.IMAGEN -> PanelImagenSuperpuesta(
                            tieneImagen = estadoEdicion.imagenSuperpuesta != null,
                            escala = estadoEdicion.imagenSuperpuesta?.escala ?: 0.35f,
                            alElegir = {
                                lanzadorOverlay.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            alCambiarEscala = { nueva ->
                                estadoEdicion.imagenSuperpuesta?.let { capa ->
                                    estadoEdicion = estadoEdicion.copy(imagenSuperpuesta = capa.copy(escala = nueva))
                                }
                            },
                            alTerminarEscala = {
                                historial.registrar(estadoEdicion)
                                estadoEdicion = historial.actual
                                revisionHistorial++
                            },
                            alQuitar = {
                                bitmapSuperpuesto = null
                                registrarEstado(estadoEdicion.copy(imagenSuperpuesta = null))
                            }
                        )
                        HerramientaEditor.FIGURAS -> PanelFiguras(
                            tipoActual = tipoFiguraActiva,
                            colorArgb = colorFiguraArgb,
                            relleno = figuraRelleno,
                            grosorNorm = grosorFiguraNorm,
                            hayFiguras = estadoEdicion.figuras.isNotEmpty(),
                            alElegirTipo = { tipoFiguraActiva = it },
                            alCambiarColor = { colorFiguraArgb = it },
                            alAlternarRelleno = { figuraRelleno = it },
                            alCambiarGrosor = { grosorFiguraNorm = it },
                            alQuitarUltima = {
                                if (estadoEdicion.figuras.isNotEmpty()) {
                                    registrarEstado(estadoEdicion.copy(figuras = estadoEdicion.figuras.dropLast(1)))
                                }
                            }
                        )
                        HerramientaEditor.DIBUJO -> PanelDibujo(
                            colorArgb = colorPincelArgb,
                            grosorNorm = grosorPincelNorm,
                            hayTrazos = estadoEdicion.trazosLibres.isNotEmpty(),
                            alCambiarColor = { colorPincelArgb = it },
                            alCambiarGrosor = { grosorPincelNorm = it },
                            alLimpiarUltimo = {
                                if (estadoEdicion.trazosLibres.isNotEmpty()) {
                                    registrarEstado(estadoEdicion.copy(trazosLibres = estadoEdicion.trazosLibres.dropLast(1)))
                                }
                            }
                        )
                        HerramientaEditor.PIXELADO -> PanelPixelado(
                            grosorNorm = grosorPixelNorm,
                            hayTrazos = estadoEdicion.trazosPixelados.isNotEmpty(),
                            alCambiarGrosor = { grosorPixelNorm = it },
                            alLimpiar = {
                                if (estadoEdicion.trazosPixelados.isNotEmpty()) {
                                    registrarEstado(estadoEdicion.copy(trazosPixelados = emptyList()))
                                }
                            }
                        )
                        HerramientaEditor.EFECTOS -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PanelEfectos(
                                efectoActual = estadoEdicion.efecto,
                                alElegir = { nuevo -> registrarEstado(estadoEdicion.copy(efecto = nuevo)) }
                            )
                            SelectorPerfilCompresion(
                                seleccionado = perfilCompresion,
                                alElegir = { nuevo ->
                                    perfilCompresion = nuevo
                                    alCambiarPerfil(nuevo)
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BotonHerramienta(Icons.Outlined.Crop, stringResource(R.string.editor_tab_recortar), herramientaActiva == HerramientaEditor.RECORTAR, "editor_tab_recortar") { herramientaActiva = HerramientaEditor.RECORTAR }
                        BotonHerramienta(Icons.Outlined.RotateRight, stringResource(R.string.editor_tab_rotar), herramientaActiva == HerramientaEditor.ROTAR, "editor_tab_rotar") { herramientaActiva = HerramientaEditor.ROTAR }
                        BotonHerramienta(Icons.Outlined.TextFields, stringResource(R.string.editor_tab_texto), herramientaActiva == HerramientaEditor.TEXTO, "editor_tab_texto") { herramientaActiva = HerramientaEditor.TEXTO }
                        BotonHerramienta(Icons.Outlined.AddPhotoAlternate, stringResource(R.string.editor_tab_imagen), herramientaActiva == HerramientaEditor.IMAGEN, "editor_tab_imagen") { herramientaActiva = HerramientaEditor.IMAGEN }
                        BotonHerramienta(Icons.Outlined.Category, stringResource(R.string.editor_tab_figuras), herramientaActiva == HerramientaEditor.FIGURAS, "editor_tab_figuras") { herramientaActiva = HerramientaEditor.FIGURAS }
                        BotonHerramienta(Icons.Outlined.Brush, stringResource(R.string.editor_tab_dibujo), herramientaActiva == HerramientaEditor.DIBUJO, "editor_tab_dibujo") { herramientaActiva = HerramientaEditor.DIBUJO }
                        BotonHerramienta(Icons.Outlined.BlurOn, stringResource(R.string.editor_tab_pixelado), herramientaActiva == HerramientaEditor.PIXELADO, "editor_tab_pixelado") { herramientaActiva = HerramientaEditor.PIXELADO }
                        BotonHerramienta(Icons.Outlined.AutoAwesome, stringResource(R.string.editor_tab_efectos), herramientaActiva == HerramientaEditor.EFECTOS, "editor_tab_efectos") { herramientaActiva = HerramientaEditor.EFECTOS }
                    }
                }
            }
        }
    }

    if (mostrarDialogoSalir) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoSalir = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.editor_salir_titulo)) },
            text = { Text(stringResource(R.string.editor_salir_mensaje)) },
            confirmButton = {
                Button(
                    onClick = {
                        mostrarDialogoSalir = false
                        alGuardarBorrador?.invoke(estadoEdicion)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("editor_guardar_borrador")
                ) { Text(stringResource(R.string.editor_guardar_borrador)) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { mostrarDialogoSalir = false }) {
                        Text(stringResource(R.string.editor_salir_seguir))
                    }
                    TextButton(
                        onClick = {
                            mostrarDialogoSalir = false
                            alCancelar()
                        },
                        modifier = Modifier.testTag("editor_descartar_cambios")
                    ) { Text(stringResource(R.string.editor_salir_descartar)) }
                }
            }
        )
    }
}

@Composable
private fun PanelFiguras(
    tipoActual: TipoFigura,
    colorArgb: Int,
    relleno: Boolean,
    grosorNorm: Float,
    hayFiguras: Boolean,
    alElegirTipo: (TipoFigura) -> Unit,
    alCambiarColor: (Int) -> Unit,
    alAlternarRelleno: (Boolean) -> Unit,
    alCambiarGrosor: (Float) -> Unit,
    alQuitarUltima: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TipoFigura.entries.forEach { tipo ->
                FilterChip(
                    selected = tipo == tipoActual,
                    onClick = { alElegirTipo(tipo) },
                    label = { Text(stringResource(tipo.etiquetaRes)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("editor_figura_${tipo.name.lowercase()}")
                )
            }
            if (tipoActual == TipoFigura.RECTANGULO || tipoActual == TipoFigura.CIRCULO) {
                FilterChip(
                    selected = relleno,
                    onClick = { alAlternarRelleno(!relleno) },
                    label = {
                        Text(stringResource(if (relleno) R.string.editor_figura_relleno else R.string.editor_figura_borde))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("editor_figura_relleno")
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SelectorPaletaColores(colorSeleccionadoArgb = colorArgb, alElegirColor = alCambiarColor)
            if (hayFiguras) {
                TextButton(
                    onClick = alQuitarUltima,
                    modifier = Modifier.testTag("editor_figura_quitar")
                ) { Text(stringResource(R.string.editor_figura_quitar)) }
            }
        }
        if (!relleno || (tipoActual != TipoFigura.RECTANGULO && tipoActual != TipoFigura.CIRCULO)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.editor_figura_grosor),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(10.dp))
                Slider(
                    value = grosorNorm,
                    onValueChange = alCambiarGrosor,
                    valueRange = 0.004f..0.035f,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PanelMultiTextoImagen(
    textos: List<TextoImagen>,
    textoSeleccionadoId: Int?,
    alAgregar: () -> Unit,
    alSeleccionar: (Int) -> Unit,
    alCambiarTexto: (String) -> Unit,
    alCambiarColor: (Int) -> Unit,
    alCambiarEscala: (Float) -> Unit,
    alConfirmarCambio: () -> Unit,
    alQuitar: () -> Unit
) {
    val sel = textos.firstOrNull { it.id == textoSeleccionadoId }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = alAgregar,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("editor_boton_agregar_texto")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.editor_texto_agregar))
            }
            textos.forEachIndexed { idx, capa ->
                val etiqueta = capa.texto.trim().take(12).ifEmpty {
                    stringResource(R.string.editor_texto_etiqueta_item, idx + 1)
                }
                FilterChip(
                    selected = capa.id == textoSeleccionadoId,
                    onClick = { alSeleccionar(capa.id) },
                    label = { Text(etiqueta) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("editor_texto_chip_${capa.id}")
                )
            }
        }
        if (sel == null) {
            Text(
                text = stringResource(R.string.editor_texto_lista_vacia),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            OutlinedTextField(
                value = sel.texto,
                onValueChange = alCambiarTexto,
                placeholder = { Text(stringResource(R.string.editor_texto_pista)) },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_campo_texto")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SelectorPaletaColores(colorSeleccionadoArgb = sel.colorArgb, alElegirColor = alCambiarColor)
                TextButton(onClick = alQuitar, modifier = Modifier.testTag("editor_boton_quitar_texto")) {
                    Text(stringResource(R.string.editor_texto_quitar))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.editor_texto_tamano), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(10.dp))
                Slider(
                    value = sel.escala,
                    onValueChange = alCambiarEscala,
                    onValueChangeFinished = alConfirmarCambio,
                    valueRange = 0.6f..2.2f,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PanelRecortar(
    proporcion: ProporcionRecorte,
    alCambiarProporcion: (ProporcionRecorte) -> Unit,
    alRestablecer: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProporcionRecorte.entries.forEach { opcion ->
            FilterChip(
                selected = proporcion == opcion,
                onClick = { alCambiarProporcion(opcion) },
                label = { Text(stringResource(opcion.etiquetaRes)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("editor_ratio_${opcion.name.lowercase()}")
            )
        }
        TextButton(onClick = alRestablecer, modifier = Modifier.height(48.dp).testTag("editor_boton_restablecer_recorte")) {
            Text(stringResource(R.string.editor_restablecer_recorte))
        }
    }
}

@Composable
private fun PanelRotarYVoltear(
    volteadoH: Boolean,
    volteadoV: Boolean,
    alRotarIzq: () -> Unit,
    alRotarDer: () -> Unit,
    alVoltearH: () -> Unit,
    alVoltearV: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(onClick = alRotarIzq, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp).testTag("editor_boton_rotar_izq")) {
            Icon(Icons.Outlined.RotateLeft, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.editor_rotar_izq))
        }
        OutlinedButton(onClick = alRotarDer, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp).testTag("editor_boton_rotar_der")) {
            Icon(Icons.Outlined.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.editor_rotar_der))
        }
        FilterChip(
            selected = volteadoH, onClick = alVoltearH, label = { Text(stringResource(R.string.editor_voltear_h)) },
            leadingIcon = { Icon(Icons.Outlined.Flip, contentDescription = null, modifier = Modifier.size(18.dp)) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary, selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary),
            modifier = Modifier.testTag("editor_boton_voltear_h")
        )
        FilterChip(
            selected = volteadoV, onClick = alVoltearV, label = { Text(stringResource(R.string.editor_voltear_v)) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
            modifier = Modifier.testTag("editor_boton_voltear_v")
        )
    }
}

@Composable
private fun PanelImagenSuperpuesta(
    tieneImagen: Boolean,
    escala: Float,
    alElegir: () -> Unit,
    alCambiarEscala: (Float) -> Unit,
    alTerminarEscala: () -> Unit,
    alQuitar: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = alElegir, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp).testTag("editor_boton_agregar_imagen")) {
                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(if (tieneImagen) R.string.editor_imagen_cambiar else R.string.editor_imagen_agregar))
            }
            if (tieneImagen) {
                OutlinedButton(onClick = alQuitar, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp).testTag("editor_boton_quitar_imagen")) {
                    Text(stringResource(R.string.editor_imagen_quitar))
                }
            }
        }
        if (tieneImagen) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.editor_imagen_tamano), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(10.dp))
                Slider(value = escala, onValueChange = alCambiarEscala, onValueChangeFinished = alTerminarEscala, valueRange = 0.12f..0.85f, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PanelDibujo(
    colorArgb: Int,
    grosorNorm: Float,
    hayTrazos: Boolean,
    alCambiarColor: (Int) -> Unit,
    alCambiarGrosor: (Float) -> Unit,
    alLimpiarUltimo: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            SelectorPaletaColores(colorSeleccionadoArgb = colorArgb, alElegirColor = alCambiarColor)
            if (hayTrazos) {
                TextButton(onClick = alLimpiarUltimo, modifier = Modifier.testTag("editor_boton_limpiar_trazo")) { Text(stringResource(R.string.editor_dibujo_limpiar)) }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.editor_dibujo_grosor), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(10.dp))
            Slider(value = grosorNorm, onValueChange = alCambiarGrosor, valueRange = 0.005f..0.045f, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun PanelPixelado(
    grosorNorm: Float,
    hayTrazos: Boolean,
    alCambiarGrosor: (Float) -> Unit,
    alLimpiar: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.editor_pixelado_tamano), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(10.dp))
        Slider(value = grosorNorm, onValueChange = alCambiarGrosor, valueRange = 0.03f..0.14f, modifier = Modifier.weight(1f))
        if (hayTrazos) {
            TextButton(onClick = alLimpiar, modifier = Modifier.testTag("editor_boton_limpiar_pixelado")) { Text(stringResource(R.string.editor_pixelado_limpiar)) }
        }
    }
}

@Composable
private fun PanelEfectos(efectoActual: EfectoImagen, alElegir: (EfectoImagen) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EfectoImagen.entries.forEach { efecto ->
            FilterChip(
                selected = efectoActual == efecto,
                onClick = { alElegir(efecto) },
                label = { Text(stringResource(efecto.etiquetaRes)) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier.testTag("editor_efecto_${efecto.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun SelectorPaletaColores(colorSeleccionadoArgb: Int, alElegirColor: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        MotorEditorImagen.paletaColoresArgb.forEach { colorArgb ->
            val seleccionado = colorSeleccionadoArgb == colorArgb
            Box(
                modifier = Modifier.minimumInteractiveComponentSize().size(48.dp).clip(CircleShape).clickable { alElegirColor(colorArgb) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (seleccionado) 30.dp else 24.dp)
                        .clip(CircleShape)
                        .background(Color(colorArgb))
                        .border(
                            width = if (seleccionado) 2.5.dp else 1.dp,
                            color = if (seleccionado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

@Composable
private fun BotonHerramienta(icono: ImageVector, etiqueta: String, seleccionado: Boolean, etiquetaPrueba: String, alPulsar: () -> Unit) {
    val colorFondo = if (seleccionado) MaterialTheme.colorScheme.primary else Color.Transparent
    val colorTexto = if (seleccionado) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(onClick = alPulsar, shape = RoundedCornerShape(12.dp), color = colorFondo, modifier = Modifier.height(48.dp).testTag(etiquetaPrueba)) {
        Column(modifier = Modifier.padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(imageVector = icono, contentDescription = etiqueta, tint = colorTexto, modifier = Modifier.size(18.dp))
            Text(text = etiqueta, style = MaterialTheme.typography.labelSmall, color = colorTexto)
        }
    }
}
