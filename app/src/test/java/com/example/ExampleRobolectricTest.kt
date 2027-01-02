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

    @Test
    fun historialEditorDeshacerRehacerYLimite() {
        val historial = com.example.vista.HistorialEditor(maxPasos = 3)
        assertFalse(historial.puedeDeshacer)
        assertFalse(historial.puedeRehacer)

        val e1 = historial.actual.copy(rotacionGrados = 90)
        val e2 = e1.copy(voltearHorizontal = true)
        val e3 = e2.copy(voltearVertical = true)
        val e4 = e3.copy(textos = listOf(com.example.vista.TextoImagen(id = 1, texto = "Hola")))

        historial.registrar(e1)
        historial.registrar(e2)
        historial.registrar(e3)
        historial.registrar(e4)

        assertTrue(historial.puedeDeshacer)
        assertEquals(e3, historial.deshacer())
        assertTrue(historial.puedeRehacer)
        assertEquals(e2, historial.deshacer())
        assertEquals(e1, historial.deshacer())
        assertFalse(historial.puedeDeshacer) // e0 salió por maxPasos = 3

        assertEquals(e2, historial.rehacer())
        val ramaNueva = e2.copy(efecto = com.example.vista.EfectoImagen.SEPIA)
        historial.registrar(ramaNueva)
        assertFalse(historial.puedeRehacer)
        assertEquals(ramaNueva, historial.actual)
    }

    @Test
    fun recorteNueveDieciseisYTextoProporcional() {
        val ratio916 = com.example.vista.ProporcionRecorte.NUEVE_DIECISEIS.ratio
        assertNotNull(ratio916)
        assertEquals(9f / 16f, ratio916!!, 0.0001f)

        val rect = com.example.vista.MotorEditorImagen.ajustarARatio(ratio916, ratioImagen = 1f)
        val ancho = rect.der - rect.izq
        val alto = rect.abajo - rect.arriba
        assertEquals(9f / 16f, ancho / alto, 0.01f)
        assertTrue(rect.izq in 0f..1f && rect.arriba in 0f..1f)
        assertTrue(rect.der in 0f..1f && rect.abajo in 0f..1f)

        // Exacta proporcionalidad entre vista previa (500x1000) y exportación (1000x2000)
        val (px1, py1) = com.example.vista.MotorEditorImagen.calcularCentroTextoPixel(0.25f, 0.75f, 500f, 1000f)
        val (px2, py2) = com.example.vista.MotorEditorImagen.calcularCentroTextoPixel(0.25f, 0.75f, 1000f, 2000f)
        assertEquals(px1 * 2f, px2, 0.001f)
        assertEquals(py1 * 2f, py2, 0.001f)

        val tam1 = com.example.vista.MotorEditorImagen.calcularTamanoTexto(500f, 1000f, 1.2f)
        val tam2 = com.example.vista.MotorEditorImagen.calcularTamanoTexto(1000f, 2000f, 1.2f)
        assertEquals(tam1 * 2f, tam2, 0.001f)
    }

    @Test
    fun formateaTiempoDeVideoCorrectamente() {
        assertEquals("00:00", com.example.vista.formatearTiempoMs(0L))
        assertEquals("00:09", com.example.vista.formatearTiempoMs(9500L))
        assertEquals("01:25", com.example.vista.formatearTiempoMs(85000L))
        assertEquals("00:00", com.example.vista.formatearTiempoMs(-500L))
    }

    @Test
    fun calculaGeometriaPreviewVideoCorrectamente() {
        // Video horizontal 16:9 sin rotar en marco cuadrado 1:1
        val cuadrada = com.example.vista.calcularGeometriaPreviewVideo(
            maxW = 400f,
            maxH = 600f,
            ratioVideoSinRotar = 16f / 9f,
            rotacionGrados = 0,
            ratioRecorte = 1f
        )
        assertEquals(400f, cuadrada.frameW, 0.1f)
        assertEquals(400f, cuadrada.frameH, 0.1f)
        assertTrue(cuadrada.drawW >= cuadrada.frameW)
        assertTrue(cuadrada.drawH >= cuadrada.frameH)
        assertEquals(16f / 9f, cuadrada.drawW / cuadrada.drawH, 0.01f)

        // Video horizontal 16:9 rotado 90 grados en marco vertical 9:16
        val verticalRotado = com.example.vista.calcularGeometriaPreviewVideo(
            maxW = 400f,
            maxH = 800f,
            ratioVideoSinRotar = 16f / 9f,
            rotacionGrados = 90,
            ratioRecorte = 9f / 16f
        )
        assertEquals(9f / 16f, verticalRotado.frameW / verticalRotado.frameH, 0.01f)
        // Tras rotar 90°, (drawH, drawW) debe cubrir (frameW, frameH)
        assertTrue(verticalRotado.drawH >= verticalRotado.frameW - 0.1f)
        assertTrue(verticalRotado.drawW >= verticalRotado.frameH - 0.1f)

        // Original con rotación 90° invierte la proporción del marco
        val origRotado = com.example.vista.calcularGeometriaPreviewVideo(
            maxW = 400f,
            maxH = 800f,
            ratioVideoSinRotar = 16f / 9f,
            rotacionGrados = 90,
            ratioRecorte = null
        )
        assertEquals(9f / 16f, origRotado.frameW / origRotado.frameH, 0.01f)
    }

    @Test
    fun textosTemporizadosVideoYLimites() {
        val capa = com.example.vista.TextoVideo(
            id = 1,
            texto = "Hola",
            inicioMs = 2000L,
            finMs = 5000L
        )
        assertFalse(com.example.vista.MotorEditorVideo.estaTextoVisible(capa, 1999L))
        assertTrue(com.example.vista.MotorEditorVideo.estaTextoVisible(capa, 2000L))
        assertTrue(com.example.vista.MotorEditorVideo.estaTextoVisible(capa, 3500L))
        assertTrue(com.example.vista.MotorEditorVideo.estaTextoVisible(capa, 5000L))
        assertFalse(com.example.vista.MotorEditorVideo.estaTextoVisible(capa, 5001L))
        assertFalse(com.example.vista.MotorEditorVideo.estaTextoVisible(capa.copy(texto = "  "), 3000L))

        // Garantiza mínimo 1s y límite máximo = duración del video
        val (ini1, fin1) = com.example.vista.MotorEditorVideo.normalizarRangoTexto(4000L, 4200L, 10000L)
        assertEquals(4000L, ini1)
        assertEquals(5000L, fin1)

        val (ini2, fin2) = com.example.vista.MotorEditorVideo.normalizarRangoTexto(9800L, 12000L, 10000L)
        assertEquals(9000L, ini2)
        assertEquals(10000L, fin2)

        val (iniCorto, finCorto) = com.example.vista.MotorEditorVideo.normalizarRangoTexto(0L, 1000L, 600L)
        assertEquals(0L, iniCorto)
        assertEquals(600L, finCorto)

        // Overlay seguro mantiene proporción sin superar 1280px
        val (ow, oh) = com.example.vista.MotorEditorVideo.calcularTamanoOverlaySeguro(3840, 2160, 1280)
        assertEquals(1280, ow)
        assertEquals(720, oh)

        val nuevo = com.example.vista.MotorEditorVideo.crearTextoVideoInicial(
            id = 2,
            posicionActualMs = 3000L,
            inicioPermitidoMs = 0L,
            finPermitidoMs = 8000L,
            duracionTotalMs = 8000L
        )
        assertEquals(3000L, nuevo.inicioMs)
        assertEquals(6000L, nuevo.finMs)
        assertEquals(0.5f, nuevo.centroX, 0.001f)
        assertEquals(0.5f, nuevo.centroY, 0.001f)
    }

    @Test
    fun multitextoImagenYMapeoRecorte() {
        val recorte = com.example.vista.RectNormalizado(izq = 0.2f, arriba = 0.1f, der = 0.8f, abajo = 0.9f)
        val t1 = com.example.vista.MotorEditorImagen.crearTextoImagenInicial(
            id = 1,
            cantidadExistente = 0,
            recorte = recorte,
            textoInicial = "Texto"
        )
        val t2 = com.example.vista.MotorEditorImagen.crearTextoImagenInicial(
            id = 2,
            cantidadExistente = 1,
            recorte = recorte,
            textoInicial = "Texto"
        )
        assertEquals("Texto", t1.texto)
        assertTrue(t1.centroX in recorte.izq..recorte.der)
        assertTrue(t1.centroY in recorte.arriba..recorte.abajo)
        assertTrue(t1.centroY != t2.centroY)

        val centro = com.example.vista.MotorEditorImagen.mapearViewportAImagenNorm(
            vx = 0.5f,
            vy = 0.5f,
            recorte = recorte
        )
        assertEquals(0.5f, centro.x, 0.001f)
        assertEquals(0.5f, centro.y, 0.001f)

        val origen = com.example.vista.MotorEditorImagen.mapearViewportAImagenNorm(
            vx = 0f,
            vy = 0f,
            recorte = recorte
        )
        assertEquals(0.2f, origen.x, 0.001f)
        assertEquals(0.1f, origen.y, 0.001f)

        val esquina = com.example.vista.MotorEditorImagen.mapearViewportAImagenNorm(
            vx = 1f,
            vy = 1f,
            recorte = recorte
        )
        assertEquals(0.8f, esquina.x, 0.001f)
        assertEquals(0.9f, esquina.y, 0.001f)
    }

    @Test
    fun lineaTiempoVisualMatematicas() {
        assertEquals(0.25f, com.example.vista.MotorEditorVideo.tiempoAPosicionNorm(2500L, 0L, 10000L), 0.001f)
        assertEquals(0.5f, com.example.vista.MotorEditorVideo.tiempoAPosicionNorm(6000L, 2000L, 10000L), 0.001f)
        assertEquals(6000L, com.example.vista.MotorEditorVideo.posicionNormATiempo(0.5f, 2000L, 10000L))

        val (movIni, movFin) = com.example.vista.MotorEditorVideo.desplazarBloqueTiempo(
            inicioMs = 2000L,
            finMs = 5000L,
            deltaMs = 6000L,
            minTotalMs = 0L,
            maxTotalMs = 10000L
        )
        assertEquals(7000L, movIni)
        assertEquals(10000L, movFin)

        val (resIni, resFin) = com.example.vista.MotorEditorVideo.redimensionarInicioBloque(
            nuevoInicioMs = 4800L,
            finMs = 5000L,
            minTotalMs = 0L,
            maxTotalMs = 10000L
        )
        assertEquals(4000L, resIni)
        assertEquals(5000L, resFin)

        val (finIni, finFin) = com.example.vista.MotorEditorVideo.redimensionarFinBloque(
            inicioMs = 4000L,
            nuevoFinMs = 4200L,
            minTotalMs = 0L,
            maxTotalMs = 10000L
        )
        assertEquals(4000L, finIni)
        assertEquals(5000L, finFin)
    }

    @Test
    fun animacionAudioVideoDeterministaYAcotada() {
        val barrasA = com.example.vista.MotorAudioVideo.calcularBarrasEcualizador(1.25f, cantidad = 20)
        val barrasB = com.example.vista.MotorAudioVideo.calcularBarrasEcualizador(1.25f, cantidad = 20)
        assertEquals(20, barrasA.size)
        assertEquals(barrasA, barrasB)
        assertTrue(barrasA.all { it in 0.1f..1.0f })

        val ondas = com.example.vista.MotorAudioVideo.calcularOndas(2.0f, cantidad = 3)
        assertEquals(3, ondas.size)
        assertTrue(ondas.all { (radio, alfa) -> radio in 0f..1f && alfa in 0f..1f })
    }

    @Test
    fun estimaPesoVideo480pOptimizadoYFormateaBytes() {
        val tresMinMs = 180_000L
        val ligero = com.example.datos.AlmacenPreferencias.estimarPesoVideoBytes(
            duracionMs = tresMinMs,
            bitrateVideoBps = com.example.datos.PerfilCompresion.LIGERO.bitrateAudioVideoBps,
            bitrateAudioBps = com.example.datos.PerfilCompresion.LIGERO.bitrateAudioBps
        )
        val equilibrado = com.example.datos.AlmacenPreferencias.estimarPesoVideoBytes(
            duracionMs = tresMinMs,
            bitrateVideoBps = com.example.datos.PerfilCompresion.EQUILIBRADO.bitrateAudioVideoBps,
            bitrateAudioBps = com.example.datos.PerfilCompresion.EQUILIBRADO.bitrateAudioBps
        )
        // Debe quedar muy por debajo de los ~49 MB anteriores
        assertTrue(ligero < equilibrado)
        assertTrue(equilibrado < 14L * 1024L * 1024L)
        assertEquals("0 KB", com.example.datos.AlmacenPreferencias.formatearPesoBytes(0L))
        assertEquals("1.0 MB", com.example.datos.AlmacenPreferencias.formatearPesoBytes(1024L * 1024L))

        val imgLigera = com.example.datos.AlmacenPreferencias.estimarPesoImagenBytes(
            2000, 1500, com.example.datos.PerfilCompresion.LIGERO
        )
        val imgAlta = com.example.datos.AlmacenPreferencias.estimarPesoImagenBytes(
            2000, 1500, com.example.datos.PerfilCompresion.ALTA
        )
        assertTrue(imgLigera < imgAlta)
    }

    @Test
    fun serializacionBorradorConservaFigurasYTextos() {
        val original = com.example.vista.EstadoEdicionImagen(
            rotacionGrados = 90,
            voltearHorizontal = true,
            efecto = com.example.vista.EfectoImagen.BLANCO_Y_NEGRO,
            proporcion = com.example.vista.ProporcionRecorte.CUADRADA,
            recorte = com.example.vista.RectNormalizado(0.1f, 0.2f, 0.9f, 0.8f),
            textos = listOf(
                com.example.vista.TextoImagen(id = 1, texto = "Hola", centroX = 0.3f, centroY = 0.7f, escala = 1.4f)
            ),
            figuras = listOf(
                com.example.vista.FiguraImagen(
                    tipo = com.example.vista.TipoFigura.FLECHA,
                    x1 = 0.1f,
                    y1 = 0.1f,
                    x2 = 0.8f,
                    y2 = 0.6f,
                    colorArgb = android.graphics.Color.RED,
                    relleno = false,
                    grosorNorm = 0.015f
                )
            )
        )
        val json = com.example.datos.BibliotecaLocal.serializarEstadoImagen(original)
        val restaurado = com.example.datos.BibliotecaLocal.deserializarEstadoImagen(json)
        assertEquals(90, restaurado.rotacionGrados)
        assertTrue(restaurado.voltearHorizontal)
        assertEquals(com.example.vista.EfectoImagen.BLANCO_Y_NEGRO, restaurado.efecto)
        assertEquals(com.example.vista.ProporcionRecorte.CUADRADA, restaurado.proporcion)
        assertEquals(1, restaurado.textos.size)
        assertEquals("Hola", restaurado.textos[0].texto)
        assertEquals(1, restaurado.figuras.size)
        assertEquals(com.example.vista.TipoFigura.FLECHA, restaurado.figuras[0].tipo)
        assertEquals(android.graphics.Color.RED, restaurado.figuras[0].colorArgb)
    }

    @Test
    fun calculaCeldasCollageDentroDeLimites() {
        for (cantidad in 2..4) {
            for (diseno in com.example.vista.DisenoCollage.entries) {
                val celdas = com.example.vista.calcularCeldasCollage(
                    cantidad = cantidad,
                    diseno = diseno,
                    ancho = 1000f,
                    alto = 1000f,
                    separacionPx = 20f
                )
                assertEquals(cantidad, celdas.size)
                assertTrue(celdas.all { it.left >= 0f && it.top >= 0f && it.right <= 1000f && it.bottom <= 1000f })
                assertTrue(celdas.all { it.width() > 0f && it.height() > 0f })
            }
        }
    }

    @Test
    fun plantillasLienzoGeneranCapasEsperadas() {
        val meme = com.example.vista.construirEstadoInicialPlantilla(
            com.example.vista.PlantillaImagen.MEME_CLASICO,
            fondoClaro = false
        )
        assertEquals(2, meme.textos.size)
        assertTrue(meme.figuras.isEmpty())

        val paneles = com.example.vista.construirEstadoInicialPlantilla(
            com.example.vista.PlantillaImagen.DOS_PANELES,
            fondoClaro = true
        )
        assertEquals(2, paneles.textos.size)
        assertEquals(1, paneles.figuras.size)
        assertEquals(com.example.vista.TipoFigura.LINEA, paneles.figuras[0].tipo)

        val etiqueta = com.example.vista.construirEstadoInicialPlantilla(
            com.example.vista.PlantillaImagen.ETIQUETA_OSCURA,
            fondoClaro = false
        )
        assertEquals(1, etiqueta.textos.size)
        assertEquals(1, etiqueta.figuras.size)
        assertEquals(com.example.vista.TipoFigura.RECTANGULO, etiqueta.figuras[0].tipo)
        assertTrue(etiqueta.figuras[0].relleno)
    }

    @Test
    fun resolucionAudioVideoAlineadaYTextoNotificacionesConciso() {
        assertEquals(0, com.example.vista.ANCHO_AUDIO_VIDEO % 16)
        assertEquals(0, com.example.vista.ALTO_AUDIO_VIDEO % 16)
        assertEquals(30, com.example.vista.FPS_AUDIO_VIDEO)

        val contexto = ApplicationProvider.getApplicationContext<Context>()
        val descNotif = contexto.getString(R.string.ajustes_notif_desc)
        assertTrue(descNotif.contains("15 min"))
        assertTrue(descNotif.length < 70)
    }

    @Test
    fun analizaCambiosEnRespuestaActualizacion() {
        val jsonConCambios = """
            {"estado":"bien","aplicacion":{"actualizacion":"si","version":"1.2","fecha":"2027/01/02","cambios":"- Mejoras en collage\n- Corrección de audio"}}
        """.trimIndent()
        val info = RepositorioActualizacion.analizarRespuestaActualizacion(jsonConCambios, "1.0.3")
        assertNotNull(info)
        assertEquals("- Mejoras en collage\n- Corrección de audio", info?.cambios)

        val jsonConNull = """
            {"estado":"bien","aplicacion":{"actualizacion":"si","version":"1.2","fecha":"2027/01/02","cambios":null}}
        """.trimIndent()
        assertEquals("", RepositorioActualizacion.analizarRespuestaActualizacion(jsonConNull, "1.0.3")?.cambios)

        val jsonSinCambios = """
            {"estado":"bien","aplicacion":{"actualizacion":"si","version":"1.2","fecha":"2027/01/02"}}
        """.trimIndent()
        assertEquals("", RepositorioActualizacion.analizarRespuestaActualizacion(jsonSinCambios, "1.0.3")?.cambios)
    }

    @Test
    fun liberaCallbackSubidaAlCerrarHerramientasSinSubir() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val controlador = com.example.vista.ControladorPrincipal(app)

        val herramientas = listOf(
            Pair({ controlador.abrirCollage() }, { controlador.cerrarCollage() }),
            Pair({ controlador.abrirCreadorImagen() }, { controlador.cerrarCreadorImagen() }),
            Pair({ controlador.abrirGaleria() }, { controlador.cerrarGaleria() }),
            Pair({ controlador.abrirAjustes() }, { controlador.cerrarAjustes() })
        )

        herramientas.forEach { (abrir, cerrar) ->
            var llamadas = 0
            var ultimoValor: Array<Uri>? = arrayOf(Uri.parse("file:///pendiente"))
            val callback = android.webkit.ValueCallback<Array<Uri>> { valor ->
                llamadas++
                ultimoValor = valor
            }
            controlador.registrarSelectorArchivo(callback, null)
            assertTrue(controlador.estado.value.hayCallbackSubida)

            abrir()
            assertNull(controlador.estado.value.solicitudArchivo)
            assertTrue(controlador.estado.value.hayCallbackSubida)

            cerrar()
            assertFalse(controlador.estado.value.hayCallbackSubida)
            assertEquals(1, llamadas)
            assertNull(ultimoValor)
        }
    }

    @Test
    fun fragmentActivityAceptaRequestCodeDe32BitsParaSelectores() {
        val controladorActividad = org.robolectric.Robolectric.buildActivity(MainActivity::class.java)
        val actividad = controladorActividad.get()
        // ActivityResultRegistry genera requestCodes >= 0x00010000; fragment 1.2.5 fallaba aqui.
        actividad.startActivityForResult(android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).setType("audio/*"), 0x00010042, null)
    }

    @Test
    fun editorVideoGarantizaMitadDisponibleYDosPistasEnTimeline() {
        listOf(520f, 700f, 880f).forEach { altoDisponible ->
            val maxPanel = com.example.vista.calcularAltoMaximoPanelInferiorDp(altoDisponible)
            val previewMinima = altoDisponible - maxPanel
            assertTrue(previewMinima >= altoDisponible * 0.5f - 0.01f)
            assertEquals(altoDisponible * 0.5f, maxPanel, 0.01f)
        }
        assertEquals(0f, com.example.vista.calcularAltoMaximoPanelInferiorDp(0f), 0.001f)

        assertEquals(2, com.example.vista.MAX_PISTAS_VISIBLES_TIMELINE)
        // Con 2 pistas o menos no hay scroll
        assertEquals(
            0,
            com.example.vista.calcularOffsetScrollPistaPx(
                indice = 1,
                totalPistas = 2,
                altoPistaPx = 48f,
                separacionPx = 2f,
                altoVentanaPx = 102f
            )
        )
        // Con 5 pistas, seleccionar la última desplaza hasta el máximo válido
        val offsetUltima = com.example.vista.calcularOffsetScrollPistaPx(
            indice = 4,
            totalPistas = 5,
            altoPistaPx = 48f,
            separacionPx = 2f,
            altoVentanaPx = 102f
        )
        val altoTotal5 = 5f * 48f + 4f * 2f
        assertEquals((altoTotal5 - 102f).toInt(), offsetUltima)
        assertTrue(offsetUltima > 0)

        assertEquals(5, BuildConfig.VERSION_CODE)
        assertEquals("1.0.4", BuildConfig.VERSION_NAME)
    }
}
