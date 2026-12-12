package com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronDown
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DisponibilidadStockPos
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.ProximoVencimientoPos
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.calcularEstadoVentaPresentacionBuscador
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.esMedicamentoDeProducto
import com.app.administradorfarmadon.ventas.nuevaventa.logica.AlertaItemProducto
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.GloboAlertaFlotante
import java.util.Locale

/**
 * Fila de resultados del buscador del POS.
 *
 * Un producto con una sola presentación vendible es una [FilaResultadoBuscador.Directa]
 * (idéntica a la fila de siempre); con dos o más se muestra un [FilaResultadoBuscador.Grupo]:
 * una sola fila padre que expande sus presentaciones en línea, sin filas sueltas repetidas.
 */
sealed interface FilaResultadoBuscador {
    /** Clave estable para el key del LazyColumn. */
    val claveLazy: String

    data class Directa(
        val producto: MoldeProductos,
        val presentacion: PresentacionProducto
    ) : FilaResultadoBuscador {
        override val claveLazy: String get() = "${producto.indice}_${presentacion.presentacionId}"
    }

    data class Grupo(
        val producto: MoldeProductos,
        val presentaciones: List<PresentacionProducto>
    ) : FilaResultadoBuscador {
        override val claveLazy: String get() = "grupo_${producto.indice}"
    }
}

/**
 * Fila padre de un producto con varias presentaciones vendibles.
 *
 * Contrato aprobado con BRIXO: el selector nace del producto único (no hay filas
 * sueltas repetidas), la expansión ocurre en línea (sin modal) y ninguna presentación
 * llega pre-seleccionada; la hija debe elegirse conscientemente. El escáner y el
 * Enter con resultado único siguen agregando directo, sin pasar por aquí.
 */
@Composable
fun GrupoProductoBusqueda(
    producto: MoldeProductos,
    presentaciones: List<PresentacionProducto>,
    simboloMoneda: String,
    carrito: List<ItemVenta>,
    alertaBuscador: AlertaItemProducto?,
    onSumar: (MoldeProductos, PresentacionProducto) -> Unit,
    onBloqueoClick: (String, MoldeProductos, PresentacionProducto) -> Unit,
    onVerEquivalentes: (() -> Unit)? = null,
    onAnotarFaltante: (() -> Unit)? = null,
    anotandoFaltante: Boolean = false,
    onDescartarAlerta: () -> Unit
) {
    // Estado efímero de interacción (skill 07): vive en el componente, no en el UiState.
    var expandido by rememberSaveable { mutableStateOf(false) }
    val giroChevron by animateFloatAsState(
        targetValue = if (expandido) 180f else 0f,
        animationSpec = tween(160),
        label = "giroChevronGrupo"
    )

    // Contrato de mostrador (BRIXO): el padre muestra SOLO el nombre del
    // producto — sin precio «Desde…». Cada precio se ve al abrir el grupo, en
    // su presentación. Un producto con UNA sola presentación ni siquiera es
    // grupo: es fila directa y ahí el precio sí va directo. El aviso de
    // «Sin stock» vive aquí mismo: si ninguna presentación tiene
    // existencias, se dice sin necesidad de expandir.
    val conStock = remember(producto, presentaciones) {
        presentaciones.filter {
            DisponibilidadStockPos.calcularStockMaximoPresentacion(producto, it.presentacionId) > 0
        }
    }
    val sinStockTotal = presentaciones.isNotEmpty() && conStock.isEmpty()
    val esMedicamento = remember(producto) { esMedicamentoDeProducto(producto) }
    val infoVencimiento = remember(producto, sinStockTotal) {
        if (!sinStockTotal) ProximoVencimientoPos.resolver(producto) else null
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandido = !expandido }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = EstiloApple.fondoPista,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (esMedicamento) Icons.Default.Medication else Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = EstiloApple.grafito,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = producto.nombre,
                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                        color = if (sinStockTotal) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (sinStockTotal) {
                        Surface(
                            shape = CircleShape,
                            color = EstiloApple.rojo.copy(alpha = 0.10f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(EstiloApple.rojo, CircleShape)
                                )
                                Text(
                                    text = "Sin stock",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EstiloApple.rojo
                                    )
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = EstiloApple.fondoPista,
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Text(
                                    text = "${presentaciones.size} presentaciones",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EstiloApple.textoSecundario
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (infoVencimiento != null) {
                                Text(
                                    text = "·",
                                    style = EstiloApple.cuerpo.copy(fontSize = 12.sp),
                                    color = EstiloApple.textoMuted
                                )
                                TextoProximoVencimientoPos(texto = infoVencimiento.etiquetaCorta())
                            }
                        }
                    }
                    if (onVerEquivalentes != null || (sinStockTotal && onAnotarFaltante != null)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (onVerEquivalentes != null) {
                                EnlaceEquivalentesPos(onClick = onVerEquivalentes)
                            }
                            if (sinStockTotal && onAnotarFaltante != null) {
                                if (onVerEquivalentes != null) {
                                    Text(
                                        text = "·",
                                        style = EstiloApple.cuerpo.copy(fontSize = 12.sp),
                                        color = EstiloApple.textoMuted
                                    )
                                }
                                EnlaceAnotarFaltantePos(
                                    onClick = onAnotarFaltante,
                                    anotando = anotandoFaltante
                                )
                            }
                        }
                    }
                }

                Icon(
                    imageVector = FeatherIcons.ChevronDown,
                    contentDescription = null,
                    tint = EstiloApple.textoSecundario,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = giroChevron }
                )
            }

            AnimatedVisibility(
                visible = expandido,
                enter = expandVertically(tween(160)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(160))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EstiloApple.fondoPista.copy(alpha = 0.35f))
                ) {
                // Hilo continuo de la familia: une los nodos de cada presentación.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 27.dp, top = 34.dp, bottom = 34.dp)
                        .width(2.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(EstiloApple.textoMuted)
                )
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    presentaciones.forEachIndexed { indiceHija, presentacion ->
                        if (indiceHija > 0) {
                            HorizontalDivider(
                                color = EstiloApple.bordeTarjeta,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(start = 54.dp)
                            )
                        }
                        val alertaHija = alertaBuscador?.takeIf {
                            it.productoId == producto.indice && it.presentacionId == presentacion.presentacionId
                        }
                        key(presentacion.presentacionId) {
                            FilaHijaPresentacion(
                                producto = producto,
                                presentacion = presentacion,
                                simboloMoneda = simboloMoneda,
                                carrito = carrito,
                                alertaFlotante = alertaHija?.mensaje,
                                alertaTimestamp = alertaHija?.timestamp ?: 0L,
                                onSumar = { onSumar(producto, presentacion) },
                                onBloqueoClick = { motivo -> onBloqueoClick(motivo, producto, presentacion) },
                                onDismissAlerta = onDescartarAlerta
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
 * Fila hija de una presentación dentro del grupo expandido: mismas reglas de
 * venta y bloqueo que la fila directa (fuente única en el estado derivado),
 * con identidad compacta porque el nombre del producto ya lo muestra el padre.
 */
@Composable
private fun FilaHijaPresentacion(
    producto: MoldeProductos,
    presentacion: PresentacionProducto,
    simboloMoneda: String,
    carrito: List<ItemVenta>,
    alertaFlotante: String?,
    alertaTimestamp: Long,
    onSumar: () -> Unit,
    onBloqueoClick: (String) -> Unit,
    onDismissAlerta: () -> Unit
) {
    val estado = remember(producto, presentacion, carrito, simboloMoneda) {
        calcularEstadoVentaPresentacionBuscador(producto, presentacion, carrito, simboloMoneda)
    }
    val habilitadoParaAgregar = estado.habilitadoParaAgregar
    val subtituloHija = listOf(
        producto.laboratorio.trim(),
        producto.categoriaNombre.trim()
    ).filter { it.isNotBlank() }.joinToString(" · ")

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (habilitadoParaAgregar) 1f else 0.55f)
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    if (habilitadoParaAgregar) {
                        if (estado.puedeSumar) {
                            onSumar()
                        } else {
                            onBloqueoClick("Solo quedan ${estado.stockMaximo} ${presentacion.nombre} disponibles en inventario.")
                        }
                    } else {
                        onBloqueoClick(estado.mensajeBloqueo ?: "No disponible para la venta")
                    }
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Nodo sobre el hilo continuo del grupo: sin icono repetido, la
            // línea detrás une las filas y el punto marca ESTA presentación
            // (el padre ya presenta al producto).
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.grafito)
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = presentacion.nombre,
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                    color = EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtituloHija.isNotBlank()) {
                    Text(
                        text = subtituloHija,
                        style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp),
                        color = EstiloApple.textoSecundario,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (UxPrefs.mostrarStockBuscador) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(colorNivelStockResultado(estado.nivelStock), CircleShape)
                        )
                        Text(
                            text = estado.stockTexto,
                            style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            color = EstiloApple.textoSecundario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", presentacion.precioventa)}",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        color = if (habilitadoParaAgregar) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                        fontWeight = FontWeight.Black
                    ),
                    maxLines = 1
                )
                AccionVentaPresentacionBuscador(
                    estado = estado,
                    nombrePresentacion = presentacion.nombre,
                    onSumar = onSumar,
                    onBloqueoClick = onBloqueoClick
                )
            }
        }

        if (alertaFlotante != null) {
            GloboAlertaFlotante(
                mensaje = alertaFlotante,
                timestamp = alertaTimestamp,
                onDismiss = onDismissAlerta,
                alignment = Alignment.BottomEnd,
                offset = IntOffset(x = -12, y = 4)
            )
        }
    }
}
