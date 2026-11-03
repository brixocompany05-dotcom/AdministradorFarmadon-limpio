package com.app.administradorfarmadon.inventario.compartido.ui.formulario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaPopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorPopoverApple

/**
 * Selector desplegable "inset" de iOS, compartido por Crear y Editar Producto.
 *
 * Solo dibuja el control: la etiqueta vive en la fila que lo envuelve. Al
 * tocarlo se abre un menú flotante con las opciones (como en iPadOS), no un
 * menú cuadrado de Android. El valor elegido se marca con un visto bueno azul.
 *
 * @param value Valor elegido.
 * @param onValueChange Aviso con la opción elegida.
 * @param options Opciones disponibles.
 * @param placeholder Texto de ayuda cuando no hay valor.
 * @param modifier Modificador del contenedor.
 * @param leadingIcon Icono a la izquierda (opcional).
 * @param enabled false si el campo es de solo lectura.
 * @param isError true si el campo está en error.
 * @param errorMessage Explicación del error.
 * @param resaltadoIa true si el campo lo rellenó la ayuda (se marca en morado).
 * @param onAddNewOption Aviso para crear una opción nueva (opcional).
 * @param addNewOptionText Texto de la acción para crear una opción nueva.
 */
@Composable
fun CampoSelectorSimetrico(
    value: String,
    onValueChange: (String) -> Unit,
    options: List<String>,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    isError: Boolean = false,
    errorMessage: String = "",
    resaltadoIa: Boolean = false,
    onAddNewOption: (() -> Unit)? = null,
    addNewOptionText: String = ""
) {
    var abierto by remember { mutableStateOf(false) }
    val glowIa = resaltadoIa && !isError && enabled

    val dropdownFontSize = when {
        value.length > 25 -> 11.5.sp
        value.length > 18 -> 12.5.sp
        else -> 13.5.sp
    }

    Column(modifier = modifier) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(EstiloApple.radioCampo))
                    .background(
                        when {
                            !enabled -> FDColors.InputBackground.copy(alpha = 0.6f)
                            glowIa -> FDColors.IaDesde.copy(alpha = 0.08f)
                            isError -> FDColors.Error.copy(alpha = 0.06f)
                            else -> EstiloApple.fondoCampo
                        }
                    )
                    .then(
                        // Campo "inset" de iOS: sin contorno en reposo; el foco y
                        // el error sí se marcan con un anillo de color.
                        if (glowIa) Modifier.border(
                            width = 2.dp,
                            brush = pincelResaltadoIaShared(),
                            shape = RoundedCornerShape(EstiloApple.radioCampo)
                        ) else if (abierto || isError) Modifier.border(
                            width = 1.5.dp,
                            color = if (isError) FDColors.Error else EstiloApple.acento,
                            shape = RoundedCornerShape(EstiloApple.radioCampo)
                        ) else Modifier
                    )
                    .then(if (enabled) Modifier.clickable { abierto = !abierto } else Modifier)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = when {
                            !enabled -> FDColors.TextDisabled
                            glowIa -> FDColors.IaDesde
                            abierto || value.isNotBlank() -> EstiloApple.acento
                            else -> FDColors.TextTertiary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = value.ifBlank { placeholder },
                    style = FDType.Body.copy(
                        color = if (!enabled) FDColors.TextDisabled else if (value.isBlank()) FDColors.TextTertiary else FDColors.TextPrimary,
                        fontSize = dropdownFontSize,
                        fontWeight = FontWeight.Normal
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    imageVector = when {
                        !enabled -> Icons.Default.Lock
                        abierto -> Icons.Filled.ArrowDropUp
                        else -> Icons.Filled.ArrowDropDown
                    },
                    contentDescription = null,
                    tint = if (!enabled) FDColors.TextDisabled else if (abierto) EstiloApple.acento else FDColors.TextSecondary,
                    modifier = Modifier.size(if (!enabled) 16.dp else 20.dp)
                )
            }

            PopoverApple(
                abierto = abierto,
                onCerrar = { abierto = false },
                ancho = 300.dp,
                desplazamientoY = 48.dp
            ) {
                if (onAddNewOption != null && addNewOptionText.isNotBlank()) {
                    FilaPopoverApple(
                        texto = addNewOptionText,
                        seleccionado = false,
                        onClick = {
                            abierto = false
                            onAddNewOption()
                        },
                        icono = Icons.Default.Add
                    )
                    SeparadorPopoverApple()
                }

                options.forEach { opcion ->
                    FilaPopoverApple(
                        texto = opcion,
                        seleccionado = opcion.equals(value, ignoreCase = true),
                        onClick = {
                            onValueChange(opcion)
                            abierto = false
                        }
                    )
                }
            }
        }

        if (isError && errorMessage.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorMessage,
                style = FDType.Caption.copy(color = FDColors.Error, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            )
        }
    }
}
