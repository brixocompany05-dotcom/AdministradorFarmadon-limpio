package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Piezas del **documento continuo**: la alternativa de iOS a "encasillar cada
 * bloque en su propia caja".
 *
 * Un documento continuo es UNA superficie (blanca en claro, carbón en oscuro)
 * donde conviven la identidad, las cifras y las listas de una ficha. Las
 * secciones se separan con reglas de pelo y aire, no con tarjetas flotantes:
 * así la pantalla se lee como una hoja compuesta y no como un tablero de
 * "cards".
 *
 * Estas piezas son genéricas y viven aquí (no en la pantalla que las usa) para
 * que el lenguaje visual tenga un solo dueño (R25/F1).
 */

/**
 * Superficie del documento continuo: el panel donde vive una ficha completa.
 *
 * Lleva borde de pelo y sombra amplia, nunca un borde fuerte: el panel debe
 * leerse como una hoja apoyada en el fondo, no como un botón gigante.
 *
 * @param modifier Modificador externo (el tamaño lo fija quien la usa).
 * @param color Superficie del documento.
 * @param contenido Contenido del documento, en una sola columna.
 */
@Composable
fun PanelDocumentoApple(
    modifier: Modifier = Modifier,
    color: Color = EstiloApple.fondoPanel,
    contenido: @Composable ColumnScope.() -> Unit
) {
    val forma = RoundedCornerShape(EstiloApple.radioPanel)
    Column(
        modifier = modifier
            .shadow(
                elevation = EstiloApple.elevacionPanel,
                shape = forma,
                ambientColor = EstiloApple.sombraPanel,
                spotColor = EstiloApple.sombraPanel
            )
            .clip(forma)
            .background(color)
            .border(BorderStroke(0.5.dp, if (FDColors.isDark) FDColors.BorderStrong else FDColors.Border), forma),
        content = contenido
    )
}

/**
 * Banda de cabecera del documento continuo: un velo de acento que se disuelve
 * hacia abajo.
 *
 * Da color a la ficha sin robarle protagonismo al contenido: es el único
 * lugar del documento donde el azul aparece como superficie, y se va
 * desvaneciendo hasta desaparecer.
 *
 * @param modifier Modificador externo.
 * @param contenido Contenido de la cabecera.
 */
@Composable
fun BandaCabeceraDocumentoApple(
    modifier: Modifier = Modifier,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(EstiloApple.veloCabeceraAlto, EstiloApple.veloCabeceraBajo)
                )
            ),
        content = contenido
    )
}

/**
 * Regla de pelo que separa dos secciones del documento continuo.
 *
 * @param sangria Sangría del borde izquierdo: alinea la regla con el texto y
 *                la despega del canto del panel.
 */
@Composable
fun ReglaDocumentoApple(sangria: Dp = 24.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = sangria)
            .height(0.5.dp)
            .background(EstiloApple.reglaPanel)
    )
}

/**
 * Recorte de iPadOS: una zona con relleno propio dentro de la superficie del
 * documento.
 *
 * NO es una tarjeta flotante: no lleva borde ni sombra, solo pintura. Sirve
 * para las cifras que deserveen protagonismo (deuda, saldo) sin convertirlas
 * en cajas que compitan entre sí.
 *
 * @param modifier Modificador externo.
 * @param color Relleno del recorte.
 * @param contenido Contenido del recorte.
 */
@Composable
fun RecorteDocumentoApple(
    modifier: Modifier = Modifier,
    color: Color = EstiloApple.fondoCampo,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(EstiloApple.radioRecorte))
            .background(color),
        content = contenido
    )
}

/**
 * Cifra protagonista del documento: la etiqueta en mayúsculas, la cantidad en
 * grande y, debajo, lo que significa en palabras simples.
 *
 * @param etiqueta Nombre del dato.
 * @param valor Cifra mostrada.
 * @param modifier Modificador externo.
 * @param detalle Explicación corta bajo la cifra (opcional).
 * @param colorValor Color de la cifra (verde al día, rojo con deuda, ámbar si falta el dato).
 * @param icono Glifo opcional junto a la etiqueta.
 */
@Composable
fun CifraDocumentoApple(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier,
    detalle: String? = null,
    colorValor: Color = FDColors.TextPrimary,
    icono: ImageVector? = null
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icono != null) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = etiqueta.uppercase(),
                style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = valor,
            style = EstiloApple.cifra.copy(fontSize = 26.sp),
            color = colorValor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!detalle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Dato de lectura del documento: la etiqueta a la izquierda y el valor a la
 * derecha.
 *
 * Es texto limpio, sin caja: un dato que se consulta no debe parecerse a un
 * botón ni a un campo editable (regla de diferenciación inconfundible).
 *
 * @param etiqueta Nombre del dato.
 * @param valor Valor del dato.
 * @param modifier Modificador externo.
 * @param colorValor Color del valor (por ejemplo, rojo si es un problema).
 * @param icono Glifo opcional a la izquierda de la etiqueta.
 * @param pesoEtiqueta Fracción del ancho que ocupa la etiqueta (para que el
 *                     valor no quede perdido en un panel muy ancho).
 */
@Composable
fun DatoDocumentoApple(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier,
    colorValor: Color = FDColors.TextPrimary,
    icono: ImageVector? = null,
    pesoEtiqueta: Float = 0.38f
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icono != null) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, color = FDColors.TextSecondary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(pesoEtiqueta)
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            color = colorValor,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
