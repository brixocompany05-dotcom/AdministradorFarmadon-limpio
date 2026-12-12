package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.CapturaPresentaciones
import com.app.administradorfarmadon.inventario.compartido.logica.FilaCapturaPresentacion
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.ui.SelectorVencimientoPadre
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import java.util.Calendar
import java.util.Locale

private val NOMBRES_MESES_CORTOS = listOf(
    "Ene", "Feb", "Mar", "Abr", "May", "Jun",
    "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
)

/**
 * Cabecera limpia estilo Apple 2026 para el flujo guiado de ingreso de stock.
 * Sin barra tipo AppBar ni datos redundantes: solo botón circular atrás, título claro y nombre del producto.
 */
@Composable
fun BarraSuperiorEntradaStock(
    nombreProducto: String,
    @Suppress("UNUSED_PARAMETER") stockActual: Double,
    @Suppress("UNUSED_PARAMETER") stockMinimo: Double,
    @Suppress("UNUSED_PARAMETER") codigoBarras: String,
    @Suppress("UNUSED_PARAMETER") resumenPresentacion: String,
    procesando: Boolean,
    onVolver: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoAgrupado)
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoTarjeta)
                .border(0.8.dp, EstiloApple.bordeTarjeta, CircleShape)
                .clickable(enabled = !procesando) { onVolver() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Volver",
                tint = FDColors.TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Ingresar stock",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                ),
                color = FDColors.TextPrimary,
                maxLines = 1
            )
            if (nombreProducto.isNotBlank()) {
                Text(
                    text = nombreProducto,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Navegación superior de 3 pasos en cápsula para el flujo guiado.
 */
@Composable
fun IndicadorPasosEntradaStock(
    pasoActual: Int,
    onSeleccionarPaso: (Int) -> Unit
) {
    val pasos = listOf(
        1 to "Cantidad",
        2 to "Vencimiento",
        3 to "Precio"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(EstiloApple.fondoPista)
            .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        pasos.forEach { (numero, titulo) ->
            val activo = numero == pasoActual
            val completado = numero < pasoActual
            val shape = if (activo) RoundedCornerShape(18.dp) else RoundedCornerShape(50)

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .then(
                        if (activo) {
                            Modifier.shadow(
                                elevation = 3.dp,
                                shape = shape,
                                ambientColor = EstiloApple.sombraPanel,
                                spotColor = EstiloApple.sombraPanel
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(shape)
                    .background(if (activo) EstiloApple.segmentoActivo else Color.Transparent)
                    .clickable { onSeleccionarPaso(numero) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                activo -> EstiloApple.acento
                                completado -> EstiloApple.verde.copy(alpha = 0.14f)
                                else -> EstiloApple.fondoCampo
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = numero.toString(),
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = when {
                            activo -> Color.White
                            completado -> EstiloApple.verde
                            else -> FDColors.TextSecondary
                        }
                    )
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (activo) FDColors.TextPrimary else FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Paso 1 del flujo guiado: cantidad con stepper gigante, píldoras rápidas,
 * presentación y uso del stock.
 */
@Composable
fun Paso1CantidadEntrada(
    captura: CapturaPresentaciones,
    indiceSeleccionado: Int,
    filaActiva: FilaCapturaPresentacion?,
    valorTexto: String,
    desgloseTotal: String,
    motivoSeleccionado: MotivoEntradaItem?,
    habilitado: Boolean,
    puedeRestar: Boolean,
    puedeReiniciar: Boolean,
    onMenos: () -> Unit,
    onMas: () -> Unit,
    onIncrementoRapido: (Double) -> Unit,
    onReiniciar: () -> Unit,
    onValorEdicion: (Double) -> Unit,
    onSeleccionarUnidad: (Int) -> Unit,
    onSeleccionarMotivo: (MotivoEntradaItem) -> Unit
) {
    val nombrePluralUnidad = filaActiva?.let {
        FormatoCantidadInventario.pluralizarUnidad(it.etiqueta).lowercase()
    } ?: "unidades"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Cantidad de $nombrePluralUnidad a ingresar",
                style = EstiloApple.tituloGrande.copy(
                    fontSize = 26.sp,
                    letterSpacing = (-0.5).sp
                ),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Toca + o −, o escribe el número directamente",
                style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Stepper gigante centrado
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            if (puedeRestar) EstiloApple.fondoPista
                            else EstiloApple.fondoPista.copy(alpha = 0.45f)
                        )
                        .border(1.dp, EstiloApple.bordeTarjeta, CircleShape)
                        .clickable(enabled = habilitado && puedeRestar) { onMenos() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Restar 1",
                        tint = if (puedeRestar) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.4f),
                        modifier = Modifier.size(32.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(210.dp)
                        .visibleSobreTeclado(72.dp)
                ) {
                    var textoEdicion by remember(valorTexto) { mutableStateOf(valorTexto) }
                    BasicTextFieldAutoAjustable(
                        value = textoEdicion,
                        onValueChange = { raw ->
                            val filtrado = raw.filter { it.isDigit() || it == '.' }
                            textoEdicion = filtrado
                            onValorEdicion(filtrado.toDoubleOrNull() ?: 0.0)
                        },
                        enabled = habilitado,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (filaActiva?.permiteDecimales == true) KeyboardType.Decimal else KeyboardType.Number
                        ),
                        textStyle = EstiloApple.cuerpo.copy(
                            fontSize = 64.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-2).sp,
                            fontFeatureSettings = "tnum",
                            color = FDColors.TextPrimary,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(EstiloApple.acento),
                        modifier = Modifier
                            .fillMaxWidth()
                            .vioraKeyboard(
                                idCampo = "bento_cant_${filaActiva?.etiqueta ?: "u"}",
                                etiqueta = "Cantidad (${filaActiva?.etiqueta ?: "unidad"})",
                                valorActual = textoEdicion,
                                modo = if (filaActiva?.permiteDecimales == true) ModoTecladoViora.NUMERICO_DECIMAL else ModoTecladoViora.NUMERICO_ENTERO,
                                habilitado = habilitado,
                                longitudMaxima = 8,
                                alCambiarValor = { raw ->
                                    val filtrado = raw.filter { it.isDigit() || it == '.' }
                                    textoEdicion = filtrado
                                    onValorEdicion(filtrado.toDoubleOrNull() ?: 0.0)
                                }
                            )
                    )
                    Text(
                        text = desgloseTotal,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = EstiloApple.acento.copy(alpha = 0.35f),
                            spotColor = EstiloApple.acento.copy(alpha = 0.35f)
                        )
                        .clip(CircleShape)
                        .background(EstiloApple.acento)
                        .clickable(enabled = habilitado) { onMas() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Sumar 1",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            // Píldoras rápidas +5, +10, +20 + Reiniciar
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(5.0, 10.0, 20.0).forEach { salto ->
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(EstiloApple.fondoPista)
                            .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                            .clickable(enabled = habilitado) { onIncrementoRapido(salto) }
                            .padding(horizontal = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+${salto.toInt()}",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary
                        )
                    }
                }

                if (puedeReiniciar) {
                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = habilitado) { onReiniciar() }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = "Reiniciar cantidad",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Reiniciar",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }
        }

        // Presentación (solo las que tiene el producto; sin mezclar motivo)
        if (captura.filas.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SeparadorFino()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Presentación",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(50))
                            .background(EstiloApple.fondoPista)
                            .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        captura.filas.forEachIndexed { idx, fila ->
                            val activo = idx == indiceSeleccionado
                            val etiquetaCorta = "Por ${fila.etiqueta.lowercase()}"
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .then(
                                        if (activo) {
                                            Modifier.shadow(2.dp, RoundedCornerShape(15.dp))
                                        } else Modifier
                                    )
                                    .clip(RoundedCornerShape(if (activo) 15.dp else 50.dp))
                                    .background(if (activo) EstiloApple.segmentoActivo else Color.Transparent)
                                    .clickable(enabled = habilitado) { onSeleccionarUnidad(idx) }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = etiquetaCorta,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (activo) FDColors.TextPrimary else FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Paso 2 del flujo guiado: 4 tarjetas de vencimiento rápido (+1/+2/+3 años o
 * elegir fecha) y fila de código de lote con generación automática.
 */
@Composable
fun Paso2VencimientoEntrada(
    vencimiento: String,
    diasVencimiento: Int?,
    onVencimientoChange: (String) -> Unit,
    habilitado: Boolean
) {
    val hoy = remember { Calendar.getInstance() }
    val anioActual = hoy.get(Calendar.YEAR)
    val mesActual = hoy.get(Calendar.MONTH) + 1

    val anioInicial = remember(vencimiento) {
        val partes = vencimiento.split("/")
        partes.getOrNull(1)?.toIntOrNull()?.coerceIn(anioActual, anioActual + 10) ?: (anioActual + 1)
    }
    var anioMostrado by remember { mutableStateOf(anioInicial) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "¿Cuándo vence?",
                style = EstiloApple.tituloGrande.copy(
                    fontSize = 26.sp,
                    letterSpacing = (-0.5).sp
                ),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Elige el mes directamente o cambia el año con las flechas",
                style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }

        // Selector de año con flechas a los lados
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(
                color = EstiloApple.fondoPista,
                shape = CircleShape,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(enabled = habilitado && anioMostrado > anioActual) {
                        anioMostrado = (anioMostrado - 1).coerceAtLeast(anioActual)
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Año anterior",
                        tint = if (anioMostrado > anioActual) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = anioMostrado.toString(),
                style = EstiloApple.tituloGrande.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextPrimary
            )

            Surface(
                color = EstiloApple.fondoPista,
                shape = CircleShape,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(enabled = habilitado && anioMostrado < anioActual + 10) {
                        anioMostrado = (anioMostrado + 1).coerceAtMost(anioActual + 10)
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Año siguiente",
                        tint = if (anioMostrado < anioActual + 10) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.4f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Cuadrícula abierta de 12 meses (4x3)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            (0 until 3).forEach { fila ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    (0 until 4).forEach { col ->
                        val mesIdx = fila * 4 + col
                        val mesNum = mesIdx + 1
                        val fechaCanon = String.format(Locale.US, "%02d/%04d", mesNum, anioMostrado)
                        val esPasado = anioMostrado == anioActual && mesNum <= mesActual
                        val seleccionada = vencimiento == fechaCanon

                        Surface(
                            color = when {
                                seleccionada -> EstiloApple.acento
                                esPasado -> EstiloApple.fondoPista.copy(alpha = 0.4f)
                                else -> EstiloApple.fondoPista
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = 0.5.dp,
                                color = if (seleccionada) EstiloApple.acento else EstiloApple.bordeTarjeta
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = habilitado && !esPasado) {
                                    onVencimientoChange(fechaCanon)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = NOMBRES_MESES_CORTOS[mesIdx],
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 15.sp,
                                        fontWeight = if (seleccionada) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = when {
                                        seleccionada -> Color.White
                                        esPasado -> FDColors.TextTertiary.copy(alpha = 0.45f)
                                        else -> FDColors.TextPrimary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (diasVencimiento != null && diasVencimiento <= 0) {
            Text(
                text = "Elige un mes futuro para poder ingresar este lote",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = EstiloApple.rojo
            )
        }
    }
}

/**
 * Paso 3 dedicado: Código de lote (separado del vencimiento).
 */
@Composable
fun Paso3LoteEntrada(
    loteNumero: String,
    onLoteChange: (String) -> Unit,
    onGenerarLote: () -> Unit,
    habilitado: Boolean,
    avisoLote: (@Composable () -> Unit)? = null
) {
    val focusRequester = remember { FocusRequester() }
    var tfv by remember {
        mutableStateOf(
            TextFieldValue(
                text = loteNumero,
                selection = TextRange(loteNumero.length)
            )
        )
    }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    LaunchedEffect(loteNumero) {
        if (tfv.text != loteNumero) {
            tfv = TextFieldValue(
                text = loteNumero,
                selection = TextRange(loteNumero.length)
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "¿Cuál es el código de lote?",
                style = EstiloApple.tituloGrande.copy(
                    fontSize = 26.sp,
                    letterSpacing = (-0.5).sp
                ),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Escríbelo como viene en el empaque o genera uno automático",
                style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(EstiloApple.fondoPista)
                    .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Código de lote",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextSecondary
                    )
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (loteNumero.isEmpty()) {
                            Text(
                                text = "Ej: L2611-88A",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextTertiary
                            )
                        }
                        BasicTextFieldAutoAjustable(
                            value = tfv,
                            onValueChange = { nuevo ->
                                val textoNorm = nuevo.text.replace("\n", "").replace("\r", "").uppercase()
                                tfv = nuevo.copy(text = textoNorm)
                                onLoteChange(textoNorm)
                            },
                            enabled = habilitado,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            textStyle = EstiloApple.cuerpo.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                color = FDColors.TextPrimary
                            ),
                            cursorBrush = SolidColor(EstiloApple.acento),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .onPreviewKeyEvent { keyEvent ->
                                    keyEvent.type == KeyEventType.KeyDown &&
                                        (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                                }
                                .vioraKeyboard(
                                    idCampo = "bento_lote_entrada",
                                    etiqueta = "Número de lote",
                                    valorActual = tfv.text,
                                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                                    habilitado = habilitado,
                                    placeholder = "Ej: L2611-88A",
                                    alCambiarValor = onLoteChange
                                )
                                .visibleSobreTeclado(56.dp)
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Row(
                    modifier = Modifier
                        .height(42.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.fondoTarjeta)
                        .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                        .clickable(enabled = habilitado) { onGenerarLote() }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (loteNumero.isBlank()) "Generar" else "Otro",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.acento
                    )
                }
            }

            avisoLote?.invoke()
        }
    }
}

@Composable
private fun TarjetaVencimientoRapido(
    titulo: String,
    subtitulo: String,
    icono: ImageVector,
    seleccionada: Boolean,
    habilitado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(if (seleccionada) 16.dp else 22.dp)
    Column(
        modifier = modifier
            .height(114.dp)
            .clip(shape)
            .background(
                if (seleccionada) EstiloApple.acento.copy(alpha = 0.12f)
                else EstiloApple.fondoPista
            )
            .border(
                width = 1.5.dp,
                color = if (seleccionada) EstiloApple.acento else EstiloApple.bordeTarjeta,
                shape = shape
            )
            .clickable(enabled = habilitado) { onClick() }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = if (seleccionada) EstiloApple.acento else FDColors.TextSecondary,
            modifier = Modifier.size(25.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = titulo,
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = FDColors.TextPrimary,
            maxLines = 1
        )
        Text(
            text = subtitulo,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                fontWeight = if (seleccionada) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = if (seleccionada) EstiloApple.acento else FDColors.TextSecondary,
            maxLines = 1
        )
    }
}

/**
 * Paso 3 del flujo guiado: costo por unidad/envase con píldoras rápidas,
 * total calculado y nota opcional.
 */
@Composable
fun Paso3PrecioYNotaEntrada(
    esInventarioEnAnaquel: Boolean,
    motivoTitulo: String?,
    unidadEtiqueta: String,
    costoTexto: String,
    costoUnitario: Double,
    costoTotal: Double,
    costoValido: Boolean,
    nota: String,
    habilitado: Boolean,
    onCostoChange: (String) -> Unit,
    onNotaChange: (String) -> Unit
) {
    val simbolo = MonedaHelper.simboloMoneda()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (esInventarioEnAnaquel) {
                    "¿Cuánto costó cada ${unidadEtiqueta.lowercase()}?"
                } else {
                    "Detalles finales del ingreso"
                },
                style = EstiloApple.tituloGrande.copy(
                    fontSize = 26.sp,
                    letterSpacing = (-0.5).sp
                ),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (esInventarioEnAnaquel) {
                    "Si no tienes el precio a la mano, puedes dejarlo sin costo"
                } else {
                    "Sin costo de compra (${motivoTitulo ?: "Muestra gratis / regalo"})"
                },
                style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }

        if (esInventarioEnAnaquel) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .width(420.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(EstiloApple.fondoPista)
                        .border(
                            width = 1.5.dp,
                            color = if (costoValido) EstiloApple.bordeTarjeta else EstiloApple.rojo,
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = simbolo,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextTertiary
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.width(200.dp)) {
                        if (costoTexto.isEmpty()) {
                            Text(
                                text = "0.00",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = FDColors.TextTertiary
                            )
                        }
                        BasicTextFieldAutoAjustable(
                            value = costoTexto,
                            onValueChange = { raw ->
                                val filtrado = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                    .replace(',', '.')
                                if (filtrado.count { it == '.' } <= 1) {
                                    onCostoChange(filtrado)
                                }
                            },
                            enabled = habilitado,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = EstiloApple.cuerpo.copy(
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-1.2).sp,
                                fontFeatureSettings = "tnum",
                                color = FDColors.TextPrimary
                            ),
                            cursorBrush = SolidColor(EstiloApple.acento),
                            modifier = Modifier
                                .fillMaxWidth()
                                .vioraKeyboard(
                                    idCampo = "bento_costo_entrada",
                                    etiqueta = "Costo de compra",
                                    valorActual = costoTexto,
                                    modo = ModoTecladoViora.NUMERICO_DECIMAL,
                                    habilitado = habilitado,
                                    placeholder = "0.00",
                                    longitudMaxima = 10,
                                    alCambiarValor = { raw ->
                                        val filtrado = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                            .replace(',', '.')
                                        if (filtrado.count { it == '.' } <= 1) {
                                            onCostoChange(filtrado)
                                        }
                                    }
                                )
                                .visibleSobreTeclado(64.dp)
                        )
                    }
                }

                if (!costoValido) {
                    Text(
                        text = "Escribe un monto válido, ej. 12.50",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                        color = EstiloApple.rojo
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(5.0, 10.0, 15.0, 0.0).forEach { monto ->
                        val activo = kotlin.math.abs(costoUnitario - monto) < 0.001 &&
                            (monto > 0.0 || costoTexto.isBlank() || costoUnitario == 0.0)
                        val etiquetaChip = if (monto == 0.0) {
                            "Sin costo"
                        } else {
                            "$simbolo ${monto.toInt()}"
                        }
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(if (activo) 14.dp else 50.dp))
                                .background(
                                    if (activo) EstiloApple.acento.copy(alpha = 0.12f)
                                    else EstiloApple.fondoPista
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (activo) EstiloApple.acento.copy(alpha = 0.4f) else EstiloApple.bordeTarjeta,
                                    shape = RoundedCornerShape(if (activo) 14.dp else 50.dp)
                                )
                                .clickable(enabled = habilitado) {
                                    onCostoChange(
                                        if (monto == 0.0) "" else String.format(Locale.US, "%.2f", monto)
                                    )
                                }
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = etiquetaChip,
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (activo) EstiloApple.acento else FDColors.TextPrimary
                            )
                        }
                    }
                }

                Text(
                    text = "Total de esta compra: ${MonedaHelper.formatear(costoTotal)}",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextPrimary
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(EstiloApple.fondoPista)
                    .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(18.dp))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Las entradas como ${motivoTitulo?.lowercase() ?: "muestra"} entran sin valorizar y no se venden en mostrador.",
                    style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Pie de navegación del panel izquierdo: Anterior + Continuar / Guardar en inventario.
 */
@Composable
fun PieNavegacionPasosEntrada(
    pasoActual: Int,
    puedeGuardar: Boolean,
    procesando: Boolean,
    onAnterior: () -> Unit,
    onSiguiente: () -> Unit,
    onGuardar: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SeparadorFino()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (pasoActual > 1) {
                Row(
                    modifier = Modifier
                        .height(50.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.fondoPista)
                        .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                        .clickable(enabled = !procesando) { onAnterior() }
                        .padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = FDColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Anterior",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            val esPasoFinal = pasoActual >= 3
            val habilitadoAccion = if (esPasoFinal) puedeGuardar && !procesando else !procesando
            val colorBoton = when {
                !esPasoFinal -> EstiloApple.acento
                procesando -> EstiloApple.verde.copy(alpha = 0.75f)
                puedeGuardar -> EstiloApple.verde
                else -> EstiloApple.fondoPista
            }

            Row(
                modifier = Modifier
                    .height(52.dp)
                    .then(
                        if (habilitadoAccion) {
                            Modifier.shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(50),
                                ambientColor = colorBoton.copy(alpha = 0.30f),
                                spotColor = colorBoton.copy(alpha = 0.30f)
                            )
                        } else Modifier
                    )
                    .clip(RoundedCornerShape(50))
                    .background(colorBoton)
                    .clickable(enabled = habilitadoAccion) {
                        if (esPasoFinal) onGuardar() else onSiguiente()
                    }
                    .padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (esPasoFinal && procesando) {
                    CargaApple(size = 18.dp, strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = when {
                        !esPasoFinal -> "Continuar"
                        procesando -> "Guardando..."
                        else -> "Guardar en inventario"
                    },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (habilitadoAccion || procesando) Color.White else FDColors.TextTertiary
                )
                if (!procesando) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = if (esPasoFinal) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = if (habilitadoAccion) Color.White else FDColors.TextTertiary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

/**
 * Panel derecho (34%): Resumen en vivo tranquilizador con comparativa Ahora -> Quedarán,
 * 3 filas interactivas que saltan directo al paso correspondiente y botón directo.
 */
@Composable
fun PanelResumenEnVivoEntrada(
    pasoActual: Int,
    totalPasos: Int = 4,
    producto: com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos,
    lenguaje: LenguajeProducto,
    stockActual: Double,
    cajasAgregadas: Double,
    resumenCantidadYUso: String,
    resumenVencimiento: String,
    resumenLote: String,
    resumenCosto: String,
    etiquetaGuardarDirecto: String,
    puedeAvanzarPaso: Boolean = true,
    puedeGuardar: Boolean,
    procesando: Boolean,
    onSaltarAPaso: (Int) -> Unit,
    onGuardarDirecto: () -> Unit
) {
    val stockResultante = stockActual + cajasAgregadas
    val (unidadesAhora, etiquetaUnidadAhora) = FormatoCantidadInventario.formatearResumenVisual(stockActual, producto)
    val (unidadesDespues, etiquetaUnidadDespues) = FormatoCantidadInventario.formatearResumenVisual(stockResultante, producto)

    Column(
        modifier = Modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = "Así quedará tu stock",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = FDColors.TextPrimary
            )

            // Comparativa Ahora -> Quedarán
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(EstiloApple.fondoPista)
                    .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(22.dp))
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ahora",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = unidadesAhora,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = if (unidadesAhora.length > 6) 20.sp else 30.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = etiquetaUnidadAhora,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoTarjeta)
                        .border(1.dp, EstiloApple.bordeTarjeta, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1.1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "Quedarán",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = unidadesDespues,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = if (unidadesDespues.length > 6) 20.sp else 30.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.verde,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = etiquetaUnidadDespues,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Lista limpia Inset Grouped (sin tarjetas separadas ni bordes de color)
            val filasResumen = buildList {
                add(Triple(1, "Cantidad", resumenCantidadYUso))
                add(Triple(2, "Vencimiento", resumenVencimiento))
                add(Triple(3, "Código de lote", resumenLote))
                if (totalPasos >= 4) {
                    add(Triple(4, "Costo total", resumenCosto))
                }
            }
            Surface(
                color = EstiloApple.fondoPista.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    filasResumen.forEachIndexed { idx, (pasoTarget, tit, valTxt) ->
                        val activo = pasoActual == pasoTarget
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (activo) EstiloApple.fondoTarjeta else Color.Transparent)
                                .clickable { onSaltarAPaso(pasoTarget) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (activo) EstiloApple.acento else EstiloApple.bordeTarjeta)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tit,
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                    color = FDColors.TextSecondary
                                )
                                Text(
                                    text = valTxt,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (idx < filasResumen.lastIndex) {
                            androidx.compose.material3.HorizontalDivider(
                                color = EstiloApple.bordeTarjeta,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(start = 31.dp)
                            )
                        }
                    }
                }
            }
        }

        // Botón único de acción en toda la pantalla
        val esPasoFinal = pasoActual >= totalPasos
        val habilitadoBoton = !procesando && if (esPasoFinal) puedeGuardar else puedeAvanzarPaso
        val colorBoton = when {
            procesando -> EstiloApple.acento.copy(alpha = 0.75f)
            habilitadoBoton -> EstiloApple.acento
            else -> EstiloApple.fondoPista
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(50))
                .background(colorBoton)
                .clickable(enabled = habilitadoBoton) {
                    if (esPasoFinal) {
                        onGuardarDirecto()
                    } else {
                        onSaltarAPaso(pasoActual + 1)
                    }
                }
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (procesando) {
                CargaApple(size = 18.dp, strokeWidth = 2.dp, color = Color.White)
                Spacer(Modifier.width(10.dp))
            } else {
                Icon(
                    imageVector = if (!esPasoFinal) Icons.AutoMirrored.Filled.ArrowForward else Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = if (habilitadoBoton) Color.White else FDColors.TextTertiary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = when {
                    procesando -> "Guardando..."
                    !esPasoFinal -> "Continuar"
                    puedeGuardar -> etiquetaGuardarDirecto
                    else -> "Completa los datos"
                },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (habilitadoBoton) Color.White else FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FilaResumenPaso(
    kicker: String,
    valor: String,
    icono: ImageVector,
    activo: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(if (activo) 15.dp else 18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (activo) EstiloApple.acento.copy(alpha = 0.10f)
                else EstiloApple.fondoPista
            )
            .border(
                width = 1.5.dp,
                color = if (activo) EstiloApple.acento.copy(alpha = 0.35f) else EstiloApple.bordeTarjeta,
                shape = shape
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (activo) EstiloApple.acento else EstiloApple.fondoTarjeta),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = if (activo) Color.White else FDColors.TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = kicker,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextSecondary
                )
                Text(
                    text = valor,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = FDColors.TextTertiary,
            modifier = Modifier.size(19.dp)
        )
    }
}

internal fun formatearFechaCorta(vencimientoMmAaaa: String): String {
    val partes = vencimientoMmAaaa.split("/")
    if (partes.size != 2) return vencimientoMmAaaa
    val mes = partes[0].toIntOrNull() ?: return vencimientoMmAaaa
    val anio = partes[1]
    val nombreMes = NOMBRES_MESES_CORTOS.getOrNull(mes - 1) ?: return vencimientoMmAaaa
    return "$nombreMes $anio"
}

private fun formatearNumeroSimple(valor: Double): String =
    if (valor % 1.0 == 0.0) valor.toLong().toString()
    else String.format(Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')

internal fun formatearBase(cajas: Double, lenguaje: LenguajeProducto): String {
    val totalBase = cajas * lenguaje.contenidoMaster
    val numero = formatearNumeroSimple(totalBase)
    val unidad = if (kotlin.math.abs(totalBase - 1.0) < 0.001) {
        lenguaje.unidadBase
    } else {
        FormatoCantidadInventario.pluralizarUnidad(lenguaje.unidadBase)
    }
    return "$numero ${unidad.lowercase()}"
}
