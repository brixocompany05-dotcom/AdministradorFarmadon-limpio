package com.app.administradorfarmadon.clientes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.logica.ClientesUiState
import com.app.administradorfarmadon.clientes.logica.FidelizacionReglas
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import compose.icons.FeatherIcons
import compose.icons.feathericons.Award
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.Edit2
import compose.icons.feathericons.FileText
import compose.icons.feathericons.MapPin
import compose.icons.feathericons.MessageCircle
import compose.icons.feathericons.Phone
import compose.icons.feathericons.Users
import compose.icons.feathericons.X
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ficha ejecutiva de cliente e historial real en esta sede.
 *
 * Incluye edición directa de contacto (WhatsApp, dirección y notas),
 * saldo actual de puntos y el historial completo de comprobantes.
 */
@Composable
fun PanelFichaCliente(
    uiState: ClientesUiState,
    simboloMoneda: String,
    modifier: Modifier = Modifier,
    mostrarVolver: Boolean = false,
    onVolver: () -> Unit = {},
    onEditarCliente: (ClienteFarmacia) -> Unit = {},
    onAvisoError: (String) -> Unit = {}
) {
    val context = LocalContext.current

    Surface(
        modifier = modifier.fillMaxSize(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
    ) {
        val cliente = uiState.clienteSeleccionado
        if (cliente == null) {
            FichaSinCliente()
        } else {
            val telefonoNormalizado = remember(cliente.telefono) {
                normalizarTelefonoWhatsApp(cliente.telefono)
            }
            val sedeNombre = remember { SessionManager.sucursalNombre.ifBlank { "Tu farmacia" } }
            val mostrarBloquePuntos = uiState.fidelizacionConfig.activo ||
                cliente.puntos > 0L ||
                cliente.puntosAcumuladosHistoricos > 0L

            Column(modifier = Modifier.fillMaxSize()) {
                // ── 1. IDENTIDAD DEL CLIENTE (ancho libre sin recortar nombre) + BARRA DE ACCIONES ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (mostrarVolver) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
                                    .toqueApple(onClick = onVolver),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.ChevronLeft,
                                    contentDescription = "Volver al directorio",
                                    tint = EstiloApple.textoTitulo,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        AvatarClienteGrande(cliente = cliente)

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = cliente.nombre.ifBlank { "Cliente sin nombre" },
                                color = EstiloApple.textoTitulo,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2
                            )
                            Text(
                                text = "${cliente.tipoDocumento} · ${cliente.numeroDocumento}".trimEnd('.', ' '),
                                color = EstiloApple.textoSecundario,
                                fontSize = 13.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }

                        if (!mostrarVolver) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
                                    .toqueApple(onClick = onVolver),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.X,
                                    contentDescription = "Cerrar ficha",
                                    tint = EstiloApple.textoSecundario,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
                                .toqueApple { onEditarCliente(cliente) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Edit2,
                                contentDescription = null,
                                tint = EstiloApple.textoTitulo,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Editar datos",
                                color = EstiloApple.textoTitulo,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (telefonoNormalizado.length >= 9) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(EstiloApple.verde.copy(alpha = 0.12f))
                                    .toqueApple {
                                        val ok = abrirWhatsAppCliente(
                                            context = context,
                                            telefonoNormalizado = telefonoNormalizado,
                                            mensaje = "Hola, ${cliente.nombre}: te escribe $sedeNombre."
                                        )
                                        if (!ok) onAvisoError("No se encontró WhatsApp instalado en esta tablet.")
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.MessageCircle,
                                    contentDescription = null,
                                    tint = EstiloApple.verde,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Escribir por WhatsApp",
                                    color = EstiloApple.verde,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
                                    .toqueApple { onEditarCliente(cliente) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.Phone,
                                    contentDescription = null,
                                    tint = EstiloApple.textoSecundario,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Agregar WhatsApp (opcional)",
                                    color = EstiloApple.textoTitulo,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // ── 2. CONTACTO Y NOTAS ──
                if (cliente.telefono.isNotBlank() ||
                    cliente.direccion.isNotBlank() ||
                    cliente.notas.isNotBlank()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (cliente.telefono.isNotBlank()) {
                            FilaContacto(icono = FeatherIcons.Phone, valor = cliente.telefono)
                        }
                        if (cliente.direccion.isNotBlank()) {
                            FilaContacto(icono = FeatherIcons.MapPin, valor = cliente.direccion)
                        }
                        if (cliente.notas.isNotBlank()) {
                            FilaContacto(icono = FeatherIcons.FileText, valor = cliente.notas)
                        }
                    }
                }

                HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)

                // ── 3. PUNTOS Y CIFRAS REALES DEL CLIENTE ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (mostrarBloquePuntos) {
                        val cfg = uiState.fidelizacionConfig
                        val valorAprox = kotlin.math.round(cliente.puntos * cfg.valorCanjePorPunto * 100.0) / 100.0
                        val faltan = (cfg.puntosMinimosCanje - cliente.puntos).coerceAtLeast(0L)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EstiloApple.fondoSubbloque)
                                .border(0.5.dp, EstiloApple.bordeSubbloque, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(EstiloApple.verde.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.Award,
                                    contentDescription = null,
                                    tint = EstiloApple.verde,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = "Puntos disponibles: ${cliente.puntos} pts",
                                    color = EstiloApple.textoTitulo,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                                val detallePts = when {
                                    !cfg.activo -> "Programa de puntos pausado actualmente"
                                    cliente.puntos >= cfg.puntosMinimosCanje -> "Canjeable por hasta $simboloMoneda ${String.format(Locale.US, "%.2f", valorAprox)} de descuento en caja"
                                    else -> "Faltan $faltan pts para alcanzar el canje mínimo (${cfg.puntosMinimosCanje} pts)"
                                }
                                Text(
                                    text = detallePts,
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricaCliente(
                            etiqueta = "Total comprado",
                            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.totalComprasCliente)}",
                            destacado = true,
                            modifier = Modifier.weight(1f)
                        )
                        MetricaCliente(
                            etiqueta = "Compras",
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
                }

                HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)

                // ── 4. HISTORIAL DE COMPRAS ──
                Text(
                    text = "Historial de compras en esta sede",
                    color = EstiloApple.textoSecundario,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp)
                )

                when {
                    uiState.cargandoHistorial -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            CargaApple(
                                color = EstiloApple.acento,
                                strokeWidth = 2.dp,
                                size = 24.dp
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
                            flingBehavior = recuerdoFlingAppleSuave(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                bottom = 14.dp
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
                                LineaFina(modifier = Modifier.padding(vertical = 10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarClienteGrande(cliente: ClienteFarmacia) {
    val iniciales = remember(cliente.nombre) { inicialesCliente(cliente.nombre) }
    val colorBase = if (cliente.esRuc) EstiloApple.verde else EstiloApple.acento

    Box(
        modifier = Modifier
            .size(52.dp)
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
            color = colorBase,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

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
            tint = EstiloApple.textoMuted,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = valor,
            color = EstiloApple.textoTitulo,
            fontSize = 13.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MetricaCliente(
    etiqueta: String,
    valor: String,
    destacado: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 66.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(EstiloApple.fondoSubbloque)
            .border(0.5.dp, EstiloApple.bordeSubbloque, RoundedCornerShape(12.dp))
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = etiqueta.uppercase(),
            color = EstiloApple.textoMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valor,
            color = if (destacado) EstiloApple.acento else EstiloApple.textoTitulo,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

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
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(EstiloApple.fondoPista),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.FileText,
                contentDescription = null,
                tint = EstiloApple.textoSecundario,
                modifier = Modifier.size(15.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = venta.numeroCompleto.ifBlank { "Comprobante sin número" },
                color = EstiloApple.textoTitulo,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = fecha,
                    color = EstiloApple.textoMuted,
                    fontSize = 12.sp,
                    maxLines = 1
                )
                InsigniaCapsula(texto = textoEstado, color = colorEstado)
                if (!anulada && (venta.puntosGanados > 0L || venta.puntosCanjeados > 0L)) {
                    val notaPts = buildString {
                        if (venta.puntosCanjeados > 0L) append("−${venta.puntosCanjeados} pts ")
                        if (venta.puntosGanados > 0L) append("+${venta.puntosGanados} pts")
                    }.trim()
                    Text(
                        text = notaPts,
                        color = EstiloApple.textoSecundario,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Text(
            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", venta.total)}",
            color = if (anulada) EstiloApple.textoMuted else EstiloApple.textoTitulo,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1
        )
    }
}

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
                .size(56.dp)
                .background(EstiloApple.fondoPista, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.Users,
                contentDescription = null,
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Elige un cliente",
            style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
            color = EstiloApple.textoTitulo,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Verás sus puntos, datos de contacto y el historial de compras de esta sede.",
            style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario),
            textAlign = TextAlign.Center
        )
    }
}
