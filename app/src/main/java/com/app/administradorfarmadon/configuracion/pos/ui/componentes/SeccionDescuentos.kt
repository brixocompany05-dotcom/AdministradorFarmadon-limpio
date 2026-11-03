package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Percent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple

/**
 * Sección para configurar límites de descuentos permitidos en el mostrador del POS.
 */
@Composable
fun SeccionDescuentos(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    TarjetaContenedorSeccion(
        icono = Icons.Default.Percent,
        titulo = "Descuentos en mostrador",
        descripcion = "Límites máximos de descuento que puede otorgar la persona de caja directamente al vender."
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CampoEtiquetaApple(
                valor = state.maxPctStr,
                onValorCambio = { viewModel.onMaxPctChange(it) },
                etiqueta = "Descuento máximo (%)",
                placeholder = "0",
                teclado = KeyboardType.Number,
                modifier = Modifier.weight(1f),
                textoAyuda = "Porcentaje máximo por venta"
            )

            CampoEtiquetaApple(
                valor = state.maxMontoStr,
                onValorCambio = { viewModel.onMaxMontoChange(it) },
                etiqueta = "Monto máximo en descuento (S/)",
                placeholder = "0.00",
                teclado = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
                textoAyuda = "Límite en soles por venta"
            )
        }
    }
}
