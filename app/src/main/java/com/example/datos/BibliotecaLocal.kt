package com.example.datos

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.vista.EfectoImagen
import com.example.vista.EstadoEdicionImagen
import com.example.vista.FiguraImagen
import com.example.vista.ImagenSuperpuesta
import com.example.vista.ProporcionRecorte
import com.example.vista.PuntoNormalizado
import com.example.vista.RectNormalizado
import com.example.vista.TextoImagen
import com.example.vista.TipoFigura
import com.example.vista.TrazoLibre
import com.example.vista.TrazoPixelado
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class TipoEntradaBiblioteca {
    CREADA,
    BORRADOR_IMAGEN,
    DESCARGA
}

data class EntradaBiblioteca(
    val id: String,
    val tipo: TipoEntradaBiblioteca,
    val titulo: String,
    val rutaArchivo: String,
    val mimeType: String,
    val pesoBytes: Long,
    val fechaMs: Long,
    val estadoBorradorJson: String? = null
)

object BibliotecaLocal {
    private const val CARPETA = "biblioteca_migten"
    private const val INDICE = "indice.json"
    private const val MAX_ENTRADAS = 80

    private fun carpetaBiblioteca(contexto: Context): File {
        return File(contexto.filesDir, CARPETA).apply { mkdirs() }
    }

    private fun archivoIndice(contexto: Context): File {
        return File(carpetaBiblioteca(contexto), INDICE)
    }

    fun listar(contexto: Context, tipo: TipoEntradaBiblioteca? = null): List<EntradaBiblioteca> {
        val todas = leerIndice(contexto)
            .filter { File(it.rutaArchivo).exists() }
            .sortedByDescending { it.fechaMs }
        return if (tipo == null) todas else todas.filter { it.tipo == tipo }
    }

    fun registrarCopiaArchivo(
        contexto: Context,
        uriOrigen: Uri,
        tipo: TipoEntradaBiblioteca,
        titulo: String,
        mimeType: String,
        extension: String
    ): EntradaBiblioteca? {
        return runCatching {
            val id = UUID.randomUUID().toString().take(12)
            val extLimpia = extension.trimStart('.').ifBlank { "bin" }
            val destino = File(carpetaBiblioteca(contexto), "${tipo.name.lowercase()}_${id}.$extLimpia")
            contexto.contentResolver.openInputStream(uriOrigen)?.use { entrada ->
                FileOutputStream(destino).use { salida -> entrada.copyTo(salida) }
            } ?: return null

            val entry = EntradaBiblioteca(
                id = id,
                tipo = tipo,
                titulo = titulo.ifBlank { destino.name },
                rutaArchivo = destino.absolutePath,
                mimeType = mimeType,
                pesoBytes = destino.length(),
                fechaMs = System.currentTimeMillis()
            )
            agregarAlIndice(contexto, entry)
            entry
        }.getOrNull()
    }

    fun registrarDescargaBytes(
        contexto: Context,
        bytes: ByteArray,
        nombre: String,
        mimeType: String
    ): EntradaBiblioteca? {
        return runCatching {
            val id = UUID.randomUUID().toString().take(12)
            val limpio = nombre.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(50).ifBlank { "descarga_$id" }
            val destino = File(carpetaBiblioteca(contexto), "${id}_$limpio")
            destino.writeBytes(bytes)
            val entry = EntradaBiblioteca(
                id = id,
                tipo = TipoEntradaBiblioteca.DESCARGA,
                titulo = nombre.ifBlank { limpio },
                rutaArchivo = destino.absolutePath,
                mimeType = mimeType,
                pesoBytes = destino.length(),
                fechaMs = System.currentTimeMillis()
            )
            agregarAlIndice(contexto, entry)
            entry
        }.getOrNull()
    }

    fun guardarBorradorImagen(
        contexto: Context,
        uriOrigen: Uri,
        estado: EstadoEdicionImagen,
        titulo: String = "Borrador"
    ): EntradaBiblioteca? {
        return runCatching {
            val id = UUID.randomUUID().toString().take(12)
            val destino = File(carpetaBiblioteca(contexto), "borrador_$id.jpg")
            contexto.contentResolver.openInputStream(uriOrigen)?.use { entrada ->
                FileOutputStream(destino).use { salida -> entrada.copyTo(salida) }
            } ?: return null

            val entry = EntradaBiblioteca(
                id = id,
                tipo = TipoEntradaBiblioteca.BORRADOR_IMAGEN,
                titulo = titulo,
                rutaArchivo = destino.absolutePath,
                mimeType = "image/jpeg",
                pesoBytes = destino.length(),
                fechaMs = System.currentTimeMillis(),
                estadoBorradorJson = serializarEstadoImagen(estado)
            )
            agregarAlIndice(contexto, entry)
            entry
        }.getOrNull()
    }

    fun eliminar(contexto: Context, id: String) {
        val actuales = leerIndice(contexto)
        val objetivo = actuales.firstOrNull { it.id == id }
        if (objetivo != null) {
            runCatching { File(objetivo.rutaArchivo).delete() }
        }
        escribirIndice(contexto, actuales.filterNot { it.id == id })
    }

    fun obtenerUriSegura(contexto: Context, entrada: EntradaBiblioteca): Uri? {
        val archivo = File(entrada.rutaArchivo)
        if (!archivo.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(
                contexto,
                "${contexto.packageName}.proveedor_archivos",
                archivo
            )
        }.getOrNull()
    }

    private fun agregarAlIndice(contexto: Context, nueva: EntradaBiblioteca) {
        val lista = (listOf(nueva) + leerIndice(contexto)).take(MAX_ENTRADAS)
        escribirIndice(contexto, lista)
    }

    private fun leerIndice(contexto: Context): List<EntradaBiblioteca> {
        val archivo = archivoIndice(contexto)
        if (!archivo.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(archivo.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val tipo = runCatching {
                        TipoEntradaBiblioteca.valueOf(o.getString("tipo"))
                    }.getOrNull() ?: continue
                    add(
                        EntradaBiblioteca(
                            id = o.getString("id"),
                            tipo = tipo,
                            titulo = o.optString("titulo", "Archivo"),
                            rutaArchivo = o.getString("ruta"),
                            mimeType = o.optString("mime", "application/octet-stream"),
                            pesoBytes = o.optLong("peso", 0L),
                            fechaMs = o.optLong("fecha", 0L),
                            estadoBorradorJson = o.optString("borrador").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun escribirIndice(contexto: Context, lista: List<EntradaBiblioteca>) {
        runCatching {
            val arr = JSONArray()
            lista.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("tipo", e.tipo.name)
                        put("titulo", e.titulo)
                        put("ruta", e.rutaArchivo)
                        put("mime", e.mimeType)
                        put("peso", e.pesoBytes)
                        put("fecha", e.fechaMs)
                        if (!e.estadoBorradorJson.isNullOrBlank()) {
                            put("borrador", e.estadoBorradorJson)
                        }
                    }
                )
            }
            archivoIndice(contexto).writeText(arr.toString())
        }
    }

    fun serializarEstadoImagen(estado: EstadoEdicionImagen): String {
        val root = JSONObject().apply {
            put("rot", estado.rotacionGrados)
            put("vh", estado.voltearHorizontal)
            put("vv", estado.voltearVertical)
            put("prop", estado.proporcion.name)
            put("efecto", estado.efecto.name)
            put("recorte", JSONObject().apply {
                put("i", estado.recorte.izq.toDouble())
                put("a", estado.recorte.arriba.toDouble())
                put("d", estado.recorte.der.toDouble())
                put("b", estado.recorte.abajo.toDouble())
            })
            val textosArr = JSONArray()
            estado.textos.forEach { t ->
                textosArr.put(JSONObject().apply {
                    put("id", t.id)
                    put("tx", t.texto)
                    put("c", t.colorArgb)
                    put("e", t.escala.toDouble())
                    put("x", t.centroX.toDouble())
                    put("y", t.centroY.toDouble())
                })
            }
            put("textos", textosArr)

            val figurasArr = JSONArray()
            estado.figuras.forEach { f ->
                figurasArr.put(JSONObject().apply {
                    put("t", f.tipo.name)
                    put("x1", f.x1.toDouble())
                    put("y1", f.y1.toDouble())
                    put("x2", f.x2.toDouble())
                    put("y2", f.y2.toDouble())
                    put("c", f.colorArgb)
                    put("r", f.relleno)
                    put("g", f.grosorNorm.toDouble())
                })
            }
            put("figuras", figurasArr)

            val trazosArr = JSONArray()
            estado.trazosLibres.forEach { tr ->
                val pts = JSONArray()
                tr.puntos.forEach { p -> pts.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble())) }
                trazosArr.put(JSONObject().apply {
                    put("c", tr.colorArgb)
                    put("g", tr.grosorNorm.toDouble())
                    put("p", pts)
                })
            }
            put("trazos", trazosArr)

            val pixArr = JSONArray()
            estado.trazosPixelados.forEach { px ->
                val pts = JSONArray()
                px.puntos.forEach { p -> pts.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble())) }
                pixArr.put(JSONObject().apply {
                    put("g", px.grosorNorm.toDouble())
                    put("p", pts)
                })
            }
            put("pix", pixArr)

            estado.imagenSuperpuesta?.let { ov ->
                put("overlay", JSONObject().apply {
                    put("u", ov.uriTexto)
                    put("x", ov.centroX.toDouble())
                    put("y", ov.centroY.toDouble())
                    put("e", ov.escala.toDouble())
                })
            }
        }
        return root.toString()
    }

    fun deserializarEstadoImagen(json: String?): EstadoEdicionImagen {
        if (json.isNullOrBlank()) return EstadoEdicionImagen()
        return runCatching {
            val o = JSONObject(json)
            val recObj = o.optJSONObject("recorte")
            val recorte = if (recObj != null) {
                RectNormalizado(
                    izq = recObj.optDouble("i", 0.0).toFloat(),
                    arriba = recObj.optDouble("a", 0.0).toFloat(),
                    der = recObj.optDouble("d", 1.0).toFloat(),
                    abajo = recObj.optDouble("b", 1.0).toFloat()
                )
            } else RectNormalizado()

            val textos = buildList {
                val arr = o.optJSONArray("textos")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val t = arr.getJSONObject(i)
                        add(
                            TextoImagen(
                                id = t.optInt("id", i + 1),
                                texto = t.optString("tx", ""),
                                colorArgb = t.optInt("c", android.graphics.Color.WHITE),
                                escala = t.optDouble("e", 1.0).toFloat(),
                                centroX = t.optDouble("x", 0.5).toFloat(),
                                centroY = t.optDouble("y", 0.5).toFloat()
                            )
                        )
                    }
                }
            }

            val figuras = buildList {
                val arr = o.optJSONArray("figuras")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val f = arr.getJSONObject(i)
                        val tipo = runCatching { TipoFigura.valueOf(f.getString("t")) }
                            .getOrDefault(TipoFigura.RECTANGULO)
                        add(
                            FiguraImagen(
                                tipo = tipo,
                                x1 = f.optDouble("x1", 0.2).toFloat(),
                                y1 = f.optDouble("y1", 0.2).toFloat(),
                                x2 = f.optDouble("x2", 0.8).toFloat(),
                                y2 = f.optDouble("y2", 0.8).toFloat(),
                                colorArgb = f.optInt("c", android.graphics.Color.WHITE),
                                relleno = f.optBoolean("r", false),
                                grosorNorm = f.optDouble("g", 0.012).toFloat()
                            )
                        )
                    }
                }
            }

            val trazos = buildList {
                val arr = o.optJSONArray("trazos")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val tr = arr.getJSONObject(i)
                        val ptsArr = tr.optJSONArray("p") ?: continue
                        val pts = buildList {
                            for (j in 0 until ptsArr.length()) {
                                val pair = ptsArr.getJSONArray(j)
                                add(PuntoNormalizado(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                            }
                        }
                        add(TrazoLibre(pts, tr.optInt("c", android.graphics.Color.WHITE), tr.optDouble("g", 0.014).toFloat()))
                    }
                }
            }

            val pix = buildList {
                val arr = o.optJSONArray("pix")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val tr = arr.getJSONObject(i)
                        val ptsArr = tr.optJSONArray("p") ?: continue
                        val pts = buildList {
                            for (j in 0 until ptsArr.length()) {
                                val pair = ptsArr.getJSONArray(j)
                                add(PuntoNormalizado(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                            }
                        }
                        add(TrazoPixelado(pts, tr.optDouble("g", 0.06).toFloat()))
                    }
                }
            }

            val overlayObj = o.optJSONObject("overlay")
            val overlay = if (overlayObj != null) {
                ImagenSuperpuesta(
                    uriTexto = overlayObj.optString("u", ""),
                    centroX = overlayObj.optDouble("x", 0.5).toFloat(),
                    centroY = overlayObj.optDouble("y", 0.5).toFloat(),
                    escala = overlayObj.optDouble("e", 0.35).toFloat()
                ).takeIf { it.uriTexto.isNotBlank() }
            } else null

            EstadoEdicionImagen(
                rotacionGrados = o.optInt("rot", 0),
                voltearHorizontal = o.optBoolean("vh", false),
                voltearVertical = o.optBoolean("vv", false),
                proporcion = runCatching { ProporcionRecorte.valueOf(o.optString("prop", "LIBRE")) }
                    .getOrDefault(ProporcionRecorte.LIBRE),
                recorte = recorte,
                efecto = runCatching { EfectoImagen.valueOf(o.optString("efecto", "ORIGINAL")) }
                    .getOrDefault(EfectoImagen.ORIGINAL),
                textos = textos,
                figuras = figuras,
                trazosLibres = trazos,
                trazosPixelados = pix,
                imagenSuperpuesta = overlay
            )
        }.getOrDefault(EstadoEdicionImagen())
    }
}
