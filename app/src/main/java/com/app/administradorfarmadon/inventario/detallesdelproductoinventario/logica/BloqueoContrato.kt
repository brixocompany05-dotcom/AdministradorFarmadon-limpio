package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.google.firebase.firestore.FieldValue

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
        restoDisp: Double,
        restoBloq: Double,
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
            "motivo" to "$motivo (Saldo: $restoDisp disp / $restoBloq bloq)",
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
}
