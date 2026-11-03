package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.colorDeEstado
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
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
 * Barra de acciones superior con Espacio de Respeto (R22).
 *
 * El título del bloque vive en su propia fila y las tres tareas físicas
 * —Ajustar, Salir, Ingresar— en una fila de cápsulas que se acomoda sola
 * cuando el ancho no alcanza: ningún texto queda apretado ni cortado.
 *
 * @param totalLotes Lotes activos que se muestran en el contador.
 * @param puedeAjustar true si el rol puede cuadrar el conteo.
 * @param onAjustarStock Aviso para abrir el ajuste por conteo.
 * @param onRegistrarEntrada Aviso para abrir la entrada física.
 * @param onRegistrarSalida Aviso para abrir la salida por merma o pérdida.
 */
@Composable
internal fun BarraAccionesLotes(
    totalLotes: Int,
    puedeAjustar: Boolean,
    onAjustarStock: () -> Unit,
    onRegistrarEntrada: () -> Unit,
    onRegistrarSalida: () -> Unit
) {
    val colores = TokensFarmadon.colores
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Existencias por lote",
                style = EstiloApple.tituloGrupo,
                color = colores.textoPrincipal
            )
            InsigniaCapsula(
                texto = "$totalLotes ${if (totalLotes == 1) "lote activo" else "lotes activos"}",
                color = colores.textoSecundario
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (puedeAjustar) {
                BotonPastilla(
                    texto = "Ajustar stock",
                    onClick = onAjustarStock,
                    icono = Icons.AutoMirrored.Outlined.FactCheck
                )
            }
            BotonPastilla(
                texto = "Registrar salida",
                onClick = onRegistrarSalida,
                icono = Icons.Default.Remove
            )
            Button(
                onClick = onRegistrarEntrada,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EstiloApple.acento,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Ingresar stock",
                        style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.Bold, color = Color.White)
                    )
                }
            }
        }
    }
}

/**
 * Barra compacta y moderna para búsqueda en vivo y filtros de salud de lotes (R23, R18).
 *
 * Facilita encontrar e inspeccionar cualquier lote en segundos sin importar cuántos lotes
 * tenga el producto, eliminando el riesgo de confusiones o selecciones erróneas en farmacia.
 */
@Composable
internal fun BarraBusquedaYFiltrosLotes(
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    filtroSeleccionado: FiltroEstadoLote,
    onFiltroChange: (FiltroEstadoLote) -> Unit,
    conteos: ConteosSaludLotes,
    modifier: Modifier = Modifier
) {
    val colores = TokensFarmadon.colores
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Campo de búsqueda en vivo con barra de iOS (pista gris redondeada)
        BuscadorApple(
            texto = busqueda,
            onTextoCambiado = onBusquedaChange,
            marcador = "Buscar por lote o vencimiento…",
            modifier = Modifier.fillMaxWidth()
        )

        // Fila de chips de filtro por estado de salud
        Row(
            modifier = Modifier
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

                // Ocultar chips de estados con 0 elementos salvo TODOS y VIGENTES
                val mostrarChip = when (filtro) {
                    FiltroEstadoLote.TODOS, FiltroEstadoLote.VIGENTES -> true
                    else -> conteo > 0 || filtroSeleccionado == filtro
                }

                if (mostrarChip) {
                    val esActivo = filtroSeleccionado == filtro

                    // Píldora de iOS: totalmente redondeada; activa con el color
                    // del estado (fondo suave + texto del color), inactiva en
                    // blanco con borde de pelo.
                    val (colorBorde, colorFondo, colorTexto) = when {
                        esActivo -> when (filtro) {
                            FiltroEstadoLote.VIGENTES -> Triple(colores.estadoExito, colores.estadoExito.copy(alpha = 0.15f), colores.estadoExito)
                            FiltroEstadoLote.POR_VENCER -> Triple(colores.estadoAlerta, colores.estadoAlerta.copy(alpha = 0.15f), colores.estadoAlerta)
                            FiltroEstadoLote.VENCIDOS -> Triple(colores.estadoPeligro, colores.estadoPeligro.copy(alpha = 0.15f), colores.estadoPeligro)
                            FiltroEstadoLote.CUARENTENA -> Triple(colores.estadoAlerta, colores.estadoAlerta.copy(alpha = 0.15f), colores.estadoAlerta)
                            FiltroEstadoLote.AGOTADOS -> Triple(FDColors.TextSecondary, FDColors.TextSecondary.copy(alpha = 0.12f), FDColors.TextPrimary)
                            else -> Triple(EstiloApple.acento, EstiloApple.acento.copy(alpha = 0.12f), EstiloApple.acento)
                        }
                        filtro == FiltroEstadoLote.POR_VENCER && conteo > 0 -> Triple(colores.estadoAlerta.copy(alpha = 0.4f), Color.Transparent, colores.estadoAlerta)
                        filtro == FiltroEstadoLote.VENCIDOS && conteo > 0 -> Triple(colores.estadoPeligro.copy(alpha = 0.4f), Color.Transparent, colores.estadoPeligro)
                        filtro == FiltroEstadoLote.CUARENTENA && conteo > 0 -> Triple(colores.estadoAlerta.copy(alpha = 0.4f), Color.Transparent, colores.estadoAlerta)
                        else -> Triple(FDColors.Border, if (colores.esTemaClaro) colores.cardBase else FDColors.SurfaceElevated, colores.textoSecundario)
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                onFiltroChange(if (esActivo && filtro != FiltroEstadoLote.TODOS) FiltroEstadoLote.TODOS else filtro)
                            },
                        shape = RoundedCornerShape(50),
                        color = colorFondo,
                        border = if (esActivo) null else BorderStroke(0.5.dp, colorBorde)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = filtro.titulo,
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 13.sp,
                                    fontWeight = if (esActivo) FontWeight.SemiBold else FontWeight.Normal,
                                    color = colorTexto
                                )
                            )
                            Text(
                                text = "$conteo",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (esActivo) colorTexto else FDColors.TextTertiary
                                )
                            )
                        }
                    }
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
                principal = true,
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
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "LOTE Y DISPENSACIÓN",
            modifier = Modifier.weight(1.3f),
            style = EstiloApple.tituloColumna,
            textAlign = TextAlign.Start
        )
        Text(
            text = "CANTIDAD DISPONIBLE",
            modifier = Modifier.weight(1.1f),
            style = EstiloApple.tituloColumna,
            textAlign = TextAlign.Center
        )
        Text(
            text = "FECHA VENCIMIENTO",
            modifier = Modifier.weight(1.1f),
            style = EstiloApple.tituloColumna,
            textAlign = TextAlign.Center
        )
        Text(
            text = "TRAZABILIDAD Y FACTURA",
            modifier = Modifier.weight(1.4f),
            style = EstiloApple.tituloColumna,
            textAlign = TextAlign.Start
        )
        Text(
            text = "ESTADO",
            modifier = Modifier.weight(1.1f),
            style = EstiloApple.tituloColumna,
            textAlign = TextAlign.Center
        )
        Text(
            text = "GESTIÓN",
            modifier = Modifier.width(72.dp),
            style = EstiloApple.tituloColumna,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Fila de un lote individual en la tabla de existencias estilo Apple.
 *
 * Muestra la información de cada celda con tipografía nítida y espacio de respeto:
 * - Columna LOTE: Identificador del lote con indicador visual y estado FEFO de dispensación.
 * - Columna CANTIDAD: Unidades disponibles formateadas y unidades dispensadas.
 * - Columna VENCIMIENTO: Fecha de caducidad con aviso humanizado (meses/días restantes).
 * - Columna TRAZABILIDAD: Proveedor de compra, número de factura y fecha de recepción.
 * - Columna ESTADO: Badge semántico con la condición sanitaria del lote.
 * - Columna GESTIÓN: Botón 'Opciones' para abrir la gestión y auditoría en diálogo Apple.
 */
@Composable
internal fun FilaLoteItem(
    lote: LoteProducto,
    isAct: Boolean,
    isSeleccionado: Boolean,
    esPri: Boolean,
    tipoBadge: TipoEstadoFarmadon,
    textoEstado: String,
    p: MoldeProductos,
    onSeleccionarLote: () -> Unit,
    onGestionarLote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fondoFilaTarget = when {
        isSeleccionado -> EstiloApple.acento.copy(alpha = 0.08f)
        isAct -> FDColors.SuccessSubtle.copy(alpha = 0.35f)
        else -> Color.Transparent
    }
    val fondoFila by animateColorAsState(
        targetValue = fondoFilaTarget,
        animationSpec = tween(durationMillis = 250),
        label = "fondoFilaLote"
    )
    val bordeFila = if (isSeleccionado) BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.35f)) else null

    val (singular, plural) = resolverPerfilUnidad(p)
    val unidadTexto = if (lote.cantidad == 1.0) singular else plural

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .then(if (bordeFila != null) Modifier.border(bordeFila, RoundedCornerShape(8.dp)) else Modifier)
                .background(fondoFila)
                .clickable { onSeleccionarLote() }
                .padding(horizontal = 12.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Columna 1: LOTE Y DISPENSACIÓN
            Box(
                modifier = Modifier.weight(1.3f),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isAct) EstiloApple.verde else FDColors.TextDisabled)
                    )
                    Column {
                        Text(
                            text = lote.numero.ifBlank { "Sin número" }.uppercase(),
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isAct) (if (esPri) "Principal asignado" else "1° En dispensación (FEFO)") else "En reserva",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isAct) EstiloApple.verde else FDColors.TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Columna 2: CANTIDAD DISPONIBLE
            Box(
                modifier = Modifier.weight(1.1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${formatearCantidadLote(lote.cantidad)} $unidadTexto",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (lote.ventasRegistradas > 0.001) {
                        Text(
                            text = "${formatearCantidadLote(lote.ventasRegistradas)} disp.",
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }

            // Columna 3: FECHA VENCIMIENTO
            Box(
                modifier = Modifier.weight(1.1f),
                contentAlignment = Alignment.Center
            ) {
                val dias = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = lote.vencimiento.ifBlank { "Sin fecha" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val d = dias
                    if (d != null) {
                        val textoDias = when {
                            d < 0 -> "Vencido"
                            d == 0 -> "Vence hoy"
                            d <= 30 -> "Vence en $d d"
                            else -> "Vence en ${d / 30} m"
                        }
                        Text(
                            text = textoDias,
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                            color = when {
                                d < 0 -> EstiloApple.rojo
                                d <= 30 -> EstiloApple.ambar
                                else -> EstiloApple.verde
                            }
                        )
                    }
                }
            }

            // Columna 4: TRAZABILIDAD Y FACTURA
            Box(
                modifier = Modifier.weight(1.4f),
                contentAlignment = Alignment.CenterStart
            ) {
                val prov = lote.proveedorNombre.trim().ifBlank { "Sin proveedor" }
                val fac = lote.nroFactura.trim().ifBlank { "S/F" }
                Column {
                    Text(
                        text = "Prov: $prov",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val fechaLote = lote.fecha.trim().ifBlank { lote.createdAt.trim() }.take(10)
                    Text(
                        text = if (fechaLote.isNotBlank()) "Fac: $fac · $fechaLote" else "Fac: $fac",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Columna 5: ESTADO
            Box(
                modifier = Modifier.weight(1.1f),
                contentAlignment = Alignment.Center
            ) {
                if (isAct) {
                    InsigniaCapsula(
                        texto = "Activo (FEFO)",
                        color = EstiloApple.verde
                    )
                } else {
                    InsigniaCapsula(
                        texto = textoEstado,
                        color = colorDeEstado(tipoBadge)
                    )
                }
            }

            // Columna 6: GESTIÓN
            Box(
                modifier = Modifier.width(72.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = EstiloApple.fondoPista,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .bounceClick()
                        .clickable { onGestionarLote() }
                ) {
                    Text(
                        text = "Opciones",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.acento
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)
    }
}
