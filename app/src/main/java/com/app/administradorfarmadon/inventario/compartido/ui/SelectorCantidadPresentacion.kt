package com.app.administradorfarmadon.inventario.compartido.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.logica.PresentacionCaptura
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado

/**
 * Selector único de cantidad por presentación real del producto (R25).
 *
 * La persona elige la unidad que está viendo en el anaquel (caja, blíster o
 * tableta) y escribe una cantidad ENTERA de esa unidad. El selector traduce a
 * la unidad canónica del inventario y muestra el equivalente humano.
 *
 * Nunca obliga a escribir "0.8 cajas" para retirar 80 tabletas: se elige
 * "Tableta", se escribe 80 y el sistema entiende la operación.
 *
 * @param lenguaje Padre de unidades del producto.
 * @param seleccion Presentación elegida.
 * @param onSeleccion Cambia la presentación; la pantalla debe reiniciar la cantidad.
 * @param cantidad Unidades enteras capturadas de la presentación elegida.
 * @param onCantidadChange Avisa la cantidad entera nueva.
 * @param maximoEntero Tope de unidades enteras, o null si no hay tope.
 * @param stockCajas Existencia real para explicar el resto que no completa la presentación.
 * @param habilitado Permite editar.
 * @param titulo Texto de la sección ("Cantidad a retirar").
 * @param modifier Modificador externo.
 */
@Composable
fun SelectorCantidadPresentacion(
    lenguaje: LenguajeProducto,
    seleccion: PresentacionCaptura,
    onSeleccion: (PresentacionCaptura) -> Unit,
    cantidad: Int,
    onCantidadChange: (Int) -> Unit,
    maximoEntero: Int?,
    stockCajas: Double? = null,
    habilitado: Boolean = true,
    titulo: String = "Cantidad",
    modifier: Modifier = Modifier
) {
    val maximo = maximoEntero?.coerceAtLeast(0)
    val cantidadSegura = cantidad.coerceIn(0, maximo ?: Int.MAX_VALUE)
    val puedeRestar = habilitado && cantidadSegura > 0
    val puedeSumar = habilitado && (maximo == null || cantidadSegura < maximo)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .visibleSobreTeclado(78.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = titulo,
            style = EstiloApple.cuerpo,
            color = FDColors.TextPrimary
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            lenguaje.presentaciones.forEach { presentacion ->
                val activa = presentacion.id == seleccion.id
                androidx.compose.material3.Surface(
                    onClick = { if (habilitado && !activa) onSeleccion(presentacion) },
                    enabled = habilitado,
                    shape = RoundedCornerShape(10.dp),
                    color = if (activa) EstiloApple.acento.copy(alpha = 0.12f) else EstiloApple.fondoPista,
                    border = BorderStroke(
                        0.8.dp,
                        if (activa) EstiloApple.acento.copy(alpha = 0.55f) else EstiloApple.separador
                    ),
                    modifier = Modifier.widthIn(min = 112.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = presentacion.nombreCorto,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.5.sp,
                                fontWeight = if (activa) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (activa) EstiloApple.acento else FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (presentacion.nombreLargo != presentacion.nombreCorto) {
                            Text(
                                text = presentacion.nombreLargo,
                                style = EstiloApple.auxiliar.copy(fontSize = 10.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(9.dp),
            color = EstiloApple.fondoCampo,
            border = BorderStroke(0.5.dp, EstiloApple.separador)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .toqueApple(enabled = puedeRestar) {
                            onCantidadChange((cantidadSegura - 1).coerceAtLeast(0))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "−",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (puedeRestar) EstiloApple.acento else FDColors.TextTertiary
                    )
                }

                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(6.dp))
                ) {
                    BasicTextFieldAutoAjustable(
                        value = cantidadSegura.toString(),
                        onValueChange = { texto ->
                            val digitos = texto.filter { it.isDigit() }.take(6)
                            val numero = digitos.toIntOrNull() ?: 0
                            val acotado = if (maximo != null) numero.coerceAtMost(maximo) else numero
                            onCantidadChange(acotado)
                        },
                        enabled = habilitado,
                        singleLine = true,
                        textStyle = EstiloApple.cuerpo.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        cursorBrush = SolidColor(EstiloApple.acento),
                        modifier = Modifier
                            .fillMaxWidth()
                            .vioraKeyboard(
                                idCampo = "cant_pres_${seleccion.nombreCorto}",
                                etiqueta = "Cantidad (${seleccion.nombreCorto})",
                                valorActual = cantidadSegura.toString(),
                                modo = ModoTecladoViora.NUMERICO_ENTERO,
                                habilitado = habilitado,
                                longitudMaxima = 6,
                                alCambiarValor = { texto ->
                                    val digitos = texto.filter { it.isDigit() }.take(6)
                                    val numero = digitos.toIntOrNull() ?: 0
                                    val acotado = if (maximo != null) numero.coerceAtMost(maximo) else numero
                                    onCantidadChange(acotado)
                                }
                            )
                    )
                }

                Text(
                    text = if (cantidadSegura == 1) {
                        seleccion.nombreCorto.lowercase()
                    } else {
                        com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
                            .pluralizarUnidad(seleccion.nombreCorto)
                            .lowercase()
                    },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                Spacer(modifier = Modifier.weight(1f))

                if (maximo != null && maximo > 0) {
                    androidx.compose.material3.Surface(
                        onClick = { if (habilitado) onCantidadChange(maximo) },
                        enabled = habilitado,
                        shape = RoundedCornerShape(7.dp),
                        color = EstiloApple.acento.copy(alpha = 0.10f)
                    ) {
                        Text(
                            text = "Todo",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.acento,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .toqueApple(enabled = puedeSumar) {
                            onCantidadChange((cantidadSegura + 1).coerceAtMost(maximo ?: Int.MAX_VALUE))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (puedeSumar) EstiloApple.acento else FDColors.TextTertiary
                    )
                }
            }
        }

        val cajas = lenguaje.aCajas(cantidadSegura, seleccion)
        val detalle = when {
            cantidadSegura == 0 -> {
                "Escribe la cantidad en ${
                    com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
                        .pluralizarUnidad(seleccion.nombreCorto)
                        .lowercase()
                }"
            }
            seleccion.esUnidadBase || seleccion.factorCaja == 1.0 -> {
                lenguaje.formatearEn(cantidadSegura, seleccion)
            }
            else -> {
                "${lenguaje.formatearEn(cantidadSegura, seleccion)} = ${lenguaje.formatear(cajas)}"
            }
        }
        Text(
            text = detalle,
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = FDColors.TextSecondary
        )

        if (maximo != null) {
            Text(
                text = if (maximo == 0) {
                    "No hay existencia en esta presentación."
                } else {
                    "Máximo: ${lenguaje.formatearEn(maximo, seleccion)}"
                },
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = if (maximo == 0) FDColors.Error else FDColors.TextSecondary
            )
        }

        if (stockCajas != null && maximo != null) {
            val resto = lenguaje.textoRestoEnUnidadBase(stockCajas, seleccion)
            if (resto.isNotBlank()) {
                Text(
                    text = resto,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.ambar
                )
            }
        }
    }
}
