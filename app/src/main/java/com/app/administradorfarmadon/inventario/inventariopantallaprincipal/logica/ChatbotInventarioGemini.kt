package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InvestigadorCajaDatos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InvestigadorProductoDatos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.ResumenCajaHoy
import com.app.administradorfarmadon.ventas.recetas.logica.PuertaLibroRecetas
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.GoogleSearch
import com.google.firebase.ai.type.Tool
import com.app.administradorfarmadon.BuildConfig
import com.google.firebase.ai.type.content
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class TipoAccionChatbot {
    NINGUNA,
    PAUSAR_PRODUCTOS,
    UNIFICAR_CATEGORIA,
    ABRIR_PRODUCTO,
    GENERAR_REPORTE_PDF,
    ENVIAR_WHATSAPP,
    ARMAR_PEDIDO,
    RETENER_LOTE,
    LIBERAR_LOTE,
    PRIORIZAR_LOTE,
    DAR_DE_BAJA_LOTE,
    ASIGNAR_PROVEEDOR,
    ACTUALIZAR_MINIMO,
    ACTUALIZAR_PRECIO,
    AJUSTAR_STOCK,
    SACAR_STOCK,
    ELIMINAR_LOTE,
    REACTIVAR_PRODUCTOS,
    CORREGIR_VENCIMIENTO_LOTE,
    INGRESAR_SIN_COMPRA,
    DEVOLVER_LOTE_PROVEEDOR,
    CANJEAR_LOTE,
    RESOLVER_RECLAMO_PROVEEDOR,
    EDITAR_PRESENTACION,
    CREAR_PROVEEDOR
}

data class PropuestaAccionChatbot(
    val tipo: TipoAccionChatbot,
    val resumenConfirmacion: String,
    val idsProductos: List<String>,
    val nombresProductos: List<String>,
    val valorNuevo: String = "",
    val tabDestino: Int = 0,
    val loteNumero: String = "",
    val cantidadesPorId: Map<String, Int> = emptyMap(),
    val proveedorId: String = "",
    val minimoNuevo: Int = 0,
    val precioNuevo: Double = 0.0,
    /** Costo por unidad base para INGRESAR_SIN_COMPRA (inventario inicial). */
    val costoUnitarioBase: Double = 0.0,
    val cantidadRetener: Double = 0.0,
    val stockObjetivo: Double = -1.0,
    val cantidadSalida: Double = 0.0,
    val nuevoVencimiento: String = "",
    val nuevoLoteNumero: String = "",
    val cantidadOperacion: Double = 0.0,
    val tipoDetalle: String = "",
    val guiaDocumento: String = "",
    val reclamoId: String = "",
    val nuevoEmpaque: String = "",
    val nuevaUnidad: String = "",
    val proveedorRuc: String = "",
    val proveedorTelefono: String = "",
    val proveedorCorreo: String = ""
)

data class MensajeChatInventario(
    val id: String,
    val esUsuario: Boolean,
    val texto: String,
    val textoVoz: String = "",
    val imagenAdjunta: Bitmap? = null,
    val propuesta: PropuestaAccionChatbot? = null,
    val productosRelacionados: List<PharmProduct> = emptyList(),
    val propuestaResuelta: Boolean = false,
    val propuestaCancelada: Boolean = false,
    val esErrorRecuperable: Boolean = false,
    val consultaOriginal: String = "",
    val opcionesRapidas: List<String> = emptyList(),
    val loteRelacionado: String = "",
    val requiereSelectorFecha: Boolean = false
)


/**
 * Chatbot conversacional real de Inventario:
 * - Lee únicamente los datos en vivo de la sede actual.
 * - Responde preguntas abiertas en lenguaje natural usando Gemini.
 * - Nunca inventa acciones: solo propone cambios validados contra IDs
 *   reales de esta sede. Si la persona dio la orden completa, la propuesta
 *   se ejecuta al instante y se le muestra el resultado (con reintento
 *   seguro si algo falla); las salidas a otras apps quedan manuales.
 */
object ChatbotInventarioGemini {

    private const val TAG = "ChatbotInventarioIA"
    private const val MODELO = "gemini-3.5-flash-lite"
    // Perezosos: tocar este objeto (norm, permisos) no debe construir lectores
    // de Firestore; se crean recién en la primera consulta que los necesita.
    private val investigador by lazy { InvestigadorProductoDatos() }
    private val investigadorCaja by lazy { InvestigadorCajaDatos() }
    private val historialesPorSede = ConcurrentHashMap<String, List<MensajeChatInventario>>()

    // El historial es de la PERSONA en esta sede, no solo de la sede: en una
    // tablet compartida, lo que vio un encargado no queda abierto para el
    // cajero que entra después con menos permisos.
    private fun claveSede(): String =
        "${SessionManager.clienteIdGarantizado}|${SessionManager.sucursalIdEfectiva}|${SessionManager.idCajera}"

    private const val PREFS_HISTORIAL = "chatbot_inventario_prefs"

    private fun clavePrefs(clave: String): String =
        "historial_" + clave.replace(Regex("[^A-Za-z0-9_]"), "_")

    private fun prefsHistorial(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS_HISTORIAL, Context.MODE_PRIVATE)

    // Memoria primero (sesión viva); si el proceso murió, se lee lo último
    // guardado en el dispositivo para esta misma persona y sede.
    fun obtenerHistorialSesion(context: Context): List<MensajeChatInventario> {
        val clave = claveSede()
        historialesPorSede[clave]?.let { return it }
        val guardado = runCatching {
            prefsHistorial(context).getString(clavePrefs(clave), null)
        }.getOrNull()
        val lista = deserializarHistorial(guardado)
        if (lista.isNotEmpty()) historialesPorSede[clave] = lista
        return lista
    }

    fun guardarHistorialSesion(context: Context, lista: List<MensajeChatInventario>) {
        val clave = claveSede()
        val recortada = lista.takeLast(40)
        historialesPorSede[clave] = recortada
        runCatching {
            prefsHistorial(context).edit()
                .putString(clavePrefs(clave), serializarHistorial(recortada))
                .apply()
        }
    }

    fun limpiarHistorialSesion(context: Context) {
        val clave = claveSede()
        historialesPorSede.remove(clave)
        runCatching {
            prefsHistorial(context).edit().remove(clavePrefs(clave)).apply()
        }
    }

    // Persistencia local del historial (solo dispositivo, sin servidor):
    // se guarda el texto y la propuesta completa —incluidos sus estados
    // resuelta/cancelada, para que una acción ya ejecutada jamás vuelva
    // a ofrecerse al reabrir—. No se guardan la foto adjunta (Bitmap: el
    // archivo local no es lugar para imágenes) ni las fichas relacionadas
    // (son datos vivos de la sede: se re-resuelven en mensajes nuevos).
    // Cualquier corrupción devuelve lista vacía: el chat abre siempre.
    fun serializarHistorial(lista: List<MensajeChatInventario>): String {
        val arr = JSONArray()
        lista.forEach { msg ->
            val o = JSONObject()
                .put("id", msg.id)
                .put("esUsuario", msg.esUsuario)
                .put("texto", msg.texto)
                .put("textoVoz", msg.textoVoz)
                .put("propuestaResuelta", msg.propuestaResuelta)
                .put("propuestaCancelada", msg.propuestaCancelada)
                .put("esErrorRecuperable", msg.esErrorRecuperable)
                .put("consultaOriginal", msg.consultaOriginal)
                .put("loteRelacionado", msg.loteRelacionado)
                .put("requiereSelectorFecha", msg.requiereSelectorFecha)
                .put("opcionesRapidas", JSONArray(msg.opcionesRapidas))
            msg.propuesta?.let { p ->
                val cant = JSONObject()
                p.cantidadesPorId.forEach { (idProd, cantProd) -> cant.put(idProd, cantProd) }
                o.put(
                    "propuesta", JSONObject()
                        .put("tipo", p.tipo.name)
                        .put("resumenConfirmacion", p.resumenConfirmacion)
                        .put("idsProductos", JSONArray(p.idsProductos))
                        .put("nombresProductos", JSONArray(p.nombresProductos))
                        .put("valorNuevo", p.valorNuevo)
                        .put("tabDestino", p.tabDestino)
                        .put("loteNumero", p.loteNumero)
                        .put("cantidadesPorId", cant)
                        .put("proveedorId", p.proveedorId)
                        .put("minimoNuevo", p.minimoNuevo)
                        .put("precioNuevo", p.precioNuevo)
                        .put("costoUnitarioBase", p.costoUnitarioBase)
                        .put("cantidadRetener", p.cantidadRetener)
                        .put("stockObjetivo", p.stockObjetivo)
                        .put("cantidadSalida", p.cantidadSalida)
                        .put("nuevoVencimiento", p.nuevoVencimiento)
                        .put("nuevoLoteNumero", p.nuevoLoteNumero)
                        .put("cantidadOperacion", p.cantidadOperacion)
                        .put("tipoDetalle", p.tipoDetalle)
                        .put("guiaDocumento", p.guiaDocumento)
                        .put("reclamoId", p.reclamoId)
                        .put("nuevoEmpaque", p.nuevoEmpaque)
                        .put("nuevaUnidad", p.nuevaUnidad)
                        .put("proveedorRuc", p.proveedorRuc)
                        .put("proveedorTelefono", p.proveedorTelefono)
                        .put("proveedorCorreo", p.proveedorCorreo)
                )
            }
            arr.put(o)
        }
        return arr.toString()
    }

    fun deserializarHistorial(crudo: String?): List<MensajeChatInventario> {
        if (crudo.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(crudo)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.getJSONObject(idx)
                val idMsg = o.optString("id")
                if (idMsg.isBlank()) return@mapNotNull null
                val propuesta = o.optJSONObject("propuesta")?.let { p ->
                    val tipo = runCatching { TipoAccionChatbot.valueOf(p.optString("tipo")) }
                        .getOrDefault(TipoAccionChatbot.NINGUNA)
                    val cantObj = p.optJSONObject("cantidadesPorId") ?: JSONObject()
                    val cantidades = mutableMapOf<String, Int>()
                    cantObj.keys().forEach { idProd ->
                        cantidades[idProd] = cantObj.optInt(idProd)
                    }
                    PropuestaAccionChatbot(
                        tipo = tipo,
                        resumenConfirmacion = p.optString("resumenConfirmacion"),
                        idsProductos = p.optJSONArray("idsProductos").aStrings(),
                        nombresProductos = p.optJSONArray("nombresProductos").aStrings(),
                        valorNuevo = p.optString("valorNuevo"),
                        tabDestino = p.optInt("tabDestino"),
                        loteNumero = p.optString("loteNumero"),
                        cantidadesPorId = cantidades,
                        proveedorId = p.optString("proveedorId"),
                        minimoNuevo = p.optInt("minimoNuevo"),
                        precioNuevo = p.optDouble("precioNuevo", 0.0),
                        costoUnitarioBase = p.optDouble("costoUnitarioBase", 0.0),
                        cantidadRetener = p.optDouble("cantidadRetener", 0.0),
                        stockObjetivo = p.optDouble("stockObjetivo", -1.0),
                        cantidadSalida = p.optDouble("cantidadSalida", 0.0),
                        nuevoVencimiento = p.optString("nuevoVencimiento"),
                        nuevoLoteNumero = p.optString("nuevoLoteNumero"),
                        cantidadOperacion = p.optDouble("cantidadOperacion", 0.0),
                        tipoDetalle = p.optString("tipoDetalle"),
                        guiaDocumento = p.optString("guiaDocumento"),
                        reclamoId = p.optString("reclamoId"),
                        nuevoEmpaque = p.optString("nuevoEmpaque"),
                        nuevaUnidad = p.optString("nuevaUnidad"),
                        proveedorRuc = p.optString("proveedorRuc"),
                        proveedorTelefono = p.optString("proveedorTelefono"),
                        proveedorCorreo = p.optString("proveedorCorreo")
                    )
                }
                MensajeChatInventario(
                    id = idMsg,
                    esUsuario = o.optBoolean("esUsuario"),
                    texto = o.optString("texto"),
                    textoVoz = o.optString("textoVoz"),
                    propuesta = propuesta,
                    propuestaResuelta = o.optBoolean("propuestaResuelta"),
                    propuestaCancelada = o.optBoolean("propuestaCancelada"),
                    esErrorRecuperable = o.optBoolean("esErrorRecuperable"),
                    consultaOriginal = o.optString("consultaOriginal"),
                    opcionesRapidas = o.optJSONArray("opcionesRapidas").aStrings(),
                    loteRelacionado = o.optString("loteRelacionado"),
                    requiereSelectorFecha = o.optBoolean("requiereSelectorFecha")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun JSONArray?.aStrings(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { optString(it) }

    // ── Puerta de rol (el chat no es puerta trasera) ──────────────────────
    // Toda respuesta y toda propuesta pasan primero por la asignación de la
    // persona: módulo asignado en su ficha + `operar_dinero` de la sesión.
    fun tieneModulo(codigo: String): Boolean =
        PermisosChatbot.tieneModulo(codigo)

    fun puedeCostos(): Boolean = PermisosChatbot.puedeCostos()

    private fun mensajeSinPermiso(
        idResp: String,
        capacidad: CapacidadChatbot,
        textoAlternativo: String? = null
    ): MensajeChatInventario {
        val texto = textoAlternativo ?: PermisosChatbot.mensajeSinPermiso(capacidad)
        return MensajeChatInventario(
            id = idResp,
            esUsuario = false,
            texto = texto,
            textoVoz = texto
        )
    }

    fun norm(s: String): String =
        Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

    fun detectarProductosParaInvestigar(
        mensajeUsuario: String,
        productos: List<PharmProduct>
    ): List<String> {
        val msgNorm = norm(mensajeUsuario)
        val palabras = msgNorm.split(Regex("\\s+")).filter { it.length >= 3 }
        if (palabras.isEmpty()) return emptyList()

        // Priorizar coincidencia exacta por nombre de producto contenido en la pregunta
        val puntuados = productos.mapNotNull { p ->
            val nombreNorm = norm(p.name)
            val score = when {
                nombreNorm.length >= 4 && msgNorm.contains(nombreNorm) -> 100
                p.code.isNotBlank() && msgNorm.contains(norm(p.code)) -> 100
                // Por número de lote: "saca 1 del L2612-89Z" sin nombrar el producto.
                p.lotes.any { it.numero.isNotBlank() && msgNorm.contains(norm(it.numero)) } -> 90
                else -> {
                    val tokensNombre = nombreNorm.split(Regex("\\s+")).filter { it.length >= 4 }
                    tokensNombre.sumOf { t ->
                        when {
                            palabras.any { it == t || (it.length >= 4 && t.contains(it)) } -> 10
                            palabras.any { it.length >= 5 && distanciaEdicion(t, it) <= 2 } -> 6
                            else -> 0
                        }
                    }
                }
            }
            if (score > 0) p.id to score else null
        }.sortedByDescending { it.second }

        return puntuados.take(3).map { it.first }
    }

    private fun distanciaEdicion(a: String, b: String): Int {
        if (kotlin.math.abs(a.length - b.length) > 2) return 3
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev else 1 + minOf(prev, dp[j], dp[j - 1])
                prev = temp
            }
        }
        return dp[b.length]
    }

    suspend fun responder(
        mensajeUsuario: String,
        historial: List<MensajeChatInventario>,
        productos: List<PharmProduct>,
        reporte: ReporteAuditorInventario,
        imagenAdjunta: Bitmap? = null
    ): MensajeChatInventario = withContext(Dispatchers.IO) {
        val idResp = "bot_${System.currentTimeMillis()}"
        try {
            // Sin el módulo de Inventario asignado, el chat no filtra nada:
            // ni lee, ni propone, ni ejecuta. (Todo lo demás se corta igual,
            // por capacidad, antes de leer o de tocar datos.)
            if (!tieneModulo(PermisosChatbot.MODULO_INVENTARIO)) {
                return@withContext mensajeSinPermiso(idResp, CapacidadChatbot.INVENTARIO)
            }
            // Cerebro local primero: conteos, listas cortas y pedidos por
            // criterio se responden al instante desde los datos en vivo ya
            // presentes en pantalla, sin viaje a la nube. Lo abierto y las
            // acciones complejas siguen el camino de Gemini (abajo).
            // Precio de mercado (solo si lo piden): búsqueda web de Google
            // vía Gemini. Si el proyecto no la permite (sin billing, cuota),
            // devuelve null y la sugerencia sigue solo con el costo real.
            // Caja de hoy (solo lectura): números deterministas desde el
            // puntero del turno y la bandeja fiscal — jamás calculados por
            // el modelo. Si no se puede leer, se dice tal cual.
            val msgNormCaja = norm(mensajeUsuario)
            val esConsultaCaja = listOf(
                "como va la caja", "cuanto vendi", "cuanto se vendio", "cuanto efectivo",
                "ventas de hoy", "ventas del dia", "arqueo",
                "efectivo esperado", "comprobantes faltan", "faltan comprobantes", "por emitir"
            ).any { msgNormCaja.contains(it) }
            if (esConsultaCaja) {
                // Caja completa (todos los cajeros) es información de
                // encargado — la misma puerta del historial de caja — y los
                // comprobantes son del módulo de Facturación. Sin el rol
                // para eso, ni se lee la fuente.
                val verFacturacion = tieneModulo(PermisosChatbot.MODULO_FACTURACION)
                val pideComprobantes = listOf("comprobante", "por emitir", "faltan")
                    .any { msgNormCaja.contains(it) }
                if (pideComprobantes && !verFacturacion) {
                    return@withContext mensajeSinPermiso(
                        idResp,
                        CapacidadChatbot.INVENTARIO,
                        textoAlternativo = "Los comprobantes pendientes los ve quien tiene el módulo de Facturación, y tu usuario no lo trae asignado."
                    )
                }
                // Quien tiene Facturación pero no Ventas/dinero sí puede
                // ver sus comprobantes: la respuesta sale solo con eso.
                val verVentasTotales = tieneModulo(PermisosChatbot.MODULO_VENTAS) && puedeCostos()
                if (!verVentasTotales && !pideComprobantes) {
                    return@withContext mensajeSinPermiso(
                        idResp,
                        CapacidadChatbot.INVENTARIO,
                        textoAlternativo = "El arqueo completo de la sede lo ve quien opera dinero (encargado o dueño). Tu turno lo ves en la pestaña Caja del POS."
                    )
                }
                val resumen = runCatching {
                    investigadorCaja.cargarResumenHoy(incluirFacturacion = verFacturacion)
                }.getOrNull()
                return@withContext if (resumen != null) {
                    CerebroLocalChatbot.construirRespuestaCaja(
                        resumen,
                        idResp,
                        verComprobantes = verFacturacion,
                        verVentas = verVentasTotales
                    )
                } else {
                    MensajeChatInventario(
                        id = idResp,
                        esUsuario = false,
                        texto = "No pude leer la caja de hoy en este momento. Ábrela en Caja para ver el arqueo en vivo.",
                        textoVoz = "No pude leer la caja de hoy en este momento. Ábrela en Caja para ver el arqueo en vivo."
                    )
                }
            }
            // Libro de Recetas: el chat no tiene esos datos (pacientes,
            // médicos, lotes) y no los inventa. Solo indica dónde está a
            // quien su rol sí le permite verlo; al resto lo corta.
            val msgNormLibro = norm(mensajeUsuario)
            val esConsultaLibro = listOf("libro de receta", "libro de control", "recetario")
                .any { msgNormLibro.contains(it) }
            if (esConsultaLibro) {
                val textoLibro = if (PuertaLibroRecetas.puedeVerSesion()) {
                    "Está en el menú lateral, a un toque: «Libro de Recetas», justo encima de Configuración. Sin abrir turno. Ahí ves y exportas el registro del mes."
                } else {
                    "El Libro de Recetas guarda pacientes y médicos, así que lo ven el dueño, quien opera dinero y el farmacéutico de la sede. Tu usuario no trae ese permiso."
                }
                return@withContext MensajeChatInventario(
                    id = idResp,
                    esUsuario = false,
                    texto = textoLibro,
                    textoVoz = textoLibro
                )
            }
            val msgNormPre = norm(mensajeUsuario)
            val esSugerenciaPrecioPre = listOf(
                "recomiendas", "recomendar", "pongo", "ponerle", "le pongo",
                "a cuanto lo vendo", "cuanto lo vendo", "precio justo"
            ).any { msgNormPre.contains(it) } ||
                (msgNormPre.contains("precio") && msgNormPre.contains("suger"))
            val productoParaWeb = if (esSugerenciaPrecioPre) {
                detectarProductosParaInvestigar(mensajeUsuario, productos).firstOrNull()
                    ?.let { id -> productos.firstOrNull { it.id == id } }
            } else {
                null
            }
            // La recomendación vive de costos: sin ese permiso ni se busca
            // en la web (y responderLocal cortará la sugerencia igual).
            val precioWebRef = if (productoParaWeb != null && puedeCostos()) {
                PreciosWebChatbot.buscarPrecioWeb(productoParaWeb)
            } else {
                null
            }
            CerebroLocalChatbot.responderLocal(mensajeUsuario, productos, reporte, idResp, precioWebRef)?.let { return@withContext it }
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODELO,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    temperature = 0.25f
                }
            )
            val contextoBusqueda = buildString {
                append(mensajeUsuario)
                historial.takeLast(2).forEach { m ->
                    append(' ')
                    append(m.texto)
                }
            }
            val msgNorm = norm(mensajeUsuario)
            val consultaRetencion = listOf("reten", "cuarentena", "bloque", "libera")
                .any { msgNorm.contains(it) }
            val consultaRecientes = listOf(
                "reciente", "ultimo", "ultima", "ultimos", "ultimas",
                "nuevo", "nueva", "nuevos", "nuevas",
                "creado", "creada", "creados", "creadas",
                "recien", "acabo de"
            ).any { msgNorm.contains(it) }
            val (recientesVivos, infoRecientes) = if (consultaRecientes) {
                investigador.investigarProductosMasRecientes(limite = 5)
            } else {
                emptyList<PharmProduct>() to ""
            }
            val productosEfectivos = if (recientesVivos.isEmpty()) {
                productos
            } else {
                (recientesVivos + productos).distinctBy { it.id }
            }

            val idsPorNombre = detectarProductosParaInvestigar(contextoBusqueda, productosEfectivos)
            val idsRetenidos = if (consultaRetencion) {
                productosEfectivos.filter { it.activo && it.stockBloqueado > 0 }.map { it.id }
            } else emptyList()
            val idsInvestigar = (idsPorNombre + idsRetenidos).distinct().take(4)
            // Sin el módulo de Compras asignado, la agenda de proveedores,
            // los saldos por pagar y los reclamos ni se consultan. Sin
            // permiso de costos, la investigación profunda viaja sin costo
            // de lote, sin documento y sin margen.
            val necesitaCompras = listOf(
                "factura", "pagar", "pago", "deuda", "credito", "reclamo", "nota de credito",
                "proveedor", "proveedores", "asigna", "asignar",
                "devoluc", "devolver", "pendiente", "reembolso", "canje", "reposicion",
                "pedido", "carrito", "reponer", "agotado", "minimo"
            ).any { msgNorm.contains(it) } && tieneModulo(PermisosChatbot.MODULO_COMPRAS)
            // Investigación profunda y de compras en paralelo: ninguna espera
            // a la otra (la agenda de proveedores puede tardar su reintento).
            val (investigacionProfunda, infoCompras) = coroutineScope {
                val defProfunda = async {
                    if (idsInvestigar.isNotEmpty()) {
                        investigador.investigar(idsInvestigar, incluirCostos = puedeCostos())
                    } else {
                        ""
                    }
                }
                val defCompras = async {
                    if (necesitaCompras) investigador.investigarComprasYProveedores() else ""
                }
                defProfunda.await() to defCompras.await()
            }

            val prompt = PromptYValidacionChatbot.construirPrompt(
                mensajeUsuario = mensajeUsuario.ifBlank { "Analiza esta foto y dime qué problema ves o cómo solucionarlo." },
                historial = historial,
                productos = productosEfectivos,
                reporte = reporte,
                investigacionProfunda = listOf(infoRecientes, investigacionProfunda, infoCompras)
                    .filter { it.isNotBlank() }
                    .joinToString("\n\n"),
                tieneImagen = imagenAdjunta != null
            )
            val raw = withTimeoutOrNull(12000L) {
                if (imagenAdjunta != null) {
                    val entrada = content {
                        image(imagenAdjunta)
                        text(prompt)
                    }
                    model.generateContent(entrada).text?.trim()
                } else {
                    model.generateContent(prompt).text?.trim()
                }
            }.orEmpty()

            if (raw.isBlank()) {
                return@withContext MensajeChatInventario(
                    id = idResp,
                    esUsuario = false,
                    texto = "No pude recibir respuesta en este momento. Tu consulta está lista para reintentar.",
                    textoVoz = "No pude recibir respuesta en este momento. Puedes tocar reintentar o ver el resumen local.",
                    esErrorRecuperable = true,
                    consultaOriginal = mensajeUsuario
                )
            }

            val limpio = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val obj = runCatching { JSONObject(limpio) }.getOrNull()
                ?: return@withContext MensajeChatInventario(
                    id = idResp,
                    esUsuario = false,
                    texto = "La respuesta llegó incompleta y no la pude leer. Toca reintentar: hago tu misma consulta de nuevo.",
                    textoVoz = "La respuesta llegó incompleta y no la pude leer. Toca reintentar.",
                    esErrorRecuperable = true,
                    consultaOriginal = mensajeUsuario
                )
            val respuestaRaw = obj.optString("respuesta", "").trim()
                .ifBlank { "Aquí tienes el resumen actual: ${reporte.resumenBueno} ${reporte.resumenPendiente}" }
            val respuestaHablada = obj.optString("respuestaHablada", "").trim()

            val propuesta = PromptYValidacionChatbot.parsearYValidarAccion(obj.optJSONObject("accionSugerida"), productosEfectivos)
            // Candado duro: aunque el modelo proponga algo fuera del rol de
            // la persona, la respuesta se corta aquí y nada llega a la tarjeta.
            val tipoPropuesto = runCatching {
                TipoAccionChatbot.valueOf(
                    obj.optJSONObject("accionSugerida")?.optString("tipo", "NINGUNA")
                        ?.trim()?.uppercase().orEmpty()
                )
            }.getOrDefault(TipoAccionChatbot.NINGUNA)
            if (tipoPropuesto != TipoAccionChatbot.NINGUNA &&
                !PermisosChatbot.tieneCapacidadSesion(tipoPropuesto)
            ) {
                return@withContext mensajeSinPermiso(
                    idResp,
                    PermisosChatbot.capacidadParaAccion(tipoPropuesto)
                )
            }
            val respuesta = respuestaRaw
            val mapa = productosEfectivos.associateBy { it.id }
            val relArr = obj.optJSONArray("productosRelacionados") ?: JSONArray()
            val relacionados = buildList {
                for (i in 0 until relArr.length()) {
                    val pid = relArr.optString(i).trim()
                    mapa[pid]?.let { add(it) }
                }
            }.distinctBy { it.id }.take(5)
            val optArr = obj.optJSONArray("opcionesRapidas") ?: JSONArray()
            val opcionesRapidas = if (propuesta != null) {
                emptyList()
            } else {
                // Igual que en local: sin Compras asignado, el modelo tampoco
                // puede ofrecer botones de pedido/proveedor nuevo.
                val verCompras = tieneModulo(PermisosChatbot.MODULO_COMPRAS)
                buildList {
                    for (i in 0 until optArr.length()) {
                        val opt = optArr.optString(i).trim()
                        if (opt.isBlank()) continue
                        if (!verCompras) {
                            val o = norm(opt)
                            if (o.contains("pedido") || o.startsWith("pedir") ||
                                o.contains("crear proveedor")
                            ) continue
                        }
                        add(opt)
                    }
                }.distinct().take(6)
            }
            val loteRelRaw = obj.optStringLimpio("loteRelacionado")
            val loteRelacionado = loteRelRaw.ifBlank {
                propuesta?.loteNumero.orEmpty().ifBlank {
                    val lotesMencionados = Regex("""\bL(?=[0-9A-Za-z-]*\d)[0-9A-Za-z-]{3,}\b""").findAll(respuesta)
                        .map { it.value }
                        .distinct()
                        .toList()
                    if (lotesMencionados.size == 1) lotesMencionados.first() else ""
                }
            }

            val requiereSelectorFecha = (propuesta == null) && (
                obj.optBoolean("requiereSelectorFecha", false) ||
                    (
                        opcionesRapidas.isEmpty() &&
                            (respuesta.contains("vencimiento", ignoreCase = true) || respuesta.contains("mes y año", ignoreCase = true)) &&
                            (respuesta.contains("?") || respuesta.contains("selecciona", ignoreCase = true) || respuesta.contains("elige", ignoreCase = true) || respuesta.contains("indica", ignoreCase = true))
                        )
                )

            MensajeChatInventario(
                id = idResp,
                esUsuario = false,
                texto = respuesta,
                textoVoz = respuestaHablada,
                propuesta = propuesta,
                productosRelacionados = relacionados,
                opcionesRapidas = opcionesRapidas,
                loteRelacionado = loteRelacionado,
                requiereSelectorFecha = requiereSelectorFecha
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Error en chatbot inventario: ${e.message}")
            MensajeChatInventario(
                id = idResp,
                esUsuario = false,
                texto = "No pude completar tu consulta en este momento, pero no perdiste nada. Puedes reintentar con un toque o ver el resumen local.",
                textoVoz = "No pude completar tu consulta en este momento. Puedes reintentar o ver el resumen local.",
                esErrorRecuperable = true,
                consultaOriginal = mensajeUsuario
            )
        }
    }



}
