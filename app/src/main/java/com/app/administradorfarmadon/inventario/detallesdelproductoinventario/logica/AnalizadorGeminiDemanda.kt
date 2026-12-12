package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import android.util.Log
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

data class AnalisisGeminiDemanda(
    val veredicto: VeredictoDemanda,
    val titularHumano: String,
    val explicacionSimple: String,
    val preguntaAccion: String,
    val cantidadSugerida: Int
)

sealed interface ResultadoGeminiDemanda {
    data class Exito(val analisis: AnalisisGeminiDemanda) : ResultadoGeminiDemanda
    data class NoDisponible(val motivoHumano: String) : ResultadoGeminiDemanda
}

/**
 * Analizador inteligente de demanda y compras con Gemini Flash (sin datos inventados).
 *
 * Solo procesa las métricas reales medidas por [MotorDiagnosticoDemanda] y cachea
 * por huella exacta del producto para no gastar consultas repetidas.
 */
object AnalizadorGeminiDemanda {

    private const val TAG = "AnalizadorDemandaIA"
    private const val MODELO = "gemini-3.5-flash-lite"
    private const val TTL_MS = 12L * 60L * 60L * 1000L

    private data class EntradaCache(
        val huella: String,
        val timestampMs: Long,
        val analisis: AnalisisGeminiDemanda
    )

    private val cache = ConcurrentHashMap<String, EntradaCache>()
    private val pedidosArmados = ConcurrentHashMap<String, Pair<String, String>>()

    fun registrarPedidoArmado(productoId: String, diag: DiagnosticoDemandaReal, resumen: String) {
        pedidosArmados[productoId] = huellaPedido(productoId, diag) to resumen
    }

    fun obtenerPedidoArmado(productoId: String, diag: DiagnosticoDemandaReal): String? {
        val (huellaGuardada, resumen) = pedidosArmados[productoId] ?: return null
        return if (huellaGuardada == huellaPedido(productoId, diag)) resumen else null
    }

    private fun huellaPedido(productoId: String, diag: DiagnosticoDemandaReal): String = listOf(
        productoId,
        diag.veredicto.name,
        diag.cantidadSugerida
    ).joinToString("|")

    fun huella(producto: MoldeProductos, diag: DiagnosticoDemandaReal): String = listOf(
        producto.indice,
        producto.stockVendible,
        producto.stockMinimoBase,
        diag.veredicto.name,
        diag.cantidadSugerida,
        diag.velocidadDiariaReal,
        diag.margenRealPorcentaje ?: -1.0,
        diag.diasEntregaReales ?: -1,
        diag.unidadesRiesgoVencimiento,
        diag.tieneCostoReal
    ).joinToString("|")

    fun obtenerDeCache(producto: MoldeProductos, diag: DiagnosticoDemandaReal): AnalisisGeminiDemanda? {
        val entrada = cache[producto.indice] ?: return null
        val vigente = (System.currentTimeMillis() - entrada.timestampMs) < TTL_MS
        return if (vigente && entrada.huella == huella(producto, diag)) entrada.analisis else null
    }

    suspend fun analizar(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        diag: DiagnosticoDemandaReal,
        forzar: Boolean = false
    ): ResultadoGeminiDemanda = withContext(Dispatchers.IO) {
        if (!forzar) {
            obtenerDeCache(producto, diag)?.let { return@withContext ResultadoGeminiDemanda.Exito(it) }
        }
        try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODELO,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    temperature = 0.2f
                }
            )
            val prompt = construirPrompt(producto, resumen, diag)
            val raw = withTimeoutOrNull(4500L) {
                model.generateContent(prompt).text?.trim()
            }.orEmpty()
            if (raw.isBlank()) {
                return@withContext ResultadoGeminiDemanda.NoDisponible("Modo local activo.")
            }
            val parsed = parsearYValidar(raw, producto, diag)
            cache[producto.indice] = EntradaCache(
                huella = huella(producto, diag),
                timestampMs = System.currentTimeMillis(),
                analisis = parsed
            )
            ResultadoGeminiDemanda.Exito(parsed)
        } catch (e: Exception) {
            Log.w(TAG, "Gemini Demanda no disponible: ${e.message}")
            ResultadoGeminiDemanda.NoDisponible("Modo local activo.")
        }
    }

    private fun construirPrompt(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        diag: DiagnosticoDemandaReal
    ): String {
        val lenguaje = LenguajeProducto(producto)
        val unidadSing = producto.inventarioPerfilUnidadSingular
            .ifBlank { producto.empaque }
            .ifBlank { producto.unidadBase }
            .ifBlank { "unidad" }
            .trim()
            .lowercase()
        val unidadPlur = FormatoCantidadInventario.pluralizarUnidad(unidadSing).lowercase()

        val coberturaTxt = diag.diasCoberturaActual?.let { "$it días" } ?: "sin ventas para estimar"
        val entregaTxt = diag.diasEntregaReales?.let { "$it días medidos" }
            ?: diag.diasFrecuenciaCompras?.let { "compras cada ~$it días" }
            ?: "sin historial medido"
        val margenTxt = diag.margenRealPorcentaje?.let { "${it.roundToInt()}%" } ?: "sin costo real medido"

        return """
            Eres el asistente de compras e inventario de la botica.
            Tu tarea es decirle al dueño si conviene pedir este producto o no,
            evaluando rentabilidad, velocidad de venta, dinero atrapado y riesgo de vencimiento.

            REGLAS OBLIGATORIAS:
            1. Usa ÚNICAMENTE los datos reales de abajo. NUNCA inventes días, costos ni cantidades.
            2. Habla en español simple y cotidiano (como explicarlo en 5 segundos). Prohibido decir "Farmadon", "cobertura", "demanda", "rotación", "stock vendible", "margen bruto", "Gemini" o tecnicismos.
            3. Habla SIEMPRE en "$unidadSing" / "$unidadPlur" (nunca digas "unidades" si el empaque es "$unidadSing").
            4. Respeta SIEMPRE el veredicto matemático base (${diag.veredicto.name}). Aunque falte costo o proveedor, si está agotado o en mínimo se puede pedir eligiendo proveedor ahí mismo; NUNCA digas que no se puede pedir por falta de costo o proveedor.

            Responde ÚNICAMENTE con un JSON válido con estas 5 claves exactas:
            {
              "veredicto": "${diag.veredicto.name}",
              "titularHumano": string (máximo 14 palabras, directo y claro),
              "explicacionSimple": string (máximo 26 palabras incluyendo el origen real si falta proveedor o costo),
              "preguntaAccion": string (máximo 20 palabras: pregunta directa al dueño si quiere que el sistema ejecute el pedido ahora),
              "cantidadSugerida": number (entero >= 0 en $unidadPlur; 0 si no conviene pedir)
            }

            Datos reales medidos:
            - Producto: ${producto.nombre} (Empaque: $unidadSing)
            - Origen real detectado: ${diag.origenResumen}
            - Disponible hoy: ${lenguaje.formatear(producto.stockVendible)} | Mínimo configurado: ${lenguaje.formatear(producto.stockMinimoBase)}
            - Vendido últimos 30 días: ${lenguaje.formatear(resumen.totalConsumoFisico30Dias)} (tendencia: ${resumen.tendenciaGeneral})
            - Días que alcanza lo actual: $coberturaTxt
            - Entrega / compras reales: $entregaTxt
            - Margen real medido: $margenTxt | Costo real registrado: ${if (diag.tieneCostoReal) "sí" else "no"} | Capital quieto: ${diag.capitalInmovilizado.roundToInt()}
            - En riesgo de vencer antes de venderse: ${lenguaje.formatear(diag.unidadesRiesgoVencimiento)}
            - Proveedor habitual: ${diag.proveedorNombre.ifBlank { "sin asignar" }}
            - Proveedor detectado en historial: ${diag.proveedorDetectadoNombre.ifBlank { "ninguno" }}
            - Sugerencia matemática base: ${diag.veredicto.name}, ${diag.cantidadSugerida} $unidadPlur
        """.trimIndent()
    }

    private fun parsearYValidar(
        raw: String,
        producto: MoldeProductos,
        diag: DiagnosticoDemandaReal
    ): AnalisisGeminiDemanda {
        val limpio = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val obj = JSONObject(limpio)

        val unidadSing = producto.inventarioPerfilUnidadSingular
            .ifBlank { producto.empaque }
            .ifBlank { producto.unidadBase }
            .ifBlank { "unidad" }
            .trim()
            .lowercase()
        val unidadPlur = FormatoCantidadInventario.pluralizarUnidad(unidadSing).lowercase()
        fun normalizar(s: String): String {
            var r = s.trim()
            if (!unidadPlur.startsWith("unidad")) {
                r = r.replace(Regex("\\bunidades\\b", RegexOption.IGNORE_CASE), unidadPlur)
                r = r.replace(Regex("\\bunidad\\b", RegexOption.IGNORE_CASE), unidadSing)
            }
            return r
        }

        val veredictoGemini = runCatching {
            VeredictoDemanda.valueOf(obj.optString("veredicto", diag.veredicto.name).trim().uppercase())
        }.getOrDefault(diag.veredicto)

        // Gemini decide el diagnóstico real, con dos únicos candados físicos de seguridad:
        // 1) Si hay stock por vencer, prioriza advertir el vencimiento.
        // 2) Si está agotado (stock <= 0) y se vende, no puede decir "Stock suficiente".
        val veredictoFinal = when {
            diag.unidadesRiesgoVencimiento > 0.001 -> VeredictoDemanda.LENTO_O_RIESGO_VENCIMIENTO
            producto.activo && producto.stockVendible <= 0.001 &&
                diag.veredicto == VeredictoDemanda.CONVIENE_PEDIR &&
                veredictoGemini == VeredictoDemanda.NO_HACE_FALTA_PEDIR -> VeredictoDemanda.CONVIENE_PEDIR
            else -> veredictoGemini
        }
        val geminiContradice = veredictoFinal != veredictoGemini

        val topePedido = maxOf(1, diag.cantidadSugerida * 3, 20)
        val cantRaw = obj.optInt("cantidadSugerida", diag.cantidadSugerida)
        val cantFinal = if (veredictoFinal == VeredictoDemanda.CONVIENE_PEDIR) {
            cantRaw.coerceIn(1, topePedido)
        } else 0

        val titular = if (geminiContradice) diag.titularLocal else {
            normalizar(obj.optString("titularHumano", diag.titularLocal)).ifBlank { diag.titularLocal }
        }
        val explicacion = if (geminiContradice) diag.detalleLocal else {
            normalizar(obj.optString("explicacionSimple", diag.detalleLocal)).ifBlank { diag.detalleLocal }
        }
        val pregunta = if (geminiContradice) diag.preguntaAccionLocal else {
            normalizar(obj.optString("preguntaAccion", diag.preguntaAccionLocal))
                .ifBlank { diag.preguntaAccionLocal }
        }

        return AnalisisGeminiDemanda(
            veredicto = veredictoFinal,
            titularHumano = titular,
            explicacionSimple = explicacion,
            preguntaAccion = pregunta,
            cantidadSugerida = cantFinal
        )
    }
}
