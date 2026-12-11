package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.EtiquetasPendientesSede
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic

/**
 * Clave estable de una fila de alerta para la lista diferida.
 */
fun claveFilaAlerta(productId: String, tipo: String, subclave: String): String {
    val sub = subclave.trim()
    return if (sub.isEmpty()) "${productId}__${tipo}" else "${productId}__${tipo}__${sub}"
}

/**
 * Panel lateral de notificaciones del inventario con diseño Apple iPadOS Inset Grouped.
 */
@Composable
fun AlertasSidePanel(
    alertas: List<InventarioAlertasLogic.AlertaProducto>,
    unreadAlertIds: Set<String>,
    readInfoMap: Map<String, String>,
    alertasActualizando: Boolean = false,
    errorAlertas: TraductorErroresHumanos.AvisoHumano? = null,
    onReintentarAlertas: () -> Unit = {},
    errorVistos: TraductorErroresHumanos.AvisoHumano? = null,
    onReintentarVistos: () -> Unit = {},
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    onProductClick: (InventarioAlertasLogic.AlertaProducto) -> Unit,
    onMarkAsRead: (InventarioAlertasLogic.AlertaProducto) -> Unit = {},
    onMarcarTodasLasVistas: () -> Unit = {},
    onAccionAlerta: (InventarioAlertasLogic.AlertaProducto) -> Unit = {},
    etiquetasPendientes: EtiquetasPendientesSede = EtiquetasPendientesSede(),
    onReintentarEtiquetas: () -> Unit = {},
    onMarcarEtiquetasImpresas: (List<MoldeProductos>) -> Unit = {},
    lotesVencidosCount: Int = 0,
    onOpenBarrido: () -> Unit = {}
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            HeaderPanelAlertasApple(
                totalAlertas = alertas.size,
                noLeidas = unreadAlertIds.size,
                totalProductos = alertas.map { it.productId }.distinct().size,
                onMarcarTodas = onMarcarTodasLasVistas,
                onClose = onClose
            )

            HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)

            AccionEtiquetasPendientes(
                estado = etiquetasPendientes,
                onReintentar = onReintentarEtiquetas,
                onMarcarImpresas = onMarcarEtiquetasImpresas
            )

            if (errorVistos != null) {
                AvisoErrorApple(
                    aviso = errorVistos,
                    onReintentar = onReintentarVistos
                )
            }

            if (alertas.isEmpty()) {
                when {
                    errorAlertas != null -> AvisoErrorApple(
                        aviso = errorAlertas,
                        onReintentar = onReintentarAlertas
                    )
                    alertasActualizando -> EstadoCargandoAlertasApple()
                    else -> EstadoVacioAlertasApple()
                }
            } else {
                if (errorAlertas != null) {
                    AvisoErrorApple(
                        aviso = errorAlertas,
                        onReintentar = onReintentarAlertas
                    )
                }

                // Agrupado por producto: un encabezado por producto y una fila por
                // lote/alerta. Así varios lotes del mismo producto no se repiten
                // como filas sueltas idénticas ni se mezclan con otros productos.
                val grupos = alertas.groupBy { it.productId }.entries.toList()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    flingBehavior = recuerdoFlingAppleSuave()
                ) {
                    grupos.forEachIndexed { indiceGrupo, (productId, alertasGrupo) ->
                        val sinLeerGrupo = alertasGrupo.count { alerta ->
                            InventarioAlertasLogic.claveVisto(
                                alerta.productId,
                                alerta.tipo.name,
                                alerta.subclave
                            ) in unreadAlertIds
                        }
                        item(key = "grupo_$productId") {
                            EncabezadoGrupoProducto(
                                nombre = alertasGrupo.firstOrNull()?.productName ?: productId,
                                total = alertasGrupo.size,
                                sinLeer = sinLeerGrupo
                            )
                        }
                        items(
                            items = alertasGrupo,
                            key = { a -> claveFilaAlerta(a.productId, a.tipo.name, a.subclave) }
                        ) { alerta ->
                            val key = InventarioAlertasLogic.claveVisto(
                                alerta.productId,
                                alerta.tipo.name,
                                alerta.subclave
                            )
                            FilaAlertaApple(
                                alerta = alerta,
                                isUnread = key in unreadAlertIds,
                                readTime = readInfoMap[key],
                                onAccion = {
                                    onMarkAsRead(alerta)
                                    onAccionAlerta(alerta)
                                }
                            )
                        }
                        if (indiceGrupo < grupos.lastIndex) {
                            item(key = "sep_$productId") {
                                HorizontalDivider(
                                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 18.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (lotesVencidosCount > 0) {
                HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .toqueApple(onClick = onOpenBarrido)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Barrido de vencidos",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.textoTitulo
                        )
                        Text(
                            text = "$lotesVencidosCount ${if (lotesVencidosCount == 1) "lote vencido" else "lotes vencidos"} por resolver",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = EstiloApple.textoSecundario,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Abrir barrido de vencidos",
                        tint = EstiloApple.textoMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderPanelAlertasApple(
    totalAlertas: Int,
    noLeidas: Int = 0,
    totalProductos: Int = 0,
    onMarcarTodas: () -> Unit = {},
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Alertas",
                color = EstiloApple.textoTitulo,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Barrido consciente y explícito: abrir el panel no marca nada solo.
                if (noLeidas > 0) {
                    Text(
                        text = "Marcar todas",
                        color = EstiloApple.acento,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .toqueApple(onClick = onMarcarTodas)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = "Listo",
                    color = EstiloApple.acento,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .toqueApple(onClick = onClose)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }

        // Una sola línea de situación: total, sin leer y productos. Es el mismo
        // número sin leer que muestra la campana, explicado sin abrir filas.
        if (totalAlertas > 0) {
            val productosTexto = if (totalProductos == 1) "1 producto" else "$totalProductos productos"
            val resumen = when {
                noLeidas == 0 ->
                    "$totalAlertas ${if (totalAlertas == 1) "activa" else "activas"} · $productosTexto"
                noLeidas >= totalAlertas ->
                    "$totalAlertas sin leer · $productosTexto"
                else ->
                    "$totalAlertas activas · $noLeidas sin leer · $productosTexto"
            }
            Text(
                text = resumen,
                color = EstiloApple.textoSecundario,
                fontSize = 12.5.sp,
                style = EstiloApple.auxiliar.copy(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun EncabezadoGrupoProducto(
    nombre: String,
    total: Int,
    sinLeer: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = nombre,
            color = EstiloApple.textoTitulo,
            fontSize = 15.sp,
            fontWeight = if (sinLeer > 0) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = when {
                sinLeer == 0 -> if (total == 1) "1 leída" else "$total leídas"
                sinLeer >= total -> if (total == 1) "1 sin leer" else "$total sin leer"
                else -> "$total alertas · $sinLeer sin leer"
            },
            color = EstiloApple.textoSecundario,
            fontSize = 12.sp,
            style = EstiloApple.auxiliar.copy(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun FilaAlertaApple(
    alerta: InventarioAlertasLogic.AlertaProducto,
    isUnread: Boolean,
    readTime: String?,
    onAccion: () -> Unit
) {
    // El puntico marca lo SIN LEER (su color es la gravedad); la leída no lleva
    // punto y muestra su hora. El nombre del producto vive en el encabezado del
    // grupo: aquí cada fila es un lote o una alerta puntual.
    val colorPunto = when (alerta.severidad) {
        InventarioAlertasLogic.Severidad.CRITICA -> EstiloApple.rojo
        InventarioAlertasLogic.Severidad.ALTA -> EstiloApple.ambar
        else -> EstiloApple.textoMuted
    }
    val tarea = InventarioAlertasLogic.tareaDe(alerta.tipo)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onAccion() }
            .padding(start = 30.dp, end = 18.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(if (isUnread) colorPunto else Color.Transparent, CircleShape)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = alerta.mensaje,
                color = if (isUnread) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = if (isUnread) FontWeight.Medium else FontWeight.Normal,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (!isUnread && !readTime.isNullOrEmpty()) {
                Text(
                    text = "Leída · $readTime",
                    color = EstiloApple.textoMuted,
                    fontSize = 11.5.sp,
                    style = EstiloApple.auxiliar.copy(fontFeatureSettings = "tnum")
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = EstiloApple.acento.copy(alpha = 0.12f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = tarea.etiqueta,
                    color = EstiloApple.acento,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun EstadoCargandoAlertasApple() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CargaApple(size = 20.dp, strokeWidth = 2.2.dp, color = EstiloApple.acento)
        Text(
            text = "Revisando inventario…",
            color = EstiloApple.textoSecundario,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun EstadoVacioAlertasApple() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 72.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = EstiloApple.verde,
            modifier = Modifier.size(34.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Sin alertas pendientes",
            color = EstiloApple.textoTitulo,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Todo tu inventario está al día.",
            color = EstiloApple.textoSecundario,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AvisoErrorApple(
    aviso: TraductorErroresHumanos.AvisoHumano,
    onReintentar: () -> Unit
) {
    Surface(
        color = EstiloApple.rojo.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = aviso.causa,
                color = EstiloApple.textoTitulo,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = aviso.siguientePaso,
                color = EstiloApple.textoSecundario,
                fontSize = 12.sp
            )
            Text(
                text = "Reintentar",
                color = EstiloApple.acento,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .toqueApple(onClick = onReintentar)
            )
        }
    }
}
