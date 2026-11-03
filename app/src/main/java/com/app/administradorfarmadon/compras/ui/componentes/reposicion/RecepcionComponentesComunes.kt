package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.ui.componentes.comun.DialogoMesAnioComprasPadre
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Calendar
import java.util.Locale

/**
 * Piezas compartidas del panel de recepción de mercadería: el selector de mes y
 * año del vencimiento, la fila de resumen de liquidación y las celdas de trazabilidad Apple.
 */

@Composable
fun SelectorMesAnioVencimiento(
    valorActual: String,
    onFechaSeleccionada: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val calHoy = Calendar.getInstance(ZonaComercial.horaria())
    val anioHoy = calHoy.get(Calendar.YEAR)
    val mesHoy = calHoy.get(Calendar.MONTH) + 1

    val partes = valorActual.split("/")
    val mesInit = partes.firstOrNull()?.toIntOrNull()?.coerceIn(1, 12) ?: mesHoy
    val anioRaw = partes.getOrNull(1)?.toIntOrNull()
    val anioInit = if (anioRaw != null && anioRaw < 100) 2000 + anioRaw else anioRaw ?: (anioHoy + 1)

    DialogoMesAnioComprasPadre(
        anioInicial = anioInit,
        mesInicial = mesInit,
        titulo = "Vencimiento del lote",
        subtitulo = "Elige año y mes de expiración",
        permitirMesesPasados = false,
        permitirMesesFuturos = true,
        mostrarBotonMesActual = false,
        onMesSeleccionado = { anio, mes ->
            val formateada = String.format(Locale.US, "%02d/%d", mes, anio)
            onFechaSeleccionada(formateada)
        },
        onDismissRequest = onDismiss
    )
}

/**
 * Celda vertical compacta de trazabilidad (etiqueta superior + campo de texto amplio).
 *
 * Evita el aplastamiento horizontal al colocar el rótulo en la parte superior,
 * garantizando el 100% del ancho para la digitación fluida en tablets.
 *
 * @param etiqueta Texto corto descriptivo (ej: LOTE, COSTO, BONIF).
 * @param valor Contenido del campo.
 * @param onValorCambio Notificación de cambio de texto.
 * @param placeholder Texto de sugerencia cuando está vacío.
 * @param teclado Configuración del teclado virtual.
 * @param alineacion Alineación del texto.
 * @param habilitado Si el campo admite edición.
 * @param alerta Si debe destacarse por inconsistencia o dato faltante.
 * @param modifier Modificador de layout.
 */
@Composable
fun CeldaTrazabilidadApple(
    etiqueta: String,
    valor: String,
    onValorCambio: (String) -> Unit,
    placeholder: String = "",
    teclado: KeyboardType = KeyboardType.Text,
    alineacion: TextAlign = TextAlign.Start,
    habilitado: Boolean = true,
    alerta: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fondo = if (alerta) {
        EstiloApple.rojo.copy(alpha = 0.12f)
    } else if (FDColors.isDark) {
        Color(0xFF1E1E22)
    } else {
        Color(0xFFF1F5F9)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fondo)
            .border(
                0.5.dp,
                if (alerta) EstiloApple.rojo else FDColors.Border.copy(alpha = 0.5f),
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = etiqueta.uppercase(),
            style = EstiloApple.auxiliar.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            ),
            color = if (alerta) EstiloApple.rojo else FDColors.TextTertiary,
            maxLines = 1
        )
        BasicTextField(
            value = valor,
            onValueChange = onValorCambio,
            enabled = habilitado,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            textStyle = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary,
                textAlign = alineacion
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(
                keyboardType = teclado,
                imeAction = ImeAction.Next
            ),
            decorationBox = { campo ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (alineacion == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    if (valor.isEmpty() && placeholder.isNotBlank()) {
                        Text(
                            text = placeholder,
                            style = EstiloApple.cuerpo.copy(fontSize = 13.sp, textAlign = alineacion),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    campo()
                }
            }
        )
    }
}

/**
 * Celda vertical compacta de trazabilidad táctil (etiqueta superior + selector desplegable).
 *
 * Utilizado para seleccionar el vencimiento MM/AA sin escribir a mano.
 *
 * @param etiqueta Texto corto descriptivo (ej: VENCE).
 * @param valor Texto de la fecha seleccionada.
 * @param onClick Acción al tocar la celda.
 * @param placeholder Texto cuando no hay fecha elegida.
 * @param habilitado Si admite interacción táctil.
 * @param alerta Si debe destacarse en rojo por fecha inválida o discordante.
 * @param modifier Modificador de layout.
 */
@Composable
fun CeldaTrazabilidadSelectorApple(
    etiqueta: String,
    valor: String,
    onClick: () -> Unit,
    placeholder: String = "MM/AA",
    habilitado: Boolean = true,
    alerta: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fondo = if (alerta) {
        EstiloApple.rojo.copy(alpha = 0.12f)
    } else if (FDColors.isDark) {
        Color(0xFF1E1E22)
    } else {
        Color(0xFFF1F5F9)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fondo)
            .border(
                0.5.dp,
                if (alerta) EstiloApple.rojo else FDColors.Border.copy(alpha = 0.5f),
                RoundedCornerShape(8.dp)
            )
            .clickable(enabled = habilitado, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = etiqueta.uppercase(),
            style = EstiloApple.auxiliar.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            ),
            color = if (alerta) EstiloApple.rojo else FDColors.TextTertiary,
            maxLines = 1
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = valor.ifBlank { placeholder },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (valor.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Fila de resumen clave-valor para métricas y totales dentro del panel de liquidación y recepción.
 *
 * @param etiqueta Texto explicativo del concepto o métrica.
 * @param valor Cadena con el monto o conteo formateado.
 */
@Composable
fun FilaResumenIndustrial(etiqueta: String, valor: String) {
    val colores = TokensFarmadon.colores
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(etiqueta, style = TokensFarmadon.tipografia.cuerpoPequeno, color = colores.textoSecundario)
        Text(valor, style = TokensFarmadon.tipografia.etiqueta.copy(fontWeight = FontWeight.Black), color = colores.textoPrincipal)
    }
}
