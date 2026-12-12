package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.colorDeEstado
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Opciones de filtrado rápido para el inventario de lotes del producto (SSOT Padre-Hijos).
 */
internal enum class FiltroEstadoLote(val titulo: String) {
    TODOS("Todos"),
    VIGENTES("Vigentes"),
    POR_VENCER("Por vencer"),
    VENCIDOS("Vencidos"),
    CUARENTENA("Cuarentena"),
    AGOTADOS("Agotados")
}

/**
 * Conteos reactivos para los badges de salud de lotes en la barra de filtros.
 */
internal data class ConteosSaludLotes(
    val todos: Int,
    val vigentes: Int,
    val porVencer: Int,
    val vencidos: Int,
    val cuarentena: Int,
    val agotados: Int
)

/**
 * Barra superior de la pestaña: buscador y «Ingresar stock» en una sola fila.
 *
 * El buscador solo aparece cuando la lista es larga (o ya hay una búsqueda
 * escrita): con pocos lotes no ocupa espacio ni compite con la acción
 * principal. Ajustar y sacar viven en cada lote, donde la persona ya tiene
 * el contexto de lo que está moviendo.
 *
 * @param busqueda Texto de búsqueda vigente.
 * @param onBusquedaChange Aviso al escribir en el buscador.
 * @param mostrarBuscador true si la lista justifica el campo de búsqueda.
 * @param onRegistrarEntrada Aviso para abrir la entrada física.
 */
@Composable
internal fun BarraAccionesLotes(
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    mostrarBuscador: Boolean,
    onRegistrarEntrada: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (mostrarBuscador) {
            BuscadorApple(
                texto = busqueda,
                onTextoCambiado = onBusquedaChange,
                marcador = "Buscar por lote o vencimiento…",
                modifier = Modifier.weight(1f)
            )
        } else {
            Box(Modifier.weight(1f))
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = EstiloApple.acento,
            modifier = Modifier.clickable { onRegistrarEntrada() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Ingresar stock",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
            }
        }
    }
}

/**
 * Fila de filtros por estado de salud de los lotes (R23, R18).
 *
 * Todos los chips comparten el mismo estilo neutro: solo el elegido recibe el
 * acento. El color no compite con las insignias de estado de la tabla y la
 * persona lee una sola jerarquía visual.
 */
@Composable
internal fun BarraFiltrosLotes(
    filtroSeleccionado: FiltroEstadoLote,
    onFiltroChange: (FiltroEstadoLote) -> Unit,
    conteos: ConteosSaludLotes,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FiltroEstadoLote.entries.forEach { filtro ->
            val conteo = when (filtro) {
                FiltroEstadoLote.TODOS -> conteos.todos
                FiltroEstadoLote.VIGENTES -> conteos.vigentes
                FiltroEstadoLote.POR_VENCER -> conteos.porVencer
                FiltroEstadoLote.VENCIDOS -> conteos.vencidos
                FiltroEstadoLote.CUARENTENA -> conteos.cuarentena
                FiltroEstadoLote.AGOTADOS -> conteos.agotados
            }

            // Ocultar chips de estados con 0 elementos salvo TODOS. Si un filtro
            // está elegido, se conserva para que la persona pueda volver a TODOS.
            val mostrarChip = when (filtro) {
                FiltroEstadoLote.TODOS -> true
                else -> conteo > 0 || filtroSeleccionado == filtro
            }

            if (mostrarChip) {
                val esActivo = filtroSeleccionado == filtro
                val colorTexto = if (esActivo) Color.White else EstiloApple.textoTitulo
                val colorFondo = if (esActivo) EstiloApple.acento else EstiloApple.fondoPista

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colorFondo)
                        .clickable {
                            onFiltroChange(
                                if (esActivo && filtro != FiltroEstadoLote.TODOS) {
                                    FiltroEstadoLote.TODOS
                                } else {
                                    filtro
                                }
                            )
                        }
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = filtro.titulo,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (esActivo) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = colorTexto,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Estado visual cuando la búsqueda o filtro de lotes no arroja resultados (R18, R14).
 */
@Composable
internal fun VacioFiltradoLotes(
    busqueda: String,
    filtro: FiltroEstadoLote,
    onLimpiar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth().padding(vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(EstiloApple.fondoPista, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(24.dp)
                )
            }
            val motivoTexto = when {
                busqueda.isNotBlank() && filtro != FiltroEstadoLote.TODOS ->
                    "No hay lotes con número o fecha '$busqueda' en la categoría '${filtro.titulo}'."
                busqueda.isNotBlank() ->
                    "No se encontraron lotes que coincidan con '$busqueda'."
                else ->
                    "No hay lotes en la categoría '${filtro.titulo}'."
            }
            Text(
                text = motivoTexto,
                style = EstiloApple.cuerpo.copy(color = FDColors.TextSecondary),
                textAlign = TextAlign.Center
            )
            BotonPastilla(
                texto = "Limpiar búsqueda y filtros",
                onClick = onLimpiar,
                principal = false,
                modifier = Modifier.bounceClick()
            )
        }
    }
}

/**
 * Cabecera de la tabla de lotes con columnas simétricas y centradas.
 *
 * Cada columna (LOTE, CANTIDAD, VENCIMIENTO, ESTADO) está centrada horizontalmente
 * con respecto a las celdas de datos, reservando al final el espacio exacto para la flecha de navegación.
 */
@Composable
internal fun CabeceraTablaLotes(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "LOTE",
            modifier = Modifier.weight(1.4f),
            style = EstiloApple.tituloColumna,
            textAlign = TextAlign.Start
        )
        Text(
            text = "DISPONIBLE",
            modifier = Modifier.weight(1.2f),
            style = EstiloApple.tituloColumna,
            textAlign = TextAlign.Center
        )
        Text(
            text = "VENCE",
            modifier = Modifier.weight(1.2f),
            style = EstiloApple.tituloColumna,
            textAlign = TextAlign.Center
        )
        Text(
            text = "ESTADO",
            modifier = Modifier.weight(1.0f),
            style = EstiloApple.tituloColumna,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.width(28.dp))
    }
}

/**
 * Fila de un lote individual en la tabla de existencias estilo Apple.
 *
 * La fila dice lo que una persona necesita para decidir en mostrador y nada más:
 * - Columna LOTE: identificador del lote con su papel en la dispensación (FEFO).
 * - Columna DISPONIBLE: existencia real expresada en presentaciones físicas.
 * - Columna VENCE: fecha de caducidad con el aviso humanizado de tiempo restante.
 * - Columna ESTADO: insignia sanitaria del lote.
 *
 * La trazabilidad (proveedor, factura, recepción) y las acciones viven en el
 * inspector que se abre al tocar la fila; por eso la fila no repite esa
 * información ni ofrece un botón "Opciones" que haga lo mismo dos veces.
 */
@Composable
internal fun FilaLoteItem(
    lote: LoteProducto,
    isAct: Boolean,
    isSeleccionado: Boolean,
    esPri: Boolean,
    esVendible: Boolean,
    motivoNoVendible: String?,
    tipoBadge: TipoEstadoFarmadon,
    textoEstado: String,
    p: MoldeProductos,
    onSeleccionarLote: () -> Unit,
    modifier: Modifier = Modifier
) {
    // El lote que sale primero se distingue con la bolita verde y su subtítulo.
    // No se pinta toda la fila de verde: el color fuerte se reserva para la
    // selección activa del inspector.
    // La selección se pinta al instante: una fila no necesita una animación
    // propia cuando la lista puede crecer y se recorre con el dedo (R34).
    val fondoFila = when {
        isSeleccionado -> EstiloApple.acento.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    val bordeFila = if (isSeleccionado) BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.35f)) else null

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .then(if (bordeFila != null) Modifier.border(bordeFila, RoundedCornerShape(8.dp)) else Modifier)
                .background(fondoFila)
                .clickable { onSeleccionarLote() }
                .padding(horizontal = 14.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Columna 1: LOTE
            Box(
                modifier = Modifier.weight(1.4f),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isAct) EstiloApple.verde else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (isAct) EstiloApple.verde else FDColors.TextDisabled.copy(alpha = 0.55f),
                                shape = CircleShape
                            )
                    )
                    // El nombre y su papel en la caja se leen como una sola
                    // celda de dos líneas: menos nodos que medir por fila,
                    // misma verdad para la persona (R31/R34).
                    val esSobranteSinCosto = esVendible &&
                        lote.origen.equals("SOBRANTE", ignoreCase = true) &&
                        com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote.costoUnitario(lote) <= 0.0
                    val subtitulo = when {
                        isAct -> "Sale primero"
                        !esVendible && motivoNoVendible == VendibilidadLote.MOTIVO_RETIRADO -> "Retirado"
                        !esVendible && (motivoNoVendible == VendibilidadLote.MOTIVO_MUESTRA ||
                            motivoNoVendible == VendibilidadLote.MOTIVO_SIN_COSTO) -> motivoNoVendible
                        !esVendible -> "No se vende"
                        esSobranteSinCosto -> "Sobrante · costo por definir"
                        else -> ""
                    }
                    val colorSubtitulo = when {
                        isAct -> EstiloApple.verde
                        !esVendible && motivoNoVendible == VendibilidadLote.MOTIVO_RETIRADO -> EstiloApple.rojo
                        !esVendible -> EstiloApple.ambar
                        else -> FDColors.TextSecondary
                    }
                    if (subtitulo.isBlank()) {
                        Text(
                            text = lote.numero.ifBlank { "Sin número" }.uppercase(),
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = FDColors.TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FDColors.TextPrimary
                                    )
                                ) {
                                    append(lote.numero.ifBlank { "Sin número" }.uppercase())
                                }
                                appendLine()
                                withStyle(
                                    SpanStyle(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colorSubtitulo
                                    )
                                ) {
                                    append(subtitulo)
                                }
                            },
                            style = EstiloApple.cuerpoPequeno.copy(lineHeight = 20.sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Columna 2: DISPONIBLE
            Box(
                modifier = Modifier.weight(1.2f),
                contentAlignment = Alignment.Center
            ) {
                val disponible = FormatoCantidadInventario.formatear(lote.cantidad, p)
                val tieneCuarentena = lote.cantidadBloqueada > 0.001
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = FDColors.TextPrimary
                            )
                        ) {
                            append(disponible)
                        }
                        // La cuarentena no se esconde dentro del inspector: la
                        // fila dice cuántas unidades están retenidas (R33).
                        if (tieneCuarentena) {
                            appendLine()
                            withStyle(
                                SpanStyle(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = EstiloApple.ambar
                                )
                            ) {
                                append("+")
                                append(FormatoCantidadInventario.formatear(lote.cantidadBloqueada, p))
                                append(" en cuarentena")
                            }
                        }
                    },
                    style = EstiloApple.cuerpo.copy(lineHeight = 18.sp),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Columna 3: VENCE
            Box(
                modifier = Modifier.weight(1.2f),
                contentAlignment = Alignment.Center
            ) {
                val dias = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
                val textoDias = when {
                    dias == null -> null
                    dias < 0 -> "Vencido"
                    dias == 0 -> "Vence hoy"
                    dias in 1..30 -> "Quedan $dias días"
                    else -> null
                }
                val colorDias = when {
                    dias == null -> FDColors.TextSecondary
                    dias < 0 -> EstiloApple.rojo
                    dias == 0 -> EstiloApple.rojo
                    dias in 1..30 -> EstiloApple.ambar
                    else -> FDColors.TextSecondary
                }
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = FDColors.TextPrimary
                            )
                        ) {
                            append(lote.vencimiento.ifBlank { "Sin fecha" })
                        }
                        if (textoDias != null) {
                            appendLine()
                            withStyle(
                                SpanStyle(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = colorDias
                                )
                            ) {
                                append(textoDias)
                            }
                        }
                    },
                    style = EstiloApple.cuerpoPequeno.copy(lineHeight = 19.sp),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Columna 4: ESTADO como palabra con punto: sin pastilla de color.
            Box(
                modifier = Modifier.weight(1.0f),
                contentAlignment = Alignment.Center
            ) {
                com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.EnterpriseStatusPill(
                    text = textoEstado,
                    color = colorDeEstado(tipoBadge)
                )
            }

            // Acceso al inspector del lote: toda la fila es tocable.
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = FDColors.TextDisabled,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(20.dp)
            )
        }
        HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)
    }
}
