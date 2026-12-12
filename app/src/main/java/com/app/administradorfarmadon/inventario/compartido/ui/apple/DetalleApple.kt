package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Detalle premium de iOS: la ficha que se abre al tocar un registro.
 *
 * Un solo dueño para Mermas y Kardex: fondo de tarjeta con borde de pelo,
 * icono grande en círculo de color, titular con jerarquía clara, los datos en
 * filas etiqueta → valor separadas por líneas de pelo y un único botón azul
 * para cerrar. Nada de ruido: la persona entra, lee y sale.
 *
 * @param icono Icono del tipo de registro.
 * @param colorIcono Color del icono (según el tipo de movimiento).
 * @param titulo Nombre del registro.
 * @param subtitulo Línea secundaria (fecha, lote, autor).
 * @param onCerrar Aviso al cerrar el detalle.
 * @param modifier Modificador del contenedor.
 * @param accionSecundaria Acción opcional que se dibuja en el pie, encima de
 *   "Listo" y a todo el ancho. Sirve para resolver algo desde el mismo detalle
 *   sin apretar botones dentro de la lista de datos.
 * @param contenido Datos del registro (filas con [DatoFilaApple]).
 */
@Composable
fun DialogoDetalleApple(
    icono: ImageVector,
    colorIcono: Color,
    titulo: String,
    subtitulo: String,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier,
    accionSecundaria: (@Composable () -> Unit)? = null,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 16.dp,
            modifier = modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {

                // ── CABECERA ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 14.dp, top = 18.dp, bottom = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colorIcono.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icono,
                            contentDescription = null,
                            tint = colorIcono,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titulo,
                            style = EstiloApple.tituloSeccion.copy(fontSize = 19.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitulo.isNotBlank()) {
                            Text(
                                text = subtitulo,
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .clickable { onCerrar() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                LineaFina()

                // ── DATOS ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    contenido()
                }

                LineaFina()

                // ── PIE ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    accionSecundaria?.invoke()
                    BotonPastilla(
                        texto = "Listo",
                        onClick = onCerrar,
                        principal = true
                    )
                }
            }
        }
    }
}

/**
 * Fila etiqueta → valor dentro de un detalle premium.
 *
 * @param etiqueta Nombre del dato.
 * @param valor Valor mostrado (a la derecha).
 * @param colorValor Color del valor.
 * @param mono true si el valor es un identificador técnico (hash, id).
 * @param modifier Modificador del contenedor.
 */
@Composable
fun DatoFilaApple(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier,
    colorValor: Color = FDColors.TextPrimary,
    mono: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = valor,
            style = if (mono) {
                EstiloApple.cuerpoPequeno.copy(fontFamily = FontFamily.Monospace)
            } else {
                EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold)
            },
            color = colorValor,
            textAlign = TextAlign.End,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Bloque de texto dentro de un detalle premium (motivo, observación).
 *
 * @param titulo Nombre del bloque.
 * @param texto Contenido del bloque.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun BloqueTextoApple(
    titulo: String,
    texto: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = titulo.uppercase(),
            style = EstiloApple.tituloColumna.copy(fontSize = 11.sp)
        )
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno,
            color = FDColors.TextPrimary
        )
    }
}
