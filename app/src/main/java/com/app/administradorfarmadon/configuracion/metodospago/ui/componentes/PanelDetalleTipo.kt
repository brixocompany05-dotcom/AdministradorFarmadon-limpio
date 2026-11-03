package com.app.administradorfarmadon.configuracion.metodospago.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TipoPagoFijo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Panel derecho con los detalles del canal de pago seleccionado, con el
 * aspecto de iOS.
 *
 * Conecta los componentes visuales con el estado canónico Padre y propaga eventos UDF.
 *
 * @param tipo Canal de pago abierto.
 * @param cuentaActual Cuenta registrada del canal, si la hay.
 * @param formularioDatos Mapa con los valores vigentes en el formulario.
 * @param hayCambiosFormulario Indica si los valores editados difieren del estado persistido.
 * @param tipoUnicoActivo true si el canal único está habilitado.
 * @param procesandoId Id de la operación en curso, si la hay.
 * @param mensajeError Error real, si lo hubo.
 * @param mensajeExito Confirmación real, si la hubo.
 * @param onFormularioDatoChanged Aviso con el cambio de un campo.
 * @param onGuardarFormulario Aviso al guardar la configuración.
 * @param onToggleUnico Aviso al activar o desactivar el canal único.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PanelDetalleTipo(
    tipo: TipoPagoFijo,
    cuentaActual: InstanciaPago?,
    formularioDatos: Map<String, String>,
    hayCambiosFormulario: Boolean,
    tipoUnicoActivo: Boolean,
    procesandoId: String?,
    mensajeError: String?,
    mensajeExito: String?,
    onFormularioDatoChanged: (campoId: String, nuevoValor: String) -> Unit,
    onGuardarFormulario: () -> Unit,
    onToggleUnico: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val esUnico = tipo.unica

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Cabecera del canal
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoAjusteApple(
                icono = tipo.icono,
                color = tipo.colorMarca,
                modifier = Modifier.size(36.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = tipo.nombre,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tipo.descripcion,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }
        }

        LineaFina()

        // Banners de feedback de error o éxito
        mensajeError?.let {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.rojo.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = EstiloApple.rojo,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = it,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        mensajeExito?.let {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.verde.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EstiloApple.verde,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = it,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Explicación del canal
        Text(
            text = if (esUnico) {
                "Este medio de pago funciona directamente en el mostrador. Al activarlo, el personal de caja podrá registrar pagos usando este canal."
            } else {
                "Registra los datos oficiales de cobro (número de teléfono, CCI o titular) para que el personal de caja valide las transferencias de los clientes en esta sede."
            },
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = FDColors.TextSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                .padding(14.dp)
        )

        if (esUnico) {
            PanelTipoUnico(
                tipo = tipo,
                activo = tipoUnicoActivo,
                procesando = procesandoId != null,
                onToggle = onToggleUnico
            )
        } else {
            val procesandoForm = if (cuentaActual != null) {
                procesandoId == "datos-${cuentaActual.id}"
            } else {
                procesandoId == "nueva-${tipo.id}"
            }
            FormularioCampos(
                tipo = tipo,
                valores = formularioDatos,
                hayCambios = hayCambiosFormulario,
                procesando = procesandoForm,
                onValorCambio = onFormularioDatoChanged,
                onGuardar = onGuardarFormulario,
                esEdicion = cuentaActual != null
            )
        }
    }
}
