package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Sección para configurar impresión de comprobantes, apertura de gaveta, umbral DNI SUNAT y receta.
 */
@Composable
fun SeccionComprobantesYReceta(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    TarjetaContenedorSeccion(
        icono = Icons.AutoMirrored.Filled.ReceiptLong,
        titulo = "Comprobantes y recetas médicas",
        descripcion = "Opciones de impresión del ticket de venta y validación de medicamentos controlados."
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CampoEtiquetaApple(
                valor = state.copiasTicketStr,
                onValorCambio = { viewModel.onCopiasTicketChange(it) },
                etiqueta = "Copias de ticket",
                placeholder = "1",
                teclado = KeyboardType.Number,
                modifier = Modifier.width(160.dp),
                textoAyuda = "De 1 a 5 copias impresas"
            )

            CampoEtiquetaApple(
                valor = state.pieTicket,
                onValorCambio = { viewModel.onPieTicketChange(it) },
                etiqueta = "Mensaje al pie del ticket",
                placeholder = "Texto impreso al final",
                modifier = Modifier.weight(1f),
                textoAyuda = "Texto impreso al final del comprobante"
            )
        }

        Spacer(Modifier.height(4.dp))

        TarjetaSwitchInteractiva(
            titulo = "Abrir cajón de dinero al cobrar en efectivo",
            descripcion = "Si la venta se paga en efectivo (aunque sea en parte), la impresora abre el cajón al terminar el ticket. Reimprimir un ticket nunca abre el cajón.",
            checked = state.abrirCajonConEfectivo,
            onCheckedChange = { viewModel.onAbrirCajonConEfectivoChange(it) }
        )

        CampoEtiquetaApple(
            valor = state.montoMinDocStr,
            onValorCambio = { viewModel.onMontoMinDocChange(it) },
            etiqueta = "Monto para solicitar DNI o RUC (S/)",
            placeholder = "700.00",
            teclado = KeyboardType.Decimal,
            modifier = Modifier.fillMaxWidth(),
            textoAyuda = "Desde este total de compra se exige ingresar los datos del cliente"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Mínimo legal obligado por SUNAT: S/ 700.00. Puedes mantener este monto o elevarlo según tu política interna.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        }

        Spacer(Modifier.height(4.dp))

        // Opción: Receta médica
        TarjetaSwitchInteractiva(
            titulo = "Validar receta médica para productos de venta controlada",
            descripcion = "Solicita confirmación a la persona de caja antes de cobrar medicamentos que requieren receta médica.",
            checked = state.exigirConfirmacionReceta,
            onCheckedChange = { viewModel.onExigirConfirmacionRecetaChange(it) }
        )
    }
}
