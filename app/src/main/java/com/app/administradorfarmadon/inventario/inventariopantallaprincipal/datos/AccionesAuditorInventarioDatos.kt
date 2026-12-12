package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Fachada de escritura del Auditor de Inventario.
 * Delega cada responsabilidad a su módulo dedicado de catálogo, lotes o pedidos/proveedores.
 */
class AccionesAuditorInventarioDatos(
    private val firestore: FirebaseFirestore = FarmadonFirestore.db
) {
    private val catalogo = AccionesCatalogoAuditorDatos(firestore)
    private val lotes = AccionesLotesAuditorDatos(firestore)
    private val pedidosProveedores = AccionesPedidosProveedoresAuditorDatos(firestore)

    suspend fun pausarProductos(productIds: List<String>): Result<Unit> =
        catalogo.pausarProductos(productIds)

    suspend fun reactivarProductos(productIds: List<String>): Result<Unit> =
        catalogo.reactivarProductos(productIds)

    suspend fun unificarCategoria(productIds: List<String>, categoriaCanonica: String): Result<Unit> =
        catalogo.unificarCategoria(productIds, categoriaCanonica)

    suspend fun armarPedidoProductos(
        productos: List<PharmProduct>,
        cantidadesPorId: Map<String, Int>,
        enviarDirecto: Boolean = false,
        operacionIdEstable: String = ""
    ): Result<String> =
        pedidosProveedores.armarPedidoProductos(productos, cantidadesPorId, enviarDirecto, operacionIdEstable)

    suspend fun liberarLoteCuarentena(productId: String, loteNumero: String, operacionIdEstable: String = ""): Result<Unit> =
        lotes.liberarLoteCuarentena(productId, loteNumero, operacionIdEstable)

    suspend fun retenerLoteCuarentena(
        productId: String,
        loteNumero: String,
        cantidad: Double,
        motivo: String,
        operacionIdEstable: String = ""
    ): Result<Unit> =
        lotes.retenerLoteCuarentena(productId, loteNumero, cantidad, motivo, operacionIdEstable)

    suspend fun priorizarLote(productId: String, loteNumero: String): Result<Unit> =
        lotes.priorizarLote(productId, loteNumero)

    suspend fun darDeBajaLote(productId: String, loteNumero: String, operacionIdEstable: String = ""): Result<Unit> =
        lotes.darDeBajaLote(productId, loteNumero, operacionIdEstable)

    suspend fun eliminarLoteCompleto(
        productId: String,
        loteNumero: String,
        motivo: String,
        operacionIdEstable: String = ""
    ): Result<Unit> =
        lotes.eliminarLoteCompleto(productId, loteNumero, motivo, operacionIdEstable)

    suspend fun corregirVencimientoLote(
        productId: String,
        loteNumero: String,
        nuevoVencimiento: String,
        motivo: String,
        operacionIdEstable: String = ""
    ): Result<Unit> =
        lotes.corregirVencimientoLote(productId, loteNumero, nuevoVencimiento, motivo, operacionIdEstable)

    suspend fun ingresarSinCompraLote(
        productId: String,
        loteNumero: String,
        vencimiento: String,
        cantidad: Double,
        tipoIngreso: String,
        motivo: String,
        operacionIdEstable: String = "",
        costoUnitarioBase: Double = 0.0
    ): Result<Unit> =
        lotes.ingresarSinCompraLote(
            productId, loteNumero, vencimiento, cantidad, tipoIngreso, motivo,
            operacionIdEstable, costoUnitarioBase
        )

    suspend fun devolverLoteProveedor(
        productId: String,
        loteNumero: String,
        cantidad: Double,
        motivo: String,
        modalidadCompensacion: String,
        guiaRetiro: String = "",
        operacionIdEstable: String = ""
    ): Result<Unit> =
        pedidosProveedores.devolverLoteProveedor(
            productId,
            loteNumero,
            cantidad,
            motivo,
            modalidadCompensacion,
            guiaRetiro,
            operacionIdEstable
        )

    suspend fun canjearLoteProveedor(
        productId: String,
        loteOrigenNumero: String,
        cantidad: Double,
        nuevoLoteNumero: String,
        nuevoVencimiento: String,
        motivo: String,
        guiaCanje: String = "",
        operacionIdEstable: String = ""
    ): Result<Unit> =
        pedidosProveedores.canjearLoteProveedor(
            productId,
            loteOrigenNumero,
            cantidad,
            nuevoLoteNumero,
            nuevoVencimiento,
            motivo,
            guiaCanje,
            operacionIdEstable
        )

    suspend fun resolverReclamoProveedor(
        productId: String,
        reclamoId: String,
        loteNumero: String,
        resolucion: String,
        notaCreditoNumero: String,
        detalle: String
    ): Result<Unit> =
        pedidosProveedores.resolverReclamoProveedor(
            productId,
            reclamoId,
            loteNumero,
            resolucion,
            notaCreditoNumero,
            detalle
        )

    suspend fun sacarStockLote(
        productId: String,
        loteNumero: String,
        cantidad: Double,
        motivo: String,
        operacionIdEstable: String = ""
    ): Result<Unit> =
        lotes.sacarStockLote(productId, loteNumero, cantidad, motivo, operacionIdEstable)

    suspend fun asignarProveedor(
        productId: String,
        proveedorId: String,
        proveedorNombre: String
    ): Result<Unit> =
        pedidosProveedores.asignarProveedor(productId, proveedorId, proveedorNombre)

    suspend fun crearProveedorYAsignar(
        nombre: String,
        documentoFiscal: String,
        telefono: String,
        correo: String,
        productIds: List<String>,
        productos: List<PharmProduct>
    ): Result<String> =
        pedidosProveedores.crearProveedorYAsignar(
            nombre,
            documentoFiscal,
            telefono,
            correo,
            productIds,
            productos
        )

    suspend fun ajustarConteoLote(
        productId: String,
        loteNumero: String,
        nuevoStock: Double,
        motivo: String,
        operacionIdEstable: String = ""
    ): Result<Unit> =
        lotes.ajustarConteoLote(productId, loteNumero, nuevoStock, motivo, operacionIdEstable)

    suspend fun actualizarStockMinimo(productId: String, nuevoMinimo: Int): Result<Unit> =
        catalogo.actualizarStockMinimo(productId, nuevoMinimo)

    suspend fun actualizarPrecioVenta(
        productId: String,
        nuevoPrecio: Double,
        presentacionObjetivo: String = ""
    ): Result<Unit> =
        catalogo.actualizarPrecioVenta(productId, nuevoPrecio, presentacionObjetivo)

    suspend fun editarPresentacionProducto(
        productId: String,
        presentacionObjetivo: String,
        nuevoNombre: String,
        nuevoEmpaque: String,
        nuevoContenido: Double,
        nuevaUnidad: String
    ): Result<Unit> =
        catalogo.editarPresentacionProducto(
            productId,
            presentacionObjetivo,
            nuevoNombre,
            nuevoEmpaque,
            nuevoContenido,
            nuevaUnidad
        )
}
