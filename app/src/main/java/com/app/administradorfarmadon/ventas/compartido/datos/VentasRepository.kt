package com.app.administradorfarmadon.ventas.compartido.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.logica.ContratoVenta
import com.app.administradorfarmadon.ventas.compartido.logica.IdsVentas
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ESTADO_PAUSA_CONSUMIDA
import com.app.administradorfarmadon.ventas.compartido.modelo.ESTADO_PAUSA_RECUPERANDO
import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucionParam
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.LoteConsumido
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.VENTANA_RECUPERACION_VENTA_SUSPENDIDA_MS
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.modelo.VentaSuspendida
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.ventas.devoluciones.logica.ReglaPlazoDevolucion
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * REPOSITORIO CENTRAL DE VENTAS Y FACTURACIÓN POS (R1/R3/R8/R10).
 *
 * Cumple todas las reglas técnicas infranqueables:
 * 1. Transacciones Firestore: TODAS las lecturas antes de cualquier escritura.
 * 2. Cero serverTimestamp() dentro de listas o mapas (R10) — solo campos de primer nivel.
 * 3. Aislamiento estricto por farmaciaId + sucursalId (R1).
 * 4. Idempotencia anti doble-tap (v_{uuid}).
 * 5. Revalidación de precio vivo en tiempo real (aborto si difiere > 0.005).
 * 6. FEFO multi-línea con reconstrucción de stock en memoria de trabajo.
 * 7. Resolución robusta de lote (llave directa -> campo loteId -> resolverLote).
 * 8. Lote en 0 conserva ventasRegistradas y limpia lotePrioritarioId si quedó en 0.
 * 9. Cero índices compuestos: consultas por igualdad de 1 solo campo, orden en memoria.
 * 10. Errores veraces con e.message.
 */
open class VentasRepository(
    protected val dbParam: FirebaseFirestore? = null
) {
    private val db: FirebaseFirestore get() = dbParam ?: FarmadonFirestore.db
    private val posConfigRepo by lazy { PosConfigRepository(db) }

    companion object {
        private const val TAG = "VentasRepository"

        /** Tope de documentos alternativos para un mismo intento de pausa. */
        private const val MAX_DOCUMENTOS_PAUSA_POR_INTENTO = 10

        val TIMEZONE_LIMA: TimeZone get() = ZonaComercial.horaria()
        fun formatoDiaClave(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TIMEZONE_LIMA }

        private fun redondear2(valor: Double): Double =
            kotlin.math.round(valor * 100.0) / 100.0
    }

    private fun ids(): Pair<String, String>? {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return null
        return f to s
    }

    // ───────────────────────────── FUNCIÓN 1: REGISTRAR VENTA ─────────────────────────────

    /**
     * OPERACIÓN ATÓMICA DE VENTA COMPLETA (R1/R3/R8/R10).
     *
     * Valida caja abierta, correlativo, precio vivo, stock FEFO, actualiza productos,
     * escribe comprobante, kardex, movimientos de caja y actualiza el estado de caja.
     */
    suspend fun registrarVenta(
        items: List<ItemVenta>,
        cliente: ClienteDeVenta = ClienteDeVenta(),
        pagos: List<PagoVenta>,
        descuento: Double = 0.0,
        confirmoReceta: Boolean = false,
        idempotenciaId: String = "",
        recetaVerificadaPor: String = "",
        recetaVerificadaEnMs: Long = 0L,
        origenCambioId: String = "",
        origenCambioNumero: String = "",
        cajaSesionId: String = ""
    ): Result<Venta> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))

        // Símbolo vigente de ESTA farmacia para mensajes humanos (nada quemado).
        val sim = SessionManager.monedaSimbolo.ifBlank { "S/" }

        // Validaciones previas a la transacción
        if (items.isEmpty()) {
            return Result.failure(IllegalArgumentException("El carrito no tiene productos para cobrar."))
        }
        if (items.any { it.cantidad <= 0 }) {
            return Result.failure(IllegalArgumentException("Cada producto debe tener una cantidad mayor a 0."))
        }
        if (items.any { it.precioUnitario <= 0.0 }) {
            val itemCero = items.first { it.precioUnitario <= 0.0 }
            return Result.failure(IllegalArgumentException("El producto '${itemCero.nombreProducto}' (${itemCero.presentacionNombre}) tiene precio $sim 0.00 y no puede ser vendido."))
        }
        val subtotalCalculado = redondear2(items.sumOf { it.precioUnitario * it.cantidad })
        if (descuento < 0.0 || (subtotalCalculado > 0.0 && descuento >= subtotalCalculado)) {
            return Result.failure(IllegalArgumentException("El descuento no puede ser negativo ni igual o mayor al subtotal."))
        }
        val descuentoRedondeado = redondear2(descuento)
        val totalBase = redondear2((subtotalCalculado - descuentoRedondeado).coerceAtLeast(0.0))

        // Validaciones de reglas de negocio POS de la sede (R1/R3)
        val posConfig = posConfigRepo.obtener(sucursalId)
        if (!posConfig.estaVigente) {
            return Result.failure(
                IllegalStateException("APERTURA PENDIENTE: La sede no tiene reglas de POS guardadas en Firestore. Debe configurarse y guardarse en Configuración > Ventas/POS antes de operar.")
            )
        }

        val tieneEfectivo = pagos.any { it.tipoId == "EFECTIVO" }
        val resRedondeo = com.app.administradorfarmadon.ventas.compartido.logica.RedondeoPos.calcular(
            totalBase,
            posConfig.caja.redondearEfectivo && tieneEfectivo
        )
        val totalCalculado = resRedondeo.totalRedondeado
        val redondeoCalculado = resRedondeo.ajuste
        if (descuentoRedondeado > 0.0) {
            val pctDescuento = if (subtotalCalculado > 0.0) (descuentoRedondeado / subtotalCalculado) * 100.0 else 0.0
            if (posConfig.excedeLimitesDescuento(pctDescuento, descuentoRedondeado)) {
                val maxMontoStr = String.format(Locale.US, "%.2f", posConfig.descuento.maxMonto)
                val descStr = String.format(Locale.US, "%.2f", descuentoRedondeado)
                val pctStr = String.format(Locale.US, "%.1f", pctDescuento)
                return Result.failure(
                    IllegalArgumentException(
                        "El descuento ($sim $descStr / $pctStr%) supera el límite comercial permitido de la sede (${posConfig.descuento.maxPct}% / $sim $maxMontoStr)."
                    )
                )
            }
        }

        if (posConfig.receta.exigirConfirmacion && items.any { it.requiereReceta } && !confirmoReceta) {
            return Result.failure(
                IllegalArgumentException("Esta venta contiene medicamentos bajo receta médica obligatoria.")
            )
        }

        if (pagos.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Debe ingresar al menos un método de pago para registrar la venta.")
            )
        }

        // Regla de cuadre de caja: el vuelto solo puede nacer del sobrepago en efectivo
        val pagosNoEfectivo = redondear2(pagos.filter { it.tipoId != "EFECTIVO" }.sumOf { it.monto })
        if (pagosNoEfectivo > totalCalculado + 0.009) {
            val totalStr = String.format(Locale.US, "%.2f", totalCalculado)
            val noEfectivoStr = String.format(Locale.US, "%.2f", pagosNoEfectivo)
            return Result.failure(
                IllegalArgumentException(
                    "El pago sin efectivo ($sim $noEfectivoStr) supera el total de la venta ($sim $totalStr). " +
                        "El exceso no puede devolverse por ese canal: cobra lo exacto o combina con efectivo."
                )
            )
        }

        val sumaPagos = redondear2(pagos.sumOf { it.monto })
        if (sumaPagos < totalCalculado - 0.01) {
            val totalStr = String.format(Locale.US, "%.2f", totalCalculado)
            val pagoStr = String.format(Locale.US, "%.2f", sumaPagos)
            return Result.failure(IllegalArgumentException("El monto recibido ($sim $pagoStr) no cubre el total de la venta ($sim $totalStr)."))
        }

        val montoRecibido = sumaPagos
        val vuelto = redondear2((montoRecibido - totalCalculado).coerceAtLeast(0.0))

        if (posConfig.estaVigente && vuelto > posConfig.caja.vueltoMax + 0.009) {
            val maxVueltoStr = String.format(Locale.US, "%.2f", posConfig.caja.vueltoMax)
            val vueltoStr = String.format(Locale.US, "%.2f", vuelto)
            return Result.failure(
                IllegalArgumentException(
                    "El vuelto ($sim $vueltoStr) supera el límite máximo de vuelto en efectivo permitido por la sede (máx $sim $maxVueltoStr)."
                )
            )
        }

        // Boleta simple sin documento: legal debajo del monto que define la tienda
        // (Perú: piso SUNAT; fuera, SOLO lo configurado en la sede — puerta PosDocumentoConfig).
        // Desde ahí, el documento es obligatorio.
        val paisVenta = try {
            SessionManager.paisIso.trim().uppercase()
        } catch (_: Exception) { "" }
        if (cliente.esConsumidorFinal && posConfig.documento.exigeDocumento(totalCalculado, paisVenta)) {
            val umbralStr = String.format(
                Locale.US, "%.2f",
                posConfig.documento.umbralDocumento(paisVenta)
            )
            val nombreDoc = com.app.administradorfarmadon.organizacion.datos.CatalogoPaises.nombreDoc(paisVenta)
            return Result.failure(
                IllegalArgumentException(
                    "Las ventas desde $sim $umbralStr exigen $nombreDoc del cliente. Agrégalo para cobrar."
                )
            )
        }
        if (com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig.esPeru(paisVenta) &&
            cliente.tipoDocumento.trim().uppercase() == "RUC" &&
            !com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig.esRucValido(cliente.numeroDocumento)
        ) {
            return Result.failure(
                IllegalArgumentException("El RUC ${cliente.numeroDocumento} no pasa la verificación (dígito inválido).")
            )
        }

        val ventaId = IdsVentas.normalizarIdVenta(idempotenciaId)

        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val diaClave = formatoDiaClave().format(Date(ahoraMs))

            val ventaRef = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaId)
            val pointerRef = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, SessionManager.idCajera)
            val contadorRef = FarmadonPaths.contadores(db, farmaciaId, sucursalId).document("ventas")

            val distinctProductIds = items.map { it.productoId }.distinct()

            var ventaResult: Venta? = null

            db.runTransaction { tx ->
                // ── 1. TODAS LAS LECTURAS ANTES DE CUALQUIER ESCRITURA (Regla 1) ──
                val ventaSnap = tx.get(ventaRef)
                if (ventaSnap.exists()) {
                    val existente = parseVenta(ventaSnap.id, ventaSnap.data)
                    if (existente != null) {
                        val mismoContrato = ContratoVenta.coincide(
                            itemsActuales = items,
                            itemsVenta = existente.items,
                            descuentoActual = descuentoRedondeado,
                            descuentoVenta = existente.descuento,
                            pagosActuales = pagos,
                            pagosVenta = existente.pagos,
                            clienteActual = cliente,
                            clienteVenta = existente.cliente,
                            cajaSesionActual = cajaSesionId,
                            cajaSesionVenta = existente.cajaSesionId
                        )
                        if (mismoContrato) {
                            ventaResult = existente
                            return@runTransaction
                        }
                        throw IllegalStateException(
                            "Esta venta ya se registró con otros datos (ítems, pagos, cliente o turno). Revisa antes de reintentar."
                        )
                    }
                }

                val punteroSnap = tx.get(pointerRef)
                val contadorSnap = tx.get(contadorRef)
                val sucursalRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
                val sucursalSnap = tx.get(sucursalRef)
                val emisorRef = FarmadonPaths.facturacionEmisor(db, farmaciaId)
                val emisorSnap = tx.get(emisorRef)

                val metodosDocRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId).collection("catalogos").document("metodosPago")
                val metodosSnap = tx.get(metodosDocRef)
                // Revalidacion fresca de las reglas POS dentro de la transaccion (Punto 6).
                val posConfigRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId).collection("catalogos").document("posConfig")
                val posConfigSnap = tx.get(posConfigRef)
                val posConfigFresco = if (posConfigSnap.exists()) {
                    PosConfigRepository.mapearDocumentoAPosConfig(posConfigSnap.data, farmaciaId, sucursalId, existe = true)
                } else {
                    com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig(farmaciaId = farmaciaId, sucursalId = sucursalId, existeEnServidor = false, esBorrador = true)
                }
                if (!posConfigFresco.estaVigente) {
                    throw IllegalStateException("APERTURA PENDIENTE: La sede no tiene reglas de POS guardadas en Firestore.")
                }
                if (posConfigFresco.caja.redondearEfectivo != posConfig.caja.redondearEfectivo) {
                    throw IllegalStateException("Las reglas de redondeo de la sede cambiaron. Revisa el carrito antes de cobrar.")
                }
                if (descuentoRedondeado > 0.0) {
                    val pctDescuento = if (subtotalCalculado > 0.0) (descuentoRedondeado / subtotalCalculado) * 100.0 else 0.0
                    if (posConfigFresco.excedeLimitesDescuento(pctDescuento, descuentoRedondeado)) {
                        throw IllegalArgumentException("El descuento supera el limite comercial vigente de la sede. Revisa el carrito.")
                    }
                }
                if (posConfigFresco.receta.exigirConfirmacion && items.any { it.requiereReceta } && !confirmoReceta) {
                    throw IllegalArgumentException("Esta venta contiene medicamentos bajo receta medica obligatoria.")
                }
                // Vuelto maximo fresco (Punto 5).
                if (posConfigFresco.estaVigente && vuelto > posConfigFresco.caja.vueltoMax + 0.009) {
                    throw IllegalArgumentException("El vuelto supera el limite maximo vigente de la sede.")
                }
                // Umbral de documento fresco (Punto 5).
                val paisVentaFresh = paisVenta
                if (cliente.esConsumidorFinal && posConfigFresco.documento.exigeDocumento(totalCalculado, paisVentaFresh)) {
                    throw IllegalArgumentException("Las ventas desde este monto exigen documento del cliente. Agregalo para cobrar.")
                }
                if (com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig.esPeru(paisVentaFresh) &&
                    cliente.tipoDocumento.trim().uppercase() == "RUC" &&
                    !com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig.esRucValido(cliente.numeroDocumento)
                ) {
                    throw IllegalArgumentException("El RUC no pasa la verificacion (digito invalido).")
                }

                val productSnaps = distinctProductIds.associateWith { prodId ->
                    tx.get(FarmadonPaths.inventario(db, farmaciaId, sucursalId).document(prodId))
                }


                // ── 2. VALIDAR CAJA ABIERTA, CONTRATO DE PAGO Y FACTURACIÓN VERIFICADA (FASE F2) ──
                @Suppress("UNCHECKED_CAST")
                val instanciasMap = (metodosSnap.get("instancias") as? Map<String, Any?>) ?: emptyMap()
                val instanciasActivas = instanciasMap.values.filterIsInstance<Map<String, Any?>>().filter {
                    it["activa"] == true
                }
                if (instanciasActivas.isEmpty()) {
                    throw IllegalStateException("APERTURA PENDIENTE: La sede no tiene métodos de pago activos configurados. Activa al menos un método en Configuración > Métodos de Pago.")
                }
                for (pago in pagos) {
                    val instanciaValida = instanciasActivas.firstOrNull { inst ->
                        val instId = inst["id"] as? String ?: ""
                        val instTipo = inst["tipoId"] as? String ?: ""
                        (pago.instanciaId.isNotBlank() && instId == pago.instanciaId) || (instTipo == pago.tipoId)
                    }
                    if (instanciaValida == null) {
                        throw IllegalArgumentException("El método de pago '${pago.nombreMetodo.ifBlank { pago.tipoId }}' no está activo para esta sede.")
                    }
                }
                val emisorVerificado = emisorSnap.getBoolean("verificadoOk") == true
                if (!emisorVerificado) {
                    throw IllegalStateException("FACTURACIÓN ELECTRÓNICA PENDIENTE: El administrador debe completar y verificar el emisor en Configuración → Facturación Electrónica antes de cobrar.")
                }
                // Verdad nacional vigente: la farmacia nacida de ficha (paisVersion>0) solo
                // opera con ficha PUBLICADA. Ausencia confirmada → no opera (nada silencioso).
                // Legado pre-ficha (versión 0) y sin-red (DESCONOCIDO) siguen su camino explícito.
                if (SessionManager.paisVersion > 0 &&
                    com.app.administradorfarmadon.compartido.logica.ConfigNacional.estado ==
                    com.app.administradorfarmadon.compartido.logica.ConfigNacional.EstadoFicha.NO_PUBLICADA) {
                    throw IllegalStateException("CONFIGURACIÓN NACIONAL NO DISPONIBLE: ${SessionManager.paisIso} no tiene ficha publicada vigente. Pide a BRIXO que la publique antes de vender.")
                }

                val estadoCajaObj = CajaRepository.parseEstadoCaja(punteroSnap.data)
                com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja.exigirTurnoOperativo(
                    estadoCaja = estadoCajaObj,
                    accion = "cobrar o registrar ventas",
                    cajeroIdEsperado = SessionManager.idCajera,
                    ahoraMs = ahoraMs
                )
                val sesionId = estadoCajaObj.sesionId
                if (sesionId.isBlank()) {
                    throw IllegalStateException("No hay un turno de caja válido asociado a la caja abierta.")
                }

                // ── 3. CORRELATIVO Y COMPROBANTE (Series por sucursal - FASE F0) ──
                // Regla nacional publicada: documento de EMPRESA → FACTURA; resto → BOLETA.
                val tipoComprobante = com.app.administradorfarmadon.compartido.logica.ConfigNacional.tipoComprobanteVenta(
                    cliente.tipoDocumento, cliente.numeroDocumento, SessionManager.paisIso
                )
                val serieBoleta = sucursalSnap.getString("serieBoleta")?.trim().orEmpty()
                val serieFactura = sucursalSnap.getString("serieFactura")?.trim().orEmpty()
                val serieNCBoleta = sucursalSnap.getString("serieNotaCreditoBoleta")?.trim().orEmpty()
                val serieNCFactura = sucursalSnap.getString("serieNotaCreditoFactura")?.trim().orEmpty()

                if (serieBoleta.isBlank() || serieFactura.isBlank() || serieNCBoleta.isBlank() || serieNCFactura.isBlank()) {
                    throw IllegalStateException("APERTURA PENDIENTE: La sede no tiene las 4 series fiscales completas (B, F, BC, FC). Configura las series en Sedes.")
                }

                val serie = if (tipoComprobante == "FACTURA") serieFactura else serieBoleta
                val campoContador = if (tipoComprobante == "FACTURA") "ultimaFactura" else "ultimaBoleta"

                val ultimoCorrelativo = if (contadorSnap.exists()) {
                    (contadorSnap.get(campoContador) as? Number)?.toLong() ?: 0L
                } else 0L
                val nuevoCorrelativo = ultimoCorrelativo + 1L
                val numeroCompleto = String.format(Locale.US, "%s-%06d", serie, nuevoCorrelativo)

                // ── 4. EVALUAR CADA PRODUCTO Y LÍNEA DE VENTA ──
                val itemsFinalesDeVenta = mutableListOf<ItemVenta>()
                val productosUpdates = mutableMapOf<String, Map<String, Any>>()
                val kardexPorProducto = mutableMapOf<String, MutableList<LoteConsumido>>()

                // Agrupamos las líneas de venta por producto para aplicar mutaciones acumulativas
                val itemsPorProducto = items.groupBy { it.productoId }

                for ((prodId, lineasCarrito) in itemsPorProducto) {
                    val prodSnap = productSnaps[prodId]
                        ?: throw IllegalStateException("No se pudo leer el producto $prodId en inventario.")
                    if (!prodSnap.exists()) {
                        throw IllegalStateException("El producto con ID '$prodId' no existe en el inventario.")
                    }

                    val molde = ProductoParser.parseToMolde(prodSnap)
                        ?: throw IllegalStateException("No se pudo procesar el producto con ID '$prodId'.")
                    if (!molde.activo) {
                        throw IllegalStateException("El producto '${molde.nombre}' está inactivo y no se puede vender.")
                    }

                    // Mapa de trabajo mutable para los lotes de este producto
                    @Suppress("UNCHECKED_CAST")
                    val lotesDeTrabajo = (prodSnap.get("lotes") as? Map<*, *>)?.mapNotNull { (k, v) ->
                        if (v is Map<*, *>) {
                            val c = (v["cantidad"] as? Number)?.toDouble() ?: 0.0
                            val cb = (v["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                            if (c < 0.001 && cb < 0.001) null
                            else k.toString() to (v as Map<String, Any>).toMutableMap()
                        } else null
                    }?.toMap(mutableMapOf()) ?: mutableMapOf<String, MutableMap<String, Any>>()

                    val lotesConsumidosTotalesProducto = mutableListOf<LoteConsumido>()

                    for (item in lineasCarrito) {
                        // Resolución de presentación (con cálculo de precio vivo y unidad coherente si es descontinuada)
                        val pres = if (item.presentacionId.startsWith("descontinuada_")) {
                            val cant = item.presentacionId.removePrefix("descontinuada_").toIntOrNull() ?: 1
                            val precioBaseUnitario = (molde.presentaciones.minByOrNull { it.cantidad } ?: molde.presentaciones.firstOrNull())?.let {
                                if (it.cantidad > 0) it.precioventa / it.cantidad else it.precioventa
                            } ?: 0.0
                            val precioVivoDescontinuada = redondear2(precioBaseUnitario * cant)
                            PresentacionProducto(
                                presentacionId = item.presentacionId,
                                nombre = item.presentacionNombre,
                                cantidad = cant.toDouble(),
                                unidadMedida = molde.contenidoUnidad.ifBlank { molde.empaque.ifBlank { "unidad" } },
                                precioventa = precioVivoDescontinuada
                            )
                        } else {
                            molde.presentaciones.firstOrNull { it.presentacionId == item.presentacionId }
                                ?: throw IllegalStateException("La presentación '${item.presentacionNombre}' de '${molde.nombre}' ya no existe.")
                        }

                        // Revalidación de precio vivo (Regla 5: tolerancia 0.005)
                        val precioVivo = pres.precioventa
                        if (kotlin.math.abs(precioVivo - item.precioUnitario) > 0.005) {
                            throw IllegalStateException("El precio de ${molde.nombre} cambió, revisa el carrito.")
                        }

                        // Revalidación de receta médica
                        if (molde.requiereReceta && !confirmoReceta) {
                            throw IllegalStateException("El producto '${molde.nombre}' requiere receta médica.")
                        }

                        // Reconstrucción de molde de trabajo con el estado vivo de lotes (Regla 6)
                        val lotesMoldeTrabajo = lotesDeTrabajo.mapValues { (k, v) ->
                            val cantLote = ((v["cantidad"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
                            val costoU = (v["costoCompraUnitario"] as? Number)?.toDouble()
                                ?: (v["costoUnitario"] as? Number)?.toDouble()
                                ?: (v["costoUnitarioReal"] as? Number)?.toDouble()
                                ?: (v["costo"] as? Number)?.toDouble()
                                ?: (if (molde.precioCompra > 0.0) molde.precioCompra else 0.0)
                            val costoComp = (v["costoUltimoIngreso"] as? Number)?.toDouble()
                                ?: (v["costoCompra"] as? Number)?.toDouble()
                                ?: (v["costoTotal"] as? Number)?.toDouble()
                                ?: (if (costoU > 0.0 && cantLote > 0.0) costoU * cantLote else 0.0)
                            LoteProducto(
                                numero = v["numero"] as? String ?: k,
                                vencimiento = v["vencimiento"] as? String ?: "",
                                cantidad = cantLote,
                                cantidadBloqueada = (v["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0,
                                proveedorNombre = (v["proveedor"] as? String) ?: (v["proveedorNombre"] as? String) ?: "",
                                proveedorId = v["proveedorId"] as? String ?: "",
                                nroFactura = (v["factura"] as? String) ?: (v["nroFactura"] as? String) ?: "",
                                costoUltimoIngreso = costoComp,
                                costoCompraUnitario = costoU,
                                fecha = v["fecha"] as? String ?: "",
                                loteId = v["loteId"] as? String ?: FechaVencimientoHelper.llaveLote(v["numero"] as? String ?: k),
                                noValorizado = v["noValorizado"] == true,
                                ventasRegistradas = (v["ventasRegistradas"] as? Number)?.toDouble() ?: 0.0
                            )
                        }
                        val moldeTrabajo = molde.copy(
                            precioStock = molde.precioStock.copy(),
                            productoBase = molde.productoBase.copy(),
                            loteInfo = molde.loteInfo.copy(lotes = lotesMoldeTrabajo)
                        )

                        // Escalamiento de presentación para FEFO
                        val presEscalada = pres.copy(cantidad = pres.cantidad.coerceAtLeast(1.0) * item.cantidad)
                        val descuentoResult = UnidadVentaHelper.calcularDescuentoFEFO(moldeTrabajo, presEscalada)
                        if (descuentoResult.isFailure) {
                            throw IllegalStateException(descuentoResult.exceptionOrNull()?.message ?: "Stock insuficiente para '${molde.nombre}'.")
                        }

                        val descuentos = descuentoResult.getOrThrow()
                        val lotesConsumidosLinea = mutableListOf<LoteConsumido>()

                        for (d in descuentos) {
                            val entradaLote = buscarEntradaLote(lotesDeTrabajo, d.loteId, d.loteNumero)
                                ?: throw IllegalStateException("Lote '${d.loteNumero}' no encontrado en '${molde.nombre}'.")

                            val (loteKey, loteData) = entradaLote
                            val cantActual = (loteData["cantidad"] as? Number)?.toDouble() ?: 0.0
                            val cantBloqLote = (loteData["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                            // Costo y vencimiento se capturan ANTES de mutar: si el lote se agota y se
                            // borra, CostoRealLote ya no podría derivar costo desde costoCompra/total.
                            val vencLoteVenta = loteData["vencimiento"] as? String ?: ""
                            val costoCalculado = CostoRealLote.costoUnitario(loteData)
                            val costoUnitarioLote = redondear2(
                                if (costoCalculado > 0.0) costoCalculado else if (molde.precioCompra > 0.0) molde.precioCompra else 0.0
                            )
                            if (costoUnitarioLote <= 0.0 || loteData["noValorizado"] == true) {
                                throw IllegalStateException("El lote '${d.loteNumero}' de '${molde.nombre}' no tiene costo registrado (${SessionManager.monedaSimbolo.ifBlank { "S/" }} 0.00). Muestras o productos sin compra no se pueden vender por POS.")
                            }
                            val nuevaCant = (cantActual - d.cantidadADescontar).coerceAtLeast(0.0)

                            val ventasRegActual = (loteData["ventasRegistradas"] as? Number)?.toDouble() ?: 0.0
                            // Regla lote agotado: la caja vacía se bota, no se deja en 0 (cero falsedad).
                            // La historia queda en venta.items.lotesConsumidos + kardex SALIDA_VENTA.
                            if (nuevaCant < 0.001 && cantBloqLote < 0.001) {
                                lotesDeTrabajo.remove(loteKey)
                            } else {
                                loteData["cantidad"] = nuevaCant
                                loteData["ventasRegistradas"] = ventasRegActual + d.cantidadADescontar
                                lotesDeTrabajo[loteKey] = loteData
                            }

                            val lc = LoteConsumido(
                                loteId = d.loteId,
                                loteNumero = d.loteNumero,
                                vencimiento = vencLoteVenta,
                                cantidadFisica = d.cantidadADescontar,
                                costoUnitarioReal = costoUnitarioLote
                            )
                            lotesConsumidosLinea.add(lc)
                            lotesConsumidosTotalesProducto.add(lc)
                        }

                        val subtotalLinea = redondear2(item.precioUnitario * item.cantidad)
                        val costoTotalRealLinea = redondear2(lotesConsumidosLinea.sumOf { it.cantidadFisica * it.costoUnitarioReal })
                        itemsFinalesDeVenta.add(
                            item.copy(
                                lotesConsumidos = lotesConsumidosLinea,
                                subtotal = subtotalLinea,
                                cantidadDevuelta = 0,
                                costoTotalReal = costoTotalRealLinea
                            )
                        )
                    }

                    kardexPorProducto[prodId] = lotesConsumidosTotalesProducto

                    // Resumen de stock tras mutación de lotes
                    val (nuevoStockDisp, nuevoStockTotal, vencMasCercano) = FechaVencimientoHelper.resumenStockYFefo(lotesDeTrabajo)
                    val updatesProd = mutableMapOf<String, Any>(
                        "lotes" to lotesDeTrabajo,
                        "stock" to nuevoStockDisp,
                        "stockTotal" to nuevoStockTotal,
                        "vencimientoMasCercano" to vencMasCercano,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                    // Demanda real: el consumo físico de esta venta se suma al día
                    // comercial de la ficha, en la MISMA transacción que descuenta el
                    // stock. Es la verdad con la que la tabla mide autonomía y sugiere
                    // reposición, sin abrir el Kardex de cada producto.
                    val consumoNuevo = RotacionStockHelper.registrarConsumo(
                        mapaConsumo = prodSnap.get(RotacionStockHelper.CAMPO_CONSUMO_POR_DIA) as? Map<*, *>,
                        ahoraMs = ahoraMs,
                        cantidadFisica = lotesConsumidosTotalesProducto.sumOf { it.cantidadFisica }
                    )
                    if (consumoNuevo != null) {
                        updatesProd[RotacionStockHelper.CAMPO_CONSUMO_POR_DIA] = consumoNuevo
                    }
                    ActividadProductoHelper.aplicarMarcaActividad(updatesProd)

                    // Regla 8: Si lote prioritario quedó en < 0.001, limpiar prioridad
                    val prioId = molde.lotePrioritarioId.trim()
                    if (prioId.isNotBlank()) {
                        val prioEntrada = buscarEntradaLote(lotesDeTrabajo, prioId, prioId)
                        val cantPrio = (prioEntrada?.second?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                        if (cantPrio < 0.001) {
                            updatesProd["lotePrioritarioId"] = ""
                            updatesProd["lotePrioritarioPor"] = ""
                            updatesProd["lotePrioritarioPorRol"] = ""
                        }
                    }

                    productosUpdates[prodId] = updatesProd
                }

                // ── 5. TODAS LAS ESCRITURAS (Regla 1) ──

                // 5.1 Actualizar productos en inventario
                for ((prodId, updates) in productosUpdates) {
                    tx.update(FarmadonPaths.inventario(db, farmaciaId, sucursalId).document(prodId), updates)
                }

                // 5.2 Escribir Kardex por cada producto y presentación vendida
                for ((prodId, lotesCons) in kardexPorProducto) {
                    val itemsProd = itemsFinalesDeVenta.filter { it.productoId == prodId }
                    val itemsAgrupadosPorPres = itemsProd.groupBy { it.presentacionId }
                    val hayMultiplesPresentaciones = itemsAgrupadosPorPres.size > 1

                    for ((presId, groupItems) in itemsAgrupadosPorPres) {
                        val sufijo = if (hayMultiplesPresentaciones) "_${presId.ifBlank { groupItems.first().empaque }}" else ""
                        val kardexRef = FarmadonPaths.movimientos(db, farmaciaId, sucursalId).document("venta_${ventaId}_${prodId}$sufijo")
                        val lotesConsGrupo = groupItems.flatMap { it.lotesConsumidos }
                        val totalDescontado = if (lotesConsGrupo.isNotEmpty()) lotesConsGrupo.sumOf { it.cantidadFisica } else lotesCons.sumOf { it.cantidadFisica }
                        val lotesResumen = if (lotesConsGrupo.isNotEmpty()) {
                            lotesConsGrupo.groupBy { it.loteNumero }.map { (num, list) -> "$num (${list.sumOf { it.cantidadFisica }})" }.joinToString(", ")
                        } else {
                            lotesCons.joinToString(", ") { "${it.loteNumero} (${it.cantidadFisica})" }
                        }
                        val cantComercial = groupItems.sumOf { it.cantidad }
                        val primerItem = groupItems.firstOrNull()
                        val primerNombre = primerItem?.nombreProducto ?: ""
                        val empaqueComercial = primerItem?.let { item ->
                            val pNom = item.presentacionNombre.trim()
                            val prodNom = item.nombreProducto.trim()
                            if (pNom.isNotBlank() && !pNom.equals(prodNom, ignoreCase = true)) {
                                pNom
                            } else {
                                item.empaque.ifBlank { "Unidad" }
                            }
                        } ?: ""
                        val cantidadRegistrar = if (cantComercial > 0) cantComercial.toDouble() else totalDescontado
                        val lotesListaGrupo = if (lotesConsGrupo.isNotEmpty()) {
                            lotesConsGrupo.map { it.loteNumero.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
                        } else {
                            lotesCons.map { it.loteNumero.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
                        }

                        val kardexData = mapOf(
                            "id" to kardexRef.id,
                            "tipo" to "SALIDA_VENTA",
                            "productoId" to prodId,
                            "productoNombre" to primerNombre,
                            "presentacionId" to presId,
                            "presentacionNombre" to empaqueComercial,
                            "empaque" to empaqueComercial,
                            "empaqueComercial" to empaqueComercial,
                            "cantidadTotal" to -totalDescontado,
                            "cantidadComercial" to -cantComercial.toDouble(),
                            "cantidad" to -cantidadRegistrar,
                            "loteNumero" to lotesResumen,
                            "lotesLista" to lotesListaGrupo,
                            "costoTotal" to groupItems.sumOf { it.costoTotalReal },
                            "precioVenta" to groupItems.sumOf { it.subtotal },
                            "referenciaNumero" to numeroCompleto,
                            "referenciaId" to ventaId,
                            "cajaSesionId" to sesionId,
                            "usuarioId" to SessionManager.idCajera,
                            "usuarioNombre" to SessionManager.nombreUsuario,
                            "usuarioEmail" to SessionManager.email,
                            "origen" to "VENTA_POS",
                            "motivo" to "Venta $numeroCompleto",
                            "notas" to "Venta $numeroCompleto · $cantComercial $empaqueComercial",
                            "fecha" to FieldValue.serverTimestamp(),
                            "fechaMs" to ahoraMs
                        )
                        tx.set(kardexRef, kardexData)
                    }
                }

                // 5.3 Incrementar correlativo de comprobante
                tx.set(contadorRef, mapOf(campoContador to nuevoCorrelativo), SetOptions.merge())

                // 5.4 Escribir documento de Venta completo
                val cId = cliente.clienteId.ifBlank { cliente.numeroDocumento.trim() }
                val ventaData = mapOf(
                    "id" to ventaId,
                    "numeroCompleto" to numeroCompleto,
                    "tipoComprobante" to tipoComprobante,
                    "serie" to serie,
                    "correlativo" to nuevoCorrelativo,
                    "clienteId" to cId,
                    "cliente" to mapOf(
                        "tipoDocumento" to cliente.tipoDocumento,
                        "numeroDocumento" to cliente.numeroDocumento,
                        "nombre" to cliente.nombre,
                        "clienteId" to cId
                    ),
                    "items" to itemsFinalesDeVenta.map { item ->
                        mapOf(
                            "productoId" to item.productoId,
                            "nombreProducto" to item.nombreProducto,
                            "empaque" to item.empaque,
                            "presentacionId" to item.presentacionId,
                            "presentacionNombre" to item.presentacionNombre,
                            "cantidad" to item.cantidad,
                            "precioUnitario" to redondear2(item.precioUnitario),
                            "subtotal" to redondear2(item.subtotal),
                            "requiereReceta" to item.requiereReceta,
                            "recetaVerificada" to item.recetaVerificada,
                            "cantidadDevuelta" to 0,
                            "costoTotalReal" to redondear2(item.costoTotalReal),
                            "unidadesPorPresentacion" to (if (item.unidadesPorPresentacion > 0.0) item.unidadesPorPresentacion else 1.0),
                            "lotesConsumidos" to item.lotesConsumidos.map { lc ->
                                mapOf(
                                    "loteId" to lc.loteId,
                                    "loteNumero" to lc.loteNumero,
                                    "vencimiento" to lc.vencimiento,
                                    "cantidadFisica" to lc.cantidadFisica,
                                    "costoUnitarioReal" to redondear2(lc.costoUnitarioReal)
                                )
                            }
                        )
                    },
                    "totalItems" to itemsFinalesDeVenta.sumOf { it.cantidad },
                    "costoTotalReal" to redondear2(itemsFinalesDeVenta.sumOf { it.costoTotalReal }),
                    "subtotal" to subtotalCalculado,
                    "descuento" to descuentoRedondeado,
                    "redondeo" to redondeoCalculado,
                    "total" to totalCalculado,
                    "pagos" to pagos.map { p ->
                        mapOf(
                            "tipoId" to p.tipoId,
                            "instanciaId" to p.instanciaId,
                            "nombreMetodo" to p.nombreMetodo,
                            "monto" to redondear2(p.monto),
                            "numeroOperacion" to p.numeroOperacion
                        )
                    },
                    "montoRecibido" to montoRecibido,
                    "vuelto" to vuelto,
                    "estado" to Venta.ESTADO_COMPLETADA,
                    "cajaSesionId" to sesionId,
                    "cajaId" to estadoCajaObj.cajaIdentificador,
                    "cajeroId" to SessionManager.idCajera,
                    "cajeroNombre" to SessionManager.nombreUsuario,
                    "fechaHoraMs" to ahoraMs,
                    "diaClave" to diaClave,
                    "estadoFiscal" to "PENDIENTE",
                    "moduloOrigen" to "POS",
                    "origenCambioId" to origenCambioId.trim(),
                    "origenCambioNumero" to origenCambioNumero.trim(),
                    "recetaVerificada" to (confirmoReceta && itemsFinalesDeVenta.any { it.requiereReceta }),
                    "recetaVerificadaPor" to recetaVerificadaPor.trim(),
                    "recetaVerificadaEnMs" to recetaVerificadaEnMs,
                    "sincronizadoServidorEnMs" to 0L,
                    // Moneda congelada al cobrar (multi-cliente): el papel usa esto.
                    "monedaSimbolo" to SessionManager.monedaSimbolo.ifBlank { "S/" },
                    "monedaCodigo" to SessionManager.monedaCodigo.ifBlank { "PEN" },
                    // Grupo fiscal congelado al cobrar: la venta histórica conserva
                    // país + versión + impuesto vigentes (ficha PUBLICADA o legado 0).
                    "paisIso" to SessionManager.paisIso,
                    "paisVersion" to SessionManager.paisVersion,
                    "impuestoCodigo" to SessionManager.impuestoCodigo,
                    "impuestoTasa" to SessionManager.impuestoTasa,
                    "impuestoIncluido" to SessionManager.impuestoIncluido,
                    "creadoEl" to FieldValue.serverTimestamp()
                )
                tx.set(ventaRef, ventaData)

                // 5.5 Registrar documento en la bandeja fiscal (FASE 12)
                val factDocRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(ventaId)
                val factDocData = mapOf(
                    "id" to ventaId,
                    "tipo" to tipoComprobante,
                    "serie" to serie,
                    "correlativo" to nuevoCorrelativo,
                    "numeroCompleto" to numeroCompleto,
                    "clienteTipoDoc" to cliente.tipoDocumento,
                    "clienteNumeroDoc" to cliente.numeroDocumento,
                    "clienteNombre" to cliente.nombre,
                    "ventaId" to ventaId,
                    "devolucionId" to "",
                    "sucursalId" to sucursalId,
                    "total" to totalCalculado,
                    "estadoEnvio" to FacturacionDocumento.ESTADO_PENDIENTE,
                    "fechaMs" to ahoraMs,
                    "motivo" to "",
                    "moduloOrigen" to "POS"
                )
                tx.set(factDocRef, factDocData)

                // 5.6 Actualizar puntero de caja (ventasPorMetodo y cantidadVentas)
                @Suppress("UNCHECKED_CAST")
                val ventasPorMetodo = (punteroSnap.get("ventasPorMetodo") as? Map<String, Any>)
                    ?.mapValues { (_, v) -> (v as? Number)?.toDouble() ?: 0.0 }
                    ?.toMutableMap() ?: mutableMapOf()

                var vueltoRestantePuntero = vuelto
                for (p in pagos) {
                    val montoNetoMetodo = if (p.tipoId == "EFECTIVO") {
                        val asignado = minOf(vueltoRestantePuntero, p.monto)
                        vueltoRestantePuntero = redondear2(vueltoRestantePuntero - asignado)
                        redondear2(p.monto - asignado)
                    } else redondear2(p.monto)
                    val actual = ventasPorMetodo[p.tipoId] ?: 0.0
                    ventasPorMetodo[p.tipoId] = redondear2(actual + montoNetoMetodo)
                }
                val cantVentasActual = (punteroSnap.get("cantidadVentas") as? Number)?.toInt() ?: 0
                tx.update(
                    pointerRef,
                    mapOf(
                        "ventasPorMetodo" to ventasPorMetodo,
                        "cantidadVentas" to cantVentasActual + 1
                    )
                )

                // 5.7 Registrar movimientos de caja individuales por cada método de pago (monto neto ingresado al cajón/cuenta)
                var vueltoRestanteMovs = vuelto
                pagos.forEachIndexed { index, p ->
                    val montoNetoMov = if (p.tipoId == "EFECTIVO") {
                        val asignado = minOf(vueltoRestanteMovs, p.monto)
                        vueltoRestanteMovs = redondear2(vueltoRestanteMovs - asignado)
                        redondear2(p.monto - asignado)
                    } else redondear2(p.monto)
                    if (montoNetoMov > 0.0) {
                        val movRef = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId).document("mov_${ventaId}_${p.tipoId}_${index}")
                        val movData = mapOf(
                            "id" to movRef.id,
                            "farmaciaId" to farmaciaId,
                            "sucursalId" to sucursalId,
                            "tipo" to MovimientoCaja.TIPO_VENTA,
                            "metodoTipo" to p.tipoId,
                            "metodoNombre" to p.nombreMetodo,
                            "monto" to montoNetoMov,
                            "motivo" to "Venta $numeroCompleto",
                            "referenciaId" to ventaId,
                            "referenciaNumero" to numeroCompleto,
                            "cajaSesionId" to sesionId,
                            "cajaId" to estadoCajaObj.cajaIdentificador,
                            "usuarioId" to SessionManager.idCajera,
                            "usuarioNombre" to SessionManager.nombreUsuario,
                            "numeroOperacion" to p.numeroOperacion.trim(),
                            "fechaMs" to ahoraMs,
                            "fecha" to FieldValue.serverTimestamp()
                        )
                        tx.set(movRef, movData)
                    }
                }


                ventaResult = Venta(
                    id = ventaId,
                    numeroCompleto = numeroCompleto,
                    tipoComprobante = tipoComprobante,
                    serie = serie,
                    correlativo = nuevoCorrelativo,
                    cliente = cliente,
                    items = itemsFinalesDeVenta,
                    totalItems = itemsFinalesDeVenta.sumOf { it.cantidad },
                    subtotal = subtotalCalculado,
                    descuento = descuentoRedondeado,
                    redondeo = redondeoCalculado,
                    total = totalCalculado,
                    pagos = pagos,
                    montoRecibido = montoRecibido,
                    vuelto = vuelto,
                    estado = Venta.ESTADO_COMPLETADA,
                    cajaSesionId = sesionId,
                    cajaId = estadoCajaObj.cajaIdentificador,
                    cajeroId = SessionManager.idCajera,
                    cajeroNombre = SessionManager.nombreUsuario,
                    fechaHoraMs = ahoraMs,
                    diaClave = diaClave,
                    estadoFiscal = "PENDIENTE",
                    moduloOrigen = "POS",
                    origenCambioId = origenCambioId.trim(),
                    origenCambioNumero = origenCambioNumero.trim(),
                    recetaVerificada = confirmoReceta && itemsFinalesDeVenta.any { it.requiereReceta },
                    recetaVerificadaPor = recetaVerificadaPor.trim(),
                    recetaVerificadaEnMs = recetaVerificadaEnMs,
                    monedaSimbolo = SessionManager.monedaSimbolo.ifBlank { "S/" },
                    monedaCodigo = SessionManager.monedaCodigo.ifBlank { "PEN" },
                    paisIso = SessionManager.paisIso,
                    paisVersion = SessionManager.paisVersion,
                    impuestoCodigo = SessionManager.impuestoCodigo,
                    impuestoTasa = SessionManager.impuestoTasa,
                    impuestoIncluido = SessionManager.impuestoIncluido
                )
            }.await()

            val resultadoFinal = ventaResult
                ?: return Result.failure(IllegalStateException("No se pudo completar la transacción de venta."))
            Result.success(resultadoFinal)
        } catch (e: Exception) {
            Log.e(TAG, "Error registrando venta: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Consulta si una venta ya fue grabada previamente por su ID de idempotencia.
     * Devuelve Result.success(null) si no existe, Result.success(venta) si existe,
     * y Result.failure si hubo error de lectura (para distinguir NoExiste de ErrorLectura).
     */
    suspend fun consultarVentaPorIdempotencia(rawIdem: String): Result<Venta?> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (rawIdem.isBlank()) return Result.success(null)
        val ventaId = if (rawIdem.startsWith("v_")) rawIdem else "v_$rawIdem"
        return try {
            val snap = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaId).get().await()
            if (snap.exists()) {
                Result.success(parseVenta(snap.id, snap.data))
            } else Result.success(null)
        } catch (e: Exception) {
            Log.e(TAG, "Error consultando venta previa por idempotencia: ${e.message}", e)
            Result.failure(e)
        }
    }

    // ───────────────────────────── FUNCIÓN 2: REGISTRAR DEVOLUCIÓN ─────────────────────────────

    /**
     * Registra una devolución total o parcial de venta:
     * Restituye el stock a los lotes originales proporcionales a lo consumido,
     * descuenta las ventasRegistradas, actualiza kardex, actualiza el puntero de caja,
     * emite el movimiento de caja de egreso y actualiza el estado de la venta.
     */
    suspend fun registrarDevolucion(
        ventaId: String,
        itemsADevolver: List<ItemDevolucionParam>,
        motivo: String,
        metodoReembolso: String = "EFECTIVO",
        idempotenciaId: String = "",
        ventaNuevaId: String = "",
        ventaNuevaNumero: String = ""
    ): Result<DevolucionVenta> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))

        if (ventaId.isBlank()) return Result.failure(IllegalArgumentException("ID de venta no válido."))
        if (itemsADevolver.isEmpty()) return Result.failure(IllegalArgumentException("Selecciona al menos un producto a devolver."))
        if (itemsADevolver.any { it.cantidad <= 0 }) return Result.failure(IllegalArgumentException("La cantidad a devolver debe ser mayor a 0."))
        if (itemsADevolver.any { !CondicionDevolucion.esValida(it.condicion) }) {
            return Result.failure(IllegalArgumentException("Cada producto debe marcar su condición física: apto, abierto, dañado o vencido."))
        }
        if (motivo.trim().length < 5) return Result.failure(IllegalArgumentException("El motivo de devolución debe tener al menos 5 caracteres."))
        if (metodoReembolso.isBlank()) return Result.failure(IllegalArgumentException("Elige el método de reembolso."))
        if (metodoReembolso.trim().uppercase() == "TARJETA_POS") {
            return Result.failure(IllegalArgumentException("No se puede emitir un reembolso directo a Tarjeta (POS). Las devoluciones con tarjeta deben procesarse a través del operador bancario o reembolsarse en efectivo o billetera digital."))
        }

        val rawIdem = idempotenciaId.trim().ifBlank { UUID.randomUUID().toString() }
        val devId = if (rawIdem.startsWith("dev_")) rawIdem else "dev_$rawIdem"

        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val devRef = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId).document(devId)
            val ventaRef = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaId)
            val pointerRef = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, SessionManager.idCajera)
            val contadorRef = FarmadonPaths.contadores(db, farmaciaId, sucursalId).document("ventas")

            val distinctProductIds = itemsADevolver.map { it.productoId }.distinct()

            var devolucionResult: DevolucionVenta? = null

            db.runTransaction { tx ->
                // ── 1. TODAS LAS LECTURAS ANTES DE CUALQUIER ESCRITURA (Regla 1) ──
                val devSnap = tx.get(devRef)
                if (devSnap.exists()) {
                    val existente = parseDevolucion(devSnap.id, devSnap.data)
                    if (existente != null) {
                        devolucionResult = existente
                        return@runTransaction
                    }
                }

                val ventaSnap = tx.get(ventaRef)
                if (!ventaSnap.exists()) {
                    throw IllegalStateException("La venta con ID '$ventaId' no existe.")
                }

                val punteroSnap = tx.get(pointerRef)
                val estadoCajaObj = CajaRepository.parseEstadoCaja(punteroSnap.data)
                com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja.exigirTurnoOperativo(
                    estadoCaja = estadoCajaObj,
                    accion = "procesar devoluciones",
                    cajeroIdEsperado = SessionManager.idCajera,
                    ahoraMs = ahoraMs
                )
                val sesionId = estadoCajaObj.sesionId

                val contadorSnap = tx.get(contadorRef)
                val sucursalRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
                val sucursalSnap = tx.get(sucursalRef)

                val metodosDocRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId).collection("catalogos").document("metodosPago")
                val metodosSnap = tx.get(metodosDocRef)

                val posConfigDocRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId).collection("catalogos").document("posConfig")
                val posConfigSnap = tx.get(posConfigDocRef)

                val productSnaps = distinctProductIds.associateWith { prodId ->
                    tx.get(FarmadonPaths.inventario(db, farmaciaId, sucursalId).document(prodId))
                }

                // ── 2. VALIDAR ÍTEMS DEVOLVIBLES, MÉTODO DE REEMBOLSO Y PLAZO (ÚLTIMA BARRERA) ──
                @Suppress("UNCHECKED_CAST")
                val instanciasMap = (metodosSnap.get("instancias") as? Map<String, Any?>) ?: emptyMap()
                val instanciasActivas = instanciasMap.values.filterIsInstance<Map<String, Any?>>().filter {
                    it["activa"] == true
                }
                if (instanciasActivas.isNotEmpty()) {
                    val instanciaMatch = instanciasActivas.firstOrNull { inst ->
                        val instId = inst["id"] as? String ?: ""
                        val instTipo = inst["tipoId"] as? String ?: ""
                        instId == metodoReembolso || instTipo == metodoReembolso
                    }
                    if (instanciaMatch == null) {
                        throw IllegalArgumentException("El método de reembolso '$metodoReembolso' no está activo para esta sede.")
                    }
                    val tipoEfectivo = (instanciaMatch["tipoId"] as? String ?: "").uppercase()
                    if (tipoEfectivo == "TARJETA_POS" || metodoReembolso.trim().uppercase() == "TARJETA_POS") {
                        throw IllegalArgumentException("No se puede emitir un reembolso directo a Tarjeta (POS). Las devoluciones con tarjeta deben procesarse a través del operador bancario o reembolsarse en efectivo o billetera digital.")
                    }
                } else {
                    if (metodoReembolso.trim().uppercase() == "TARJETA_POS") {
                        throw IllegalArgumentException("No se puede emitir un reembolso directo a Tarjeta (POS). Las devoluciones con tarjeta deben procesarse a través del operador bancario o reembolsarse en efectivo o billetera digital.")
                    }
                }

                val venta = parseVenta(ventaSnap.id, ventaSnap.data)
                    ?: throw IllegalStateException("Error al leer el documento de la venta '$ventaId'.")

                if (venta.estado == Venta.ESTADO_ANULADA) {
                    throw IllegalStateException("No se pueden registrar devoluciones sobre una venta anulada.")
                }

                // Validación de plazo en servidor (R1/R3/R17: última barrera)
                val posConfig = if (posConfigSnap.exists()) {
                    PosConfigRepository.mapearDocumentoAPosConfig(posConfigSnap.data, farmaciaId, sucursalId, existe = true)
                } else {
                    PosConfig(farmaciaId = farmaciaId, sucursalId = sucursalId, existeEnServidor = false)
                }
                val evalPlazo = ReglaPlazoDevolucion.evaluar(venta, posConfig.devolucion.plazoDias, ahoraMs)
                if (!evalPlazo.dentroDePlazo) {
                    throw IllegalArgumentException(evalPlazo.mensajeBloqueo ?: "La venta se encuentra fuera del plazo permitido para devoluciones.")
                }

                val factorDescuento = if (venta.subtotal > 0.0) (venta.total / venta.subtotal) else 1.0

                val itemsDevolucionDataList = mutableListOf<ItemDevolucion>()
                var montoReembolsoTotal = 0.0

                val updatedVentaItems = venta.items.map { it.copy() }.toMutableList()
                val productosUpdates = mutableMapOf<String, Map<String, Any>>()
                val kardexPorProducto = mutableMapOf<String, Double>()

                for (itemDevParam in itemsADevolver) {
                    val index = updatedVentaItems.indexOfFirst {
                        it.productoId == itemDevParam.productoId && it.presentacionId == itemDevParam.presentacionId
                    }
                    if (index == -1) {
                        throw IllegalStateException("El producto a devolver no pertenece a la venta original.")
                    }
                    val itemVenta = updatedVentaItems[index]
                    if (itemDevParam.cantidad > itemVenta.cantidadDevolvible) {
                        throw IllegalStateException("No se pueden devolver ${itemDevParam.cantidad} unidades de '${itemVenta.nombreProducto}'. Solo quedan ${itemVenta.cantidadDevolvible} disponibles para devolución.")
                    }

                    // Monto por ítem con descuento prorrateado justo y redondeado
                    val montoItem = redondear2(itemDevParam.cantidad * itemVenta.precioUnitario * factorDescuento)
                    montoReembolsoTotal = redondear2(montoReembolsoTotal + montoItem)

                    // Proporción devuelta respecto al total vendido de este ítem (F1)
                    val proporcionItem = if (itemVenta.cantidad > 0) {
                        itemDevParam.cantidad.toDouble() / itemVenta.cantidad.toDouble()
                    } else 1.0
                    // Costo heredado directamente de los lotes consumidos en la venta original (F1)
                    val montoCostoItem = redondear2(
                        itemVenta.lotesConsumidos.sumOf { lc ->
                            (lc.cantidadFisica * proporcionItem) * lc.costoUnitarioReal
                        }
                    )
                    val costoUnitarioItem = if (itemDevParam.cantidad > 0) {
                        redondear2(montoCostoItem / itemDevParam.cantidad.toDouble())
                    } else 0.0

                    itemsDevolucionDataList.add(
                        ItemDevolucion(
                            productoId = itemVenta.productoId,
                            nombreProducto = itemVenta.nombreProducto,
                            presentacionId = itemVenta.presentacionId,
                            presentacionNombre = itemVenta.presentacionNombre,
                            cantidad = itemDevParam.cantidad,
                            precioUnitario = redondear2(itemVenta.precioUnitario),
                            monto = montoItem,
                            costoUnitarioReal = costoUnitarioItem,
                            montoCosto = montoCostoItem,
                            condicion = itemDevParam.condicion
                        )
                    )

                    // Actualizar cantidad devuelta en la línea de venta
                    updatedVentaItems[index] = itemVenta.copy(
                        cantidadDevuelta = itemVenta.cantidadDevuelta + itemDevParam.cantidad
                    )
                }

                // Si la devolución es completa (todos los ítems de la venta quedan totalmente devueltos),
                // el reembolso total debe cuadrar exactamente con venta.total (absorbiendo diferencias de redondeo).
                val esDevolucionTotal = updatedVentaItems.all { it.cantidadDevolvible == 0 }
                if (esDevolucionTotal && itemsDevolucionDataList.isNotEmpty()) {
                    val diferencia = redondear2(venta.total - montoReembolsoTotal)
                    if (diferencia != 0.0 && kotlin.math.abs(diferencia) <= 0.10) {
                        val ultimoIndex = itemsDevolucionDataList.lastIndex
                        val ultimoItem = itemsDevolucionDataList[ultimoIndex]
                        itemsDevolucionDataList[ultimoIndex] = ultimoItem.copy(
                            monto = redondear2(ultimoItem.monto + diferencia)
                        )
                        montoReembolsoTotal = venta.total
                    }
                }

                // Correlativo atómico de Nota de Crédito (Series por sucursal - FASE F0)
                // SUNAT UBL 2.1: Boleta -> serieNotaCreditoBoleta (BCxx) / Factura -> serieNotaCreditoFactura (FCxx)
                val esFactura = venta.tipoComprobante.equals("FACTURA", ignoreCase = true) || venta.serie.startsWith("F", ignoreCase = true)
                val serieNC = if (esFactura) {
                    sucursalSnap.getString("serieNotaCreditoFactura")?.trim().orEmpty()
                } else {
                    sucursalSnap.getString("serieNotaCreditoBoleta")?.trim().orEmpty()
                }
                if (serieNC.isBlank()) {
                    throw IllegalStateException("La sede no tiene serie de Nota de Crédito asignada. Configura Facturación Electrónica desde la Sede Principal.")
                }

                val campoContadorNC = if (esFactura) "ultimaNcFactura" else "ultimaNcBoleta"
                val ultimoCorrelativoNC = if (contadorSnap.exists()) {
                    (contadorSnap.get(campoContadorNC) as? Number)?.toLong()
                        ?: (contadorSnap.get("ultimaNotaCredito") as? Number)?.toLong()
                        ?: 0L
                } else 0L
                val nuevoCorrelativoNC = ultimoCorrelativoNC + 1L
                val numeroNC = String.format(Locale.US, "%s-%06d", serieNC, nuevoCorrelativoNC)

                // ── 3. RESTITUCIÓN SELECTIVA POR CONDICIÓN FÍSICA ──
                // Solo lo APTO vuelve al lote vendible. Lo abierto/dañado/vencido
                // NO toca el mapa de lotes (ni suma ni recrea): deja rastro de
                // merma con NC + condición. El dinero es idéntico en ambos casos.
                // Si el documento del producto ya no existe, el reembolso SIGUE:
                // solo se salta el stock y queda avisado (verdad visible).
                val itemsDevueltosPorProducto = itemsADevolver.groupBy { it.productoId }
                val mermasPorProducto = mutableMapOf<String, MutableList<Map<String, Any>>>()
                val productosSinRestitucion = mutableListOf<String>()

                fun registrarMerma(
                    prodId: String,
                    loteNumero: String,
                    vencimiento: String,
                    cantidadFisica: Double,
                    costoUnitarioReal: Double,
                    condicion: String
                ) {
                    if (cantidadFisica <= 0.0) return
                    mermasPorProducto.getOrPut(prodId) { mutableListOf() }.add(
                        mapOf(
                            "loteNumero" to loteNumero,
                            "vencimiento" to vencimiento,
                            "cantidadFisica" to cantidadFisica,
                            "costoUnitarioReal" to costoUnitarioReal,
                            "condicion" to condicion
                        )
                    )
                }

                for ((prodId, paramsProducto) in itemsDevueltosPorProducto) {
                    val prodSnap = productSnaps[prodId]
                    val nombreProd = venta.items.firstOrNull { it.productoId == prodId }?.nombreProducto.orEmpty()
                    if (prodSnap == null || !prodSnap.exists()) {
                        // Sin documento no hay lote que tocar, pero el dinero se
                        // devuelve igual. Lo no apto deja igual su rastro de merma.
                        if (nombreProd.isNotBlank() && !productosSinRestitucion.contains(nombreProd)) {
                            productosSinRestitucion.add(nombreProd)
                        }
                        for (param in paramsProducto) {
                            val itemVentaOriginal = venta.items.firstOrNull {
                                it.productoId == param.productoId && it.presentacionId == param.presentacionId
                            } ?: continue
                            val proporcion = if (itemVentaOriginal.cantidad > 0) {
                                param.cantidad.toDouble() / itemVentaOriginal.cantidad.toDouble()
                            } else 1.0
                            if (!CondicionDevolucion.esAptaParaReventa(param.condicion)) {
                                for (lc in itemVentaOriginal.lotesConsumidos) {
                                    val costoU = lc.costoUnitarioReal
                                    registrarMerma(
                                        prodId, lc.loteNumero, lc.vencimiento,
                                        lc.cantidadFisica * proporcion, costoU, param.condicion
                                    )
                                }
                            }
                        }
                        continue
                    }

                    @Suppress("UNCHECKED_CAST")
                    val lotesDeTrabajo = (prodSnap.get("lotes") as? Map<*, *>)?.mapNotNull { (k, v) ->
                        if (v is Map<*, *>) k.toString() to (v as Map<String, Any>).toMutableMap() else null
                    }?.toMap(mutableMapOf()) ?: mutableMapOf<String, MutableMap<String, Any>>()

                    var totalFisicoDevueltoProd = 0.0

                    for (param in paramsProducto) {
                        val itemVentaOriginal = venta.items.first {
                            it.productoId == param.productoId && it.presentacionId == param.presentacionId
                        }
                        val proporcion = if (itemVentaOriginal.cantidad > 0) {
                            param.cantidad.toDouble() / itemVentaOriginal.cantidad.toDouble()
                        } else 1.0
                        val esApta = CondicionDevolucion.esAptaParaReventa(param.condicion)

                        for (lc in itemVentaOriginal.lotesConsumidos) {
                            val cantARestituir = lc.cantidadFisica * proporcion
                            if (cantARestituir <= 0.0) continue
                            totalFisicoDevueltoProd += cantARestituir
                            if (!esApta) {
                                registrarMerma(
                                    prodId, lc.loteNumero, lc.vencimiento,
                                    cantARestituir, lc.costoUnitarioReal, param.condicion
                                )
                                continue
                            }

                            val entrada = buscarEntradaLote(lotesDeTrabajo, lc.loteId, lc.loteNumero)
                            if (entrada != null) {
                                val (loteKey, loteData) = entrada
                                val cantActual = (loteData["cantidad"] as? Number)?.toDouble() ?: 0.0
                                loteData["cantidad"] = cantActual + cantARestituir

                                val vReg = (loteData["ventasRegistradas"] as? Number)?.toDouble() ?: 0.0
                                loteData["ventasRegistradas"] = (vReg - cantARestituir).coerceAtLeast(0.0)

                                lotesDeTrabajo[loteKey] = loteData
                            } else {
                                // Recreación mínima del lote original HEREDANDO SU COSTO:
                                // sin costo el lote renace invendible y rompe la próxima venta.
                                val nuevaKey = lc.loteId.ifBlank { FechaVencimientoHelper.llaveLote(lc.loteNumero) }
                                lotesDeTrabajo[nuevaKey] = mutableMapOf(
                                    "numero" to lc.loteNumero,
                                    "loteId" to nuevaKey,
                                    "vencimiento" to lc.vencimiento,
                                    "cantidad" to cantARestituir,
                                    "ventasRegistradas" to 0.0,
                                    "costoCompraUnitario" to lc.costoUnitarioReal,
                                    "costoUltimoIngreso" to redondear2(lc.costoUnitarioReal * cantARestituir),
                                    "fecha" to formatoDiaClave().format(Date(ahoraMs)),
                                    "fechaMs" to ahoraMs
                                )
                            }
                        }
                    }

                    kardexPorProducto[prodId] = totalFisicoDevueltoProd

                    val (nuevoStockDisp, nuevoStockTotal, vencMasCercano) = FechaVencimientoHelper.resumenStockYFefo(lotesDeTrabajo)
                    val updatesProd = mutableMapOf<String, Any>(
                        "lotes" to lotesDeTrabajo,
                        "stock" to nuevoStockDisp,
                        "stockTotal" to nuevoStockTotal,
                        "vencimientoMasCercano" to vencMasCercano,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                    ActividadProductoHelper.aplicarMarcaActividad(updatesProd)
                    productosUpdates[prodId] = updatesProd
                }

                // ── 4. TODAS LAS ESCRITURAS (Regla 1) ──

                // 4.1 Actualizar stock de productos
                for ((prodId, updates) in productosUpdates) {
                    tx.update(FarmadonPaths.inventario(db, farmaciaId, sucursalId).document(prodId), updates)
                }

                // 4.2 Escribir Kardex de entrada por devolución (con motivo y notas consistentes)
                for ((prodId, cantFisica) in kardexPorProducto) {
                    val itemsProd = itemsDevolucionDataList.filter { it.productoId == prodId }
                    val itemsAgrupadosPorPres = itemsProd.groupBy { it.presentacionNombre }
                    val hayMultiplesPresentaciones = itemsAgrupadosPorPres.size > 1

                    for ((presNombre, groupItems) in itemsAgrupadosPorPres) {
                        val primerItem = groupItems.firstOrNull()
                        val nomProd = primerItem?.nombreProducto ?: ""
                        val cantComercial = groupItems.sumOf { it.cantidad }
                        val empaqueComercial = if (presNombre.isNotBlank() && !presNombre.equals(nomProd, ignoreCase = true)) {
                            presNombre
                        } else {
                            venta.items.firstOrNull { it.productoId == prodId }?.empaque?.ifBlank { "Unidad" } ?: "Unidad"
                        }
                        val cantComercialTotalProd = itemsProd.sumOf { it.cantidad }.coerceAtLeast(1)
                        val totalFisicaGrupo = redondear2(cantFisica * (cantComercial.toDouble() / cantComercialTotalProd))
                        val cantidadRegistrar = if (cantComercial > 0) cantComercial.toDouble() else totalFisicaGrupo
                        val sufijo = if (hayMultiplesPresentaciones) "_${empaqueComercial.replace(Regex("[^a-zA-Z0-9_-]"), "_")}" else ""
                        val kardexRef = FarmadonPaths.movimientos(db, farmaciaId, sucursalId).document("dev_${devId}_${prodId}$sufijo")

                        val kardexData = mapOf(
                            "id" to kardexRef.id,
                            "tipo" to "ENTRADA_DEVOLUCION",
                            "productoId" to prodId,
                            "productoNombre" to nomProd,
                            "presentacionNombre" to empaqueComercial,
                            "empaque" to empaqueComercial,
                            "empaqueComercial" to empaqueComercial,
                            "cantidadTotal" to totalFisicaGrupo,
                            "cantidadComercial" to cantComercial.toDouble(),
                            "cantidad" to cantidadRegistrar,
                            "referenciaNumero" to "$numeroNC (${venta.numeroCompleto})",
                            "referenciaId" to devId,
                            "ventaId" to ventaId,
                            "ventaNumero" to venta.numeroCompleto,
                            "cajaSesionId" to sesionId,
                            "usuarioId" to SessionManager.idCajera,
                            "usuarioNombre" to SessionManager.nombreUsuario,
                            "usuarioEmail" to SessionManager.email,
                            "origen" to "DEVOLUCION_POS",
                            "motivo" to "Devolución $motivo (${venta.numeroCompleto})",
                            "notas" to "NC $numeroNC de ${venta.numeroCompleto}: $cantComercial $empaqueComercial · $motivo",
                            "fecha" to FieldValue.serverTimestamp(),
                            "fechaMs" to ahoraMs
                        )
                        tx.set(kardexRef, kardexData)
                    }
                }

                // 4.2b Kardex de merma por devolución NO apta: no mueve stock vendible
                // (ya se excluyó arriba), deja rastro valorizado con NC + condición.
                // Aparece en la pestaña Mermas (tipo contiene MERMA).
                val etiquetasCondicion = CondicionDevolucion.etiquetas()
                for ((prodId, entradas) in mermasPorProducto) {
                    val totalMermaFisica = redondear2(entradas.sumOf { (it["cantidadFisica"] as? Double) ?: 0.0 })
                    if (totalMermaFisica <= 0.0) continue
                    val costoMerma = redondear2(entradas.sumOf {
                        ((it["cantidadFisica"] as? Double) ?: 0.0) * ((it["costoUnitarioReal"] as? Double) ?: 0.0)
                    })
                    val itemsProdMerma = itemsDevolucionDataList.filter { it.productoId == prodId && !CondicionDevolucion.esAptaParaReventa(it.condicion) }
                    val cantComercialMerma = itemsProdMerma.sumOf { it.cantidad }
                    val primerItemMerma = itemsProdMerma.firstOrNull() ?: itemsDevolucionDataList.firstOrNull { it.productoId == prodId }
                    val nomProd = primerItemMerma?.nombreProducto ?: ""
                    val empaqueMerma = primerItemMerma?.presentacionNombre?.ifBlank {
                        venta.items.firstOrNull { it.productoId == prodId }?.empaque ?: ""
                    } ?: ""
                    val cantRegistrarMerma = if (cantComercialMerma > 0) cantComercialMerma.toDouble() else totalMermaFisica

                    val conds = entradas.mapNotNull { etiquetasCondicion[it["condicion"] as? String] }.distinct()
                    val lotesRef = entradas.mapNotNull { it["loteNumero"] as? String }.filter { it.isNotBlank() }.distinct()
                    val kardexMermaRef = FarmadonPaths.movimientos(db, farmaciaId, sucursalId).document("merma_${devId}_${prodId}")
                    tx.set(
                        kardexMermaRef,
                        mapOf(
                            "id" to kardexMermaRef.id,
                            "tipo" to "SALIDA_AJUSTE_MERMA",
                            "productoId" to prodId,
                            "productoNombre" to nomProd,
                            "empaque" to empaqueMerma,
                            "empaqueComercial" to empaqueMerma,
                            "cantidadTotal" to -totalMermaFisica,
                            "cantidadComercial" to -cantRegistrarMerma,
                            "cantidad" to -cantRegistrarMerma,
                            "costoTotal" to costoMerma,
                            "loteNumero" to lotesRef.joinToString(", "),
                            "referenciaNumero" to "$numeroNC (${venta.numeroCompleto})",
                            "referenciaId" to devId,
                            "cajaSesionId" to sesionId,
                            "usuarioId" to SessionManager.idCajera,
                            "usuarioNombre" to SessionManager.nombreUsuario,
                            "usuarioEmail" to SessionManager.email,
                            "origen" to "DEVOLUCION_POS",
                            "motivo" to "Merma por devolución $numeroNC (${conds.joinToString(", ")})",
                            "notas" to "NC $numeroNC de ${venta.numeroCompleto}: ${conds.joinToString(", ")} · $cantRegistrarMerma $empaqueMerma descartado",
                            "fecha" to FieldValue.serverTimestamp(),
                            "fechaMs" to ahoraMs
                        )
                    )
                    if (!productosUpdates.containsKey(prodId)) {
                        tx.update(FarmadonPaths.inventario(db, farmaciaId, sucursalId).document(prodId), ActividadProductoHelper.marcaActividadMap())
                    }
                }

                // 4.3 Incrementar correlativo de Nota de Crédito según tipo
                tx.set(contadorRef, mapOf(campoContadorNC to nuevoCorrelativoNC), SetOptions.merge())

                // 4.4 Escribir documento de Devolución
                val diaClave = formatoDiaClave().format(Date(ahoraMs))
                val costoTotalDevuelto = redondear2(itemsDevolucionDataList.sumOf { it.montoCosto })
                val devData = mapOf(
                    "id" to devId,
                    "ventaId" to venta.id,
                    "numeroVenta" to venta.numeroCompleto,
                    "tipoDocumento" to "NOTA_CREDITO",
                    "serie" to serieNC,
                    "correlativo" to nuevoCorrelativoNC,
                    "numeroCompleto" to numeroNC,
                    "estadoFiscal" to "PENDIENTE",
                    "items" to itemsDevolucionDataList.map {
                        mapOf(
                            "productoId" to it.productoId,
                            "nombreProducto" to it.nombreProducto,
                            "presentacionId" to it.presentacionId,
                            "presentacionNombre" to it.presentacionNombre,
                            "cantidad" to it.cantidad,
                            "precioUnitario" to it.precioUnitario,
                            "monto" to it.monto,
                            "costoUnitarioReal" to redondear2(it.costoUnitarioReal),
                            "montoCosto" to redondear2(it.montoCosto),
                            "condicion" to it.condicion
                        )
                    },
                    "montoReembolso" to montoReembolsoTotal,
                    "costoTotalDevuelto" to costoTotalDevuelto,
                    "metodoReembolso" to metodoReembolso,
                    "ventaCajaSesionId" to venta.cajaSesionId,
                    "ventaCajeroId" to venta.cajeroId,
                    "ventaCajeroNombre" to venta.cajeroNombre,
                    "ventaNuevaId" to ventaNuevaId.trim(),
                    "ventaNuevaNumero" to ventaNuevaNumero.trim(),
                    "productosSinRestitucion" to productosSinRestitucion,
                    "motivo" to motivo.trim(),
                    "usuarioId" to SessionManager.idCajera,
                    "usuarioNombre" to SessionManager.nombreUsuario,
                    "cajaSesionId" to sesionId,
                    "cajaId" to estadoCajaObj.cajaIdentificador,
                    "fechaMs" to ahoraMs,
                    "diaClave" to diaClave,
                    "creadoEl" to FieldValue.serverTimestamp()
                )
                tx.set(devRef, devData)

                // 4.5 Registrar en la bandeja fiscal (FASE 12)
                val factNCId = "nc_$devId"
                val factNCRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(factNCId)
                val factNCData = mapOf(
                    "id" to factNCId,
                    "tipo" to "NOTA_CREDITO",
                    "serie" to serieNC,
                    "correlativo" to nuevoCorrelativoNC,
                    "numeroCompleto" to numeroNC,
                    "clienteTipoDoc" to venta.cliente.tipoDocumento,
                    "clienteNumeroDoc" to venta.cliente.numeroDocumento,
                    "clienteNombre" to venta.cliente.nombre,
                    "ventaId" to venta.id,
                    "devolucionId" to devId,
                    "sucursalId" to sucursalId,
                    "total" to montoReembolsoTotal,
                    "estadoEnvio" to FacturacionDocumento.ESTADO_PENDIENTE,
                    "fechaMs" to ahoraMs,
                    "motivo" to motivo.trim(),
                    "moduloOrigen" to "POS"
                )
                tx.set(factNCRef, factNCData)

                // 4.6 Actualizar la Venta con las nuevas cantidades devueltas y estado
                val nuevoEstadoVenta = if (updatedVentaItems.all { it.cantidadDevolvible == 0 }) {
                    Venta.ESTADO_DEVOLUCION_TOTAL
                } else {
                    Venta.ESTADO_DEVOLUCION_PARCIAL
                }

                val rawItems = ventaSnap.data?.get("items") as? List<*>
                val updatedItemsData = com.app.administradorfarmadon.ventas.compartido.logica.FusionItemsVenta.actualizarCantidadDevuelta(
                    rawItems,
                    updatedVentaItems
                )
                tx.update(
                    ventaRef,
                    mapOf(
                        "items" to updatedItemsData,
                        "estado" to nuevoEstadoVenta,
                        "devolucionMotivo" to motivo.trim(),
                        "devolucionPorId" to SessionManager.idCajera,
                        "devolucionPorNombre" to SessionManager.nombreUsuario,
                        "devolucionEnMs" to ahoraMs,
                        "devolucionNumeroNotaCredito" to numeroNC,
                        "devolucionMetodoReembolso" to metodoReembolso,
                        "devolucionTotalMonto" to montoReembolsoTotal,
                        "devolucionCostoTotal" to costoTotalDevuelto,
                        "devolucionId" to devId,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                // 4.7 Actualizar puntero de caja (ventasPorMetodo y devolucionesEfectivo)
                @Suppress("UNCHECKED_CAST")
                val ventasPorMetodo = (punteroSnap.get("ventasPorMetodo") as? Map<String, Any>)
                    ?.mapValues { (_, v) -> (v as? Number)?.toDouble() ?: 0.0 }
                    ?.toMutableMap() ?: mutableMapOf()

                if (metodoReembolso == "EFECTIVO") {
                    val fondoInicial = (punteroSnap.get("fondoInicial") as? Number)?.toDouble() ?: 0.0
                    val ingresos = (punteroSnap.get("ingresos") as? Number)?.toDouble() ?: 0.0
                    val retiros = (punteroSnap.get("retiros") as? Number)?.toDouble() ?: 0.0
                    val ventasEfectivo = ventasPorMetodo["EFECTIVO"] ?: 0.0
                    val efectivoEnCaja = redondear2(fondoInicial + ventasEfectivo + ingresos - retiros)
                    if (montoReembolsoTotal > efectivoEnCaja + 0.009) {
                        val dispStr = String.format(Locale.US, "%.2f", efectivoEnCaja)
                        val reqStr = String.format(Locale.US, "%.2f", montoReembolsoTotal)
                        val simDev = SessionManager.monedaSimbolo.ifBlank { "S/" }
                        throw IllegalStateException(
                            "Efectivo insuficiente en caja. El cajón cuenta con $simDev $dispStr y el reembolso requiere $simDev $reqStr. " +
                            "Realiza un ingreso de dinero en caja o elige otro método de reembolso."
                        )
                    }
                }

                val actualMetodo = ventasPorMetodo[metodoReembolso] ?: 0.0
                ventasPorMetodo[metodoReembolso] = redondear2(actualMetodo - montoReembolsoTotal)

                val devEfectivoActual = (punteroSnap.get("devolucionesEfectivo") as? Number)?.toDouble() ?: 0.0
                val nuevaDevEfectivo = if (metodoReembolso == "EFECTIVO") {
                    redondear2(devEfectivoActual + montoReembolsoTotal)
                } else devEfectivoActual

                val cantDevsActual = (punteroSnap.get("cantidadDevoluciones") as? Number)?.toInt() ?: 0
                tx.update(
                    pointerRef,
                    mapOf(
                        "ventasPorMetodo" to ventasPorMetodo,
                        "devolucionesEfectivo" to nuevaDevEfectivo,
                        "cantidadDevoluciones" to cantDevsActual + 1
                    )
                )

                // 4.8 Registrar movimiento de caja por devolución (monto negativo)
                val nombreMetodoReembolso = when (metodoReembolso) {
                    "EFECTIVO" -> "Efectivo"
                    "YAPE" -> "Yape"
                    "PLIN" -> "Plin"
                    "TRANSFERENCIA" -> "Transferencia"
                    "TARJETA_POS" -> "Tarjeta"
                    "CHEQUE" -> "Cheque"
                    else -> metodoReembolso
                }

                val movRef = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId).document("devolucion_${devId}")
                val movData = mapOf(
                    "id" to movRef.id,
                    "farmaciaId" to farmaciaId,
                    "sucursalId" to sucursalId,
                    "tipo" to MovimientoCaja.TIPO_DEVOLUCION,
                    "metodoTipo" to metodoReembolso,
                    "metodoNombre" to nombreMetodoReembolso,
                    "monto" to redondear2(-montoReembolsoTotal),
                    "motivo" to "Devolución $motivo (${venta.numeroCompleto})",
                    "referenciaId" to devId,
                    "referenciaNumero" to venta.numeroCompleto,
                    "cajaSesionId" to sesionId,
                    "cajaId" to estadoCajaObj.cajaIdentificador,
                    "usuarioId" to SessionManager.idCajera,
                    "usuarioNombre" to SessionManager.nombreUsuario,
                    "fechaMs" to ahoraMs,
                    "fecha" to FieldValue.serverTimestamp()
                )
                tx.set(movRef, movData)

                devolucionResult = DevolucionVenta(
                    id = devId,
                    ventaId = venta.id,
                    numeroVenta = venta.numeroCompleto,
                    tipoDocumento = "NOTA_CREDITO",
                    serie = serieNC,
                    correlativo = nuevoCorrelativoNC,
                    numeroCompleto = numeroNC,
                    estadoFiscal = "PENDIENTE",
                    items = itemsDevolucionDataList,
                    montoReembolso = montoReembolsoTotal,
                    metodoReembolso = metodoReembolso,
                    ventaCajaSesionId = venta.cajaSesionId,
                    ventaCajeroId = venta.cajeroId,
                    ventaCajeroNombre = venta.cajeroNombre,
                    ventaNuevaId = ventaNuevaId.trim(),
                    ventaNuevaNumero = ventaNuevaNumero.trim(),
                    productosSinRestitucion = productosSinRestitucion.toList(),
                    motivo = motivo.trim(),
                    usuarioId = SessionManager.idCajera,
                    usuarioNombre = SessionManager.nombreUsuario,
                    cajaSesionId = sesionId,
                    cajaId = estadoCajaObj.cajaIdentificador,
                    fechaMs = ahoraMs,
                    diaClave = diaClave,
                    costoTotalDevuelto = costoTotalDevuelto
                )
            }.await()

            val resultadoFinal = devolucionResult
                ?: return Result.failure(IllegalStateException("No se pudo completar la transacción de devolución."))
            Result.success(resultadoFinal)
        } catch (e: Exception) {
            Log.e(TAG, "Error registrando devolución: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Cambios cuya NC existe pero su boleta nueva aún no (app muerta entre
     * patas): para ofrecer "completar venta" al volver. Lista corta (0-1).
     */
    suspend fun consultarCambiosPendientes(): Result<List<DevolucionVenta>> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        return try {
            val snap = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId)
                .whereGreaterThan("ventaNuevaId", "").get().await()
            val pendientes = mutableListOf<DevolucionVenta>()
            for (doc in snap.documents) {
                val dev = parseDevolucion(doc.id, doc.data) ?: continue
                if (dev.ventaNuevaId.isBlank()) continue
                val ventaSnap = FarmadonPaths.ventas(db, farmaciaId, sucursalId)
                    .document(dev.ventaNuevaId).get().await()
                if (!ventaSnap.exists()) pendientes.add(dev)
            }
            Result.success(pendientes)
        } catch (e: Exception) {
            Log.e(TAG, "Error consultando cambios pendientes: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Limpia el vínculo de cambio cuando se descarta como reembolso simple:
     * la NC queda como devolución normal y deja de ofrecerse como pendiente.
     */
    suspend fun desvincularCambio(devolucionId: String): Result<Unit> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (devolucionId.isBlank()) return Result.failure(IllegalArgumentException("ID no válido."))
        return try {
            db.runTransaction { tx ->
                val devRef = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId).document(devolucionId)
                val devSnap = tx.get(devRef)
                if (!devSnap.exists()) {
                    throw IllegalStateException("La devolución no existe en el servidor.")
                }
                val ventaNuevaId = devSnap.getString("ventaNuevaId").orEmpty()
                val ventaNuevaNumero = devSnap.getString("ventaNuevaNumero").orEmpty()
                if (ventaNuevaId.isNotBlank()) {
                    val ventaRef = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaNuevaId)
                    val ventaSnap = tx.get(ventaRef)
                    if (ventaSnap.exists()) {
                        val numVenta = ventaNuevaNumero.ifBlank { ventaNuevaId }
                        throw IllegalStateException("El cambio ya fue completado: la venta $numVenta existe.")
                    }
                }
                tx.update(devRef, mapOf("ventaNuevaId" to "", "ventaNuevaNumero" to ""))
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error desvinculando cambio $devolucionId: ${e.message}", e)
            Result.failure(e)
        }
    }

    // ───────────────────────────── FUNCIÓN 2.1: ANULAR VENTA COMPLETA ─────────────────────────────

    /**
     * Anula una venta completada en una transacción atómica (FASE 12):
     * Restituye todo el stock a los lotes originales, descuenta ventasRegistradas,
     * escribe kardex ANULACION_VENTA, descuenta el puntero de caja aplicando regla de vuelto-neto,
     * registra movimiento de egreso ANULACION en caja_movimientos,
     * marca la venta como ANULADA con auditoría completa (quién, motivo, fecha),
     * y genera el documento fiscal pendiente (NOTA_CREDITO si era FACTURA, COMUNICACION_BAJA si era BOLETA).
     */
    suspend fun anularVenta(
        ventaId: String,
        motivo: String
    ): Result<Venta> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))

        val motivoLimpio = motivo.trim()
        if (ventaId.isBlank()) return Result.failure(IllegalArgumentException("ID de venta no válido."))
        if (!com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja.esMotivoAnulacionValido(motivoLimpio)) {
            return Result.failure(IllegalArgumentException("Elige el motivo de la anulación en la lista."))
        }

        // Regla de vigencia por sede
        val posConfig = posConfigRepo.obtener(sucursalId)
        if (!posConfig.estaVigente) {
            return Result.failure(
                IllegalStateException("APERTURA PENDIENTE: La sede no tiene reglas de POS guardadas en Firestore. Debe configurarse y guardarse en Configuración > Ventas/POS antes de operar.")
            )
        }

        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val ventaRef = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaId)
            val pointerRef = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, SessionManager.idCajera)
            val contadorRef = FarmadonPaths.contadores(db, farmaciaId, sucursalId).document("ventas")

            var ventaAnuladaResult: Venta? = null

            db.runTransaction { tx ->
                // ── 1. TODAS LAS LECTURAS ANTES DE CUALQUIER ESCRITURA (Regla 1) ──
                val ventaSnap = tx.get(ventaRef)
                if (!ventaSnap.exists()) {
                    throw IllegalStateException("La venta con ID '$ventaId' no existe.")
                }

                val venta = parseVenta(ventaSnap.id, ventaSnap.data)
                    ?: throw IllegalStateException("Error al leer el documento de la venta '$ventaId'.")

                if (venta.estado == Venta.ESTADO_ANULADA) {
                    // Idempotencia: ya estaba anulada
                    ventaAnuladaResult = venta
                    return@runTransaction
                }

                if (venta.estado != Venta.ESTADO_COMPLETADA) {
                    throw IllegalStateException("Esa venta ya tiene devoluciones registradas (${venta.estado}). No se puede anular.")
                }

                val cIdSesion = SessionManager.idCajera.trim()
                if (cIdSesion.isNotBlank() && venta.cajeroId.isNotBlank() && venta.cajeroId != cIdSesion) {
                    throw IllegalStateException(
                        "AISLAMIENTO DE CAJA: Esta venta pertenece a la caja del cajero '${venta.cajeroNombre.ifBlank { venta.cajeroId }}'. " +
                        "Solo el cajero titular puede anular las ventas de su propio turno."
                    )
                }

                val punteroSnap = tx.get(pointerRef)
                val estadoCajaObj = CajaRepository.parseEstadoCaja(punteroSnap.data)
                com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja.exigirTurnoOperativo(
                    estadoCaja = estadoCajaObj,
                    accion = "anular comprobantes de venta",
                    cajeroIdEsperado = SessionManager.idCajera,
                    ahoraMs = ahoraMs
                )
                val sesionId = estadoCajaObj.sesionId
                if (venta.cajaSesionId.isNotBlank() && venta.cajaSesionId != sesionId) {
                    val turnoCorto = if (venta.cajaSesionId.length > 6) venta.cajaSesionId.takeLast(6) else venta.cajaSesionId
                    throw IllegalStateException(
                        "Esta venta pertenece al turno de caja #$turnoCorto, el cual ya fue cerrado y arqueado. " +
                        "Para no alterar el balance del turno actual, debes procesar una Devolución (Nota de Crédito) desde la pestaña Devoluciones."
                    )
                }

                val contadorSnap = tx.get(contadorRef)
                val sucursalRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
                val sucursalSnap = tx.get(sucursalRef)

                val distinctProductIds = venta.items.map { it.productoId }.distinct()
                val productSnaps = distinctProductIds.associateWith { prodId ->
                    tx.get(FarmadonPaths.inventario(db, farmaciaId, sucursalId).document(prodId))
                }

                // ── 2. PREPARAR NOTA DE CRÉDITO (SI FACTURA) O COMUNICACIÓN DE BAJA (SI BOLETA) ──
                val esFactura = venta.tipoComprobante == "FACTURA" || venta.serie.startsWith("F", ignoreCase = true)
                val serieNCFactura = if (esFactura) {
                    val s = sucursalSnap.getString("serieNotaCreditoFactura")?.trim().orEmpty()
                    if (s.isBlank()) {
                        throw IllegalStateException("La sede no tiene serie de Nota de Crédito asignada. Configura Facturación Electrónica desde la Sede Principal.")
                    }
                    s
                } else ""

                val ultimoCorrelativoNC = if (contadorSnap.exists()) {
                    (contadorSnap.get("ultimaNcFactura") as? Number)?.toLong()
                        ?: (contadorSnap.get("ultimaNotaCredito") as? Number)?.toLong()
                        ?: 0L
                } else 0L
                val nuevoCorrelativoNC = if (esFactura) ultimoCorrelativoNC + 1L else ultimoCorrelativoNC
                val numeroNC = if (esFactura) String.format(Locale.US, "%s-%06d", serieNCFactura, nuevoCorrelativoNC) else ""

                // ── 3. RESTITUCIÓN DE STOCK A LOS LOTES ORIGINALES ──
                val productosUpdates = mutableMapOf<String, Map<String, Any>>()
                val kardexPorProducto = mutableMapOf<String, Double>()

                for (item in venta.items) {
                    val prodId = item.productoId
                    val prodSnap = productSnaps[prodId]
                    if (prodSnap == null || !prodSnap.exists()) {
                        // El dinero y el fisco se resuelven igual; solo se salta
                        // el stock de ese producto (verdad visible, no bloqueo).
                        Log.w(TAG, "Anulación sin restitución: '${item.nombreProducto}' ya no existe en inventario.")
                        continue
                    }

                    @Suppress("UNCHECKED_CAST")
                    val lotesDeTrabajo = (prodSnap.get("lotes") as? Map<*, *>)?.mapNotNull { (k, v) ->
                        if (v is Map<*, *>) k.toString() to (v as Map<String, Any>).toMutableMap() else null
                    }?.toMap(mutableMapOf()) ?: mutableMapOf<String, MutableMap<String, Any>>()

                    var totalFisicoItem = 0.0

                    for (lc in item.lotesConsumidos) {
                        val cantARestituir = lc.cantidadFisica
                        if (cantARestituir <= 0.0) continue
                        totalFisicoItem += cantARestituir

                        val entrada = buscarEntradaLote(lotesDeTrabajo, lc.loteId, lc.loteNumero)
                        if (entrada != null) {
                            val (loteKey, loteData) = entrada
                            val cantActual = (loteData["cantidad"] as? Number)?.toDouble() ?: 0.0
                            loteData["cantidad"] = cantActual + cantARestituir

                            val vReg = (loteData["ventasRegistradas"] as? Number)?.toDouble() ?: 0.0
                            loteData["ventasRegistradas"] = (vReg - cantARestituir).coerceAtLeast(0.0)

                            lotesDeTrabajo[loteKey] = loteData
                        } else {
                            val nuevaKey = lc.loteId.ifBlank { FechaVencimientoHelper.llaveLote(lc.loteNumero) }
                            lotesDeTrabajo[nuevaKey] = mutableMapOf(
                                "numero" to lc.loteNumero,
                                "loteId" to nuevaKey,
                                "vencimiento" to lc.vencimiento,
                                "cantidad" to cantARestituir,
                                "ventasRegistradas" to 0.0,
                                "costoCompraUnitario" to lc.costoUnitarioReal,
                                "costoUltimoIngreso" to redondear2(lc.costoUnitarioReal * cantARestituir),
                                "fecha" to formatoDiaClave().format(Date(ahoraMs)),
                                "fechaMs" to ahoraMs
                            )
                        }
                    }

                    kardexPorProducto[prodId] = (kardexPorProducto[prodId] ?: 0.0) + totalFisicoItem

                    val (nuevoStockDisp, nuevoStockTotal, vencMasCercano) = FechaVencimientoHelper.resumenStockYFefo(lotesDeTrabajo)
                    val updatesProd = mutableMapOf<String, Any>(
                        "lotes" to lotesDeTrabajo,
                        "stock" to nuevoStockDisp,
                        "stockTotal" to nuevoStockTotal,
                        "vencimientoMasCercano" to vencMasCercano,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                    ActividadProductoHelper.aplicarMarcaActividad(updatesProd)
                    productosUpdates[prodId] = updatesProd
                }

                // ── 4. TODAS LAS ESCRITURAS (Regla 1) ──

                // 4.1 Actualizar productos
                for ((prodId, updates) in productosUpdates) {
                    tx.update(FarmadonPaths.inventario(db, farmaciaId, sucursalId).document(prodId), updates)
                }

                // 4.2 Kardex de entrada por anulación de venta
                for ((prodId, cantFisica) in kardexPorProducto) {
                    val itemsProd = venta.items.filter { it.productoId == prodId }
                    val itemsAgrupadosPorPres = itemsProd.groupBy { it.presentacionId }
                    val hayMultiplesPresentaciones = itemsAgrupadosPorPres.size > 1

                    for ((presId, groupItems) in itemsAgrupadosPorPres) {
                        val primerItem = groupItems.firstOrNull()
                        val nomProd = primerItem?.nombreProducto ?: ""
                        val cantComercial = groupItems.sumOf { it.cantidad }
                        val empaqueComercial = primerItem?.let { item ->
                            val pNom = item.presentacionNombre.trim()
                            val prodNom = item.nombreProducto.trim()
                            if (pNom.isNotBlank() && !pNom.equals(prodNom, ignoreCase = true)) {
                                pNom
                            } else {
                                item.empaque.ifBlank { "Unidad" }
                            }
                        } ?: ""
                        val totalFisicaGrupo = groupItems.sumOf { it.lotesConsumidos.sumOf { lc -> lc.cantidadFisica } }.takeIf { it > 0.0 } ?: (cantFisica / itemsAgrupadosPorPres.size)
                        val cantidadRegistrar = if (cantComercial > 0) cantComercial.toDouble() else totalFisicaGrupo
                        val sufijo = if (hayMultiplesPresentaciones) "_${presId.ifBlank { empaqueComercial }}" else ""
                        val kardexRef = FarmadonPaths.movimientos(db, farmaciaId, sucursalId).document("anulacion_${ventaId}_${prodId}$sufijo")

                        val kardexData = mapOf(
                            "id" to kardexRef.id,
                            "tipo" to "ANULACION_VENTA",
                            "productoId" to prodId,
                            "productoNombre" to nomProd,
                            "presentacionId" to presId,
                            "presentacionNombre" to empaqueComercial,
                            "empaque" to empaqueComercial,
                            "empaqueComercial" to empaqueComercial,
                            "cantidadTotal" to totalFisicaGrupo,
                            "cantidadComercial" to cantComercial.toDouble(),
                            "cantidad" to cantidadRegistrar,
                            "referenciaNumero" to venta.numeroCompleto,
                            "referenciaId" to ventaId,
                            "cajaSesionId" to sesionId,
                            "usuarioId" to SessionManager.idCajera,
                            "usuarioNombre" to SessionManager.nombreUsuario,
                            "usuarioEmail" to SessionManager.email,
                            "origen" to "ANULACION_POS",
                            "motivo" to "Anulación $motivoLimpio (${venta.numeroCompleto})",
                            "notas" to "Anulación $motivoLimpio · $cantComercial $empaqueComercial",
                            "fecha" to FieldValue.serverTimestamp(),
                            "fechaMs" to ahoraMs
                        )
                        tx.set(kardexRef, kardexData)
                    }
                }

                // 4.3 Si era Factura, incrementar correlativo de Nota de Crédito
                if (esFactura) {
                    tx.set(contadorRef, mapOf("ultimaNcFactura" to nuevoCorrelativoNC), SetOptions.merge())
                }

                // 4.4 Actualizar el documento de Venta a ANULADA (operativo y fiscal anulados; la baja/NC vive en su propio doc fiscal)
                val actualizacionVenta = mutableMapOf<String, Any>(
                    "estado" to Venta.ESTADO_ANULADA,
                    "estadoFiscal" to FacturacionDocumento.ESTADO_ANULADO,
                    "anuladaPorId" to SessionManager.idCajera,
                    "anuladaPorNombre" to SessionManager.nombreUsuario,
                    "anuladaPorRol" to SessionManager.rol,
                    "anulacionMotivo" to motivoLimpio,
                    "anuladaEnMs" to ahoraMs,
                    "numeroNotaCredito" to numeroNC,
                    "anuladoEl" to FieldValue.serverTimestamp()
                )
                tx.update(ventaRef, actualizacionVenta)

                // 4.5 Actualizar puntero de caja (ventasPorMetodo y cantidadVentas)
                @Suppress("UNCHECKED_CAST")
                val ventasPorMetodo = (punteroSnap.get("ventasPorMetodo") as? Map<String, Any>)
                    ?.mapValues { (_, v) -> (v as? Number)?.toDouble() ?: 0.0 }
                    ?.toMutableMap() ?: mutableMapOf()

                var vueltoRestante = venta.vuelto
                for (p in venta.pagos) {
                    val montoNetoMetodo = if (p.tipoId == "EFECTIVO") {
                        val asignado = minOf(vueltoRestante, p.monto)
                        vueltoRestante = redondear2(vueltoRestante - asignado)
                        redondear2(p.monto - asignado)
                    } else redondear2(p.monto)
                    val actual = ventasPorMetodo[p.tipoId] ?: 0.0
                    ventasPorMetodo[p.tipoId] = redondear2(actual - montoNetoMetodo)
                }

                // Chequeo de gaveta: no dejar el efectivo esperado en negativo (mismo que CajaRepository retiros)
                val fondoInicial = (punteroSnap.get("fondoInicial") as? Number)?.toDouble() ?: 0.0
                val ingresos = (punteroSnap.get("ingresos") as? Number)?.toDouble() ?: 0.0
                val retiros = (punteroSnap.get("retiros") as? Number)?.toDouble() ?: 0.0
                val ventasEfectivoFinal = ventasPorMetodo["EFECTIVO"] ?: 0.0
                val saldoFinalEfectivo = redondear2(fondoInicial + ventasEfectivoFinal + ingresos - retiros)
                if (saldoFinalEfectivo < 0.0) {
                    val sim = venta.simbolo.ifBlank { SessionManager.monedaSimbolo.ifBlank { "S/" } }
                    throw IllegalStateException(
                        "Esta anulación dejaría la caja con saldo negativo en efectivo ($sim ${String.format(Locale.US, "%.2f", saldoFinalEfectivo)}). Operación denegada."
                    )
                }

                val cantVentasActual = (punteroSnap.get("cantidadVentas") as? Number)?.toInt() ?: 0
                tx.update(
                    pointerRef,
                    mapOf(
                        "ventasPorMetodo" to ventasPorMetodo,
                        "cantidadVentas" to (cantVentasActual - 1).coerceAtLeast(0)
                    )
                )

                // 4.6 Registrar movimientos de egreso por anulación individuales por método en caja_movimientos
                var vueltoRestanteMovs = venta.vuelto
                venta.pagos.forEachIndexed { index, p ->
                    val montoNetoMov = if (p.tipoId == "EFECTIVO") {
                        val asignado = minOf(vueltoRestanteMovs, p.monto)
                        vueltoRestanteMovs = redondear2(vueltoRestanteMovs - asignado)
                        redondear2(p.monto - asignado)
                    } else redondear2(p.monto)
                    if (montoNetoMov > 0.0) {
                        val movRef = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId).document("anulacion_${venta.id}_${p.tipoId}_${index}")
                        val movData = mapOf(
                            "id" to movRef.id,
                            "farmaciaId" to farmaciaId,
                            "sucursalId" to sucursalId,
                            "tipo" to MovimientoCaja.TIPO_ANULACION,
                            "metodoTipo" to p.tipoId,
                            "metodoNombre" to p.nombreMetodo,
                            "monto" to redondear2(-montoNetoMov),
                            "motivo" to "Anulación de ${venta.numeroCompleto}: $motivoLimpio",
                            "referenciaId" to venta.id,
                            "referenciaNumero" to venta.numeroCompleto,
                            "cajaSesionId" to sesionId,
                            "cajaId" to estadoCajaObj.cajaIdentificador,
                            "usuarioId" to SessionManager.idCajera,
                            "usuarioNombre" to SessionManager.nombreUsuario,
                            "fechaMs" to ahoraMs,
                            "fecha" to FieldValue.serverTimestamp()
                        )
                        tx.set(movRef, movData)
                    }
                }

                // 4.7 Registrar documento pendiente en facturacion_documentos
                val factAnulId = "anul_${venta.id}"
                val factAnulRef = FarmadonPaths.facturacionDocumentos(db, farmaciaId).document(factAnulId)
                val tipoDocFiscal = if (esFactura) "NOTA_CREDITO" else "COMUNICACION_BAJA"
                val numDocFiscal = if (esFactura) numeroNC else "AN-${venta.numeroCompleto}"
                val factDocData = mapOf(
                    "id" to factAnulId,
                    "tipo" to tipoDocFiscal,
                    "serie" to if (esFactura) serieNCFactura else venta.serie,
                    "correlativo" to if (esFactura) nuevoCorrelativoNC else venta.correlativo,
                    "numeroCompleto" to numDocFiscal,
                    "clienteTipoDoc" to venta.cliente.tipoDocumento,
                    "clienteNumeroDoc" to venta.cliente.numeroDocumento,
                    "clienteNombre" to venta.cliente.nombre,
                    "ventaId" to venta.id,
                    "devolucionId" to "",
                    "sucursalId" to sucursalId,
                    "total" to venta.total,
                    "estadoEnvio" to FacturacionDocumento.ESTADO_PENDIENTE,
                    "fechaMs" to ahoraMs,
                    "motivo" to motivoLimpio,
                    "moduloOrigen" to "POS"
                )
                tx.set(factAnulRef, factDocData)

                ventaAnuladaResult = venta.copy(
                    estado = Venta.ESTADO_ANULADA,
                    estadoFiscal = FacturacionDocumento.ESTADO_ANULADO,
                    anuladaPorId = SessionManager.idCajera,
                    anuladaPorNombre = SessionManager.nombreUsuario,
                    anuladaPorRol = SessionManager.rol,
                    anulacionMotivo = motivoLimpio,
                    anuladaEnMs = ahoraMs,
                    numeroNotaCredito = numeroNC
                )
            }.await()

            val res = ventaAnuladaResult
                ?: return Result.failure(IllegalStateException("No se pudo completar la transacción de anulación."))
            Result.success(res)
        } catch (e: Exception) {
            Log.e(TAG, "Error anulando venta: ${e.message}", e)
            Result.failure(e)
        }
    }

    // ───────────────────────────── FUNCIONES 3-6: CONSULTAS Y SUSPENDIDAS ─────────────────────────────

    /**
     * Observa en vivo las ventas de un día específico (R8/R9).
     * Consulta simple de 1 solo campo (diaClave) y orden/filtro en memoria (Regla 9).
     * Si se proporciona cajeroId, aísla exclusivamente las ventas de ese cajero.
     */
    fun observarVentasPorDia(diaClave: String, cajeroId: String = ""): Flow<List<Venta>> = callbackFlow {
        val (farmaciaId, sucursalId) = ids() ?: run {
            close(IllegalStateException("No hay sesión de farmacia activa."))
            return@callbackFlow
        }
        val dia = diaClave.trim().ifBlank { formatoDiaClave().format(Date(HoraServidor.ahoraMs())) }
        val ref = FarmadonPaths.ventas(db, farmaciaId, sucursalId)
            .whereEqualTo("diaClave", dia)

        val listener = ref.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.e(TAG, "Error escuchando ventas por día ($dia): ${err.message}", err)
                close(err)
                return@addSnapshotListener
            }
            val cidLimpio = cajeroId.trim()
            val lista = snap?.documents?.mapNotNull { parseVenta(it.id, it.data) }
                ?.filter { if (cidLimpio.isBlank()) true else it.cajeroId == cidLimpio }
                ?.sortedByDescending { it.fechaHoraMs }
                ?: emptyList()
            trySend(lista)
        }
        awaitClose { listener.remove() }
    }

    /**
     * Observa en vivo las ventas del día actual (R8/R9).
     * Consulta simple de 1 solo campo (diaClave) y orden/filtro en memoria (Regla 9).
     * Si se proporciona cajeroId, aísla exclusivamente las ventas de ese cajero.
     */
    fun observarVentasDelDia(cajeroId: String = ""): Flow<List<Venta>> {
        val hoy = formatoDiaClave().format(Date(HoraServidor.ahoraMs()))
        return observarVentasPorDia(hoy, cajeroId)
    }

    /**
     * Observa en vivo las devoluciones (notas de crédito) del día actual (R8/R9).
     * Consulta simple de 1 solo campo (diaClave) y orden/filtro en memoria.
     * Permite que Ventas del Día cuadre el neto del día con la caja:
     * neto del día = ventas brutas de hoy − reembolsos de hoy (aunque sean de ventas de ayer).
     * Si se proporciona cajeroId, aísla exclusivamente las devoluciones realizadas por ese cajero.
     */
    fun observarDevolucionesDelDia(cajeroId: String = ""): Flow<List<DevolucionVenta>> = callbackFlow {
        val (farmaciaId, sucursalId) = ids() ?: run {
            close(IllegalStateException("No hay sesión de farmacia activa."))
            return@callbackFlow
        }
        val hoy = formatoDiaClave().format(Date(HoraServidor.ahoraMs()))
        val ref = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId)
            .whereEqualTo("diaClave", hoy)

        val listener = ref.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.e(TAG, "Error escuchando devoluciones del día: ${err.message}", err)
                close(err)
                return@addSnapshotListener
            }
            val cidLimpio = cajeroId.trim()
            val lista = snap?.documents?.mapNotNull { parseDevolucion(it.id, it.data) }
                ?.filter { if (cidLimpio.isBlank()) true else it.usuarioId == cidLimpio }
                ?.sortedByDescending { it.fechaMs }
                ?: emptyList()
            trySend(lista)
        }
        awaitClose { listener.remove() }
    }

    /**
     * Observa el historial de compras de un cliente en la sucursal (R8/R1).
     * Consulta de 1 solo campo top-level `clienteId` (cero índices compuestos).
     */
    fun observarHistorialCliente(clienteId: String): Flow<List<Venta>> = callbackFlow {
        val (farmaciaId, sucursalId) = ids() ?: run {
            close(IllegalStateException("No hay sesión de farmacia activa."))
            return@callbackFlow
        }
        if (clienteId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val ref = FarmadonPaths.ventas(db, farmaciaId, sucursalId)
            .whereEqualTo("clienteId", clienteId)

        val listener = ref.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.e(TAG, "Error escuchando historial del cliente: ${err.message}", err)
                close(err)
                return@addSnapshotListener
            }
            val lista = snap?.documents?.mapNotNull { parseVenta(it.id, it.data) }
                ?.sortedByDescending { it.fechaHoraMs }
                ?: emptyList()
            trySend(lista)
        }
        awaitClose { listener.remove() }
    }

    /**
     * Busca ventas por número fiscal exacto (ej: "B001-00000042"), flexible (ej: "B001-42", "b001-000042")
     * o por correlativo si son solo dígitos (ej: "42", "000042").
     * Toda venta confirmada vive en el servidor.
     */
    open suspend fun buscarVentaPorNumero(texto: String): Result<List<Venta>> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        val queryLimpia = texto.trim().uppercase()
        if (queryLimpia.isBlank()) return Result.success(emptyList())

        return try {
            val col = FarmadonPaths.ventas(db, farmaciaId, sucursalId)
            val resultados = mutableMapOf<String, Venta>()

            // 1. Búsqueda exacta por numeroCompleto
            val porNumeroCompleto = col.whereEqualTo("numeroCompleto", queryLimpia).get().await()
            for (doc in porNumeroCompleto.documents) {
                parseVenta(doc.id, doc.data)?.let { resultados[it.id] = it }
            }

            // 2. Búsqueda flexible formato SERIE-CORRELATIVO (ej: B001-121, b001-000121, B001-000042)
            val matchSerieCorr = Regex("^([A-Z0-9]+)-0*(\\d+)$").matchEntire(queryLimpia)
            if (matchSerieCorr != null) {
                val serieBuscada = matchSerieCorr.groupValues[1]
                val corrLong = matchSerieCorr.groupValues[2].toLongOrNull()
                if (corrLong != null) {
                    val porCorrelativo = col.whereEqualTo("correlativo", corrLong).get().await()
                    for (doc in porCorrelativo.documents) {
                        val serieDoc = doc.getString("serie")?.trim()?.uppercase() ?: ""
                        if (serieDoc == serieBuscada) {
                            parseVenta(doc.id, doc.data)?.let { resultados[it.id] = it }
                        }
                    }
                }
            }

            // 3. Si son solo dígitos (con o sin ceros a la izquierda: 121, 000121, #121)
            val correlativoLong = queryLimpia.removePrefix("#").trim().toLongOrNull()
            if (correlativoLong != null) {
                val porCorrelativo = col.whereEqualTo("correlativo", correlativoLong).get().await()
                for (doc in porCorrelativo.documents) {
                    parseVenta(doc.id, doc.data)?.let { resultados[it.id] = it }
                }
            }

            val lista = resultados.values.sortedByDescending { it.fechaHoraMs }
            Result.success(lista)
        } catch (e: Exception) {
            Log.e(TAG, "Error buscando venta: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Busca ventas registradas para un cliente por su número de documento (DNI o RUC).
     */
    open suspend fun buscarVentasPorDocumentoCliente(numeroDocumento: String): Result<List<Venta>> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        val docLimpio = numeroDocumento.trim()
        if (docLimpio.isBlank()) return Result.success(emptyList())

        return try {
            val col = FarmadonPaths.ventas(db, farmaciaId, sucursalId)
            val snap = col.whereEqualTo("cliente.numeroDocumento", docLimpio).get().await()
            val ventas = snap.documents.mapNotNull { parseVenta(it.id, it.data) }
                .sortedByDescending { it.fechaHoraMs }
            Result.success(ventas)
        } catch (e: Exception) {
            Log.e(TAG, "Error buscando ventas por documento del cliente '$docLimpio': ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Observa en tiempo real una venta individual por su ID (R8/R14).
     * Garantiza reactividad (<50ms) en devoluciones y detalles si otra terminal la anula o devuelve.
     */
    fun observarVenta(ventaId: String): Flow<Venta?> = callbackFlow {
        val (farmaciaId, sucursalId) = ids() ?: run {
            close(IllegalStateException("No hay sesión de farmacia activa."))
            return@callbackFlow
        }
        if (ventaId.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val ref = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaId)
        val listener = ref.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.e(TAG, "Error escuchando venta $ventaId: ${err.message}", err)
                close(err)
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(null)
            } else {
                trySend(parseVenta(snap.id, snap.data))
            }
        }
        awaitClose { listener.remove() }
    }

    /**
     * Observa en vivo las ventas suspendidas (parqueadas) del cajero en sesión.
     * Regla de Producto (R1): Cada cajero opera y ve exclusivamente sus propias ventas suspendidas.
     */
    fun observarSuspendidas(cajeroIdParam: String = ""): Flow<List<VentaSuspendida>> = callbackFlow {
        val (farmaciaId, sucursalId) = ids() ?: run {
            close(IllegalStateException("No hay sesión de farmacia activa."))
            return@callbackFlow
        }
        val cajeroId = cajeroIdParam.trim().ifBlank { SessionManager.idCajera.trim() }
        val ref = FarmadonPaths.ventasSuspendidas(db, farmaciaId, sucursalId)
        val query = if (cajeroId.isNotBlank()) {
            ref.whereEqualTo("creadoPorId", cajeroId)
        } else {
            ref
        }
        val listener = query.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.e(TAG, "Error escuchando ventas suspendidas: ${err.message}", err)
                close(err)
                return@addSnapshotListener
            }
            val lista = snap?.documents?.mapNotNull { parseVentaSuspendida(it.id, it.data) }
                ?.filter { it.estado != ESTADO_PAUSA_CONSUMIDA }
                ?.sortedByDescending { it.fechaMs }
                ?: emptyList()
            trySend(lista)
        }
        awaitClose { listener.remove() }
    }

    /**
     * Guarda una venta en pausa en la nube para retomarla luego desde cualquier caja.
     * Preserva los ítems, el cliente y el descuento pactado (R3/R8).
     *
     * Identidad determinista (R9/R26): el documento es `pausa_{cajero}_{huella}`.
     * Reintentar con la misma huella cae sobre el MISMO documento, así que un
     * parpadeo de red jamás crea dos pausas con los mismos productos. El número
     * amigable ("Pausa 3") se calcula dentro de la transacción con un contador
     * por cajero, sin leer ni sobrescribir pausas de otros (R1).
     *
     * Si el documento ya existe y sigue activo, se ACTUALIZA con el carrito
     * actual: un reintento nunca devuelve una pausa vieja ni muestra un error
     * por diferencia de contenido. Si ya se está recuperando o fue consumida,
     * se crea una pausa nueva determinista (`_n2`, `_n3`...) sin tocar la
     * anterior ni borrar el carrito actual.
     */
    suspend fun suspenderVenta(
        items: List<ItemVenta>,
        cliente: ClienteDeVenta = ClienteDeVenta(),
        descuento: Double = 0.0,
        idempotenciaId: String = ""
    ): Result<VentaSuspendida> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (items.isEmpty()) return Result.failure(IllegalArgumentException("No hay productos para suspender."))

        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val punteroRef = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, SessionManager.idCajera)
            val pointerSnap = punteroRef.get().await()
            val estadoCajaObj = CajaRepository.parseEstadoCaja(pointerSnap.data)
            com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja.exigirTurnoOperativo(
                estadoCaja = estadoCajaObj,
                accion = "suspender ventas",
                cajeroIdEsperado = SessionManager.idCajera,
                ahoraMs = ahoraMs
            )

            val cajeroId = SessionManager.idCajera.trim()
            if (cajeroId.isBlank()) {
                return Result.failure(IllegalStateException("No hay cajero en sesión."))
            }
            val huella = idempotenciaId.trim().ifBlank { "auto_${UUID.randomUUID()}" }
            val huellaSegura = huella.replace(Regex("[^A-Za-z0-9_-]"), "_").take(90)
            val docId = "pausa_${cajeroId}_$huellaSegura"

            val suspendidasRef = FarmadonPaths.ventasSuspendidas(db, farmaciaId, sucursalId)

            // Solo los números de ESTE cajero (aislamiento R1). Sirven para que el
            // contador nuevo no repita un número que ya existía antes de este cambio.
            val snapSuspendidas = suspendidasRef.whereEqualTo("creadoPorId", cajeroId).get().await()
            val numerosEnUso = snapSuspendidas.documents.mapNotNull { doc ->
                (doc.get("numero") as? Number)?.toInt()
                    ?: Regex("""pausa_(\d+)""", RegexOption.IGNORE_CASE)
                        .find(doc.id)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }.toSet()
            val maximoPrevio = numerosEnUso.maxOrNull() ?: 0

            val nombreCliente = cliente.nombre.trim()
            val tieneClienteReal = nombreCliente.isNotBlank() &&
                !nombreCliente.equals("Cliente General", ignoreCase = true) &&
                !nombreCliente.equals("Consumidor Final", ignoreCase = true) &&
                cliente.tipoDocumento != "NINGUNO"
            val subtotal = redondear2(items.sumOf { it.precioUnitario * it.cantidad })
            val descuentoRedondeado = redondear2(descuento.coerceAtLeast(0.0))
            val total = redondear2((subtotal - descuentoRedondeado).coerceAtLeast(0.0))

            // Transacción atómica: el turno se revalida con snapshot fresco.
            // La pausa de este intento es un "upsert" que siempre coincide con el
            // carrito actual. Si el documento-huella ya existe y sigue activo, se
            // actualiza: nunca se devuelve una copia vieja ni se muestra un error
            // por contenido distinto. Si esa pausa ya no está disponible porque
            // otra terminal la está recuperando o ya la consumió, se crea una
            // pausa nueva determinista (`_n2`, `_n3`...) para conservar el carrito
            // actual sin pisar el trabajo de la otra terminal.
            val ventaFinal = db.runTransaction { tx ->
                val punteroFresco = tx.get(punteroRef)
                val cajaFresca = CajaRepository.parseEstadoCaja(punteroFresco.data)
                com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja.exigirTurnoOperativo(
                    estadoCaja = cajaFresca,
                    accion = "suspender ventas",
                    cajeroIdEsperado = SessionManager.idCajera,
                    ahoraMs = ahoraMs
                )

                // Primer documento usable de este intento:
                // - activo (estado vacío): se actualiza con el carrito actual.
                // - inexistente: se crea con el contador de pausas.
                // - recuperando/consumido: se salta a `_n2`, `_n3`...
                var refActiva: DocumentReference? = null
                var pausaActiva: VentaSuspendida? = null
                var numeroActivo = 0
                var refNueva: DocumentReference? = null
                var intentoDocumento = 0
                while (intentoDocumento < MAX_DOCUMENTOS_PAUSA_POR_INTENTO) {
                    val sufijo = if (intentoDocumento == 0) "" else "_n${intentoDocumento + 1}"
                    val refCandidata = suspendidasRef.document("$docId$sufijo")
                    val snapCandidata = tx.get(refCandidata)
                    if (!snapCandidata.exists()) {
                        refNueva = refCandidata
                        break
                    }
                    val estadoCandidata = snapCandidata.getString("estado").orEmpty()
                    if (estadoCandidata.isBlank()) {
                        val parsed = parseVentaSuspendida(snapCandidata.id, snapCandidata.data)
                            ?: throw IllegalStateException("La pausa ya guardada no se puede leer. Reintenta.")
                        refActiva = refCandidata
                        pausaActiva = parsed
                        numeroActivo = (snapCandidata.get("numero") as? Number)?.toInt() ?: 0
                        break
                    }
                    intentoDocumento++
                }

                val pausaParaActualizar = pausaActiva
                if (pausaParaActualizar != null) {
                    // El contenido de la pausa pasa a ser exactamente el carrito
                    // actual. Se conservan id, número, creador y fecha originales.
                    val notaActualizada = when {
                        numeroActivo > 0 && tieneClienteReal -> "Pausa $numeroActivo · $nombreCliente"
                        numeroActivo > 0 -> "Pausa $numeroActivo"
                        pausaParaActualizar.nota.isNotBlank() -> pausaParaActualizar.nota
                        tieneClienteReal -> "Pausa · $nombreCliente"
                        else -> "Pausa"
                    }
                    val refExistente = refActiva
                        ?: throw IllegalStateException("No se pudo identificar la pausa a actualizar.")
                    tx.update(
                        refExistente,
                        contenidoPausa(
                            items = items,
                            cliente = cliente,
                            subtotal = subtotal,
                            descuento = descuentoRedondeado,
                            total = total,
                            nota = notaActualizada
                        )
                    )
                    return@runTransaction pausaParaActualizar.copy(
                        items = items,
                        cliente = cliente,
                        subtotal = subtotal,
                        descuento = descuentoRedondeado,
                        total = total,
                        nota = notaActualizada
                    )
                }

                // Caso extremo: todos los documentos del intento están ocupados.
                // Se usa un id aleatorio para no perder el carrito actual.
                val refFinal = refNueva ?: suspendidasRef.document(
                    "${docId}_r${UUID.randomUUID().toString().replace("-", "").take(8)}"
                )

                val contadorRef = suspendidasRef.document("contador_$cajeroId")
                val ultimoContador = (tx.get(contadorRef).get("ultimoNumero") as? Number)?.toInt() ?: 0
                val num = maxOf(ultimoContador, maximoPrevio) + 1
                tx.set(contadorRef, mapOf("ultimoNumero" to num))

                val notaGenerada = if (tieneClienteReal) "Pausa $num · $nombreCliente" else "Pausa $num"
                val contenido = contenidoPausa(
                    items = items,
                    cliente = cliente,
                    subtotal = subtotal,
                    descuento = descuentoRedondeado,
                    total = total,
                    nota = notaGenerada
                )
                val suspData = contenido + mapOf(
                    "id" to refFinal.id,
                    "numero" to num,
                    "estado" to "",
                    "creadoPorId" to cajeroId,
                    "creadoPorNombre" to SessionManager.nombreUsuario,
                    "fechaMs" to ahoraMs,
                    "creadoEl" to FieldValue.serverTimestamp(),
                    "idempotenciaId" to huella
                )
                tx.set(refFinal, suspData)

                VentaSuspendida(
                    id = refFinal.id,
                    items = items,
                    cliente = cliente,
                    subtotal = subtotal,
                    descuento = descuentoRedondeado,
                    total = total,
                    nota = notaGenerada,
                    creadoPorId = cajeroId,
                    creadoPorNombre = SessionManager.nombreUsuario,
                    fechaMs = ahoraMs
                )
            }.await()

            Result.success(ventaFinal)
        } catch (e: Exception) {
            Log.e(TAG, "Error suspendiendo venta: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Contenido mutable de una pausa. Crear y actualizar comparten este mapa
     * para que el documento siempre coincida con el carrito actual (R25).
     */
    private fun contenidoPausa(
        items: List<ItemVenta>,
        cliente: ClienteDeVenta,
        subtotal: Double,
        descuento: Double,
        total: Double,
        nota: String
    ): Map<String, Any> = mapOf(
        "items" to items.map { item -> mapaItemPausa(item) },
        "cliente" to mapaClientePausa(cliente),
        "subtotal" to subtotal,
        "descuento" to descuento,
        "total" to total,
        "nota" to nota
    )

    /**
     * Mapa canónico de una línea de pausa. Se usa al crear y al actualizar para
     * que ambos caminos escriban exactamente los mismos campos (R25).
     */
    private fun mapaItemPausa(item: ItemVenta): Map<String, Any> = mapOf(
        "productoId" to item.productoId,
        "nombreProducto" to item.nombreProducto,
        "empaque" to item.empaque,
        "presentacionId" to item.presentacionId,
        "presentacionNombre" to item.presentacionNombre,
        "cantidad" to item.cantidad,
        "precioUnitario" to redondear2(item.precioUnitario),
        "subtotal" to redondear2(item.subtotal),
        "requiereReceta" to item.requiereReceta,
        "recetaVerificada" to item.recetaVerificada,
        "cantidadDevuelta" to 0,
        "lotesConsumidos" to emptyList<Map<String, Any>>()
    )

    /** Mapa canónico del cliente de la pausa, compartido al crear y actualizar. */
    private fun mapaClientePausa(cliente: ClienteDeVenta): Map<String, Any> = mapOf(
        "tipoDocumento" to cliente.tipoDocumento,
        "numeroDocumento" to cliente.numeroDocumento,
        "nombre" to cliente.nombre,
        "clienteId" to cliente.clienteId
    )

    /**
     * Reclama atómicamente una venta suspendida mediante transacción:
     * verifica que aún exista en Firestore y pertenezca al cajero en sesión (R1),
     * la marca "recuperando" con el [claimId] de ESTA terminal para que otra
     * caja no la entregue dos veces (R9/R26) y retorna la venta recuperada.
     *
     * Solo ese [claimId] podrá después consumirla o restaurarla. Si la misma
     * terminal reintenta con su mismo claim, el reclamo se renueva sin error.
     */
    suspend fun reanudarVentaSuspendida(id: String, claimId: String): Result<VentaSuspendida> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (id.isBlank()) return Result.failure(IllegalArgumentException("ID de venta suspendida no válido."))
        val reclamo = claimId.trim().ifBlank { "claim_${UUID.randomUUID()}" }

        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val pointerRef = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, SessionManager.idCajera)
            val suspRef = FarmadonPaths.ventasSuspendidas(db, farmaciaId, sucursalId).document(id)
            val susp = db.runTransaction { tx ->
                val pointerSnap = tx.get(pointerRef)
                val estadoCajaObj = CajaRepository.parseEstadoCaja(pointerSnap.data)
                com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja.exigirTurnoOperativo(
                    estadoCaja = estadoCajaObj,
                    accion = "recuperar ventas suspendidas",
                    cajeroIdEsperado = SessionManager.idCajera,
                    ahoraMs = ahoraMs
                )

                val snap = tx.get(suspRef)
                if (!snap.exists()) {
                    throw IllegalStateException("Esta venta suspendida ya fue recuperada o descartada.")
                }
                val titular = snap.getString("creadoPorId").orEmpty().trim()
                val cajeroActual = SessionManager.idCajera.trim()
                if (titular.isNotBlank() && cajeroActual.isNotBlank() && titular != cajeroActual) {
                    val titularNombre = snap.getString("creadoPorNombre").orEmpty().ifBlank { "otro cajero" }
                    throw IllegalStateException("AISLAMIENTO DE CAJA: Esta venta pausada pertenece a $titularNombre. Cada cajero opera y reanuda únicamente sus propias ventas.")
                }
                val estadoPausa = snap.getString("estado").orEmpty()
                if (estadoPausa == ESTADO_PAUSA_CONSUMIDA) {
                    throw IllegalStateException("Esta venta en pausa ya se recuperó en otra terminal.")
                }
                // Reclamo atómico: una pausa "recuperando" vigente pertenece a su
                // claimId. Pasada la ventana, un intento abandonado se puede retomar.
                val claimGuardado = snap.getString("claimId").orEmpty()
                val recuperandoEnMs = (snap.get("recuperandoEnMs") as? Number)?.toLong() ?: 0L
                val reclamadaPorOtraTerminal = estadoPausa == ESTADO_PAUSA_RECUPERANDO &&
                    recuperandoEnMs > 0L &&
                    ahoraMs - recuperandoEnMs < VENTANA_RECUPERACION_VENTA_SUSPENDIDA_MS &&
                    claimGuardado != reclamo
                if (reclamadaPorOtraTerminal) {
                    throw IllegalStateException(
                        "Esta venta pausada ya se está recuperando en otra terminal. Espera un momento y vuelve a intentarlo."
                    )
                }
                val parsed = parseVentaSuspendida(snap.id, snap.data)
                    ?: throw IllegalStateException("Los datos de la venta suspendida están corruptos.")
                tx.update(
                    suspRef,
                    mapOf(
                        "estado" to ESTADO_PAUSA_RECUPERANDO,
                        "recuperandoEnMs" to ahoraMs,
                        "claimId" to reclamo
                    )
                )
                parsed
            }.await()

            Result.success(susp)
        } catch (e: Exception) {
            Log.e(TAG, "Error reanudando venta suspendida: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Restaura una pausa marcada como "recuperando" a su estado activo (aborto).
     * Solo puede hacerlo la terminal dueña del [claimId]: si otra ya la tomó,
     * no se toca y se informa con claridad (R26).
     */
    suspend fun restaurarPausa(id: String, claimId: String = ""): Result<Unit> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (id.isBlank()) return Result.failure(IllegalArgumentException("ID no válido."))
        return try {
            val docRef = FarmadonPaths.ventasSuspendidas(db, farmaciaId, sucursalId).document(id)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction
                val claimGuardado = snap.getString("claimId").orEmpty()
                if (claimId.isNotBlank() && claimGuardado.isNotBlank() && claimGuardado != claimId) {
                    throw IllegalStateException("Otra terminal tomó esta venta en pausa. No se tocó nada.")
                }
                tx.update(
                    docRef,
                    mapOf("estado" to "", "recuperandoEnMs" to 0L, "claimId" to "")
                )
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Renueva el reclamo vivo de una reanudación larga (verificación de stock,
     * guardado local). Solo renueva si la pausa sigue "recuperando" y el
     * [claimId] sigue siendo el dueño; si otra terminal la tomó, devuelve false.
     */
    suspend fun renovarReclamo(id: String, claimId: String): Result<Boolean> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (id.isBlank() || claimId.isBlank()) return Result.success(false)
        return try {
            val docRef = FarmadonPaths.ventasSuspendidas(db, farmaciaId, sucursalId).document(id)
            val vigente = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction false
                val estado = snap.getString("estado").orEmpty()
                val claimGuardado = snap.getString("claimId").orEmpty()
                if (estado != ESTADO_PAUSA_RECUPERANDO || claimGuardado != claimId) {
                    return@runTransaction false
                }
                tx.update(docRef, "recuperandoEnMs", HoraServidor.ahoraMs())
                true
            }.await()
            Result.success(vigente)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Marca la pausa como CONSUMIDA (el carrito ya quedó guardado localmente)
     * y luego intenta borrarla. Si el borrado falla, la pausa queda consumida
     * y oculta: nunca revive ni se puede reanudar dos veces (R3/R9).
     *
     * El [claimId] es obligatorio al reanudar; se deja vacío solo en la
     * reconciliación al abrir la app, donde el propio borrador local prueba
     * que esa pausa ya se trajo a esta caja.
     */
    suspend fun consumirPausa(id: String, claimId: String = ""): Result<Unit> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (id.isBlank()) return Result.failure(IllegalArgumentException("ID de venta suspendida no válido."))
        val docRef = FarmadonPaths.ventasSuspendidas(db, farmaciaId, sucursalId).document(id)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction
                val titular = snap.getString("creadoPorId").orEmpty().trim()
                val cajeroActual = SessionManager.idCajera.trim()
                if (titular.isNotBlank() && cajeroActual.isNotBlank() && titular != cajeroActual) {
                    val titularNombre = snap.getString("creadoPorNombre").orEmpty().ifBlank { "otro cajero" }
                    throw IllegalStateException("AISLAMIENTO DE CAJA: Esta venta pausada pertenece a $titularNombre.")
                }
                val claimGuardado = snap.getString("claimId").orEmpty()
                if (claimId.isNotBlank() && claimGuardado.isNotBlank() && claimGuardado != claimId) {
                    throw IllegalStateException("Otra terminal tomó esta venta en pausa. No se tocó nada.")
                }
                tx.update(
                    docRef,
                    mapOf(
                        "estado" to ESTADO_PAUSA_CONSUMIDA,
                        "consumidaEnMs" to HoraServidor.ahoraMs(),
                        "claimId" to ""
                    )
                )
            }.await()
            // Borrado definitivo best-effort: si la red falla aquí, la pausa ya
            // está consumida (invisible e irreanudable) y la purga la eliminará.
            try {
                docRef.delete().await()
            } catch (e: Exception) {
                Log.w(TAG, "Pausa $id consumida; se borrará en la próxima purga: ${e.message}")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error consumiendo pausa $id: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Borra los documentos de pausas ya consumidas del cajero en sesión.
     * Se llama al abrir la app y al abrir la lista: nunca deja basura visible.
     */
    suspend fun purgarPausasConsumidas(): Result<Int> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        val cajeroId = SessionManager.idCajera.trim()
        if (cajeroId.isBlank()) return Result.success(0)
        return try {
            val coleccion = FarmadonPaths.ventasSuspendidas(db, farmaciaId, sucursalId)
            val snap = coleccion.whereEqualTo("creadoPorId", cajeroId).get().await()
            val ids = snap.documents
                .filter { it.getString("estado") == ESTADO_PAUSA_CONSUMIDA }
                .map { it.id }
            if (ids.isEmpty()) return Result.success(0)
            for (chunk in ids.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(coleccion.document(it)) }
                batch.commit().await()
            }
            Result.success(ids.size)
        } catch (e: Exception) {
            Log.w(TAG, "No se pudieron purgar pausas consumidas: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Elimina una venta suspendida tras haber sido descartada.
     * Solo el cajero titular puede descartar sus propias ventas (R1).
     */
    suspend fun eliminarSuspendida(id: String): Result<Unit> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (id.isBlank()) return Result.failure(IllegalArgumentException("ID de venta suspendida no válido."))
        return try {
            val docRef = FarmadonPaths.ventasSuspendidas(db, farmaciaId, sucursalId).document(id)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction
                val titular = snap.getString("creadoPorId").orEmpty().trim()
                val cajeroActual = SessionManager.idCajera.trim()
                if (titular.isNotBlank() && cajeroActual.isNotBlank() && titular != cajeroActual) {
                    val titularNombre = snap.getString("creadoPorNombre").orEmpty().ifBlank { "otro cajero" }
                    throw IllegalStateException("AISLAMIENTO DE CAJA: Esta venta pausada pertenece a $titularNombre. Solo el cajero titular puede eliminarla.")
                }
                tx.delete(docRef)
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error eliminando venta suspendida: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Obtiene los datos del emisor para la impresión del ticket.
     * La venta ya quedó confirmada en el servidor: si la lectura falla,
     * se imprime con los datos de la sesión sin bloquear el papel.
     */
    suspend fun obtenerEmisor(): Result<EmisorComprobante> {
        val (farmaciaId, _) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        return try {
            val farmaciaDoc = FarmadonPaths.farmacia(db, farmaciaId).get().await()
            val nombre = farmaciaDoc.getString("nombreFarmacia")
                ?: farmaciaDoc.getString("nombreComercial")
                ?: SessionManager.farmaciaNombre.ifBlank { "Farmacia" }
            val ruc = farmaciaDoc.getString("ruc") ?: SessionManager.farmaciaRuc
            val direccion = farmaciaDoc.getString("direccion") ?: ""
            val sucursal = SessionManager.sucursalNombre.ifBlank { "Sede Principal" }
            Result.success(
                EmisorComprobante(
                    nombreFarmacia = nombre,
                    ruc = ruc,
                    direccion = direccion,
                    sucursalNombre = sucursal
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Sin emisor en la nube, se imprime con datos de sesión: ${e.message}")
            Result.success(emisorDesdeSesion())
        }
    }

    /** Datos mínimos del ticket desde la memoria de la sesión. */
    private fun emisorDesdeSesion(): EmisorComprobante = EmisorComprobante(
        nombreFarmacia = SessionManager.farmaciaNombre.ifBlank { "Farmacia" },
        ruc = SessionManager.farmaciaRuc,
        direccion = "",
        sucursalNombre = SessionManager.sucursalNombre.ifBlank { "Sede Principal" }
    )

    /**
     * Obtiene la última devolución registrada para una venta (para reimpresión de constancia).
     */
    suspend fun obtenerDevolucionPorVenta(ventaId: String): Result<DevolucionVenta?> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (ventaId.isBlank()) return Result.success(null)
        return try {
            val snap = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId)
                .whereEqualTo("ventaId", ventaId)
                .get()
                .await()
            val devolucion = snap.documents.mapNotNull { parseDevolucion(it.id, it.data) }
                .maxByOrNull { it.fechaMs }
            Result.success(devolucion)
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo devolución de venta $ventaId: ${e.message}", e)
            Result.failure(e)
        }
    }

    // ───────────────────────────── HELPERS Y PARSERS ─────────────────────────────

    /**
     * Busca la entrada de un lote en el mapa mutable de lotes (Regla 7):
     * 1. Llave directa en el mapa.
     * 2. Match por campo interno loteId.
     * 3. FechaVencimientoHelper.resolverLote(numero).
     */
    private fun buscarEntradaLote(
        lotesMap: MutableMap<String, MutableMap<String, Any>>,
        loteId: String,
        loteNumero: String
    ): Pair<String, MutableMap<String, Any>>? {
        // 1. Llave directa
        val directa = lotesMap[loteId]
        if (directa != null) return loteId to directa

        // 2. Match por campo interno loteId
        val porCampo = lotesMap.entries.firstOrNull { (_, v) ->
            (v["loteId"] as? String)?.equals(loteId, ignoreCase = true) == true
        }
        if (porCampo != null) return porCampo.key to porCampo.value

        // 3. FechaVencimientoHelper.resolverLote(numero)
        val res = FechaVencimientoHelper.resolverLote(lotesMap, loteNumero)
        if (res != null) {
            val entry = lotesMap[res.first]
            if (entry != null) return res.first to entry
            return res.first to res.second
        }
        return null
    }

    private fun Long.ifLb(otro: Long): Long = if (this > 0L) this else otro

    fun parseVenta(id: String, data: Map<String, Any>?): Venta? = VentasParser.parseVenta(id, data)

    fun parseDevolucion(id: String, data: Map<String, Any>?): DevolucionVenta? = VentasParser.parseDevolucion(id, data)

    fun parseVentaSuspendida(id: String, data: Map<String, Any>?): VentaSuspendida? = VentasParser.parseVentaSuspendida(id, data)
}
