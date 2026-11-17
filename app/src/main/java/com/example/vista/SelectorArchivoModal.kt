package com.example.vista

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.webkit.MimeTypeMap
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
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorArchivoModal(
    solicitud: SolicitudArchivo,
    alSeleccionar: (Array<Uri>) -> Unit,
    alCancelar: () -> Unit,
    alMostrarMensaje: (String) -> Unit
) {
    val contexto = LocalContext.current
    val estadoHoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var uriFotoTemporal by remember { mutableStateOf<Uri?>(null) }

    val textoPermisoDenegado = stringResource(R.string.permiso_camara_denegado)
    val textoErrorCamara = stringResource(R.string.error_preparar_camara)

    val lanzadorCamara = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { exito ->
        val uri = uriFotoTemporal
        if (exito && uri != null) {
            alSeleccionar(arrayOf(uri))
        }
    }

    val iniciarCamara = {
        val uriNueva = crearUriFotoTemporal(contexto)
        if (uriNueva != null) {
            uriFotoTemporal = uriNueva
            lanzadorCamara.launch(uriNueva)
        } else {
            alMostrarMensaje(textoErrorCamara)
        }
    }

    val lanzadorPermisoCamara = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) {
            iniciarCamara()
        } else {
            alMostrarMensaje(textoPermisoDenegado)
        }
    }

    val lanzadorFotoUnica = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            alSeleccionar(arrayOf(uri))
        }
    }

    val lanzadorFotoMultiple = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            alSeleccionar(uris.toTypedArray())
        }
    }

    val lanzadorDocumentoUnico = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            alSeleccionar(arrayOf(uri))
        }
    }

    val lanzadorDocumentosMultiples = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            alSeleccionar(uris.toTypedArray())
        }
    }

    val aceptaImagenes = remember(solicitud.tiposAceptados) {
        solicitud.tiposAceptados.isEmpty() || solicitud.tiposAceptados.any { tipo ->
            tipo == "*/*" || tipo.startsWith("image") ||
                tipo.equals(".jpg", ignoreCase = true) ||
                tipo.equals(".jpeg", ignoreCase = true) ||
                tipo.equals(".png", ignoreCase = true) ||
                tipo.equals(".webp", ignoreCase = true)
        }
    }

    val tiposMimeNormalizados = remember(solicitud.tiposAceptados) {
        normalizarTiposMime(solicitud.tiposAceptados)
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
                    alPulsar = {
                        val tienePermiso = ContextCompat.checkSelfPermission(
                            contexto,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (tienePermiso) {
                            iniciarCamara()
                        } else {
                            lanzadorPermisoCamara.launch(Manifest.permission.CAMERA)
                        }
                    }
                )

                OpcionSelectorModal(
                    icono = Icons.Outlined.PhotoLibrary,
                    titulo = stringResource(R.string.opcion_elegir_imagen),
                    descripcion = stringResource(R.string.opcion_elegir_imagen_desc),
                    etiquetaPrueba = "opcion_elegir_imagen",
                    alPulsar = {
                        val peticion = PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                        if (solicitud.permiteMultiples) {
                            lanzadorFotoMultiple.launch(peticion)
                        } else {
                            lanzadorFotoUnica.launch(peticion)
                        }
                    }
                )
            }

            OpcionSelectorModal(
                icono = Icons.Outlined.AttachFile,
                titulo = stringResource(R.string.opcion_elegir_archivo),
                descripcion = stringResource(R.string.opcion_elegir_archivo_desc),
                etiquetaPrueba = "opcion_elegir_archivo",
                alPulsar = {
                    if (solicitud.permiteMultiples) {
                        lanzadorDocumentosMultiples.launch(tiposMimeNormalizados)
                    } else {
                        lanzadorDocumentoUnico.launch(tiposMimeNormalizados)
                    }
                }
            )
        }
    }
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

private fun crearUriFotoTemporal(contexto: Context): Uri? {
    return runCatching {
        val carpeta = File(contexto.cacheDir, "fotos_camara").apply { mkdirs() }
        val archivo = File.createTempFile("captura_", ".jpg", carpeta)
        FileProvider.getUriForFile(
            contexto,
            "${contexto.packageName}.proveedor_archivos",
            archivo
        )
    }.getOrNull()
}

private fun normalizarTiposMime(tiposCrudos: List<String>): Array<String> {
    if (tiposCrudos.isEmpty()) return arrayOf("*/*")
    val mapaMime = MimeTypeMap.getSingleton()
    val convertidos = tiposCrudos.mapNotNull { tipo ->
        when {
            tipo.contains("/") -> tipo
            tipo.startsWith(".") -> mapaMime.getMimeTypeFromExtension(tipo.removePrefix(".").lowercase())
            else -> null
        }
    }.distinct()
    return if (convertidos.isEmpty()) arrayOf("*/*") else convertidos.toTypedArray()
}
