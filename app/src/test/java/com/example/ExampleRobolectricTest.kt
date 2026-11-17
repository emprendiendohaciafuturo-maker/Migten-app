package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.datos.ConstantesMigten
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun nombreAplicacionEsMigten() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        val nombreApp = contexto.getString(R.string.app_name)
        assertEquals("Migten", nombreApp)
    }

    @Test
    fun validaDominiosPermitidosMigten() {
        assertTrue(ConstantesMigten.esUrlMigten("https://www.migten.com"))
        assertTrue(ConstantesMigten.esUrlMigten("https://migten.com/usuario/perfil"))
        assertTrue(ConstantesMigten.esUrlMigten("http://www.migten.com/publicacion"))
        assertFalse(ConstantesMigten.esUrlMigten("https://www.google.com"))
        assertFalse(ConstantesMigten.esUrlMigten("mailto:soporte@migten.com"))
        assertEquals(
            "https://www.migten.com/foro",
            ConstantesMigten.normalizarUrlMigten("http://www.migten.com/foro")
        )
        assertEquals(
            ConstantesMigten.URL_PRINCIPAL,
            ConstantesMigten.normalizarUrlMigten("https://externo.com")
        )
    }
}
