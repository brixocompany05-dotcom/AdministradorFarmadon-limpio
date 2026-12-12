package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.runtime.Composable
import compose.icons.FeatherIcons
import compose.icons.feathericons.CreditCard
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel

/**
 * Reglas simples de cobro y manejo de efectivo en mostrador (sin cajas de texto confusas).
 */
@Composable
fun SeccionCajaYEfectivo(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    val retiroActual = state.retiroMaxStr.toDoubleOrNull() ?: 0.0
    val opcionesBase = listOf(0.0, 100.0, 300.0, 500.0)
    val opciones = rememberOpcionesMonto(opcionesBase, retiroActual)

    TarjetaContenedorSeccion(
        icono = FeatherIcons.CreditCard,
        titulo = "Cobros y efectivo",
        descripcion = "Cómo cobra la caja y cuánto efectivo se puede retirar en el turno."
    ) {
        TarjetaSwitchInteractiva(
            titulo = "Permitir pagar con varios métodos a la vez",
            descripcion = "Por ejemplo: una parte en efectivo y el resto con Yape o tarjeta.",
            checked = state.permitirPagoMixto,
            onCheckedChange = { viewModel.onPermitirPagoMixtoChange(it) }
        )

        TarjetaSwitchInteractiva(
            titulo = "Redondear efectivo a S/ 0.10",
            descripcion = "Solo se redondea cuando pagan con billetes o monedas.",
            checked = state.redondearEfectivo,
            onCheckedChange = { viewModel.onRedondearEfectivoChange(it) }
        )

        PildorasOpcionPos(
            pregunta = "Tope máximo cada vez que retiran efectivo de caja",
            opciones = opciones.map { monto ->
                monto to if (monto <= 0.0) "Sin límite" else "Hasta S/ ${monto.toInt()}"
            },
            seleccionada = retiroActual,
            onSeleccionar = { monto -> viewModel.seleccionarTopeRetiro(monto) }
        )
    }
}

private fun rememberOpcionesMonto(base: List<Double>, actual: Double): List<Double> {
    if (actual <= 0.0 || base.any { kotlin.math.abs(it - actual) < 0.01 }) return base
    return (base + actual).sorted()
}
