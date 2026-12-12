package com.app.administradorfarmadon.clientes.modelo

/**
 * MODELO DEL DIRECTORIO DE CLIENTES DE LA FARMACIA (R1/R3/R12: cero campos ficticios).
 *
 * El documento vive en: farmacias/{farmaciaId}/clientes/{numeroDocumento}
 * El ID del documento es el mismo número de documento (DNI o RUC),
 * garantizando unicidad física a nivel de base de datos sin duplicados entre terminales.
 */
data class ClienteFarmacia(
    val id: String = "",
    val tipoDocumento: String = "DNI", // DNI | RUC
    val numeroDocumento: String = "",
    val nombre: String = "",
    val telefono: String = "",
    val direccion: String = "",
    val notas: String = "",
    val creadoPor: String = "",
    val fechaMs: Long = 0L,
    /** Saldo vigente de puntos acumulados en la farmacia (compartido entre sedes). */
    val puntos: Long = 0L,
    /** Total histórico de puntos ganados por el cliente. */
    val puntosAcumuladosHistoricos: Long = 0L,
    /** Total histórico de puntos canjeados en mostrador. */
    val puntosCanjeadosHistoricos: Long = 0L,
    /** Versión para control optimista al acumular/canjear desde varias cajas (R26). */
    val fidelizacionVersion: Long = 0L
) {
    val esDni: Boolean get() = tipoDocumento == "DNI"
    val esRuc: Boolean get() = tipoDocumento == "RUC"
}
