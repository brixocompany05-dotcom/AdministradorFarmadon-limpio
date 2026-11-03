package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple

/**
 * Sección para configurar normas de manejo de dinero, arqueo a ciegas, redondeo y topes de caja.
 */
@Composable
fun SeccionCajaYEfectivo(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    TarjetaContenedorSeccion(
        icono = Icons.Default.PointOfSale,
        titulo = "Control de dinero y caja",
        descripcion = "Normas para el retiro de efectivo, entrega de vuelto y modalidad de cierre de turno."
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CampoEtiquetaApple(
                valor = state.retiroMaxStr,
                onValorCambio = { viewModel.onRetiroMaxChange(it) },
                etiqueta = "Retiro máximo de caja (S/)",
                placeholder = "0.00",
                teclado = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
                textoAyuda = "Tope por cada salida manual de dinero"
            )

            CampoEtiquetaApple(
                valor = state.vueltoMaxStr,
                onValorCambio = { viewModel.onVueltoMaxChange(it) },
                etiqueta = "Vuelto máximo permitido (S/)",
                placeholder = "0.00",
                teclado = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
                textoAyuda = "Límite de cambio en efectivo"
            )
        }

        Spacer(Modifier.height(4.dp))

        // Opción 1: Arqueo a ciegas
        TarjetaSwitchInteractiva(
            titulo = "Cierre de caja a ciegas (arqueo transparente)",
            descripcion = "La persona de caja declara el dinero en físico que contó sin ver la suma que calculó el sistema.",
            checked = state.entregaCiegaTurno,
            onCheckedChange = { viewModel.onEntregaCiegaTurnoChange(it) }
        )

        Spacer(Modifier.height(4.dp))

        // Opción 2: Redondeo a S/ 0.10 en efectivo
        TarjetaSwitchInteractiva(
            titulo = "Redondear el total al cobrar en efectivo (a S/ 0.10)",
            descripcion = "Cuando la venta se paga en efectivo, el total se ajusta al múltiplo de S/ 0.10 más cercano (ej. 12.37 → 12.40). El ticket muestra el ajuste. Si se paga 100% con Yape o tarjeta, no se redondea.",
            checked = state.redondearEfectivo,
            onCheckedChange = { viewModel.onRedondearEfectivoChange(it) }
        )

        // Topes avanzados: colapsados para no estorbar a la botica simple.
        var topesAbiertos by remember { mutableStateOf(false) }
        BotonTexto(
            texto = if (topesAbiertos) "Ocultar topes avanzados" else "Topes avanzados (opcional)",
            onClick = { topesAbiertos = !topesAbiertos }
        )
        if (topesAbiertos) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CampoEtiquetaApple(
                    valor = state.ingresoMaxStr,
                    onValorCambio = { viewModel.onIngresoMaxChange(it) },
                    etiqueta = "Ingreso máximo (S/)",
                    placeholder = "0.00",
                    teclado = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                    textoAyuda = "Tope por ingreso manual"
                )
                CampoEtiquetaApple(
                    valor = state.ajusteMaxStr,
                    onValorCambio = { viewModel.onAjusteMaxChange(it) },
                    etiqueta = "Ajuste máximo (S/)",
                    placeholder = "0.00",
                    teclado = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                    textoAyuda = "Tope por ajuste de cierre"
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CampoEtiquetaApple(
                    valor = state.retiroMaxDiarioStr,
                    onValorCambio = { viewModel.onRetiroMaxDiarioChange(it) },
                    etiqueta = "Retiros por turno (S/)",
                    placeholder = "0.00",
                    teclado = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                    textoAyuda = "Acumulado máximo por turno"
                )
                CampoEtiquetaApple(
                    valor = state.fondoMaxStr,
                    onValorCambio = { viewModel.onFondoMaxChange(it) },
                    etiqueta = "Fondo inicial máximo (S/)",
                    placeholder = "0.00",
                    teclado = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                    textoAyuda = "Tope al abrir turno"
                )
            }
        }
    }
}
