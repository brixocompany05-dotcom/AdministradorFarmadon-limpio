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
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Selector Apple para la condición comercial de un medicamento (Comercial vs Genérico).
 *
 * Muestra el estado actual y despliega un menú con las opciones "COMERCIAL" y "GENERICO".
 * Inicia en "Selecciona" si aún no se ha elegido para evitar pre-selecciones falsas (R18/R22).
 *
 * @param condicionComercial Valor seleccionado.
 * @param error Mensaje de error si aplica.
 * @param onSeleccionar Callback al elegir una opción.
 * @param modifier Modificador visual.
 * @param mostrarDescripcion true para vista expandida con texto explicativo; false para vista compacta.
 * @param abiertoExterno Estado de apertura gobernado por la pantalla Padre (SSOT - R25).
 * @param onAbrirChange Callback al cambiar o solicitar apertura/cierre.
 */
@Composable
fun SelectorCondicionComercialApple(
    condicionComercial: String,
    error: String?,
    onSeleccionar: (String) -> Unit,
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

    val seleccionActual = CatalogoFarmaceutico.normalizarCondicionComercial(condicionComercial)

    if (!mostrarDescripcion) {
        Box(modifier = modifier.fillMaxWidth()) {
            Surface(
                onClick = { cambiarAbierto(!abierto) },
                shape = RoundedCornerShape(10.dp),
                color = EstiloApple.fondoPista,
                border = BorderStroke(
                    width = 0.5.dp,
                    color = if (error != null) FDColors.Error else FDColors.Border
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
                        text = when (seleccionActual) {
                            "COMERCIAL" -> "Producto de Marca (Comercial)"
                            "GENERICO" -> "Genérico (Denominación Común DCI)"
                            else -> "Seleccionar régimen comercial..."
                        },
                        style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = if (seleccionActual.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (seleccionActual.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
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
                    .width(300.dp)
                    .border(0.5.dp, FDColors.Border, RoundedCornerShape(14.dp))
            ) {
                listOf(
                    "COMERCIAL" to ("Comercial" to "Producto de marca o laboratorio propietario"),
                    "GENERICO" to ("Genérico" to "Denominación Común Internacional (DCI)")
                ).forEach { (clave, info) ->
                    val (etiqueta, desc) = info
                    val seleccionada = clave == seleccionActual
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = etiqueta,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (seleccionada) EstiloApple.acento else FDColors.TextPrimary
                                )
                                Text(
                                    text = desc,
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
                            onSeleccionar(clave)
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
                text = "Condición comercial",
                style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            Text(
                text = when (seleccionActual) {
                    "COMERCIAL" -> "Producto de marca registrada o laboratorio propietario."
                    "GENERICO" -> "Producto por denominación común internacional (DCI)."
                    else -> "Elige si es de marca (Comercial) o Denominación Común (Genérico)."
                },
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
                color = EstiloApple.fondoPista,
                border = BorderStroke(
                    width = 0.5.dp,
                    color = if (error != null) FDColors.Error else FDColors.Border
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when (seleccionActual) {
                            "COMERCIAL" -> "Comercial"
                            "GENERICO" -> "Genérico"
                            else -> "Selecciona"
                        },
                        style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        color = if (seleccionActual.isNotBlank()) FDColors.TextPrimary else FDColors.TextSecondary,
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
                    .width(280.dp)
                    .border(0.5.dp, FDColors.Border, RoundedCornerShape(14.dp))
            ) {
                listOf(
                    "COMERCIAL" to ("Comercial" to "Producto de marca o laboratorio propietario"),
                    "GENERICO" to ("Genérico" to "Denominación Común Internacional (DCI)")
                ).forEach { (clave, info) ->
                    val (etiqueta, desc) = info
                    val seleccionada = clave == seleccionActual
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = etiqueta,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (seleccionada) EstiloApple.acento else FDColors.TextPrimary
                                )
                                Text(
                                    text = desc,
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
                            onSeleccionar(clave)
                            cambiarAbierto(false)
                        }
                    )
                }
            }
        }
    }
}
