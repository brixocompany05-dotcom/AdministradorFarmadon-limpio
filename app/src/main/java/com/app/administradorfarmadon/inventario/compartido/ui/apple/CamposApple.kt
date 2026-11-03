package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Campo de texto con el aspecto de iOS: etiqueta arriba, caja gris "inset"
 * sin borde y texto de ayuda debajo.
 *
 * En iOS los campos no se dibujan con un contorno: se reconocen por su fondo
 * gris dentro de la tarjeta. El error se dice en rojo debajo, nunca encerrando
 * el campo.
 *
 * @param valor Texto que la persona escribió.
 * @param onValorCambio Aviso con el texto nuevo.
 * @param etiqueta Nombre del campo.
 * @param modifier Modificador del contenedor.
 * @param placeholder Texto de ayuda cuando el campo está vacío.
 * @param teclado Tipo de teclado.
 * @param textoAyuda Explicación corta bajo el campo.
 * @param textoError Error real; cuando existe, sustituye a la ayuda.
 * @param iconoInicio Glifo opcional a la izquierda.
 * @param habilitado false si el campo está bloqueado mientras hay una operación en curso.
 */
@Composable
fun CampoEtiquetaApple(
    valor: String,
    onValorCambio: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    teclado: KeyboardType = KeyboardType.Text,
    textoAyuda: String? = null,
    textoError: String? = null,
    iconoInicio: androidx.compose.ui.graphics.vector.ImageVector? = null,
    habilitado: Boolean = true
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary
        )

        BasicTextField(
            value = valor,
            onValueChange = onValorCambio,
            enabled = habilitado,
            singleLine = true,
            textStyle = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(
                keyboardType = teclado,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .visibleSobreTeclado(44.dp),
            decorationBox = { campo ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EstiloApple.fondoCampo, RoundedCornerShape(EstiloApple.radioCampo))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (iconoInicio != null) {
                        Icon(
                            imageVector = iconoInicio,
                            contentDescription = null,
                            tint = EstiloApple.grisIcono,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (valor.isEmpty() && placeholder.isNotBlank()) {
                            Text(
                                text = placeholder,
                                style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
                                color = FDColors.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        campo()
                    }
                }
            }
        )

        if (textoError != null) {
            Text(
                text = textoError,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = EstiloApple.rojo
            )
        } else if (textoAyuda != null) {
            Text(
                text = textoAyuda,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextTertiary
            )
        }
    }
}

/**
 * Campo compacto de una lista de iOS: la etiqueta a la izquierda y el valor a la
 * derecha dentro de una cápsula gris suave.
 *
 * Es el formato que usa iOS en las listas de ajustes y en los formularios
 * densos: no dibuja un contorno, se reconoce por el fondo gris y deja leer
 * varias filas seguidas sin que la pantalla parezca una hoja de cálculo. Se usa
 * en la recepción de mercadería para cantidad, lote, costo y bonificación.
 *
 * @param valor Texto escrito.
 * @param onValorCambio Aviso con el texto nuevo.
 * @param etiqueta Nombre corto del dato.
 * @param modifier Modificador del contenedor.
 * @param placeholder Texto de ayuda cuando está vacío.
 * @param teclado Tipo de teclado.
 * @param alineacion Alineación del valor (fin para montos y cantidades).
 * @param habilitado false mientras hay una operación en curso.
 * @param alerta Tiñe la cápsula de rojo suave cuando el dato falta o no cuadra.
 */
@Composable
fun CampoCompactoApple(
    valor: String,
    onValorCambio: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    teclado: KeyboardType = KeyboardType.Text,
    alineacion: TextAlign = TextAlign.Start,
    habilitado: Boolean = true,
    alerta: Boolean = false
) {
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(EstiloApple.radioCampo))
            .background(
                if (alerta) EstiloApple.rojo.copy(alpha = 0.10f) else EstiloApple.fondoCampo
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = if (alerta) EstiloApple.rojo else FDColors.TextSecondary,
            maxLines = 1
        )
        BasicTextField(
            value = valor,
            onValueChange = onValorCambio,
            enabled = habilitado,
            singleLine = true,
            textStyle = EstiloApple.cuerpo.copy(
                fontSize = 14.5.sp,
                color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary,
                textAlign = alineacion
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(
                keyboardType = teclado,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .weight(1f)
                .visibleSobreTeclado(42.dp),
            decorationBox = { campo ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (alineacion == TextAlign.End) {
                        Alignment.CenterEnd
                    } else {
                        Alignment.CenterStart
                    }
                ) {
                    if (valor.isEmpty() && placeholder.isNotBlank()) {
                        Text(
                            text = placeholder,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.5.sp,
                                textAlign = alineacion
                            ),
                            color = FDColors.TextTertiary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    campo()
                }
            }
        )
    }
}

/**
 * Selector compacto de una lista de iOS: misma cápsula que [CampoCompactoApple]
 * pero al tocarla abre un selector en vez de un teclado.
 *
 * Se usa para el vencimiento del lote: la fecha se elige en el calendario y se
 * lee aquí, sin escribir a mano ni pelear con borradores.
 *
 * @param etiqueta Nombre corto del dato.
 * @param valor Texto ya elegido.
 * @param onClick Aviso al tocar la cápsula.
 * @param modifier Modificador del contenedor.
 * @param placeholder Texto de ayuda cuando está vacío.
 * @param habilitado false si el dato ya viene fijado por el lote existente.
 * @param alerta Tiñe la cápsula de rojo suave cuando el dato falta.
 * @param icono Glifo opcional al final.
 */
@Composable
fun CampoCompactoSelectorApple(
    etiqueta: String,
    valor: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    habilitado: Boolean = true,
    alerta: Boolean = false,
    icono: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(EstiloApple.radioCampo))
            .background(
                if (alerta) EstiloApple.rojo.copy(alpha = 0.10f) else EstiloApple.fondoCampo
            )
            .toqueApple(enabled = habilitado, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = if (alerta) EstiloApple.rojo else FDColors.TextSecondary,
            maxLines = 1
        )
        Text(
            text = valor.ifBlank { placeholder },
            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp),
            color = when {
                !habilitado -> FDColors.TextTertiary
                valor.isBlank() -> FDColors.TextTertiary
                else -> FDColors.TextPrimary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (icono != null) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
