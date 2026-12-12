package com.app.administradorfarmadon.facturacion.configuracion.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Campo de entrada con estética Apple HIG: etiqueta discreta arriba y campo inset debajo.
 */
@Composable
fun FDCampoEntradaSerio(
    valor: String,
    onValorCambio: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    iconoInicio: ImageVector? = null,
    iconoFin: @Composable (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    habilitado: Boolean = true,
    esError: Boolean = false,
    textoAyuda: String? = null,
    textoError: String? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
    accionTeclado: ImeAction = keyboardOptions.imeAction,
    alSiguiente: (() -> Unit)? = null,
    alListo: (() -> Unit)? = null,
    mostrarLimpiar: Boolean = false
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (esError) FDColors.Error else FDColors.TextSecondary
            ),
            maxLines = 1
        )

        CampoInsetApple(
            valor = valor,
            onValorChange = onValorCambio,
            placeholder = placeholder,
            icono = iconoInicio,
            error = esError,
            teclado = keyboardOptions.keyboardType,
            habilitado = habilitado,
            transformacionVisual = visualTransformation,
            contenidoFinal = iconoFin,
            focusRequester = focusRequester,
            accionTeclado = accionTeclado,
            alSiguiente = alSiguiente,
            alListo = alListo,
            mostrarLimpiar = mostrarLimpiar,
            modifier = Modifier.fillMaxWidth()
        )

        val msj = textoError ?: textoAyuda
        if (!msj.isNullOrBlank()) {
            Text(
                text = msj,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                color = if (esError) FDColors.Error else FDColors.TextTertiary
            )
        }
    }
}

/**
 * Modal de bloqueo durante el guardado y verificación en vivo con APISUNAT.
 */
@Composable
fun DialogBloqueoGuardando(visible: Boolean) {
    if (!visible) return
    Dialog(
        onDismissRequest = { /* Bloqueo estricto */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 14.dp,
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CargaApple(
                    size = 38.dp,
                    strokeWidth = 3.dp,
                    color = EstiloApple.acento
                )
                Text(
                    text = "Verificando con APISUNAT y guardando",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "1. Conectando con el servidor oficial de APISUNAT…\n2. Validando token y vigencia del contribuyente…\n3. Registrando el acta inmutable en la nube.",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    ),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(EstiloApple.fondoSubbloque)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.ambar)
                    )
                    Text(
                        text = "Espera un momento sin cerrar la app ni retroceder.",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = EstiloApple.textoTitulo
                    )
                }
            }
        }
    }
}
