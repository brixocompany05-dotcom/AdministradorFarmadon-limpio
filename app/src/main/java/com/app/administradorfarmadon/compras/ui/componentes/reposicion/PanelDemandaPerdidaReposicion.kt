package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.demanda.logica.DemandaPerdidaReglas
import com.app.administradorfarmadon.compartido.demanda.modelo.DemandaPerdidaItem
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.Check
import compose.icons.feathericons.Plus
import compose.icons.feathericons.X

/**
 * Panel lateral derecho estilo Apple iPadOS para revisar lo que los clientes
 * pidieron en mostrador y no se pudo vender (R31, R33).
 *
 * Una sola acción principal por fila (+ Pedir o Crear ficha) y cierre discreto (×).
 */
@Composable
fun PanelDemandaPerdidaReposicion(
    items: List<DemandaPerdidaItem>,
    farmaciaId: String,
    sucursalId: String,
    procesandoDemandaId: String?,
    errorLectura: String?,
    onCerrar: () -> Unit,
    onPedirAgotado: (DemandaPerdidaItem) -> Unit,
    onCrearFicha: (DemandaPerdidaItem) -> Unit,
    onDescartar: (DemandaPerdidaItem) -> Unit
) {
    BackHandler(onBack = onCerrar)

    val (agotados, sinFicha) = remember(items, farmaciaId, sucursalId) {
        DemandaPerdidaReglas.clasificarParaReposicion(items, farmaciaId, sucursalId)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCerrar
            )
    ) {
        Surface(
            color = EstiloApple.fondoAgrupado,
            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 20.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .widthIn(min = 360.dp, max = 440.dp)
                .fillMaxHeight()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Demanda perdida",
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.textoTitulo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Pedidos en mostrador que no pudieron venderse",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.textoSecundario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = onCerrar,
                        shape = CircleShape,
                        color = EstiloApple.fondoPista,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Cerrar",
                                tint = EstiloApple.textoTitulo,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (errorLectura != null) {
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(EstiloApple.rojo, CircleShape)
                            )
                            Text(
                                text = errorLectura,
                                style = EstiloApple.cuerpo.copy(fontSize = 12.sp),
                                color = EstiloApple.textoSecundario
                            )
                        }
                    }
                }

                if (agotados.isEmpty() && sinFicha.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(EstiloApple.fondoTarjeta, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.Check,
                                    contentDescription = null,
                                    tint = EstiloApple.verde,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "Todo atendido",
                                style = EstiloApple.tituloSeccion.copy(fontSize = 16.sp),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                text = "Cuando en mostrador anoten un faltante aparecerá aquí.",
                                style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp),
                                color = EstiloApple.textoSecundario
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (agotados.isNotEmpty()) {
                            item(key = "sec_agotados") {
                                SeccionDemandaPerdida(
                                    titulo = "Agotados en tu catálogo",
                                    items = agotados,
                                    etiquetaAccion = "Pedir",
                                    esAccionPrimaria = true,
                                    procesandoDemandaId = procesandoDemandaId,
                                    onAccion = onPedirAgotado,
                                    onDescartar = onDescartar
                                )
                            }
                        }
                        if (sinFicha.isNotEmpty()) {
                            item(key = "sec_sin_ficha") {
                                SeccionDemandaPerdida(
                                    titulo = "Solicitados sin ficha",
                                    items = sinFicha,
                                    etiquetaAccion = "Crear ficha",
                                    esAccionPrimaria = false,
                                    procesandoDemandaId = procesandoDemandaId,
                                    onAccion = onCrearFicha,
                                    onDescartar = onDescartar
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
private fun SeccionDemandaPerdida(
    titulo: String,
    items: List<DemandaPerdidaItem>,
    etiquetaAccion: String,
    esAccionPrimaria: Boolean,
    procesandoDemandaId: String?,
    onAccion: (DemandaPerdidaItem) -> Unit,
    onDescartar: (DemandaPerdidaItem) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = titulo,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = EstiloApple.textoSecundario,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { idx, item ->
                    val ocupado = procesandoDemandaId != null
                    val cargandoEste = procesandoDemandaId == item.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.nombreVisible,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = EstiloApple.textoTitulo,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val conteoTexto = if (item.consultasCount == 1) {
                                "Pedido 1 vez en mostrador"
                            } else {
                                "Pedido ${item.consultasCount} veces en mostrador"
                            }
                            Text(
                                text = conteoTexto,
                                style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp),
                                color = EstiloApple.textoSecundario,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            onClick = { onAccion(item) },
                            enabled = !ocupado,
                            shape = RoundedCornerShape(12.dp),
                            color = if (esAccionPrimaria) EstiloApple.acento else EstiloApple.fondoPista,
                            border = if (esAccionPrimaria) null else BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (cargandoEste) {
                                    CargaApple(
                                        size = 13.dp,
                                        strokeWidth = 1.8.dp,
                                        color = if (esAccionPrimaria) Color.White else EstiloApple.acento
                                    )
                                } else {
                                    if (esAccionPrimaria) {
                                        Icon(
                                            imageVector = FeatherIcons.Plus,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = etiquetaAccion,
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (esAccionPrimaria) Color.White else EstiloApple.textoTitulo,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !ocupado) { onDescartar(item) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Descartar faltante",
                                tint = EstiloApple.textoMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (idx < items.lastIndex) {
                        HorizontalDivider(
                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }
        }
    }
}
