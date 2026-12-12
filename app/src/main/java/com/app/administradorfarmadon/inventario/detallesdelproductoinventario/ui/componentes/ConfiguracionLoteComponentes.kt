package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Outbox
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.OperacionesEnCurso
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.SaludVencimientoLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion.TarjetaGestionVencimiento
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.rememberCampoTextoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.DollarSign
import compose.icons.feathericons.Trash2
import compose.icons.feathericons.Truck

internal enum class TabConfiguracionLote(val titulo: String) {
    ACCIONES("Acciones"),
    INFO("Información y origen"),
    MOVIMIENTOS("Movimientos")
}

/**
 * Barra superior translúcida de Configuración de Lote:
 * izquierda (`< Lotes`, código, estado y producto), centro (segmentado 3 pestañas)
 * y derecha (prioridad FEFO).
 */
@Composable
internal fun BarraSuperiorConfiguracionLote(
    lote: LoteProducto,
    producto: MoldeProductos,
    tabActiva: TabConfiguracionLote,
    onTabChange: (TabConfiguracionLote) -> Unit,
    isPrivileged: Boolean,
    esVendible: Boolean,
    esFefoNatural: Boolean,
    esPrioritario: Boolean,
    fefoDesplazado: Boolean,
    prioridadEnCurso: Boolean,
    onDefinirPrioridad: () -> Unit,
    onCerrar: () -> Unit,
    ocultarEstadoDerecha: Boolean = false
) {
    val diasVentana = ProductDetailMapper.diasAlertaVencimientoEfectivo(producto)
    val saludVencimiento = ProductDetailMapper.clasificarVencimientoLote(lote.vencimiento, diasVentana)
    val (estadoTexto, estadoColor) = when {
        lote.retiroLoteActivo -> "Retirado" to EstiloApple.rojo
        lote.cantidadBloqueada > 0.001 -> "Retención parcial" to EstiloApple.ambar
        saludVencimiento == SaludVencimientoLote.VENCIDO -> "Vencido" to EstiloApple.rojo
        saludVencimiento == SaludVencimientoLote.POR_VENCER -> "Por vencer" to EstiloApple.ambar
        saludVencimiento == SaludVencimientoLote.SIN_FECHA -> "Sin fecha" to EstiloApple.textoMuted
        else -> "Vigente" to EstiloApple.verde
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoAgrupado)
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
                // Izquierda: Volver + Título del lote + Estado
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(RoundedCornerShape(50))
                            .background(EstiloApple.fondoTarjeta)
                            .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                            .clickable(enabled = !prioridadEnCurso) { onCerrar() }
                            .padding(start = 10.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Volver a lotes",
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Lotes",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.acento
                        )
                    }

                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Lote ${lote.numero.uppercase()}",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = if (ocultarEstadoDerecha) 15.sp else 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!ocultarEstadoDerecha) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(estadoColor)
                                )
                                Text(
                                    text = estadoTexto,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1
                                )
                            }
                            }
                        }
                        Text(
                            text = producto.nombre.ifBlank { "Producto" },
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Centro: Segmentado de 3 pestañas
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.fondoPista)
                        .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabConfiguracionLote.entries.forEach { tab ->
                        val activa = tab == tabActiva
                        val shape = RoundedCornerShape(if (activa) 15.dp else 50.dp)
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .then(
                                    if (activa) Modifier.shadow(2.dp, shape) else Modifier
                                )
                                .clip(shape)
                                .background(if (activa) EstiloApple.segmentoActivo else Color.Transparent)
                                .clickable { onTabChange(tab) }
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.titulo,
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 14.sp,
                                    fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (activa) FDColors.TextPrimary else FDColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Derecha: Estado / acción FEFO limpio (punto de color + texto neutro)
                Row(
                    modifier = Modifier.weight(if (ocultarEstadoDerecha) 0.0001f else 1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        ocultarEstadoDerecha -> Unit
                        fefoDesplazado && isPrivileged -> BotonPastilla(
                            texto = "Poner primero (FEFO)",
                            onClick = onDefinirPrioridad,
                            habilitado = !prioridadEnCurso,
                            cargando = prioridadEnCurso,
                            destacado = true
                        )
                        esVendible && esPrioritario -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.verde)
                            )
                            Text(
                                text = "En venta primero",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                        esVendible && esFefoNatural && !esPrioritario -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.verde)
                            )
                            Text(
                                text = "Primero por FEFO",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                        esVendible && !esFefoNatural && isPrivileged -> BotonPastilla(
                            texto = "Vender primero",
                            onClick = onDefinirPrioridad,
                            habilitado = !prioridadEnCurso,
                            cargando = prioridadEnCurso
                        )
                    }
                }
    }
}

/**
 * Columna izquierda persistente (33%): Existencia hero, barra proporcional
 * disponibles/retenidas, 2 mini-bloques tonales, 4 datos clave y botón inferior.
 */
@Composable
internal fun TarjetaResumenVivoLote(
    lote: LoteProducto,
    producto: MoldeProductos,
    isPrivileged: Boolean,
    onEditarVencimiento: () -> Unit,
    onVerTodosLosLotes: () -> Unit,
    modifier: Modifier = Modifier
) {
    val total = (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
    val disponibles = if (lote.retiroLoteActivo) 0.0 else lote.cantidad.coerceAtLeast(0.0)
    val retenidas = if (lote.retiroLoteActivo) total else lote.cantidadBloqueada.coerceAtLeast(0.0)
    val totalFisico = (disponibles + retenidas).coerceAtLeast(0.0)

    val fraccionDisp = if (totalFisico > 0.001) (disponibles / totalFisico).toFloat().coerceIn(0f, 1f) else 0f
    val diasRestantes = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
    val costoUnit = when {
        lote.costoCompraUnitario > 0.0 -> lote.costoCompraUnitario
        lote.costoUltimoIngreso > 0.0 -> lote.costoUltimoIngreso
        else -> 0.0
    }
    val costoTotal = costoUnit * (lote.cantidad + lote.cantidadBloqueada)

    val unidadTexto = FormatoCantidadInventario.pluralizarUnidad(
        producto.empaque.ifBlank { producto.unidadBase.ifBlank { "unidad" } }
    ).lowercase()

    val origenTexto = resolverOrigenLegibleLote(lote)

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
            .fillMaxHeight()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = EstiloApple.sombraPanel,
                spotColor = EstiloApple.sombraPanel
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Hero stock
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Existencia en este lote",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatearNumLote(total),
                            style = EstiloApple.tituloGrande.copy(
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-1.2).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = unidadTexto,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }

                // Barra proporcional verde / ámbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.fondoPista),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (fraccionDisp > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(fraccionDisp)
                                .fillMaxHeight()
                                .background(EstiloApple.verde)
                        )
                    }
                    if (1f - fraccionDisp > 0.001f && retenidas > 0.001) {
                        Box(
                            modifier = Modifier
                                .weight((1f - fraccionDisp).coerceAtLeast(0.05f))
                                .fillMaxHeight()
                                .background(EstiloApple.ambar)
                        )
                    }
                }

                // Dos mini bloques neutros: el color del estado vive solo
                // en el punto (7.dp), nunca en el fondo ni en la etiqueta.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.verde)
                            )
                            Text(
                                text = "Disponibles",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextSecondary
                            )
                        }
                        Text(
                            text = formatearNumLote(disponibles),
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.ambar)
                            )
                            Text(
                                text = "Retenidas",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextSecondary
                            )
                        }
                        Text(
                            text = formatearNumLote(retenidas),
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary
                        )
                    }
                }

                // Lista limpia de 4 datos clave
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SeparadorFino()
                    val vtoTexto = buildString {
                        append(lote.vencimiento.ifBlank { "Sin fecha" })
                        if (diasRestantes != null) {
                            append(" · ")
                            append(if (diasRestantes >= 0) "$diasRestantes días" else "Vencido")
                        }
                    }
                    FilaMetaResumenLote(
                        icono = Icons.Outlined.CalendarMonth,
                        titulo = "Vencimiento",
                        valor = vtoTexto,
                        accionTexto = if (isPrivileged) "Editar" else null,
                        onAccion = if (isPrivileged) onEditarVencimiento else null
                    )

                    val costoTexto = if (costoUnit > 0.0) {
                        "${MonedaHelper.formatearSimple(costoUnit)} · Total ${MonedaHelper.formatearSimple(costoTotal)}"
                    } else {
                        "Sin costo registrado"
                    }
                    FilaMetaResumenLote(
                        icono = Icons.Outlined.Payments,
                        titulo = "Costo unitario y total",
                        valor = costoTexto
                    )

                    FilaMetaResumenLote(
                        icono = Icons.Outlined.LocalShipping,
                        titulo = "Proveedor",
                        valor = nombreProveedorVisibleLote(lote)
                    )

                    val docTexto = lote.nroFactura.trim().ifBlank { "Sin documento" }
                    FilaMetaResumenLote(
                        icono = Icons.Outlined.Description,
                        titulo = "Origen y documento",
                        valor = "$origenTexto · $docTexto"
                    )
                    SeparadorFino()
                }
            }

            // Botón suave al pie
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(EstiloApple.fondoPista)
                    .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                    .clickable { onVerTodosLosLotes() }
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Layers,
                    contentDescription = null,
                    tint = FDColors.TextPrimary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Ver todos los lotes",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun FilaMetaResumenLote(
    icono: ImageVector,
    titulo: String,
    valor: String,
    accionTexto: String? = null,
    onAccion: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(EstiloApple.fondoPista),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextTertiary
                )
                Text(
                    text = valor,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (accionTexto != null && onAccion != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(EstiloApple.acento.copy(alpha = 0.11f))
                    .clickable { onAccion() }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = accionTexto,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.acento
                )
            }
        }
    }
}

/**
 * Pestaña 1 (67% derecha): Cuadrícula 2×2 de tarjetas de acción + tira inferior de historial.
 */
@Composable
internal fun PanelAccionesLote(
    lote: LoteProducto,
    producto: MoldeProductos,
    isPrivileged: Boolean,
    onAjusteConteo: () -> Unit,
    onSacarStock: () -> Unit,
    onEntregarMuestra: () -> Unit,
    onRetenerUnidades: () -> Unit,
    onResolverRetencion: () -> Unit,
    onRetirarOReactivar: () -> Unit
) {
    val tieneStock = lote.cantidad > 0.001 || lote.cantidadBloqueada > 0.001
    val tieneRetencion = lote.cantidadBloqueada > 0.001

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Fila 1 de tarjetas 2x2
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TarjetaAccionLote(
                icono = Icons.Outlined.FactCheck,
                colorIcono = EstiloApple.acento,
                titulo = "Ajuste de conteo",
                descripcion = "Corrige la cantidad real contada en el estante.",
                pieTexto = "Corregir cantidad",
                habilitado = isPrivileged && !lote.retiroLoteActivo && tieneStock,
                onClick = onAjusteConteo,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            if (lote.noValorizado) {
                TarjetaAccionLote(
                    icono = Icons.Outlined.CardGiftcard,
                    colorIcono = EstiloApple.indigo,
                    titulo = "Entregar muestra",
                    descripcion = "Entrega gratuita con registro automático en el Kardex.",
                    pieTexto = "Registrar entrega",
                    habilitado = isPrivileged && !lote.retiroLoteActivo && lote.cantidad > 0.001,
                    onClick = onEntregarMuestra,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            } else {
                TarjetaAccionLote(
                    icono = Icons.Outlined.Outbox,
                    colorIcono = EstiloApple.indigo,
                    titulo = "Sacar stock",
                    descripcion = "Registra salida por merma, consumo o devolución.",
                    pieTexto = "Registrar salida",
                    habilitado = isPrivileged && !lote.retiroLoteActivo && lote.cantidad > 0.001,
                    onClick = onSacarStock,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Fila 2 de tarjetas 2x2
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TarjetaAccionLote(
                icono = Icons.Outlined.Lock,
                colorIcono = EstiloApple.ambar,
                titulo = "Retener unidades",
                descripcion = "Aparta unidades para bloquear su venta en caja (POS).",
                pieTexto = "Gestionar retención",
                habilitado = isPrivileged && !lote.retiroLoteActivo && lote.cantidad > 0.001,
                onClick = onRetenerUnidades,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            if (lote.retiroLoteActivo) {
                TarjetaAccionLote(
                    icono = Icons.Outlined.RestartAlt,
                    colorIcono = EstiloApple.verde,
                    titulo = "Reactivar lote",
                    descripcion = "Devuelve este lote a circulación y habilita su venta en caja.",
                    pieTexto = "Ver o reactivar",
                    habilitado = isPrivileged,
                    onClick = onRetirarOReactivar,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            } else {
                TarjetaAccionLote(
                    icono = Icons.Outlined.Block,
                    colorIcono = EstiloApple.rojo,
                    titulo = "Retirar lote",
                    descripcion = "Retira todo el lote de circulación en toda la farmacia.",
                    pieTexto = "Retirar de venta",
                    habilitado = isPrivileged && lote.numero.isNotBlank(),
                    onClick = onRetirarOReactivar,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Acceso dedicado para resolver unidades retenidas o dar destino a un lote retirado con stock
        val unidadesRetiro = (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
        val mostrarResolucion = isPrivileged && (
            (tieneRetencion && !lote.retiroLoteActivo) ||
                (lote.retiroLoteActivo && unidadesRetiro > 0.001)
            )
        if (mostrarResolucion) {
            val cantTexto = FormatoCantidadInventario.formatear(
                if (lote.retiroLoteActivo) unidadesRetiro else lote.cantidadBloqueada,
                producto
            )
            val tituloBanner = if (lote.retiroLoteActivo) {
                "Devolver o dar de baja · $cantTexto bloqueadas"
            } else {
                "Resolver retención · $cantTexto en cuarentena"
            }
            val subtituloBanner = if (lote.retiroLoteActivo) {
                "Registra devolución al proveedor o baja sin reactivar en caja"
            } else {
                "Decide si vuelven a venta, van al proveedor o se dan de baja"
            }
            val colorPunto = if (lote.retiroLoteActivo) EstiloApple.rojo else EstiloApple.ambar
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onResolverRetencion() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colorPunto)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tituloBanner,
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtituloBanner,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaAccionLote(
    icono: ImageVector,
    colorIcono: Color,
    titulo: String,
    descripcion: String,
    pieTexto: String,
    habilitado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
            .shadow(
                elevation = if (habilitado) 3.dp else 0.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = EstiloApple.sombraPanel,
                spotColor = EstiloApple.sombraPanel
            )
            .clip(RoundedCornerShape(24.dp))
            .clickable(enabled = habilitado) { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(colorIcono.copy(alpha = if (habilitado) 0.12f else 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = if (habilitado) colorIcono else FDColors.TextDisabled,
                    modifier = Modifier.size(27.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = titulo,
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (habilitado) FDColors.TextPrimary else FDColors.TextDisabled,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = descripcion,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    ),
                    color = if (habilitado) FDColors.TextSecondary else FDColors.TextDisabled,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SeparadorFino()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pieTexto,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = if (habilitado) FDColors.TextSecondary else FDColors.TextDisabled
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (habilitado) FDColors.TextSecondary else FDColors.TextDisabled,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

/**
 * Pestaña 2 (67% derecha): Información y origen en 2 tarjetas limpias.
 */
@Composable
internal fun PanelInformacionLote(
    lote: LoteProducto,
    producto: MoldeProductos,
    empaquePlural: String,
    isPrivileged: Boolean,
    operacionesEnCurso: OperacionesEnCurso,
    editandoVencimiento: Boolean,
    procesandoVencimiento: Boolean,
    errorVencimiento: String?,
    onIniciarEdicionVencimiento: () -> Unit,
    onCancelarEdicionVencimiento: () -> Unit,
    onConfirmarVencimiento: (String, String) -> Unit,
    onRetenerMas: () -> Unit,
    onAbrirAnulacion: () -> Unit,
    onGuardarObservaciones: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit,
    onAbrirCorreccionCosto: () -> Unit,
    onAbrirCambioProveedor: () -> Unit
) {
    // La tarjeta de vencimiento pide acercarse cuando crece (selector y
    // motivos): el panel se desplaza solo hasta mostrar su botón de revisión.
    val desplazamientoPanel = rememberScrollState()
    val alcancePanel = rememberCoroutineScope()
    LaunchedEffect(editandoVencimiento) {
        if (editandoVencimiento) {
            desplazamientoPanel.animateScrollTo(0)
        }
    }
    val diasVentana = ProductDetailMapper.diasAlertaVencimientoEfectivo(producto)
    val diasRestantes = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
    val saludVencimiento = ProductDetailMapper.clasificarVencimientoLote(lote.vencimiento, diasVentana)
    val costoUnit = when {
        lote.costoCompraUnitario > 0.0 -> lote.costoCompraUnitario
        lote.costoUltimoIngreso > 0.0 -> lote.costoUltimoIngreso
        else -> 0.0
    }
    val origenTexto = resolverOrigenLegibleLote(lote)

    // Editores inline de esta pestaña: su estado vive aquí, atado al lote
    // abierto, y el error de cada guardado se muestra en su propia tarjeta.
    var editandoObservaciones by remember(lote.claveIdentidad) { mutableStateOf(false) }
    var errorObservaciones by remember(lote.claveIdentidad) { mutableStateOf<String?>(null) }

    val pagoTexto = buildString {
        append(lote.condicionPago.trim().ifBlank { "CONTADO" })
        append(" · ")
        append(lote.estadoPago.trim().ifBlank { "PAGADO" })
        if (lote.fechaVencimientoPago.isNotBlank()) {
            append(" · vence ")
            append(lote.fechaVencimientoPago.trim())
        }
    }
    val registradoPorTexto = listOf(
        lote.createdByUserName.trim().ifBlank { lote.createdByUserId.trim() },
        lote.createdAt.trim()
    ).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null }
    val impuestosTexto = buildList {
        if (lote.iva > 0.001) add("IVA ${MonedaHelper.formatearSimple(lote.iva)}")
        if (lote.descuentos > 0.001) add("Descuentos ${MonedaHelper.formatearSimple(lote.descuentos)}")
        lote.retenciones.forEach { (clave, monto) ->
            if (monto > 0.001) add("$clave ${MonedaHelper.formatearSimple(monto)}")
        }
    }.joinToString(" · ").ifBlank { null }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(desplazamientoPanel),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Bloque 1: Vencimiento y trazabilidad
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .weight(1f)
                .shadow(3.dp, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Vencimiento y trazabilidad",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary
                    )
                    if (diasRestantes != null) {
                        // Pastilla neutra: el color del estado vive solo en
                        // el punto; el texto va en tinta principal.
                        val colorDias = when (saludVencimiento) {
                            SaludVencimientoLote.VENCIDO -> EstiloApple.rojo
                            SaludVencimientoLote.POR_VENCER -> EstiloApple.ambar
                            SaludVencimientoLote.VIGENTE -> EstiloApple.verde
                            SaludVencimientoLote.SIN_FECHA -> EstiloApple.textoMuted
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(EstiloApple.fondoPista)
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(colorDias)
                            )
                            Text(
                                text = when {
                                    diasRestantes < 0 -> "Vencido"
                                    diasRestantes == 0 -> "Vence hoy"
                                    else -> "$diasRestantes días"
                                },
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = FDColors.TextPrimary
                            )
                        }
                    }
                }

                if (editandoVencimiento) {
                    TarjetaGestionVencimiento(
                        vencimientoActual = lote.vencimiento,
                        editando = true,
                        procesando = procesandoVencimiento || operacionesEnCurso.correccionVencimiento,
                        error = errorVencimiento,
                        numeroLote = lote.numero,
                        onIniciarEdicion = onIniciarEdicionVencimiento,
                        onCancelar = onCancelarEdicionVencimiento,
                        onConfirmar = onConfirmarVencimiento,
                        onSolicitarScroll = {
                            alcancePanel.launch {
                                desplazamientoPanel.animateScrollTo(
                                    desplazamientoPanel.maxValue
                                )
                            }
                        }
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilaDatoInfoLote("Código de lote", lote.numero.uppercase())
                        SeparadorFino()
                        FilaDatoInfoLote(
                            etiqueta = "Vencimiento",
                            valor = lote.vencimiento.ifBlank { "Sin fecha registrada" }
                        )
                        SeparadorFino()
                        FilaDatoInfoLote(
                            etiqueta = "Estado sanitario",
                            valor = if (lote.cantidadBloqueada > 0.001) {
                                "${FormatoCantidadInventario.formatear(lote.cantidadBloqueada, producto)} retenidas"
                            } else {
                                "Sin retenciones"
                            }
                        )
                        if (lote.cantidadBloqueada > 0.001 && lote.motivoBloqueo.isNotBlank()) {
                            SeparadorFino()
                            FilaDatoInfoLote("Motivo de retención", lote.motivoBloqueo.trim())
                        }
                        SeparadorFino()
                        FilaDatoInfoLote(
                            etiqueta = "Observaciones",
                            valor = lote.observaciones.trim().ifBlank { "Sin observaciones" }
                        )
                    }

                    if (isPrivileged) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BotonPastilla(
                                texto = "Corregir vencimiento",
                                onClick = onIniciarEdicionVencimiento,
                                destacado = true
                            )
                            if (lote.cantidad > 0.001 && !lote.retiroLoteActivo) {
                                BotonPastilla(
                                    texto = "Retener unidades",
                                    onClick = onRetenerMas
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BotonPastilla(
                                texto = if (lote.observaciones.isBlank()) "Agregar nota" else "Editar nota",
                                onClick = {
                                    errorObservaciones = null
                                    editandoObservaciones = !editandoObservaciones
                                },
                                habilitado = !operacionesEnCurso.guardandoObservaciones
                            )
                        }
                    }
                }

                if (editandoObservaciones) {
                    EditorObservacionesLote(
                        textoInicial = lote.observaciones,
                        procesando = operacionesEnCurso.guardandoObservaciones,
                        error = errorObservaciones,
                        onCancelar = { editandoObservaciones = false },
                        onGuardar = { texto ->
                            onGuardarObservaciones(lote, texto) { res ->
                                if (res.isSuccess) {
                                    editandoObservaciones = false
                                } else {
                                    errorObservaciones = res.exceptionOrNull()?.message
                                        ?: "No se pudo guardar la nota."
                                }
                            }
                        }
                    )
                }
            }
        }

        // Bloque 2: Origen, proveedor y costo
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .weight(1f)
                .shadow(3.dp, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Origen, proveedor y costo",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilaDatoInfoLote("Origen del ingreso", origenTexto)
                    SeparadorFino()
                    FilaDatoInfoLote("Proveedor", nombreProveedorVisibleLote(lote))
                    SeparadorFino()
                    FilaDatoInfoLote("Documento / Factura", lote.nroFactura.trim().ifBlank { "S/F" })
                    SeparadorFino()
                    FilaDatoInfoLote(
                        etiqueta = "Costo unitario",
                        valor = if (costoUnit > 0.0) MonedaHelper.formatearSimple(costoUnit) else "Sin costo"
                    )
                    SeparadorFino()
                    FilaDatoInfoLote("Pago", pagoTexto)
                    if (registradoPorTexto != null) {
                        SeparadorFino()
                        FilaDatoInfoLote("Registrado por", registradoPorTexto)
                    }
                    if (impuestosTexto != null) {
                        SeparadorFino()
                        FilaDatoInfoLote("Impuestos y descuentos", impuestosTexto)
                    }
                    if (lote.reclamoId.isNotBlank()) {
                        SeparadorFino()
                        FilaDatoInfoLote("Reclamo de origen", lote.reclamoId.trim())
                    }
                }

                if (isPrivileged) {
                    Surface(
                        color = EstiloApple.fondoSubbloque,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            FilaAccionLoteInfo(
                                icono = FeatherIcons.DollarSign,
                                titulo = "Corregir costo",
                                subtitulo = if (costoUnit > 0.0) MonedaHelper.formatearSimple(costoUnit) else "Sin costo",
                                onClick = { onAbrirCorreccionCosto() }
                            )
                            SeparadorFino()
                            FilaAccionLoteInfo(
                                icono = FeatherIcons.Truck,
                                titulo = if (loteSinProveedor(lote)) "Asignar proveedor" else "Cambiar proveedor",
                                subtitulo = nombreProveedorVisibleLote(lote),
                                onClick = { onAbrirCambioProveedor() }
                            )
                        }
                    }
                        val yaVendio = lote.ventasRegistradas > 0.001
                        val esFacturaFormal = ProductoParser.esFacturaFormal(lote.nroFactura)
                        val tieneCuarentena = lote.cantidadBloqueada > 0.001

                        when {
                            yaVendio -> Text(
                                text = "Ingreso no anulable: ya tiene ventas registradas.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextTertiary
                            )
                            esFacturaFormal -> Text(
                                text = "Compra formal: se anula desde Compras.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextTertiary
                            )
                            tieneCuarentena -> Text(
                                text = "Libera la retención antes de anular este ingreso.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextTertiary
                            )
                            else -> Surface(
                                color = EstiloApple.fondoSubbloque,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilaAccionLoteInfo(
                                    icono = FeatherIcons.Trash2,
                                    titulo = "Anular ingreso",
                                    subtitulo = null,
                                    colorIcono = EstiloApple.rojo,
                                    colorTitulo = EstiloApple.rojo,
                                    onClick = { onAbrirAnulacion() }
                                )
                            }
                        }
                }
            }
        }
    }
}

@Composable
private fun FilaDatoInfoLote(
    etiqueta: String,
    valor: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
            color = FDColors.TextSecondary
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = valor,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Dice si el lote todavía no tiene proveedor asignado. El alta sin compra
 * guarda el texto "Sin proveedor identificado" como marcador, así que un
 * nombre con ese texto (sin id) también cuenta como sin proveedor: la
 * acción correcta ahí es asignar, no cambiar.
 */
internal fun loteSinProveedor(lote: LoteProducto): Boolean {
    val nombre = lote.proveedorNombre.trim()
    val esMarcador = nombre.isBlank() ||
        nombre.equals("Sin proveedor identificado", ignoreCase = true) ||
        nombre.equals("Sin proveedor", ignoreCase = true) ||
        nombre.equals("Sin especificar", ignoreCase = true)
    return esMarcador && lote.proveedorId.isBlank()
}

/** Nombre visible del proveedor del lote, sin marcadores internos a la vista. */
internal fun nombreProveedorVisibleLote(lote: LoteProducto): String {
    val nombre = lote.proveedorNombre.trim()
    val esMarcador = nombre.isBlank() ||
        nombre.equals("Sin proveedor identificado", ignoreCase = true) ||
        nombre.equals("Sin proveedor", ignoreCase = true) ||
        nombre.equals("Sin especificar", ignoreCase = true)
    return if (esMarcador) "Sin proveedor" else nombre
}

internal fun resolverOrigenLegibleLote(lote: LoteProducto): String {
    val origenDeclarado = lote.origen.trim().uppercase()
    val origenCanonico = when {
        lote.esCanje || lote.reclamoId.isNotBlank() -> "CANJE"
        ProductoParser.esFacturaFormal(lote.nroFactura) -> "COMPRA"
        origenDeclarado == "SOBRANTE" && lote.costoCompraUnitario > 0.0 -> "COMPRA"
        else -> origenDeclarado
    }
    return when (origenCanonico) {
        "CANJE" -> "Reposición"
        "COMPRA" -> "Compra"
        "RECEPCION_PEDIDO" -> "Compra recibida"
        "INGRESO_DIRECTO" -> "Ingreso directo"
        "MUESTRA", "DONACION" -> "Muestra o donación"
        "INVENTARIO_INICIAL" -> "Carga inicial"
        "SOBRANTE" -> "Sobrante"
        else -> lote.origen.trim().ifBlank { "Ingreso" }
    }
}

private fun formatearNumLote(valor: Double): String =
    if (valor % 1.0 == 0.0) valor.toLong().toString()
    else String.format(Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')

/**
 * Fila de acción agrupada estilo Ajustes iOS: insignia Feather discreta,
 * título + subtítulo breve y chevron limpio. Une costo, proveedor y
 * anulación en un solo lenguaje visual, sin pastillas ni menús flotantes.
 */
@Composable
private fun FilaAccionLoteInfo(
    icono: ImageVector,
    titulo: String,
    subtitulo: String?,
    colorIcono: Color = EstiloApple.acento,
    colorTitulo: Color = FDColors.TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colorIcono.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = colorIcono,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = colorTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitulo != null) {
                Text(
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = FeatherIcons.ChevronRight,
            contentDescription = null,
            tint = FDColors.TextTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Editor inline de la nota libre del lote, dentro de su propia tarjeta.
 * La nota se guarda con un toque y el error queda aquí mismo, sin saltar
 * a otro panel.
 */
@Composable
private fun EditorObservacionesLote(
    textoInicial: String,
    procesando: Boolean,
    error: String?,
    onCancelar: () -> Unit,
    onGuardar: (String) -> Unit
) {
    var texto by remember(textoInicial) { mutableStateOf(textoInicial) }
    val campo = rememberCampoTextoViora(
        idCampo = "cfg_lote_observaciones",
        valorActual = texto
    )
    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Nota del lote",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            BasicTextField(
                value = campo.value,
                onValueChange = { nuevo ->
                    campo.onValueChange(nuevo)
                    texto = nuevo.text
                },
                enabled = !procesando,
                minLines = 2,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                textStyle = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp, color = FDColors.TextPrimary),
                cursorBrush = SolidColor(EstiloApple.acento),
                modifier = Modifier
                    .fillMaxWidth()
                    .visibleSobreTeclado(90.dp)
                    .vioraKeyboard(
                        idCampo = "cfg_lote_observaciones",
                        etiqueta = "Nota del lote",
                        valorActual = texto,
                        modo = ModoTecladoViora.ALFANUMERICO,
                        habilitado = !procesando,
                        alCambiarValor = { txt -> texto = txt }
                    ),
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (texto.isEmpty()) {
                            Text(
                                text = "Escribe una nota visible para el equipo…",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                        inner()
                    }
                }
            )
            if (error != null) {
                Text(
                    text = error,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.rojo
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BotonPastilla(
                    texto = "Cancelar",
                    onClick = onCancelar,
                    habilitado = !procesando
                )
                BotonPastilla(
                    texto = "Guardar nota",
                    onClick = { onGuardar(texto) },
                    destacado = true,
                    cargando = procesando,
                    habilitado = !procesando
                )
            }
        }
    }
}
