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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
            .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = if (esEdicion) "Editar datos · ${tipo.nombre}" else "Datos de cobro · ${tipo.nombre}",
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary
        )

        if (campos.isEmpty()) {
            Text(
                text = "Este tipo de pago funciona por referencia y no requiere datos adicionales obligatorios.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        } else {
            val columnas = if (campos.size == 1) listOf(campos) else campos.chunked(2)
            columnas.forEach { fila ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    fila.forEach { campo ->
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
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        BotonPastilla(
            texto = if (procesando) "Guardando..." else "Guardar configuración de pago",
            onClick = onGuardar,
            icono = Icons.Default.Save,
            principal = true,
            habilitado = !procesando && hayCambios,
            cargando = procesando,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
