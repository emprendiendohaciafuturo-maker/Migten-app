package com.example.vista

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.TextFields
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

@Composable
fun EditorImagenPantalla(
    uriImagen: Uri,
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

    var bitmapOriginal by remember(uriImagen) { mutableStateOf<Bitmap?>(null) }
    var cargando by remember(uriImagen) { mutableStateOf(true) }
    var guardando by remember { mutableStateOf(false) }

    val historial = remember(uriImagen) { HistorialEditor() }
    var estadoEdicion by remember(uriImagen) { mutableStateOf(historial.actual) }
    var revisionHistorial by remember(uriImagen) { mutableIntStateOf(0) }

    var herramientaActiva by remember { mutableStateOf(HerramientaEditor.RECORTAR) }
    var bitmapSuperpuesto by remember(uriImagen) { mutableStateOf<Bitmap?>(null) }

    var colorPincelArgb by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var grosorPincelNorm by remember { mutableFloatStateOf(0.014f) }
    var grosorPixelNorm by remember { mutableFloatStateOf(0.06f) }

    var trazoLibreActivo by remember { mutableStateOf<TrazoLibre?>(null) }
    var trazoPixeladoActivo by remember { mutableStateOf<TrazoPixelado?>(null) }

    val registrarEstado: (EstadoEdicionImagen) -> Unit = { nuevo ->
        historial.registrar(nuevo)
        estadoEdicion = historial.actual
        revisionHistorial++
    }

    val ejecutarDeshacer: () -> Unit = {
        estadoEdicion = historial.deshacer()
        revisionHistorial++
    }

    val ejecutarRehacer: () -> Unit = {
        estadoEdicion = historial.rehacer()
        revisionHistorial++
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
                    registrarEstado(
                        estadoEdicion.copy(
                            imagenSuperpuesta = ImagenSuperpuesta(uriTexto = uri.toString())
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

    // Recargar bitmap superpuesto si Deshacer/Rehacer restaura otra imagen
    val uriOverlayActual = estadoEdicion.imagenSuperpuesta?.uriTexto
    LaunchedEffect(uriOverlayActual) {
        if (uriOverlayActual == null) {
            bitmapSuperpuesto = null
        } else if (bitmapSuperpuesto == null) {
            val bmp = withContext(Dispatchers.IO) {
                MotorEditorImagen.cargarBitmapEscalado(contexto, Uri.parse(uriOverlayActual), tamMax = 1024)
            }
            bitmapSuperpuesto = bmp
        }
    }

    BackHandler(enabled = !guardando) {
        alCancelar()
    }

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

    val filtroCompose = remember(estadoEdicion.efecto) {
        MotorEditorImagen.crearMatrizEfecto(estadoEdicion.efecto)?.let {
            ColorFilter.colorMatrix(ComposeColorMatrix(it.array))
        }
    }

    val estadoActualRef = rememberUpdatedState(estadoEdicion)
    val herramientaRef = rememberUpdatedState(herramientaActiva)
    val colorPincelRef = rememberUpdatedState(colorPincelArgb)
    val grosorPincelRef = rememberUpdatedState(grosorPincelNorm)
    val grosorPixelRef = rememberUpdatedState(grosorPixelNorm)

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
                    onClick = alCancelar,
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
                        alcance.launch {
                            val uriEditada = withContext(Dispatchers.IO) {
                                MotorEditorImagen.exportarImagenEditada(
                                    contexto = contexto,
                                    uriOrigen = uriImagen,
                                    estado = snapshot,
                                    bitmapSuperpuesto = overlayBmp
                                )
                            }
                            guardando = false
                            if (uriEditada != null) {
                                alConfirmar(uriEditada)
                            } else {
                                alMostrarError(mensajeErrorGuardar)
                            }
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
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.editor_enviar))
                    }
                }
            }

            // Área de vista previa WYSIWYG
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
                    val ratioImagen =
                        bitmapTransformado.width.toFloat() / bitmapTransformado.height.toFloat()
                    val maxW = constraints.maxWidth.toFloat()
                    val maxH = constraints.maxHeight.toFloat()
                    val (anchoPx, altoPx) = if (maxW / maxH > ratioImagen) {
                        (maxH * ratioImagen) to maxH
                    } else {
                        maxW to (maxW / ratioImagen)
                    }
                    val anchoDp = with(densidad) { anchoPx.toDp() }
                    val altoDp = with(densidad) { altoPx.toDp() }
                    val radioEsquinaPx = with(densidad) { 28.dp.toPx() }
                    var puntoActivo by remember { mutableStateOf(PuntoArrastre.NINGUNO) }
                    var borradorEstado by remember { mutableStateOf<EstadoEdicionImagen?>(null) }

                    Box(
                        modifier = Modifier
                            .size(width = anchoDp, height = altoDp)
                            .pointerInput(anchoPx, altoPx, ratioImagen) {
                                detectDragGestures(
                                    onDragStart = { inicio ->
                                        val actual = estadoActualRef.value
                                        val nx = (inicio.x / anchoPx).coerceIn(0f, 1f)
                                        val ny = (inicio.y / altoPx).coerceIn(0f, 1f)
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
                                            HerramientaEditor.TEXTO, HerramientaEditor.IMAGEN -> {
                                                borradorEstado = actual
                                            }
                                            HerramientaEditor.DIBUJO -> {
                                                trazoLibreActivo = TrazoLibre(
                                                    puntos = listOf(PuntoNormalizado(nx, ny)),
                                                    colorArgb = colorPincelRef.value,
                                                    grosorNorm = grosorPincelRef.value
                                                )
                                            }
                                            HerramientaEditor.PIXELADO -> {
                                                trazoPixeladoActivo = TrazoPixelado(
                                                    puntos = listOf(PuntoNormalizado(nx, ny)),
                                                    grosorNorm = grosorPixelRef.value
                                                )
                                            }
                                            else -> Unit
                                        }
                                    },
                                    onDrag = { cambio, arrastre ->
                                        cambio.consume()
                                        val actual = estadoActualRef.value
                                        val nx = (cambio.position.x / anchoPx).coerceIn(0f, 1f)
                                        val ny = (cambio.position.y / altoPx).coerceIn(0f, 1f)
                                        when (herramientaRef.value) {
                                            HerramientaEditor.RECORTAR -> {
                                                if (puntoActivo != PuntoArrastre.NINGUNO) {
                                                    val nuevoRecorte = MotorEditorImagen.actualizarRecorte(
                                                        actual = actual.recorte,
                                                        punto = puntoActivo,
                                                        dxNorm = arrastre.x / anchoPx,
                                                        dyNorm = arrastre.y / altoPx,
                                                        ratioDeseado = actual.proporcion.ratio,
                                                        ratioImagen = ratioImagen
                                                    )
                                                    estadoEdicion = actual.copy(recorte = nuevoRecorte)
                                                }
                                            }
                                            HerramientaEditor.TEXTO -> {
                                                if (actual.textoSuperpuesto.isNotBlank()) {
                                                    estadoEdicion = actual.copy(
                                                        centroTextoX = (actual.centroTextoX + arrastre.x / anchoPx).coerceIn(0.05f, 0.95f),
                                                        centroTextoY = (actual.centroTextoY + arrastre.y / altoPx).coerceIn(0.05f, 0.95f)
                                                    )
                                                }
                                            }
                                            HerramientaEditor.IMAGEN -> {
                                                val capa = actual.imagenSuperpuesta
                                                if (capa != null) {
                                                    estadoEdicion = actual.copy(
                                                        imagenSuperpuesta = capa.copy(
                                                            centroX = (capa.centroX + arrastre.x / anchoPx).coerceIn(0.05f, 0.95f),
                                                            centroY = (capa.centroY + arrastre.y / altoPx).coerceIn(0.05f, 0.95f)
                                                        )
                                                    )
                                                }
                                            }
                                            HerramientaEditor.DIBUJO -> {
                                                trazoLibreActivo = trazoLibreActivo?.let {
                                                    it.copy(puntos = it.puntos + PuntoNormalizado(nx, ny))
                                                }
                                            }
                                            HerramientaEditor.PIXELADO -> {
                                                trazoPixeladoActivo = trazoPixeladoActivo?.let {
                                                    it.copy(puntos = it.puntos + PuntoNormalizado(nx, ny))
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
                                            HerramientaEditor.DIBUJO -> {
                                                trazoLibreActivo?.let { trazo ->
                                                    if (trazo.puntos.isNotEmpty()) {
                                                        val actual = estadoActualRef.value
                                                        registrarEstado(
                                                            actual.copy(trazosLibres = actual.trazosLibres + trazo)
                                                        )
                                                    }
                                                }
                                                trazoLibreActivo = null
                                            }
                                            HerramientaEditor.PIXELADO -> {
                                                trazoPixeladoActivo?.let { trazo ->
                                                    if (trazo.puntos.isNotEmpty()) {
                                                        val actual = estadoActualRef.value
                                                        registrarEstado(
                                                            actual.copy(trazosPixelados = actual.trazosPixelados + trazo)
                                                        )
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
                                        borradorEstado = null
                                        puntoActivo = PuntoArrastre.NINGUNO
                                    }
                                )
                            }
                    ) {
                        Image(
                            bitmap = bitmapTransformado.asImageBitmap(),
                            contentDescription = stringResource(R.string.editor_titulo),
                            contentScale = ContentScale.FillBounds,
                            colorFilter = filtroCompose,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Capas unificadas: idéntico motor de renderizado que la exportación
                        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                            drawIntoCanvas { canvas ->
                                MotorEditorImagen.renderizarCapasEnCanvas(
                                    canvas = canvas.nativeCanvas,
                                    ancho = size.width,
                                    alto = size.height,
                                    estado = estadoEdicion,
                                    bitmapPixelado = bitmapPixelado,
                                    bitmapSuperpuesto = bitmapSuperpuesto,
                                    trazoLibreActivo = trazoLibreActivo,
                                    trazoPixeladoActivo = trazoPixeladoActivo
                                )
                            }

                            // Guía sutil para imagen superpuesta cuando la pestaña Imagen está activa
                            val capaImg = estadoEdicion.imagenSuperpuesta
                            val bmpImg = bitmapSuperpuesto
                            if (herramientaActiva == HerramientaEditor.IMAGEN && capaImg != null && bmpImg != null) {
                                val r = MotorEditorImagen.calcularRectImagenSuperpuesta(
                                    capaImg, bmpImg.width, bmpImg.height, size.width, size.height
                                )
                                drawRect(
                                    color = Color.White.copy(alpha = 0.9f),
                                    topLeft = Offset(r.left, r.top),
                                    size = Size(r.width(), r.height()),
                                    style = Stroke(
                                        width = 2.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                    )
                                )
                            }

                            // Marco interactivo de recorte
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
                                ).forEach { esquina ->
                                    drawCircle(Color.White, radius = radioManija, center = esquina)
                                }
                            }
                        }
                    }
                }
            }

            // Panel inferior de herramientas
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
                                registrarEstado(
                                    estadoEdicion.copy(voltearHorizontal = !estadoEdicion.voltearHorizontal)
                                )
                            },
                            alVoltearV = {
                                registrarEstado(
                                    estadoEdicion.copy(voltearVertical = !estadoEdicion.voltearVertical)
                                )
                            }
                        )
                        HerramientaEditor.TEXTO -> PanelTexto(
                            texto = estadoEdicion.textoSuperpuesto,
                            colorArgb = estadoEdicion.colorTextoArgb,
                            escala = estadoEdicion.escalaTexto,
                            alCambiarTexto = { nuevo ->
                                estadoEdicion = estadoEdicion.copy(textoSuperpuesto = nuevo)
                            },
                            alConfirmarCambio = {
                                historial.registrar(estadoEdicion)
                                estadoEdicion = historial.actual
                                revisionHistorial++
                            },
                            alCambiarColor = { nuevoColor ->
                                registrarEstado(estadoEdicion.copy(colorTextoArgb = nuevoColor))
                            },
                            alCambiarEscala = { nueva ->
                                estadoEdicion = estadoEdicion.copy(escalaTexto = nueva)
                            },
                            alQuitar = {
                                registrarEstado(
                                    estadoEdicion.copy(
                                        textoSuperpuesto = "",
                                        centroTextoX = 0.5f,
                                        centroTextoY = 0.5f
                                    )
                                )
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
                                    estadoEdicion = estadoEdicion.copy(
                                        imagenSuperpuesta = capa.copy(escala = nueva)
                                    )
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
                        HerramientaEditor.DIBUJO -> PanelDibujo(
                            colorArgb = colorPincelArgb,
                            grosorNorm = grosorPincelNorm,
                            hayTrazos = estadoEdicion.trazosLibres.isNotEmpty(),
                            alCambiarColor = { colorPincelArgb = it },
                            alCambiarGrosor = { grosorPincelNorm = it },
                            alLimpiarUltimo = {
                                if (estadoEdicion.trazosLibres.isNotEmpty()) {
                                    registrarEstado(
                                        estadoEdicion.copy(trazosLibres = estadoEdicion.trazosLibres.dropLast(1))
                                    )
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
                        HerramientaEditor.EFECTOS -> PanelEfectos(
                            efectoActual = estadoEdicion.efecto,
                            alElegir = { nuevo ->
                                registrarEstado(estadoEdicion.copy(efecto = nuevo))
                            }
                        )
                    }

                    // Selector de herramientas desplazable
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BotonHerramienta(
                            icono = Icons.Outlined.Crop,
                            etiqueta = stringResource(R.string.editor_tab_recortar),
                            seleccionado = herramientaActiva == HerramientaEditor.RECORTAR,
                            etiquetaPrueba = "editor_tab_recortar",
                            alPulsar = { herramientaActiva = HerramientaEditor.RECORTAR }
                        )
                        BotonHerramienta(
                            icono = Icons.Outlined.RotateRight,
                            etiqueta = stringResource(R.string.editor_tab_rotar),
                            seleccionado = herramientaActiva == HerramientaEditor.ROTAR,
                            etiquetaPrueba = "editor_tab_rotar",
                            alPulsar = { herramientaActiva = HerramientaEditor.ROTAR }
                        )
                        BotonHerramienta(
                            icono = Icons.Outlined.TextFields,
                            etiqueta = stringResource(R.string.editor_tab_texto),
                            seleccionado = herramientaActiva == HerramientaEditor.TEXTO,
                            etiquetaPrueba = "editor_tab_texto",
                            alPulsar = { herramientaActiva = HerramientaEditor.TEXTO }
                        )
                        BotonHerramienta(
                            icono = Icons.Outlined.AddPhotoAlternate,
                            etiqueta = stringResource(R.string.editor_tab_imagen),
                            seleccionado = herramientaActiva == HerramientaEditor.IMAGEN,
                            etiquetaPrueba = "editor_tab_imagen",
                            alPulsar = { herramientaActiva = HerramientaEditor.IMAGEN }
                        )
                        BotonHerramienta(
                            icono = Icons.Outlined.Brush,
                            etiqueta = stringResource(R.string.editor_tab_dibujo),
                            seleccionado = herramientaActiva == HerramientaEditor.DIBUJO,
                            etiquetaPrueba = "editor_tab_dibujo",
                            alPulsar = { herramientaActiva = HerramientaEditor.DIBUJO }
                        )
                        BotonHerramienta(
                            icono = Icons.Outlined.BlurOn,
                            etiqueta = stringResource(R.string.editor_tab_pixelado),
                            seleccionado = herramientaActiva == HerramientaEditor.PIXELADO,
                            etiquetaPrueba = "editor_tab_pixelado",
                            alPulsar = { herramientaActiva = HerramientaEditor.PIXELADO }
                        )
                        BotonHerramienta(
                            icono = Icons.Outlined.AutoAwesome,
                            etiqueta = stringResource(R.string.editor_tab_efectos),
                            seleccionado = herramientaActiva == HerramientaEditor.EFECTOS,
                            etiquetaPrueba = "editor_tab_efectos",
                            alPulsar = { herramientaActiva = HerramientaEditor.EFECTOS }
                        )
                    }
                }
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
        TextButton(
            onClick = alRestablecer,
            modifier = Modifier
                .height(48.dp)
                .testTag("editor_boton_restablecer_recorte")
        ) {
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
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = alRotarIzq,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("editor_boton_rotar_izq")
        ) {
            Icon(Icons.Outlined.RotateLeft, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.editor_rotar_izq))
        }
        OutlinedButton(
            onClick = alRotarDer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("editor_boton_rotar_der")
        ) {
            Icon(Icons.Outlined.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.editor_rotar_der))
        }
        FilterChip(
            selected = volteadoH,
            onClick = alVoltearH,
            label = { Text(stringResource(R.string.editor_voltear_h)) },
            leadingIcon = {
                Icon(Icons.Outlined.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.testTag("editor_boton_voltear_h")
        )
        FilterChip(
            selected = volteadoV,
            onClick = alVoltearV,
            label = { Text(stringResource(R.string.editor_voltear_v)) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.testTag("editor_boton_voltear_v")
        )
    }
}

@Composable
private fun PanelTexto(
    texto: String,
    colorArgb: Int,
    escala: Float,
    alCambiarTexto: (String) -> Unit,
    alConfirmarCambio: () -> Unit,
    alCambiarColor: (Int) -> Unit,
    alCambiarEscala: (Float) -> Unit,
    alQuitar: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = texto,
            onValueChange = alCambiarTexto,
            placeholder = { Text(stringResource(R.string.editor_texto_pista)) },
            singleLine = false,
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
            SelectorPaletaColores(
                colorSeleccionadoArgb = colorArgb,
                alElegirColor = alCambiarColor
            )
            if (texto.isNotBlank()) {
                TextButton(
                    onClick = alQuitar,
                    modifier = Modifier.testTag("editor_boton_quitar_texto")
                ) {
                    Text(stringResource(R.string.editor_texto_quitar))
                }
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
            Spacer(modifier = Modifier.width(10.dp))
            Slider(
                value = escala,
                onValueChange = alCambiarEscala,
                onValueChangeFinished = alConfirmarCambio,
                valueRange = 0.6f..2.2f,
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            text = stringResource(R.string.editor_texto_ayuda),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = alElegir,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("editor_boton_agregar_imagen")
            ) {
                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (tieneImagen) R.string.editor_imagen_cambiar else R.string.editor_imagen_agregar
                    )
                )
            }
            if (tieneImagen) {
                OutlinedButton(
                    onClick = alQuitar,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("editor_boton_quitar_imagen")
                ) {
                    Text(stringResource(R.string.editor_imagen_quitar))
                }
            }
        }
        if (tieneImagen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.editor_imagen_tamano),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(10.dp))
                Slider(
                    value = escala,
                    onValueChange = alCambiarEscala,
                    onValueChangeFinished = alTerminarEscala,
                    valueRange = 0.12f..0.85f,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = stringResource(R.string.editor_imagen_ayuda),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SelectorPaletaColores(
                colorSeleccionadoArgb = colorArgb,
                alElegirColor = alCambiarColor
            )
            if (hayTrazos) {
                TextButton(
                    onClick = alLimpiarUltimo,
                    modifier = Modifier.testTag("editor_boton_limpiar_trazo")
                ) {
                    Text(stringResource(R.string.editor_dibujo_limpiar))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.editor_dibujo_grosor),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(10.dp))
            Slider(
                value = grosorNorm,
                onValueChange = alCambiarGrosor,
                valueRange = 0.005f..0.045f,
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            text = stringResource(R.string.editor_dibujo_ayuda),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PanelPixelado(
    grosorNorm: Float,
    hayTrazos: Boolean,
    alCambiarGrosor: (Float) -> Unit,
    alLimpiar: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.editor_pixelado_tamano),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(10.dp))
            Slider(
                value = grosorNorm,
                onValueChange = alCambiarGrosor,
                valueRange = 0.03f..0.14f,
                modifier = Modifier.weight(1f)
            )
            if (hayTrazos) {
                TextButton(
                    onClick = alLimpiar,
                    modifier = Modifier.testTag("editor_boton_limpiar_pixelado")
                ) {
                    Text(stringResource(R.string.editor_pixelado_limpiar))
                }
            }
        }
        Text(
            text = stringResource(R.string.editor_pixelado_ayuda),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PanelEfectos(
    efectoActual: EfectoImagen,
    alElegir: (EfectoImagen) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EfectoImagen.entries.forEach { efecto ->
            FilterChip(
                selected = efectoActual == efecto,
                onClick = { alElegir(efecto) },
                label = { Text(stringResource(efecto.etiquetaRes)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("editor_efecto_${efecto.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun SelectorPaletaColores(
    colorSeleccionadoArgb: Int,
    alElegirColor: (Int) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        MotorEditorImagen.paletaColoresArgb.forEach { colorArgb ->
            val seleccionado = colorSeleccionadoArgb == colorArgb
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { alElegirColor(colorArgb) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (seleccionado) 30.dp else 24.dp)
                        .clip(CircleShape)
                        .background(Color(colorArgb))
                        .border(
                            width = if (seleccionado) 2.5.dp else 1.dp,
                            color = if (seleccionado) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

@Composable
private fun BotonHerramienta(
    icono: ImageVector,
    etiqueta: String,
    seleccionado: Boolean,
    etiquetaPrueba: String,
    alPulsar: () -> Unit
) {
    val colorFondo = if (seleccionado) MaterialTheme.colorScheme.primary else Color.Transparent
    val colorTexto = if (seleccionado) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = alPulsar,
        shape = RoundedCornerShape(12.dp),
        color = colorFondo,
        modifier = Modifier
            .height(48.dp)
            .testTag(etiquetaPrueba)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = etiqueta,
                tint = colorTexto,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = etiqueta,
                style = MaterialTheme.typography.labelSmall,
                color = colorTexto
            )
        }
    }
}
