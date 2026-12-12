package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import android.util.Log
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class AnalisisGeminiLote(
    val titularHumano: String,
    val explicacionSimple: String,
    val preguntaAccion: String
)

/**
 * Analizador condicional de Lotes con Gemini Flash: solo se ejecuta cuando
 * [MotorDiagnosticoLotes] detecta un problema real que requiere acción.
 */
object AnalizadorGeminiLotes {

    private const val TAG = "AnalizadorLotesIA"
    private const val MODELO = "gemini-3.5-flash-lite"
    private const val TTL_MS = 12L * 60L * 60L * 1000L

    private data class EntradaCache(
        val huella: String,
        val timestampMs: Long,
        val analisis: AnalisisGeminiLote
    )

    private val cache = ConcurrentHashMap<String, EntradaCache>()

    fun huella(producto: MoldeProductos, diag: DiagnosticoLoteReal): String = listOf(
        producto.indice,
        diag.tipo.name,
        diag.accionRecomendada.name,
        diag.loteObjetivo.numero,
        diag.diasRestantes ?: -999,
        diag.unidadesAfectadas,
        diag.sobrantePronosticado,
        diag.ventas30Dias
    ).joinToString("|")

    fun obtenerDeCache(producto: MoldeProductos, diag: DiagnosticoLoteReal): AnalisisGeminiLote? {
        val entrada = cache[producto.indice] ?: return null
        val vigente = (System.currentTimeMillis() - entrada.timestampMs) < TTL_MS
        return if (vigente && entrada.huella == huella(producto, diag)) entrada.analisis else null
    }

    suspend fun analizar(
        producto: MoldeProductos,
        diag: DiagnosticoLoteReal
    ): AnalisisGeminiLote? = withContext(Dispatchers.IO) {
        obtenerDeCache(producto, diag)?.let { return@withContext it }
        try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODELO,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    temperature = 0.2f
                }
            )
            val prompt = """
                Eres el asistente de inventario de la botica.
                Ya tomamos UNA única acción recomendada (${diag.accionRecomendada.name}) para resolver este lote.
                NO propongas dos opciones opuestas (nunca digas "libera o da de baja"); explica SOLO esa única decisión con criterio real.

                REGLAS ESTRICTAS:
                1. Usa SOLO los datos reales de abajo. No inventes fechas, cantidades ni proveedores.
                2. Español simple y directo. PROHIBIDO decir "Farmadon", "Gemini", "revisar lote" o dar dos opciones.
                3. Responde SOLO JSON válido con estas 3 claves exactas:
                {
                  "titularHumano": string (máximo 12 palabras: recomienda la única acción clara),
                  "explicacionSimple": string (máximo 20 palabras: por qué conviene según el motivo, días y proveedor del lote),
                  "preguntaAccion": string (máximo 14 palabras: pregunta directa de confirmación)
                }

                Datos reales del lote:
                - Producto: ${producto.nombre}
                - Acción recomendada: ${diag.accionRecomendada.name}
                - Lote: ${diag.loteObjetivo.numero.ifBlank { "sin número" }}
                - Motivo de retención: ${diag.motivoRetencion.ifBlank { "no especificado" }}
                - Proveedor de este lote: ${if (diag.tieneProveedor) diag.loteObjetivo.proveedorNombre else "sin proveedor"}
                - Días para vencer: ${diag.diasRestantes?.toString() ?: "sin fecha"}
                - Ventas reales últimos 30 días: ${diag.ventas30Dias} | Sobrante pronosticado al ritmo actual: ${diag.sobrantePronosticado}
                - Guía base: ${diag.titularLocal} ${diag.detalleLocal}
            """.trimIndent()

            val raw = withTimeoutOrNull(4500L) {
                model.generateContent(prompt).text?.trim()
            }.orEmpty()
            if (raw.isBlank()) return@withContext null
            val limpio = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val obj = JSONObject(limpio)
            val parsed = AnalisisGeminiLote(
                titularHumano = obj.optString("titularHumano", diag.titularLocal).trim().ifBlank { diag.titularLocal },
                explicacionSimple = obj.optString("explicacionSimple", diag.detalleLocal).trim().ifBlank { diag.detalleLocal },
                preguntaAccion = obj.optString("preguntaAccion", diag.preguntaAccionLocal).trim().ifBlank { diag.preguntaAccionLocal }
            )
            cache[producto.indice] = EntradaCache(
                huella = huella(producto, diag),
                timestampMs = System.currentTimeMillis(),
                analisis = parsed
            )
            parsed
        } catch (e: Exception) {
            Log.w(TAG, "Gemini Lotes no disponible: ${e.message}")
            null
        }
    }
}
