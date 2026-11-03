package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Campo de catálogo con el selector FUERA del valor.
 *
 * Es la pieza madre de todas las filas que tienen un catálogo detrás
 * (laboratorio, forma farmacéutica, categoría, principio activo y unidad de
 * concentración). El criterio es el de la fila de Concentración:
 *
 * - El valor se muestra a la izquierda y nunca abre una lista al tocarlo. Si
 *   la persona escribe a mano (el laboratorio), el desplegable ya no se le
 *   monta encima del formulario mientras teclea.
 * - El selector (la flecha de la derecha) es un control aparte: solo él abre
 *   el catálogo.
 *
 * @param valor Valor actual del campo.
 * @param placeholder Texto de apoyo cuando el valor está vacío.
 * @param activo true si el campo es el que está escribiendo el panel derecho.
 * @param error Mensaje de error visible; solo cambia el color del borde.
 * @param onActivarValor Qué pasa al tocar el valor. Si es null, el valor solo
 *        se puede elegir del catálogo y al tocarlo se abre la lista.
 * @param onAbrirSelector Qué pasa al tocar la flecha del selector. Si es null,
 *        el campo no lleva flecha: su catálogo vive en el panel derecho.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun CampoCatalogoApple(
    valor: String,
    placeholder: String,
    onActivarValor: (() -> Unit)?,
    onAbrirSelector: (() -> Unit)?,
    activo: Boolean = false,
    error: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (activo) EstiloApple.acento.copy(alpha = 0.06f) else EstiloApple.fondoPista,
        border = BorderStroke(
            width = 0.5.dp,
            color = if (error != null) FDColors.Error else FDColors.Border
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = valor.ifBlank { placeholder },
                style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                color = if (valor.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        if (onActivarValor != null) onActivarValor() else onAbrirSelector?.invoke()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
            if (onAbrirSelector != null) {
                IconButton(
                    onClick = onAbrirSelector,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = "Abrir la lista del catálogo",
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Menú desplegable con los valores reales del catálogo.
 *
 * El menú dice la verdad del catálogo: si la nube todavía no respondió dice
 * que está cargando, si le negaron el acceso dice la causa real y solo habla
 * de "catálogo vacío" cuando la nube confirmó que no hay nada (R28/F6).
 *
 * @param abierto true si el menú se está mostrando.
 * @param onCerrar Aviso al cerrarlo.
 * @param titulo Nombre del catálogo, para que la persona sepa qué va a elegir.
 * @param estado Estado real del catálogo.
 * @param mensajeVacio Explicación honesta cuando el catálogo está vacío de verdad.
 * @param valorSeleccionado Valor elegido hoy, para marcarlo con el visto bueno.
 * @param onSeleccionar Aviso con el valor real elegido del catálogo.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun MenuCatalogoApple(
    abierto: Boolean,
    onCerrar: () -> Unit,
    titulo: String,
    estado: EstadoCatalogo<String>,
    mensajeVacio: String,
    valorSeleccionado: String,
    onSeleccionar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val disponibles = estado as? EstadoCatalogo.Disponible
    val sinAcceso = estado as? EstadoCatalogo.SinAcceso

    DropdownMenu(
        expanded = abierto,
        onDismissRequest = onCerrar,
        shape = RoundedCornerShape(14.dp),
        containerColor = EstiloApple.fondoTarjeta,
        tonalElevation = 0.dp,
        shadowElevation = 10.dp,
        modifier = modifier
            .width(280.dp)
            .heightIn(max = 320.dp)
            .border(0.5.dp, FDColors.Border, RoundedCornerShape(14.dp))
    ) {
        when {
            sinAcceso != null -> TextoAvisoCatalogoApple(texto = sinAcceso.mensaje)

            estado.muestraEsqueleto() -> TextoAvisoCatalogoApple(texto = "Cargando el catálogo…")

            disponibles?.items.isNullOrEmpty() -> TextoAvisoCatalogoApple(texto = mensajeVacio)

            else -> {
                Text(
                    text = titulo,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
                disponibles.items.forEach { opcion ->
                    val seleccionada = opcion.equals(valorSeleccionado.trim(), ignoreCase = true)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = opcion,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = if (seleccionada) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (seleccionada) EstiloApple.acento else FDColors.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                        onClick = { onSeleccionar(opcion) }
                    )
                }
            }
        }
    }
}

/**
 * Aviso corto dentro del menú del catálogo (carga, sin acceso o vacío real).
 *
 * @param texto Mensaje en palabras simples.
 */
@Composable
private fun TextoAvisoCatalogoApple(texto: String) {
    Text(
        text = texto,
        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
    )
}

/**
 * Selector de catálogo completo: valor a la izquierda y lista desplegable a la
 * derecha, con el estado del catálogo y su mensaje honesto.
 *
 * Es la pieza que usan el laboratorio, la forma farmacéutica y la unidad de
 * concentración: el mismo control, con el catálogo que le corresponde.
 *
 * @param valor Valor actual del campo.
 * @param placeholder Texto de apoyo cuando el valor está vacío.
 * @param titulo Nombre del catálogo que se abre.
 * @param estado Estado real del catálogo.
 * @param mensajeVacio Explicación honesta cuando el catálogo está vacío de verdad.
 * @param onActivarValor Qué pasa al tocar el valor. Si es null, el valor solo
 *        se elige del catálogo.
 * @param onSeleccionar Aviso con el valor real elegido del catálogo.
 * @param activo true si el campo es el que está escribiendo el panel derecho.
 * @param error Mensaje de error visible.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SelectorCatalogoDesplegableApple(
    valor: String,
    placeholder: String,
    titulo: String,
    estado: EstadoCatalogo<String>,
    mensajeVacio: String,
    onSeleccionar: (String) -> Unit,
    onActivarValor: (() -> Unit)? = null,
    activo: Boolean = false,
    error: String? = null,
    modifier: Modifier = Modifier
) {
    var abierto by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        CampoCatalogoApple(
            valor = valor,
            placeholder = placeholder,
            activo = activo,
            error = error,
            onActivarValor = onActivarValor,
            onAbrirSelector = { abierto = true },
            modifier = Modifier.fillMaxWidth()
        )
        MenuCatalogoApple(
            abierto = abierto,
            onCerrar = { abierto = false },
            titulo = titulo,
            estado = estado,
            mensajeVacio = mensajeVacio,
            valorSeleccionado = valor,
            onSeleccionar = { elegido ->
                onSeleccionar(elegido)
                abierto = false
            }
        )
    }
}
