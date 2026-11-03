package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.formatearCantidadDecimal

/**
 * Motivo predeterminado de salida por ajuste.
 */
data class MotivoSalidaItem(
    val tipo: String,
    val titulo: String,
    val descripcion: String,
    val icono: ImageVector
)

/**
 * Motivos de una salida física por ajuste.
 *
 * El "error de conteo" ya no es un motivo de salida: cuadrar el estante es su
 * propia tarea (Ajustar conteo), que decide sola si el ajuste resta o suma
 * (R25). Aquí solo se dan de baja unidades que la farmacia da por perdidas.
 */
private val MOTIVOS_SALIDA = listOf(
    MotivoSalidaItem(
        tipo = "MERMA",
        titulo = "Roto, dañado o vencido",
        descripcion = "Frasco quebrado, empaque dañado o medicina vencida para desecho",
        icono = Icons.Default.Warning
    ),
    MotivoSalidaItem(
        tipo = "PERDIDA",
        titulo = "Pérdida o extravío",
        descripcion = "No se encuentra físicamente en el anaquel de la farmacia",
        icono = Icons.Default.Search
    )
)

/**
 * Fases operativas para la salida física de stock (R25, R18).
 * Elimina la sobrecarga de scroll y evita confusiones cuando el producto tiene muchos lotes:
 * - SELECCIONAR_LOTE: Búsqueda y selección enfocada del lote de origen.
 * - OPERAR: Formulario despejado para motivo, detalle, cantidad y confirmación con el lote escogido.
 */
enum class PasoSalidaStock {
    SELECCIONAR_LOTE,
    OPERAR
}

/**
 * Componente dedicado y modular para Registrar Salida por merma o pérdida
 * (R25 Padre-Hijos). Cuadrar el estante ya no se hace aquí: el ajuste por
 * conteo tiene su propia tarea y su propia pantalla.
 *
 * Flujo:
 * 1. Primero se elige el lote en una vista enfocada con buscador y filtros.
 * 2. Al operar, el formulario sigue un solo recorrido vertical: lote, cantidad,
 *    motivo y observación. El balance de stock queda junto a la cantidad.
 * 3. En todo momento se permite cambiar de lote con un solo toque desde la tarjeta Hero.
 *
 * Blindaje entre terminales (R14/R26): la selección se conserva por la
 * identidad del lote (loteId o número), no por la lista ni por el objeto viejo.
 * Si otra terminal vende y baja el stock, la cantidad solo se ajusta cuando ya
 * no alcanza y se avisa; el paso actual y el error visible nunca se pierden.
 *
 * @param producto Ficha viva del producto.
 * @param loteInicial Lote preseleccionado al abrir la salida (nulo = FEFO decide).
 * @param procesando Verdadero mientras hay un guardado en vuelo.
 * @param mensajeError Causa real del último fallo de guardado.
 * @param reintentoDisponible Verdadero si reintentar con la misma identidad es seguro.
 * @param errorRequiereReabrir Verdadero si el fallo exige cerrar y volver a empezar.
 * @param onRegistrarSalida Confirma la salida con lote, cantidad, tipo y motivo.
 * @param onReintentar Repite el último intento con su misma identidad.
 * @param onCorregir Limpia el error para que la persona cambie los datos.
 * @param onCerrarRegistro Vuelve a la ficha (cierra el registro completo).
 * @param onAvisar Publica un aviso no bloqueante en el aviso único del workspace.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PanelSalidaStock(
    producto: MoldeProductos,
    loteInicial: LoteProducto? = null,
    procesando: Boolean,
    mensajeError: String?,
    reintentoDisponible: Boolean,
    errorRequiereReabrir: Boolean,
    onRegistrarSalida: (loteNumero: String, cantidad: Double, tipo: String, motivo: String) -> Unit,
    onReintentar: () -> Unit,
    onCorregir: () -> Unit,
    onCerrarRegistro: () -> Unit,
    onAvisar: (String) -> Unit,
    onConfigurarAccionGuardar: ((puedeGuardar: Boolean, onGuardar: () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val lotesConStock = remember(producto.lotes) {
        producto.lotes.values
            .filter { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }
            .sortedBy { FechaVencimientoHelper.diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE }
    }

    var busquedaLoteSalida by remember { mutableStateOf("") }
    var filtroSalida by remember { mutableStateOf("TODOS") }

    val conteoPorVencerSalida = remember(lotesConStock) {
        lotesConStock.count {
            val d = FechaVencimientoHelper.diasHastaVencer(it.vencimiento)
            d != null && d in 0..30
        }
    }
    val conteoVencidosSalida = remember(lotesConStock) {
        lotesConStock.count {
            val d = FechaVencimientoHelper.diasHastaVencer(it.vencimiento)
            d != null && d < 0
        }
    }

    val mostrarControlesBusqueda = lotesConStock.size >= 4

    val lotesFiltradosSalida = remember(lotesConStock, busquedaLoteSalida, filtroSalida, mostrarControlesBusqueda) {
        if (!mostrarControlesBusqueda) return@remember lotesConStock
        val q = busquedaLoteSalida.trim().lowercase()
        lotesConStock.filter { lote ->
            val dias = FechaVencimientoHelper.diasHastaVencer(lote.vencimiento)
            val coincideFiltro = when (filtroSalida) {
                "POR_VENCER" -> dias != null && dias in 0..30
                "VENCIDOS" -> dias != null && dias < 0
                else -> true
            }
            val coincideBusqueda = if (q.isBlank()) true else {
                lote.numero.lowercase().contains(q) ||
                lote.vencimiento.lowercase().contains(q)
            }
            coincideFiltro && coincideBusqueda
        }
    }

    val claveInicial = remember { loteInicial?.claveIdentidad.orEmpty() }
    val loteInicialVivo = lotesConStock.firstOrNull { it.claveIdentidad == claveInicial }
    val seleccionInicial = when {
        loteInicialVivo != null -> loteInicialVivo.claveIdentidad
        lotesConStock.size == 1 -> lotesConStock.first().claveIdentidad
        else -> null
    }

    var loteSeleccionadoClave by remember { mutableStateOf(seleccionInicial) }
    var pasoActual by remember {
        mutableStateOf(
            if (seleccionInicial != null) PasoSalidaStock.OPERAR else PasoSalidaStock.SELECCIONAR_LOTE
        )
    }

    var motivoSeleccionado by remember {
        mutableStateOf<MotivoSalidaItem?>(null)
    }

    var notasDetalle by remember { mutableStateOf("") }

    val loteSeleccionado = lotesConStock.firstOrNull { it.claveIdentidad == loteSeleccionadoClave }
    val disponibleLote = loteSeleccionado?.let { it.cantidad + it.cantidadBloqueada } ?: 0.0
    var cantidad by remember { mutableStateOf(0.0) }

    // La selección vive por identidad, no por la lista: si otra terminal mueve
    // el stock, el mismo lote sigue elegido. Si desaparece, se vuelve a elegir
    // con un aviso honesto en vez de operar con datos fantasma (R14/R26).
    val identidadesLotes = lotesConStock.map { it.claveIdentidad }
    LaunchedEffect(identidadesLotes) {
        if (loteSeleccionadoClave != null && identidadesLotes.none { it == loteSeleccionadoClave }) {
            loteSeleccionadoClave = null
            pasoActual = PasoSalidaStock.SELECCIONAR_LOTE
            onAvisar("El lote que elegiste ya no está disponible en el inventario. Elige otro.")
        }
    }

    // Si el stock del lote bajó (otra terminal vendió), la cantidad solo se
    // ajusta cuando ya no alcanza: mientras quepa, no se borra lo escrito.
    LaunchedEffect(loteSeleccionadoClave, disponibleLote) {
        if (loteSeleccionado != null && cantidad > disponibleLote + 0.0001) {
            cantidad = disponibleLote.coerceAtLeast(0.0)
            onAvisar(
                "El lote cambió: ahora hay ${formatearCantidadDecimal(disponibleLote)} " +
                    "${nombreEmpaqueSalida(producto)}. Ajustamos la cantidad a lo disponible."
            )
        }
    }

    val cantidadExcede = cantidad > disponibleLote + 0.0001
    val cantidadValida = cantidad > 0.0 && !cantidadExcede
    val saldoRestante = (disponibleLote - cantidad).coerceAtLeast(0.0)

    val notasValidas = notasDetalle.trim().isEmpty() || notasDetalle.trim().length >= 3
    val puedeGuardar = loteSeleccionado != null &&
        motivoSeleccionado != null &&
        cantidadValida &&
        notasValidas &&
        !procesando

    val ejecutarSalida: () -> Unit = {
        val lote = loteSeleccionado
        val mot = motivoSeleccionado
        if (lote != null && mot != null && puedeGuardar && !procesando) {
            val justificacion = if (notasDetalle.trim().isNotBlank()) {
                "${mot.titulo}: ${notasDetalle.trim()}"
            } else {
                "${mot.titulo} (${mot.descripcion})"
            }
            onRegistrarSalida(
                lote.numero.trim().uppercase(),
                cantidad,
                mot.tipo,
                justificacion
            )
        }
    }

    LaunchedEffect(puedeGuardar, procesando, cantidad, motivoSeleccionado, loteSeleccionado, pasoActual) {
        if (pasoActual == PasoSalidaStock.OPERAR) {
            onConfigurarAccionGuardar?.invoke(puedeGuardar && !procesando, ejecutarSalida)
        } else {
            onConfigurarAccionGuardar?.invoke(false, {})
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        mensajeError?.let { err ->
            AvisoErrorAjuste(
                mensaje = err,
                reintentoDisponible = reintentoDisponible,
                errorRequiereReabrir = errorRequiereReabrir,
                puedeElegirOtroLote = lotesConStock.size > 1,
                procesando = procesando,
                onReintentar = onReintentar,
                onCorregir = onCorregir,
                onElegirOtroLote = {
                    onCorregir()
                    pasoActual = PasoSalidaStock.SELECCIONAR_LOTE
                },
                onCerrar = onCerrarRegistro,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        if (lotesConStock.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Este producto no tiene existencias físicas activas en ningún lote para dar de baja.",
                            style = FDType.BodySmall,
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            AnimatedContent(
                targetState = pasoActual,
                transitionSpec = {
                    if (targetState == PasoSalidaStock.OPERAR) {
                        (slideInHorizontally(tween(180)) { width -> width / 3 } + fadeIn(tween(180)))
                            .togetherWith(slideOutHorizontally(tween(160)) { width -> -width / 3 } + fadeOut(tween(160)))
                    } else {
                        (slideInHorizontally(tween(180)) { width -> -width / 3 } + fadeIn(tween(180)))
                            .togetherWith(slideOutHorizontally(tween(160)) { width -> width / 3 } + fadeOut(tween(160)))
                    }
                },
                label = "transicionPasosSalida",
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) { paso ->
                when (paso) {
                    PasoSalidaStock.SELECCIONAR_LOTE -> {
                        VistaSeleccionLoteSalida(
                            lotesFiltrados = lotesFiltradosSalida,
                            totalLotesDisponibles = lotesConStock.size,
                            loteFefoSugerido = lotesConStock.firstOrNull(),
                            loteSeleccionadoActual = loteSeleccionado,
                            busqueda = busquedaLoteSalida,
                            mostrarControlesBusqueda = mostrarControlesBusqueda,
                            onBusquedaChange = { busquedaLoteSalida = it },
                            filtro = filtroSalida,
                            onFiltroChange = { filtroSalida = it },
                            conteoPorVencer = conteoPorVencerSalida,
                            conteoVencidos = conteoVencidosSalida,
                            producto = producto,
                            onLoteElegido = { lote ->
                                loteSeleccionadoClave = lote.claveIdentidad
                                cantidad = 0.0
                                pasoActual = PasoSalidaStock.OPERAR
                            },
                            onVolverAFormulario = if (loteSeleccionado != null) {
                                { pasoActual = PasoSalidaStock.OPERAR }
                            } else null,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    PasoSalidaStock.OPERAR -> {
                        val loteActual = loteSeleccionado
                        if (loteActual == null) {
                            // El lote desapareció en vivo: el aviso ya se publicó y
                            // el efecto devuelve al paso de elegir.
                            Box(Modifier.fillMaxSize())
                        } else {
                            VistaOperarSalida(
                                loteSeleccionado = loteActual,
                                producto = producto,
                                esFefo = loteActual.claveIdentidad == lotesConStock.firstOrNull()?.claveIdentidad,
                                puedeCambiarLote = lotesConStock.size > 1,
                                onCambiarLote = { pasoActual = PasoSalidaStock.SELECCIONAR_LOTE },
                                motivoSeleccionado = motivoSeleccionado,
                                onMotivoChange = { motivoSeleccionado = it },
                                cantidad = cantidad,
                                onCantidadChange = { cantidad = it },
                                disponibleLote = disponibleLote,
                                cantidadExcede = cantidadExcede,
                                cantidadValida = cantidadValida,
                                saldoRestante = saldoRestante,
                                notasDetalle = notasDetalle,
                                onNotasChange = { notasDetalle = it },
                                puedeGuardar = puedeGuardar,
                                procesando = procesando,
                                onConfirmarSalida = {
                                    val mot = motivoSeleccionado ?: return@VistaOperarSalida
                                    val justificacion = if (notasDetalle.trim().isNotBlank()) {
                                        "${mot.titulo}: ${notasDetalle.trim()}"
                                    } else {
                                        "${mot.titulo} (${mot.descripcion})"
                                    }
                                    onRegistrarSalida(
                                        loteActual.numero.trim().uppercase(),
                                        cantidad,
                                        mot.tipo,
                                        justificacion
                                    )
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Vista de Paso 1: elegir de qué lote sale la mercadería.
 *
 * Estilo iOS: buscador de iOS, filtros en píldoras y los lotes como filas de
 * una tarjeta agrupada (se elige tocando la fila, con visto bueno azul).
 *
 * @param lotesFiltrados Lotes que pasan el filtro actual.
 * @param totalLotesDisponibles Cuántos lotes hay con stock.
 * @param loteFefoSugerido Lote que el FEFO propone.
 * @param loteSeleccionadoActual Lote elegido en este momento.
 * @param busqueda Texto de búsqueda.
 * @param mostrarControlesBusqueda Indica si hay suficientes lotes para mostrar búsqueda y filtros.
 * @param onBusquedaChange Aviso con el texto nuevo.
 * @param filtro Filtro de salud vigente.
 * @param onFiltroChange Aviso con el filtro nuevo.
 * @param conteoPorVencer Lotes que vencen pronto.
 * @param conteoVencidos Lotes ya vencidos.
 * @param producto Ficha del producto (para saber la unidad).
 * @param onLoteElegido Aviso con el lote tocado.
 * @param onVolverAFormulario Acción de volver al formulario (si hay lote elegido).
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun VistaSeleccionLoteSalida(
    lotesFiltrados: List<LoteProducto>,
    totalLotesDisponibles: Int,
    loteFefoSugerido: LoteProducto?,
    loteSeleccionadoActual: LoteProducto?,
    busqueda: String,
    mostrarControlesBusqueda: Boolean,
    onBusquedaChange: (String) -> Unit,
    filtro: String,
    onFiltroChange: (String) -> Unit,
    conteoPorVencer: Int,
    conteoVencidos: Int,
    producto: MoldeProductos,
    onLoteElegido: (LoteProducto) -> Unit,
    onVolverAFormulario: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val empaqueNombre = nombreEmpaqueSalida(producto, "und")

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Encabezado: qué se hace aquí y cómo se vuelve
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "ELIGE DE QUÉ LOTE SALE",
                        style = EstiloApple.tituloGrupo
                    )
                    Text(
                        text = "De aquí saldrán las unidades. Si no eliges, se usa el que vence primero (FEFO).",
                        style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
                    )
                }
                if (onVolverAFormulario != null) {
                    Text(
                        text = "Volver",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            color = EstiloApple.acento,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onVolverAFormulario() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (mostrarControlesBusqueda) {
                // Buscador de iOS
                BuscadorLotesSalida(
                    busqueda = busqueda,
                    onBusquedaChange = onBusquedaChange,
                    modifier = Modifier.fillMaxWidth()
                )

                // Filtros en píldoras
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChipFiltroSalida(
                        titulo = "Todos",
                        conteo = totalLotesDisponibles,
                        activo = filtro == "TODOS",
                        onClick = { onFiltroChange("TODOS") },
                        colorActivo = EstiloApple.acento
                    )
                    if (conteoPorVencer > 0) {
                        ChipFiltroSalida(
                            titulo = "Por vencer",
                            conteo = conteoPorVencer,
                            activo = filtro == "POR_VENCER",
                            onClick = { onFiltroChange(if (filtro == "POR_VENCER") "TODOS" else "POR_VENCER") },
                            colorActivo = FDColors.Warning
                        )
                    }
                    if (conteoVencidos > 0) {
                        ChipFiltroSalida(
                            titulo = "Vencidos",
                            conteo = conteoVencidos,
                            activo = filtro == "VENCIDOS",
                            onClick = { onFiltroChange(if (filtro == "VENCIDOS") "TODOS" else "VENCIDOS") },
                            colorActivo = FDColors.Error
                        )
                    }
                }
            }

            if (lotesFiltrados.isEmpty()) {
                // Estado vacío de iOS: se explica y se ofrece el atajo para salir del filtro
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Text(
                            text = "No hay lotes con ese nombre o filtro",
                            style = EstiloApple.cuerpo.copy(color = FDColors.TextSecondary),
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            color = EstiloApple.acento,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    onBusquedaChange("")
                                    onFiltroChange("TODOS")
                                }
                                .bounceClick()
                        ) {
                            Text(
                                text = "Limpiar búsqueda y filtros",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            } else {
                // Lotes como filas de una tarjeta agrupada
                TarjetaGrupo {
                    Column {
                        lotesFiltrados.forEachIndexed { indice, lote ->
                            if (indice > 0) SeparadorFino()
                            val esSeleccionado = loteSeleccionadoActual?.numero == lote.numero
                            val esFefo = (lote == loteFefoSugerido)
                            val dias = FechaVencimientoHelper.diasHastaVencer(lote.vencimiento)
                            val textoVenc = when {
                                dias == null -> "Sin fecha de caducidad"
                                dias < 0 -> "Vencido hace ${-dias} días"
                                dias <= 30 -> "Vence en $dias días"
                                else -> "Vence ${lote.vencimiento}"
                            }
                            val colorVenc = when {
                                dias == null || dias > 30 -> FDColors.TextSecondary
                                dias <= 0 -> FDColors.Error
                                else -> FDColors.Warning
                            }
                            val costoUnitarioLote = remember(lote) { CostoRealLote.costoUnitario(lote) }
                            val textoCostoLote = if (costoUnitarioLote > 0.0) {
                                " · Costo: ${MonedaHelper.formatear(costoUnitarioLote)}"
                            } else if (lote.noValorizado) {
                                " · Sin costo comercial"
                            } else ""
                            val totalFisicoLote = lote.cantidad + lote.cantidadBloqueada
                            val textoStockItem = if (lote.cantidadBloqueada > 0.001) {
                                "${formatearCantidadDecimal(totalFisicoLote)} $empaqueNombre (${formatearCantidadDecimal(lote.cantidadBloqueada)} en cuarentena)"
                            } else {
                                "${formatearCantidadDecimal(lote.cantidad)} $empaqueNombre"
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (esSeleccionado) EstiloApple.acento.copy(alpha = 0.07f) else Color.Transparent
                                    )
                                    .clickable { onLoteElegido(lote) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Lote ${lote.numero.ifBlank { "Sin número" }}",
                                            style = EstiloApple.cuerpo.copy(
                                                fontWeight = if (esSeleccionado) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (esSeleccionado) EstiloApple.acento else FDColors.TextPrimary
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (esFefo) {
                                            InsigniaCapsula(texto = "FEFO", color = FDColors.Success)
                                        }
                                    }
                                    Text(
                                        text = "$textoVenc$textoCostoLote",
                                        style = EstiloApple.auxiliar.copy(color = colorVenc),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = textoStockItem,
                                        style = EstiloApple.auxiliar.copy(color = FDColors.TextTertiary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (esSeleccionado) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = EstiloApple.acento,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

/**
 * Cabecera limpia y compacta con datos clave del producto y píldora de stock del lote.
 */
@Composable
private fun EncabezadoProductoSalidaApple(
    nombre: String,
    descripcion: String,
    stockLote: Double,
    empaque: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.separador),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = nombre,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (descripcion.isNotBlank()) {
                    Text(
                        text = descripcion,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = EstiloApple.fondoCampo,
                modifier = Modifier.padding(start = 12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "STOCK LOTE",
                        style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = "${formatearCantidadDecimal(stockLote)} $empaque",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary
                    )
                }
            }
        }
    }
}

/**
 * Fila Inset Grouped para mostrar el lote seleccionado con opción de cambio rápido.
 */
@Composable
private fun FilaLoteSalidaApple(
    lote: LoteProducto,
    costoUnitario: Double,
    esFefo: Boolean,
    puedeCambiarLote: Boolean,
    onCambiarLote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dias = FechaVencimientoHelper.diasHastaVencer(lote.vencimiento)
    val textoVenc = when {
        dias == null -> "Sin fecha"
        dias < 0 -> "Vencido"
        dias <= 30 -> "Vence en $dias días"
        else -> "Vence ${lote.vencimiento}"
    }
    val colorVenc = when {
        dias == null || dias > 30 -> FDColors.TextSecondary
        dias <= 0 -> FDColors.Error
        else -> FDColors.Warning
    }
    val textoCosto = if (costoUnitario > 0.0) {
        " · Costo: ${MonedaHelper.formatear(costoUnitario)}"
    } else {
        " · Sin costo"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Lote ${lote.numero.ifBlank { "sin número" }}",
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (esFefo) {
                    Surface(
                        color = EstiloApple.verde.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.5.dp, EstiloApple.verde.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "✓ FEFO",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.verde,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                        )
                    }
                }
            }
            Text(
                text = "$textoVenc$textoCosto",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = colorVenc,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (puedeCambiarLote) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .toqueApple { onCambiarLote() }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Cambiar",
                    style = EstiloApple.cuerpo.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.acento
                    )
                )
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = "Cambiar lote",
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

/**
 * Selector de motivo de baja estilo Segmented Control iPadOS (R18).
 *
 * Ofrece acceso táctil inmediato a los motivos ("Roto o dañado", "Pérdida o extravío")
 * sin menús desplegables ni estados vacíos bloqueantes.
 */
@Composable
private fun FilaMotivoSalidaApple(
    motivoSeleccionado: MotivoSalidaItem?,
    onSeleccionar: (MotivoSalidaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = EstiloApple.fondoPista,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(2.5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            MOTIVOS_SALIDA.forEach { motivo ->
                val seleccionado = motivo.tipo == motivoSeleccionado?.tipo
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (seleccionado) EstiloApple.fondoTarjeta else Color.Transparent,
                    shadowElevation = if (seleccionado) 2.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable { onSeleccionar(motivo) }
                ) {
                    Text(
                        text = when (motivo.tipo) {
                            "MERMA" -> "Roto o dañado"
                            "PERDIDA" -> "Pérdida o extravío"
                            else -> motivo.titulo
                        },
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (seleccionado) FDColors.TextPrimary else FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

/**
 * Fila Inset Grouped para la cantidad a retirar con Stepper Apple y atajo rápido Todo.
 */
@Composable
private fun FilaCantidadSalidaApple(
    cantidad: Double,
    onCantidadChange: (Double) -> Unit,
    disponibleLote: Double,
    empaque: String,
    habilitado: Boolean,
    modifier: Modifier = Modifier
) {
    val cantStr = if (cantidad == 0.0) "0" else if (cantidad % 1.0 == 0.0) cantidad.toInt().toString() else cantidad.toString()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = "Cantidad a retirar",
                style = EstiloApple.cuerpo,
                color = FDColors.TextPrimary
            )
            Text(
                text = "En ${empaque.lowercase()} (máx. ${formatearCantidadDecimal(disponibleLote)} disp.)",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (disponibleLote > 1.0) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EstiloApple.fondoCampo,
                    border = BorderStroke(0.5.dp, EstiloApple.separador),
                    modifier = Modifier.toqueApple(enabled = habilitado && cantidad < disponibleLote) {
                        onCantidadChange(disponibleLote)
                    }
                ) {
                    Text(
                        text = "Todo (${formatearCantidadDecimal(disponibleLote)})",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (habilitado && cantidad < disponibleLote) EstiloApple.acento else FDColors.TextTertiary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                    )
                }
            }

            // Stepper Apple dividido [ − | 0 | + ]
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(EstiloApple.fondoCampo)
                    .border(0.5.dp, EstiloApple.separador, RoundedCornerShape(9.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Menos
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .toqueApple(enabled = habilitado && cantidad > 0.0) {
                            val nueva = (cantidad - 1.0).coerceAtLeast(0.0)
                            onCantidadChange(nueva)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "−",
                        style = EstiloApple.cuerpo.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = if (habilitado && cantidad > 0.0) EstiloApple.acento else FDColors.TextTertiary
                    )
                }

                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(20.dp)
                        .background(EstiloApple.separador)
                )

                BasicTextField(
                    value = cantStr,
                    onValueChange = { str ->
                        val limpio = str.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
                        val num = limpio.toDoubleOrNull() ?: 0.0
                        onCantidadChange(num.coerceIn(0.0, disponibleLote))
                    },
                    enabled = habilitado,
                    singleLine = true,
                    textStyle = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    modifier = Modifier.width(44.dp),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.Center) {
                            inner()
                        }
                    }
                )

                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(20.dp)
                        .background(EstiloApple.separador)
                )

                // Más
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .toqueApple(enabled = habilitado && cantidad < disponibleLote) {
                            val nueva = (cantidad + 1.0).coerceAtMost(disponibleLote)
                            onCantidadChange(nueva)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+",
                        style = EstiloApple.cuerpo.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = if (habilitado && cantidad < disponibleLote) EstiloApple.acento else FDColors.TextTertiary
                    )
                }
            }
        }
    }
}

/**
 * Fila Inset Grouped para la pérdida financiera estimada.
 */
@Composable
private fun FilaPerdidaEstimadaApple(
    costoUnitario: Double,
    perdidaTotal: Double,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = "Pérdida estimada",
                style = EstiloApple.cuerpo,
                color = FDColors.TextPrimary
            )
            Text(
                text = if (costoUnitario > 0.0) {
                    "Calculado a ${MonedaHelper.formatear(costoUnitario)} c/u"
                } else {
                    "Sin costo comercial asignado"
                },
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
        }

        Text(
            text = if (costoUnitario > 0.0 && perdidaTotal > 0.0) MonedaHelper.formatear(perdidaTotal) else "S/ 0.00",
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (costoUnitario > 0.0 && perdidaTotal > 0.0) EstiloApple.rojo else FDColors.TextTertiary
            )
        )
    }
}

/**
 * Sección de observación opcional colapsable (cero espacio por defecto).
 */
@Composable
private fun SeccionDetalleAdicionalSalidaApple(
    nota: String,
    onNotaChange: (String) -> Unit,
    abierta: Boolean,
    onToggleAbierta: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .toqueApple { onToggleAbierta() },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (nota.isBlank()) "+ Agregar nota o detalle de auditoría…" else "Nota: \"$nota\"",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (nota.isBlank()) EstiloApple.acento else FDColors.TextPrimary
            )
            Icon(
                imageVector = if (abierta) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (abierta) "Colapsar observación" else "Expandir observación",
                tint = EstiloApple.acento,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(
            visible = abierta,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CampoInsetApple(
                    valor = nota,
                    onValorChange = onNotaChange,
                    placeholder = "Ej.: Frasco roto al acomodar anaquel o blíster humedecido…",
                    icono = Icons.Outlined.EditNote
                )
                Text(
                    text = "Quedará registrado en el historial (Kardex) para que el inventario y las cuentas cuadren.",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = FDColors.TextTertiary,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
    }
}

/**
 * Tarjeta de previsualización de saldo de stock en este lote.
 */
@Composable
private fun TarjetaImpactoSalidaApple(
    disponibleLote: Double,
    cantidadRetirada: Double,
    saldoRestante: Double,
    numeroLote: String,
    empaque: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        color = EstiloApple.fondoCampo,
        border = BorderStroke(0.5.dp, EstiloApple.separador)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Stock en lote ${numeroLote.ifBlank { "actual" }}:",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = if (cantidadRetirada > 0.0) {
                        "De ${formatearCantidadDecimal(disponibleLote)} $empaque se retirarán ${formatearCantidadDecimal(cantidadRetirada)}"
                    } else {
                        "Disponible: ${formatearCantidadDecimal(disponibleLote)} $empaque (indica la cantidad)"
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }
            Text(
                text = if (cantidadRetirada > 0.0) {
                    "Quedarán ${formatearCantidadDecimal(saldoRestante)} $empaque"
                } else {
                    "${formatearCantidadDecimal(disponibleLote)} $empaque"
                },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (cantidadRetirada > 0.0 && saldoRestante <= 0.0) EstiloApple.rojo else if (cantidadRetirada > 0.0) EstiloApple.ambar else EstiloApple.acento
                )
            )
        }
    }
}

/**
 * Vista de Paso 2: formulario Apple iPadOS Form Sheet para operar la salida física de mercadería.
 */
@Composable
private fun VistaOperarSalida(
    loteSeleccionado: LoteProducto,
    producto: MoldeProductos,
    esFefo: Boolean,
    puedeCambiarLote: Boolean,
    onCambiarLote: () -> Unit,
    motivoSeleccionado: MotivoSalidaItem?,
    onMotivoChange: (MotivoSalidaItem) -> Unit,
    cantidad: Double,
    onCantidadChange: (Double) -> Unit,
    disponibleLote: Double,
    cantidadExcede: Boolean,
    cantidadValida: Boolean,
    saldoRestante: Double,
    notasDetalle: String,
    onNotasChange: (String) -> Unit,
    puedeGuardar: Boolean,
    procesando: Boolean,
    onConfirmarSalida: () -> Unit,
    modifier: Modifier = Modifier
) {
    var observacionAbierta by remember { mutableStateOf(false) }
    val empaqueSalida = nombreEmpaqueSalida(producto, "Unidades")
    val subtituloProducto = listOfNotNull(
        producto.categoriaNombre.ifBlank { null },
        producto.codigo.ifBlank { null }
    ).joinToString(" · ")
    val costoUnitarioLote = remember(loteSeleccionado) { CostoRealLote.costoUnitario(loteSeleccionado) }
    val perdidaTotal = remember(cantidad, costoUnitarioLote) {
        CostoRealLote.monto(cantidad, costoUnitarioLote)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // CABECERA COMPACTA DEL PRODUCTO
                EncabezadoProductoSalidaApple(
                    nombre = producto.nombre,
                    descripcion = subtituloProducto,
                    stockLote = disponibleLote,
                    empaque = empaqueSalida
                )

                // SECCIÓN 1: MOTIVO DE LA BAJA
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "MOTIVO DE LA BAJA",
                        style = EstiloApple.tituloGrupo
                    )
                    TarjetaGrupo {
                        FilaMotivoSalidaApple(
                            motivoSeleccionado = motivoSeleccionado,
                            onSeleccionar = onMotivoChange
                        )
                    }
                }

                // SECCIÓN 2: LOTE DE ORIGEN
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "LOTE DE ORIGEN",
                        style = EstiloApple.tituloGrupo
                    )
                    TarjetaGrupo {
                        FilaLoteSalidaApple(
                            lote = loteSeleccionado,
                            costoUnitario = costoUnitarioLote,
                            esFefo = esFefo,
                            puedeCambiarLote = puedeCambiarLote,
                            onCambiarLote = onCambiarLote
                        )
                    }
                }

                // SECCIÓN 3: CANTIDAD Y PÉRDIDA
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CANTIDAD Y PÉRDIDA",
                        style = EstiloApple.tituloGrupo
                    )
                    TarjetaGrupo {
                        FilaCantidadSalidaApple(
                            cantidad = cantidad,
                            onCantidadChange = onCantidadChange,
                            disponibleLote = disponibleLote,
                            empaque = empaqueSalida,
                            habilitado = !procesando
                        )

                        SeparadorFino()

                        FilaPerdidaEstimadaApple(
                            costoUnitario = costoUnitarioLote,
                            perdidaTotal = perdidaTotal
                        )
                    }
                }

                // SECCIÓN 4: DETALLE ADICIONAL (CERO ESPACIO POR DEFECTO)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "DETALLE ADICIONAL",
                        style = EstiloApple.tituloGrupo
                    )
                    TarjetaGrupo {
                        SeccionDetalleAdicionalSalidaApple(
                            nota = notasDetalle,
                            onNotaChange = onNotasChange,
                            abierta = observacionAbierta,
                            onToggleAbierta = { observacionAbierta = !observacionAbierta }
                        )
                    }
                }

                // SECCIÓN 5: PREVISUALIZACIÓN DE SALDO EN EL LOTE
                TarjetaImpactoSalidaApple(
                    disponibleLote = disponibleLote,
                    cantidadRetirada = cantidad,
                    saldoRestante = saldoRestante,
                    numeroLote = loteSeleccionado.numero,
                    empaque = empaqueSalida
                )

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

/**
 * Chip interactivo para filtrado rápido de lotes por estado de vencimiento en el flujo de salida (R18, R23).
 */
@Composable
private fun ChipFiltroSalida(
    titulo: String,
    conteo: Int,
    activo: Boolean,
    onClick: () -> Unit,
    colorActivo: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (activo) colorActivo.copy(alpha = 0.12f) else EstiloApple.fondoTarjeta,
        border = if (activo) null else BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (activo) colorActivo else FDColors.TextSecondary
            )
            Text(
                text = "$conteo",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (activo) colorActivo else FDColors.TextTertiary
                )
            )
        }
    }
}

/**
 * Buscador de lotes con la barra de búsqueda de iOS (pista gris redondeada).
 *
 * @param busqueda Texto actual.
 * @param onBusquedaChange Aviso con el texto nuevo.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun BuscadorLotesSalida(
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BuscadorApple(
        texto = busqueda,
        onTextoCambiado = onBusquedaChange,
        marcador = "Buscar por número de lote…",
        modifier = modifier
    )
}

/**
 * Aviso de error de guardado con salidas REALES (R3, R19).
 *
 * Un rechazo definitivo no ofrece Reintentar, porque repetiría el mismo
 * rechazo: ofrece corregir los datos, elegir otro lote o cerrar el registro.
 * Reintentar queda reservado para fallos de red o respuestas sin confirmar.
 *
 * @param mensaje Causa real en palabras simples.
 * @param reintentoDisponible Verdadero si reintentar con la misma identidad es seguro.
 * @param errorRequiereReabrir Verdadero si el fallo exige cerrar y volver a empezar.
 * @param puedeElegirOtroLote Verdadero si hay más de un lote con stock.
 * @param procesando Verdadero mientras hay un guardado en vuelo.
 * @param onReintentar Repite el intento con la misma identidad.
 * @param onCorregir Limpia el error para cambiar los datos.
 * @param onElegirOtroLote Limpia el error y vuelve al paso de elegir lote.
 * @param onCerrar Vuelve a la ficha.
 * @param modifier Modificador del contenedor.
 */
@Composable
internal fun AvisoErrorAjuste(
    mensaje: String,
    reintentoDisponible: Boolean,
    errorRequiereReabrir: Boolean,
    puedeElegirOtroLote: Boolean,
    procesando: Boolean,
    onReintentar: () -> Unit,
    onCorregir: () -> Unit,
    onElegirOtroLote: () -> Unit,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = FDColors.Error.copy(alpha = 0.1f),
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = FDColors.Error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = mensaje,
                    style = FDType.BodySmall.copy(color = FDColors.Error),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    reintentoDisponible -> BotonPastilla(
                        texto = "Reintentar",
                        onClick = onReintentar,
                        habilitado = !procesando,
                        destacado = true
                    )
                    errorRequiereReabrir -> BotonPastilla(
                        texto = "Cerrar",
                        onClick = onCerrar,
                        destacado = true
                    )
                    else -> {
                        BotonPastilla(
                            texto = "Corregir",
                            onClick = onCorregir,
                            destacado = true
                        )
                        if (puedeElegirOtroLote) {
                            BotonPastilla(
                                texto = "Elegir otro lote",
                                onClick = onElegirOtroLote
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Cantidad inicial de una salida: una unidad si alcanza, o todo lo disponible
 * cuando el lote tiene menos de una unidad física.
 *
 * @param disponible Total físico del lote (disponible + cuarentena).
 * @return Cantidad inicial válida y nunca mayor al stock real.
 */
internal fun cantidadInicialSalida(disponible: Double): Double =
    if (disponible >= 1.0) 1.0 else if (disponible > 0.0) disponible else 0.0

/**
 * Nombre del empaque para los textos de la salida, nunca vacío.
 *
 * @param producto Ficha del producto.
 * @param porDefecto Texto cuando el producto no trae empaque ni unidad base.
 * @return Empaque, unidad base o el texto por defecto.
 */
internal fun nombreEmpaqueSalida(producto: MoldeProductos, porDefecto: String = "unidades"): String =
    producto.empaque.ifBlank { producto.unidadBase }.ifBlank { porDefecto }
