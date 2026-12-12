package com.app.administradorfarmadon.ventas.compartido.datos

import android.util.Log
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.*

/**
 * Parser y transformador de entidades de venta desde Firestore Maps hacia modelos de dominio.
 * Cumple con R6: responsabilidad exclusiva de deserialización e integridad de datos.
 */
object VentasParser {
    private const val TAG = "VentasParser"

    fun parseVenta(id: String, data: Map<String, Any>?): Venta? {
        if (data == null) return null
        return try {
            val cMap = data["cliente"] as? Map<*, *>
            val clienteIdTop = data["clienteId"] as? String ?: ""
            val cIdSub = cMap?.get("clienteId") as? String ?: ""
            val cNum = cMap?.get("numeroDocumento") as? String ?: ""
            val cliente = ClienteDeVenta(
                tipoDocumento = cMap?.get("tipoDocumento") as? String ?: "NINGUNO",
                numeroDocumento = cNum,
                nombre = cMap?.get("nombre") as? String ?: "Consumidor Final",
                clienteId = cIdSub.ifBlank { clienteIdTop }.ifBlank { cNum }
            )

            val itemsRaw = data["items"] as? List<*>
            val items = itemsRaw?.mapNotNull { itemMap ->
                if (itemMap !is Map<*, *>) return@mapNotNull null
                val lotesConsRaw = itemMap["lotesConsumidos"] as? List<*>
                val lotesCons = lotesConsRaw?.mapNotNull { lcMap ->
                    if (lcMap !is Map<*, *>) return@mapNotNull null
                    LoteConsumido(
                        loteId = lcMap["loteId"] as? String ?: "",
                        loteNumero = lcMap["loteNumero"] as? String ?: "",
                        vencimiento = lcMap["vencimiento"] as? String ?: "",
                        cantidadFisica = (lcMap["cantidadFisica"] as? Number)?.toDouble() ?: 0.0,
                        costoUnitarioReal = (lcMap["costoUnitarioReal"] as? Number)?.toDouble() ?: 0.0
                    )
                } ?: emptyList()

                ItemVenta(
                    productoId = itemMap["productoId"] as? String ?: "",
                    nombreProducto = itemMap["nombreProducto"] as? String ?: "",
                    empaque = itemMap["empaque"] as? String ?: "",
                    presentacionId = itemMap["presentacionId"] as? String ?: "",
                    presentacionNombre = itemMap["presentacionNombre"] as? String ?: "",
                    cantidad = (itemMap["cantidad"] as? Number)?.toInt() ?: 0,
                    precioUnitario = (itemMap["precioUnitario"] as? Number)?.toDouble() ?: 0.0,
                    subtotal = (itemMap["subtotal"] as? Number)?.toDouble() ?: 0.0,
                    requiereReceta = itemMap["requiereReceta"] as? Boolean ?: false,
                    recetaVerificada = itemMap["recetaVerificada"] as? Boolean ?: false,
                    datosReceta = (itemMap["datosReceta"] as? Map<*, *>)?.let { drMap ->
                        DatosRecetaMedica(
                            numeroReceta = drMap["numeroReceta"] as? String ?: "",
                            fechaReceta = drMap["fechaReceta"] as? String ?: "",
                            medicoNombre = drMap["medicoNombre"] as? String ?: "",
                            medicoColegiatura = drMap["medicoColegiatura"] as? String ?: "",
                            esRetenida = drMap["esRetenida"] as? Boolean ?: false,
                            pacienteNombre = drMap["pacienteNombre"] as? String ?: "",
                            pacienteDocumento = drMap["pacienteDocumento"] as? String ?: "",
                            observaciones = drMap["observaciones"] as? String ?: ""
                        )
                    },
                    lotesConsumidos = lotesCons,
                    cantidadDevuelta = (itemMap["cantidadDevuelta"] as? Number)?.toInt() ?: 0,
                    costoTotalReal = (itemMap["costoTotalReal"] as? Number)?.toDouble() ?: 0.0,
                    unidadesPorPresentacion = (itemMap["unidadesPorPresentacion"] as? Number)?.toDouble() ?: 1.0,
                    cambiosMismoProducto = (itemMap["cambiosMismoProducto"] as? List<*>)?.mapNotNull { cRaw ->
                        val cm = cRaw as? Map<*, *> ?: return@mapNotNull null
                        CambioMismoProductoItem(
                            cantidad = (cm["cantidad"] as? Number)?.toInt() ?: 0,
                            fechaMs = (cm["fechaMs"] as? Number)?.toLong() ?: 0L,
                            motivo = cm["motivo"] as? String ?: ""
                        )
                    } ?: emptyList()
                )
            } ?: emptyList()

            val pagosRaw = data["pagos"] as? List<*>
            val pagos = pagosRaw?.mapNotNull { pMap ->
                if (pMap !is Map<*, *>) return@mapNotNull null
                PagoVenta(
                    tipoId = pMap["tipoId"] as? String ?: "",
                    instanciaId = pMap["instanciaId"] as? String ?: "",
                    nombreMetodo = pMap["nombreMetodo"] as? String ?: "",
                    monto = (pMap["monto"] as? Number)?.toDouble() ?: 0.0,
                    numeroOperacion = pMap["numeroOperacion"] as? String ?: ""
                )
            } ?: emptyList()

            Venta(
                id = id,
                numeroCompleto = data["numeroCompleto"] as? String ?: "",
                tipoComprobante = data["tipoComprobante"] as? String ?: "BOLETA",
                serie = data["serie"] as? String ?: "B001",
                correlativo = (data["correlativo"] as? Number)?.toLong() ?: 0L,
                cliente = cliente,
                items = items,
                totalItems = (data["totalItems"] as? Number)?.toInt() ?: items.sumOf { it.cantidad },
                subtotal = (data["subtotal"] as? Number)?.toDouble() ?: 0.0,
                descuento = (data["descuento"] as? Number)?.toDouble() ?: 0.0,
                redondeo = (data["redondeo"] as? Number)?.toDouble() ?: 0.0,
                total = (data["total"] as? Number)?.toDouble() ?: 0.0,
                pagos = pagos,
                montoRecibido = (data["montoRecibido"] as? Number)?.toDouble() ?: 0.0,
                vuelto = (data["vuelto"] as? Number)?.toDouble() ?: 0.0,
                estado = data["estado"] as? String ?: Venta.ESTADO_COMPLETADA,
                cajaSesionId = data["cajaSesionId"] as? String ?: "",
                cajaId = data["cajaId"] as? String ?: "",
                cajeroId = data["cajeroId"] as? String ?: "",
                cajeroNombre = data["cajeroNombre"] as? String ?: "",
                fechaHoraMs = (data["fechaHoraMs"] as? Number)?.toLong() ?: 0L,
                diaClave = data["diaClave"] as? String ?: "",
                estadoFiscal = data["estadoFiscal"] as? String ?: "PENDIENTE",
                moduloOrigen = data["moduloOrigen"] as? String ?: "POS",
                anuladaPorId = data["anuladaPorId"] as? String ?: "",
                anuladaPorNombre = data["anuladaPorNombre"] as? String ?: "",
                anuladaPorRol = data["anuladaPorRol"] as? String ?: "",
                anulacionMotivo = data["anulacionMotivo"] as? String ?: "",
                anuladaEnMs = (data["anuladaEnMs"] as? Number)?.toLong() ?: 0L,
                numeroNotaCredito = data["numeroNotaCredito"] as? String ?: "",
                costoTotalReal = (data["costoTotalReal"] as? Number)?.toDouble() ?: 0.0,
                devolucionMotivo = data["devolucionMotivo"] as? String ?: "",
                devolucionPorId = data["devolucionPorId"] as? String ?: "",
                devolucionPorNombre = data["devolucionPorNombre"] as? String ?: "",
                devolucionEnMs = (data["devolucionEnMs"] as? Number)?.toLong() ?: 0L,
                devolucionNumeroNotaCredito = data["devolucionNumeroNotaCredito"] as? String ?: "",
                devolucionMetodoReembolso = data["devolucionMetodoReembolso"] as? String ?: "",
                origenCambioId = data["origenCambioId"] as? String ?: "",
                origenCambioNumero = data["origenCambioNumero"] as? String ?: "",
                reemplazaAId = data["reemplazaAId"] as? String ?: "",
                reemplazaANumero = data["reemplazaANumero"] as? String ?: "",
                reemplazadaPorId = data["reemplazadaPorId"] as? String ?: "",
                reemplazadaPorNumero = data["reemplazadaPorNumero"] as? String ?: "",
                recetaVerificada = data["recetaVerificada"] as? Boolean ?: false,
                recetaVerificadaPor = data["recetaVerificadaPor"] as? String ?: "",
                recetaVerificadaEnMs = (data["recetaVerificadaEnMs"] as? Number)?.toLong() ?: 0L,
                sincronizadoServidorEnMs = (data["sincronizadoServidorEnMs"] as? Number)?.toLong() ?: 0L,
                monedaSimbolo = data["monedaSimbolo"] as? String ?: "",
                monedaCodigo = data["monedaCodigo"] as? String ?: "",
                paisIso = data["paisIso"] as? String ?: "",
                paisVersion = (data["paisVersion"] as? Number)?.toLong() ?: 0L,
                impuestoCodigo = data["impuestoCodigo"] as? String ?: "",
                impuestoTasa = (data["impuestoTasa"] as? Number)?.toDouble() ?: -1.0,
                impuestoIncluido = data["impuestoIncluido"] as? Boolean ?: true,
                puntosGanados = (data["puntosGanados"] as? Number)?.toLong() ?: 0L,
                puntosCanjeados = (data["puntosCanjeados"] as? Number)?.toLong() ?: 0L,
                descuentoPuntos = (data["descuentoPuntos"] as? Number)?.toDouble() ?: 0.0
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando Venta $id: ${e.message}", e)
            null
        }
    }

    fun parseDevolucion(id: String, data: Map<String, Any>?): DevolucionVenta? {
        if (data == null) return null
        return try {
            val itemsRaw = data["items"] as? List<*>
            val items = itemsRaw?.mapNotNull { itemMap ->
                if (itemMap !is Map<*, *>) return@mapNotNull null
                ItemDevolucion(
                    productoId = itemMap["productoId"] as? String ?: "",
                    nombreProducto = itemMap["nombreProducto"] as? String ?: "",
                    presentacionId = itemMap["presentacionId"] as? String ?: "",
                    presentacionNombre = itemMap["presentacionNombre"] as? String ?: "",
                    cantidad = (itemMap["cantidad"] as? Number)?.toInt() ?: 0,
                    precioUnitario = (itemMap["precioUnitario"] as? Number)?.toDouble() ?: 0.0,
                    monto = (itemMap["monto"] as? Number)?.toDouble() ?: 0.0,
                    costoUnitarioReal = (itemMap["costoUnitarioReal"] as? Number)?.toDouble() ?: 0.0,
                    montoCosto = (itemMap["montoCosto"] as? Number)?.toDouble() ?: 0.0,
                    condicion = itemMap["condicion"] as? String ?: CondicionDevolucion.APTA
                )
            } ?: emptyList()

            DevolucionVenta(
                id = id,
                ventaId = data["ventaId"] as? String ?: "",
                numeroVenta = data["numeroVenta"] as? String ?: "",
                tipoDocumento = data["tipoDocumento"] as? String ?: "NOTA_CREDITO",
                serie = data["serie"] as? String ?: "NC01",
                correlativo = (data["correlativo"] as? Number)?.toLong() ?: 0L,
                numeroCompleto = data["numeroCompleto"] as? String ?: "",
                estadoFiscal = data["estadoFiscal"] as? String ?: "PENDIENTE",
                items = items,
                montoReembolso = (data["montoReembolso"] as? Number)?.toDouble() ?: 0.0,
                metodoReembolso = data["metodoReembolso"] as? String ?: "EFECTIVO",
                ventaCajaSesionId = data["ventaCajaSesionId"] as? String ?: "",
                ventaCajeroId = data["ventaCajeroId"] as? String ?: "",
                ventaCajeroNombre = data["ventaCajeroNombre"] as? String ?: "",
                ventaNuevaId = data["ventaNuevaId"] as? String ?: "",
                ventaNuevaNumero = data["ventaNuevaNumero"] as? String ?: "",
                productosSinRestitucion = (data["productosSinRestitucion"] as? List<*>)
                    ?.mapNotNull { it as? String }.orEmpty(),
                motivo = data["motivo"] as? String ?: "",
                usuarioId = data["usuarioId"] as? String ?: "",
                usuarioNombre = data["usuarioNombre"] as? String ?: "",
                cajaSesionId = data["cajaSesionId"] as? String ?: "",
                cajaId = data["cajaId"] as? String ?: "",
                fechaMs = (data["fechaMs"] as? Number)?.toLong() ?: 0L,
                diaClave = data["diaClave"] as? String ?: "",
                costoTotalDevuelto = (data["costoTotalDevuelto"] as? Number)?.toDouble() ?: 0.0
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando DevolucionVenta $id: ${e.message}", e)
            null
        }
    }

    fun parseVentaSuspendida(id: String, data: Map<String, Any>?): VentaSuspendida? {
        if (data == null) return null
        // Solo son pausas los documentos con ítems: el contador de numeración
        // vive en la misma colección y jamás debe aparecer como venta pausada.
        if (data["items"] !is List<*>) return null
        return try {
            val cMap = data["cliente"] as? Map<*, *>
            val cliente = ClienteDeVenta(
                tipoDocumento = cMap?.get("tipoDocumento") as? String ?: "NINGUNO",
                numeroDocumento = cMap?.get("numeroDocumento") as? String ?: "",
                nombre = cMap?.get("nombre") as? String ?: "Consumidor Final",
                clienteId = cMap?.get("clienteId") as? String ?: ""
            )

            val itemsRaw = data["items"] as? List<*>
            val items = itemsRaw?.mapNotNull { itemMap ->
                if (itemMap !is Map<*, *>) return@mapNotNull null
                ItemVenta(
                    productoId = itemMap["productoId"] as? String ?: "",
                    nombreProducto = itemMap["nombreProducto"] as? String ?: "",
                    empaque = itemMap["empaque"] as? String ?: "",
                    presentacionId = itemMap["presentacionId"] as? String ?: "",
                    presentacionNombre = itemMap["presentacionNombre"] as? String ?: "",
                    cantidad = (itemMap["cantidad"] as? Number)?.toInt() ?: 0,
                    precioUnitario = (itemMap["precioUnitario"] as? Number)?.toDouble() ?: 0.0,
                    subtotal = (itemMap["subtotal"] as? Number)?.toDouble() ?: 0.0,
                    requiereReceta = itemMap["requiereReceta"] as? Boolean ?: false,
                    recetaVerificada = itemMap["recetaVerificada"] as? Boolean ?: false,
                    datosReceta = (itemMap["datosReceta"] as? Map<*, *>)?.let { drMap ->
                        DatosRecetaMedica(
                            numeroReceta = drMap["numeroReceta"] as? String ?: "",
                            fechaReceta = drMap["fechaReceta"] as? String ?: "",
                            medicoNombre = drMap["medicoNombre"] as? String ?: "",
                            medicoColegiatura = drMap["medicoColegiatura"] as? String ?: "",
                            esRetenida = drMap["esRetenida"] as? Boolean ?: false,
                            pacienteNombre = drMap["pacienteNombre"] as? String ?: "",
                            pacienteDocumento = drMap["pacienteDocumento"] as? String ?: "",
                            observaciones = drMap["observaciones"] as? String ?: ""
                        )
                    },
                    lotesConsumidos = emptyList(),
                    cantidadDevuelta = 0
                )
            } ?: emptyList()

            val subtotal = (data["subtotal"] as? Number)?.toDouble() ?: items.sumOf { it.precioUnitario * it.cantidad }
            val descuento = (data["descuento"] as? Number)?.toDouble() ?: 0.0
            val total = (data["total"] as? Number)?.toDouble() ?: (subtotal - descuento)

            VentaSuspendida(
                id = id,
                items = items,
                cliente = cliente,
                subtotal = subtotal,
                descuento = descuento,
                total = total,
                nota = data["nota"] as? String ?: "",
                creadoPorId = data["creadoPorId"] as? String ?: "",
                creadoPorNombre = data["creadoPorNombre"] as? String ?: "",
                fechaMs = (data["fechaMs"] as? Number)?.toLong() ?: 0L,
                estado = data["estado"] as? String ?: "",
                recuperandoEnMs = (data["recuperandoEnMs"] as? Number)?.toLong() ?: 0L
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando VentaSuspendida $id: ${e.message}", e)
            null
        }
    }
}
