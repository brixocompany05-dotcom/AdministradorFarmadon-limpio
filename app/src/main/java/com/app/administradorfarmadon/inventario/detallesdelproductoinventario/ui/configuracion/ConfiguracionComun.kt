package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Campo de texto de Configuración con el "inset" de iOS.
 *
 * Mismo aspecto que el resto del inventario: fondo gris, sin contorno, anillo
 * azul al enfocarse y el campo siempre por encima del teclado.
 *
 * @param label Nombre del campo.
 * @param value Texto actual.
 * @param onValueChange Aviso con el texto nuevo.
 * @param placeholder Texto de ayuda cuando está vacío.
 * @param modifier Modificador del contenedor.
 * @param leadingIcon Icono a la izquierda (opcional).
 * @param keyboardType Tipo de teclado.
 */
@Composable
fun ConfiguracionTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    focusRequester: FocusRequester = remember { FocusRequester() },
    accionTeclado: ImeAction = ImeAction.Next,
    alSiguiente: (() -> Unit)? = null,
    alListo: (() -> Unit)? = null,
    mostrarLimpiar: Boolean = false
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = EstiloApple.auxiliar.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            ),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        CampoInsetApple(
            valor = value,
            onValorChange = onValueChange,
            placeholder = placeholder,
            icono = leadingIcon,
            teclado = keyboardType,
            focusRequester = focusRequester,
            accionTeclado = accionTeclado,
            alSiguiente = alSiguiente,
            alListo = alListo,
            mostrarLimpiar = mostrarLimpiar
        )
    }
}

/**
 * Estado del auto-guardado en tiempo real.
 */
enum class EstadoAutoGuardado {
    REPOSO,
    GUARDANDO,
    GUARDADO,
    ERROR
}

/**
 * Aviso de autoguardado con el aspecto de iOS: una cápsula discreta que
 * aparece solo cuando hay algo que contar (guardando, guardado o error).
 *
 * @param estado Estado actual del autoguardado.
 * @param mensajeError Causa real del fallo, en palabras simples.
 * @param onReintentar Acción para reintentar cuando hubo un error.
 */
@Composable
fun AutoSaveBadge(
    estado: EstadoAutoGuardado,
    mensajeError: String? = null,
    onReintentar: (() -> Unit)? = null
) {
    AnimatedVisibility(
        visible = estado != EstadoAutoGuardado.REPOSO,
        enter = fadeIn() + expandHorizontally(),
        exit = fadeOut() + shrinkHorizontally()
    ) {
        val color = when (estado) {
            EstadoAutoGuardado.GUARDANDO -> FDColors.TextSecondary
            EstadoAutoGuardado.GUARDADO -> EstiloApple.verde
            EstadoAutoGuardado.ERROR -> EstiloApple.rojo
            EstadoAutoGuardado.REPOSO -> FDColors.TextSecondary
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(color.copy(alpha = 0.12f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (estado) {
                EstadoAutoGuardado.GUARDANDO -> {
                    CargaApple(
                        size = 12.dp,
                        strokeWidth = 1.5.dp,
                        color = color
                    )
                    Text(
                        text = "Guardando",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = color
                    )
                }

                EstadoAutoGuardado.GUARDADO -> {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Guardado",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = color
                    )
                }

                EstadoAutoGuardado.ERROR -> {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = mensajeError ?: "No se pudo guardar",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (onReintentar != null) {
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "Reintentar",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.acento,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onReintentar() }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }

                EstadoAutoGuardado.REPOSO -> Unit
            }
        }
    }
}
