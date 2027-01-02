package com.example.vista

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.datos.AlmacenPreferencias
import com.example.datos.PerfilCompresion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

enum class DisenoCollage(val etiquetaRes: Int) {
    LADO_A_LADO(R.string.collage_diseno_lado),
    APILADO(R.string.collage_diseno_apilado),
    DESTACADO(R.string.collage_diseno_destacado),
    REJILLA(R.string.collage_diseno_rejilla)
}

private val COLORES_FONDO_COLLAGE = listOf(
    AndroidColor.rgb(18, 18, 18),
    AndroidColor.WHITE,
    AndroidColor.rgb(68, 68, 68)
)

/**
 * Calcula rectángulos sin solapamiento para 2, 3 o 4 imágenes dentro de un lienzo.
 */
fun calcularCeldasCollage(
    cantidad: Int,
    diseno: DisenoCollage,
    ancho: Float,
    alto: Float,
    separacionPx: Float
): List<RectF> {
    val n = cantidad.coerceIn(0, 4)
    if (n == 0 || ancho <= 0f || alto <= 0f) return emptyList()
    val s = separacionPx.coerceIn(0f, minOf(ancho, alto) * 0.1f)
    if (n == 1) {
        return listOf(RectF(s, s, ancho - s, alto - s))
    }

    val interiorW = (ancho - s * 2f).coerceAtLeast(1f)
    val interiorH = (alto - s * 2f).coerceAtLeast(1f)
    val ox = s
    val oy = s

    return when (diseno) {
        DisenoCollage.LADO_A_LADO -> {
            val w = (interiorW - s * (n - 1)) / n
            List(n) { i ->
                val izq = ox + i * (w + s)
                RectF(izq, oy, izq + w, oy + interiorH)
            }
        }
        DisenoCollage.APILADO -> {
            val h = (interiorH - s * (n - 1)) / n
            List(n) { i ->
                val top = oy + i * (h + s)
                RectF(ox, top, ox + interiorW, top + h)
            }
        }
        DisenoCollage.DESTACADO -> {
            val wIzq = (interiorW - s) * 0.56f
            val wDer = interiorW - s - wIzq
            val xDer = ox + wIzq + s
            val derechoCount = n - 1
            val hDer = (interiorH - s * (derechoCount - 1)) / derechoCount
            buildList {
                add(RectF(ox, oy, ox + wIzq, oy + interiorH))
                for (i in 0 until derechoCount) {
                    val top = oy + i * (hDer + s)
                    add(RectF(xDer, top, xDer + wDer, top + hDer))
                }
            }
        }
        DisenoCollage.REJILLA -> {
            when (n) {
                2 -> {
                    val w = (interiorW - s) / 2f
                    listOf(
                        RectF(ox, oy, ox + w, oy + interiorH),
                        RectF(ox + w + s, oy, ox + interiorW, oy + interiorH)
                    )
                }
                3 -> {
                    val hTop = (interiorH - s) / 2f
                    val wBot = (interiorW - s) / 2f
                    val yBot = oy + hTop + s
                    listOf(
                        RectF(ox, oy, ox + interiorW, oy + hTop),
                        RectF(ox, yBot, ox + wBot, oy + interiorH),
                        RectF(ox + wBot + s, yBot, ox + interiorW, oy + interiorH)
                    )
                }
                else -> {
                    val w = (interiorW - s) / 2f
                    val h = (interiorH - s) / 2f
                    listOf(
                        RectF(ox, oy, ox + w, oy + h),
                        RectF(ox + w + s, oy, ox + interiorW, oy + h),
                        RectF(ox, oy + h + s, ox + w, oy + interiorH),
                        RectF(ox + w + s, oy + h + s, ox + interiorW, oy + interiorH)
                    )
                }
            }
        }
    }
}

private fun dibujarBitmapRecortadoEnCelda(
    canvas: Canvas,
    bitmap: Bitmap,
    celda: RectF,
    radioEsquinaPx: Float,
    pincel: Paint
) {
    val celdaW = celda.width()
    val celdaH = celda.height()
    if (celdaW <= 1f || celdaH <= 1f || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return

    val escala = max(celdaW / bitmap.width.toFloat(), celdaH / bitmap.height.toFloat())
    val drawW = bitmap.width * escala
    val drawH = bitmap.height * escala
    val dx = celda.left + (celdaW - drawW) / 2f
    val dy = celda.top + (celdaH - drawH) / 2f
    val destino = RectF(dx, dy, dx + drawW, dy + drawH)

    canvas.save()
    if (radioEsquinaPx > 0.5f) {
        val path = Path().apply {
            addRoundRect(celda, radioEsquinaPx, radioEsquinaPx, Path.Direction.CW)
        }
        canvas.clipPath(path)
    } else {
        canvas.clipRect(celda)
    }
    canvas.drawBitmap(bitmap, null, destino, pincel)
    canvas.restore()
}

private fun exportarCollageJpeg(
    contexto: Context,
    bitmaps: List<Bitmap>,
    diseno: DisenoCollage,
    separacionNorm: Float,
    esquinasNorm: Float,
    colorFondoArgb: Int,
    perfil: PerfilCompresion
): Uri? {
    if (bitmaps.isEmpty()) return null
    return runCatching {
        val lado = perfil.maxDimImagen.coerceIn(720, 1440)
        val lienzo = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(lienzo)
        canvas.drawColor(colorFondoArgb)

        val separacionPx = separacionNorm * lado
        val radioPx = esquinasNorm * lado
        val celdas = calcularCeldasCollage(
            cantidad = bitmaps.size,
            diseno = diseno,
            ancho = lado.toFloat(),
            alto = lado.toFloat(),
            separacionPx = separacionPx
        )
        val pincel = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        celdas.forEachIndexed { idx, rect ->
            val bmp = bitmaps.getOrNull(idx) ?: return@forEachIndexed
            dibujarBitmapRecortadoEnCelda(canvas, bmp, rect, radioPx, pincel)
        }

        val carpeta = File(contexto.cacheDir, "fotos_camara").apply { mkdirs() }
        val archivo = File.createTempFile("collage_", ".jpg", carpeta)
        FileOutputStream(archivo).use { salida ->
            lienzo.compress(Bitmap.CompressFormat.JPEG, perfil.calidadJpeg, salida)
        }
        FileProvider.getUriForFile(
            contexto,
            "${contexto.packageName}.proveedor_archivos",
            archivo
        )
    }.getOrNull()
}

@Composable
fun CollagePantalla(
    urisIniciales: List<Uri> = emptyList(),
    perfilInicial: PerfilCompresion = PerfilCompresion.EQUILIBRADO,
    alCambiarPerfil: (PerfilCompresion) -> Unit = {},
    alEditarCollage: (Uri) -> Unit,
    alUsarCollage: (Uri) -> Unit,
    alCerrar: () -> Unit,
    alMostrarError: (String) -> Unit
) {
    val contexto = LocalContext.current
    val densidad = LocalDensity.current
    val alcance = rememberCoroutineScope()
    val errorGuardar = stringResource(R.string.editor_error_guardar)
    val errorCargar = stringResource(R.string.collage_error_cargar)
    val errorAbrirSelector = stringResource(R.string.selector_error_abrir)

    var uris by remember { mutableStateOf(urisIniciales.take(4)) }
    LaunchedEffect(urisIniciales) {
        if (urisIniciales.isNotEmpty() && uris.isEmpty()) {
            uris = urisIniciales.take(4)
        }
    }
    var bitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var cargandoFotos by remember { mutableStateOf(false) }
    var exportando by remember { mutableStateOf(false) }

    var diseno by remember { mutableStateOf(DisenoCollage.REJILLA) }
    var separacionNorm by remember { mutableFloatStateOf(0.015f) }
    var esquinasNorm by remember { mutableFloatStateOf(0.025f) }
    var indiceColorFondo by remember { mutableIntStateOf(0) }
    var perfil by remember(perfilInicial) { mutableStateOf(perfilInicial) }

    val colorFondoArgb = COLORES_FONDO_COLLAGE[indiceColorFondo]

    val contratoPicker = remember {
        val maxSeguro = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { MediaStore.getPickImagesMaxLimit().coerceAtLeast(2) }.getOrDefault(4)
        } else {
            4
        }
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = minOf(4, maxSeguro))
    }

    val lanzadorRespaldo = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { seleccion ->
        if (seleccion.isNotEmpty()) {
            uris = seleccion.take(4)
        }
    }

    val lanzadorFotos = rememberLauncherForActivityResult(
        contract = contratoPicker
    ) { seleccion ->
        if (seleccion.isNotEmpty()) {
            uris = seleccion.take(4)
        }
    }

    val abrirSelectorFotos: () -> Unit = {
        val abierto = runCatching {
            lanzadorFotos.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
            true
        }.onFailure { error ->
            Log.e("MigtenCollage", "Error al abrir selector múltiple", error)
        }.getOrDefault(false)
        if (!abierto) {
            val respaldoOk = runCatching {
                lanzadorRespaldo.launch("image/*")
                true
            }.onFailure { error ->
                Log.e("MigtenCollage", "Error al abrir selector de respaldo", error)
            }.getOrDefault(false)
            if (!respaldoOk) {
                alMostrarError(errorAbrirSelector)
            }
        }
    }

    LaunchedEffect(uris) {
        if (uris.isEmpty()) {
            bitmaps = emptyList()
            return@LaunchedEffect
        }
        cargandoFotos = true
        val cargados = withContext(Dispatchers.IO) {
            uris.mapNotNull { uri ->
                runCatching {
                    MotorEditorImagen.cargarBitmapEscalado(contexto, uri, tamMax = 720)
                }.getOrNull()
            }.filter { !it.isRecycled && it.width > 0 && it.height > 0 }
        }
        bitmaps = cargados
        cargandoFotos = false
        if (cargados.size < 2) {
            alMostrarError(errorCargar)
        }
    }

    val ejecutarExportacion: (Boolean) -> Unit = { irAlEditor ->
        if (!exportando && bitmaps.size >= 2) {
            exportando = true
            alcance.launch {
                val uriSalida = withContext(Dispatchers.IO) {
                    exportarCollageJpeg(
                        contexto = contexto,
                        bitmaps = bitmaps,
                        diseno = diseno,
                        separacionNorm = separacionNorm,
                        esquinasNorm = esquinasNorm,
                        colorFondoArgb = colorFondoArgb,
                        perfil = perfil
                    )
                }
                exportando = false
                if (uriSalida != null) {
                    if (irAlEditor) {
                        alEditarCollage(uriSalida)
                    } else {
                        alUsarCollage(uriSalida)
                    }
                } else {
                    alMostrarError(errorGuardar)
                }
            }
        }
    }

    val pesoEstimado = remember(perfil) {
        val lado = perfil.maxDimImagen.coerceIn(720, 1440)
        AlmacenPreferencias.formatearPesoBytes(
            AlmacenPreferencias.estimarPesoImagenBytes(lado, lado, perfil)
        )
    }

    BackHandler { alCerrar() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("collage_pantalla"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = alCerrar,
                    modifier = Modifier.testTag("boton_cerrar_collage")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.ajustes_cerrar),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.collage_titulo),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (bitmaps.size >= 2) {
                        Text(
                            text = stringResource(R.string.compresion_peso_estimado, pesoEstimado),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (uris.size >= 2) {
                    IconButton(
                        onClick = {
                            if (uris.size >= 2) {
                                uris = uris.drop(1) + uris.first()
                            }
                        },
                        modifier = Modifier.testTag("boton_rotar_orden_collage")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = stringResource(R.string.collage_diseno),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (cargandoFotos) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (bitmaps.size < 2) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Collections,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.collage_vacio),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = abrirSelectorFotos,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("boton_collage_elegir_fotos")
                            ) {
                                Text(stringResource(R.string.collage_elegir_fotos))
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(colorFondoArgb))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    ) {
                        val ladoPx = with(densidad) { maxWidth.toPx() }.coerceAtLeast(1f)
                        val celdas = remember(bitmaps.size, diseno, ladoPx, separacionNorm) {
                            calcularCeldasCollage(
                                cantidad = bitmaps.size,
                                diseno = diseno,
                                ancho = ladoPx,
                                alto = ladoPx,
                                separacionPx = separacionNorm * ladoPx
                            )
                        }
                        val radioDp = with(densidad) { (esquinasNorm * ladoPx).toDp() }
                        val imagenesCompose = remember(bitmaps) {
                            bitmaps.filter { !it.isRecycled }.map { it.asImageBitmap() }
                        }
                        celdas.forEachIndexed { idx, rect ->
                            val img = imagenesCompose.getOrNull(idx) ?: return@forEachIndexed
                            val wDp = with(densidad) { rect.width().coerceAtLeast(1f).toDp() }
                            val hDp = with(densidad) { rect.height().coerceAtLeast(1f).toDp() }
                            Image(
                                bitmap = img,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                                    .size(width = wDp, height = hDp)
                                    .clip(RoundedCornerShape(radioDp))
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = abrirSelectorFotos,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("boton_collage_cambiar_fotos")
                    ) {
                        Text(
                            text = stringResource(R.string.collage_agregar_fotos),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.collage_diseno),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DisenoCollage.entries.forEach { opcion ->
                            FilterChip(
                                selected = diseno == opcion,
                                onClick = { diseno = opcion },
                                label = { Text(stringResource(opcion.etiquetaRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("collage_diseno_${opcion.name.lowercase()}")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.collage_separacion),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = separacionNorm,
                            onValueChange = { separacionNorm = it },
                            valueRange = 0f..0.05f,
                            modifier = Modifier.testTag("slider_collage_separacion")
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.collage_esquinas),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = esquinasNorm,
                            onValueChange = { esquinasNorm = it },
                            valueRange = 0f..0.08f,
                            modifier = Modifier.testTag("slider_collage_esquinas")
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.collage_fondo),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    COLORES_FONDO_COLLAGE.forEachIndexed { idx, argb ->
                        val activo = idx == indiceColorFondo
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (activo) 3.dp else 1.dp,
                                    color = if (activo) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { indiceColorFondo = idx }
                                .testTag("collage_fondo_$idx")
                        )
                    }
                }

                SelectorPerfilCompresion(
                    seleccionado = perfil,
                    alElegir = { nuevo ->
                        perfil = nuevo
                        alCambiarPerfil(nuevo)
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { ejecutarExportacion(true) },
                        enabled = !exportando && bitmaps.size >= 2,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("boton_collage_editar")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.collage_editar),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Button(
                        onClick = { ejecutarExportacion(false) },
                        enabled = !exportando && bitmaps.size >= 2,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("boton_collage_usar")
                    ) {
                        if (exportando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.collage_usar),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
