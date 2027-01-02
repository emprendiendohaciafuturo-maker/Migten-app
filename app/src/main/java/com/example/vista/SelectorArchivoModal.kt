package com.example.vista

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import java.io.File

private enum class AccionCamaraPendiente {
    FOTO,
    VIDEO
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorArchivoModal(
    solicitud: SolicitudArchivo,
    alSeleccionar: (Array<Uri>) -> Unit,
    alElegirAudioComoVideo: ((Uri) -> Unit)? = null,
    alCrearImagen: (() -> Unit)? = null,
    alCrearCollage: (() -> Unit)? = null,
    alAbrirGaleria: (() -> Unit)? = null,
    alAbrirAjustes: (() -> Unit)? = null,
    alCancelar: () -> Unit,
    alMostrarMensaje: (String) -> Unit
) {
    val contexto = LocalContext.current
    val estadoHoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var uriCapturaTemporal by remember { mutableStateOf<Uri?>(null) }
    var accionPendiente by remember { mutableStateOf<AccionCamaraPendiente?>(null) }

    val textoPermisoDenegado = stringResource(R.string.permiso_camara_denegado)
    val textoErrorCamara = stringResource(R.string.error_preparar_camara)
    val textoErrorSelector = stringResource(R.string.selector_error_abrir)

    val lanzadorFotoCamara = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { exito ->
        val uri = uriCapturaTemporal
        if (exito && uri != null) {
            alSeleccionar(arrayOf(uri))
        }
    }

    val lanzadorVideoCamara = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { exito ->
        val uri = uriCapturaTemporal
        if (exito && uri != null) {
            alSeleccionar(arrayOf(uri))
        }
    }

    val ejecutarCamara = { accion: AccionCamaraPendiente ->
        val esVideo = accion == AccionCamaraPendiente.VIDEO
        val uriNueva = crearUriCapturaTemporal(contexto, esVideo = esVideo)
        if (uriNueva != null) {
            uriCapturaTemporal = uriNueva
            if (esVideo) {
                lanzadorVideoCamara.launch(uriNueva)
            } else {
                lanzadorFotoCamara.launch(uriNueva)
            }
        } else {
            alMostrarMensaje(textoErrorCamara)
        }
    }

    val lanzadorPermisoCamara = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedido ->
        val accion = accionPendiente
        accionPendiente = null
        if (concedido && accion != null) {
            ejecutarCamara(accion)
        } else if (!concedido) {
            alMostrarMensaje(textoPermisoDenegado)
        }
    }

    val solicitarCamaraConPermiso = { accion: AccionCamaraPendiente ->
        val tienePermiso = ContextCompat.checkSelfPermission(
            contexto,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (tienePermiso) {
            ejecutarCamara(accion)
        } else {
            accionPendiente = accion
            lanzadorPermisoCamara.launch(Manifest.permission.CAMERA)
        }
    }

    val lanzadorMediaUnico = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            alSeleccionar(arrayOf(uri))
        }
    }

    val lanzadorMediaMultiple = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            alSeleccionar(uris.toTypedArray())
        }
    }

    val lanzadorAudioComoVideo = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            alElegirAudioComoVideo?.invoke(uri)
        }
    }

    val lanzadorAudioRespaldo = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            alElegirAudioComoVideo?.invoke(uri)
        }
    }

    val lanzadorMediaRespaldoUnico = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            alSeleccionar(arrayOf(uri))
        }
    }

    val lanzadorMediaRespaldoMultiple = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            alSeleccionar(uris.toTypedArray())
        }
    }

    val (aceptaImagenes, aceptaVideos) = remember(solicitud.tiposAceptados) {
        resolverTiposMultimedia(solicitud.tiposAceptados)
    }

    ModalBottomSheet(
        onDismissRequest = alCancelar,
        sheetState = estadoHoja,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.selector_titulo),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.selector_subtitulo),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))

            if (aceptaImagenes) {
                OpcionSelectorModal(
                    icono = Icons.Outlined.CameraAlt,
                    titulo = stringResource(R.string.opcion_tomar_foto),
                    descripcion = stringResource(R.string.opcion_tomar_foto_desc),
                    etiquetaPrueba = "opcion_tomar_foto",
                    alPulsar = { solicitarCamaraConPermiso(AccionCamaraPendiente.FOTO) }
                )
            }

            if (aceptaVideos) {
                OpcionSelectorModal(
                    icono = Icons.Outlined.Videocam,
                    titulo = stringResource(R.string.opcion_grabar_video),
                    descripcion = stringResource(R.string.opcion_grabar_video_desc),
                    etiquetaPrueba = "opcion_grabar_video",
                    alPulsar = { solicitarCamaraConPermiso(AccionCamaraPendiente.VIDEO) }
                )
            }

            val tipoVisual = when {
                aceptaImagenes && aceptaVideos -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
                aceptaVideos -> ActivityResultContracts.PickVisualMedia.VideoOnly
                else -> ActivityResultContracts.PickVisualMedia.ImageOnly
            }
            val tituloGaleria = when {
                aceptaImagenes && aceptaVideos -> stringResource(R.string.opcion_elegir_galeria_media)
                aceptaVideos -> stringResource(R.string.opcion_elegir_video)
                else -> stringResource(R.string.opcion_elegir_imagen)
            }
            val descGaleria = when {
                aceptaImagenes && aceptaVideos -> stringResource(R.string.opcion_elegir_galeria_media_desc)
                aceptaVideos -> stringResource(R.string.opcion_elegir_video_desc)
                else -> stringResource(R.string.opcion_elegir_imagen_desc)
            }

            OpcionSelectorModal(
                icono = Icons.Outlined.PhotoLibrary,
                titulo = tituloGaleria,
                descripcion = descGaleria,
                etiquetaPrueba = "opcion_elegir_imagen",
                alPulsar = {
                    val peticion = PickVisualMediaRequest(tipoVisual)
                    val mimeRespaldo = when {
                        aceptaImagenes && aceptaVideos -> "*/*"
                        aceptaVideos -> "video/*"
                        else -> "image/*"
                    }
                    val lanzado = runCatching {
                        if (solicitud.permiteMultiples) {
                            lanzadorMediaMultiple.launch(peticion)
                        } else {
                            lanzadorMediaUnico.launch(peticion)
                        }
                        true
                    }.onFailure { error ->
                        Log.e("MigtenSelector", "Error al abrir selector multimedia", error)
                    }.getOrDefault(false)
                    if (!lanzado) {
                        val respaldoOk = runCatching {
                            if (solicitud.permiteMultiples) {
                                lanzadorMediaRespaldoMultiple.launch(mimeRespaldo)
                            } else {
                                lanzadorMediaRespaldoUnico.launch(mimeRespaldo)
                            }
                            true
                        }.onFailure { error ->
                            Log.e("MigtenSelector", "Error al abrir selector de respaldo", error)
                        }.getOrDefault(false)
                        if (!respaldoOk) {
                            alMostrarMensaje(textoErrorSelector)
                        }
                    }
                }
            )

            if (aceptaVideos && alElegirAudioComoVideo != null) {
                OpcionSelectorModal(
                    icono = Icons.Outlined.GraphicEq,
                    titulo = stringResource(R.string.opcion_audio_como_video),
                    descripcion = stringResource(R.string.opcion_audio_como_video_desc),
                    etiquetaPrueba = "opcion_audio_como_video",
                    alPulsar = {
                        val lanzado = runCatching {
                            lanzadorAudioComoVideo.launch("audio/*")
                            true
                        }.onFailure { error ->
                            Log.e("MigtenSelector", "Error al abrir selector de audio", error)
                        }.getOrDefault(false)
                        if (!lanzado) {
                            val respaldoOk = runCatching {
                                lanzadorAudioRespaldo.launch(arrayOf("audio/*"))
                                true
                            }.onFailure { error ->
                                Log.e("MigtenSelector", "Error al abrir documento de audio", error)
                            }.getOrDefault(false)
                            if (!respaldoOk) {
                                alMostrarMensaje(textoErrorSelector)
                            }
                        }
                    }
                )
            }

            if (aceptaImagenes && alCrearImagen != null) {
                OpcionSelectorModal(
                    icono = Icons.Outlined.Brush,
                    titulo = stringResource(R.string.opcion_crear_imagen),
                    descripcion = stringResource(R.string.opcion_crear_imagen_desc),
                    etiquetaPrueba = "opcion_crear_imagen",
                    alPulsar = alCrearImagen
                )
            }

            if (aceptaImagenes && alCrearCollage != null) {
                OpcionSelectorModal(
                    icono = Icons.Outlined.Collections,
                    titulo = stringResource(R.string.opcion_crear_collage),
                    descripcion = stringResource(R.string.opcion_crear_collage_desc),
                    etiquetaPrueba = "opcion_crear_collage",
                    alPulsar = alCrearCollage
                )
            }

            if (alAbrirGaleria != null || alAbrirAjustes != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (alAbrirGaleria != null) {
                        OutlinedButton(
                            onClick = alAbrirGaleria,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("opcion_acceso_galeria")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Collections,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.opcion_acceso_galeria),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                    if (alAbrirAjustes != null) {
                        OutlinedButton(
                            onClick = alAbrirAjustes,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("opcion_acceso_ajustes")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.opcion_acceso_ajustes),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuImagenModal(
    alDescargar: () -> Unit,
    alCancelar: () -> Unit
) {
    val estadoHoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = alCancelar,
        sheetState = estadoHoja,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.menu_imagen_titulo),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            OpcionSelectorModal(
                icono = Icons.Outlined.Download,
                titulo = stringResource(R.string.menu_imagen_descargar),
                descripcion = stringResource(R.string.menu_imagen_descargar_desc),
                etiquetaPrueba = "opcion_descargar_imagen",
                alPulsar = alDescargar
            )

            TextButton(
                onClick = alCancelar,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("boton_cancelar_menu_imagen")
            ) {
                Text(
                    text = stringResource(R.string.menu_imagen_cancelar),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun DialogoElegirEdicionImagen(
    alEditar: () -> Unit,
    alSubirTalCual: () -> Unit,
    alCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = alCancelar,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = stringResource(R.string.elegir_edicion_titulo),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = stringResource(R.string.elegir_edicion_mensaje),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = alEditar,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("boton_editar_imagen")
            ) {
                Text(stringResource(R.string.boton_editar_imagen))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = alSubirTalCual,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("boton_subir_tal_cual")
            ) {
                Text(
                    text = stringResource(R.string.boton_subir_tal_cual),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    )
}

@Composable
fun DialogoElegirEdicionVideo(
    alEditar: () -> Unit,
    alSubirTalCual: () -> Unit,
    alCancelar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = alCancelar,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = stringResource(R.string.elegir_edicion_video_titulo),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = stringResource(R.string.elegir_edicion_video_mensaje),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = alEditar,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("boton_editar_video")
            ) {
                Text(stringResource(R.string.boton_editar_video))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = alSubirTalCual,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("boton_subir_video_tal_cual")
            ) {
                Text(
                    text = stringResource(R.string.boton_subir_tal_cual),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    )
}

@Composable
private fun OpcionSelectorModal(
    icono: ImageVector,
    titulo: String,
    descripcion: String,
    etiquetaPrueba: String,
    alPulsar: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(etiquetaPrueba)
            .clickable(onClick = alPulsar),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icono,
                contentDescription = titulo,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = descripcion,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

internal fun resolverTiposMultimedia(tiposAceptados: List<String>): Pair<Boolean, Boolean> {
    if (tiposAceptados.isEmpty()) return true to true

    val aceptaTodo = tiposAceptados.any { it.trim() == "*/*" }
    if (aceptaTodo) return true to true

    val imagenes = tiposAceptados.any { tipo ->
        val t = tipo.trim().lowercase()
        t.startsWith("image") || t in setOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".bmp", ".heic", ".heif")
    }
    val videos = tiposAceptados.any { tipo ->
        val t = tipo.trim().lowercase()
        t.startsWith("video") || t in setOf(".mp4", ".mov", ".webm", ".mkv", ".avi", ".3gp", ".m4v")
    }

    return if (!imagenes && !videos) {
        true to true
    } else {
        imagenes to videos
    }
}

private fun crearUriCapturaTemporal(contexto: Context, esVideo: Boolean): Uri? {
    return runCatching {
        val carpeta = File(contexto.cacheDir, "fotos_camara").apply { mkdirs() }
        val archivo = File.createTempFile(
            if (esVideo) "video_" else "captura_",
            if (esVideo) ".mp4" else ".jpg",
            carpeta
        )
        FileProvider.getUriForFile(
            contexto,
            "${contexto.packageName}.proveedor_archivos",
            archivo
        )
    }.getOrNull()
}
