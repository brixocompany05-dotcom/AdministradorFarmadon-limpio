package com.app.administradorfarmadon.facturacion.configuracion.modelo

/**
 * Telemetría real del estado de conexión con APISUNAT.
 * Refleja el resultado de la última llamada y evita carteles fijos engañosos.
 */
data class EstadoConexionFiscal(
    val conectado: Boolean = false,
    val estadoTexto: String = "SIN_DATOS", // ESTABLE | ERROR | ERROR_RED | SIN_CONFIGURAR | SIN_DOCUMENTOS | SIN_DATOS
    val ultimoError: String? = null,
    val ultimoDocumento: String? = null,
    val actualizadoAt: Long = 0L
)
