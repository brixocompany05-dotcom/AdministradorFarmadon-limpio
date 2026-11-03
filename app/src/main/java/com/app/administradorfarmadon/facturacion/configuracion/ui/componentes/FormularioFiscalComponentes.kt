package com.app.administradorfarmadon.facturacion.configuracion.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Campo de entrada con el aspecto iOS: nombre del campo arriba (gris, corto)
 * y el campo "inset" debajo, con fondo gris y sin contorno.
 *
 * @param valor Texto actual.
 * @param onValorCambio Aviso con el texto nuevo.
 * @param etiqueta Nombre del campo.
 * @param modifier Modificador del contenedor.
 * @param placeholder Texto de ayuda cuando está vacío.
 * @param iconoInicio Icono a la izquierda (opcional).
 * @param iconoFin Contenido a la derecha (opcional).
 * @param visualTransformation Cómo se muestra el texto.
 * @param keyboardOptions Tipo de teclado.
 * @param habilitado false si el campo es de solo lectura.
 * @param esError true si el campo está en error.
 * @param textoAyuda Explicación bajo el campo.
 * @param textoError Explicación del error (tiene prioridad sobre la ayuda).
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
    textoError: String? = null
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
 * Opción de iOS para elegir entre dos modos (una tarjeta con el visto bueno
 * cuando está activa).
 *
 * @param titulo Nombre del modo.
 * @param subtitulo Explicación del modo.
 * @param seleccionado true si este modo está activo.
 * @param enabled false si no se puede cambiar ahora.
 * @param onClick Aviso al elegir el modo.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SelectorModoBoton(
    titulo: String,
    subtitulo: String,
    seleccionado: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = { if (enabled) onClick() },
        color = if (seleccionado) EstiloApple.acento.copy(alpha = 0.08f) else EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(
            if (seleccionado) 1.5.dp else 0.5.dp,
            if (seleccionado) EstiloApple.acento else FDColors.Border
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (seleccionado) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(19.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(19.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.fondoPista),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(FDColors.Border)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (seleccionado) EstiloApple.acento else FDColors.TextPrimary
                    )
                )
                Text(
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}

/**
 * Modal inquebrantable de bloqueo visual durante el guardado y verificación con APISUNAT.
 * Evita toques en pantalla, salidas o retrocesos mientras la operación transaccional se completa.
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
            shape = RoundedCornerShape(20.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 16.dp,
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = EstiloApple.acento,
                    modifier = Modifier.size(40.dp),
                    strokeWidth = 3.dp
                )
                Text(
                    text = "Verificando con APISUNAT y guardando",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "1. Conectando con el servidor oficial de APISUNAT…\n2. Validando token y vigencia de contribuyente…\n3. Registrando el acta inmutable en la nube.",
                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Start
                )
                Surface(
                    color = EstiloApple.ambar.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(EstiloApple.radioCampo),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Por favor, espere. No cierre la app ni toque volver.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = EstiloApple.ambar,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
