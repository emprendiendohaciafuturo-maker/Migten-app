package com.example.datos

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.almacenDatos by preferencesDataStore(name = "preferencias_migten")

object AlmacenPreferencias {
    private val CLAVE_ULTIMO_CONTEO = intPreferencesKey("ultimo_conteo_notificaciones")

    suspend fun obtenerUltimoConteo(contexto: Context): Int {
        return contexto.almacenDatos.data
            .map { prefs -> prefs[CLAVE_ULTIMO_CONTEO] ?: 0 }
            .first()
    }

    suspend fun guardarUltimoConteo(contexto: Context, cantidad: Int) {
        contexto.almacenDatos.edit { prefs ->
            prefs[CLAVE_ULTIMO_CONTEO] = cantidad.coerceAtLeast(0)
        }
    }
}
