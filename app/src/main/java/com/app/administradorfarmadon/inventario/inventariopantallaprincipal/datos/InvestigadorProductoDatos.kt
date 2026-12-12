package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Fase 1 del Agente: Investigador profundo bajo demanda.
 * Lee en una consulta puntual (sin listeners extra) la ficha completa, todos los lotes,
 * motivos de retención, proveedor/factura de origen y últimos movimientos reales de
 * hasta 3 productos de la sede activa.
 */
class InvestigadorProductoDatos(
    private val firestore: FirebaseFirestore = FarmadonFirestore.db
) {
    /**
     * @param incluirCostos false cuando la persona no tiene permiso de
     *   costos (`operar_dinero`, el mismo de la ficha): el costo de lote, el
     *   margen y la rotación monetizada ni siquiera salen en este texto.
     */
    suspend fun investigar(
        productIds: List<String>,
        incluirCostos: Boolean = true
    ): String = withContext(Dispatchers.IO) {
        val ids = productIds.filter { it.isNotBlank() }.distinct().take(3)
        if (ids.isEmpty()) return@withContext ""
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
        if (clienteId.isBlank() || sucursalId.isBlank()) return@withContext ""

        val simbolo = MonedaHelper.simboloMoneda()
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val invCol = FarmadonPaths.inventario(firestore, clienteId, sucursalId)
        val movCol = FarmadonPaths.movimientos(firestore, clienteId, sucursalId)

        val bloques = ids.mapNotNull { pid ->
            runCatching {
                val prodSnap = invCol.document(pid).get().await()
                val molde = if (prodSnap.exists()) ProductoParser.parseToMolde(prodSnap) else null
                if (molde == null) return@runCatching null

                val movSnap = movCol.whereEqualTo("productoId", pid).limit(30).get().await()
                val movimientos = movSnap.documents
                    .mapNotNull { mapMovimiento(it, pid) }
                    .sortedByDescending { it.fechaMs }

                val analitica = AnaliticaRotacionHelper.calcular(molde, movimientos)
                val met = analitica.metricasFinancieras

                val lotesDetalle = if (molde.lotes.isEmpty()) {
                    "  Sin lotes registrados."
                } else {
                    molde.lotes.values.joinToString("\n") { l ->
                        val prov = l.proveedorNombre.ifBlank { "Sin Proveedor" }
                        val fact = l.nroFactura.ifBlank { "sin factura" }
                        val orig = l.origen.ifBlank { "no especificado" }
                        val dispHumano = FormatoCantidadInventario.formatear(l.cantidad, molde)
                        val bloqHumano = FormatoCantidadInventario.formatear(l.cantidadBloqueada, molde)
                        val bloq = if (l.cantidadBloqueada > 0.001) {
                            " | RETENIDO=$bloqHumano (${l.motivoBloqueo.ifBlank { "sin motivo" }})"
                        } else ""
                        val esFactFormal = ProductoParser.esFacturaFormal(l.nroFactura)
                        // Sin permiso de costos no salen costo, documento ni
                        // factura formal del lote: ni siquiera llegan al modelo.
                        val segCostos = if (incluirCostos) {
                            " | costo=$simbolo${l.costoCompraUnitario} | doc=$fact | facturaFormal=$esFactFormal"
                        } else {
                            ""
                        }
                        "  * Lote ${l.numero.ifBlank { "-" }} ($dispHumano): disp=$dispHumano$bloq | vence=${l.vencimiento.ifBlank { "-" }}$segCostos | prov=$prov | ventas=${l.ventasRegistradas} | origen=$orig"
                    }
                }

                val movsDetalle = if (movimientos.isEmpty()) {
                    "  Sin movimientos recientes."
                } else {
                    movimientos.take(8).joinToString("\n") { m ->
                        val f = if (m.fechaMs > 0L) sdf.format(Date(m.fechaMs)) else m.fecha
                        val mot = m.motivo.ifBlank { m.referencia }.take(40)
                        "  * [$f] ${m.tipo}: cant=${m.cantidad} (${m.presentacionNombre.ifBlank { m.unidadVisual }}) ${if (mot.isNotBlank()) "· $mot" else ""}"
                    }
                }

                val margenTxt = if (!met.costoPorDefinir && met.precioCompra > 0.001) {
                    "${met.margenPorcentaje.roundToInt()}% (costo $simbolo${met.precioCompra}, venta $simbolo${met.precioVenta})"
                } else {
                    "Sin costo real registrado (venta $simbolo${met.precioVenta})"
                }

                val presDetalle = if (molde.presentaciones.isEmpty()) {
                    "  * ${molde.empaque.ifBlank { "Principal" }}: $simbolo${String.format(Locale.US, "%.2f", molde.precioVenta)}"
                } else {
                    molde.presentaciones.joinToString("\n") { p ->
                        val nom = p.nombre.ifBlank { p.empaque }.ifBlank { "Presentación" }
                        val eq = if (p.cantidad > 0.001 && p.unidadMedida.isNotBlank()) " (${p.cantidad} ${p.unidadMedida})" else ""
                        "  * $nom$eq: venta=$simbolo${String.format(Locale.US, "%.2f", p.precioventa)}"
                    }
                }

                // Sin permiso de costos tampoco viaja la rotación monetizada.
                val segRotacion = if (incluirCostos) {
                    "- Ventas últimos 30 días: ${analitica.totalConsumoFisico30Dias} (${analitica.ventasNetas30Dias} ventas netas) | Margen: $margenTxt"
                } else {
                    "- Rotación y margen: reservados para quien tiene permiso de costos."
                }
                """
                PRODUCTO INVESTIGADO: ${molde.nameOrNombre()} (id=${molde.indice})
                - Ubicación: ${molde.ubicacion.ifBlank { "sin ubicación" }} | Proveedor habitual: ${molde.proveedorBaseNombre.ifBlank { "sin asignar" }}
                - Stock vendible: ${molde.stockVendible} | Mínimo: ${molde.stockMinimoBase}
                $segRotacion
                - Presentaciones y precios reales:
                $presDetalle
                - Lotes reales:
                $lotesDetalle
                - Últimos movimientos reales:
                $movsDetalle
                """.trimIndent()
            }.getOrNull()
        }

        bloques.joinToString("\n\n")
    }

    /**
     * Lee proveedores reales, facturas de compra pendientes de pago y reclamos abiertos
     * de la sede activa (consulta puntual sin listeners).
     */
    suspend fun investigarComprasYProveedores(): String = withContext(Dispatchers.IO) {
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
        if (clienteId.isBlank() || sucursalId.isBlank()) return@withContext ""

        val simbolo = MonedaHelper.simboloMoneda()
        // La agenda maestra puede tardar su primera sincronización: si el
        // primer intento vence sin datos, se reintenta una vez (la segunda
        // lectura ya sale de la agenda sincronizada del proceso). Jamás se
        // concluye "no hay proveedores" por un solo empate de tiempo.
        var proveedores: List<com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor> = emptyList()
        var intentosAgenda = 0
        while (proveedores.isEmpty() && intentosAgenda < 2) {
            val proveedoresEstado = runCatching {
                withTimeoutOrNull(4000L) {
                    ProveedorRepository().observarProveedoresEstado()
                        .first { it !is EstadoCatalogo.Cargando }
                }
            }.getOrNull()
            proveedores = (proveedoresEstado as? EstadoCatalogo.Disponible)?.items.orEmpty()
            intentosAgenda++
        }
        val provTxt = if (proveedores.isEmpty()) {
            "Sin proveedores registrados."
        } else {
            proveedores.take(25).joinToString(", ") { p ->
                if (p.idFiscal.isNotBlank()) "${p.nombre} (provId=${p.id}, ruc=${p.idFiscal})" else "${p.nombre} (provId=${p.id})"
            }
        }

        val facturasSnap = runCatching {
            FarmadonPaths.comprasFacturas(firestore, clienteId, sucursalId).limit(30).get().await()
        }.getOrNull()
        val facturasPendientes = facturasSnap?.documents.orEmpty().mapNotNull { doc ->
            val d = doc.data ?: return@mapNotNull null
            val estado = (d["estado"] as? String).orEmpty().uppercase()
            val saldo = (d["saldoPendiente"] as? Number)?.toDouble()
                ?: (d["total"] as? Number)?.toDouble() ?: 0.0
            val pagada = (d["pagada"] as? Boolean) ?: (estado == "PAGADA" || estado == "ANULADA")
            if (!pagada && estado != "ANULADA" && saldo > 0.01) {
                val nro = (d["numeroFactura"] as? String).orEmpty().ifBlank { doc.id }
                val prov = (d["proveedorNombre"] as? String).orEmpty().ifBlank { "Proveedor" }
                val vence = (d["fechaVencimiento"] as? String).orEmpty()
                "  * Factura $nro ($prov): saldo $simbolo${String.format(Locale.US, "%.2f", saldo)}${if (vence.isNotBlank()) " · vence $vence" else ""}"
            } else null
        }.take(10)

        val reclamosSnap = runCatching {
            FarmadonPaths.reclamosProveedores(firestore, clienteId, sucursalId).limit(20).get().await()
        }.getOrNull()
        val reclamosAbiertos = reclamosSnap?.documents.orEmpty().mapNotNull { doc ->
            val d = doc.data ?: return@mapNotNull null
            val estado = (d["estado"] as? String).orEmpty().uppercase()
            if (estado != "CERRADO" && estado != "RESUELTO" && estado != "ANULADO") {
                val prov = (d["proveedorNombre"] as? String).orEmpty().ifBlank { "Proveedor" }
                val prodId = (d["productoId"] as? String).orEmpty()
                val prod = (d["productoNombre"] as? String).orEmpty()
                val lote = (d["loteNumero"] as? String).orEmpty()
                val cant = (d["cantidadDevuelta"] as? Number)?.toDouble() ?: 0.0
                val monto = (d["montoTotal"] as? Number)?.toDouble() ?: 0.0
                val fact = (d["facturaOrigen"] as? String).orEmpty()
                val mot = (d["motivo"] as? String).orEmpty()
                "  * reclamoId=${doc.id} | productId=$prodId | producto=$prod | lote=$lote | cant=$cant | monto=$simbolo${String.format(Locale.US, "%.2f", monto)} | prov=$prov | factura=${fact.ifBlank { "sin factura" }} | estado=$estado${if (mot.isNotBlank()) " | motivo=$mot" else ""}"
            } else null
        }.take(10)

        buildString {
            appendLine("PROVEEDORES ACTIVOS EN ESTA SEDE:")
            appendLine("  $provTxt")
            appendLine("FACTURAS POR PAGAR:")
            if (facturasPendientes.isEmpty()) appendLine("  Ninguna pendiente.") else facturasPendientes.forEach { appendLine(it) }
            appendLine("RECLAMOS A PROVEEDORES ABIERTOS:")
            if (reclamosAbiertos.isEmpty()) appendLine("  Ninguno abierto.") else reclamosAbiertos.forEach { appendLine(it) }
        }.trim()
    }

    suspend fun investigarProductosMasRecientes(limite: Int = 5): Pair<List<PharmProduct>, String> = withContext(Dispatchers.IO) {
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
        if (clienteId.isBlank() || sucursalId.isBlank()) return@withContext emptyList<PharmProduct>() to ""

        val invCol = FarmadonPaths.inventario(firestore, clienteId, sucursalId)
        val consulta = invCol.orderBy("creadoEn", Query.Direction.DESCENDING).limit(limite.toLong())
        val snap = runCatching { consulta.get(Source.SERVER).await() }
            .getOrElse { runCatching { consulta.get().await() }.getOrNull() }
            ?: return@withContext emptyList<PharmProduct>() to ""

        val recientes = snap.documents.mapNotNull { ProductoParser.parseToPharm(it) }
        if (recientes.isEmpty()) return@withContext emptyList<PharmProduct>() to ""

        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val resumen = buildString {
            appendLine("PRODUCTOS MÁS RECIENTES EN VIVO (ordenados del más reciente al más antiguo):")
            recientes.forEachIndexed { idx, p ->
                val fechaTxt = if (p.createdAtTimestamp > 0L) sdf.format(Date(p.createdAtTimestamp)) else "recién creado"
                val estadoTxt = if (p.activo) "Activo" else "Pausado"
                appendLine(
                    "  ${idx + 1}. id=${p.id} | nombre=${p.name} | creado=$fechaTxt | stock=${p.stockHumanReadable.ifBlank { p.stockFisico.toString() }} | estado=$estadoTxt | prov=${p.proveedor.ifBlank { "sin proveedor" }}"
                )
            }
        }.trim()
        recientes to resumen
    }

    private fun com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos.nameOrNombre(): String =
        nombre.ifBlank { indice }

    private fun mapMovimiento(doc: DocumentSnapshot, productId: String): MovimientoInventario? {
        val data = doc.data ?: return null
        return MovimientoInventario(
            id = doc.id,
            productoId = (data["productoId"] as? String) ?: productId,
            tipo = (data["tipo"] as? String).orEmpty(),
            cantidad = (data["cantidad"] as? Number)?.toDouble() ?: 0.0,
            cantidadTotal = (data["cantidadTotal"] as? Number)?.toDouble() ?: 0.0,
            referencia = (data["referencia"] as? String).orEmpty(),
            loteNumero = (data["loteNumero"] as? String).orEmpty(),
            fecha = (data["fecha"] as? String).orEmpty(),
            fechaMs = (data["fechaMs"] as? Number)?.toLong() ?: 0L,
            unidadVisual = (data["unidadVisual"] as? String).orEmpty(),
            presentacionNombre = (data["presentacionNombre"] as? String).orEmpty(),
            motivo = (data["motivo"] as? String).orEmpty(),
            anulada = (data["anulada"] as? Boolean) ?: false,
            corregida = (data["corregida"] as? Boolean) ?: false
        )
    }
}
