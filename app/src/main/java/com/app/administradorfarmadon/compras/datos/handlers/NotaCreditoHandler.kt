package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.datos.PedidoContrato
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.CatalogoMotivosNotaCredito
import com.app.administradorfarmadon.compras.logica.textoDecimalCorto
import com.app.administradorfarmadon.compras.recepcion.datos.RecepcionContrato
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.saldoafavor.datos.ContratoSaldoProveedor
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository
import com.app.administradorfarmadon.inventario.compartido.logica.FacturaContrato
import com.app.administradorfarmadon.inventario.compartido.modelo.LineaAjusteFactura
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler canónico para RegistrarNotaCreditoFactura (R1, R3, R5.1, R14).
 * Orden estricto de lecturas antes de escrituras:
 * 1. journal (operaciones_compras);
 * 2. factura (compras_facturas);
 * 3. proveedor (proveedores), si la nota genera crédito a favor;
 * 4. pedido (pedidosAbiertos / pedidosHistorial), si la factura proviene de una orden.
 * 5. Escrituras conjuntas y atómicas: ajuste de factura, crédito de proveedor, pedido y journal.
 * La salida física se registra exclusivamente en Inventario; la NC jamás descuenta stock físico.
 */
internal object NotaCreditoHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.RegistrarNotaCreditoFactura,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.facturaId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El ID de la factura es obligatorio."),
                "El ID de la factura es obligatorio."
            )
        }
        val numDoc = cmd.numeroDocumento.trim().uppercase()
        if (numDoc.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El número de la nota de crédito es obligatorio."),
                "El número de la nota de crédito es obligatorio."
            )
        }
        if (cmd.monto <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El monto de la nota de crédito debe ser mayor a 0."),
                "El monto de la nota de crédito debe ser mayor a 0."
            )
        }
        if (!cmd.monto.isFinite()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El monto de la nota de crédito no es válido."),
                "El monto de la nota de crédito no es válido."
            )
        }
        if (cmd.motivo.trim().length < 5) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo debe tener al menos 5 caracteres."),
                "El motivo debe tener al menos 5 caracteres."
            )
        }
        if (!CatalogoMotivosNotaCredito.esValido(cmd.motivo)) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo de la nota de crédito no pertenece al catálogo."),
                "El motivo de la nota de crédito no pertenece al catálogo."
            )
        }

        val tiendaRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
        val docRef = FarmadonPaths.comprasFacturas(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.facturaId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)

        // Normaliza la nota a una lista de líneas. Si el cliente viejo manda una
        // sola línea, se convierte a lista; si manda varias, se agrupan por
        // producto + lote + presentación para no duplicar filas (R25).
        val lineasSolicitadas: List<ComandoOperacionCompras.LineaNotaCredito> = when {
            cmd.lineas.isNotEmpty() -> cmd.lineas
                .groupBy {
                    "${it.productoId.trim().lowercase()}|" +
                        "${it.loteNumero.trim().uppercase()}|${it.empaque.trim().uppercase()}|" +
                        "${it.presentacion.trim().uppercase()}"
                }
                .values
                .map { grupo ->
                    val base = grupo.first()
                    base.copy(
                        cantidad = grupo.sumOf { it.cantidad },
                        cantidadEnEmpaque = grupo.sumOf { it.cantidadEnEmpaque }
                    )
                }
            cmd.productoId.isNotBlank() -> listOf(
                ComandoOperacionCompras.LineaNotaCredito(
                    productoId = cmd.productoId,
                    productoNombre = cmd.productoNombre,
                    loteNumero = cmd.loteNumero,
                    cantidad = cmd.cantidad
                )
            )
            else -> emptyList()
        }
        if (lineasSolicitadas.any { it.productoId.isBlank() || !it.cantidad.isFinite() || it.cantidad <= 0.0 }) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Cada línea de la nota debe tener producto y cantidad mayor a 0."),
                "Cada línea de la nota debe tener producto y cantidad mayor a 0."
            )
        }

        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = "REGISTRAR_NOTA_CREDITO",
            operacionId = cmd.operacionId,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            huella = huella,
            fechaMs = ahoraMs,
            fechaLegible = fechaLegible,
            datosAdicionales = mapOf(
                "facturaId" to cmd.facturaId,
                "numeroDocumento" to numDoc,
                "monto" to cmd.monto,
                "lineas" to lineasSolicitadas.map {
                    mapOf(
                        "productoId" to it.productoId,
                        "productoNombre" to it.productoNombre,
                        "empaque" to it.empaque,
                        "loteNumero" to it.loteNumero,
                        "cantidad" to it.cantidad,
                        "presentacion" to it.presentacion,
                        "cantidadEnEmpaque" to it.cantidadEnEmpaque,
                        "contenidoPresentacion" to it.contenidoPresentacion,
                        "unidadContenido" to it.unidadContenido
                    )
                }
            )
        )

        return try {
            db.runTransaction { tx ->
                // 1. Lectura del registro durable de operaciones (R14)
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("La nota de crédito $numDoc ya estaba registrada; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                // 2. Lectura y validación de la factura
                val snapFactura = tx.get(docRef)
                if (!snapFactura.exists()) throw IllegalStateException("La factura no existe.")
                val fact = FacturaCompraRepository.mapear(snapFactura)
                    ?: throw IllegalStateException("No se pudo leer la factura.")

                // Validación de pertenencia multi-tenant y multi-sede (R1)
                if (fact.farmaciaId.isNotBlank() && fact.farmaciaId != cmd.farmaciaId) {
                    throw SecurityException("Aislamiento de farmacia: la factura pertenece a otra farmacia.")
                }
                if (fact.sucursalId.isNotBlank() && fact.sucursalId != cmd.sucursalId) {
                    throw SecurityException("Aislamiento de sede: la factura pertenece a otra sucursal.")
                }

                if (fact.esAnulada) throw IllegalStateException("No se puede ajustar una factura anulada.")
                if (fact.totalPapel <= CalculoFinancieroFactura.TOLERANCIA_RESIDUO) throw IllegalStateException("La factura no tiene un importe válido para aplicar una nota de crédito.")

                // Idempotencia dentro de la factura por número y por ID
                val ajusteMismoNumero = fact.ajustesFactura.firstOrNull {
                    it.numeroDocumento.trim().equals(numDoc, ignoreCase = true)
                }
                if (ajusteMismoNumero != null && ajusteMismoNumero.id != cmd.operacionId) {
                    return@runTransaction ResultadoOperacionFinanciera.Conflicto(
                        "La nota de crédito $numDoc ya está registrada en esta factura con otro identificador."
                    )
                }

                val ajusteMismoId = fact.ajustesFactura.firstOrNull { it.id == cmd.operacionId }
                if (ajusteMismoId != null) {
                    val coincide = if (ajusteMismoId.huella.isNotBlank()) {
                        ajusteMismoId.huella == huella
                    } else {
                        CalculoFinancieroFactura.sonMontosEquivalentes(ajusteMismoId.monto, cmd.monto) &&
                            ajusteMismoId.numeroDocumento.trim().equals(numDoc, ignoreCase = true)
                    }
                    return@runTransaction if (coincide) {
                        ResultadoOperacionFinanciera.YaAplicada("La nota de crédito $numDoc ya estaba registrada; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una nota de crédito con el mismo identificador pero distintos datos.")
                    }
                }

                val totalAjustesActual = fact.totalAjustes
                val maximoAjustable = (fact.totalPapel - totalAjustesActual).coerceAtLeast(0.0)
                if (cmd.monto > maximoAjustable + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                    throw IllegalArgumentException(
                        "La nota de crédito de ${String.format(Locale.US, "%.2f", cmd.monto)} supera el total ajustable de ${String.format(Locale.US, "%.2f", maximoAjustable)}."
                    )
                }

                // Una devolución total acredita todo el saldo pendiente de la factura.
                if (CatalogoMotivosNotaCredito.exigeFacturaCompleta(cmd.motivo) &&
                    !CalculoFinancieroFactura.sonMontosEquivalentes(cmd.monto, maximoAjustable)
                ) {
                    throw IllegalArgumentException(
                        "La devolución total debe acreditar el saldo completo de la factura (" +
                            String.format(Locale.US, "%.2f", maximoAjustable) + ")."
                    )
                }

                // Los motivos físicos exigen líneas; los de dinero no.
                if (CatalogoMotivosNotaCredito.exigeProducto(cmd.motivo) && lineasSolicitadas.isEmpty()) {
                    throw IllegalArgumentException(
                        "El motivo '${cmd.motivo}' exige elegir al menos un producto y su cantidad."
                    )
                }
                if (CatalogoMotivosNotaCredito.soloMonto(cmd.motivo) && lineasSolicitadas.isNotEmpty()) {
                    throw IllegalArgumentException(
                        "El motivo '${cmd.motivo}' ajusta dinero, no unidades: no debe llevar productos."
                    )
                }
                if (CatalogoMotivosNotaCredito.exigeFacturaCompleta(cmd.motivo) && lineasSolicitadas.isNotEmpty()) {
                    throw IllegalArgumentException(
                        "La devolución total se registra como monto completo, sin líneas de producto."
                    )
                }

                // Valida cada línea y construye el rastro físico de la nota.
                val lineasAjuste = mutableListOf<LineaAjusteFactura>()
                var montoLineas = 0.0
                for (linea in lineasSolicitadas) {
                    val item = CalculoFinancieroFactura.buscarItemFactura(
                        items = fact.items,
                        productoId = linea.productoId,
                        loteNumero = linea.loteNumero,
                        empaque = linea.empaque
                    ) ?: throw IllegalArgumentException(
                        "El producto '${linea.productoNombre.ifBlank { linea.productoId }}' no existe en esta factura."
                    )

                    // El documento fiscal no puede salir por cero: si el costo del
                    // proveedor no está capturado, se corrige la factura primero.
                    if (item.costoUnitario <= 0.0) {
                        throw IllegalArgumentException(
                            "El costo del proveedor para '${item.productoNombre}' es cero. " +
                                "Corrige el costo de la factura antes de emitir la nota."
                        )
                    }

                    val presentacionVisible = linea.presentacion.trim()
                        .ifBlank { item.empaque.trim().ifBlank { "Unidad" } }
                    val contenidoPresentacion = if (linea.contenidoPresentacion > 0.0) {
                        linea.contenidoPresentacion
                    } else {
                        CalculoFinancieroFactura.contenidoDePresentacion(item, presentacionVisible)
                    }
                    val cantidadEmpaque = if (linea.cantidadEnEmpaque > 0.0) {
                        linea.cantidadEnEmpaque
                    } else {
                        CalculoFinancieroFactura.cantidadEnEmpaqueFacturado(
                            item = item,
                            cantidad = linea.cantidad,
                            contenidoPresentacion = contenidoPresentacion
                        )
                    }
                    val costoPresentacion = CalculoFinancieroFactura.costoUnitarioPresentacion(
                        item = item,
                        contenidoPresentacion = contenidoPresentacion
                    )
                    // El monto nace SIEMPRE del costo del proveedor y de la
                    // cantidad convertida al empaque facturado; nunca del precio
                    // de venta ni de un costo que mande la pantalla (R1, R13).
                    val montoEsperado = CalculoFinancieroFactura.redondear2(
                        cantidadEmpaque * item.costoUnitario
                    )
                    if (montoEsperado <= 0.0) {
                        throw IllegalArgumentException(
                            "La línea de '${item.productoNombre}' no tiene un monto real que acreditar."
                        )
                    }
                    montoLineas = CalculoFinancieroFactura.redondear2(montoLineas + montoEsperado)

                    if (CalculoFinancieroFactura.esPresentacionDiscreta(presentacionVisible) &&
                        kotlin.math.abs(linea.cantidad - kotlin.math.round(linea.cantidad)) >
                        CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
                    ) {
                        throw IllegalArgumentException(
                            "La cantidad de '${item.productoNombre}' debe ser un número entero de " +
                                "$presentacionVisible."
                        )
                    }

                    val maxAcreditable = CalculoFinancieroFactura.calcularMaximoAcreditableItem(
                        cantidadComprada = item.cantidadComprada,
                        cantidadTotal = item.cantidadTotal
                    )
                    val yaAjustado = CalculoFinancieroFactura.calcularUnidadesAjustadasDeLinea(
                        item = item,
                        itemsFactura = fact.items,
                        ajustes = fact.ajustesFactura
                    )
                    val disp = (maxAcreditable - yaAjustado).coerceAtLeast(0.0)
                    if (cantidadEmpaque > disp + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                        val loteTexto = if (item.loteNumero.isNotBlank()) " (Lote ${item.loteNumero})" else ""
                        val dispEnPresentacion = CalculoFinancieroFactura.cantidadDisponibleEnPresentacion(
                            item = item,
                            disponibleEmpaque = disp,
                            contenidoPresentacion = contenidoPresentacion
                        )
                        throw IllegalArgumentException(
                            "La cantidad de la nota (${textoDecimalCorto(linea.cantidad)} $presentacionVisible) " +
                                "supera lo disponible de '${item.productoNombre}$loteTexto' " +
                                "(${textoDecimalCorto(dispEnPresentacion)} $presentacionVisible disponibles)."
                        )
                    }

                    lineasAjuste.add(
                        LineaAjusteFactura(
                            productoId = item.productoId,
                            productoNombre = item.productoNombre,
                            empaque = item.empaque,
                            loteNumero = item.loteNumero,
                            cantidad = linea.cantidad,
                            costoUnitario = costoPresentacion,
                            monto = montoEsperado,
                            cantidadTexto = "${textoDecimalCorto(linea.cantidad)} $presentacionVisible",
                            presentacion = presentacionVisible,
                            cantidadEnEmpaque = cantidadEmpaque,
                            contenidoPresentacion = contenidoPresentacion,
                            unidadContenido = linea.unidadContenido.ifBlank { item.unidadContenido }
                        )
                    )
                }

                // El monto del documento debe ser exactamente la suma de sus líneas.
                if (lineasAjuste.isNotEmpty() &&
                    !CalculoFinancieroFactura.sonMontosEquivalentes(cmd.monto, montoLineas)
                ) {
                    throw IllegalArgumentException(
                        "El monto de la nota debe ser la suma de sus líneas: " +
                            "${String.format(Locale.US, "%.2f", montoLineas)}."
                    )
                }

                val primeraLinea = lineasAjuste.firstOrNull()
                val nuevoAjusteMap = FacturaContrato.ajusteFactura(
                    id = cmd.operacionId,
                    tipo = "NOTA_CREDITO",
                    numeroDocumento = numDoc,
                    monto = cmd.monto,
                    motivo = cmd.motivo.trim(),
                    fechaLegible = fechaLegible,
                    fechaMs = ahoraMs,
                    usuarioNombre = cmd.usuarioNombre,
                    usuarioEmail = cmd.usuarioEmail,
                    productoId = if (lineasAjuste.size == 1) primeraLinea?.productoId.orEmpty() else "",
                    productoNombre = if (lineasAjuste.size == 1) primeraLinea?.productoNombre.orEmpty() else "",
                    loteNumero = if (lineasAjuste.size == 1) primeraLinea?.loteNumero.orEmpty() else "",
                    cantidad = if (lineasAjuste.size == 1) primeraLinea?.cantidad ?: 0.0 else 0.0,
                    facturaId = cmd.facturaId,
                    huella = huella,
                    lineas = lineasAjuste.map { FacturaContrato.lineaAjusteFactura(it) },
                    cantidadTexto = if (lineasAjuste.size == 1) primeraLinea?.cantidadTexto.orEmpty() else ""
                )

                // Cálculos contables y de saldo a favor generado
                val desglose = fact.desglosePagos
                val totalAbonado = desglose.totalAbonado
                val creditoNuevo = CalculoFinancieroFactura.calcularCreditoNuevoPorNotaCredito(
                    totalPapel = fact.totalPapel,
                    totalAjustesPrevios = totalAjustesActual,
                    montoNuevaNc = cmd.monto,
                    totalAbonadoVigente = totalAbonado
                )

                // 3. Lectura de Proveedor ANTES de escrituras (si genera crédito)
                val provRef = if (creditoNuevo > 0.00) {
                    val provId = fact.proveedorId.trim()
                    if (provId.isBlank()) {
                        throw IllegalStateException(
                            "La nota de crédito deja plata pagada de más y esta factura no tiene proveedor vinculado; vincula el proveedor primero."
                        )
                    }
                    tiendaRef.collection("proveedores").document(provId)
                } else null
                val provSnap = provRef?.let { tx.get(it) }

                if (creditoNuevo > 0.00) {
                    if (provSnap == null || !provSnap.exists()) {
                        throw IllegalStateException(
                            "El proveedor '${fact.proveedorNombre.ifBlank { fact.proveedorId }}' no existe en el sistema. No se puede generar crédito a favor."
                        )
                    }
                }

                // 4. Lectura de Pedido ANTES de escrituras (si existe orden asociada).
                // Dos nodos: abiertos primero (caso normal), historial después. Sin queries en tx.
                val pedidoId = fact.pedidoId.trim()
                val refPedidoAbierto = if (pedidoId.isNotBlank()) FarmadonPaths.pedidosAbiertos(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoId) else null
                val refPedidoHistorial = if (pedidoId.isNotBlank()) FarmadonPaths.pedidosHistorial(db, cmd.farmaciaId, cmd.sucursalId).document(pedidoId) else null
                val pedidoSnap = if (refPedidoAbierto != null && refPedidoHistorial != null) com.app.administradorfarmadon.compras.datos.leerPedidoEnTx(tx, refPedidoAbierto, refPedidoHistorial) else null

                // ── 5. ESCRITURAS ATÓMICAS (ninguna lectura posterior) ──

                // 5.1. Actualización de la Factura
                val nuevoTotalAjustes = totalAjustesActual + cmd.monto
                val nuevoTotalEfectivo = CalculoFinancieroFactura.calcularTotalEfectivo(fact.totalPapel, nuevoTotalAjustes)
                val saldoRestante = CalculoFinancieroFactura.calcularSaldoPendiente(nuevoTotalEfectivo, totalAbonado, fact.esAnulada)
                val nuevoEstado = CalculoFinancieroFactura.clasificarEstadoPago(
                    saldoPendiente = saldoRestante,
                    totalAbonadoVigente = totalAbonado,
                    esAnulada = fact.esAnulada,
                    totalPapel = fact.totalPapel,
                    totalAjustes = nuevoTotalAjustes,
                    dineroReal = desglose.dineroReal,
                    creditoAplicado = desglose.creditoAplicado
                )

                val ajustesActualizados = fact.ajustesFactura.map { a ->
                    FacturaContrato.ajusteFactura(a, productoNombre = a.productoNombre, facturaId = fact.id)
                }.toMutableList()
                ajustesActualizados.add(nuevoAjusteMap)

                tx.update(
                    docRef,
                    mapOf(
                        "ajustesFactura" to ajustesActualizados,
                        "estadoPago" to nuevoEstado,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                // 5.2. Actualización del Proveedor (si genera crédito)
                if (creditoNuevo > 0.00 && provRef != null && provSnap != null) {
                    val saldoActual = provSnap.getDouble("saldoAFavor") ?: 0.0
                    val nuevoSaldo = CalculoFinancieroFactura.redondear2(saldoActual + creditoNuevo)
                    val entradaSaldo = ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                        id = cmd.operacionId,
                        tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                        monto = creditoNuevo,
                        facturaId = cmd.facturaId,
                        facturaNumero = fact.numeroFactura,
                        facturaOrigen = fact.numeroFactura,
                        creditoId = cmd.operacionId,
                        notaCreditoId = cmd.operacionId,
                        numeroDocumento = numDoc,
                        documento = numDoc,
                        origenNota = numDoc,
                        motivo = cmd.motivo.trim(),
                        fechaLegible = fechaLegible,
                        fechaMs = ahoraMs,
                        usuarioNombre = cmd.usuarioNombre,
                        usuarioEmail = cmd.usuarioEmail,
                        creditoAnterior = saldoActual,
                        creditoNuevo = creditoNuevo
                    )
                    @Suppress("UNCHECKED_CAST")
                    val historial = (provSnap.get("historialSaldoAFavor") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
                    historial.add(entradaSaldo)
                    tx.update(
                        provRef,
                        mapOf(
                            "saldoAFavor" to nuevoSaldo,
                            "historialSaldoAFavor" to historial,
                            "actualizadoEl" to FieldValue.serverTimestamp()
                        )
                    )
                }

                // 5.3. Actualización de Orden de Compra asociada (si existe).
                // Sin cambio de estado: se escribe donde esté (abiertos o historial).
                if (pedidoSnap != null && pedidoSnap.exists()) {
                    val estadoPedido = pedidoSnap.getString("estado")?.trim().orEmpty()
                    if (!estadoPedido.equals("DESCONOCIDO", ignoreCase = true)) {
                        val montoPrevio = pedidoSnap.getDouble("montoFacturadoReal") ?: 0.0
                        @Suppress("UNCHECKED_CAST")
                        val bitacora = (pedidoSnap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                        @Suppress("UNCHECKED_CAST")
                        val recepciones = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>) ?: emptyList()

                        val actaNc = RecepcionContrato.actaNotaCredito(
                            id = cmd.operacionId,
                            fechaLegible = fechaLegible,
                            fechaMs = ahoraMs,
                            usuarioNombre = cmd.usuarioNombre,
                            usuarioEmail = cmd.usuarioEmail,
                            numeroNotaCredito = numDoc,
                            numeroFactura = fact.numeroFactura,
                            facturaId = fact.id,
                            monto = cmd.monto,
                            motivo = cmd.motivo.trim(),
                            productoId = cmd.productoId,
                            productoNombre = cmd.productoNombre,
                            loteNumero = cmd.loteNumero,
                            cantidad = cmd.cantidad
                        )

                        val updatesPedido = mutableMapOf<String, Any>(
                            "version" to com.app.administradorfarmadon.compras.datos.versionIncrementada(pedidoSnap),
                            "montoFacturadoReal" to CalculoFinancieroFactura.redondear2((montoPrevio - cmd.monto).coerceAtLeast(0.0)),
                            "recepciones" to recepciones + actaNc,
                            "bitacora" to bitacora + PedidoContrato.entradaBitacora(
                                tipo = "EDICION",
                                usuario = cmd.usuarioNombre,
                                fechaLegible = fechaLegible,
                                ahoraMs = ahoraMs,
                                detalle = "Nota de crédito $numDoc: FACTURADO baja ${String.format(Locale.US, "%.2f", cmd.monto)}."
                            ),
                            "actualizadoEl" to FieldValue.serverTimestamp()
                        )
                        tx.update(pedidoSnap.reference, updatesPedido)
                    }
                }

                // 5.4. Registro durable en operaciones_compras
                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Nota de crédito registrada con éxito.")
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al registrar la nota de crédito."
            )
        }
    }
}
