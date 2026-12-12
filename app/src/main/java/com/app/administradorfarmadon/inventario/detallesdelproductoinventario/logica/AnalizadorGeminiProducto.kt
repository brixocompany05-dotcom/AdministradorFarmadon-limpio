package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import android.util.Log
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.ceil

enum class AccionRecomendadaIA {
    MANTENER,
    AJUSTAR_MINIMO,
    ADELANTAR_ALERTA,
    ASIGNAR_UBICACION,
    REVISAR_MOSTRADOR,
    REVISAR_FUGAS_CONTEO
}

data class AnalisisGeminiProducto(
    val stockMinimoSugerido: Double,
    val diasAlertaSugeridos: Int,
    val accionPrioritaria: AccionRecomendadaIA,
    val diagnosticoHumano: String,
    val razonamientoDatos: String,
    val sugerenciaUbicacion: String = "",
    val sugerenciaMostrador: String = ""
)

sealed interface ResultadoAnalisisGemini {
    data class Exito(val analisis: AnalisisGeminiProducto) : ResultadoAnalisisGemini
    data class NoDisponible(val motivoHumano: String) : ResultadoAnalisisGemini
}

/**
 * Copiloto inteligente con Gemini 2.5 Flash vía Firebase AI Logic (sin Cloud Functions).
 *
 * Recibe los datos ya medidos por [MotorAdaptativoProducto] y los motivos reales
 * de movimientos/ajustes para emitir una recomendación estructurada en JSON.
 * Aplica límites duros (guardrails) en Kotlin para que jamás proponga valores
 * fuera de rango ni toque directamente Firestore.
 */
object AnalizadorGeminiProducto {

    private const val TAG = "AnalizadorGemini"
    private const val MODELO_FLASH = "gemini-3.5-flash-lite"
    private val OPCIONES_DIAS = listOf(30, 60, 90, 120)
    private const val TTL_CACHE_MS = 12L * 60L * 60L * 1000L

    private data class EntradaCacheIA(
        val huella: String,
        val timestampMs: Long,
        val analisis: AnalisisGeminiProducto
    )

    private val cachePorProducto = java.util.concurrent.ConcurrentHashMap<String, EntradaCacheIA>()

    fun huellaEstado(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        stockMinimoOverride: Double = producto.stockMinimoBase,
        diasAlertaOverride: Int = producto.diasAlertaVencimiento
    ): String = listOf(
        producto.indice,
        stockMinimoOverride,
        diasAlertaOverride,
        producto.loteInfo.ubicacion.trim(),
        producto.loteInfo.ubicacionSecundaria.trim(),
        producto.activo,
        producto.stockVendible,
        resumen.ventasNetas30Dias,
        resumen.totalUnidadesRiesgoVencimiento
    ).joinToString("|")

    fun obtenerDeCache(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto
    ): AnalisisGeminiProducto? {
        val entrada = cachePorProducto[producto.indice] ?: return null
        val huellaActual = huellaEstado(producto, resumen)
        val vigente = (System.currentTimeMillis() - entrada.timestampMs) < TTL_CACHE_MS
        return if (vigente && entrada.huella == huellaActual) entrada.analisis else null
    }

    /**
     * Actualiza la caché tras aplicar una recomendación para no gastar otra llamada
     * a Gemini solo para confirmar que el cambio ya quedó guardado.
     */
    fun registrarAplicacionEnCache(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        analisisAplicado: AnalisisGeminiProducto
    ): AnalisisGeminiProducto {
        val analisisConfirmado = analisisAplicado.copy(
            accionPrioritaria = AccionRecomendadaIA.MANTENER,
            diagnosticoHumano = if (analisisAplicado.sugerenciaUbicacion.isNotBlank()) {
                "Alertas guardadas · falta asignar anaquel principal."
            } else {
                "Todo en orden: alertas y mínimo calibrados."
            },
            razonamientoDatos = if (analisisAplicado.sugerenciaUbicacion.isNotBlank()) {
                "Elige en qué anaquel se guarda para encontrarlo rápido en mostrador."
            } else {
                "El mínimo y los días de aviso quedaron ajustados a tus ventas reales."
            }
        )
        cachePorProducto[producto.indice] = EntradaCacheIA(
            huella = huellaEstado(
                producto = producto,
                resumen = resumen,
                stockMinimoOverride = analisisAplicado.stockMinimoSugerido,
                diasAlertaOverride = analisisAplicado.diasAlertaSugeridos
            ),
            timestampMs = System.currentTimeMillis(),
            analisis = analisisConfirmado
        )
        return analisisConfirmado
    }

    fun invalidarCache(productId: String) {
        if (productId.isNotBlank()) cachePorProducto.remove(productId)
    }

    suspend fun analizar(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        ritmo: RitmoReposicion?,
        perfil: PerfilAdaptativoProducto,
        movimientosRecientes: List<MovimientoInventario>,
        forzarReevaluacion: Boolean = false
    ): ResultadoAnalisisGemini = withContext(Dispatchers.IO) {
        if (!forzarReevaluacion) {
            obtenerDeCache(producto, resumen)?.let { enCache ->
                return@withContext ResultadoAnalisisGemini.Exito(enCache)
            }
        }
        try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODELO_FLASH,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    temperature = 0.2f
                }
            )

            val prompt = construirPrompt(producto, resumen, ritmo, perfil, movimientosRecientes)
            val response = model.generateContent(prompt)
            val rawText = response.text?.trim().orEmpty()
            if (rawText.isBlank()) {
                return@withContext ResultadoAnalisisGemini.NoDisponible(
                    "Gemini no devolvió respuesta; se mantiene el cálculo adaptativo local."
                )
            }

            val parsed = parsearYValidar(rawText, producto, resumen, perfil)
            cachePorProducto[producto.indice] = EntradaCacheIA(
                huella = huellaEstado(producto, resumen),
                timestampMs = System.currentTimeMillis(),
                analisis = parsed
            )
            ResultadoAnalisisGemini.Exito(parsed)
        } catch (e: Exception) {
            Log.w(TAG, "Análisis Gemini no disponible: ${e.message}")
            val msg = e.localizedMessage.orEmpty()
            val motivo = if (msg.contains("App Check", ignoreCase = true) || msg.contains("AppCheck", ignoreCase = true)) {
                "En Firebase Console → App Check → APIs → Firebase AI Logic está pidiendo verificación obligatoria para este dispositivo."
            } else {
                "Modo local activo · Gemini Flash espera conexión o activación en Firebase."
            }
            ResultadoAnalisisGemini.NoDisponible(motivo)
        }
    }

    private fun construirPrompt(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        ritmo: RitmoReposicion?,
        perfil: PerfilAdaptativoProducto,
        movimientos: List<MovimientoInventario>
    ): String {
        val ajustesRecientes = movimientos
            .filter {
                val t = it.tipo.uppercase()
                t.contains("AJUSTE") || t.contains("MERMA") || t.contains("SALIDA") || t.contains("CUARENTENA")
            }
            .take(8)
            .joinToString("; ") { "${it.tipo} (${it.cantidad}): ${it.motivo.ifBlank { "sin motivo" }}" }
            .ifBlank { "ninguno" }

        val lotesResumen = producto.lotes.values
            .filter { it.cantidad > 0.0 || it.cantidadBloqueada > 0.0 }
            .take(5)
            .joinToString("; ") { "Lote ${it.numero}: disp=${it.cantidad}, bloq=${it.cantidadBloqueada}, vence=${it.vencimiento}" }
            .ifBlank { "sin lotes activos" }

        val ubicacionPrincipal = producto.loteInfo.ubicacion.trim().ifBlank { "sin asignar" }
        val ubicacionReserva = producto.loteInfo.ubicacionSecundaria.trim().ifBlank { "sin asignar" }
        val codigoBarras = producto.productoBase.codigo.trim().ifBlank { "sin código" }
        val lenguaje = LenguajeProducto(producto)
        val unidadSing = producto.inventarioPerfilUnidadSingular
            .ifBlank { producto.empaque }
            .ifBlank { producto.unidadBase }
            .ifBlank { "unidad" }
            .trim()
            .lowercase()
        val unidadPlur = FormatoCantidadInventario.pluralizarUnidad(unidadSing).lowercase()

        val comprasReales = movimientos
            .filter {
                val t = it.tipo.uppercase()
                (t.contains("COMPRA") || t == "ENTRADA" || t == "INGRESO_COMPRA") && it.fechaMs > 0L
            }
            .sortedBy { it.fechaMs }

        val infoProveedorYEntrega = when {
            ritmo?.tiempoReposicionDias != null ->
                "${ritmo.tiempoReposicionDias} días reales (medido en ${ritmo.muestrasReposicion} pedidos)"
            comprasReales.size >= 2 -> {
                val intervalos = comprasReales.zipWithNext { a, b ->
                    ((b.fechaMs - a.fechaMs) / 86_400_000.0).coerceAtLeast(1.0)
                }
                val prom = intervalos.average().toInt().coerceAtLeast(1)
                "Compras directas cada ~$prom días (${comprasReales.size} ingresos; sin orden previa para medir demora)"
            }
            comprasReales.size == 1 ->
                "1 compra directa registrada (sin orden de pedido previa para medir demora)"
            producto.proveedorBaseNombre.isNotBlank() ->
                "Proveedor asignado (${producto.proveedorBaseNombre}), aún sin pedidos medidos"
            else ->
                "Sin historial de proveedor ni compras medidas todavía"
        }

        val vecesEnCero = movimientos.count {
            it.stockResultante <= 0.001 && it.stockAnterior > 0.001
        }
        val ventasMesAprox = kotlin.math.round(resumen.totalConsumoFisico30Dias).toInt()
        val ritmoMensualTexto = if (ventasMesAprox > 0) {
            "~$ventasMesAprox $unidadPlur al mes (tendencia: ${resumen.tendenciaGeneral})"
        } else {
            "0 $unidadPlur vendidas en los últimos 30 días"
        }

        return """
            Eres el Doctor de Configuración de Farmadon. Tu ÚNICA responsabilidad es calibrar las
            configuraciones de este producto (stock mínimo, días de aviso de vencimiento, ubicación
            en botica y disponibilidad en mostrador).
            REGLAS OBLIGATORIAS DE LENGUAJE (MUY IMPORTANTE):
            1. Habla como se lo explicarías a una persona en 5 segundos, con palabras simples de todos los días.
            2. PROHIBIDO usar palabras técnicas o de estadística como: "consumo mensual", "días de entrega", "cobertura", "quiebre", "rotación", "stock vendible", "demanda" o "parámetros".
            3. Di cosas concretas y fáciles, ejemplo: "Vendes unas 2 cajas al mes; si pones mínimo 2 cajas, la app te avisa a tiempo antes de quedarte en cero."
            4. Habla SIEMPRE en el empaque exacto del producto: "$unidadSing" / "$unidadPlur". NUNCA digas "unidades" ni "uds" si el empaque es "$unidadSing".
            5. Cuando menciones los días de alerta, escribe siempre "días" completos (ej: "120 días").
            6. PROHIBIDO hablar de hacer pedidos, comprar a proveedores o reabastecer.

            Responde ÚNICAMENTE con un JSON válido con estas 7 claves exactas:
            {
              "stockMinimoSugerido": number (en $unidadPlur),
              "diasAlertaSugeridos": number (solo 30, 60, 90 o 120),
              "accionPrioritaria": string (solo uno de: MANTENER, AJUSTAR_MINIMO, ADELANTAR_ALERTA, ASIGNAR_UBICACION, REVISAR_MOSTRADOR, REVISAR_FUGAS_CONTEO),
              "diagnosticoHumano": string (máximo 16 palabras, directo y facilísimo de entender),
              "razonamientoDatos": string (máximo 26 palabras, explica en español simple por qué ayuda al negocio sin jerga técnica),
              "sugerenciaUbicacion": string (máximo 14 palabras solo si falta anaquel principal; si está bien, ""),
              "sugerenciaMostrador": string (máximo 14 palabras solo si conviene revisar si sigue en mostrador; si está bien, "")
            }

            Datos reales del producto (no inventes datos fuera de esta lista):
            - Producto: ${producto.nombre} (Empaque: $unidadSing)
            - Disponible en mostrador: ${producto.activo}
            - Código de barras: $codigoBarras
            - Ubicación anaquel principal: $ubicacionPrincipal | Reserva/almacén: $ubicacionReserva
            - Stock actual disponible: ${lenguaje.formatear(producto.stockVendible)} | Stock físico total: ${lenguaje.formatear(producto.stockDisponibleFisico)}
            - Stock mínimo configurado ahora: ${lenguaje.formatear(producto.stockMinimoBase)} | Días de alerta actuales: ${producto.diasAlertaVencimiento} días
            - Ventas reales últimos 30 días: $ritmoMensualTexto ($vecesEnCero veces llegó a cero recientemente)
            - Proveedor y compras reales: $infoProveedorYEntrega
            - En riesgo de vencer antes de venderse: ${lenguaje.formatear(resumen.totalUnidadesRiesgoVencimiento)}
            - Salud calculada localmente: ${perfil.indiceSalud}/100
            - Lotes activos: $lotesResumen
            - Ajustes/mermas/cuarentenas recientes: $ajustesRecientes
        """.trimIndent()
    }

    internal fun parsearYValidar(
        jsonTexto: String,
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        perfil: PerfilAdaptativoProducto
    ): AnalisisGeminiProducto {
        val jsonLimpio = jsonTexto
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val obj = JSONObject(jsonLimpio)

        val actualMinimo = producto.stockMinimoBase.coerceAtLeast(1.0)
        val velocidad = perfil.velocidadAdaptativaDiaria.coerceAtLeast(resumen.totalConsumoFisico30Dias / 30.0)
        val topeMinimo = maxOf(1.0, ceil(velocidad * ConfiguracionAutomaticaProducto.DIAS_MAXIMOS_MINIMO))

        var minimo = obj.optDouble("stockMinimoSugerido", actualMinimo)
            .takeIf { !it.isNaN() && !it.isInfinite() }
            ?: actualMinimo
        minimo = ceil(minimo).coerceIn(1.0, topeMinimo)

        // Guardrail: un producto agotado con ventas no baja su mínimo por ventas perdidas.
        if (producto.stockVendible <= 0.001 && resumen.ventasNetas30Dias > 0 && minimo < actualMinimo) {
            minimo = actualMinimo
        }

        val diasRaw = obj.optInt("diasAlertaSugeridos", producto.diasAlertaVencimiento)
        val diasValidados = OPCIONES_DIAS.minByOrNull { abs(it - diasRaw) } ?: 60

        val accionStr = obj.optString("accionPrioritaria", "MANTENER").trim().uppercase()
        val accion = runCatching { AccionRecomendadaIA.valueOf(accionStr) }
            .getOrDefault(AccionRecomendadaIA.MANTENER)

        val unidadSing = producto.inventarioPerfilUnidadSingular
            .ifBlank { producto.empaque }
            .ifBlank { producto.unidadBase }
            .ifBlank { "unidad" }
            .trim()
            .lowercase()
        val unidadPlural = FormatoCantidadInventario.pluralizarUnidad(unidadSing).lowercase()
        fun normalizarLenguaje(texto: String): String {
            var res = texto
            if (!unidadPlural.startsWith("unidad")) {
                res = res.replace(Regex("\\bunidades\\b", RegexOption.IGNORE_CASE), unidadPlural)
                res = res.replace(Regex("\\bunidad\\b", RegexOption.IGNORE_CASE), unidadSing)
            }
            return res
        }

        val diagnostico = normalizarLenguaje(
            obj.optString("diagnosticoHumano", perfil.resumenEjecutivo)
                .trim()
                .ifBlank { perfil.resumenEjecutivo }
        )
        val razonamiento = normalizarLenguaje(
            obj.optString("razonamientoDatos", "")
                .trim()
                .ifBlank { "Calculado sobre rotación reciente, lotes y movimientos del producto." }
        )
        val sugUbicacion = normalizarLenguaje(obj.optString("sugerenciaUbicacion", "").trim())
        val sugMostrador = normalizarLenguaje(obj.optString("sugerenciaMostrador", "").trim())

        return AnalisisGeminiProducto(
            stockMinimoSugerido = minimo,
            diasAlertaSugeridos = diasValidados,
            accionPrioritaria = accion,
            diagnosticoHumano = diagnostico,
            razonamientoDatos = razonamiento,
            sugerenciaUbicacion = sugUbicacion,
            sugerenciaMostrador = sugMostrador
        )
    }
}
