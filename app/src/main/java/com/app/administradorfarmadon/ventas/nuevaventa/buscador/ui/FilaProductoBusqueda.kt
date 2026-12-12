package com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.clicRepetibleAlMantener
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.EstadoVentaPresentacionBuscador
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.NivelStockResultado
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.RazonBloqueoResultado
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.calcularEstadoVentaPresentacionBuscador
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.GloboAlertaFlotante
import java.util.Locale

@Composable
fun FilaProductoBusqueda(
    producto: MoldeProductos,
    presentacion: PresentacionProducto,
    simboloMoneda: String,
    carrito: List<ItemVenta>,
    alertaFlotante: String? = null,
    alertaTimestamp: Long = 0L,
    onSumar: () -> Unit,
    onRestar: () -> Unit,
    onClickCantidad: () -> Unit,
    onBloqueoClick: (String) -> Unit,
    onVerEquivalentes: (() -> Unit)? = null,
    onAnotarFaltante: (() -> Unit)? = null,
    anotandoFaltante: Boolean = false,
    onDismissAlerta: () -> Unit = {}
) {
    // Reglas de venta con fuente única en buscador/logica: la fila directa y la
    // fila hija de un grupo responden exactamente lo mismo ante stock y bloqueos.
    val estado = remember(producto, presentacion, carrito, simboloMoneda) {
        calcularEstadoVentaPresentacionBuscador(producto, presentacion, carrito, simboloMoneda)
    }
    val habilitadoParaAgregar = estado.habilitadoParaAgregar
    val cantEnCarrito = estado.cantEnCarrito
    val stockMaximo = estado.stockMaximo
    val esMedicamento = estado.esMedicamento
    val metaLinea = estado.metaLinea
    val stockTexto = estado.stockTexto
    val stockColor = colorNivelStockResultado(estado.nivelStock)

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
            // Columna Izquierda: Avatar Apple + Nombre + Badges (Presentación, Categoría, Stock)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = EstiloApple.fondoPista,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .alpha(if (habilitadoParaAgregar) 1f else 0.55f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (habilitadoParaAgregar) {
                                if (cantEnCarrito < stockMaximo) {
                                    onSumar()
                                } else {
                                    onBloqueoClick("Solo quedan $stockMaximo ${presentacion.nombre} disponibles en inventario.")
                                }
                            } else {
                                onBloqueoClick(estado.mensajeBloqueo ?: "No disponible para la venta")
                            }
                        }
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
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (habilitadoParaAgregar) 1f else 0.55f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (habilitadoParaAgregar) {
                                    if (cantEnCarrito < stockMaximo) {
                                        onSumar()
                                    } else {
                                        onBloqueoClick("Solo quedan $stockMaximo ${presentacion.nombre} disponibles en inventario.")
                                    }
                                } else {
                                    onBloqueoClick(estado.mensajeBloqueo ?: "No disponible para la venta")
                                }
                            }
                            .padding(vertical = 3.dp, horizontal = 2.dp)
                    ) {
                        Text(
                            text = producto.nombre,
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                            color = EstiloApple.textoTitulo,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (metaLinea.isNotBlank() || estado.prontoAVencerTexto != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (metaLinea.isNotBlank()) {
                                    Text(
                                        text = metaLinea,
                                        style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp),
                                        color = EstiloApple.textoSecundario,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                                if (estado.prontoAVencerTexto != null) {
                                    if (metaLinea.isNotBlank()) {
                                        Text(
                                            text = "·",
                                            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp),
                                            color = EstiloApple.textoMuted
                                        )
                                    }
                                    TextoProximoVencimientoPos(texto = estado.prontoAVencerTexto)
                                }
                            }
                        }
                    }

                    if (UxPrefs.mostrarStockBuscador) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(stockColor, CircleShape)
                                    .alpha(if (habilitadoParaAgregar) 1f else 0.55f)
                            )
                            Text(
                                text = stockTexto,
                                style = EstiloApple.cuerpo.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = EstiloApple.textoSecundario,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.alpha(if (habilitadoParaAgregar) 1f else 0.55f)
                            )
                            if (onVerEquivalentes != null) {
                                Text(
                                    text = "·",
                                    style = EstiloApple.cuerpo.copy(fontSize = 12.sp),
                                    color = EstiloApple.textoMuted
                                )
                                EnlaceEquivalentesPos(onClick = onVerEquivalentes)
                            }
                            if (estado.razonBloqueo == RazonBloqueoResultado.SIN_STOCK && onAnotarFaltante != null) {
                                Text(
                                    text = "·",
                                    style = EstiloApple.cuerpo.copy(fontSize = 12.sp),
                                    color = EstiloApple.textoMuted
                                )
                                EnlaceAnotarFaltantePos(
                                    onClick = onAnotarFaltante,
                                    anotando = anotandoFaltante
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (onVerEquivalentes != null) {
                                EnlaceEquivalentesPos(onClick = onVerEquivalentes)
                            }
                            if (estado.razonBloqueo == RazonBloqueoResultado.SIN_STOCK && onAnotarFaltante != null) {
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
            }

            // Lado Derecho: Precio + acción principal uniforme
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", presentacion.precioventa)}",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.5.sp,
                        color = if (habilitadoParaAgregar) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alpha(if (habilitadoParaAgregar) 1f else 0.55f)
                )

                AccionVentaPresentacionBuscador(
                    estado = estado,
                    nombrePresentacion = presentacion.nombre,
                    onSumar = onSumar,
                    onBloqueoClick = onBloqueoClick
                )
            }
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

/** Icono del bloqueo: mismo mapa para la fila directa y la fila hija del grupo. */
internal fun iconoBloqueoResultado(razon: RazonBloqueoResultado): ImageVector = when (razon) {
    RazonBloqueoResultado.DESACTIVADO -> Icons.Default.Block
    RazonBloqueoResultado.SIN_PRECIO -> Icons.Default.Info
    RazonBloqueoResultado.SIN_STOCK -> Icons.Default.Block
    RazonBloqueoResultado.SIN_COSTO -> Icons.AutoMirrored.Filled.ReceiptLong
    RazonBloqueoResultado.VENCIDO -> Icons.Default.EventBusy
    RazonBloqueoResultado.INSUFICIENTE -> Icons.Default.RemoveShoppingCart
}

/**
 * Texto discreto y limpio para señalar un lote próximo a vencer sin recargar el diseño.
 */
@Composable
internal fun TextoProximoVencimientoPos(
    texto: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = texto,
        style = EstiloApple.cuerpo.copy(
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = EstiloApple.ambar,
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}

/**
 * Enlace secundario neutro y discreto para anotar un faltante únicamente cuando
 * un producto está sin stock (no compite con el azul de venta ni con Equivalentes).
 */
@Composable
internal fun EnlaceAnotarFaltantePos(
    onClick: () -> Unit,
    anotando: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(enabled = !anotando, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(
            text = if (anotando) "Anotando..." else "Anotar falta",
            style = EstiloApple.cuerpo.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            color = EstiloApple.textoSecundario,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Etiqueta visible del bloqueo, derivada del nombre del valor (sin duplicar la verdad). */
internal fun etiquetaBloqueoResultado(razon: RazonBloqueoResultado): String = razon.name.replace('_', ' ')

/** Color del indicador de stock según el nivel derivado en buscador/logica. */
internal fun colorNivelStockResultado(nivel: NivelStockResultado): Color = when (nivel) {
    NivelStockResultado.DISPONIBLE -> EstiloApple.verde
    NivelStockResultado.NO_VENDIBLE -> EstiloApple.ambar
    NivelStockResultado.SIN_STOCK -> EstiloApple.rojo
}

/**
 * Acción de venta de una presentación del buscador: botón [Agregar] cuando está
 * habilitada, o píldora con la razón de bloqueo. Compartida por la fila directa
 * y la fila hija de grupo para que ambas ofrezcan el mismo toque y mensaje.
 */
@Composable
internal fun AccionVentaPresentacionBuscador(
    estado: EstadoVentaPresentacionBuscador,
    nombrePresentacion: String,
    onSumar: () -> Unit,
    onBloqueoClick: (String) -> Unit
) {
    if (estado.habilitadoParaAgregar) {
        // Botón Apple de Alta Velocidad [+ Agregar]: un toque suma uno; al
        // mantener el dedo, repite de corrido sin volver a tocar.
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.acento,
            shadowElevation = 2.dp,
            modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clicRepetibleAlMantener {
                    if (estado.puedeSumar) {
                        onSumar()
                    } else {
                        onBloqueoClick("Solo quedan ${estado.stockMaximo} $nombrePresentacion disponibles en inventario.")
                    }
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = if (estado.cantEnCarrito > 0) "Agregar (${estado.cantEnCarrito})" else "Agregar",
                    style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    } else {
        val razon = estado.razonBloqueo ?: RazonBloqueoResultado.INSUFICIENTE
        Surface(
            onClick = { onBloqueoClick(estado.mensajeBloqueo ?: "No disponible para la venta") },
            color = EstiloApple.fondoPista,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(40.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    iconoBloqueoResultado(razon),
                    contentDescription = null,
                    tint = EstiloApple.grafito,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = etiquetaBloqueoResultado(razon),
                    style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                    color = EstiloApple.grafito
                )
            }
        }
    }
}
