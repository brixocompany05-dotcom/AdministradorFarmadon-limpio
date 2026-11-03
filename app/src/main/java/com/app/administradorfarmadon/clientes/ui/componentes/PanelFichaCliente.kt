package com.app.administradorfarmadon.clientes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.clientes.logica.ClientesUiState
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel derecho del Directorio de Clientes: la ficha del cliente y su
 * historial de compras, con el aspecto de iOS.
 *
 * Arriba, la identidad del cliente (avatar, nombre, documento y contacto);
 * después, sus tres cifras reales (total comprado, comprobantes y ticket
 * promedio); abajo, el historial de compras de esta sede, con una línea de pelo
 * entre cada venta.
 *
 * @param uiState Estado único del directorio.
 * @param simboloMoneda Símbolo de la moneda del negocio (nunca escrito a mano).
 * @param onVolver Aviso al volver a la lista (pantallas angostas).
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PanelFichaCliente(
    uiState: ClientesUiState,
    simboloMoneda: String,
    modifier: Modifier = Modifier,
    mostrarVolver: Boolean = false,
    onVolver: () -> Unit = {}
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        val cliente = uiState.clienteSeleccionado
        if (cliente == null) {
            FichaSinCliente()
        } else {
            Column(modifier = Modifier.fillMaxSize()) {

                // ── 1. IDENTIDAD DEL CLIENTE ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (mostrarVolver) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .toqueApple { onVolver() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver al directorio",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AvatarClienteGrande(cliente = cliente)

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = cliente.nombre.ifBlank { "Cliente sin nombre" },
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = FDColors.TextPrimary
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${cliente.tipoDocumento} · ${cliente.numeroDocumento}".trimEnd('.', ' '),
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    InsigniaCapsula(
                        texto = cliente.tipoDocumento,
                        color = if (cliente.esRuc) EstiloApple.verde else EstiloApple.acento
                    )
                }

                // ── 2. CONTACTO Y NOTAS (solo lo que existe de verdad) ──
                if (cliente.telefono.isNotBlank() ||
                    cliente.direccion.isNotBlank() ||
                    cliente.notas.isNotBlank()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (cliente.telefono.isNotBlank()) {
                            FilaContacto(icono = Icons.Default.Phone, valor = cliente.telefono)
                        }
                        if (cliente.direccion.isNotBlank()) {
                            FilaContacto(icono = Icons.Default.LocationOn, valor = cliente.direccion)
                        }
                        if (cliente.notas.isNotBlank()) {
                            FilaContacto(icono = Icons.Default.StickyNote2, valor = cliente.notas)
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                LineaFina()

                // ── 3. CIFRAS REALES DEL CLIENTE ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricaCliente(
                        etiqueta = "Total comprado",
                        valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.totalComprasCliente)}",
                        destacado = true,
                        modifier = Modifier.weight(1f)
                    )
                    MetricaCliente(
                        etiqueta = "Comprobantes",
                        valor = "${uiState.totalOperacionesCliente}",
                        destacado = false,
                        modifier = Modifier.weight(1f)
                    )
                    MetricaCliente(
                        etiqueta = "Ticket promedio",
                        valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.ticketPromedioCliente)}",
                        destacado = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                LineaFina()

                // ── 4. HISTORIAL DE COMPRAS ──
                Text(
                    text = "Historial de compras en esta sede",
                    style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
                )

                when {
                    uiState.cargandoHistorial -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = EstiloApple.acento,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    uiState.historialVentas.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Este cliente todavía no registra compras en esta sede.",
                                style = EstiloApple.auxiliar.copy(color = FDColors.TextTertiary),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    else -> {
                        val formatoFecha = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = 12.dp
                            )
                        ) {
                            items(uiState.historialVentas, key = { it.id }) { venta ->
                                FilaVenta(
                                    venta = venta,
                                    simboloMoneda = simboloMoneda,
                                    fecha = if (venta.fechaHoraMs > 0) {
                                        formatoFecha.format(Date(venta.fechaHoraMs))
                                    } else {
                                        "Fecha no registrada"
                                    }
                                )
                                LineaFina(modifier = Modifier.padding(top = 10.dp, bottom = 10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Avatar grande de la ficha: iniciales sobre un círculo con degradado suave.
 *
 * @param cliente Cliente real.
 */
@Composable
private fun AvatarClienteGrande(cliente: ClienteFarmacia) {
    val iniciales = remember(cliente.nombre) { inicialesCliente(cliente.nombre) }
    val colorBase = if (cliente.esRuc) EstiloApple.verde else EstiloApple.acento

    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(colorBase.copy(alpha = 0.22f), colorBase.copy(alpha = 0.08f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = iniciales,
            style = EstiloApple.cuerpo.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = colorBase
            ),
            maxLines = 1
        )
    }
}

/**
 * Fila de contacto (teléfono o dirección): icono suave y el dato real.
 *
 * @param icono Icono del dato.
 * @param valor Dato tal como está registrado.
 */
@Composable
private fun FilaContacto(icono: ImageVector, valor: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = EstiloApple.grisIcono,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, color = FDColors.TextPrimary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Cifra del cliente: rótulo gris arriba y el dato destacado abajo, sobre una
 * ficha gris (inset) para que se lea de un vistazo.
 *
 * @param etiqueta Nombre de la cifra.
 * @param valor Cifra (con el símbolo de la moneda del negocio).
 * @param destacado true si es la cifra principal (se pinta de azul).
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun MetricaCliente(
    etiqueta: String,
    valor: String,
    destacado: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(EstiloApple.radioCampo))
            .background(EstiloApple.fondoPista)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = etiqueta.uppercase(),
            style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (destacado) EstiloApple.acento else FDColors.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Fila de una venta del historial: el comprobante, la fecha y su estado real.
 *
 * @param venta Venta real del historial.
 * @param simboloMoneda Símbolo de la moneda del negocio.
 * @param fecha Fecha ya formateada.
 */
@Composable
private fun FilaVenta(
    venta: Venta,
    simboloMoneda: String,
    fecha: String
) {
    val anulada = venta.estado == Venta.ESTADO_ANULADA
    val (textoEstado, colorEstado) = when (venta.estado) {
        Venta.ESTADO_COMPLETADA -> "Completada" to EstiloApple.verde
        Venta.ESTADO_DEVOLUCION_PARCIAL -> "Devolución parcial" to EstiloApple.ambar
        Venta.ESTADO_DEVOLUCION_TOTAL -> "Devolución total" to EstiloApple.rojo
        Venta.ESTADO_ANULADA -> "Anulada" to FDColors.TextTertiary
        else -> venta.estado to FDColors.TextSecondary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = venta.numeroCompleto.ifBlank { "Comprobante sin número" },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FDColors.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = fecha,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
                InsigniaCapsula(texto = textoEstado, color = colorEstado)
            }
        }

        Text(
            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", venta.total)}",
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (anulada) FDColors.TextTertiary else FDColors.TextPrimary
            ),
            maxLines = 1
        )
    }
}

/**
 * Estado sin cliente elegido: se explica con calma qué se puede ver aquí.
 */
@Composable
private fun FichaSinCliente() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(EstiloApple.fondoPista, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.ContactPage,
                contentDescription = null,
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Elige un cliente",
            style = EstiloApple.tituloSeccion.copy(fontSize = 20.sp),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Verás sus datos de contacto y el historial de compras de esta sede.",
            style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
            textAlign = TextAlign.Center
        )
    }
}
