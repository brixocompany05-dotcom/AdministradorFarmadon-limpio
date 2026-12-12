package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.google.firebase.firestore.FieldValue
import java.util.Locale

/**
 * Padre de los asientos de bloqueo y corrección de lote (R25).
 *
 * Cada operación genera su paquete completo desde aquí: la ficha viaja por
 * [StockLotesContrato] y el kardex nace con sus llaves fijas. Nada se arma
 * a mano en el repositorio. Puro JVM: se prueba con tests unitarios.
 */
object BloqueoContrato {

    /** Paquete de cuarentena/liberación: ficha + kardex. */
    data class PaqueteBloqueo(
        val ficha: MutableMap<String, Any>,
        val kardex: Map<String, Any>
    )

    /** Llaves canónicas del kardex de bloqueo, en orden. */
    val LLAVES_KARDEX_BLOQUEO: List<String> = listOf(
        "id",
        "tipo",
        "productoId",
        "productoNombre",
        "empaque",
        "empaqueComercial",
        "loteNumero",
        "cantidad",
        "cantidadTotal",
        "cantidadComercial",
        "referenciaNumero",
        "motivo",
        "notas",
        "usuarioEmail",
        "usuarioNombre",
        "fecha",
        "fechaMs"
    )

    /**
     * Arma el paquete de cuarentena o liberación.
     *
     * @param lotes Mapa de lotes tal como debe quedar guardado.
     * @param movimientoId Identidad única del asiento.
     * @param ponerEnCuarentena true = cuarentena, false = liberación.
     * @param productId Id del producto.
     * @param productoNombre Nombre del producto.
     * @param empaque Envase para el asiento.
     * @param loteNumero Número de lote afectado.
     * @param cantOperar Cantidad movida.
     * @param motivo Motivo en palabras de farmacia.
     * @param restoDisp Disponible que queda.
     * @param restoBloq Bloqueado que queda.
     * @param usuarioEmail Quien opera.
     * @param usuarioNombre Nombre de quien opera.
     * @param ahoraMs Fecha en milisegundos.
     * @return Paquete listo para escribir.
     */
    @Suppress("LongParameterList")
    fun paqueteBloqueo(
        lotes: Map<*, *>,
        movimientoId: String,
        ponerEnCuarentena: Boolean,
        productId: String,
        productoNombre: String,
        empaque: String,
        loteNumero: String,
        cantOperar: Double,
        motivo: String,
        usuarioEmail: String,
        usuarioNombre: String,
        ahoraMs: Long
    ): PaqueteBloqueo {
        val signo = if (ponerEnCuarentena) -cantOperar else cantOperar
        val kardex = mapOf(
            "id" to movimientoId,
            "tipo" to if (ponerEnCuarentena) "BLOQUEO_CUARENTENA_LOTE" else "DESBLOQUEO_LOTE",
            "productoId" to productId,
            "productoNombre" to productoNombre,
            "empaque" to empaque,
            "empaqueComercial" to empaque,
            "loteNumero" to loteNumero,
            "cantidad" to signo,
            "cantidadTotal" to signo,
            "cantidadComercial" to signo,
            "referenciaNumero" to "Lote $loteNumero",
            // El motivo va limpio: el saldo real ya lo escribe el Kardex en su
            // propia línea, en presentaciones. Un decimal crudo como
            // "4.34000000000000003 disp" no informa, confunde.
            "motivo" to motivo,
            "notas" to if (ponerEnCuarentena) "Cuarentena: $motivo" else "Liberado: $motivo",
            "usuarioEmail" to usuarioEmail,
            "usuarioNombre" to usuarioNombre,
            "fecha" to FieldValue.serverTimestamp(),
            "fechaMs" to ahoraMs
        )
        return PaqueteBloqueo(StockLotesContrato.paqueteStock(lotes), kardex)
    }

    /** Llaves canónicas del kardex de corrección de vencimiento, en orden. */
    val LLAVES_KARDEX_CORRECCION: List<String> = listOf(
        "id",
        "tipo",
        "productoId",
        "productoNombre",
        "empaque",
        "empaqueComercial",
        "loteNumero",
        "cantidad",
        "cantidadTotal",
        "cantidadComercial",
        "referenciaNumero",
        "motivo",
        "notas",
        "usuarioEmail",
        "usuarioNombre",
        "fecha",
        "fechaMs"
    )

    /**
     * Arma el kardex de corrección de vencimiento (cantidades en cero).
     *
     * @param movimientoId Identidad única del asiento.
     * @param productId Id del producto.
     * @param productoNombre Nombre del producto.
     * @param empaque Envase para el asiento.
     * @param loteNumero Número de lote corregido.
     * @param vencActual Vencimiento anterior (o vacío).
     * @param vtoNorm Vencimiento nuevo normalizado.
     * @param motivo Motivo en palabras de farmacia.
     * @param avisoVendible Aviso cuando vuelve vendible (o vacío).
     * @param usuarioEmail Quien opera.
     * @param usuarioNombre Nombre de quien opera.
     * @param ahoraMs Fecha en milisegundos.
     * @return Mapa listo para guardar.
     */
    @Suppress("LongParameterList")
    fun kardexCorreccionVencimiento(
        movimientoId: String,
        productId: String,
        productoNombre: String,
        empaque: String,
        loteNumero: String,
        vencActual: String,
        vtoNorm: String,
        motivo: String,
        avisoVendible: String,
        usuarioEmail: String,
        usuarioNombre: String,
        ahoraMs: Long
    ): Map<String, Any> = mapOf(
        "id" to movimientoId,
        "tipo" to "CORRECCION_VENCIMIENTO",
        "productoId" to productId,
        "productoNombre" to productoNombre,
        "empaque" to empaque,
        "empaqueComercial" to empaque,
        "loteNumero" to loteNumero,
        "cantidad" to 0.0,
        "cantidadTotal" to 0.0,
        "cantidadComercial" to 0.0,
        "referenciaNumero" to "Lote $loteNumero",
        "motivo" to "Vencimiento corregido: ${vencActual.ifBlank { "sin fecha" }} → $vtoNorm. ${motivo.trim()}$avisoVendible",
        "notas" to "Corrección de vencimiento de lote $loteNumero: $vtoNorm$avisoVendible",
        "usuarioEmail" to usuarioEmail,
        "usuarioNombre" to usuarioNombre,
        "fecha" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs
    )

    /**
     * Valida un costo unitario nuevo para corregir un lote. Puro JVM.
     *
     * @return Mensaje listo para mostrar, o null si el costo es corregible.
     */
    fun validarCostoCorreccion(nuevoCosto: Double, costoActual: Double): String? = when {
        nuevoCosto.isNaN() || nuevoCosto.isInfinite() -> "Escribe un costo válido."
        nuevoCosto < 0.0 -> "El costo no puede ser negativo."
        kotlin.math.abs(nuevoCosto - costoActual) < 0.005 -> "Ese ya es el costo registrado de este lote."
        else -> null
    }

    /**
     * Valida el proveedor elegido para un lote. Puro JVM.
     *
     * @return Mensaje listo para mostrar, o null si el proveedor es asignable.
     */
    fun validarProveedorLote(proveedorNombre: String): String? =
        if (proveedorNombre.trim().isBlank()) "Elige un proveedor de la lista." else null

    /**
     * Normaliza la nota libre de un lote: sin espacios extremos y con techo
     * de 500 caracteres para que el campo no crezca sin control. Puro JVM.
     */
    fun normalizarObservacionesLote(texto: String): String = texto.trim().take(500)

    private fun montoTexto(valor: Double): String =
        "S/ " + String.format(Locale.US, "%.2f", valor)

    /**
     * Asiento kardex de la corrección del costo unitario de un lote.
     *
     * @param costoActual Costo registrado antes (0 = sin costo).
     * @param costoNuevo Costo corregido.
     */
    @Suppress("LongParameterList")
    fun kardexCorreccionCosto(
        movimientoId: String,
        productId: String,
        productoNombre: String,
        empaque: String,
        loteNumero: String,
        costoActual: Double,
        costoNuevo: Double,
        motivo: String,
        usuarioEmail: String,
        usuarioNombre: String,
        ahoraMs: Long
    ): Map<String, Any> = mapOf(
        "id" to movimientoId,
        "tipo" to "CORRECCION_COSTO",
        "productoId" to productId,
        "productoNombre" to productoNombre,
        "empaque" to empaque,
        "empaqueComercial" to empaque,
        "loteNumero" to loteNumero,
        "cantidad" to 0.0,
        "cantidadTotal" to 0.0,
        "cantidadComercial" to 0.0,
        "referenciaNumero" to "Lote $loteNumero",
        "motivo" to "Costo unitario corregido: ${montoTexto(costoActual)} → ${montoTexto(costoNuevo)}. ${motivo.trim()}",
        "notas" to "Corrección de costo de lote $loteNumero: ${montoTexto(costoNuevo)}",
        "usuarioEmail" to usuarioEmail,
        "usuarioNombre" to usuarioNombre,
        "fecha" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs
    )

    /**
     * Asiento kardex de la corrección del proveedor de un lote.
     *
     * @param proveedorAnterior Nombre anterior (o vacío si no tenía).
     * @param proveedorNuevo Nombre asignado.
     */
    @Suppress("LongParameterList")
    fun kardexCorreccionProveedor(
        movimientoId: String,
        productId: String,
        productoNombre: String,
        empaque: String,
        loteNumero: String,
        proveedorAnterior: String,
        proveedorNuevo: String,
        motivo: String,
        usuarioEmail: String,
        usuarioNombre: String,
        ahoraMs: Long
    ): Map<String, Any> = mapOf(
        "id" to movimientoId,
        "tipo" to "CORRECCION_PROVEEDOR",
        "productoId" to productId,
        "productoNombre" to productoNombre,
        "empaque" to empaque,
        "empaqueComercial" to empaque,
        "loteNumero" to loteNumero,
        "cantidad" to 0.0,
        "cantidadTotal" to 0.0,
        "cantidadComercial" to 0.0,
        "referenciaNumero" to "Lote $loteNumero",
        "motivo" to "Proveedor del lote corregido: ${proveedorAnterior.ifBlank { "Sin proveedor" }} → ${proveedorNuevo.trim()}. ${motivo.trim()}",
        "notas" to "Corrección de proveedor de lote $loteNumero: ${proveedorNuevo.trim()}",
        "usuarioEmail" to usuarioEmail,
        "usuarioNombre" to usuarioNombre,
        "fecha" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs
    )
}
