package com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.escaneo.MotivoEscaneoPos
import com.app.administradorfarmadon.compartido.escaneo.ReglaEscaneoPos
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SFSymbols
import com.app.administradorfarmadon.ventas.nuevaventa.logica.AvisoEscaneoPos

/**
 * Aviso flotante del escaneo en el mostrador.
 *
 * No es un diálogo: no tapa la pantalla, no detiene al cajero y no corta el
 * siguiente escaneo. Es una píldora limpia que entra y se retira sola.
 *
 * El color vive solo en el icono: el texto va en neutros para que el aviso
 * se lea como información y no compita con el botón de cobrar (R21).
 *
 * @param aviso Hecho comprobado del escaneo.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun AvisoFlotanteEscaneoPos(
    aviso: AvisoEscaneoPos,
    modifier: Modifier = Modifier
) {
    val icono = iconoDe(aviso.motivo)
    val colorIcono = colorDe(aviso.motivo)

    Surface(
        modifier = modifier.widthIn(max = 420.dp),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorIcono.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = colorIcono,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = tituloDe(aviso),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ReglaEscaneoPos.motivoVisible(aviso.motivo),
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Nombre del producto cuando se resolvió; si no, el propio código escaneado. */
private fun tituloDe(aviso: AvisoEscaneoPos): String =
    aviso.nombreProducto.ifBlank { aviso.codigo.ifBlank { "Código escaneado" } }

/** Glifo semántico del motivo, en el lenguaje visual SF-Style del proyecto. */
private fun iconoDe(motivo: MotivoEscaneoPos): ImageVector = when (motivo) {
    MotivoEscaneoPos.AGREGADO -> SFSymbols.Checkmark
    MotivoEscaneoPos.SIN_STOCK -> SFSymbols.ShippingBox
    MotivoEscaneoPos.LOTE_VENCIDO -> SFSymbols.ExclamationmarkTriangle
    MotivoEscaneoPos.NO_ENCONTRADO -> SFSymbols.Xmark
}

/** Tinte del glifo. Nunca el color de acción: esto es información. */
private fun colorDe(motivo: MotivoEscaneoPos): Color = when (motivo) {
    MotivoEscaneoPos.AGREGADO -> EstiloApple.verde
    MotivoEscaneoPos.SIN_STOCK -> EstiloApple.ambar
    MotivoEscaneoPos.LOTE_VENCIDO -> EstiloApple.ambar
    MotivoEscaneoPos.NO_ENCONTRADO -> FDColors.TextSecondary
}
