package com.example.vista

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class ProporcionLienzo(
    val etiquetaRes: Int,
    val anchoPx: Int,
    val altoPx: Int
) {
    CUADRADA(R.string.editor_proporcion_cuadrada, 1080, 1080),
    CUATRO_CINCO(R.string.creador_ratio_4_5, 1080, 1350),
    VERTICAL(R.string.editor_proporcion_9_16, 1080, 1920),
    HORIZONTAL(R.string.editor_proporcion_16_9, 1280, 720);

    val ratio: Float get() = anchoPx.toFloat() / altoPx.toFloat()
}

enum class TipoFondoLienzo(val etiquetaRes: Int) {
    SOLIDO(R.string.creador_fondo_solido),
    DEGRADADO(R.string.creador_fondo_degradado)
}

enum class PlantillaImagen(val etiquetaRes: Int) {
    LIBRE(R.string.creador_plantilla_libre),
    MEME_CLASICO(R.string.creador_plantilla_meme),
    DOS_PANELES(R.string.creador_plantilla_dos_paneles),
    CITA_CENTRADA(R.string.creador_plantilla_cita),
    ETIQUETA_OSCURA(R.string.creador_plantilla_etiqueta)
}

data class DegradadoLienzo(
    val id: String,
    val inicioArgb: Int,
    val finArgb: Int
)

private val COLORES_SOLIDOS_LIENZO = listOf(
    AndroidColor.rgb(18, 18, 18),
    AndroidColor.WHITE,
    AndroidColor.rgb(42, 42, 42),
    AndroidColor.rgb(183, 28, 28),
    AndroidColor.rgb(21, 101, 192),
    AndroidColor.rgb(230, 160, 0),
    AndroidColor.rgb(27, 94, 32)
)

private val DEGRADADOS_LIENZO = listOf(
    DegradadoLienzo("grafito", AndroidColor.rgb(15, 15, 15), AndroidColor.rgb(66, 66, 66)),
    DegradadoLienzo("acero", AndroidColor.rgb(24, 32, 44), AndroidColor.rgb(74, 85, 104)),
    DegradadoLienzo("atardecer", AndroidColor.rgb(120, 40, 40), AndroidColor.rgb(210, 120, 50)),
    DegradadoLienzo("oceano", AndroidColor.rgb(16, 52, 82), AndroidColor.rgb(34, 118, 134))
)

fun construirEstadoInicialPlantilla(
    plantilla: PlantillaImagen,
    fondoClaro: Boolean,
    textoMemeArriba: String = "TEXTO SUPERIOR",
    textoMemeAbajo: String = "TEXTO INFERIOR",
    textoCita: String = "Escribe tu cita aquí",
    textoAutor: String = "- Autor",
    textoPanelIzq: String = "Idea 1",
    textoPanelDer: String = "Idea 2"
): EstadoEdicionImagen {
    val colorContraste = if (fondoClaro) AndroidColor.BLACK else AndroidColor.WHITE
    return when (plantilla) {
        PlantillaImagen.LIBRE -> EstadoEdicionImagen()
        PlantillaImagen.MEME_CLASICO -> EstadoEdicionImagen(
            textos = listOf(
                TextoImagen(
                    id = 1,
                    texto = textoMemeArriba,
                    colorArgb = AndroidColor.WHITE,
                    escala = 1.25f,
                    centroX = 0.5f,
                    centroY = 0.14f
                ),
                TextoImagen(
                    id = 2,
                    texto = textoMemeAbajo,
                    colorArgb = AndroidColor.WHITE,
                    escala = 1.25f,
                    centroX = 0.5f,
                    centroY = 0.86f
                )
            )
        )
        PlantillaImagen.DOS_PANELES -> EstadoEdicionImagen(
            figuras = listOf(
                FiguraImagen(
                    tipo = TipoFigura.LINEA,
                    x1 = 0.5f,
                    y1 = 0.06f,
                    x2 = 0.5f,
                    y2 = 0.94f,
                    colorArgb = colorContraste,
                    relleno = false,
                    grosorNorm = 0.01f
                )
            ),
            textos = listOf(
                TextoImagen(
                    id = 1,
                    texto = textoPanelIzq,
                    colorArgb = colorContraste,
                    escala = 1.15f,
                    centroX = 0.25f,
                    centroY = 0.5f
                ),
                TextoImagen(
                    id = 2,
                    texto = textoPanelDer,
                    colorArgb = colorContraste,
                    escala = 1.15f,
                    centroX = 0.75f,
                    centroY = 0.5f
                )
            )
        )
        PlantillaImagen.CITA_CENTRADA -> EstadoEdicionImagen(
            textos = listOf(
                TextoImagen(
                    id = 1,
                    texto = "\"$textoCita\"",
                    colorArgb = colorContraste,
                    escala = 1.2f,
                    centroX = 0.5f,
                    centroY = 0.45f
                ),
                TextoImagen(
                    id = 2,
                    texto = textoAutor,
                    colorArgb = colorContraste,
                    escala = 0.85f,
                    centroX = 0.5f,
                    centroY = 0.62f
                )
            )
        )
        PlantillaImagen.ETIQUETA_OSCURA -> EstadoEdicionImagen(
            figuras = listOf(
                FiguraImagen(
                    tipo = TipoFigura.RECTANGULO,
                    x1 = 0.12f,
                    y1 = 0.36f,
                    x2 = 0.88f,
                    y2 = 0.64f,
                    colorArgb = AndroidColor.rgb(20, 20, 20),
                    relleno = true,
                    grosorNorm = 0.01f
                )
            ),
            textos = listOf(
                TextoImagen(
                    id = 1,
                    texto = textoMemeArriba,
                    colorArgb = AndroidColor.WHITE,
                    escala = 1.15f,
                    centroX = 0.5f,
                    centroY = 0.5f
                )
            )
        )
    }
}

private fun esColorClaro(argb: Int): Boolean {
    val r = AndroidColor.red(argb)
    val g = AndroidColor.green(argb)
    val b = AndroidColor.blue(argb)
    val luminancia = 0.299 * r + 0.587 * g + 0.114 * b
    return luminancia > 155.0
}

private fun crearImagenBaseLienzo(
    contexto: Context,
    proporcion: ProporcionLienzo,
    tipoFondo: TipoFondoLienzo,
    colorSolidoArgb: Int,
    degradado: DegradadoLienzo
): Uri? {
    return runCatching {
        val bitmap = Bitmap.createBitmap(
            proporcion.anchoPx,
            proporcion.altoPx,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        val pincel = Paint(Paint.ANTI_ALIAS_FLAG)
        if (tipoFondo == TipoFondoLienzo.SOLIDO) {
            canvas.drawColor(colorSolidoArgb)
        } else {
            pincel.shader = LinearGradient(
                0f,
                0f,
                proporcion.anchoPx.toFloat(),
                proporcion.altoPx.toFloat(),
                degradado.inicioArgb,
                degradado.finArgb,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(
                0f,
                0f,
                proporcion.anchoPx.toFloat(),
                proporcion.altoPx.toFloat(),
                pincel
            )
        }
        val carpeta = File(contexto.cacheDir, "fotos_camara").apply { mkdirs() }
        val archivo = File.createTempFile("lienzo_", ".png", carpeta)
        FileOutputStream(archivo).use { salida ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, salida)
        }
        FileProvider.getUriForFile(
            contexto,
            "${contexto.packageName}.proveedor_archivos",
            archivo
        )
    }.getOrNull()
}

@Composable
fun CreadorImagenPantalla(
    alAbrirEditor: (Uri, EstadoEdicionImagen) -> Unit,
    alCerrar: () -> Unit,
    alMostrarError: (String) -> Unit
) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val textoError = stringResource(R.string.editor_error_guardar)
    val memeArriba = stringResource(R.string.creador_meme_arriba)
    val memeAbajo = stringResource(R.string.creador_meme_abajo)
    val citaTexto = stringResource(R.string.creador_cita_texto)
    val citaAutor = stringResource(R.string.creador_cita_autor)
    val panelIzq = stringResource(R.string.creador_panel_izq)
    val panelDer = stringResource(R.string.creador_panel_der)

    var proporcion by remember { mutableStateOf(ProporcionLienzo.CUADRADA) }
    var tipoFondo by remember { mutableStateOf(TipoFondoLienzo.SOLIDO) }
    var indiceColor by remember { mutableIntStateOf(0) }
    var indiceDegradado by remember { mutableIntStateOf(0) }
    var plantilla by remember { mutableStateOf(PlantillaImagen.LIBRE) }
    var creando by remember { mutableStateOf(false) }

    val colorSolido = COLORES_SOLIDOS_LIENZO[indiceColor]
    val degradado = DEGRADADOS_LIENZO[indiceDegradado]
    val fondoClaro = tipoFondo == TipoFondoLienzo.SOLIDO && esColorClaro(colorSolido)

    BackHandler { alCerrar() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("creador_imagen_pantalla"),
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
                    modifier = Modifier.testTag("boton_cerrar_creador")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.ajustes_cerrar),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.creador_titulo),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val fondoModifier = if (tipoFondo == TipoFondoLienzo.SOLIDO) {
                        Modifier.background(Color(colorSolido))
                    } else {
                        Modifier.background(
                            Brush.linearGradient(
                                listOf(Color(degradado.inicioArgb), Color(degradado.finArgb))
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .aspectRatio(proporcion.ratio)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(14.dp)
                            )
                            .then(fondoModifier)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        VistaPreviaPlantillaLienzo(
                            plantilla = plantilla,
                            fondoClaro = fondoClaro,
                            memeArriba = memeArriba,
                            memeAbajo = memeAbajo,
                            citaTexto = citaTexto,
                            citaAutor = citaAutor,
                            panelIzq = panelIzq,
                            panelDer = panelDer
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.creador_proporcion),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProporcionLienzo.entries.forEach { opcion ->
                            val seleccionado = proporcion == opcion
                            FilterChip(
                                selected = seleccionado,
                                onClick = { proporcion = opcion },
                                label = { Text(stringResource(opcion.etiquetaRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("creador_ratio_${opcion.name.lowercase()}")
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.creador_fondo),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TipoFondoLienzo.entries.forEach { tipo ->
                            FilterChip(
                                selected = tipoFondo == tipo,
                                onClick = { tipoFondo = tipo },
                                label = { Text(stringResource(tipo.etiquetaRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("creador_fondo_${tipo.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (tipoFondo == TipoFondoLienzo.SOLIDO) {
                            COLORES_SOLIDOS_LIENZO.forEachIndexed { idx, argb ->
                                val activo = idx == indiceColor
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (activo) 3.dp else 1.dp,
                                            color = if (activo) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable { indiceColor = idx }
                                        .testTag("creador_color_$idx")
                                )
                            }
                        } else {
                            DEGRADADOS_LIENZO.forEachIndexed { idx, deg ->
                                val activo = idx == indiceDegradado
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(width = 56.dp, height = 36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(deg.inicioArgb), Color(deg.finArgb))
                                            )
                                        )
                                        .border(
                                            width = if (activo) 3.dp else 1.dp,
                                            color = if (activo) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { indiceDegradado = idx }
                                        .testTag("creador_degradado_${deg.id}")
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.creador_plantillas),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlantillaImagen.entries.forEach { opcion ->
                            FilterChip(
                                selected = plantilla == opcion,
                                onClick = { plantilla = opcion },
                                label = { Text(stringResource(opcion.etiquetaRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("creador_plantilla_${opcion.name.lowercase()}")
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Button(
                    onClick = {
                        if (creando) return@Button
                        creando = true
                        alcance.launch {
                            val uriBase = withContext(Dispatchers.IO) {
                                crearImagenBaseLienzo(
                                    contexto = contexto,
                                    proporcion = proporcion,
                                    tipoFondo = tipoFondo,
                                    colorSolidoArgb = colorSolido,
                                    degradado = degradado
                                )
                            }
                            creando = false
                            if (uriBase != null) {
                                val estado = construirEstadoInicialPlantilla(
                                    plantilla = plantilla,
                                    fondoClaro = fondoClaro,
                                    textoMemeArriba = memeArriba,
                                    textoMemeAbajo = memeAbajo,
                                    textoCita = citaTexto,
                                    textoAutor = citaAutor,
                                    textoPanelIzq = panelIzq,
                                    textoPanelDer = panelDer
                                )
                                alAbrirEditor(uriBase, estado)
                            } else {
                                alMostrarError(textoError)
                            }
                        }
                    },
                    enabled = !creando,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .height(50.dp)
                        .testTag("boton_creador_abrir_editor")
                ) {
                    if (creando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.creador_continuar),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VistaPreviaPlantillaLienzo(
    plantilla: PlantillaImagen,
    fondoClaro: Boolean,
    memeArriba: String,
    memeAbajo: String,
    citaTexto: String,
    citaAutor: String,
    panelIzq: String,
    panelDer: String
) {
    val tinta = if (fondoClaro) Color.Black else Color.White
    when (plantilla) {
        PlantillaImagen.LIBRE -> Unit
        PlantillaImagen.MEME_CLASICO -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = memeArriba,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = memeAbajo,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center
                )
            }
        }
        PlantillaImagen.DOS_PANELES -> {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = panelIzq,
                    color = tinta,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(140.dp)
                        .background(tinta)
                )
                Text(
                    text = panelDer,
                    color = tinta,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        PlantillaImagen.CITA_CENTRADA -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "\"$citaTexto\"",
                    color = tinta,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = citaAutor,
                    color = tinta.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
        PlantillaImagen.ETIQUETA_OSCURA -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF141414))
                    .padding(horizontal = 12.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = memeArriba,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
