package com.app.administradorfarmadon.suscripcion.alertas.datos

import androidx.compose.runtime.Immutable

enum class TipoAlertaSuscripcion {
    PAGO_EXITOSO,
    AVISO_PREVENTIVO_7D,
    COMPROBANTE_OBSERVADO,
    ERROR_VERIFICACION
}

@Immutable
data class AlertaSuscripcionItem(
    val id: String = "",
    val tipo: TipoAlertaSuscripcion = TipoAlertaSuscripcion.PAGO_EXITOSO,
    val titulo: String = "",
    val mensaje: String = "",
    val fechaReferencia: String = "",
    val esPersistente: Boolean = false,
    val autoHideSegundos: Int = 6,
    val esSoloAdminODueno: Boolean = false,
    /**
     * Documento que originó el aviso (ej. la constancia aprobada), para reconocer
     * con exactitud de qué se trata sin adivinar por el texto. Vacío si no aplica.
     */
    val referenciaId: String = ""
)
