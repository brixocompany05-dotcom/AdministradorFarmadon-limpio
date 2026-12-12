package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FilaCapturaPresentacion
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado

/**
 * Título de sección del panel, con el mismo peso y tamaño en todas las tareas.
 *
 * @param texto Texto de la sección.
 */
@Composable
internal fun EtiquetaSeccionPanel(texto: String) {
    Text(
        text = texto,
        style = EstiloApple.auxiliar.copy(
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = FDColors.TextSecondary
    )
}

/**
 * Fila de captura de una presentación real del producto, dentro de un grupo.
 *
 * La etiqueta dice qué se cuenta ("Caja", "Blíster", "Tableta", "Botella") y
 * su aclaración cuánto trae. El stepper es compacto y tiene ancho propio: la
 * etiqueta nunca desaparece ni se estira de lado a lado.
 *
 * @param fila Presentación y cantidad actual.
 * @param valorTexto Texto del campo numérico.
 * @param habilitado Permite editar.
 * @param onValor Escribe una cantidad nueva.
 * @param onMenos Resta una unidad.
 * @param onMas Suma una unidad.
 */
@Composable
internal fun FilaCantidadCompacta(
    fila: FilaCapturaPresentacion,
    valorTexto: String,
    habilitado: Boolean,
    onValor: (Double) -> Unit,
    onMenos: () -> Unit,
    onMas: () -> Unit,
    permiteEscritura: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = (fila.nivel * 12).dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = fila.etiqueta,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val detalleCompleto = buildList {
                fila.detalle?.let { add(it) }
                if (fila.esSoloConteo) add("No se vende suelta")
                fila.ubicacion?.let { add(it) }
            }.joinToString(" · ")
            if (detalleCompleto.isNotBlank()) {
                Text(
                    text = detalleCompleto,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        StepperCantidadCompacto(
            valorTexto = valorTexto,
            permiteDecimales = fila.permiteDecimales,
            permiteEscritura = permiteEscritura,
            habilitado = habilitado,
            onValor = onValor,
            onMenos = onMenos,
            onMas = onMas
        )
    }
}

/**
 * Stepper compacto de iPadOS: [ − | valor | + ].
 *
 * Tiene ancho fijo (150dp) para no comerse la etiqueta de la presentación.
 */
@Composable
private fun StepperCantidadCompacto(
    valorTexto: String,
    permiteDecimales: Boolean,
    permiteEscritura: Boolean = true,
    habilitado: Boolean,
    onValor: (Double) -> Unit,
    onMenos: () -> Unit,
    onMas: () -> Unit
) {
    // El texto visible conserva pasos intermedios ("2.") mientras la persona
    // escribe; el modelo recibe cantidades completas y, si recorta por el tope
    // del lote, el campo se sincroniza con el valor real.
    var textoLocal by remember { mutableStateOf(valorTexto) }
    LaunchedEffect(valorTexto) { textoLocal = valorTexto }

    Row(
        modifier = Modifier
            .height(44.dp)
            .width(158.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(EstiloApple.fondoPista),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .toqueApple(enabled = habilitado) { onMenos() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "−",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (habilitado) EstiloApple.acento else FDColors.TextTertiary
            )
        }

        Box(
            modifier = Modifier
                .width(0.5.dp)
                .height(20.dp)
                .background(EstiloApple.separador)
        )

        if (permiteEscritura) {
            BasicTextFieldAutoAjustable(
                value = textoLocal,
                onValueChange = { texto ->
                    if (permiteDecimales) {
                        val limpio = texto
                            .filter { it.isDigit() || it == '.' || it == ',' }
                            .replace(',', '.')
                        if (limpio.count { it == '.' } <= 1) {
                            textoLocal = limpio
                            if (limpio.isNotEmpty() && limpio != "." && !limpio.endsWith(".")) {
                                onValor(limpio.toDoubleOrNull() ?: 0.0)
                            }
                        }
                    } else {
                        val digitos = texto.filter { it.isDigit() }.take(6)
                        textoLocal = digitos
                        onValor((digitos.toIntOrNull() ?: 0).toDouble())
                    }
                },
                enabled = habilitado,
                singleLine = true,
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (permiteDecimales) KeyboardType.Decimal else KeyboardType.Number
                ),
                cursorBrush = SolidColor(EstiloApple.acento),
                modifier = Modifier
                    .widthIn(min = 54.dp)
                    .weight(1f)
                    .visibleSobreTeclado(54.dp)
                    .vioraKeyboard(
                        idCampo = remember { "captura_pres_cant_${java.util.UUID.randomUUID()}" },
                        etiqueta = "Cantidad",
                        valorActual = textoLocal,
                        modo = if (permiteDecimales) ModoTecladoViora.NUMERICO_DECIMAL else ModoTecladoViora.NUMERICO_ENTERO,
                        habilitado = habilitado,
                        longitudMaxima = if (permiteDecimales) 9 else 6,
                        alCambiarValor = { texto ->
                            if (permiteDecimales) {
                                val limpio = texto
                                    .filter { it.isDigit() || it == '.' || it == ',' }
                                    .replace(',', '.')
                                if (limpio.count { it == '.' } <= 1) {
                                    textoLocal = limpio
                                    if (limpio.isNotEmpty() && limpio != "." && !limpio.endsWith(".")) {
                                        onValor(limpio.toDoubleOrNull() ?: 0.0)
                                    }
                                }
                            } else {
                                val digitos = texto.filter { it.isDigit() }.take(6)
                                textoLocal = digitos
                                onValor((digitos.toIntOrNull() ?: 0).toDouble())
                            }
                        }
                    ),
                decorationBox = { campo ->
                    Box(contentAlignment = Alignment.Center) {
                        campo()
                    }
                }
            )
        } else {
            Text(
                text = valorTexto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(min = 54.dp)
                    .weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .width(0.5.dp)
                .height(20.dp)
                .background(EstiloApple.separador)
        )

        Box(
            modifier = Modifier
                .size(44.dp)
                .toqueApple(enabled = habilitado) { onMas() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (habilitado) EstiloApple.acento else FDColors.TextTertiary
            )
        }
    }
}

/**
 * Fila de nota visible dentro de un grupo: una línea limpia, sin abrir nada.
 *
 * @param nota Texto actual.
 * @param habilitado Permite escribir.
 * @param placeholder Texto de ayuda cuando está vacío.
 * @param onNotaChange Aviso con el texto nuevo.
 */
@Composable
internal fun FilaNotaStock(
    nota: String,
    habilitado: Boolean,
    placeholder: String,
    onNotaChange: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Nota",
            style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
            color = FDColors.TextPrimary,
            modifier = Modifier.width(64.dp)
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (nota.isBlank()) {
                Text(
                    text = placeholder,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        color = FDColors.TextTertiary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextFieldAutoAjustable(
                value = nota,
                onValueChange = onNotaChange,
                enabled = habilitado,
                singleLine = true,
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    color = FDColors.TextPrimary
                ),
                cursorBrush = SolidColor(EstiloApple.acento),
                modifier = Modifier
                    .fillMaxWidth()
                    .visibleSobreTeclado(48.dp)
                    .vioraKeyboard(
                        idCampo = "captura_nota_${placeholder.hashCode()}",
                        etiqueta = "Nota",
                        valorActual = nota,
                        modo = ModoTecladoViora.ALFANUMERICO,
                        habilitado = habilitado,
                        placeholder = placeholder,
                        alCambiarValor = onNotaChange
                    )
            )
        }
        Icon(
            imageVector = Icons.Outlined.EditNote,
            contentDescription = null,
            tint = FDColors.TextTertiary,
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * Nota breve con icono de color y texto neutro, compartida por las tareas de stock.
 *
 * @param texto Explicación en palabras simples.
 * @param icono Icono del aviso.
 * @param colorIcono Color del icono (el texto se mantiene neutro).
 */
@Composable
internal fun AvisoNotaStock(
    texto: String,
    icono: ImageVector,
    colorIcono: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = colorIcono,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(16.dp)
        )
        Text(
            text = texto,
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}
