package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compras.casos.AplicarCorreccionIngresoDirecto
import com.app.administradorfarmadon.compras.casos.AplicarIngresoNoCompra
import com.app.administradorfarmadon.compras.casos.AplicarSalidaAjuste
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AccionAjusteConteo
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AjusteConteoRegla
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.LotesOperacionesRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Responsabilidad única: operaciones sobre lotes, cuarentena, ajustes de conteo, salidas y vencimientos.
 */
internal class AccionesLotesAuditorDatos(
    private val firestore: FirebaseFirestore
) {
    private val lotesRepo = LotesOperacionesRepository()
    private val aplicarCorreccionIngreso = AplicarCorreccionIngresoDirecto()
    private val aplicarIngresoNoCompra = AplicarIngresoNoCompra()
    private val aplicarSalidaAjuste = AplicarSalidaAjuste()

    suspend fun liberarLoteCuarentena(productId: String, loteNumero: String, operacionIdEstable: String = ""): Result<Unit> {
        val (clienteId, _, lote) = AccionesAuditorComun.cargarProductoYLote(
            firestore = firestore,
            productId = productId,
            loteNumero = loteNumero,
            preferirDisponible = true
        ) ?: return Result.failure(IllegalStateException("No encontré un lote con stock disponible en esta sede."))
        if (lote.cantidadBloqueada <= 0.001) {
            return Result.failure(IllegalStateException("El lote ${lote.numero} ya no tiene unidades retenidas."))
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        return lotesRepo.cambiarBloqueoLote(
            clienteId = clienteId,
            productId = productId,
            lote = lote,
            ponerEnCuarentena = false,
            cantidadAfectada = lote.cantidadBloqueada,
            motivo = "Liberación confirmada desde asistente",
            usuarioEmail = userEmail,
            operacionId = AccionesAuditorComun.idOperacion("chat_lib", productId, lote.numero, operacionIdEstable)
        )
    }

    suspend fun retenerLoteCuarentena(
        productId: String,
        loteNumero: String,
        cantidad: Double,
        motivo: String,
        operacionIdEstable: String = ""
    ): Result<Unit> {
        val motivoLimpio = motivo.trim()
        if (motivoLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("El motivo de retención es obligatorio para auditoría."))
        }
        if (cantidad <= 0.001) {
            return Result.failure(IllegalArgumentException("La cantidad a retener debe ser mayor a cero."))
        }
        val (clienteId, molde, lote) = AccionesAuditorComun.cargarProductoYLote(
            firestore = firestore,
            productId = productId,
            loteNumero = loteNumero,
            preferirDisponible = true
        ) ?: return Result.failure(IllegalStateException("No encontré un lote con stock disponible en esta sede."))

        val lotesConStock = molde.lotes.values.count { it.cantidad > 0.001 }
        if (loteNumero.isBlank() && lotesConStock > 1) {
            return Result.failure(
                IllegalStateException("Este producto tiene varios lotes activos; indica el número de lote exacto para no confundirlo.")
            )
        }
        if (cantidad > lote.cantidad + 0.001) {
            return Result.failure(
                IllegalStateException("El lote ${lote.numero} solo tiene ${lote.cantidad} unidades disponibles para retener.")
            )
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        return lotesRepo.cambiarBloqueoLote(
            clienteId = clienteId,
            productId = productId,
            lote = lote,
            ponerEnCuarentena = true,
            cantidadAfectada = cantidad,
            motivo = motivoLimpio,
            usuarioEmail = userEmail,
            operacionId = AccionesAuditorComun.idOperacion("chat_ret", productId, lote.numero, operacionIdEstable)
        )
    }

    suspend fun priorizarLote(productId: String, loteNumero: String): Result<Unit> {
        val (clienteId, _, lote) = AccionesAuditorComun.cargarProductoYLote(firestore, productId, loteNumero)
            ?: return Result.failure(IllegalStateException("No encontré ese lote activo en esta sede."))
        val idPrioridad = lote.loteId.ifBlank { lote.numero }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        return lotesRepo.definirLotePrioritario(
            clienteId = clienteId,
            productId = productId,
            loteId = idPrioridad,
            usuarioRol = SessionManager.rol,
            usuarioEmail = userEmail
        )
    }

    suspend fun darDeBajaLote(productId: String, loteNumero: String, operacionIdEstable: String = ""): Result<Unit> {
        val (clienteId, molde, lote) = AccionesAuditorComun.cargarProductoYLote(
            firestore = firestore,
            productId = productId,
            loteNumero = loteNumero,
            preferirDisponible = true
        ) ?: return Result.failure(IllegalStateException("No encontré un lote con stock disponible en esta sede."))
        val cantFinal = if (lote.cantidadBloqueada > 0.001) lote.cantidadBloqueada else lote.cantidad
        if (cantFinal <= 0.001) {
            return Result.failure(IllegalStateException("El lote ${lote.numero} ya está en cero."))
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val cmd = ComandoOperacionCompras.SalidaAjuste(
            operacionId = AccionesAuditorComun.idOperacion("chat_baja", productId, lote.numero, operacionIdEstable),
            farmaciaId = clienteId,
            sucursalId = SessionManager.sucursalIdEfectiva,
            usuarioEmail = userEmail,
            usuarioNombre = SessionManager.nombreUsuario,
            productId = productId,
            productoNombre = molde.nombre.ifBlank { lote.numero },
            loteNumero = lote.numero,
            cantidad = cantFinal,
            tipo = "MERMA",
            motivo = "Baja confirmada desde asistente",
            usuarioRol = SessionManager.rol
        )
        return AccionesAuditorComun.mapearResultadoFinanciero(
            res = aplicarSalidaAjuste.ejecutar(cmd),
            fallbackError = "No se pudo dar de baja el lote ${lote.numero}."
        )
    }

    suspend fun eliminarLoteCompleto(
        productId: String,
        loteNumero: String,
        motivo: String,
        operacionIdEstable: String = ""
    ): Result<Unit> {
        val motivoLimpio = motivo.trim()
        if (motivoLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("Elige o indica el motivo para eliminar el lote."))
        }
        val (clienteId, molde, lote) = AccionesAuditorComun.cargarProductoYLote(
            firestore = firestore,
            productId = productId,
            loteNumero = loteNumero,
            preferirDisponible = false
        ) ?: return Result.failure(IllegalStateException("No encontré ese lote en esta sede."))

        val lotesTotales = molde.lotes.values.count {
            it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 || it.numero.isNotBlank()
        }
        if (loteNumero.isBlank() && lotesTotales > 1) {
            return Result.failure(
                IllegalStateException("Este producto tiene varios lotes; indica el número de lote exacto para no confundirlo.")
            )
        }
        if (lote.ventasRegistradas > 0.001) {
            return Result.failure(
                IllegalStateException(
                    "No se puede eliminar el lote ${lote.numero} porque ya tiene ventas registradas; para ocultarlo usa Pausar o ajusta el sobrante."
                )
            )
        }
        if (ProductoParser.esFacturaFormal(lote.nroFactura)) {
            return Result.failure(
                IllegalStateException(
                    "El lote ${lote.numero} pertenece a la factura formal ${lote.nroFactura}; debes anular la factura o emitir nota de crédito en Cuentas por Pagar."
                )
            )
        }
        if (lote.cantidadBloqueada > 0.001) {
            return Result.failure(
                IllegalStateException(
                    "El lote ${lote.numero} tiene ${FormatoCantidadInventario.formatear(lote.cantidadBloqueada, molde)} retenidas; primero debes liberarlas o darlas de baja."
                )
            )
        }

        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val cmd = ComandoOperacionCompras.CorregirIngresoDirecto(
            operacionId = AccionesAuditorComun.idOperacion("chat_del_lote", productId, lote.numero, operacionIdEstable),
            farmaciaId = clienteId,
            sucursalId = SessionManager.sucursalIdEfectiva,
            usuarioEmail = userEmail,
            usuarioNombre = SessionManager.nombreUsuario,
            productId = productId,
            loteNumero = lote.numero.trim().uppercase(),
            motivo = motivoLimpio,
            usuarioRol = SessionManager.rol
        )
        return AccionesAuditorComun.mapearResultadoFinanciero(
            res = aplicarCorreccionIngreso.ejecutar(cmd),
            fallbackError = "No se pudo eliminar el lote ${lote.numero}."
        )
    }

    suspend fun corregirVencimientoLote(
        productId: String,
        loteNumero: String,
        nuevoVencimiento: String,
        motivo: String,
        operacionIdEstable: String = ""
    ): Result<Unit> {
        val motivoLimpio = motivo.trim().ifBlank { "Corrección de fecha de vencimiento desde asistente" }
        val (clienteId, molde, lote) = AccionesAuditorComun.cargarProductoYLote(
            firestore = firestore,
            productId = productId,
            loteNumero = loteNumero,
            preferirDisponible = false
        ) ?: return Result.failure(IllegalStateException("No encontré ese lote en esta sede."))

        val lotesTotales = molde.lotes.values.count {
            it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 || it.numero.isNotBlank()
        }
        if (loteNumero.isBlank() && lotesTotales > 1) {
            return Result.failure(
                IllegalStateException("Este producto tiene varios lotes; indica el número de lote exacto para no confundirlo.")
            )
        }

        val fechaNormalizada = FechaVencimientoHelper.validarFechaVencimientoCorreccion(
            fechaNuevaRaw = nuevoVencimiento,
            fechaActualRaw = lote.vencimiento
        ).getOrElse { err ->
            return Result.failure(err)
        }

        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        return lotesRepo.corregirVencimientoLote(
            clienteId = clienteId,
            productId = productId,
            lote = lote,
            nuevoVencimiento = fechaNormalizada,
            motivo = motivoLimpio,
            usuarioEmail = userEmail,
            operacionId = AccionesAuditorComun.idOperacion("chat_venc", productId, lote.numero, operacionIdEstable)
        )
    }

    suspend fun ingresarSinCompraLote(
        productId: String,
        loteNumero: String,
        vencimiento: String,
        cantidad: Double,
        tipoIngreso: String,
        motivo: String,
        operacionIdEstable: String = "",
        costoUnitarioBase: Double = 0.0
    ): Result<Unit> {
        if (cantidad.isNaN() || cantidad <= 0.0) {
            return Result.failure(IllegalArgumentException("La cantidad a ingresar debe ser mayor a cero."))
        }
        val loteLimpio = loteNumero.trim().uppercase()
        if (loteLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("Indica el número de lote a ingresar."))
        }
        val vencNorm = FechaVencimientoHelper.normalizar(vencimiento.trim())
            ?: return Result.failure(IllegalArgumentException("La fecha de vencimiento no es válida (usa MM/AAAA, ej. 12/2027)."))
        val dias = FechaVencimientoHelper.diasHastaVencer(vencNorm)
        if (dias == null || dias <= 0) {
            return Result.failure(IllegalArgumentException("La fecha de vencimiento debe estar vigente ($vencNorm ya venció)."))
        }
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sucursalId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una sede activa."))
        }
        val snap = FarmadonPaths.inventario(firestore, clienteId, sucursalId)
            .document(productId)
            .get()
            .await()
        val molde = ProductoParser.parseToMolde(snap)
            ?: return Result.failure(IllegalStateException("El producto no existe en esta sede."))

        val tipoNorm = when {
            tipoIngreso.contains("MUESTRA", ignoreCase = true) -> "MUESTRA"
            tipoIngreso.contains("DONAC", ignoreCase = true) -> "DONACION"
            // La puerta de Compras acepta INVENTARIO_INICIAL (no CARGA_INICIAL).
            else -> "INVENTARIO_INICIAL"
        }
        // El cerebro del chat habla en UNIDADES BASE (tabletas/ml) y el costo
        // llega por unidad base, pero lote.cantidad y el costo del lote viven
        // en UNIDADES FÍSICAS (cajas/frascos: regla de oro de
        // UnidadVentaHelper). Convertir aquí, con el factor real de la ficha,
        // para que 20 tabletas entren como 1 caja y no como 20 (síntoma POS:
        // «37 cajas» por un ingreso de 20 tabletas).
        val factorBasePorFisica = UnidadVentaHelper.factorContenido(
            molde.contenido,
            molde.presentaciones,
            molde.contenidoUnidad
        ).takeIf { it > 0.0 } ?: 1.0
        val cantidadFisica = kotlin.math.round((cantidad / factorBasePorFisica) * 1_000_000.0) / 1_000_000.0
        if (cantidadFisica <= 0.0) {
            return Result.failure(IllegalArgumentException("La cantidad a ingresar debe ser mayor a cero."))
        }
        val costoPorFisica = (costoUnitarioBase.coerceAtLeast(0.0) * factorBasePorFisica * 100.0).let {
            kotlin.math.round(it) / 100.0
        }
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val cmd = ComandoOperacionCompras.IngresoNoCompra(
            operacionId = AccionesAuditorComun.idOperacion("chat_ing", productId, loteLimpio, operacionIdEstable),
            farmaciaId = clienteId,
            sucursalId = sucursalId,
            usuarioEmail = userEmail,
            usuarioNombre = SessionManager.nombreUsuario,
            productId = productId,
            productoNombre = molde.nombre.ifBlank { loteLimpio },
            empaque = molde.empaque,
            loteNumero = loteLimpio,
            vencimiento = vencNorm,
            cantidad = cantidadFisica,
            tipo = tipoNorm,
            motivo = motivo.trim().ifBlank { "Ingreso sin compra ($tipoNorm)" },
            // Inventario inicial con costo conocido: el lote nace vendible.
            // Muestra/donación quedan en 0 por la puerta de Compras.
            costoUnitario = costoPorFisica,
            usuarioRol = SessionManager.rol
        )
        return AccionesAuditorComun.mapearResultadoFinanciero(
            res = aplicarIngresoNoCompra.ejecutar(cmd),
            fallbackError = "No se pudo registrar el ingreso del lote $loteLimpio."
        )
    }

    suspend fun sacarStockLote(
        productId: String,
        loteNumero: String,
        cantidad: Double,
        motivo: String,
        operacionIdEstable: String = ""
    ): Result<Unit> {
        if (cantidad.isNaN() || cantidad <= 0.0) {
            return Result.failure(IllegalArgumentException("La cantidad a retirar debe ser mayor a cero."))
        }
        val motivoLimpio = motivo.trim()
        if (motivoLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("Elige o indica el motivo de la salida física."))
        }
        val (clienteId, molde, lote) = AccionesAuditorComun.cargarProductoYLote(
            firestore = firestore,
            productId = productId,
            loteNumero = loteNumero,
            preferirDisponible = false
        ) ?: return Result.failure(IllegalStateException("No encontré ese lote en esta sede."))

        val lotesActivos = molde.lotes.values.count { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }
        if (loteNumero.isBlank() && lotesActivos > 1) {
            return Result.failure(
                IllegalStateException("Este producto tiene varios lotes; indica el número de lote exacto para no confundirlo.")
            )
        }

        val totalFisico = lote.cantidad + lote.cantidadBloqueada
        if (cantidad > totalFisico + 0.001) {
            return Result.failure(
                IllegalStateException(
                    "El lote ${lote.numero} solo tiene ${FormatoCantidadInventario.formatear(totalFisico, molde)} en total."
                )
            )
        }

        val tipoSalida = if (motivoLimpio.equals("Extraviado", ignoreCase = true) ||
            motivoLimpio.contains("extravi", ignoreCase = true) ||
            motivoLimpio.contains("perdid", ignoreCase = true)
        ) {
            "PERDIDA"
        } else {
            "MERMA"
        }

        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val cmd = ComandoOperacionCompras.SalidaAjuste(
            operacionId = AccionesAuditorComun.idOperacion("chat_sal", productId, lote.numero, operacionIdEstable),
            farmaciaId = clienteId,
            sucursalId = SessionManager.sucursalIdEfectiva,
            usuarioEmail = userEmail,
            usuarioNombre = SessionManager.nombreUsuario,
            productId = productId,
            productoNombre = molde.nombre.ifBlank { lote.numero },
            loteNumero = lote.numero.trim().uppercase(),
            cantidad = cantidad,
            tipo = tipoSalida,
            motivo = motivoLimpio,
            usuarioRol = SessionManager.rol
        )
        return AccionesAuditorComun.mapearResultadoFinanciero(
            res = aplicarSalidaAjuste.ejecutar(cmd),
            fallbackError = "No se pudo registrar la salida del lote ${lote.numero}."
        )
    }

    suspend fun ajustarConteoLote(
        productId: String,
        loteNumero: String,
        nuevoStock: Double,
        motivo: String,
        operacionIdEstable: String = ""
    ): Result<Unit> {
        if (nuevoStock.isNaN() || nuevoStock < 0.0) {
            return Result.failure(IllegalArgumentException("El stock contado no puede ser negativo."))
        }
        val (clienteId, molde, lote) = AccionesAuditorComun.cargarProductoYLote(
            firestore = firestore,
            productId = productId,
            loteNumero = loteNumero,
            preferirDisponible = false
        ) ?: return Result.failure(IllegalStateException("No encontré ese lote en esta sede."))

        val lotesActivos = molde.lotes.values.count { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }
        if (loteNumero.isBlank() && lotesActivos > 1) {
            return Result.failure(
                IllegalStateException("Este producto tiene varios lotes; indica el número de lote exacto para no confundirlo.")
            )
        }

        val decision = AjusteConteoRegla.diferencia(nuevoStock, lote.cantidad)
            ?: return Result.failure(IllegalArgumentException("El stock contado no puede ser negativo."))

        if (decision.accion == AccionAjusteConteo.CUADRA) {
            return Result.failure(
                IllegalStateException("El lote ${lote.numero} ya tiene exactamente ese stock disponible.")
            )
        }

        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val motivoFinal = motivo.trim().ifBlank { "Ajuste por conteo físico" } +
            " (sistema ${FormatoCantidadInventario.formatear(lote.cantidad, molde)}, " +
            "contado ${FormatoCantidadInventario.formatear(nuevoStock, molde)})"

        return when (decision.accion) {
            AccionAjusteConteo.INGRESAR -> {
                val sobrante = kotlin.math.round(decision.sobrante * 100.0) / 100.0
                val vencimiento = lote.vencimiento.trim()
                val dias = if (vencimiento.isNotBlank()) FechaVencimientoHelper.diasHastaVencer(vencimiento) else null
                if (vencimiento.isBlank() || dias == null || dias <= 0) {
                    return Result.failure(
                        IllegalStateException("No se puede sumar stock a un lote vencido o sin fecha de vencimiento; solo se permite descontar.")
                    )
                }
                val cmd = ComandoOperacionCompras.IngresoNoCompra(
                    operacionId = AccionesAuditorComun.idOperacion("chat_aj_in", productId, lote.numero, operacionIdEstable),
                    farmaciaId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = userEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = productId,
                    productoNombre = molde.nombre.ifBlank { lote.numero },
                    empaque = molde.empaque,
                    loteNumero = lote.numero.trim().uppercase(),
                    vencimiento = vencimiento,
                    cantidad = sobrante,
                    tipo = "SOBRANTE",
                    motivo = motivoFinal,
                    costoUnitario = 0.0,
                    usuarioRol = SessionManager.rol
                )
                AccionesAuditorComun.mapearResultadoFinanciero(
                    res = aplicarIngresoNoCompra.ejecutar(cmd),
                    fallbackError = "No se pudo registrar el ajuste positivo del lote ${lote.numero}."
                )
            }
            AccionAjusteConteo.DESCONTAR -> {
                val faltante = kotlin.math.round(decision.faltante * 100.0) / 100.0
                val cmd = ComandoOperacionCompras.SalidaAjuste(
                    operacionId = AccionesAuditorComun.idOperacion("chat_aj_out", productId, lote.numero, operacionIdEstable),
                    farmaciaId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    usuarioEmail = userEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    productId = productId,
                    productoNombre = molde.nombre.ifBlank { lote.numero },
                    loteNumero = lote.numero.trim().uppercase(),
                    cantidad = faltante,
                    tipo = "ERROR_INVENTARIO",
                    motivo = motivoFinal,
                    usuarioRol = SessionManager.rol
                )
                AccionesAuditorComun.mapearResultadoFinanciero(
                    res = aplicarSalidaAjuste.ejecutar(cmd),
                    fallbackError = "No se pudo descontar el faltante del lote ${lote.numero}."
                )
            }
            AccionAjusteConteo.CUADRA -> Result.success(Unit)
        }
    }
}
