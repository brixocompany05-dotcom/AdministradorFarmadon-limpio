// Modificación de Fecha de Vencimiento Física de Lote (Estilo Apple Inset Grouped)
package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.ui.SelectorVencimientoPadre
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Modificación de Fecha de Vencimiento Física de Lote (Estilo Apple Inset Grouped).
 *
 * Flujo unificado y directo en una sola tarjeta:
 * - Cabecera con título ("Modificar Vencimiento") y número de lote.
 * - Fila 1: Fecha actualmente registrada con indicador relativo de vencimiento.
 * - Fila 2: Nueva fecha física seleccionable con popover nativo Apple.
 * - Fila 3: Motivo de auditoría obligatorio seleccionado mediante pastillas táctiles [ Verificación en empaque | Error digitación | Rectificación prov. ].
 * - Acciones: Botón Cancelar y Botón primario Apple "Guardar Vencimiento" (habilitado solo cuando la fecha cambia y es válida).
 *
 * @param vencimientoActual Fecha original guardada en el lote.
 * @param editando Indicador de edición activa.
 * @param procesando Indicador de guardado en servidor.
 * @param error Mensaje de error devuelto por la operación si fallase.
 * @param onIniciarEdicion Callback para abrir modo edición.
 * @param onCancelar Callback para cerrar modo edición.
 * @param onConfirmar Callback de guardado atómico con nueva fecha y motivo.
 * @param numeroLote Identificador del lote para contexto visual.
 * @param modifier Modificador opcional.
 */
@Composable
internal fun TarjetaGestionVencimiento(
    vencimientoActual: String,
    editando: Boolean,
    procesando: Boolean,
    error: String?,
    onIniciarEdicion: () -> Unit,
    onCancelar: () -> Unit,
    onConfirmar: (nuevaFecha: String, motivo: String) -> Unit,
    numeroLote: String = "",
    modifier: Modifier = Modifier
) {
    var fechaArmada by remember(vencimientoActual) {
        mutableStateOf(FechaVencimientoHelper.normalizar(vencimientoActual) ?: vencimientoActual)
    }

    val esMismaFecha = remember(fechaArmada, vencimientoActual) {
        fechaArmada.equals(
            FechaVencimientoHelper.normalizar(vencimientoActual) ?: vencimientoActual,
            ignoreCase = true
        )
    }

    val validacionFecha = remember(fechaArmada, vencimientoActual) {
        FechaVencimientoHelper.validarFechaVencimientoCorreccion(
            fechaNuevaRaw = fechaArmada,
            fechaActualRaw = vencimientoActual,
            ahoraMs = HoraServidor.ahoraMs()
        )
    }

    val diasRestantes = remember(fechaArmada) {
        if (fechaArmada.isNotBlank()) FechaVencimientoHelper.diasHastaVencer(fechaArmada) else null
    }

    val motivosRapidos = remember {
        listOf(
            "Verificación en empaque",
            "Error de digitación",
            "Rectificación prov.",
            "Otro motivo"
        )
    }
    var motivoSeleccionado by remember { mutableStateOf("Verificación en empaque") }
    var motivoOtroTexto by remember { mutableStateOf("") }

    val motivoFinal = if (motivoSeleccionado == "Otro motivo") motivoOtroTexto.trim() else motivoSeleccionado
    val puedeConfirmar = !esMismaFecha && validacionFecha.isSuccess && motivoFinal.length >= 3 && !procesando

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, EstiloApple.separador),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Cabecera Ejecutiva Apple ──
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Modificar Vencimiento",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                if (numeroLote.isNotBlank()) {
                    Text(
                        text = "Lote $numeroLote",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                    )
                }
            }

            // ── Grupo Inset Apple con Datos Unificados ──
            Surface(
                color = EstiloApple.fondoCampo,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.5.dp, EstiloApple.separador),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    // Fila 1: Fecha registrada actual
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Fecha registrada",
                            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                            color = FDColors.TextSecondary
                        )
                        val diasVtoActual = FechaVencimientoHelper.diasHastaVencer(vencimientoActual)
                        val hintVto = when {
                            diasVtoActual == null -> "Sin fecha"
                            diasVtoActual < 0 -> "$vencimientoActual (Vencido)"
                            diasVtoActual <= 30 -> "$vencimientoActual (En $diasVtoActual d)"
                            else -> "$vencimientoActual (En ${diasVtoActual / 30} m)"
                        }
                        Text(
                            text = hintVto,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = FDColors.TextPrimary
                            )
                        )
                    }

                    HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)

                    // Fila 2: Nueva fecha física
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Nueva fecha real",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary
                        )

                        SelectorVencimientoPadre(
                            vencimiento = fechaArmada,
                            onVencimientoChange = { fechaArmada = it },
                            modifier = Modifier.widthIn(max = 160.dp)
                        )
                    }

                    HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)

                    // Fila 3: Motivo de auditoría (Pastillas táctiles)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "MOTIVO DE CORRECCIÓN",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FDColors.TextSecondary
                            )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            motivosRapidos.forEach { motivo ->
                                val activo = motivo == motivoSeleccionado
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (activo) EstiloApple.acento.copy(alpha = 0.12f) else EstiloApple.fondoTarjeta,
                                    border = BorderStroke(
                                        0.5.dp,
                                        if (activo) EstiloApple.acento.copy(alpha = 0.4f) else EstiloApple.separador
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { motivoSeleccionado = motivo }
                                ) {
                                    Text(
                                        text = motivo,
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 12.sp,
                                            fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (activo) EstiloApple.acento else FDColors.TextPrimary
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Si elige "Otro motivo" o detalle libre
                        if (motivoSeleccionado == "Otro motivo") {
                            CampoInsetApple(
                                valor = motivoOtroTexto,
                                onValorChange = { motivoOtroTexto = it },
                                placeholder = "Escribe la justificación obligatoria…",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Error o validación sutil
            if (error != null) {
                Text(
                    text = error,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.Error),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            } else if (!esMismaFecha && !validacionFecha.isSuccess) {
                Text(
                    text = validacionFecha.exceptionOrNull()?.message ?: "Fecha no válida",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.Error),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            } else if (!esMismaFecha && validacionFecha.isSuccess && diasRestantes != null) {
                Text(
                    text = "Vigente · Vence en aprox. ${diasRestantes / 30} meses",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.Success),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // ── Acciones de Cierre Apple ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onCancelar,
                    enabled = !procesando
                ) {
                    Text(
                        text = "Cancelar",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            color = FDColors.TextSecondary
                        )
                    )
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (puedeConfirmar) EstiloApple.acento else EstiloApple.fondoPista,
                    shadowElevation = if (puedeConfirmar) 2.dp else 0.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = puedeConfirmar) {
                            onConfirmar(fechaArmada, motivoFinal)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (procesando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        }
                        Text(
                            text = if (procesando) "Guardando…" else "Guardar Vencimiento",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (puedeConfirmar) Color.White else FDColors.TextTertiary
                            )
                        )
                    }
                }
            }

            Text(
                text = "Se registrará en el kardex de auditoría del lote.",
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp, color = EstiloApple.textoMuted),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
