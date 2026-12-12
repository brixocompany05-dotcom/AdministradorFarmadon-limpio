package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado

/**
 * Número de lote físico de una entrada: solo se escribe el número de la caja.
 *
 * El número viene de la etiqueta real de la caja; no hay lista de elegir
 * (cada lote ya abre su propio panel). Si el número coincide con un lote
 * existente (mayúsculas/espacios normalizados), el panel lo reconoce y suma
 * las unidades a ese lote; si es nuevo, se crea al guardar.
 *
 * @param texto Número escrito por la persona.
 * @param onTextoChange Aviso con el número nuevo (se normaliza a mayúsculas).
 * @param loteCoincidente Lote existente que coincide con el texto, si hay.
 * @param habilitado Permite editar.
 */
@Composable
internal fun SelectorLoteEntrada(
    texto: String,
    onTextoChange: (String) -> Unit,
    loteCoincidente: LoteProducto?,
    habilitado: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Lote",
            style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
            color = FDColors.TextPrimary,
            modifier = Modifier.width(64.dp)
        )

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (texto.isBlank()) {
                Text(
                    text = "Número de lote",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        color = FDColors.TextTertiary
                    ),
                    maxLines = 1
                )
            }
            BasicTextFieldAutoAjustable(
                value = texto,
                onValueChange = { if (habilitado) onTextoChange(it.uppercase()) },
                enabled = habilitado,
                singleLine = true,
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = FDColors.TextPrimary
                ),
                cursorBrush = SolidColor(EstiloApple.acento),
                modifier = Modifier
                    .fillMaxWidth()
                    .visibleSobreTeclado(48.dp)
                    .vioraKeyboard(
                        idCampo = "selector_lote_entrada",
                        etiqueta = "Número de lote",
                        valorActual = texto,
                        modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                        habilitado = habilitado,
                        placeholder = "Número de lote",
                        alCambiarValor = { if (habilitado) onTextoChange(it.uppercase()) }
                    )
            )
        }

        if (loteCoincidente != null) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = "Lote existente",
                tint = EstiloApple.verde,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
