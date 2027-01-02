package com.example.vista

import android.content.Context
import android.net.Uri
import android.os.PowerManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.datos.AlmacenPreferencias
import com.example.datos.PerfilCompresion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AjustesPantalla(
    eliminarExifActivo: Boolean,
    bloqueoActivo: Boolean,
    perfilCompresion: PerfilCompresion,
    alCambiarExif: (Boolean) -> Unit,
    alCambiarBloqueo: (Boolean) -> Unit,
    alCambiarPerfil: (PerfilCompresion) -> Unit,
    alAbrirAjustesBateria: () -> Unit,
    alCerrar: () -> Unit,
    alMostrarMensaje: (String) -> Unit
) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    val mensajeBloqueoNoDisp = stringResource(R.string.ajustes_bloqueo_no_disponible)
    val tituloActivarBloqueo = stringResource(R.string.bloqueo_activar_titulo)
    val subtituloActivarBloqueo = stringResource(R.string.bloqueo_activar_subtitulo)
    val mensajeCacheLimpiado = stringResource(R.string.ajustes_cache_limpiado)

    var bytesCache by remember {
        mutableLongStateOf(calcularTamanoDirectorio(contexto.cacheDir))
    }

    val energia = remember(contexto) {
        contexto.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val bateriaExcluida = remember(energia) {
        energia?.isIgnoringBatteryOptimizations(contexto.packageName) ?: false
    }

    BackHandler { alCerrar() }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ajustes_pantalla"),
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
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = alCerrar,
                    modifier = Modifier.testTag("ajustes_cerrar")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.ajustes_cerrar),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = stringResource(R.string.ajustes_titulo),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.width(48.dp))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Subida y privacidad
                SeccionAjustes(
                    icono = Icons.Outlined.Security,
                    titulo = stringResource(R.string.ajustes_seccion_subida)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.ajustes_exif_titulo),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.ajustes_exif_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = eliminarExifActivo,
                            onCheckedChange = alCambiarExif,
                            modifier = Modifier.testTag("ajustes_switch_exif")
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.ajustes_calidad_titulo),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SelectorPerfilCompresion(
                        seleccionado = perfilCompresion,
                        alElegir = alCambiarPerfil
                    )
                }

                // Seguridad
                SeccionAjustes(
                    icono = Icons.Outlined.Lock,
                    titulo = stringResource(R.string.ajustes_seccion_seguridad)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.ajustes_bloqueo_titulo),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.ajustes_bloqueo_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = bloqueoActivo,
                            onCheckedChange = { quiereActivar ->
                                if (quiereActivar) {
                                    val actividad = contexto as? FragmentActivity
                                    if (actividad == null || !GestorBloqueoApp.estaDisponible(contexto)) {
                                        alMostrarMensaje(mensajeBloqueoNoDisp)
                                    } else {
                                        GestorBloqueoApp.solicitarAutenticacion(
                                            actividad = actividad,
                                            titulo = tituloActivarBloqueo,
                                            subtitulo = subtituloActivarBloqueo,
                                            alExito = { alCambiarBloqueo(true) }
                                        )
                                    }
                                } else {
                                    alCambiarBloqueo(false)
                                }
                            },
                            modifier = Modifier.testTag("ajustes_switch_bloqueo")
                        )
                    }
                }

                // Notificaciones (solo segundo plano)
                SeccionAjustes(
                    icono = Icons.Outlined.NotificationsNone,
                    titulo = stringResource(R.string.ajustes_seccion_notificaciones)
                ) {
                    Text(
                        text = stringResource(R.string.ajustes_notif_solo_fondo),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.ajustes_notif_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            if (bateriaExcluida) R.string.ajustes_bateria_estado_ok
                            else R.string.ajustes_bateria_estado_restringida
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = alAbrirAjustesBateria,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ajustes_boton_bateria")
                    ) {
                        Text(
                            text = stringResource(R.string.ajustes_bateria_abrir),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Almacenamiento temporal
                SeccionAjustes(
                    icono = Icons.Outlined.DeleteOutline,
                    titulo = stringResource(R.string.ajustes_seccion_almacenamiento)
                ) {
                    Text(
                        text = stringResource(
                            R.string.ajustes_cache_actual,
                            AlmacenPreferencias.formatearPesoBytes(bytesCache)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(
                        onClick = {
                            alcance.launch {
                                val restante = withContext(Dispatchers.IO) {
                                    limpiarTemporales(contexto.cacheDir)
                                    calcularTamanoDirectorio(contexto.cacheDir)
                                }
                                bytesCache = restante
                                alMostrarMensaje(mensajeCacheLimpiado)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ajustes_limpiar_cache")
                    ) {
                        Text(
                            text = stringResource(R.string.ajustes_cache_limpiar),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SelectorPerfilCompresion(
    seleccionado: PerfilCompresion,
    alElegir: (PerfilCompresion) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PerfilCompresion.entries.forEach { perfil ->
            FilterChip(
                selected = perfil == seleccionado,
                onClick = { alElegir(perfil) },
                label = { Text(stringResource(perfil.etiquetaRes)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("perfil_compresion_${perfil.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun SeccionAjustes(
    icono: ImageVector,
    titulo: String,
    contenido: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = titulo,
                    tint = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            contenido()
        }
    }
}

private fun calcularTamanoDirectorio(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    return dir.walkTopDown()
        .filter { it.isFile }
        .sumOf { it.length() }
}

private fun limpiarTemporales(cacheDir: File?) {
    if (cacheDir == null || !cacheDir.exists()) return
    listOf("fotos_camara", "compartidos").forEach { nombre ->
        val sub = File(cacheDir, nombre)
        if (sub.exists()) {
            sub.deleteRecursively()
        }
    }
}
