package com.example.vista

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class HerramientaEditor {
    RECORTAR,
    ROTAR,
    TEXTO,
    EFECTOS
}

private enum class ProporcionRecorte(val ratio: Float?) {
    LIBRE(null),
    CUADRADA(1f),
    CUATRO_TERCIOS(4f / 3f),
    DIECISEIS_NOVENOS(16f / 9f)
}

private enum class EfectoImagen(val etiquetaRes: Int) {
    ORIGINAL(R.string.editor_efecto_original),
    BLANCO_Y_NEGRO(R.string.editor_efecto_bn),
    CONTRASTE(R.string.editor_efecto_contraste),
    SEPIA(R.string.editor_efecto_sepia),
    FRIO(R.string.editor_efecto_frio),
    CALIDO(R.string.editor_efecto_calido),
    LUMINOSO(R.string.editor_efecto_luminoso)
}

private data class RectNormalizado(
    val izq: Float = 0f,
    val arriba: Float = 0f,
    val der: Float = 1f,
    val abajo: Float = 1f
)

private enum class PuntoArrastre {
    NINGUNO,
    SUP_IZQ,
    SUP_DER,
    INF_IZQ,
    INF_DER,
    CENTRO
}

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

    var bitmapBase by remember(uriImagen) { mutableStateOf<Bitmap?>(null) }
    var bitmapRotado by remember(uriImagen) { mutableStateOf<Bitmap?>(null) }
    var cargandoBitmap by remember(uriImagen) { mutableStateOf(true) }
    var guardando by remember { mutableStateOf(false) }

    var herramienta by remember { mutableStateOf(HerramientaEditor.RECORTAR) }
    var gradosRotacion by remember { mutableIntStateOf(0) }
    var proporcion by remember { mutableStateOf(ProporcionRecorte.LIBRE) }
    var recorte by remember { mutableStateOf(RectNormalizado()) }
    var efecto by remember { mutableStateOf(EfectoImagen.ORIGINAL) }

    var textoSuperpuesto by remember { mutableStateOf("") }
    var colorTexto by remember { mutableStateOf(Color.White) }
    var escalaTexto by remember { mutableFloatStateOf(1f) }
    var posTextoX by remember { mutableFloatStateOf(0.5f) }
    var posTextoY by remember { mutableFloatStateOf(0.5f) }

    LaunchedEffect(uriImagen) {
        cargandoBitmap = true
        val cargado = withContext(Dispatchers.IO) {
            cargarBitmapEscalado(contexto, uriImagen, 1800)
        }
        if (cargado == null) {
            alMostrarError(mensajeErrorCargar)
            alCancelar()
        } else {
            bitmapBase = cargado
            bitmapRotado = cargado
            cargandoBitmap = false
        }
    }

    LaunchedEffect(bitmapBase, gradosRotacion) {
        val base = bitmapBase ?: return@LaunchedEffect
        bitmapRotado = if (gradosRotacion % 360 == 0) {
            base
        } else {
            withContext(Dispatchers.Default) {
                rotarBitmap(base, gradosRotacion.toFloat())
            }
        }
    }

    BackHandler(enabled = !guardando) {
        alCancelar()
    }

    val matrizEfecto = remember(efecto) { crearMatrizEfecto(efecto) }
    val filtroCompose = remember(matrizEfecto) {
        matrizEfecto?.let { ColorFilter.colorMatrix(ComposeColorMatrix(it.array)) }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("editor_imagen_pantalla"),
        color = Color(0xFF0A0A0A),
        contentColor = Color.White
    ) {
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
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { if (!guardando) alCancelar() },
                    modifier = Modifier.testTag("editor_boton_cancelar")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.editor_cancelar),
                        tint = Color.White
                    )
                }

                Text(
                    text = stringResource(R.string.editor_titulo),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )

                Button(
                    onClick = {
                        val fuente = bitmapRotado ?: return@Button
                        if (guardando) return@Button
                        guardando = true
                        alcance.launch {
                            val uriSalida = withContext(Dispatchers.IO) {
                                exportarBitmapEditado(
                                    contexto = contexto,
                                    fuente = fuente,
                                    recorte = recorte,
                                    matrizEfecto = matrizEfecto,
                                    texto = textoSuperpuesto.trim(),
                                    colorTexto = colorTexto.toArgb(),
                                    escalaTexto = escalaTexto,
                                    posTextoX = posTextoX,
                                    posTextoY = posTextoY
                                )
                            }
                            guardando = false
                            if (uriSalida != null) {
                                alConfirmar(uriSalida)
                            } else {
                                alMostrarError(mensajeErrorGuardar)
                            }
                        }
                    },
                    enabled = !cargandoBitmap && !guardando && bitmapRotado != null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0A0A0A)
                    ),
                    modifier = Modifier.testTag("editor_boton_enviar")
                ) {
                    if (guardando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF0A0A0A)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.editor_enviar),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Lienzo de vista previa
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                val bmp = bitmapRotado
                if (cargandoBitmap || bmp == null) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    val maxAnchoPx = with(densidad) { maxWidth.toPx() }
                    val maxAltoPx = with(densidad) { maxHeight.toPx() }
                    val ratioBmp = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                    val ratioCont = maxAnchoPx / maxAltoPx.coerceAtLeast(1f)

                    val (anchoVisPx, altoVisPx) = if (ratioBmp > ratioCont) {
                        maxAnchoPx to (maxAnchoPx / ratioBmp)
                    } else {
                        (maxAltoPx * ratioBmp) to maxAltoPx
                    }

                    val anchoDp = with(densidad) { anchoVisPx.toDp() }
                    val altoDp = with(densidad) { altoVisPx.toDp() }

                    Box(
                        modifier = Modifier
                            .size(anchoDp, altoDp)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            colorFilter = filtroCompose,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Capa interactiva de recorte
                        if (herramienta == HerramientaEditor.RECORTAR) {
                            var puntoActivo by remember { mutableStateOf(PuntoArrastre.NINGUNO) }
                            val radioToquePx = with(densidad) { 28.dp.toPx() }

                            ComposeCanvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(proporcion, anchoVisPx, altoVisPx) {
                                        detectDragGestures(
                                            onDragStart = { inicio ->
                                                puntoActivo = detectarPuntoArrastre(
                                                    inicio = inicio,
                                                    recorte = recorte,
                                                    ancho = anchoVisPx,
                                                    alto = altoVisPx,
                                                    tolerancia = radioToquePx
                                                )
                                            },
                                            onDragEnd = { puntoActivo = PuntoArrastre.NINGUNO },
                                            onDragCancel = { puntoActivo = PuntoArrastre.NINGUNO },
                                            onDrag = { cambio, arrastre ->
                                                cambio.consume()
                                                recorte = actualizarRecorte(
                                                    actual = recorte,
                                                    punto = puntoActivo,
                                                    dxNorm = arrastre.x / anchoVisPx,
                                                    dyNorm = arrastre.y / altoVisPx,
                                                    ratioDeseado = proporcion.ratio,
                                                    ratioImagen = ratioBmp
                                                )
                                            }
                                        )
                                    }
                            ) {
                                val x1 = recorte.izq * size.width
                                val y1 = recorte.arriba * size.height
                                val x2 = recorte.der * size.width
                                val y2 = recorte.abajo * size.height
                                val oscuro = Color.Black.copy(alpha = 0.58f)

                                // Máscara exterior al recorte
                                drawRect(oscuro, Offset(0f, 0f), Size(size.width, y1))
                                drawRect(oscuro, Offset(0f, y2), Size(size.width, size.height - y2))
                                drawRect(oscuro, Offset(0f, y1), Size(x1, y2 - y1))
                                drawRect(oscuro, Offset(x2, y1), Size(size.width - x2, y2 - y1))

                                // Borde y cuadrícula de tercios
                                drawRect(
                                    color = Color.White,
                                    topLeft = Offset(x1, y1),
                                    size = Size(x2 - x1, y2 - y1),
                                    style = Stroke(width = 2.dp.toPx())
                                )

                                val anchoRec = x2 - x1
                                val altoRec = y2 - y1
                                for (i in 1..2) {
                                    val gx = x1 + (anchoRec * i / 3f)
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.35f),
                                        start = Offset(gx, y1),
                                        end = Offset(gx, y2),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                    val gy = y1 + (altoRec * i / 3f)
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.35f),
                                        start = Offset(x1, gy),
                                        end = Offset(x2, gy),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }

                                // Esquinas visuales
                                val radioEsquina = 7.dp.toPx()
                                listOf(
                                    Offset(x1, y1),
                                    Offset(x2, y1),
                                    Offset(x1, y2),
                                    Offset(x2, y2)
                                ).forEach { esquina ->
                                    drawCircle(
                                        color = Color.White,
                                        radius = radioEsquina,
                                        center = esquina
                                    )
                                }
                            }
                        } else if (recorte != RectNormalizado()) {
                            // En otras pestañas mostramos sombreado sutil del área recortada
                            ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                                val x1 = recorte.izq * size.width
                                val y1 = recorte.arriba * size.height
                                val x2 = recorte.der * size.width
                                val y2 = recorte.abajo * size.height
                                val oscuro = Color.Black.copy(alpha = 0.72f)
                                drawRect(oscuro, Offset(0f, 0f), Size(size.width, y1))
                                drawRect(oscuro, Offset(0f, y2), Size(size.width, size.height - y2))
                                drawRect(oscuro, Offset(0f, y1), Size(x1, y2 - y1))
                                drawRect(oscuro, Offset(x2, y1), Size(size.width - x2, y2 - y1))
                            }
                        }

                        // Texto superpuesto arrastrable
                        if (textoSuperpuesto.isNotBlank()) {
                            val tamanoSp = (18f * escalaTexto).sp
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(anchoVisPx, altoVisPx) {
                                        detectDragGestures { cambio, arrastre ->
                                            cambio.consume()
                                            posTextoX = (posTextoX + arrastre.x / anchoVisPx)
                                                .coerceIn(0.08f, 0.92f)
                                            posTextoY = (posTextoY + arrastre.y / altoVisPx)
                                                .coerceIn(0.08f, 0.92f)
                                        }
                                    }
                            ) {
                                Text(
                                    text = textoSuperpuesto,
                                    color = colorTexto,
                                    fontSize = tamanoSp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                        .let { mod ->
                                            mod.then(
                                                Modifier.offsetPx(
                                                    x = (posTextoX * anchoVisPx).roundToInt(),
                                                    y = (posTextoY * altoVisPx).roundToInt()
                                                )
                                            )
                                        }
                                        .background(
                                            color = if (colorTexto == Color.Black) {
                                                Color.White.copy(alpha = 0.55f)
                                            } else {
                                                Color.Black.copy(alpha = 0.45f)
                                            },
                                            shape = RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Panel contextual de la herramienta seleccionada
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF141414),
                border = BorderStroke(1.dp, Color(0xFF262626))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (herramienta) {
                        HerramientaEditor.RECORTAR -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(
                                    ProporcionRecorte.LIBRE to R.string.editor_proporcion_libre,
                                    ProporcionRecorte.CUADRADA to R.string.editor_proporcion_cuadrada,
                                    ProporcionRecorte.CUATRO_TERCIOS to R.string.editor_proporcion_4_3,
                                    ProporcionRecorte.DIECISEIS_NOVENOS to R.string.editor_proporcion_16_9
                                ).forEach { (prop, textoRes) ->
                                    val seleccionada = proporcion == prop
                                    FilterChip(
                                        selected = seleccionada,
                                        onClick = {
                                            proporcion = prop
                                            val bmp = bitmapRotado
                                            if (bmp != null && prop.ratio != null) {
                                                val ratioImg = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                                                recorte = ajustarARatio(prop.ratio, ratioImg)
                                            }
                                        },
                                        label = { Text(stringResource(textoRes)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color.White,
                                            selectedLabelColor = Color(0xFF0A0A0A),
                                            containerColor = Color(0xFF1F1F1F),
                                            labelColor = Color.White
                                        )
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        proporcion = ProporcionRecorte.LIBRE
                                        recorte = RectNormalizado()
                                    }
                                ) {
                                    Text(
                                        text = stringResource(R.string.editor_restablecer_recorte),
                                        color = Color(0xFFD4D4D4)
                                    )
                                }
                            }
                        }

                        HerramientaEditor.ROTAR -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        gradosRotacion = (gradosRotacion + 270) % 360
                                        recorte = RectNormalizado()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    border = BorderStroke(1.dp, Color(0xFF404040)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Icon(Icons.Outlined.RotateLeft, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.editor_rotar_izq))
                                }
                                OutlinedButton(
                                    onClick = {
                                        gradosRotacion = (gradosRotacion + 90) % 360
                                        recorte = RectNormalizado()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    border = BorderStroke(1.dp, Color(0xFF404040)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Icon(Icons.Outlined.RotateRight, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.editor_rotar_der))
                                }
                            }
                        }

                        HerramientaEditor.TEXTO -> {
                            OutlinedTextField(
                                value = textoSuperpuesto,
                                onValueChange = { textoSuperpuesto = it.take(60) },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.editor_texto_pista),
                                        color = Color(0xFF8C8C8C)
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val colores = listOf(
                                        Color.White,
                                        Color.Black,
                                        Color(0xFFEF4444),
                                        Color(0xFFFACC15),
                                        Color(0xFF3B82F6),
                                        Color(0xFF22C55E)
                                    )
                                    colores.forEach { opcionColor ->
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(opcionColor)
                                                .border(
                                                    width = if (colorTexto == opcionColor) 3.dp else 1.dp,
                                                    color = if (colorTexto == opcionColor) Color.White else Color(0xFF525252),
                                                    shape = CircleShape
                                                )
                                                .clickable { colorTexto = opcionColor }
                                        )
                                    }
                                }

                                if (textoSuperpuesto.isNotBlank()) {
                                    TextButton(onClick = { textoSuperpuesto = "" }) {
                                        Text(
                                            text = stringResource(R.string.editor_texto_quitar),
                                            color = Color(0xFFD4D4D4)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.editor_texto_tamano),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFD4D4D4)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Slider(
                                    value = escalaTexto,
                                    onValueChange = { escalaTexto = it },
                                    valueRange = 0.7f..1.9f,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (textoSuperpuesto.isNotBlank()) {
                                Text(
                                    text = stringResource(R.string.editor_texto_ayuda),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFA3A3A3)
                                )
                            }
                        }

                        HerramientaEditor.EFECTOS -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EfectoImagen.entries.forEach { opcion ->
                                    val activo = efecto == opcion
                                    FilterChip(
                                        selected = activo,
                                        onClick = { efecto = opcion },
                                        label = { Text(stringResource(opcion.etiquetaRes)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color.White,
                                            selectedLabelColor = Color(0xFF0A0A0A),
                                            containerColor = Color(0xFF1F1F1F),
                                            labelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Pestañas de herramientas
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        BotonHerramientaEditor(
                            icono = Icons.Outlined.Crop,
                            etiqueta = stringResource(R.string.editor_tab_recortar),
                            activo = herramienta == HerramientaEditor.RECORTAR,
                            alPulsar = { herramienta = HerramientaEditor.RECORTAR }
                        )
                        BotonHerramientaEditor(
                            icono = Icons.Outlined.RotateRight,
                            etiqueta = stringResource(R.string.editor_tab_rotar),
                            activo = herramienta == HerramientaEditor.ROTAR,
                            alPulsar = { herramienta = HerramientaEditor.ROTAR }
                        )
                        BotonHerramientaEditor(
                            icono = Icons.Outlined.TextFields,
                            etiqueta = stringResource(R.string.editor_tab_texto),
                            activo = herramienta == HerramientaEditor.TEXTO,
                            alPulsar = { herramienta = HerramientaEditor.TEXTO }
                        )
                        BotonHerramientaEditor(
                            icono = Icons.Outlined.AutoAwesome,
                            etiqueta = stringResource(R.string.editor_tab_efectos),
                            activo = herramienta == HerramientaEditor.EFECTOS,
                            alPulsar = { herramienta = HerramientaEditor.EFECTOS }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BotonHerramientaEditor(
    icono: ImageVector,
    etiqueta: String,
    activo: Boolean,
    alPulsar: () -> Unit
) {
    val color = if (activo) Color.White else Color(0xFF8C8C8C)
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = alPulsar)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icono,
            contentDescription = etiqueta,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.bodyMedium,
            color = color
        )
    }
}

private fun Modifier.offsetPx(x: Int, y: Int): Modifier =
    this.offset {
        IntOffset((x - 40).coerceAtLeast(0), (y - 24).coerceAtLeast(0))
    }

private fun detectarPuntoArrastre(
    inicio: Offset,
    recorte: RectNormalizado,
    ancho: Float,
    alto: Float,
    tolerancia: Float
): PuntoArrastre {
    val x1 = recorte.izq * ancho
    val y1 = recorte.arriba * alto
    val x2 = recorte.der * ancho
    val y2 = recorte.abajo * alto

    fun cerca(px: Float, py: Float): Boolean =
        abs(inicio.x - px) <= tolerancia && abs(inicio.y - py) <= tolerancia

    return when {
        cerca(x1, y1) -> PuntoArrastre.SUP_IZQ
        cerca(x2, y1) -> PuntoArrastre.SUP_DER
        cerca(x1, y2) -> PuntoArrastre.INF_IZQ
        cerca(x2, y2) -> PuntoArrastre.INF_DER
        inicio.x in x1..x2 && inicio.y in y1..y2 -> PuntoArrastre.CENTRO
        else -> PuntoArrastre.NINGUNO
    }
}

private fun actualizarRecorte(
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

private fun ajustarARatio(ratioDeseado: Float, ratioImagen: Float): RectNormalizado {
    var w = 0.85f
    var h = (w * ratioImagen) / ratioDeseado
    if (h > 0.85f) {
        h = 0.85f
        w = (h * ratioDeseado) / ratioImagen
    }
    w = w.coerceIn(0.2f, 1f)
    h = h.coerceIn(0.2f, 1f)
    val izq = (1f - w) / 2f
    val arriba = (1f - h) / 2f
    return RectNormalizado(izq, arriba, izq + w, arriba + h)
}

private fun crearMatrizEfecto(efecto: EfectoImagen): ColorMatrix? {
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

private fun cargarBitmapEscalado(contexto: Context, uri: Uri, tamMax: Int): Bitmap? {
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

        val opcionesFinales = BitmapFactory.Options().apply { inSampleSize = muestra }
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

        if (gradosExif == 0f) decodificado else rotarBitmap(decodificado, gradosExif)
    }.getOrNull()
}

private fun rotarBitmap(origen: Bitmap, grados: Float): Bitmap {
    val matriz = Matrix().apply { postRotate(grados) }
    return Bitmap.createBitmap(origen, 0, 0, origen.width, origen.height, matriz, true)
}

private fun exportarBitmapEditado(
    contexto: Context,
    fuente: Bitmap,
    recorte: RectNormalizado,
    matrizEfecto: ColorMatrix?,
    texto: String,
    colorTexto: Int,
    escalaTexto: Float,
    posTextoX: Float,
    posTextoY: Float
): Uri? {
    return runCatching {
        val x = (recorte.izq * fuente.width).roundToInt().coerceIn(0, max(0, fuente.width - 2))
        val y = (recorte.arriba * fuente.height).roundToInt().coerceIn(0, max(0, fuente.height - 2))
        val w = ((recorte.der - recorte.izq) * fuente.width).roundToInt()
            .coerceIn(1, fuente.width - x)
        val h = ((recorte.abajo - recorte.arriba) * fuente.height).roundToInt()
            .coerceIn(1, fuente.height - y)

        val resultado = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val lienzo = Canvas(resultado)

        val pincelImagen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (matrizEfecto != null) {
                colorFilter = ColorMatrixColorFilter(matrizEfecto)
            }
        }
        val origenRect = android.graphics.Rect(x, y, x + w, y + h)
        val destinoRect = android.graphics.Rect(0, 0, w, h)
        lienzo.drawBitmap(fuente, origenRect, destinoRect, pincelImagen)

        if (texto.isNotEmpty()) {
            val xEnFuente = posTextoX * fuente.width
            val yEnFuente = posTextoY * fuente.height
            val xLocal = (xEnFuente - x).coerceIn(w * 0.08f, w * 0.92f)
            val yLocal = (yEnFuente - y).coerceIn(h * 0.1f, h * 0.95f)

            val tamanoBase = min(w, h) * 0.065f * escalaTexto
            val pincelTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorTexto
                textSize = tamanoBase
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                setShadowLayer(
                    tamanoBase * 0.14f,
                    0f,
                    2f,
                    if (colorTexto == android.graphics.Color.BLACK) {
                        android.graphics.Color.WHITE
                    } else {
                        android.graphics.Color.BLACK
                    }
                )
            }
            lienzo.drawText(texto, xLocal, yLocal, pincelTexto)
        }

        val carpeta = File(contexto.cacheDir, "fotos_camara").apply { mkdirs() }
        val archivo = File.createTempFile("editada_", ".jpg", carpeta)
        FileOutputStream(archivo).use { salida ->
            resultado.compress(Bitmap.CompressFormat.JPEG, 92, salida)
        }
        resultado.recycle()

        FileProvider.getUriForFile(
            contexto,
            "${contexto.packageName}.proveedor_archivos",
            archivo
        )
    }.getOrNull()
}
