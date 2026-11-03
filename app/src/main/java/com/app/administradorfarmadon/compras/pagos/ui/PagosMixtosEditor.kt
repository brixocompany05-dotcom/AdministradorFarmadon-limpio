package com.app.administradorfarmadon.compras.pagos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.pagos.logica.EtiquetaMetodoPago
import com.app.administradorfarmadon.compras.pagos.logica.PagosMixtosEditorState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Editor visual del pago mixto con el aire de una app de iOS.
 *
 * Un solo paso: todos los métodos están a la vista como cápsulas; tocar una abre
 * su detalle (monto y número de operación). Los métodos ya usados quedan marcados
 * en azul del sistema y se pueden quitar con calma. Cero reglas de negocio aquí:
 * la verdad vive en [PagosMixtosEditorState].
 *
 * @param estado Estado y operaciones reactivas del editor mixto.
 * @param modificador Modificador visual externo de Compose.
 * @param soloLectura Indica si los campos se dibujan bloqueados.
 * @param simboloMoneda Símbolo monetario canónico del contrato fiscal (F3).
 */
@Composable
fun PagosMixtosEditor(
    estado: PagosMixtosEditorState,
    modificador: Modifier = Modifier,
    soloLectura: Boolean = false,
    simboloMoneda: String = ""
) {
    Column(modifier = modificador, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "¿Cómo se pagó?",
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary
        )

        // Todos los métodos visibles como cápsulas: tocar uno lo agrega. Se acomodan
        // en varias líneas para que nunca se aprieten ni queden cortados.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            estado.opcionesMetodo.forEach { opcion ->
                val usado = estado.filas.any { it.metodo == opcion }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (usado) {
                                EstiloApple.acento.copy(alpha = 0.12f)
                            } else {
                                EstiloApple.fondoCampo
                            }
                        )
                        .toqueApple(enabled = !soloLectura) {
                            if (usado) {
                                estado.quitarPorMetodo(opcion)
                            } else {
                                estado.agregarMetodoEspecifico(opcion)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (usado) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = opcion,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 13.sp,
                            fontWeight = if (usado) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = if (usado) EstiloApple.acento else FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Método único con auto-completar (ej. Recepción al contado): se muestra
        // el total ya puesto, sin pedir que la persona lo vuelva a escribir.
        if (estado.autoCompletarTotalUnicoMetodo && estado.filas.size == 1) {
            val fila = estado.filas.first()
            val necesitaOperacion = EtiquetaMetodoPago.requiereOperacion(fila.metodo)
            var operacionAbierta by remember(fila.id) { mutableStateOf(fila.operacion.isNotBlank()) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.fondoCampo)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = fila.metodo,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        InsigniaCapsula(
                            texto = "100% al contado",
                            color = EstiloApple.verde
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "$simboloMoneda " + String.format(Locale.US, "%.2f", estado.montoMaximoActual),
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Quitar método",
                            tint = FDColors.TextTertiary,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(50))
                                .toqueApple(enabled = !soloLectura) {
                                    estado.quitarPorMetodo(fila.metodo)
                                }
                        )
                    }
                }

                if (necesitaOperacion) {
                    val textoOperacion = if (operacionAbierta) {
                        "Ocultar N° de operación"
                    } else {
                        "Añadir N° de operación (opcional)"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .toqueApple(enabled = true) {
                                operacionAbierta = !operacionAbierta
                            }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = textoOperacion,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = EstiloApple.acento
                        )
                        Icon(
                            imageVector = if (operacionAbierta) {
                                Icons.Default.ExpandLess
                            } else {
                                Icons.Default.ExpandMore
                            },
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (operacionAbierta || fila.operacion.isNotBlank()) {
                        CampoEtiquetaApple(
                            valor = fila.operacion,
                            onValorCambio = { estado.cambiarOperacion(fila.id, it) },
                            etiqueta = "N° de operación",
                            placeholder = "Opcional",
                            habilitado = !soloLectura,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            // Detalle de cada método elegido (pagos divididos o edición manual).
            estado.filas.forEachIndexed { indice, fila ->
                val excede = (fila.montoTexto.replace(',', '.').toDoubleOrNull() ?: 0.0) >
                    estado.montoMaximoParaFila(fila.id) + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
                val necesitaOperacion = EtiquetaMetodoPago.requiereOperacion(fila.metodo)
                var operacionAbierta by remember(fila.id) { mutableStateOf(fila.operacion.isNotBlank()) }

                if (indice > 0) SeparadorFino()

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = fila.metodo,
                            modifier = Modifier.weight(1f),
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Quitar método",
                            tint = FDColors.TextTertiary,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(50))
                                .toqueApple(enabled = !soloLectura) {
                                    estado.quitarPorMetodo(fila.metodo)
                                }
                        )
                    }
                    CampoEtiquetaApple(
                        valor = fila.montoTexto,
                        onValorCambio = { estado.cambiarMonto(fila.id, it) },
                        etiqueta = "Monto a pagar ($simboloMoneda)",
                        placeholder = "0.00",
                        teclado = KeyboardType.Decimal,
                        textoError = if (excede) {
                            "Supera el total de la compra ($simboloMoneda " +
                                String.format(Locale.US, "%.2f", estado.montoMaximoActual) + ")"
                        } else {
                            null
                        },
                        habilitado = !soloLectura,
                        modifier = Modifier.fillMaxWidth()
                    )
                    // N° de operación: solo donde existe de verdad (Yape, Plin,
                    // transferencia, cheque). Se expande/contrae para no estorbar.
                    if (necesitaOperacion) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .toqueApple(enabled = true) {
                                    operacionAbierta = !operacionAbierta
                                }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = if (operacionAbierta) {
                                    "Ocultar N° de operación"
                                } else {
                                    "Añadir N° de operación (opcional)"
                                },
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = EstiloApple.acento
                            )
                            Icon(
                                imageVector = if (operacionAbierta) {
                                    Icons.Default.ExpandLess
                                } else {
                                    Icons.Default.ExpandMore
                                },
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (operacionAbierta || fila.operacion.isNotBlank()) {
                            CampoEtiquetaApple(
                                valor = fila.operacion,
                                onValorCambio = { estado.cambiarOperacion(fila.id, it) },
                                etiqueta = "N° de operación",
                                placeholder = "Opcional",
                                habilitado = !soloLectura,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Guía en vivo: sin métodos explica qué hacer; con 2 o más, cómo va el reparto.
        if (estado.filas.isEmpty() || estado.filas.size > 1) {
            val estaExcedido = estado.sumaExcedeTotal || estado.algunaPorcionExcede
            val estaCompleto = estado.cuadra &&
                CalculoFinancieroFactura.sonMontosEquivalentes(
                    estado.sumaPorciones,
                    estado.montoMaximoActual
                )
            NotaEnLineaApple(
                icono = when {
                    estaExcedido -> Icons.Default.WarningAmber
                    estaCompleto -> Icons.Default.Check
                    else -> Icons.Default.Info
                },
                texto = estado.estadoVerificacion,
                color = when {
                    estaExcedido -> EstiloApple.rojo
                    estaCompleto -> EstiloApple.verde
                    else -> FDColors.TextTertiary
                }
            )
        }

        // Aire final para que la última cápsula no quede pegada al borde.
        Spacer(Modifier.size(1.dp))
    }
}
