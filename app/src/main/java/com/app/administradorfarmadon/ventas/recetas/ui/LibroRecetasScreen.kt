package com.app.administradorfarmadon.ventas.recetas.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import com.app.administradorfarmadon.ventas.recetas.logica.LibroRecetasViewModel
import com.app.administradorfarmadon.ventas.recetas.logica.PuertaLibroRecetas
import com.app.administradorfarmadon.ventas.recetas.modelo.FiltroCustodiaReceta
import com.app.administradorfarmadon.ventas.recetas.modelo.RegistroRecetaMedica
import compose.icons.FeatherIcons
import compose.icons.feathericons.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Libro de Control de Recetas Médicas (DIGEMID): archivo cronológico de las
 * dispensaciones bajo receta asentadas desde el POS.
 *
 * Lenguaje Apple + M3E para tablet: cabecera con insignia, mes como píldora
 * de decisión, custodia en tres tarjetas táctiles y cada asiento como una
 * tarjeta legible de un toque (abre el detalle de auditoría). Sin tablas
 * densas ni elementos compitiendo en la misma fila.
 */
@Composable
fun LibroRecetasScreen(
    onVolver: () -> Unit = {},
    viewModel: LibroRecetasViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    val formatoFechaTabla = remember {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)
    }

    // El Libro guarda pacientes y médicos: solo lo ven las manos
    // responsables del archivo (dueño, encargado con dinero o farmacéutico
    // con Ventas asignado). El resto ni ve la tabla ni exporta.
    if (!PuertaLibroRecetas.puedeVerSesion()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EstiloApple.fondoAgrupado)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.widthIn(max = 480.dp)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(EstiloApple.purpura.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Lock,
                            contentDescription = null,
                            tint = EstiloApple.purpura,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = "Libro de Recetas",
                        style = EstiloApple.tituloSeccion.copy(fontWeight = FontWeight.Bold),
                        color = EstiloApple.textoTitulo
                    )
                    Text(
                        text = "Tu usuario no tiene permiso para verlo. Lo ven el dueño, quien opera dinero y el farmacéutico de la sede.",
                        style = EstiloApple.cuerpoPequeno.copy(color = EstiloApple.textoSecundario)
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onVolver,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EstiloApple.acento),
                        modifier = Modifier.height(46.dp)
                    ) {
                        Text(
                            text = "Volver",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    }
                }
            }
        }
        return
    }

    ProveedorTecladoVioraSiFalta(despejarTeclado = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EstiloApple.fondoAgrupado)
        ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 920.dp)
                    .fillMaxHeight()
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {

                // ── Tarjeta de controles: mes, custodia y exportación en una pieza ──
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                val controllerVioraRecetas = LocalVioraKeyboardController.current
                val focusManagerRecetas = LocalFocusManager.current
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FDTextField(
                        value = uiState.busqueda,
                        onValueChange = { viewModel.setBusqueda(it) },
                        placeholder = "Buscar por paciente, médico, receta o medicamento...",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        alListo = {
                            controllerVioraRecetas?.cerrar()
                            focusManagerRecetas.clearFocus(force = true)
                        },
                        mostrarLimpiar = true,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            IconButton(
                                onClick = { viewModel.irAMesAnterior() },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.ChevronLeft,
                                    contentDescription = "Mes anterior",
                                    tint = EstiloApple.textoTitulo,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = uiState.mesNombreFormateado,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = EstiloApple.textoTitulo,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { viewModel.irAMesSiguiente() },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.ChevronRight,
                                    contentDescription = "Mes siguiente",
                                    tint = EstiloApple.textoTitulo,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    if (!uiState.esMesActual) {
                        Surface(
                            onClick = { viewModel.irAHoy() },
                            shape = RoundedCornerShape(999.dp),
                            color = EstiloApple.acento
                        ) {
                            Text(
                                text = "Hoy",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                ),
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = { viewModel.exportarAExcel(context) },
                        shape = CircleShape,
                        color = EstiloApple.verde,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.Download,
                                contentDescription = "Exportar Excel",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Custodia como segmentado iOS: una sola pista, tres decisiones.
                SegmentadoCustodiaLibro(
                    totalMes = uiState.totalMes,
                    totalRetenidas = uiState.totalRetenidas,
                    totalALaVista = uiState.totalALaVista,
                    seleccionado = uiState.filtroCustodia,
                    onSeleccionar = { viewModel.setFiltroCustodia(it) }
                )
                    }
                }

                // ── Registros como tarjetas ──
                val registros = uiState.registrosFiltrados
                when {
                    uiState.cargando -> {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CargaApple(
                                color = EstiloApple.acento,
                                size = 36.dp
                            )
                        }
                    }
                    registros.isEmpty() -> {
                        EstadoVacioLibro(
                            titulo = if (uiState.busqueda.isNotBlank()) {
                                "Sin resultados para «${uiState.busqueda}»"
                            } else {
                                "No hay recetas en ${uiState.mesNombreFormateado}"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    else -> {
                        LazyColumn(
                            flingBehavior = com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave(),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = 8.dp)
                        ) {
                            items(registros, key = { it.id }, contentType = { "receta" }) { item ->
                                TarjetaRegistroReceta(
                                    item = item,
                                    formatoFecha = formatoFechaTabla,
                                    onClick = { viewModel.seleccionarRecetaParaDetalle(item) }
                                )
                            }
                        }
                    }
                }
            }

            }
            // Detalle como panel inspector lateral (patrón iPadOS): la lista
            // queda visible a la izquierda y el detalle se abre a la derecha.
            AnimatedVisibility(
                visible = uiState.recetaSeleccionada != null,
                enter = slideInHorizontally(tween(180)) { it } + fadeIn(tween(180)),
                exit = slideOutHorizontally(tween(160)) { it } + fadeOut(tween(140))
            ) {
                uiState.recetaSeleccionada?.let { receta ->
                    PanelDetalleRecetaApple(
                        receta = receta,
                        onDismiss = { viewModel.seleccionarRecetaParaDetalle(null) }
                    )
                }
            }
            }

            // ── AVISO DE NOTIFICACIÓN TOAST / SNACK ──
            uiState.mensajeAviso?.let { aviso ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EstiloApple.textoTitulo,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = aviso,
                            style = EstiloApple.auxiliar.copy(color = EstiloApple.fondoTarjeta, fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(Modifier.width(12.dp))
                        IconButton(
                            onClick = { viewModel.limpiarMensajeAviso() },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(FeatherIcons.X, contentDescription = "Cerrar", tint = EstiloApple.fondoTarjeta)
                        }
                    }
                }
            }
        }
    }
}

/** Segmentado iOS de custodia: una sola pista, tres decisiones de un toque. */
@Composable
private fun SegmentadoCustodiaLibro(
    totalMes: Int,
    totalRetenidas: Int,
    totalALaVista: Int,
    seleccionado: FiltroCustodiaReceta,
    onSeleccionar: (FiltroCustodiaReceta) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(EstiloApple.fondoPista)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SegmentoCustodiaLibro(
            etiqueta = "Todas",
            conteo = totalMes,
            seleccionado = seleccionado == FiltroCustodiaReceta.TODAS,
            modifier = Modifier.weight(1f),
            onClick = { onSeleccionar(FiltroCustodiaReceta.TODAS) }
        )
        SegmentoCustodiaLibro(
            etiqueta = "Retenidas",
            conteo = totalRetenidas,
            seleccionado = seleccionado == FiltroCustodiaReceta.RETENIDAS,
            modifier = Modifier.weight(1f),
            onClick = { onSeleccionar(FiltroCustodiaReceta.RETENIDAS) }
        )
        SegmentoCustodiaLibro(
            etiqueta = "A la vista",
            conteo = totalALaVista,
            seleccionado = seleccionado == FiltroCustodiaReceta.A_LA_VISTA,
            modifier = Modifier.weight(1f),
            onClick = { onSeleccionar(FiltroCustodiaReceta.A_LA_VISTA) }
        )
    }
}

@Composable
private fun SegmentoCustodiaLibro(
    etiqueta: String,
    conteo: Int,
    seleccionado: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (seleccionado) EstiloApple.fondoTarjeta else Color.Transparent,
        border = if (seleccionado) BorderStroke(0.5.dp, EstiloApple.bordeTarjeta) else null,
        modifier = modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = etiqueta,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (seleccionado) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                maxLines = 1
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "$conteo",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = if (seleccionado) EstiloApple.textoSecundario else EstiloApple.textoMuted
            )
        }
    }
}

/** Asiento del Libro como tarjeta legible de un toque. */
@Composable
private fun TarjetaRegistroReceta(
    item: RegistroRecetaMedica,
    formatoFecha: SimpleDateFormat,
    onClick: () -> Unit
) {
    val fechaTexto = remember(item.fechaMs) {
        if (item.fechaMs > 0) formatoFecha.format(Date(item.fechaMs)) else item.diaClave
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.productoNombre,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.textoTitulo,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.lotesTexto.ifBlank { item.presentacionNombre.ifBlank { "Presentación estándar" } },
                        style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = EstiloApple.fondoPista,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                ) {
                    Text(
                        text = if (item.esRetenida) "Retenida" else "A la vista",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoSecundario
                        ),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            HorizontalDivider(
                color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f),
                thickness = 0.5.dp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                InfoMiniReceta(
                    etiqueta = "PACIENTE",
                    valor = item.pacienteNombre.ifBlank { "Consumidor final" },
                    detalle = item.pacienteDocumento.takeIf { it.isNotBlank() }?.let { "Doc. $it" },
                    modifier = Modifier.weight(1f)
                )
                InfoMiniReceta(
                    etiqueta = "MÉDICO",
                    valor = item.medicoNombre.ifBlank { "No especificado" },
                    detalle = item.medicoColegiatura.takeIf { it.isNotBlank() }?.let { "CMP $it" },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = fechaTexto,
                    style = EstiloApple.auxiliar.copy(
                        color = EstiloApple.textoSecundario,
                        fontFeatureSettings = "tnum"
                    )
                )
                Text(
                    text = "· Receta ${item.numeroReceta.ifBlank { "S/N" }} · ${item.numeroVenta.ifBlank { "POS" }}",
                    style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.cajeroNombre.isNotBlank()) {
                    Text(
                        text = "Dispensó ${item.cajeroNombre}",
                        style = EstiloApple.auxiliar.copy(color = EstiloApple.textoMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Dato paciente/médico en dos líneas cortas, sin competir con el titular. */
@Composable
private fun InfoMiniReceta(
    etiqueta: String,
    valor: String,
    detalle: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = EstiloApple.textoMuted
            )
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
            color = EstiloApple.textoTitulo,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!detalle.isNullOrBlank()) {
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(
                    color = EstiloApple.textoSecundario,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Vacío sereno: solo texto claro y una sola línea de ayuda. */
@Composable
private fun EstadoVacioLibro(
    titulo: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 36.dp, vertical = 34.dp)
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.textoTitulo,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Text(
                    text = "Las recetas verificadas o registradas en caja se archivan automáticamente aquí.",
                    style = EstiloApple.cuerpoPequeno.copy(color = EstiloApple.textoSecundario),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
