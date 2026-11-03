package com.app.administradorfarmadon.suscripcion.reportepago.modelo

import androidx.compose.runtime.Immutable

@Immutable
data class MetodoPagoBrixoItem(
    val id: String = "",
    // País de la cuenta (PE, CL, ...). Vacío = cuenta legada anterior al filtro por país;
    // se conserva y se muestra a todos, no se pierde.
    val paisIso: String = "",
    val bancoNombre: String = "",
    val tipoCuenta: String = "CORRIENTE",
    val moneda: String = "PEN",
    val numeroCuenta: String = "",
    val numeroCci: String = "",
    val titular: String = "",
    val iconoKey: String = ""
)

@Immutable
data class BrixoCanalesPagoInfo(
    val razonSocial: String = "",
    val ruc: String = "",
    val whatsappCobranzas: String = "",
    val emailCobranzas: String = "",
    val mensajePrellenado: String = "Hola BRIXO, adjunto comprobante de pago de mi farmacia.",
    val metodosActivos: List<MetodoPagoBrixoItem> = emptyList()
)

@Immutable
data class ResumenPlanPago(
    val planNombre: String = "Plan Estándar",
    val precioMensual: Double = 0.0,
    val precioProximaRenovacion: Double? = null
)
