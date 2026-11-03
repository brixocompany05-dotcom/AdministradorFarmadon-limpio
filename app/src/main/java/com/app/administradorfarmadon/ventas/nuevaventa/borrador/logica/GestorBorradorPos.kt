package com.app.administradorfarmadon.ventas.nuevaventa.borrador.logica

import android.util.Log
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.compartido.datos.BorradorVentaLocal
import com.app.administradorfarmadon.ventas.compartido.datos.VentaBorradorLocalStore
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.compartido.logica.esDiaAnterior
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DisponibilidadStockPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.UUID

/**
 * Resultado de la recuperación del borrador de venta local.
 */
sealed interface ResultadoRecuperacionBorrador {
    object SinBorrador : ResultadoRecuperacionBorrador

    data class VentaYaRegistrada(
        val mensajeExito: String
    ) : ResultadoRecuperacionBorrador

    data class Descartado(
        val motivo: String
    ) : ResultadoRecuperacionBorrador

    /**
     * R3: no se pudo verificar el borrador (red/servidor). El borrador se
     * conserva intacto; la persona reintenta al recuperar señal.
     */
    data class FalloLectura(
        val motivo: String
    ) : ResultadoRecuperacionBorrador

    data class Exito(
        val items: List<ItemVenta>,
        val cliente: ClienteDeVenta,
        val descuento: Double,
        val idempotenciaId: String,
        val pausaOrigenId: String,
        val mapaDisponibilidad: Map<String, DisponibilidadItemCarrito>,
        val mensajeExito: String?,
        val error: String?
    ) : ResultadoRecuperacionBorrador
}

/**
 * Gestor del ciclo de vida del borrador local del carrito POS (R14 / Regla Global de Consistencia).
 * Garantiza persistencia ante cierres involuntarios y revalidación viva de stock al restaurar.
 */
object GestorBorradorPos {

    private const val TAG = "GestorBorradorPos"

    /**
     * Guarda el borrador del carrito actual si el turno es operativo y hay productos;
     * de lo contrario, limpia el borrador existente.
     *
     * @return true solo si el carrito quedó realmente escrito en esta tablet
     *   o si el borrador quedó realmente limpio; false si no se pudo guardar
     *   ni limpiar (el carrito anterior podría revivir al reiniciar).
     */
    fun persistirBorradorActual(
        farmaciaId: String,
        sucursalId: String,
        cajeroId: String,
        state: NuevaVentaUiState
    ): Boolean {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || cajeroId.isBlank()) return false

        if (!ReglaBloqueoTurnoCaja.esOperativo(state.estadoCaja, cajeroId)) {
            return false
        }

        return if (state.carrito.isNotEmpty()) {
            val idActual = state.idempotenciaIdActual.ifBlank { "v_${UUID.randomUUID()}" }
            // Misma regla nacional que el cobro real (ConfigNacional): EMPRESA → FACTURA.
            val tipoComp = com.app.administradorfarmadon.compartido.logica.ConfigNacional.tipoComprobanteVenta(
                state.cliente.tipoDocumento, state.cliente.numeroDocumento,
                com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso
            )
            VentaBorradorLocalStore.guardarBorrador(
                farmaciaId = farmaciaId,
                sucursalId = sucursalId,
                cajeroId = cajeroId,
                borrador = BorradorVentaLocal(
                    idempotenciaId = idActual,
                    items = state.carrito,
                    cliente = state.cliente,
                    tipoComprobante = tipoComp,
                    descuento = state.descuento,
                    confirmoReceta = state.recetaTodoVerificado,
                    timestamp = System.currentTimeMillis(),
                    pausaOrigenId = state.pausaOrigenId
                )
            )
        } else {
            limpiarBorrador(farmaciaId, sucursalId, cajeroId)
        }
    }

    /**
     * Elimina el archivo de borrador local de la sesión y confirma si el
     * cambio quedó realmente en disco.
     */
    fun limpiarBorrador(
        farmaciaId: String,
        sucursalId: String,
        cajeroId: String
    ): Boolean {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return false
        return try {
            VentaBorradorLocalStore.limpiarBorrador(
                farmaciaId = farmaciaId,
                sucursalId = sucursalId,
                cajeroId = cajeroId
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error limpiando borrador: ${e.message}", e)
            false
        }
    }

    /**
     * Verifica y recupera el borrador local con revalidación de stock fresco en Firestore.
     */
    suspend fun recuperarBorrador(
        farmaciaId: String,
        sucursalId: String,
        cajeroId: String,
        estadoCaja: EstadoCaja,
        posConfig: PosConfig,
        ventasRepository: VentasRepository,
        inventarioRepository: InventarioFirestoreRepository,
        productosEnCarritoMap: MutableMap<String, MoldeProductos>
    ): ResultadoRecuperacionBorrador {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || cajeroId.isBlank()) {
            return ResultadoRecuperacionBorrador.SinBorrador
        }

        val borrador = VentaBorradorLocalStore.obtenerBorrador(
            farmaciaId = farmaciaId,
            sucursalId = sucursalId,
            cajeroId = cajeroId
        ) ?: return ResultadoRecuperacionBorrador.SinBorrador

        if (borrador.items.isEmpty()) {
            limpiarBorrador(farmaciaId, sucursalId, cajeroId)
            return ResultadoRecuperacionBorrador.SinBorrador
        }

        val esTurnoNoOperativo = !ReglaBloqueoTurnoCaja.esOperativo(estadoCaja, cajeroId)
        val esBorradorDeOtroDia = esDiaAnterior(borrador.timestamp)

        // No se borra en silencio: un borrador pendiente se conserva hasta que se
        // recupere o se descarte explícitamente (Punto 1). La regla para un
        // borrador de otro día se consulta con el dueño, no se borra aquí.
        if (esTurnoNoOperativo) {
            return ResultadoRecuperacionBorrador.SinBorrador
        }
        if (esBorradorDeOtroDia) {
            return ResultadoRecuperacionBorrador.Descartado(
                "Borrador de una jornada anterior conservado; confirma con el dueño si se descarta."
            )
        }

        // La consulta distingue "no existe" de "no se pudo leer": jamás se restaura
        // una canasta que pudo haberse vendido por un fallo de red (R3/R19).
        val resVenta: Result<Venta?> =
            if (borrador.idempotenciaId.isNotBlank()) {
                ventasRepository.consultarVentaPorIdempotencia(borrador.idempotenciaId)
            } else {
                Result.success(null)
            }
        val causaVenta = resVenta.exceptionOrNull()
        if (causaVenta != null) {
            return ResultadoRecuperacionBorrador.FalloLectura(
                "No se pudo verificar si la venta anterior ya se registró (${causaVenta.message ?: "sin conexión"}). Se conserva tu canasta; vuelve a abrir Nueva Venta cuando recuperes señal."
            )
        }
        val ventaExistente = resVenta.getOrNull()

        if (ventaExistente != null) {
            limpiarBorrador(farmaciaId, sucursalId, cajeroId)
            return ResultadoRecuperacionBorrador.VentaYaRegistrada(
                "La venta anterior ya fue registrada con éxito: ${ventaExistente.tipoComprobante} ${ventaExistente.numeroCompleto}."
            )
        }

        val resFrescos = inventarioRepository.obtenerMoldesFrescos(farmaciaId, sucursalId, borrador.items.map { it.productoId })
        val causa = resFrescos.exceptionOrNull()
        if (causa != null) {
            return ResultadoRecuperacionBorrador.FalloLectura(
                "No se pudo verificar tu canasta anterior (${causa.message ?: "sin conexión"}). Se conserva intacta; vuelve a abrir Nueva Venta cuando recuperes señal."
            )
        }
        val frescos = resFrescos.getOrThrow()
        productosEnCarritoMap.clear()
        frescos.forEach { (id, molde) -> productosEnCarritoMap[id] = molde }

        val reval = DisponibilidadStockPos.revalidarItemsPausados(
            items = borrador.items,
            moldesFrescos = frescos
        )

        if (reval.items.isEmpty()) {
            limpiarBorrador(farmaciaId, sucursalId, cajeroId)
            return ResultadoRecuperacionBorrador.Descartado(
                "La canasta anterior ya no tiene stock disponible y se descartó para no vender humo."
            )
        }

        val subNuevo = kotlin.math.round(reval.items.sumOf { it.precioUnitario * it.cantidad } * 100.0) / 100.0
        var descRestaurado = borrador.descuento
        if (descRestaurado >= subNuevo && subNuevo > 0.0) {
            descRestaurado = DisponibilidadStockPos.topeDescuentoPermitido(subNuevo, posConfig)
        }
        val idRestaurado = borrador.idempotenciaId.ifBlank { "v_${UUID.randomUUID()}" }
        val itemsRestaurados = if (borrador.confirmoReceta && reval.items.none { it.recetaVerificada }) {
            reval.items.map { if (it.requiereReceta) it.copy(recetaVerificada = true) else it }
        } else reval.items

        val mapaInicial = DisponibilidadStockPos.calcularMapaDisponibilidad(
            carrito = itemsRestaurados,
            mapaProductos = productosEnCarritoMap
        )

        val avisoCambios = buildList {
            if (reval.eliminados.isNotEmpty()) add("se retiraron ${reval.eliminados.size} sin stock")
            if (reval.ajustados.isNotEmpty()) add("se ajustaron ${reval.ajustados.size} a lo disponible")
            if (reval.preciosActualizados.isNotEmpty()) add("se actualizaron ${reval.preciosActualizados.size} precios")
        }.joinToString(". ")

        val mensajeExito = if (avisoCambios.isBlank()) {
            "Se restauró la canasta en curso de la sesión anterior."
        } else {
            "Canasta restaurada con limpieza automática. $avisoCambios."
        }

        val errorAviso = if (reval.eliminados.isNotEmpty()) reval.eliminados.take(2).joinToString("; ") else null

        return ResultadoRecuperacionBorrador.Exito(
            items = itemsRestaurados,
            cliente = borrador.cliente,
            descuento = descRestaurado,
            idempotenciaId = idRestaurado,
            pausaOrigenId = borrador.pausaOrigenId,
            mapaDisponibilidad = mapaInicial,
            mensajeExito = mensajeExito,
            error = errorAviso
        )
    }
}
