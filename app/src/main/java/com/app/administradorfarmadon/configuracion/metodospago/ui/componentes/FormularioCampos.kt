package com.app.administradorfarmadon.configuracion.metodospago.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TipoPagoFijo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Formulario para ingresar datos de cuentas (Yape, Plin, BCP, BBVA, Interbank, etc.)
 * con el aspecto de iOS.
 *
 * Componente puro UDF (R25): recibe los valores reactivos directamente del estado Padre
 * y emite eventos hacia el ViewModel a través de [onValorCambio]. Cero copias de estado locales.
 *
 * @param tipo Definición del canal de cobro en el catálogo fijo.
 * @param valores Mapa con los valores vigentes en el formulario.
 * @param hayCambios Indica si los valores editados difieren del estado persistido.
 * @param procesando Bloquea la edición si una transacción está en curso.
 * @param onValorCambio Callback ejecutado cuando el usuario escribe en un campo.
 * @param onGuardar Dispara la persistencia canónica.
 * @param modifier Modificador del contenedor.
 * @param esEdicion Indica si se trata de edición de cuenta existente o alta de una nueva.
 */
@Composable
fun FormularioCampos(
    tipo: TipoPagoFijo,
    valores: Map<String, String>,
    hayCambios: Boolean,
    procesando: Boolean,
    onValorCambio: (campoId: String, nuevoValor: String) -> Unit,
    onGuardar: () -> Unit,
    modifier: Modifier = Modifier,
    esEdicion: Boolean = false
) {
    val campos = tipo.campos

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPista, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (esEdicion) "Datos de cobro guardados" else "Configura los datos para cobrar",
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary
        )

        if (campos.isEmpty()) {
            Text(
                text = "No requiere datos adicionales.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        } else {
            val focusRequesters = remember(tipo.id, campos.size) {
                List(campos.size) { FocusRequester() }
            }
            val indices = campos.indices.toList().chunked(if (campos.size == 1) 1 else 2)
            indices.forEach { filaIndices ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    filaIndices.forEach { idx ->
                        val campo = campos[idx]
                        val tieneSiguiente = idx + 1 < campos.size
                        Box(modifier = Modifier.weight(1f)) {
                            CampoEtiquetaApple(
                                valor = valores[campo.id] ?: "",
                                onValorCambio = { nuevo ->
                                    val limpio = if (campo.esNumerico) {
                                        nuevo.filter { it.isDigit() || it == ' ' || it == '-' }
                                    } else {
                                        nuevo
                                    }
                                    onValorCambio(campo.id, limpio)
                                },
                                etiqueta = campo.etiqueta,
                                placeholder = campo.placeholder,
                                teclado = if (campo.esNumerico) KeyboardType.Number else KeyboardType.Text,
                                habilitado = !procesando,
                                campoModifier = Modifier.focusRequester(focusRequesters[idx]),
                                accionTeclado = if (tieneSiguiente) ImeAction.Next else ImeAction.Done,
                                alSiguiente = if (tieneSiguiente) {
                                    { focusRequesters[idx + 1].requestFocus() }
                                } else null,
                                mostrarLimpiar = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        BotonPastilla(
            texto = when {
                procesando -> "Guardando…"
                esEdicion -> "Guardar cambios"
                else -> "Activar y guardar"
            },
            onClick = onGuardar,
            icono = Icons.Default.Save,
            principal = true,
            habilitado = !procesando && hayCambios,
            cargando = procesando,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
