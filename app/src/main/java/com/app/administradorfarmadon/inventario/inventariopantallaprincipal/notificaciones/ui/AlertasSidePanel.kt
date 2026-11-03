package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.EtiquetasPendientesSede
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.base_datos.AlertPersistenceManager
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula

/**
 * Clave estable de una fila de alerta para la lista diferida.
 *
 * Identifica cada tarjeta por producto + tipo + detalle (ej: presentación),
 * para que la lista anime y conserve cada fila aunque lleguen muchas alertas.
 * Es solo identidad de fila de Compose: el "visto" por sede sigue siendo dueño
 * de AlertPersistenceManager.readKey (que además limpia "/" para Firestore).
 *
 * @param productId Producto de la alerta.
 * @param tipo Tipo de alerta (nombre del enum).
 * @param subclave Detalle que distingue subcasos (puede ir vacío).
 * @return Clave única y estable de la fila.
 */
fun claveFilaAlerta(productId: String, tipo: String, subclave: String): String {
    val sub = subclave.trim()
    return if (sub.isEmpty()) "${productId}__${tipo}" else "${productId}__${tipo}__${sub}"
}

/**
 * Panel lateral del centro de notificaciones del inventario (tablet).
 *
 * Muestra todas las alertas ordenadas por severidad en una lista diferida con
 * claves estables ([claveFilaAlerta]). Tocar una tarjeta la marca como vista y
 * abre su producto en su pestaña contextual adecuada. Sin alertas, celebra con
 * un estado vacío limpio y amable.
 *
 * Sin foto completa de la sede, las alertas son parciales y el panel lo avisa:
 * cargando con datos previos se distingue del dato final verificado (nunca se
 * celebra "todo en orden" con la foto en viaje). Las fallas de la foto y de
 * los "vistos" se ven con causa y reintento (R19).
 *
 * @param alertas Alertas a mostrar, ya ordenadas por severidad.
 * @param unreadAlertIds Claves de visto aún sin leer.
 * @param readInfoMap Texto de "visto" por clave de alerta.
 * @param alertasActualizando true si la foto completa va en viaje (lo visible es parcial).
 * @param errorAlertas Falla de la foto completa, si la hubo (causa + siguiente paso).
 * @param onReintentarAlertas Qué pasa al tocar Reintentar en el aviso de la foto.
 * @param errorVistos Falla al leer o marcar vistos, si la hubo.
 * @param onReintentarVistos Qué pasa al tocar Reintentar en el aviso de vistos.
 * @param modifier Modificador del contenedor.
 * @param onClose Aviso para cerrar el panel.
 * @param onProductClick Aviso al tocar una alerta (abre su producto en pestaña contextual).
 * @param onMarkAsRead Aviso para marcar una alerta como vista.
 * @param onAccionAlerta Aviso al tocar la tarea de la alerta (registrar entrada,
 *        retirar el lote vencido o ajustar el precio, ya abiertos).
 * @param etiquetasPendientes Tanda de etiquetas por reimprimir de toda la sede.
 * @param onReintentarEtiquetas Vuelve a leer la tanda tras una falla.
 * @param onMarcarEtiquetasImpresas Cierra los avisos de las fichas que salieron impresas.
 */
@Composable
fun AlertasSidePanel(
    alertas: List<InventarioAlertasLogic.AlertaProducto>,
    unreadAlertIds: Set<String>,
    readInfoMap: Map<String, String>,
    alertasActualizando: Boolean = false,
    errorAlertas: com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos.AvisoHumano? = null,
    onReintentarAlertas: () -> Unit = {},
    errorVistos: com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos.AvisoHumano? = null,
    onReintentarVistos: () -> Unit = {},
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    onProductClick: (InventarioAlertasLogic.AlertaProducto) -> Unit,
    onMarkAsRead: (InventarioAlertasLogic.AlertaProducto) -> Unit = {},
    onAccionAlerta: (InventarioAlertasLogic.AlertaProducto) -> Unit = {},
    etiquetasPendientes: EtiquetasPendientesSede = EtiquetasPendientesSede(),
    onReintentarEtiquetas: () -> Unit = {},
    onMarcarEtiquetasImpresas: (List<MoldeProductos>) -> Unit = {}
) {
    // Notificaciones puras: sin filtros (ya filtras en inventario). Muestra todas ordenadas por severidad.

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .background(EstiloApple.fondoAgrupado)
    ) {
        HeaderSeccion(
            totalAlertas = alertas.size,
            productosAfectados = alertas.map { it.productId }.distinct().size,
            onClose = onClose
        )

        // Tanda de etiquetas de los precios que cambiaron: sale de una sola vez,
        // sin entrar ficha por ficha (misma regla que el botón de la ficha).
        AccionEtiquetasPendientes(
            estado = etiquetasPendientes,
            onReintentar = onReintentarEtiquetas,
            onMarcarImpresas = onMarcarEtiquetasImpresas
        )

        if (errorVistos != null) {
            AvisoErrorPanelAlertas(
                aviso = errorVistos,
                onReintentar = onReintentarVistos
            )
        }

        if (alertas.isEmpty()) {
            when {
                errorAlertas != null -> AvisoErrorPanelAlertas(
                    aviso = errorAlertas,
                    onReintentar = onReintentarAlertas
                )
                alertasActualizando -> EstadoCargandoAlertas()
                else -> EmptyAlertsState()
            }
        } else {
            // Con lista en pantalla, la foto en viaje o fallida se avisa arriba:
            // cargando-con-datos se distingue del dato final verificado.
            if (errorAlertas != null) {
                AvisoErrorPanelAlertas(
                    aviso = errorAlertas,
                    onReintentar = onReintentarAlertas
                )
            } else if (alertasActualizando) {
                FilaActualizandoAlertas()
            }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                items(alertas, key = { claveFilaAlerta(it.productId, it.tipo.name, it.subclave) }) { alerta ->
                    val key = AlertPersistenceManager.readKey(alerta.productId, alerta.tipo.name, alerta.subclave)
                    val isUnread = key in unreadAlertIds
                    val readTime = readInfoMap[key]
                    AlertaCardPremium(
                        alerta = alerta,
                        isUnread = isUnread,
                        readTime = readTime,
                        onClick = {
                            onMarkAsRead(alerta)
                            onProductClick(alerta)
                        },
                        onAccion = {
                            onMarkAsRead(alerta)
                            onAccionAlerta(alerta)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Estado de carga del panel cuando aún no hay alertas que mostrar.
 *
 * Se pinta mientras la foto completa va en viaje: dice que se está revisando
 * la sede en vez de celebrar "todo en orden" con datos que aún no llegan.
 */
@Composable
private fun EstadoCargandoAlertas() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 3.dp,
            color = FDColors.Primary
        )
        Text(
            "Revisando toda tu sede…",
            style = FDType.BodySmall.copy(color = FDColors.TextSecondary)
        )
    }
}

/**
 * Fila chica que avisa que las alertas visibles aún se están actualizando.
 *
 * Se pinta sobre la lista cuando la foto completa va en viaje: la persona ve
 * sus alertas con un aviso honesto de que falta la revisión final.
 */
@Composable
private fun FilaActualizandoAlertas() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(13.dp),
            strokeWidth = 2.dp,
            color = FDColors.Primary
        )
        Text(
            "Actualizando…",
            style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
        )
    }
}

/**
 * Aviso de error dentro del panel, con causa y botón Reintentar.
 *
 * Se usa para la foto completa fallida y para los "vistos" fallidos: la causa
 * va en palabras simples (dueño: TraductorErroresHumanos) y el reintento es un
 * botón visible, no un texto perdido.
 *
 * @param aviso Causa en palabras simples + siguiente paso.
 * @param onReintentar Qué pasa al tocar Reintentar.
 */
@Composable
private fun AvisoErrorPanelAlertas(
    aviso: com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos.AvisoHumano,
    onReintentar: () -> Unit
) {
    Surface(
        color = FDColors.Error.copy(alpha = 0.08f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                aviso.causa,
                style = FDType.BodySmall.copy(color = FDColors.TextPrimary, fontWeight = FontWeight.Bold)
            )
            Text(
                aviso.siguientePaso,
                style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
            )
            Button(
                onClick = onReintentar,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FDColors.Primary,
                    contentColor = FDColors.PrimaryText
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text("Reintentar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Encabezado del panel de notificaciones.
 *
 * El número grande cuenta AVISOS (un aviso por lote o por presentación), no
 * productos: lo aclara debajo para que nadie lo compare con la cinta de
 * métricas y crea que le falta mercadería.
 *
 * @param totalAlertas Cuántos avisos hay.
 * @param productosAfectados En cuántos productos distintos.
 * @param onClose Aviso para cerrar el panel.
 */
@Composable
private fun HeaderSeccion(
    totalAlertas: Int,
    productosAfectados: Int,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Notificaciones",
                    style = EstiloApple.tituloGrande,
                    color = FDColors.TextPrimary
                )
                if (totalAlertas > 0) {
                    InsigniaCapsula(
                        texto = "$totalAlertas",
                        color = EstiloApple.acento
                    )
                }
            }
            if (totalAlertas > 0) {
                // El número grande son avisos (uno por lote o presentación):
                // se aclara para que no se compare con los productos de la
                // cinta de métricas y parezca que falta mercadería.
                Text(
                    text = when {
                        productosAfectados == totalAlertas -> "avisos de tu sede"
                        productosAfectados == 1 -> "$totalAlertas avisos en 1 producto"
                        else -> "$totalAlertas avisos en $productosAfectados productos"
                    },
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
                )
            }
        }

        BotonTexto("Listo", onClose)
    }
}

/**
 * Tarjeta de una alerta con su tarea directa.
 *
 * Tocar la tarjeta abre la ficha del producto; el botón de abajo resuelve la
 * alerta de raíz (registrar la entrada que falta, retirar el lote vencido o
 * ajustar el precio) sin que la persona tenga que buscar la pestaña.
 *
 * @param alerta Aviso a mostrar.
 * @param isUnread true si nadie lo ha visto todavía.
 * @param readTime Cuándo se vio, si ya se vio.
 * @param onClick Abre la ficha del producto.
 * @param onAccion Abre la tarea con la que se resuelve la alerta.
 */
@Composable
private fun AlertaCardPremium(
    alerta: InventarioAlertasLogic.AlertaProducto,
    isUnread: Boolean,
    readTime: String?,
    onClick: () -> Unit,
    onAccion: () -> Unit
) {
    val severityColor = when (alerta.severidad) {
        InventarioAlertasLogic.Severidad.CRITICA -> FDColors.Error
        InventarioAlertasLogic.Severidad.ALTA -> FDColors.Warning
        else -> FDColors.Success
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = FDColors.Surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, if (isUnread) severityColor.copy(alpha = 0.5f) else FDColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Surface(
                    color = severityColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = getIconoParaTipo(alerta.tipo),
                        contentDescription = null,
                        tint = severityColor,
                        modifier = Modifier.padding(9.dp)
                    )
                }
                if (isUnread) {
                    Surface(
                        color = severityColor,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(9.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = 3.dp, y = (-3).dp)
                            .border(1.5.dp, FDColors.SurfaceElevated, CircleShape)
                    ) {}
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tipoEtiqueta = when (alerta.tipo) {
                        InventarioAlertasLogic.TipoAlerta.VENCIDO -> "VENCIDO"
                        InventarioAlertasLogic.TipoAlerta.VENCIMIENTO_ILEGIBLE -> "FECHA POR REVISAR"
                        InventarioAlertasLogic.TipoAlerta.VENCIMIENTO_CRITICO -> "VENCIDO HOY"
                        InventarioAlertasLogic.TipoAlerta.VENCIMIENTO_PROXIMO -> "POR VENCER"
                        InventarioAlertasLogic.TipoAlerta.STOCK_AGOTADO -> "AGOTADO"
                        InventarioAlertasLogic.TipoAlerta.STOCK_BAJO -> "STOCK BAJO"
                        InventarioAlertasLogic.TipoAlerta.PENDIENTE_DE_ABASTECIMIENTO -> "POR REPONER"
                        else -> alerta.tipo.name.replace("_", " ")
                    }
                    Surface(
                        color = severityColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(0.5.dp, severityColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = tipoEtiqueta,
                            color = severityColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                // Adaptativo matemático: nombre largo → texto más pequeño, corto → más grande, nunca se aplasta ni salta línea
                val nameLen = alerta.productName.length
                val titleSize = when {
                    nameLen > 28 -> 11.sp
                    nameLen > 22 -> 12.sp
                    nameLen > 16 -> 12.5.sp
                    else -> 13.5.sp
                }
                Text(
                    text = alerta.productName,
                    style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = titleSize, color = FDColors.TextPrimary, letterSpacing = (-0.2).sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Mensaje completo visible sin recortar
                val msgSize = if (alerta.mensaje.length > 38) 11.sp else 12.sp
                Text(
                    text = alerta.mensaje,
                    style = FDType.BodySmall.copy(color = FDColors.TextSecondary, fontSize = msgSize, lineHeight = (msgSize.value * 1.25f).sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!readTime.isNullOrBlank()) {
                    Text(
                        text = "Visto $readTime",
                        style = FDType.Caption.copy(fontSize = 10.sp, color = FDColors.TextTertiary)
                    )
                }

                // La tarea que resuelve la alerta, en un toque y sin buscar pestañas.
                BotonPastilla(
                    texto = InventarioAlertasLogic.tareaDe(alerta.tipo).etiqueta,
                    onClick = onAccion,
                    principal = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun EmptyAlertsState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = FDColors.Success.copy(alpha = 0.12f),
            shape = CircleShape,
            border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.25f)),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = FDColors.Success,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            "TODO EN ORDEN",
            style = FDType.Label.copy(color = FDColors.TextTertiary, letterSpacing = 2.sp)
        )
        Text(
            "No hay alertas pendientes de revisión.",
            style = FDType.BodySmall.copy(textAlign = TextAlign.Center, color = FDColors.TextSecondary),
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

private fun getIconoParaTipo(tipo: InventarioAlertasLogic.TipoAlerta): ImageVector {
    return when (tipo) {
        InventarioAlertasLogic.TipoAlerta.STOCK_AGOTADO -> Icons.Default.RemoveShoppingCart
        InventarioAlertasLogic.TipoAlerta.PENDIENTE_DE_ABASTECIMIENTO -> Icons.Default.AddShoppingCart
        InventarioAlertasLogic.TipoAlerta.STOCK_BAJO -> Icons.Default.Warning
        InventarioAlertasLogic.TipoAlerta.VENCIMIENTO_CRITICO -> Icons.Default.Timer
        InventarioAlertasLogic.TipoAlerta.VENCIMIENTO_PROXIMO -> Icons.Default.Schedule
        InventarioAlertasLogic.TipoAlerta.VENCIDO -> Icons.Default.Block
        InventarioAlertasLogic.TipoAlerta.VENCIMIENTO_ILEGIBLE -> Icons.Default.WarningAmber
        InventarioAlertasLogic.TipoAlerta.MARGEN_BAJO -> Icons.AutoMirrored.Filled.TrendingDown
        InventarioAlertasLogic.TipoAlerta.PRESENTACION_SIN_PRECIO -> Icons.Default.Tag
        InventarioAlertasLogic.TipoAlerta.PRESENTACION_AGOTADA -> Icons.Default.ProductionQuantityLimits
        InventarioAlertasLogic.TipoAlerta.DESACTIVADO_CON_STOCK -> Icons.Default.PauseCircle
    }
}
