package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CondicionVenta

/**
 * Fila Apple para elegir la condición de venta de un medicamento.
 *
 * Es la única entrada visual de [CondicionVenta]: muestra la condición actual
 * con su consecuencia en palabras simples y abre una lista cerrada con el
 * vocabulario canónico. No preselecciona nada: si la persona todavía no
 * eligió, dice "Selecciona" para que la decisión sea consciente.
 *
 * @param condicion Condición actual, o null si falta elegirla.
 * @param error Causa visible si el alta intentó guardar sin condición.
 * @param resaltadoIa true si la ayuda rellenó el campo (brillo suave).
 * @param onSeleccionar Aviso con la condición elegida por la persona.
 * @param modifier Modificador de la fila.
 */
@Composable
fun SelectorCondicionVentaApple(
    condicion: CondicionVenta?,
    error: String?,
    resaltadoIa: Boolean,
    onSeleccionar: (CondicionVenta) -> Unit,
    modifier: Modifier = Modifier,
    mostrarDescripcion: Boolean = true,
    abiertoExterno: Boolean? = null,
    onAbrirChange: ((Boolean) -> Unit)? = null
) {
    var abiertoLocal by remember { mutableStateOf(false) }
    val abierto = abiertoExterno ?: abiertoLocal
    fun cambiarAbierto(nuevo: Boolean) {
        if (onAbrirChange != null) onAbrirChange(nuevo)
        else abiertoLocal = nuevo
    }

    if (!mostrarDescripcion) {
        Box(modifier = modifier.fillMaxWidth()) {
            Surface(
                onClick = { cambiarAbierto(!abierto) },
                shape = RoundedCornerShape(10.dp),
                color = if (resaltadoIa) {
                    EstiloApple.acento.copy(alpha = 0.08f)
                } else {
                    EstiloApple.fondoPista
                },
                border = BorderStroke(
                    width = 0.5.dp,
                    color = when {
                        error != null -> FDColors.Error
                        resaltadoIa -> EstiloApple.acento.copy(alpha = 0.35f)
                        else -> FDColors.Border
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = condicion?.etiqueta ?: "Seleccionar condición...",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = if (condicion != null) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (condicion != null) FDColors.TextPrimary else FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = abierto,
                onDismissRequest = { cambiarAbierto(false) },
                properties = PopupProperties(focusable = false, dismissOnClickOutside = false),
                shape = RoundedCornerShape(14.dp),
                containerColor = EstiloApple.fondoTarjeta,
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .width(320.dp)
                    .border(0.5.dp, FDColors.Border, RoundedCornerShape(14.dp))
            ) {
                CondicionVenta.entries.forEach { opcion ->
                    val seleccionada = opcion == condicion
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = opcion.etiqueta,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (seleccionada) EstiloApple.acento else FDColors.TextPrimary
                                )
                                Text(
                                    text = opcion.descripcion,
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                                )
                            }
                        },
                        trailingIcon = {
                            if (seleccionada) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        onClick = {
                            onSeleccionar(opcion)
                            cambiarAbierto(false)
                        }
                    )
                }
            }
        }
        return
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Condición de venta",
                style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            Text(
                text = condicion?.descripcion ?: "Elige cómo se vende este medicamento.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
            )
            if (error != null) {
                Text(
                    text = error,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp, color = FDColors.Error),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        Box {
            Surface(
                onClick = { cambiarAbierto(!abierto) },
                shape = RoundedCornerShape(10.dp),
                color = if (resaltadoIa) {
                    EstiloApple.acento.copy(alpha = 0.08f)
                } else {
                    EstiloApple.fondoPista
                },
                border = BorderStroke(
                    width = 0.5.dp,
                    color = when {
                        error != null -> FDColors.Error
                        resaltadoIa -> EstiloApple.acento.copy(alpha = 0.35f)
                        else -> FDColors.Border
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = condicion?.etiqueta ?: "Selecciona",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        color = if (condicion != null) FDColors.TextPrimary else FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = abierto,
                onDismissRequest = { cambiarAbierto(false) },
                properties = PopupProperties(focusable = false, dismissOnClickOutside = false),
                shape = RoundedCornerShape(14.dp),
                containerColor = EstiloApple.fondoTarjeta,
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .width(300.dp)
                    .border(0.5.dp, FDColors.Border, RoundedCornerShape(14.dp))
            ) {
                CondicionVenta.entries.forEach { opcion ->
                    val seleccionada = opcion == condicion
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = opcion.etiqueta,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (seleccionada) EstiloApple.acento else FDColors.TextPrimary
                                )
                                Text(
                                    text = opcion.descripcion,
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                                )
                            }
                        },
                        trailingIcon = {
                            if (seleccionada) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        onClick = {
                            onSeleccionar(opcion)
                            cambiarAbierto(false)
                        }
                    )
                }
            }
        }
    }
}
