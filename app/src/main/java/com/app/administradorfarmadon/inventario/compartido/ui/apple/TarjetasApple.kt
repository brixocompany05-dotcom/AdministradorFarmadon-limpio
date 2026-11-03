package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Tarjeta de indicador con el aspecto de iOS: tarjeta blanca, icono en un
 * círculo de color, el nombre del indicador en gris y la cifra protagonista.
 *
 * @param titulo Nombre del indicador.
 * @param valor Cifra o dato principal.
 * @param icono Icono del indicador.
 * @param color Color con el que se pinta el icono.
 * @param modifier Modificador del contenedor.
 * @param subtitulo Explicación corta bajo la cifra (opcional).
 * @param pie Texto de la fila inferior (opcional).
 */
@Composable
fun TarjetaMetricaApple(
    titulo: String,
    valor: String,
    icono: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    subtitulo: String? = null,
    pie: String? = null
) {
    Surface(
        modifier = modifier,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titulo.uppercase(),
                    style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(color.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icono,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Text(
                text = valor,
                style = EstiloApple.cifra.copy(fontSize = 26.sp),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!subtitulo.isNullOrBlank()) {
                Text(
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!pie.isNullOrBlank()) {
                Text(
                    text = pie,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        color = FDColors.TextTertiary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Contador corto de iOS: nombre del dato arriba, la cifra grande debajo y una
 * frase que explica qué significa ese número.
 *
 * @param titulo Nombre del contador.
 * @param valor Cifra principal.
 * @param icono Icono del estado.
 * @param color Color del icono.
 * @param modifier Modificador del contenedor.
 * @param detalle Qué significa ese número (opcional).
 */
@Composable
fun TarjetaContadorApple(
    titulo: String,
    valor: String,
    icono: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    detalle: String? = null
) {
    Surface(
        modifier = modifier,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titulo.uppercase(),
                    style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = valor,
                style = EstiloApple.cifra.copy(fontSize = 28.sp),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!detalle.isNullOrBlank()) {
                Text(
                    text = detalle,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Cifra protagonista de iOS: la tarjeta con el número grande que resume la
 * pantalla, con su icono en un círculo suave a la derecha.
 *
 * @param titulo Nombre de la cifra.
 * @param valor La cifra.
 * @param icono Icono de la cifra.
 * @param color Color del icono.
 * @param modifier Modificador del contenedor.
 * @param detalle Texto bajo la cifra (opcional).
 */
@Composable
fun TarjetaCifraApple(
    titulo: String,
    valor: String,
    icono: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    detalle: String? = null
) {
    Surface(
        modifier = modifier,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo.uppercase(),
                    style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = valor,
                    style = EstiloApple.cifra.copy(fontSize = 38.sp),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!detalle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = detalle,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(color.copy(alpha = 0.10f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

/**
 * Aviso de iOS con icono y texto: sirve para decir cómo va una operación sin
 * gritar (mensajes de éxito, de error o de estado).
 *
 * @param icono Icono del aviso.
 * @param colorIcono Color del icono y del texto.
 * @param titulo Titular del aviso.
 * @param texto Explicación (opcional).
 * @param modifier Modificador del contenedor.
 * @param accionCerrar Acción para cerrar el aviso (opcional).
 * @param accionTexto Texto de la acción (opcional). Convive con [accionCerrar]:
 *   la acción con nombre (Reintentar, Entendido) va primero y la aspa queda
 *   al lado.
 * @param onAccion Acción que dispara el botón con nombre (opcional).
 */
@Composable
fun AvisoApple(
    icono: ImageVector,
    colorIcono: Color,
    titulo: String,
    modifier: Modifier = Modifier,
    texto: String? = null,
    accionCerrar: (() -> Unit)? = null,
    accionTexto: String? = null,
    onAccion: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(colorIcono.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = colorIcono,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!texto.isNullOrBlank()) {
                    Text(
                        text = texto,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
            if (accionTexto != null && onAccion != null) {
                BotonTexto(
                    texto = accionTexto,
                    onClick = onAccion
                )
            }
            if (accionCerrar != null) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .clickable { accionCerrar() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

/**
 * Nota corta en línea para usar DENTRO de una tarjeta blanca.
 *
 * A diferencia de [AvisoApple], no dibuja otra tarjeta encima: es una franja
 * suave teñida con el color de la idea —azul para información, ámbar para
 * advertencia, rojo para un dato que no cuadra— con un icono pequeño y, si hace
 * falta, una acción de texto a la derecha. Así el carrito y la recepción avisan
 * sin romper la regla de una sola tarjeta por bloque.
 *
 * @param icono Glifo de la izquierda.
 * @param texto Explicación en palabras simples.
 * @param color Color del glifo y del tinte.
 * @param modifier Modificador del contenedor.
 * @param accionTexto Texto de la acción opcional.
 * @param onAccion Aviso al tocar la acción.
 */
@Composable
fun NotaEnLineaApple(
    icono: ImageVector,
    texto: String,
    color: Color,
    modifier: Modifier = Modifier,
    accionTexto: String? = null,
    onAccion: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = texto,
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = FDColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
        if (accionTexto != null && onAccion != null) {
            Text(
                text = accionTexto,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = color,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .toqueApple(onClick = onAccion)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
