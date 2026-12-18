package com.example.vista

import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.example.R
import com.example.datos.ConstantesMigten
import com.example.datos.UtilidadMultimedia
import org.json.JSONObject

class PuenteWebMigten(
    private val contexto: Context,
    private val webView: WebView,
    private val alMostrarMensaje: (String) -> Unit
) {
    @JavascriptInterface
    fun compartirTexto(
        idCallback: String,
        titulo: String?,
        texto: String?,
        url: String?
    ) {
        webView.post {
            if (!ConstantesMigten.esUrlMigten(webView.url)) {
                resolverEnJs(idCallback, exito = false)
                return@post
            }
            val exito = UtilidadMultimedia.compartirTextoOUrl(
                contexto = contexto,
                titulo = titulo,
                texto = texto,
                url = url
            )
            if (!exito) {
                alMostrarMensaje(contexto.getString(R.string.compartir_error))
            }
            resolverEnJs(idCallback, exito)
        }
    }

    @JavascriptInterface
    fun compartirArchivo(
        idCallback: String,
        titulo: String?,
        texto: String?,
        nombreArchivo: String?,
        mimeType: String?,
        base64Datos: String
    ) {
        webView.post {
            if (!ConstantesMigten.esUrlMigten(webView.url)) {
                resolverEnJs(idCallback, exito = false)
                return@post
            }
            val exito = UtilidadMultimedia.compartirArchivoBase64(
                contexto = contexto,
                titulo = titulo,
                texto = texto,
                nombreArchivo = nombreArchivo,
                mimeType = mimeType,
                base64Datos = base64Datos
            )
            if (!exito) {
                alMostrarMensaje(contexto.getString(R.string.compartir_error))
            }
            resolverEnJs(idCallback, exito)
        }
    }

    @JavascriptInterface
    fun guardarDescargaBase64(
        base64Datos: String,
        mimeType: String?,
        nombreArchivo: String?
    ) {
        webView.post {
            if (!ConstantesMigten.esUrlMigten(webView.url)) return@post
            val guardado = UtilidadMultimedia.guardarBase64EnDescargas(
                contexto = contexto,
                base64Crudo = base64Datos,
                mimeType = mimeType,
                nombreSugerido = nombreArchivo
            )
            val mensaje = if (guardado) {
                contexto.getString(R.string.descarga_completada)
            } else {
                contexto.getString(R.string.descarga_error)
            }
            alMostrarMensaje(mensaje)
        }
    }

    private fun resolverEnJs(idCallback: String, exito: Boolean) {
        val idSeguro = JSONObject.quote(idCallback)
        val script = "if (window.__migtenResolverCompartir) { window.__migtenResolverCompartir($idSeguro, $exito); }"
        webView.evaluateJavascript(script, null)
    }

    companion object {
        const val NOMBRE_INTERFAZ = "MigtenNativo"

        val SCRIPT_INYECTOR: String = """
            (function() {
                if (window.__migtenPuenteInstalado) return;
                window.__migtenPuenteInstalado = true;

                var callbacksPendientes = {};
                var secuencia = 0;

                window.__migtenResolverCompartir = function(id, exito) {
                    var cb = callbacksPendientes[id];
                    if (!cb) return;
                    delete callbacksPendientes[id];
                    if (exito) {
                        cb.resolve();
                    } else {
                        cb.reject(new DOMException('No se pudo compartir', 'AbortError'));
                    }
                };

                window.__migtenDescargarBlob = function(blobUrl, nombreArchivo, mimeType) {
                    fetch(blobUrl)
                        .then(function(resp) { return resp.blob(); })
                        .then(function(blob) {
                            var reader = new FileReader();
                            reader.onloadend = function() {
                                if (window.MigtenNativo && reader.result) {
                                    window.MigtenNativo.guardarDescargaBase64(
                                        String(reader.result),
                                        mimeType || blob.type || 'application/octet-stream',
                                        nombreArchivo || ''
                                    );
                                }
                            };
                            reader.readAsDataURL(blob);
                        })
                        .catch(function() {});
                };

                if (typeof navigator !== 'undefined') {
                    navigator.canShare = function(data) {
                        if (!data || typeof data !== 'object') return false;
                        var tieneTexto = Boolean(data.title || data.text || data.url);
                        var tieneArchivos = Array.isArray(data.files) && data.files.length > 0;
                        return tieneTexto || tieneArchivos;
                    };

                    navigator.share = function(data) {
                        return new Promise(function(resolve, reject) {
                            if (!data || typeof data !== 'object' || !window.MigtenNativo) {
                                reject(new TypeError('Datos de compartir no validos'));
                                return;
                            }
                            var id = 'cb_' + (++secuencia);
                            callbacksPendientes[id] = { resolve: resolve, reject: reject };

                            var titulo = data.title ? String(data.title) : '';
                            var texto = data.text ? String(data.text) : '';
                            var url = data.url ? String(data.url) : '';

                            if (Array.isArray(data.files) && data.files.length > 0) {
                                var archivo = data.files[0];
                                var reader = new FileReader();
                                reader.onloadend = function() {
                                    if (reader.result) {
                                        window.MigtenNativo.compartirArchivo(
                                            id,
                                            titulo,
                                            texto,
                                            archivo.name || '',
                                            archivo.type || '',
                                            String(reader.result)
                                        );
                                    } else {
                                        window.__migtenResolverCompartir(id, false);
                                    }
                                };
                                reader.onerror = function() {
                                    window.__migtenResolverCompartir(id, false);
                                };
                                reader.readAsDataURL(archivo);
                            } else {
                                window.MigtenNativo.compartirTexto(id, titulo, texto, url);
                            }
                        });
                    };
                }
            })();
        """.trimIndent()
    }
}
