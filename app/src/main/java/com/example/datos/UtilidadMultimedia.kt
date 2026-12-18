package com.example.datos

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.example.R
import java.io.File

object UtilidadMultimedia {

    fun obtenerMimeType(contexto: Context, uri: Uri): String? {
        val desdeResolver = runCatching { contexto.contentResolver.getType(uri) }.getOrNull()
        if (!desdeResolver.isNullOrBlank()) return desdeResolver.lowercase()

        val nombre = obtenerNombreArchivo(contexto, uri) ?: uri.lastPathSegment
        val extension = nombre?.substringAfterLast('.', "")?.lowercase().orEmpty()
        if (extension.isNotEmpty()) {
            return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)?.lowercase()
        }
        return null
    }

    fun obtenerNombreArchivo(contexto: Context, uri: Uri): String? {
        return runCatching {
            contexto.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val indice = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (indice >= 0) cursor.getString(indice) else null
                    } else null
                }
        }.getOrNull()
    }

    fun esGif(contexto: Context, uri: Uri): Boolean {
        val mime = obtenerMimeType(contexto, uri)
        if (mime == "image/gif") return true
        val nombre = obtenerNombreArchivo(contexto, uri) ?: uri.toString()
        return nombre.lowercase().endsWith(".gif")
    }

    fun esVideo(contexto: Context, uri: Uri): Boolean {
        val mime = obtenerMimeType(contexto, uri)
        if (mime != null && mime.startsWith("video/")) return true
        val ext = (obtenerNombreArchivo(contexto, uri) ?: uri.toString())
            .substringAfterLast('.', "")
            .lowercase()
        return ext in setOf("mp4", "webm", "mov", "mkv", "avi", "3gp", "m4v")
    }

    fun esImagenEditable(contexto: Context, uri: Uri): Boolean {
        if (esGif(contexto, uri) || esVideo(contexto, uri)) return false
        val mime = obtenerMimeType(contexto, uri)
        if (mime != null) {
            return mime.startsWith("image/")
        }
        val ext = (obtenerNombreArchivo(contexto, uri) ?: uri.toString())
            .substringAfterLast('.', "")
            .lowercase()
        return ext in setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")
    }

    fun iniciarDescargaHttp(
        contexto: Context,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?
    ): Boolean {
        return runCatching {
            val uri = Uri.parse(url)
            val nombre = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val gestorDescargas =
                contexto.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

            val peticion = DownloadManager.Request(uri).apply {
                if (!mimeType.isNullOrBlank()) {
                    setMimeType(mimeType)
                }
                val cookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                if (!cookies.isNullOrBlank()) {
                    addRequestHeader("Cookie", cookies)
                }
                addRequestHeader("User-Agent", userAgent.ifBlank { ConstantesMigten.USER_AGENT_ESTANDAR })
                setTitle(nombre)
                setDescription(contexto.getString(R.string.app_name))
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, nombre)
                } else {
                    setDestinationInExternalFilesDir(contexto, Environment.DIRECTORY_DOWNLOADS, nombre)
                }
            }
            gestorDescargas.enqueue(peticion)
            true
        }.getOrDefault(false)
    }

    fun guardarBase64EnDescargas(
        contexto: Context,
        base64Crudo: String,
        mimeType: String?,
        nombreSugerido: String?
    ): Boolean {
        return runCatching {
            val datosLimpios = base64Crudo.substringAfter("base64,", base64Crudo)
            val bytes = Base64.decode(datosLimpios, Base64.DEFAULT)
            val mimeFinal = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeFinal) ?: "bin"
            val nombre = nombreSugerido?.takeIf { it.isNotBlank() }
                ?: "migten_${System.currentTimeMillis()}.$extension"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val valores = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, nombre)
                    put(MediaStore.Downloads.MIME_TYPE, mimeFinal)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = contexto.contentResolver
                val uriDestino = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores)
                    ?: return false
                resolver.openOutputStream(uriDestino)?.use { salida ->
                    salida.write(bytes)
                } ?: return false
                valores.clear()
                valores.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uriDestino, valores, null, null)
                true
            } else {
                val carpeta = contexto.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: return false
                carpeta.mkdirs()
                File(carpeta, nombre).writeBytes(bytes)
                true
            }
        }.getOrDefault(false)
    }

    fun compartirTextoOUrl(
        contexto: Context,
        titulo: String?,
        texto: String?,
        url: String?
    ): Boolean {
        val cuerpo = buildString {
            if (!texto.isNullOrBlank()) append(texto.trim())
            if (!url.isNullOrBlank()) {
                if (isNotEmpty()) append("\n\n")
                append(url.trim())
            }
        }
        if (cuerpo.isBlank() && titulo.isNullOrBlank()) return false

        return runCatching {
            val intento = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                if (!titulo.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, titulo)
                putExtra(Intent.EXTRA_TEXT, cuerpo.ifBlank { titulo.orEmpty() })
            }
            val selector = Intent.createChooser(
                intento,
                contexto.getString(R.string.compartir_titulo)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            contexto.startActivity(selector)
            true
        }.getOrDefault(false)
    }

    fun compartirArchivoBase64(
        contexto: Context,
        titulo: String?,
        texto: String?,
        nombreArchivo: String?,
        mimeType: String?,
        base64Datos: String
    ): Boolean {
        return runCatching {
            val datosLimpios = base64Datos.substringAfter("base64,", base64Datos)
            val bytes = Base64.decode(datosLimpios, Base64.DEFAULT)
            val mimeFinal = mimeType?.takeIf { it.isNotBlank() } ?: "*/*"
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeFinal) ?: "bin"
            val nombreSeguro = nombreArchivo
                ?.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                ?.takeIf { it.isNotBlank() }
                ?: "compartido_${System.currentTimeMillis()}.$extension"

            val carpeta = File(contexto.cacheDir, "compartidos").apply { mkdirs() }
            val archivo = File(carpeta, nombreSeguro).apply { writeBytes(bytes) }
            val uri = FileProvider.getUriForFile(
                contexto,
                "${contexto.packageName}.proveedor_archivos",
                archivo
            )

            val intento = Intent(Intent.ACTION_SEND).apply {
                type = mimeFinal
                putExtra(Intent.EXTRA_STREAM, uri)
                if (!titulo.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, titulo)
                if (!texto.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, texto)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val selector = Intent.createChooser(
                intento,
                contexto.getString(R.string.compartir_titulo)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            contexto.startActivity(selector)
            true
        }.getOrDefault(false)
    }
}
