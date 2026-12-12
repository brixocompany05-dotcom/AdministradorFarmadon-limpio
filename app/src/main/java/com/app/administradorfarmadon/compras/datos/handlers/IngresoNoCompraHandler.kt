package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.AjusteContrato
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Handler interno especializado para AplicarIngresoNoCompra (R1, R3, R5.1, R14).
 * Gobierna el ingreso de muestras, donaciones, sobrantes e inventario inicial:
 * 1. Muestras/donaciones/sobrantes tienen costo 0 y no generan deuda con proveedor.
 * 2. Muestras, donaciones y cargas iniciales no pueden mezclarse dentro de un lote
 *    comercial ya existente. El SOBRANTE de un conteo físico SÍ puede: suma las
 *    unidades encontradas al mismo lote (es el mismo lote físico) y conserva
 *    intactos su factura, costos, origen y valorización.
 * 3. Inventario inicial permite registrar costo real si se conoce; de lo contrario queda en 0.
 * 4. Motivo obligatorio (mínimo 5 caracteres).
 * 5. Escritura atómica de producto, lote, kardex de movimientos y journal de operaciones_compras.
 */
internal object IngresoNoCompraHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.IngresoNoCompra,
        huella: String
    ): ResultadoOperacionFinanciera {
        val loteLimpio = cmd.loteNumero.trim().uppercase()
        if (cmd.productId.isBlank() || loteLimpio.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El producto y el número de lote son obligatorios."),
                "El producto y el número de lote son obligatorios."
            )
        }
        if (!cmd.cantidad.isFinite() || cmd.cantidad <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La cantidad debe ser un número válido mayor a 0."),
                "La cantidad debe ser un número válido mayor a 0."
            )
        }
        if (!cmd.costoUnitario.isFinite() || cmd.costoUnitario < 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El costo unitario debe ser un número válido mayor o igual a 0."),
                "El costo unitario debe ser un número válido mayor o igual a 0."
            )
        }
        if (cmd.motivo.trim().length < 5) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo debe tener al menos 5 caracteres."),
                "El motivo debe tener al menos 5 caracteres."
            )
        }
        val vtoNorm = FechaVencimientoHelper.normalizar(cmd.vencimiento.trim())
            ?: return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La fecha de vencimiento no es válida (formato MM/AAAA)."),
                "La fecha de vencimiento no es válida (formato MM/AAAA)."
            )
        val dias = FechaVencimientoHelper.diasHastaVencer(vtoNorm)
            ?: return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La fecha de vencimiento no es válida."),
                "La fecha de vencimiento no es válida."
            )
        if (dias <= 0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La fecha de vencimiento ya está vencida."),
                "La fecha de vencimiento ya está vencida."
            )
        }

        // Alias semántico: «carga inicial» ES el inventario inicial. Nadie se
        // bloquea por un sinónimo: se normaliza (sin tildes/guiones) y se mapea.
        val tipoCrudo = Normalizer
            .normalize(cmd.tipo.trim().uppercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[\\s-]+"), "_")
        val tipoLimpio = if (tipoCrudo == "CARGA_INICIAL") "INVENTARIO_INICIAL" else tipoCrudo
        if (tipoLimpio !in listOf("MUESTRA", "DONACION", "SOBRANTE", "INVENTARIO_INICIAL", "CANJE")) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Tipo de ingreso no comercial no reconocido: ${cmd.tipo}"),
                "Tipo de ingreso no comercial no reconocido: ${cmd.tipo}"
            )
        }

        val tiendaRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val productRef = tiendaRef.collection("inventario").document(cmd.productId)
        val movRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())

        val ahoraMs = HoraServidor.ahoraMs()
        val fechaLegible = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(ahoraMs))

        // El inventario inicial, la reposición de un canje y el sobrante de conteo
        // conservan el costo real/referencial del producto. Muestras y donaciones entran en 0.
        val costoUnitarioFinal = if (tipoLimpio in listOf("INVENTARIO_INICIAL", "CANJE", "SOBRANTE")) {
            cmd.costoUnitario.coerceAtLeast(0.0)
        } else {
            0.0
        }

        val journalData = AjusteContrato.journalIngreso(
            operacionId = cmd.operacionId,
            tipoLimpio = tipoLimpio,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            productoId = cmd.productId,
            productoNombre = cmd.productoNombre,
            loteNumero = loteLimpio,
            cantidad = cmd.cantidad,
            costoUnitario = costoUnitarioFinal,
            proveedorNombre = cmd.proveedorNombre.trim().ifBlank { "Sin proveedor identificado" },
            motivo = cmd.motivo.trim(),
            huella = huella,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            usuarioRol = cmd.usuarioRol,
            ahoraMs = ahoraMs
        )

        return try {
            db.runTransaction { tx ->
                // 1. Idempotencia y journal durable
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("El ingreso no comercial ya fue registrado previamente.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                // 2. Producto
                val productSnap = tx.get(productRef)
                if (!productSnap.exists()) {
                    throw IllegalStateException("El producto '${cmd.productoNombre}' no existe en inventario.")
                }

                val currentLotes = (productSnap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()

                val resLote = FechaVencimientoHelper.resolverLote(currentLotes, loteLimpio)
                val keyLoteDestino = resLote?.first ?: FechaVencimientoHelper.llaveLote(loteLimpio)
                val loteActual = resLote?.second as? Map<*, *>

                // Un SOBRANTE sobre un lote existente es la corrección de un
                // conteo: suma unidades al MISMO lote sin tocar su compra.
                val esSobranteSobreLote = tipoLimpio == "SOBRANTE" && loteActual != null
                var comerciales: Map<String, Any> = emptyMap()

                if (loteActual != null) {
                    val facActual = ProductoParser.leerFacturaLote(loteActual)
                    val esFormal = ProductoParser.esFacturaFormal(facActual)
                    val costoCompraActual = (loteActual["costoCompra"] as? Number)?.toDouble() ?: 0.0
                    val costoUnitarioActual = (loteActual["costoUnitario"] as? Number)?.toDouble() ?: 0.0
                    val origenLote = (loteActual["origen"] as? String).orEmpty()

                    // Reglas 5, 6 y 7: muestras, donaciones y cargas iniciales no
                    // se mezclan en un lote comprado. El sobrante de un conteo sí:
                    // es el mismo lote físico y su identidad comercial se conserva.
                    val esComercial = esFormal || costoCompraActual > 0.0 || costoUnitarioActual > 0.0 ||
                            origenLote.startsWith("COMPRA") || origenLote.startsWith("RECEPCION")

                    if (esComercial && !esSobranteSobreLote) {
                        throw IllegalArgumentException("El lote $loteLimpio ya está valorizado o pertenece a una compra. Para no alterar costos ni mezclar inventario, usa un número de lote distinto para esta mercancía.")
                    }

                    if (esSobranteSobreLote) {
                        val identidad = identidadComercial(loteActual)
                        // Si el lote es viejo y no guardaba la marca, se deduce de
                        // su propia compra: jamás se valoriza en cero un lote que
                        // sí tiene costo o factura.
                        comerciales = if ("noValorizado" in identidad) {
                            identidad
                        } else {
                            identidad + ("noValorizado" to !esComercial)
                        }
                    }

                    val vencimientoOriginal = (loteActual["vencimiento"] as? String)?.takeIf { it.isNotBlank() }
                    if (vencimientoOriginal != null && vencimientoOriginal != vtoNorm) {
                        throw IllegalArgumentException("El lote $loteLimpio ya existe con vencimiento $vencimientoOriginal. Si es el mismo lote, usa esa fecha.")
                    }
                }

                val vencimientoFinal = (loteActual?.get("vencimiento") as? String)?.takeIf { it.isNotBlank() } ?: vtoNorm
                val cantidadAnterior = (loteActual?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                val nuevaCantidad = cantidadAnterior + cmd.cantidad

                // Solo muestras y donaciones nacen no valorizadas; un sobrante de conteo
                // es inventario real de la farmacia aunque su costo esté por definir.
                val esNoValorizado = tipoLimpio in listOf("MUESTRA", "DONACION")

                val proveedorFinal = cmd.proveedorNombre.trim().ifBlank {
                    (loteActual?.get("proveedor") as? String)?.takeIf { it.isNotBlank() } ?: "Sin proveedor identificado"
                }
                val proveedorIdFinal = cmd.proveedorId.trim().ifBlank {
                    (loteActual?.get("proveedorId") as? String)?.takeIf { it.isNotBlank() } ?: ""
                }

                @Suppress("UNCHECKED_CAST")
                val entradas = ((loteActual?.get("entradas") as? List<*>)?.filterIsInstance<Map<String, Any>>()?.toMutableList()
                    ?: mutableListOf())
                entradas.add(
                    AjusteContrato.entradaLote(
                        fechaLegible = fechaLegible,
                        fechaMs = ahoraMs,
                        tipo = tipoLimpio,
                        motivo = cmd.motivo.trim(),
                        cantidad = cmd.cantidad,
                        costoUnitario = costoUnitarioFinal,
                        proveedorNombre = proveedorFinal
                    )
                )

                // Valores conservados del lote anterior (solo existen si ya estaba).
                val preservados = mutableMapOf<String, Any>()
                (loteActual?.get("cantidadBloqueada") as? Number)?.let { preservados["cantidadBloqueada"] = it.toDouble() }
                (loteActual?.get("ventasRegistradas") as? Number)?.let { preservados["ventasRegistradas"] = it.toDouble() }
                // Un lote retirado que recibe stock vuelve a estar activo: conservar
                // "RETIRADO" dejaría unidades vendibles con marca de retiro (R14, R25).
                val estadoSanitarioActual = (loteActual?.get("estadoSanitario") as? String)?.trim().orEmpty()
                if (estadoSanitarioActual.isNotBlank() &&
                    !estadoSanitarioActual.equals("RETIRADO", ignoreCase = true)
                ) {
                    preservados["estadoSanitario"] = estadoSanitarioActual
                }
                loteActual?.get("motivoBloqueo")?.let { preservados["motivoBloqueo"] = it }
                loteActual?.get("fechaIngreso")?.let { preservados["fechaIngreso"] = it }
                loteActual?.get("createdAt")?.let { preservados["createdAt"] = it }
                val loteIngresado = AjusteContrato.loteIngreso(
                    loteNumero = loteLimpio,
                    vencimiento = vencimientoFinal,
                    cantidad = nuevaCantidad,
                    proveedor = proveedorFinal,
                    proveedorId = proveedorIdFinal,
                    entradas = entradas,
                    costoUnitario = costoUnitarioFinal,
                    noValorizado = esNoValorizado,
                    origen = tipoLimpio,
                    ahoraMs = ahoraMs,
                    preservados = preservados,
                    esNuevo = loteActual == null,
                    comerciales = comerciales
                ).toMutableMap()
                // Trazabilidad de la reposición: el lote de canje debe poder
                // distinguirse de una compra o de una carga manual.
                if (tipoLimpio == "CANJE") {
                    loteIngresado["esCanje"] = true
                    if (cmd.reclamoId.isNotBlank()) {
                        loteIngresado["reclamoId"] = cmd.reclamoId.trim()
                    }
                    if (cmd.facturaOrigen.isNotBlank()) {
                        loteIngresado["factura"] = cmd.facturaOrigen.trim()
                        loteIngresado["nroFactura"] = cmd.facturaOrigen.trim()
                    }
                }
                currentLotes[keyLoteDestino] = loteIngresado

                // Paquete de stock único: mismos totales y marca en todos los caminos.
                val updatesProducto = StockLotesContrato.paqueteStock(currentLotes)
                val stockAnteriorKardex = productSnap.getDouble("stockTotal")
                    ?: productSnap.getDouble("stock")
                    ?: 0.0
                val stockResultanteKardex = (updatesProducto["stockTotal"] as? Number)?.toDouble()
                    ?: (updatesProducto["stock"] as? Number)?.toDouble()
                    ?: 0.0
                // Puntero de lote prioritario: no dejarlo huérfano si el lote no existe
                val prioId = productSnap.getString("lotePrioritarioId")?.trim().orEmpty()
                if (prioId.isNotBlank() && !currentLotes.containsKey(prioId)) {
                    StockLotesContrato.limpiarLotePrincipal(updatesProducto)
                }
                tx.update(productRef, updatesProducto)

                // Kardex
                val movData = AjusteContrato.kardexIngreso(
                    movId = movRef.id,
                    tipoLimpio = tipoLimpio,
                    productoId = cmd.productId,
                    productoNombre = cmd.productoNombre,
                    empaque = cmd.empaque,
                    cantidad = cmd.cantidad,
                    costoTotal = costoUnitarioFinal * cmd.cantidad,
                    costoUnitario = costoUnitarioFinal,
                    loteNumero = loteLimpio,
                    vencimiento = vencimientoFinal,
                    esLoteExistente = loteActual != null,
                    proveedorNombre = proveedorFinal,
                    usuarioEmail = cmd.usuarioEmail,
                    usuarioNombre = cmd.usuarioNombre,
                    motivo = cmd.motivo.trim(),
                    ahoraMs = ahoraMs,
                    stockAnterior = stockAnteriorKardex,
                    stockResultante = stockResultanteKardex
                )
                tx.set(movRef, movData)
                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Entrada no comercial de ${cmd.cantidad} unidades registrada con éxito.")
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al registrar la entrada no comercial.",
                mensajeFallbackReintentable = "Error de conexión con el servidor. Puedes reintentar la operación."
            )
        }
    }

    /**
     * Copia la identidad comercial del lote para no reescribirla al sumar.
     *
     * Un sobrante de conteo agrega unidades al mismo lote físico, pero la
     * factura, los costos, el origen y la valorización de la compra original
     * siguen siendo suyos: estas llaves mandan sobre las de base al armar el
     * lote (R5.1/R25).
     *
     * @param lote Mapa real del lote tal como está en Firestore.
     * @return Solo las llaves comerciales que existen con valor útil.
     */
    private fun identidadComercial(lote: Map<*, *>): Map<String, Any> {
        val datos = linkedMapOf<String, Any>()
        ProductoParser.leerFacturaLote(lote)
            .takeIf { it.isNotBlank() }
            ?.let { datos["factura"] = it }
        (lote["nroFactura"] as? String)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { datos["nroFactura"] = it }
        listOf("costoCompra", "costoUnitario", "costoCompraUnitario", "costoUnitarioReal").forEach { llave ->
            (lote[llave] as? Number)
                ?.toDouble()
                ?.takeIf { it > 0.0 }
                ?.let { datos[llave] = it }
        }
        (lote["noValorizado"] as? Boolean)?.let { datos["noValorizado"] = it }
        // El origen se deriva de los hechos, no del texto anterior: un lote con
        // factura formal o costo real nació de una compra, aunque un ajuste
        // viejo haya dejado escrito "SOBRANTE". Así un sobrante nunca reescribe
        // la identidad comercial del lote (R25).
        val esCanje = (lote["esCanje"] as? Boolean) == true ||
            (lote["reclamoId"] as? String)?.isNotBlank() == true
        val tieneCosto = listOf("costoCompra", "costoUnitario", "costoCompraUnitario", "costoUnitarioReal")
            .any { ((lote[it] as? Number)?.toDouble() ?: 0.0) > 0.0 }
        val origenReal = when {
            esCanje -> "CANJE"
            ProductoParser.esLoteFormal(lote) || tieneCosto -> "COMPRA"
            else -> (lote["origen"] as? String)?.trim().orEmpty()
        }
        if (origenReal.isNotBlank()) datos["origen"] = origenReal
        return datos
    }
}
