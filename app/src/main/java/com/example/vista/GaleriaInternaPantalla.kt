package com.example.vista

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.datos.AlmacenPreferencias
import com.example.datos.BibliotecaLocal
import com.example.datos.EntradaBiblioteca
import com.example.datos.TipoEntradaBiblioteca
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun GaleriaInternaPantalla(
    hayCallbackSubida: Boolean,
    alSubirArchivo: (Uri, String) -> Unit,
    alRetomarBorrador: (Uri, EstadoEdicionImagen) -> Unit,
    alCerrar: () -> Unit,
    alMostrarMensaje: (String) -> Unit
) {
    val contexto = LocalContext.current
    val pestanas = remember {
        listOf(
            TipoEntradaBiblioteca.CREADA to R.string.galeria_tab_creadas,
            TipoEntradaBiblioteca.BORRADOR_IMAGEN to R.string.galeria_tab_borradores,
            TipoEntradaBiblioteca.DESCARGA to R.string.galeria_tab_descargas
        )
    }
    var tabIndex by remember { mutableIntStateOf(0) }
    var recarga by remember { mutableIntStateOf(0) }
    var entradas by remember { mutableStateOf<List<EntradaBiblioteca>>(emptyList()) }
    var seleccionada by remember { mutableStateOf<EntradaBiblioteca?>(null) }

    val tipoActual = pestanas[tabIndex].first

    LaunchedEffect(tipoActual, recarga) {
        entradas = withContext(Dispatchers.IO) {
            BibliotecaLocal.listar(contexto, tipoActual)
        }
    }

    BackHandler {
        if (seleccionada != null) {
            seleccionada = null
        } else {
            alCerrar()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("galeria_interna_pantalla"),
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
                    modifier = Modifier.testTag("boton_cerrar_galeria")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.ajustes_cerrar),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.galeria_titulo),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            TabRow(
                selectedTabIndex = tabIndex,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                pestanas.forEachIndexed { idx, (tipo, labelRes) ->
                    Tab(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        text = {
                            Text(
                                text = stringResource(labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("galeria_tab_${tipo.name.lowercase()}")
                    )
                }
            }

            if (entradas.isEmpty()) {
                val textoVacio = when (tipoActual) {
                    TipoEntradaBiblioteca.CREADA -> R.string.galeria_vacia_creadas
                    TipoEntradaBiblioteca.BORRADOR_IMAGEN -> R.string.galeria_vacia_borradores
                    TipoEntradaBiblioteca.DESCARGA -> R.string.galeria_vacia_descargas
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(textoVacio),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 132.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(entradas, key = { it.id }) { entrada ->
                        TarjetaEntradaBiblioteca(
                            entrada = entrada,
                            alPulsar = { seleccionada = entrada }
                        )
                    }
                }
            }
        }
    }

    val item = seleccionada
    if (item != null) {
        val esBorrador = item.tipo == TipoEntradaBiblioteca.BORRADOR_IMAGEN
        val esVideo = item.mimeType.startsWith("video/")
        AlertDialog(
            onDismissRequest = { seleccionada = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = item.titulo,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniaturaArchivoLocal(
                        rutaArchivo = item.rutaArchivo,
                        mimeType = item.mimeType,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Text(
                        text = AlmacenPreferencias.formatearPesoBytes(item.pesoBytes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val uri = BibliotecaLocal.obtenerUriSegura(contexto, item)
                                if (uri != null) {
                                    val intento = Intent(Intent.ACTION_SEND).apply {
                                        type = item.mimeType
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        contexto.startActivity(Intent.createChooser(intento, item.titulo))
                                    }.onFailure {
                                        alMostrarMensaje(it.localizedMessage ?: "Error")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("boton_galeria_compartir")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.galeria_compartir), maxLines = 1)
                        }
                        if (!esBorrador && hayCallbackSubida) {
                            Button(
                                onClick = {
                                    val uri = BibliotecaLocal.obtenerUriSegura(contexto, item)
                                    if (uri != null) {
                                        seleccionada = null
                                        alSubirArchivo(uri, item.mimeType)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("boton_galeria_subir")
                            ) {
                                Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.galeria_usar), maxLines = 1)
                            }
                        } else if (esBorrador) {
                            Button(
                                onClick = {
                                    val uri = BibliotecaLocal.obtenerUriSegura(contexto, item)
                                    if (uri != null) {
                                        val estado = BibliotecaLocal.deserializarEstadoImagen(item.estadoBorradorJson)
                                        seleccionada = null
                                        alRetomarBorrador(uri, estado)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("boton_galeria_retomar")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.galeria_retomar), maxLines = 1)
                            }
                        } else if (!esVideo && !item.mimeType.startsWith("image/")) {
                            Spacer(modifier = Modifier.width(0.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { seleccionada = null },
                    modifier = Modifier.testTag("boton_galeria_cerrar_dialogo")
                ) {
                    Text(stringResource(R.string.ajustes_cerrar))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        BibliotecaLocal.eliminar(contexto, item.id)
                        seleccionada = null
                        recarga++
                    },
                    modifier = Modifier.testTag("boton_galeria_eliminar")
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.galeria_eliminar),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
    }
}

@Composable
private fun TarjetaEntradaBiblioteca(
    entrada: EntradaBiblioteca,
    alPulsar: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = alPulsar)
            .testTag("galeria_item_${entrada.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column {
            MiniaturaArchivoLocal(
                rutaArchivo = entrada.rutaArchivo,
                mimeType = entrada.mimeType,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            )
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    text = entrada.titulo,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = AlmacenPreferencias.formatearPesoBytes(entrada.pesoBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MiniaturaArchivoLocal(
    rutaArchivo: String,
    mimeType: String,
    modifier: Modifier = Modifier
) {
    val esImagen = mimeType.startsWith("image/")
    val esVideo = mimeType.startsWith("video/")
    var bitmap by remember(rutaArchivo) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(rutaArchivo, esImagen) {
        if (!esImagen) {
            bitmap = null
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(rutaArchivo, opts)
                var muestra = 1
                val maxLado = maxOf(opts.outWidth, opts.outHeight)
                while (maxLado / muestra > 480) {
                    muestra *= 2
                }
                BitmapFactory.decodeFile(
                    rutaArchivo,
                    BitmapFactory.Options().apply { inSampleSize = muestra }
                )
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = if (esVideo) Icons.Outlined.Videocam else Icons.Outlined.InsertDriveFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}
