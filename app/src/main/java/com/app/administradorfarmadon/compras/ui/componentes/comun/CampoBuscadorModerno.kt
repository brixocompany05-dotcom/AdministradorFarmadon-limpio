package com.app.administradorfarmadon.compras.ui.componentes.comun

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import compose.icons.FeatherIcons
import compose.icons.feathericons.Search
import compose.icons.feathericons.X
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * Campo de búsqueda común moderno, espacioso y sin recortes de texto.
 * Utilizado de manera compartida en los directorios de compras (facturas, proveedores, reposición).
 */
@Composable
fun CampoBuscadorModerno(
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    altura: Dp = 42.dp,
    iconoInicio: ImageVector = FeatherIcons.Search,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    campoTactilId: String = "buscador_${placeholder.hashCode()}",
) {
    var estaEnfocado by remember { mutableStateOf(false) }
    val estadoTexto = rememberTextoSincronizado(busqueda, onBusquedaChange)
    val textoVisible = estadoTexto.value.text

    Surface(
        color = FDColors.InputBackground,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (estaEnfocado) FDColors.BorderFocus else FDColors.InputBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(altura)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = iconoInicio,
                contentDescription = null,
                tint = if (estaEnfocado) FDColors.Primary else FDColors.TextTertiary,
                modifier = Modifier.size(19.dp)
            )

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (textoVisible.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = FDType.Body.copy(
                            color = FDColors.InputPlaceholder,
                            fontSize = 13.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                BasicTextFieldAutoAjustable(
                    value = estadoTexto.value,
                    onValueChange = { estadoTexto.onValueChange(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .vioraKeyboard(
                            idCampo = campoTactilId,
                            etiqueta = placeholder,
                            valorActual = textoVisible,
                            modo = ModoTecladoViora.ALFANUMERICO,
                            placeholder = placeholder,
                            alCambiarValor = { estadoTexto.onTextoDirecto(it) }
                        )
                        .onFocusChanged { estaEnfocado = it.isFocused },
                    textStyle = FDType.Body.copy(
                        color = FDColors.InputText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(FDColors.Primary),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Search),
                    keyboardActions = keyboardActions
                )
            }

            if (textoVisible.isNotEmpty()) {
                IconButton(
                    onClick = { estadoTexto.limpiar() },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Limpiar búsqueda",
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
