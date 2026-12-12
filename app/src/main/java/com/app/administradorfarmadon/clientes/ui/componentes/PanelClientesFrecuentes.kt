package com.app.administradorfarmadon.clientes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.logica.ClienteFrecuenteResumen
import com.app.administradorfarmadon.clientes.logica.ClientesUiState
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.Award
import compose.icons.feathericons.MessageCircle
import compose.icons.feathericons.Phone
import compose.icons.feathericons.TrendingUp
import java.util.Locale

/**
 * Pestaña «Clientes frecuentes»: muestra con claridad quiénes compran más en la
 * farmacia, su gasto acumulado, qué producto suelen llevar y sus puntos actuales.
 */
@Composable
fun PanelClientesFrecuentes(
    uiState: ClientesUiState,
    simboloMoneda: String,
    onAbrirFichaPorDocumento: (String) -> Unit,
    onAgregarTelefonoPorDocumento: (documento: String, nombre: String) -> Unit,
    onAvisoError: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val frecuentes = uiState.clientesFrecuentes
    val mostrarPuntos = uiState.fidelizacionConfig.activo || frecuentes.any { it.puntos > 0L }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Cabecera de la vista
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    EstiloApple.acento.copy(alpha = 0.16f),
                                    EstiloApple.acento.copy(alpha = 0.08f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.TrendingUp,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Clientes que más compran en esta sede",
                        color = EstiloApple.textoTitulo,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Basado en las ventas con DNI o RUC de los últimos 120 días · Toca un cliente para ver su ficha",
                        color = EstiloApple.textoSecundario,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    uiState.cargandoAvisos && frecuentes.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CargaApple(size = 24.dp, strokeWidth = 2.5.dp, color = EstiloApple.acento)
                        }
                    }

                    frecuentes.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.Award,
                                    contentDescription = null,
                                    tint = EstiloApple.grisIcono,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = "Aún no hay compras identificadas",
                                color = EstiloApple.textoTitulo,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Cuando en caja cobres seleccionando un cliente con DNI o RUC, aquí verás automáticamente quién compra más y qué productos suele llevar.",
                                color = EstiloApple.textoSecundario,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            flingBehavior = recuerdoFlingAppleSuave(),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(frecuentes, key = { _, item -> item.documento }) { index, cliente ->
                                FilaClienteFrecuente(
                                    puesto = index + 1,
                                    resumen = cliente,
                                    simboloMoneda = simboloMoneda,
                                    mostrarPuntos = mostrarPuntos,
                                    onAbrirFicha = { onAbrirFichaPorDocumento(cliente.documento) },
                                    onAgregarTelefono = {
                                        onAgregarTelefonoPorDocumento(cliente.documento, cliente.nombre)
                                    },
                                    onAvisoError = onAvisoError
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaClienteFrecuente(
    puesto: Int,
    resumen: ClienteFrecuenteResumen,
    simboloMoneda: String,
    mostrarPuntos: Boolean,
    onAbrirFicha: () -> Unit,
    onAgregarTelefono: () -> Unit,
    onAvisoError: (String) -> Unit
) {
    val context = LocalContext.current
    val telefonoNormalizado = normalizarTelefonoWhatsApp(resumen.telefono)
    val tieneWhatsApp = telefonoNormalizado.length >= 9
    val sedeNombre = SessionManager.sucursalNombre.ifBlank { "Tu farmacia" }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toqueApple(onClick = onAbrirFicha)
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Puesto discreto
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista)
                    .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$puesto",
                    color = EstiloApple.textoSecundario,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            // Identidad + Producto habitual
            Column(
                modifier = Modifier.weight(1.4f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = resumen.nombre,
                        color = EstiloApple.textoTitulo,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "${resumen.tipoDocumento} · ${resumen.documento}",
                        color = EstiloApple.textoMuted,
                        fontSize = 11.5.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }

                if (resumen.productoHabitual.isNotBlank()) {
                    Text(
                        text = if (resumen.comprasProductoHabitual > 1) {
                            "Suele llevar: ${resumen.productoHabitual} (${resumen.comprasProductoHabitual} veces)"
                        } else {
                            "Última compra: ${resumen.productoHabitual}"
                        },
                        color = EstiloApple.textoSecundario,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Visitas + Monto acumulado
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", resumen.totalComprado)}",
                    color = EstiloApple.textoTitulo,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
                Text(
                    text = if (resumen.comprasCount == 1) "1 compra" else "${resumen.comprasCount} compras",
                    color = EstiloApple.textoSecundario,
                    fontSize = 11.5.sp,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            if (mostrarPuntos) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(EstiloApple.fondoSubbloque)
                        .border(0.5.dp, EstiloApple.bordeSubbloque, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${resumen.puntos} pts",
                        color = EstiloApple.textoTitulo,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }

            // Acción directa: WhatsApp o Agregar teléfono
            if (tieneWhatsApp) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(EstiloApple.verde.copy(alpha = 0.12f))
                        .toqueApple {
                            val ok = abrirWhatsAppCliente(
                                context = context,
                                telefonoNormalizado = telefonoNormalizado,
                                mensaje = "Hola, ${resumen.nombre}: te saluda $sedeNombre. ¡Gracias por preferirnos!"
                            )
                            if (!ok) onAvisoError("No se encontró WhatsApp instalado en este dispositivo.")
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.MessageCircle,
                        contentDescription = null,
                        tint = EstiloApple.verde,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "WhatsApp",
                        color = EstiloApple.verde,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(EstiloApple.acento.copy(alpha = 0.10f))
                        .toqueApple(onClick = onAgregarTelefono)
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.Phone,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "+ WhatsApp",
                        color = EstiloApple.acento,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        HorizontalDivider(
            color = EstiloApple.bordeSubbloque,
            thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 22.dp)
        )
    }
}
