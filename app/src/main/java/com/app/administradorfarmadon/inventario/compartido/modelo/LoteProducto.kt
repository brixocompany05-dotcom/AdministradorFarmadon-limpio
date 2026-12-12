package com.app.administradorfarmadon.inventario.compartido.modelo

data class LoteProducto(
    val numero: String = "",
    val vencimiento: String = "",
    val cantidad: Double = 0.0,
    val cantidadBloqueada: Double = 0.0, // Unidades retenidas operativamente o en cuarentena sanitaria
    val fecha: String = "",
    val costoCompraUnitario: Double = 0.0,
    val costoUltimoIngreso: Double = 0.0,
    val costoUltimoIngresoUnitario: Double = 0.0,
    val observaciones: String = "",
    val motivoBloqueo: String = "",
    val timestampUltimoBloqueo: Long = 0L,
    val nroFactura: String = "",
    val condicionPago: String = "CONTADO",
    val fechaVencimientoPago: String = "",
    val estadoPago: String = "PAGADO",
    val tipoDocumento: String = "",
    val iva: Double = 0.0,
    val descuentos: Double = 0.0,
    val retenciones: Map<String, Double> = emptyMap(),
    val createdByUserId: String = "",
    val createdByUserName: String = "",
    val createdAt: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val loteId: String = "",
    val noValorizado: Boolean = false,
    /** Origen del lote: CANJE, RECEPCION_PEDIDO, INGRESO_DIRECTO, MUESTRA... */
    val origen: String = "",
    /** Verdadero cuando el lote nació como reposición de un reclamo. */
    val esCanje: Boolean = false,
    /** Expediente de reclamo que originó esta reposición. */
    val reclamoId: String = "",
    /**
     * Nº de unidades de este lote que ya fueron vendidas/dispensadas.
     * Lo actualiza la caja (POS) dentro de la MISMA transacción de la venta.
     * Permite que anularIngresoLote verifique "¿ya vendió?" DENTRO de su transacción
     * (Firestore no permite consultas adentro), cerrando la carrera con la venta.
     */
    val ventasRegistradas: Double = 0.0,
    /** Retiro compartido que bloquea este lote (vacío = sin retiro). */
    val retiroLoteId: String = "",
    /** Verdadero mientras el retiro está ACTIVO. */
    val retiroLoteActivo: Boolean = false,
    /** Motivo visible del retiro. */
    val retiroLoteMotivo: String = "",
    /** Momento del retiro (reloj del servidor). */
    val retiroLoteEnMs: Long = 0L,
    /** Quién marcó el retiro. */
    val retiroLotePor: String = "",
    /** Estado del retiro: ACTIVO o LIBERADO. */
    val retiroLoteEstado: String = ""
) {
    /**
     * Clave estable para reconocer ESTE lote aunque cambie su stock.
     *
     * Una terminal puede vender o retirar unidades del mismo lote en vivo; la
     * selección de la persona debe seguir apuntando al mismo lote por su
     * identidad (loteId o número), nunca por la lista completa ni por el objeto
     * viejo con su cantidad anterior.
     */
    val claveIdentidad: String
        get() = loteId.trim().ifBlank { numero.trim() }.uppercase()
}
