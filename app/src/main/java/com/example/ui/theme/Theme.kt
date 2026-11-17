package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val EsquemaOscuro = darkColorScheme(
    primary = BlancoSuave,
    onPrimary = NegroPuro,
    secondary = GrisTextoOscuro,
    onSecondary = NegroPuro,
    background = NegroPuro,
    onBackground = BlancoSuave,
    surface = NegroPuro,
    onSurface = BlancoSuave,
    surfaceVariant = GrisSuperficieOscura,
    onSurfaceVariant = GrisTextoOscuro,
    outline = GrisBordeOscuro,
    outlineVariant = GrisBordeOscuro
)

private val EsquemaClaro = lightColorScheme(
    primary = NegroPuro,
    onPrimary = BlancoPuro,
    secondary = GrisTextoClaro,
    onSecondary = BlancoPuro,
    background = BlancoPuro,
    onBackground = NegroPuro,
    surface = BlancoPuro,
    onSurface = NegroPuro,
    surfaceVariant = GrisSuperficieClara,
    onSurfaceVariant = GrisTextoClaro,
    outline = GrisBordeClaro,
    outlineVariant = GrisBordeClaro
)

@Composable
fun TemaMigten(
    temaOscuro: Boolean = isSystemInDarkTheme(),
    contenido: @Composable () -> Unit
) {
    val esquemaColor = if (temaOscuro) EsquemaOscuro else EsquemaClaro

    MaterialTheme(
        colorScheme = esquemaColor,
        typography = TipografiaMigten,
        content = contenido
    )
}
