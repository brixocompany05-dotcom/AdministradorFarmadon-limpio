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
import androidx.compose.foundation.layout.height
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
import com.app.administradorfarmadon.clientes.logica.ClientesUiState
import com.app.administradorfarmadon.clientes.modelo.AvisoHoy
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.Award
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.MessageCircle
import compose.icons.feathericons.Phone
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.UserPlus
import compose.icons.feathericons.Users

/**
 * Panel derecho amigable de bienvenida cuando aún no se seleccionó un cliente
 * en la pestaña «Clientes». Resalta lo accionable sin textos largos ni jerga.
 */
@Composable
fun PanelBienvenidaDirectorioCrm(
    uiState: ClientesUiState,
    onNuevoCliente: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalClientes = uiState.totalClientesServidor.coerceAtLeast(uiState.clientes.size)
    val cfg = uiState.fidelizacionConfig

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarjetaMetricaSimpleCrm(
                etiqueta = "CLIENTES TOTALES",
                valor = totalClientes.toString(),
                modifier = Modifier.weight(1f)
            )
            TarjetaMetricaSimpleCrm(
                etiqueta = "CON WHATSAPP",
                valor = uiState.clientesConWhatsApp.toString(),
                modifier = Modifier.weight(1f)
            )
            TarjetaMetricaSimpleCrm(
                etiqueta = if (cfg.activo) "CON PUNTOS" else "POR AVISAR HOY",
                valor = if (cfg.activo) uiState.clientesConPuntos.toString() else uiState.avisosVisibles.size.toString(),
                modifier = Modifier.weight(1f)
            )
        }

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.Users,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Text(
                    text = if (totalClientes == 0) {
                        "Empieza tu base de clientes"
                    } else {
                        "Toca un cliente de la izquierda"
                    },
                    color = EstiloApple.textoTitulo,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Podrás ver cuánto compra, sus puntos acumulados, su historial completo y guardar o editar su número de WhatsApp.",
                    color = EstiloApple.textoSecundario,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.acento)
                        .toqueApple(onClick = onNuevoCliente)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.UserPlus,
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Nuevo cliente",
                        color = androidx.compose.ui.graphics.Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Pestaña «Por avisar hoy»: cola clara de seguimiento diario por WhatsApp
 * (solo fiado vencido real de la sede).
 */
@Composable
fun PanelPorAvisarHoyTab(
    uiState: ClientesUiState,
    onMarcarAvisado: (String) -> Unit,
    onRecargar: () -> Unit,
    onAbrirClientePorDocumento: (String) -> Unit,
    onAgregarTelefonoPorDocumento: (documento: String, nombre: String) -> Unit,
    onAvisoError: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val visibles = uiState.avisosVisibles

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                                    EstiloApple.verde.copy(alpha = 0.18f),
                                    EstiloApple.verde.copy(alpha = 0.08f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.MessageCircle,
                        contentDescription = null,
                        tint = EstiloApple.verde,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Por avisar hoy · Seguimiento por WhatsApp",
                        color = EstiloApple.textoTitulo,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Fiado vencido por cobrar · Tú revisas el mensaje antes de enviarlo",
                        color = EstiloApple.textoSecundario,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
                        .toqueApple(enabled = !uiState.cargandoAvisos, onClick = onRecargar),
                    contentAlignment = Alignment.Center
                ) {
                    if (uiState.cargandoAvisos) {
                        CargaApple(size = 14.dp, strokeWidth = 2.dp, color = EstiloApple.acento)
                    } else {
                        Icon(
                            imageVector = FeatherIcons.RefreshCw,
                            contentDescription = "Actualizar lista",
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    uiState.errorAvisos != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                        ) {
                            Text(
                                text = uiState.errorAvisos,
                                color = EstiloApple.ambar,
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center
                            )
                            BotonPastilla(
                                texto = "Reintentar",
                                onClick = onRecargar
                            )
                        }
                    }

                    uiState.cargandoAvisos && visibles.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                        ) {
                            CargaApple(size = 24.dp, strokeWidth = 2.5.dp, color = EstiloApple.acento)
                            Text(
                                text = "Revisando el fiado vencido de la sede…",
                                color = EstiloApple.textoSecundario,
                                fontSize = 13.sp
                            )
                        }
                    }

                    visibles.isEmpty() -> {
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
                                    .background(EstiloApple.verde.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.CheckCircle,
                                    contentDescription = null,
                                    tint = EstiloApple.verde,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = "Todo al día por hoy",
                                color = EstiloApple.textoTitulo,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "No hay fiado vencido pendiente en esta sede. Cuando uno venza, saldrá aquí listo para escribirle por WhatsApp.",
                                color = EstiloApple.textoSecundario,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                            if (uiState.avisosCompletados.isNotEmpty()) {
                                Text(
                                    text = "Ya atendiste ${uiState.avisosCompletados.size} aviso(s) en esta sesión.",
                                    color = EstiloApple.verde,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            flingBehavior = recuerdoFlingAppleSuave(),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(visibles, key = { it.id }) { aviso ->
                                FilaAvisoWhatsApp(
                                    aviso = aviso,
                                    onMarcarAvisado = { onMarcarAvisado(aviso.id) },
                                    onAbrirCliente = { onAbrirClientePorDocumento(aviso.documento) },
                                    onAgregarTelefono = {
                                        onAgregarTelefonoPorDocumento(aviso.documento, aviso.nombre)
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
private fun FilaAvisoWhatsApp(
    aviso: AvisoHoy,
    onMarcarAvisado: () -> Unit,
    onAbrirCliente: () -> Unit,
    onAgregarTelefono: () -> Unit,
    onAvisoError: (String) -> Unit
) {
    val context = LocalContext.current
    val tieneTelefono = aviso.telefono.length >= 9

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toqueApple(onClick = onAbrirCliente)
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = aviso.nombre,
                        color = EstiloApple.textoTitulo,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "Fiado vencido",
                        color = EstiloApple.textoSecundario,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = aviso.detalle,
                    color = EstiloApple.textoSecundario,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (tieneTelefono) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(EstiloApple.verde.copy(alpha = 0.12f))
                        .toqueApple {
                            val lanzado = abrirWhatsAppCliente(
                                context = context,
                                telefonoNormalizado = aviso.telefono,
                                mensaje = aviso.mensajeWhatsApp
                            )
                            if (lanzado) onMarcarAvisado()
                            else onAvisoError("No se encontró WhatsApp instalado en esta tablet.")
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
                        text = "WhatsApp",
                        color = EstiloApple.verde,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(EstiloApple.acento.copy(alpha = 0.10f))
                        .toqueApple(onClick = onAgregarTelefono)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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

@Composable
private fun TarjetaMetricaSimpleCrm(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = etiqueta,
                color = EstiloApple.textoMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valor,
                color = EstiloApple.textoTitulo,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
        }
    }
}
