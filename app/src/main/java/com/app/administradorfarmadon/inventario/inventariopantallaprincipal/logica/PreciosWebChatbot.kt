package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import android.util.Log
import com.app.administradorfarmadon.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
/** Rango de precios de mercado en internet para una presentación. */
data class PrecioWeb(
    val min: Double,
    val max: Double,
    val fuentes: List<String>
)

internal object PreciosWebChatbot {
    private const val TAG = "PrecioWebChatbot"
    private const val MODELO = "gemini-3.5-flash-lite"

    /**
     * Precio de mercado en internet para UNA presentación, vía la búsqueda
     * de Google de Gemini (grounding). Solo es referencia para sugerir:
     * jamás se aplica un precio desde la web sin que la persona lo toque.
     * Si el proyecto no permite la herramienta (sin billing, cuota), devuelve
     * null y la sugerencia sigue solo con el costo real — nunca rompe el chat.
     */
    /**
     * Extrae el rango de precios de UNA presentación exacta desde los
     * extractos que devolvió el backend (Tavily), usando Gemini normal
     * (sin grounding: no consume la cuota bloqueada). Null si no calza.
     */
    private suspend fun extraerRangoConGemini(
        producto: PharmProduct,
        resultados: JSONArray
    ): Pair<Double, Double>? {
        return try {
            val presentacion = producto.presentation.ifBlank { producto.empaque }
            val extractos = buildString {
                for (i in 0 until resultados.length()) {
                    val r = resultados.optJSONObject(i) ?: continue
                    append("- ${r.optString("titulo")} | ${r.optString("url")}\n")
                    append(r.optString("extracto").take(700))
                    append("\n")
                }
            }
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODELO,
                generationConfig = generationConfig { temperature = 0.1f }
            )
            val prompt = """
                De estos resultados web, extrae el rango de precios de venta en Perú de ESTA presentación: "${producto.name} $presentacion".
                Prioriza la presentación exacta (tabletas o cápsulas de melatonina sola, misma concentración y cantidad similar). Si no hay exacta, usa la más cercana en concentración y cantidad (por ejemplo 60 a 120 tabletas).
                Ignora SIEMPRE: precios por unidad/tableta suelta, gomitas, líquidos/gotas/soluciones, cremas, packs, textos de cupones o promociones tipo "desde S/199", y cualquier otro producto (magnesio, triptófano, ashwagandha, 5-HTP, etc.).
                Responde SOLO con JSON válido, sin texto extra ni markdown:
                {"min": numero, "max": numero}
                Si ninguno corresponde ni de cerca, responde {"min": -1, "max": -1}.
                Resultados:
                $extractos
            """.trimIndent()
            val raw = withTimeoutOrNull(10000L) {
                model.generateContent(prompt).text?.trim()
            } ?: return null
            val limpio = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val inicioJson = limpio.indexOf('{')
            val finJson = limpio.lastIndexOf('}')
            if (inicioJson < 0 || finJson <= inicioJson) return null
            val obj = JSONObject(limpio.substring(inicioJson, finJson + 1))
            val min = obj.optDouble("min", -1.0)
            val max = obj.optDouble("max", -1.0)
            if (min <= 0 || max < min) null else min to max
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Extracción de precio web no disponible: ${e.message}")
            null
        }
    }

    /**
     * Precio web vía el micro-backend propio (Cloudflare + Tavily): la llave
     * vive solo en el Worker como secreto; la app solo conoce la URL pública
     * (BuildConfig desde local.properties). Sin URL configurada no consulta.
     */
    private suspend fun consultarBackendPrecios(producto: PharmProduct): PrecioWeb? =
        withContext(Dispatchers.IO) {
            val base = BuildConfig.PRECIO_BACKEND_URL.trim().trimEnd('/')
            if (base.isBlank()) return@withContext null
            val consulta = "${producto.name} ${producto.presentation.ifBlank { producto.empaque }.replace("·", " ")} precio farmacia Perú"
            try {
                val conn = (URL("$base/precio?q=${URLEncoder.encode(consulta, "UTF-8")}").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 10000
                    setRequestProperty("Accept", "application/json")
                }
                if (conn.responseCode !in 200..299) {
                    conn.disconnect()
                    return@withContext null
                }
                val body = conn.inputStream.bufferedReader().readText()
                conn.disconnect()
                val obj = JSONObject(body)
                val arrResultados = obj.optJSONArray("resultados")
                if (arrResultados != null && arrResultados.length() > 0) {
                    extraerRangoConGemini(producto, arrResultados)?.let { (minWeb, maxWeb) ->
                        val dominios = buildList {
                            for (i in 0 until arrResultados.length()) {
                                val u = arrResultados.optJSONObject(i)?.optString("url").orEmpty()
                                if (u.isNotBlank()) {
                                    runCatching { URL(u).host }.getOrNull()
                                        ?.takeIf { it.isNotBlank() }
                                        ?.let { add(it) }
                                }
                            }
                        }.distinct().take(3)
                        return@withContext PrecioWeb(minWeb, maxWeb, dominios)
                    }
                }
                val min = obj.optDouble("min", -1.0)
                val max = obj.optDouble("max", -1.0)
                if (min <= 0 || max < min) return@withContext null
                val dominios = buildList {
                    val arr = obj.optJSONArray("fuentes")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i)
                            val host = runCatching { URL(o?.optString("url").orEmpty()).host }.getOrNull().orEmpty()
                            add(host.ifBlank { o?.optString("titulo").orEmpty() })
                        }
                    }
                }.filter { it.isNotBlank() }.distinct().take(3)
                PrecioWeb(min, max, dominios)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Backend de precios no disponible: ${e.message}")
                null
            }
        }

    suspend fun buscarPrecioWeb(producto: PharmProduct): PrecioWeb? {
        consultarBackendPrecios(producto)?.let { return it }
        val presentacion = producto.presentation.ifBlank { producto.empaque }
        val consulta = "${producto.name} $presentacion precio Perú farmacia"
        return try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODELO,
                generationConfig = generationConfig {
                    temperature = 0.1f
                },
                tools = listOf(Tool.googleSearch())
            )
            val prompt = """
                Busca el precio de venta de este producto en farmacias y tiendas de Perú: "$consulta".
                Responde SOLO con JSON válido, sin texto extra ni markdown:
                {"min": numero, "max": numero, "fuentes": ["nombre de la tienda o web"]}
                Usa el precio de ESA presentación exacta (misma marca, concentración y cantidad). Si no encuentras un precio claro de esa presentación exacta, responde {"min": -1, "max": -1, "fuentes": []}.
            """.trimIndent()
            val raw = withTimeoutOrNull(12000L) {
                model.generateContent(prompt).text?.trim()
            } ?: return null
            val limpio = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val obj = JSONObject(limpio)
            val min = obj.optDouble("min", -1.0)
            val max = obj.optDouble("max", -1.0)
            if (min <= 0 || max < min) return null
            val fuentes = buildList {
                val arr = obj.optJSONArray("fuentes")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val f = arr.optString(i).trim()
                        if (f.isNotBlank()) add(f)
                    }
                }
            }.distinct().take(3)
            PrecioWeb(min, max, fuentes)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Precio web no disponible: ${e.message}")
            null
        }
    }
}
