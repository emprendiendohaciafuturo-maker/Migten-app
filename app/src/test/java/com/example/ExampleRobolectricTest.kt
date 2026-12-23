package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.datos.ConstantesMigten
import com.example.datos.RepositorioActualizacion
import com.example.datos.RepositorioNotificaciones
import com.example.datos.UtilidadMultimedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    fun normalizaCantidadNotificacionesIncluyendoNueveMas() {
        assertEquals("0", RepositorioNotificaciones.normalizarCantidad(0))
        assertEquals("4", RepositorioNotificaciones.normalizarCantidad(4))
        assertEquals("9+", RepositorioNotificaciones.normalizarCantidad("9+"))
        assertEquals("12", RepositorioNotificaciones.normalizarCantidad(" 12 "))
        assertEquals("0", RepositorioNotificaciones.normalizarCantidad(null))
    }

    @Test
    fun analizaRespuestaActualizacionCorrectamente() {
        val jsonConCambio = """
            {"estado":"bien","aplicacion":{"actualizacion":"si","version":"1.1a","fecha":"2026/12/18"}}
        """.trimIndent()
        val info = RepositorioActualizacion.analizarRespuestaActualizacion(jsonConCambio, "1.0")
        assertNotNull(info)
        assertEquals("1.1a", info?.versionNueva)
        assertEquals("2026/12/18", info?.fechaLanzamiento)

        val mismaVersion = RepositorioActualizacion.analizarRespuestaActualizacion(jsonConCambio, "1.1a")
        assertNull(mismaVersion)

        val jsonSinActualizacion = """
            {"estado":"bien","aplicacion":{"actualizacion":"no","version":"1.1a","fecha":"2026/12/18"}}
        """.trimIndent()
        assertNull(RepositorioActualizacion.analizarRespuestaActualizacion(jsonSinActualizacion, "1.0"))

        val jsonError = """
            {"estado":"error","aplicacion":{"actualizacion":"si","version":"1.1a","fecha":"2026/12/18"}}
        """.trimIndent()
        assertNull(RepositorioActualizacion.analizarRespuestaActualizacion(jsonError, "1.0"))
    }

    @Test
    fun distingueGifVideoEImagenEditable() {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        val gifUri = Uri.parse("file:///tmp/animacion.gif")
        val videoUri = Uri.parse("file:///tmp/clip.mp4")
        val fotoUri = Uri.parse("file:///tmp/foto.jpg")

        assertTrue(UtilidadMultimedia.esGif(contexto, gifUri))
        assertFalse(UtilidadMultimedia.esImagenEditable(contexto, gifUri))

        assertTrue(UtilidadMultimedia.esVideo(contexto, videoUri))
        assertFalse(UtilidadMultimedia.esImagenEditable(contexto, videoUri))

        assertTrue(UtilidadMultimedia.esImagenEditable(contexto, fotoUri))
    }

    @Test
    fun resuelveTiposSoloMultimediaIncluyendoGif() {
        assertEquals(true to true, com.example.vista.resolverTiposMultimedia(emptyList()))
        assertEquals(true to true, com.example.vista.resolverTiposMultimedia(listOf("*/*")))
        assertEquals(true to false, com.example.vista.resolverTiposMultimedia(listOf("image/gif")))
        assertEquals(false to true, com.example.vista.resolverTiposMultimedia(listOf("video/mp4")))
        assertEquals(true to true, com.example.vista.resolverTiposMultimedia(listOf("application/pdf")))
    }

    @Test
    fun infiereNombreYMimeParaDescargaDeImagenes() {
        assertEquals(
            "image/gif",
            UtilidadMultimedia.inferirMimeImagenDeUrl("https://www.migten.com/media/gato.gif?v=1")
        )
        assertEquals(
            "gato.gif",
            UtilidadMultimedia.sugerirNombreImagen("https://www.migten.com/media/gato.gif?v=1", "image/gif")
        )
        assertEquals(
            "image/png",
            UtilidadMultimedia.inferirMimeImagenDeUrl("https://www.migten.com/media/banner.png")
        )
        assertEquals(
            "12345.jpg",
            UtilidadMultimedia.sugerirNombreImagen("https://www.migten.com/img/12345", "image/jpeg")
        )
    }
}
