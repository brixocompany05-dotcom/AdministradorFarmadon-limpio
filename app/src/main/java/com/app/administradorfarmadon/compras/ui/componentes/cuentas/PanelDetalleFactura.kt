package com.app.administradorfarmadon.compras.ui.componentes.cuentas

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual
import com.app.administradorfarmadon.compras.logica.InfoVencimientoHumano
import com.app.administradorfarmadon.compras.logica.calcularVencimientoHumano
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualFactura
import com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor
import com.app.administradorfarmadon.compras.logica.facturaConEstadoSinRespaldo
import com.app.administradorfarmadon.compras.logica.facturaSaldada
import com.app.administradorfarmadon.compras.logica.formatearCantidadFactura
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.AbonoFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TextoAutoAjustadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import compose.icons.FeatherIcons
import compose.icons.feathericons.X
import java.util.Locale

/**
 * Panel inspector de detalle de una factura de compra bajo el estándar 2026
 * Apple (`12-cerebro-diseno` §R31 & §R32).
 *
 * Flujo único continuo, sin pestañas internas ni íconos decorativos:
 * 1. Cabecera limpia (N° de factura, punto de estado, proveedor y cierre `×`).
 * 2. Bloque de balance (Total, Abonado, Saldo + barra fina).
 * 3. Datos esenciales del documento (Emisión, Vencimiento, Condición, Orden).
 * 4. Productos facturados en el mismo flujo.
 * 5. Pagos y notas de crédito aplicados (si existen).
 * 6. Pie fijo limpio con acciones reales de texto (Anular, Nota de crédito, Registrar pago).
 */
@Composable
fun PanelDetalleFactura(
    factura: FacturaCompra?,
    simboloMoneda: String,
    procesandoPago: Boolean,
    procesandoNotaCredito: Boolean = false,
    autorizadoPlata: Boolean = true,
    onAbrirDialogoAbono: (FacturaCompra) -> Unit,
    onAbrirDialogoProrroga: (FacturaCompra) -> Unit,
    onAbrirDialogoNotaCredito: (FacturaCompra) -> Unit,
    onAbrirDialogoAnular: (FacturaCompra) -> Unit,
    onAnularAbono: (facturaId: String, abonoId: String) -> Unit = { _, _ -> },
    mostrarVolver: Boolean = false,
    onVolver: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var abonoParaAnular by remember(factura?.id) { mutableStateOf<AbonoFactura?>(null) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoTarjeta)
    ) {
        if (factura == null) {
            FacturaSinSeleccion()
        } else {
            DetalleFacturaDocumentoUnico(
                factura = factura,
                simboloMoneda = simboloMoneda,
                procesandoPago = procesandoPago,
                procesandoNotaCredito = procesandoNotaCredito,
                autorizadoPlata = autorizadoPlata,
                onAbrirDialogoAbono = onAbrirDialogoAbono,
                onAbrirDialogoProrroga = onAbrirDialogoProrroga,
                onAbrirDialogoNotaCredito = onAbrirDialogoNotaCredito,
                onAbrirDialogoAnular = onAbrirDialogoAnular,
                onAnularAbono = { abono -> abonoParaAnular = abono },
                onCerrar = onVolver
            )
        }
    }

    val abono = abonoParaAnular
    if (abono != null && factura != null) {
        AlertaApple(
            titulo = "¿Anular este pago?",
            mensaje = "El pago de ${formatoMonedaDetalle(simboloMoneda, abono.monto)} " +
                "quedará marcado como anulado y la factura volverá a mostrar su saldo real.",
            textoPrimario = "Anular pago",
            onPrimario = {
                abonoParaAnular = null
                onAnularAbono(factura.id, abono.id)
            },
            colorIcono = EstiloApple.rojo,
            textoSecundario = "Cancelar",
            onSecundario = { abonoParaAnular = null },
            destructiva = true
        )
    }
}

@Composable
private fun FacturaSinSeleccion() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Selecciona una factura",
                style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Toca un comprobante para revisar sus productos y pagos.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DetalleFacturaDocumentoUnico(
    factura: FacturaCompra,
    simboloMoneda: String,
    procesandoPago: Boolean,
    procesandoNotaCredito: Boolean,
    autorizadoPlata: Boolean,
    onAbrirDialogoAbono: (FacturaCompra) -> Unit,
    onAbrirDialogoProrroga: (FacturaCompra) -> Unit,
    onAbrirDialogoNotaCredito: (FacturaCompra) -> Unit,
    onAbrirDialogoAnular: (FacturaCompra) -> Unit,
    onAnularAbono: (AbonoFactura) -> Unit,
    onCerrar: () -> Unit
) {
    val scroll = rememberScrollState()
    LaunchedEffect(factura.id) {
        scroll.scrollTo(0)
    }

    val estadoVisual = clasificarEstadoVisualFactura(factura)
    val colorEstado = colorEstadoFacturaVisual(estadoVisual)
    val vencimiento = calcularVencimientoHumano(factura)
    val saldo = factura.saldoPendienteReal
    val total = factura.totalEfectivo
    val abonado = factura.totalAbonadoReal
    val saldada = facturaSaldada(factura)
    val sinRespaldo = facturaConEstadoSinRespaldo(factura)
    val esPagada = saldada && !factura.esSinTotalFijo
    val esContado = factura.esContado
    val esAnulada = factura.esAnulada
    val sinMonto = estadoVisual == EstadoFacturaVisual.SIN_MONTO

    val sinTotalFijoCubierta = factura.esSinTotalFijo && saldo <= 0.01 && abonado > 0.01

    val estadoMostrado = when {
        sinRespaldo -> "Revisar"
        saldada && (estadoVisual == EstadoFacturaVisual.PENDIENTE ||
            estadoVisual == EstadoFacturaVisual.VENCIDA ||
            estadoVisual == EstadoFacturaVisual.CONTADO_VENCIDO) -> "Pagada"
        factura.esSinTotalFijo && sinTotalFijoCubierta -> "Pagada · entrega parcial"
        factura.esSinTotalFijo -> "Por pagar · entrega parcial"
        estadoVisual == EstadoFacturaVisual.PENDIENTE -> "Por pagar"
        else -> estadoVisual.rotulo
    }
    val colorMostrado = when {
        sinRespaldo -> EstiloApple.ambar
        saldada && (estadoVisual == EstadoFacturaVisual.PENDIENTE ||
            estadoVisual == EstadoFacturaVisual.VENCIDA ||
            estadoVisual == EstadoFacturaVisual.CONTADO_VENCIDO) -> EstiloApple.verde
        factura.esSinTotalFijo && sinTotalFijoCubierta -> EstiloApple.verde
        else -> colorEstado
    }
    val puedeProrrogar = autorizadoPlata && !esAnulada && !esContado && !esPagada && !sinRespaldo && !sinMonto

    Column(modifier = Modifier.fillMaxWidth()) {
        // ── 1. Cabecera limpia (sin íconos innecesarios) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = factura.numeroFactura.ifBlank { "Factura S/N" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.3).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(colorMostrado)
                        )
                        Text(
                            text = estadoMostrado,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = colorMostrado,
                            maxLines = 1
                        )
                    }
                }

                val metaProveedor = buildString {
                    append(factura.proveedorNombre.ifBlank { "Proveedor sin nombre" })
                    if (factura.rucProveedor.isNotBlank()) {
                        append(" · RUC ")
                        append(factura.rucProveedor)
                    }
                }
                TextoAutoAjustadoApple(
                    texto = metaProveedor,
                    tamanoMax = 12.5.sp,
                    tamanoMin = 10.sp,
                    color = FDColors.TextSecondary,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BotonGuiaDirecta(tutorialId = "compras_facturas_pagar")

                if (puedeProrrogar) {
                    Surface(
                        shape = CircleShape,
                        color = EstiloApple.fondoPista,
                        modifier = Modifier
                            .clip(CircleShape)
                            .toqueApple(enabled = !procesandoPago) { onAbrirDialogoProrroga(factura) }
                    ) {
                        Text(
                            text = "Prorrogar",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = EstiloApple.fondoPista,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .toqueApple(enabled = true, onClick = onCerrar)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = "Cerrar detalle",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 0.5.dp)

        // ── Contenido único ordenado de arriba hacia abajo (sin pestañas) ──
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // ── 2. Bloque de Balance (Total, Abonado, Saldo + barra) ──
            BloqueBalanceFactura(
                factura = factura,
                estadoVisual = estadoVisual,
                saldo = saldo,
                total = total,
                abonado = abonado,
                simboloMoneda = simboloMoneda
            )

            // ── 3. Datos del documento (grilla limpia 2x2) ──
            BloqueDatosDocumento(
                factura = factura,
                vencimiento = vencimiento
            )

            // ── 4. Productos facturados (en el mismo orden, directo) ──
            BloqueProductosFactura(
                items = factura.items,
                simboloMoneda = simboloMoneda
            )

            // ── 5. Pagos, notas de crédito o anulación (si existen) ──
            BloquePagosYAjustes(
                factura = factura,
                simboloMoneda = simboloMoneda,
                autorizadoPlata = autorizadoPlata,
                onAnularAbono = onAnularAbono
            )
        }

        // ── 6. Pie fijo limpio (solo acciones reales necesarias, sin íconos) ──
        if (autorizadoPlata) {
            PieAccionesLimpias(
                factura = factura,
                estadoVisual = estadoVisual,
                procesandoPago = procesandoPago,
                procesandoNotaCredito = procesandoNotaCredito,
                onAbrirDialogoAbono = onAbrirDialogoAbono,
                onAbrirDialogoNotaCredito = onAbrirDialogoNotaCredito,
                onAbrirDialogoAnular = onAbrirDialogoAnular
            )
        }
    }
}

private data class ResumenBalanceDetalle(
    val etiquetaPrincipal: String,
    val montoPrincipal: String,
    val colorPrincipal: Color,
    val sublinea: String
)

@Composable
private fun BloqueBalanceFactura(
    factura: FacturaCompra,
    estadoVisual: EstadoFacturaVisual,
    saldo: Double,
    total: Double,
    abonado: Double,
    simboloMoneda: String
) {
    val esAnulada = estadoVisual == EstadoFacturaVisual.ANULADA
    val sinMonto = estadoVisual == EstadoFacturaVisual.SIN_MONTO
    val totalPapel = factura.totalPapel.coerceAtLeast(total)
    val ajustes = factura.totalAjustes.coerceAtLeast(0.0)
    val estaSaldada = !esAnulada && !sinMonto && saldo <= 0.01

    val resumen = when {
        esAnulada -> ResumenBalanceDetalle(
            etiquetaPrincipal = "Comprobante anulado",
            montoPrincipal = formatoMonedaDetalle(simboloMoneda, 0.0),
            colorPrincipal = FDColors.TextTertiary,
            sublinea = if (totalPapel > 0.01) "Importe original: ${formatoMonedaDetalle(simboloMoneda, totalPapel)}" else "Sin deuda vigente"
        )
        sinMonto -> ResumenBalanceDetalle(
            etiquetaPrincipal = "Sin monto registrado",
            montoPrincipal = "—",
            colorPrincipal = FDColors.TextTertiary,
            sublinea = "Completa el importe desde una entrega o nota"
        )
        estaSaldada -> {
            val notaResumen = when {
                factura.esSinTotalFijo -> "Cubierto lo recibido hasta hoy"
                ajustes > 0.01 && abonado > 0.01 -> "Abonado ${formatoMonedaDetalle(simboloMoneda, abonado)} · NC ${formatoMonedaDetalle(simboloMoneda, ajustes)}"
                ajustes > 0.01 -> "Cubierta con nota de crédito"
                factura.esCubiertaPorCredito -> "Cubierta con saldo a favor"
                else -> "Sin deuda pendiente"
            }
            ResumenBalanceDetalle(
                etiquetaPrincipal = "Total comprobante",
                montoPrincipal = formatoMonedaDetalle(simboloMoneda, total),
                colorPrincipal = EstiloApple.verde,
                sublinea = notaResumen
            )
        }
        else -> {
            val detalleParcial = buildString {
                if (abonado > 0.01 || ajustes > 0.01) {
                    append("De ${formatoMonedaDetalle(simboloMoneda, totalPapel)}")
                    if (abonado > 0.01) append(" · Abonado ${formatoMonedaDetalle(simboloMoneda, abonado)}")
                    if (ajustes > 0.01) append(" · NC ${formatoMonedaDetalle(simboloMoneda, ajustes)}")
                } else {
                    append(if (factura.esContado) "Pendiente de pago al contado" else "Pendiente de pago")
                }
            }
            ResumenBalanceDetalle(
                etiquetaPrincipal = "Por pagar",
                montoPrincipal = formatoMonedaDetalle(simboloMoneda, saldo),
                colorPrincipal = if (estadoVisual == EstadoFacturaVisual.VENCIDA || estadoVisual == EstadoFacturaVisual.CONTADO_VENCIDO) {
                    EstiloApple.rojo
                } else {
                    EstiloApple.ambar
                },
                sublinea = detalleParcial
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EstiloApple.fondoPista.copy(alpha = 0.7f),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = resumen.etiquetaPrincipal,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                    color = FDColors.TextSecondary
                )
                Text(
                    text = resumen.sublinea,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                    color = if (estaSaldada) EstiloApple.verde else FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = resumen.montoPrincipal,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = resumen.colorPrincipal,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BloqueDatosDocumento(
    factura: FacturaCompra,
    vencimiento: InfoVencimientoHumano
) {
    val emision = factura.fechaEmision.ifBlank { factura.fechaRegistro.ifBlank { "—" } }
    val ordenTexto = factura.pedidoNumeroOrden.ifBlank { "Registro directo" }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (factura.esContado) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    CeldaDato(
                        etiqueta = "Emisión",
                        valor = emision,
                        modifier = Modifier.weight(1f)
                    )
                    DivisorVerticalCelda()
                    CeldaDato(
                        etiqueta = "Forma de pago",
                        valor = "Al contado",
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.30f), thickness = 0.5.dp)
                CeldaDato(
                    etiqueta = "Orden vinculada",
                    valor = ordenTexto,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                val venceTexto = when {
                    factura.esAnulada -> "—"
                    factura.fechaVencimientoPago.isNotBlank() -> factura.fechaVencimientoPago
                    else -> "—"
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    CeldaDato(
                        etiqueta = "Emisión",
                        valor = emision,
                        modifier = Modifier.weight(1f)
                    )
                    DivisorVerticalCelda()
                    CeldaDato(
                        etiqueta = "Vencimiento",
                        valor = venceTexto,
                        colorValor = if (vencimiento.esVencido && !factura.esAnulada) EstiloApple.rojo else FDColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.30f), thickness = 0.5.dp)
                Row(modifier = Modifier.fillMaxWidth()) {
                    CeldaDato(
                        etiqueta = "Condición",
                        valor = factura.condicionPago.ifBlank { "Crédito" },
                        modifier = Modifier.weight(1f)
                    )
                    DivisorVerticalCelda()
                    CeldaDato(
                        etiqueta = "Orden vinculada",
                        valor = ordenTexto,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CeldaDato(
    etiqueta: String,
    valor: String,
    colorValor: Color = FDColors.TextPrimary,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
            color = FDColors.TextTertiary
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = colorValor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DivisorVerticalCelda() {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .height(54.dp)
            .background(EstiloApple.separador.copy(alpha = 0.30f))
    )
}

@Composable
private fun BloqueProductosFactura(
    items: List<ItemFacturaCompra>,
    simboloMoneda: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Productos",
                style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            Text(
                text = "${items.size} ${if (items.size == 1) "producto" else "productos"}",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                color = FDColors.TextTertiary
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (items.isEmpty()) {
                Text(
                    text = "Sin productos detallados",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = FDColors.TextTertiary,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    items.forEachIndexed { index, item ->
                        FilaProductoCompacta(item = item, simboloMoneda = simboloMoneda)
                        if (index < items.lastIndex) {
                            HorizontalDivider(
                                color = EstiloApple.separador.copy(alpha = 0.28f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaProductoCompacta(
    item: ItemFacturaCompra,
    simboloMoneda: String
) {
    val usaPresentacion = item.factorContenido > 0.0 && item.cantidadComprada > 0.0
    val presentacion = CalculoFinancieroFactura.nombrePresentacionVisible(item.empaque).ifBlank { "und" }
    val cantidadNum = if (usaPresentacion) item.cantidadComprada else item.cantidadTotal
    val unidadTexto = if (kotlin.math.abs(cantidadNum - 1.0) < 0.0001) {
        presentacion.lowercase()
    } else {
        FormatoCantidadInventario.pluralizarUnidad(presentacion).lowercase()
    }
    val costoUnit = when {
        usaPresentacion && item.cantidadComprada > 0.0 && item.costoTotal > 0.0 -> item.costoTotal / item.cantidadComprada
        item.costoUnitario > 0.0 -> item.costoUnitario
        item.cantidadTotal > 0.0 && item.costoTotal > 0.0 -> item.costoTotal / item.cantidadTotal
        else -> 0.0
    }
    val detalleLinea = buildString {
        append("${formatearCantidadFactura(cantidadNum)} $unidadTexto")
        if (kotlin.math.abs(cantidadNum - 1.0) > 0.001) {
            append(" × ${formatoMonedaDetalle(simboloMoneda, costoUnit)}")
        }
        if (item.loteNumero.isNotBlank()) {
            append(" · Lote ${item.loteNumero}")
        }
        if (item.vencimiento.isNotBlank()) {
            append(" · ${item.vencimiento}")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.productoNombre.ifBlank { "Producto" },
                style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detalleLinea,
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                color = FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = formatoMonedaDetalle(simboloMoneda, item.costoTotal),
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun BloquePagosYAjustes(
    factura: FacturaCompra,
    simboloMoneda: String,
    autorizadoPlata: Boolean,
    onAnularAbono: (AbonoFactura) -> Unit
) {
    val hayAbonos = factura.abonos.isNotEmpty()
    val hayAjustes = factura.ajustesFactura.isNotEmpty()
    val hayAnulacion = factura.esAnulada && (factura.motivoAnulacion.isNotBlank() || factura.anuladoPorNombre.isNotBlank())

    if (!hayAbonos && !hayAjustes && !hayAnulacion) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Pagos y ajustes",
            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (hayAnulacion) {
                    val infoAnul = listOf(factura.anuladoPorNombre, factura.anuladoElLegible, factura.motivoAnulacion)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    Text(
                        text = "Anulada: $infoAnul",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = EstiloApple.rojo,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                    )
                    if (hayAbonos || hayAjustes) {
                        HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.28f), thickness = 0.5.dp)
                    }
                }

                factura.abonos.forEachIndexed { idx, abono ->
                    val metodo = abono.metodoPago.ifBlank { "Pago registrado" }
                    val meta = listOf(abono.fechaLegible, abono.numeroOperacion)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = metodo,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = if (abono.anulado) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (abono.anulado) FDColors.TextTertiary else FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (meta.isNotBlank()) {
                                Text(
                                    text = if (abono.anulado) "$meta · Anulado" else meta,
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                                    color = FDColors.TextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (autorizadoPlata && !abono.anulado && !factura.esAnulada) {
                                Text(
                                    text = "Revertir",
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                                    color = FDColors.TextSecondary,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .toqueApple(enabled = true) { onAnularAbono(abono) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = formatoMonedaDetalle(simboloMoneda, abono.monto),
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (abono.anulado) TextDecoration.LineThrough else TextDecoration.None,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (abono.anulado) FDColors.TextTertiary else FDColors.TextPrimary
                            )
                        }
                    }
                    if (idx < factura.abonos.lastIndex || hayAjustes) {
                        HorizontalDivider(
                            color = EstiloApple.separador.copy(alpha = 0.28f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }

                factura.ajustesFactura.forEachIndexed { idx, ajuste ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Nota de crédito ${ajuste.numeroDocumento}".trim(),
                                style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                color = EstiloApple.acento,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = listOf(ajuste.fechaLegible, ajuste.motivo)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                    color = FDColors.TextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = "-${formatoMonedaDetalle(simboloMoneda, ajuste.monto)}",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = EstiloApple.acento
                        )
                    }
                    if (idx < factura.ajustesFactura.lastIndex) {
                        HorizontalDivider(
                            color = EstiloApple.separador.copy(alpha = 0.28f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PieAccionesLimpias(
    factura: FacturaCompra,
    estadoVisual: EstadoFacturaVisual,
    procesandoPago: Boolean,
    procesandoNotaCredito: Boolean,
    onAbrirDialogoAbono: (FacturaCompra) -> Unit,
    onAbrirDialogoNotaCredito: (FacturaCompra) -> Unit,
    onAbrirDialogoAnular: (FacturaCompra) -> Unit
) {
    val esAnulada = factura.esAnulada
    val saldada = facturaSaldada(factura)
    val esCubierta = factura.esCubiertaPorNotaCredito || factura.esCubiertaPorCredito
    val sinMonto = estadoVisual == EstadoFacturaVisual.SIN_MONTO
    val tieneProveedorReal = factura.proveedorId.isNotBlank() &&
        !esPlaceholderProveedor(factura.proveedorNombre)
    val puedePagar = !esAnulada && !saldada && !esCubierta && !sinMonto && !factura.esTotalmentePagada
    val tieneImporteAjustable = (factura.totalPapel - factura.totalAjustes) > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
    val puedeNota = !esAnulada && !sinMonto && tieneImporteAjustable && tieneProveedorReal
    val puedeAnular = !esAnulada

    if (!puedeAnular && !puedePagar && !puedeNota) return

    HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 0.5.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (puedeAnular) {
            Surface(
                shape = CircleShape,
                color = EstiloApple.rojo.copy(alpha = 0.10f),
                modifier = Modifier
                    .clip(CircleShape)
                    .toqueApple(enabled = !procesandoPago && !procesandoNotaCredito) {
                        onAbrirDialogoAnular(factura)
                    }
            ) {
                Text(
                    text = "Anular factura",
                    style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.rojo,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }

        Spacer(Modifier.weight(1f))

        if (puedeNota) {
            Surface(
                shape = CircleShape,
                color = EstiloApple.fondoPista,
                modifier = Modifier
                    .clip(CircleShape)
                    .toqueApple(enabled = !procesandoPago && !procesandoNotaCredito) {
                        onAbrirDialogoNotaCredito(factura)
                    }
            ) {
                Text(
                    text = "Nota de crédito",
                    style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }

        if (puedeNota && puedePagar) {
            Spacer(Modifier.width(8.dp))
        }

        if (puedePagar) {
            Surface(
                shape = CircleShape,
                color = EstiloApple.acento,
                modifier = Modifier
                    .clip(CircleShape)
                    .toqueApple(enabled = !procesandoPago) { onAbrirDialogoAbono(factura) }
            ) {
                Text(
                    text = "Registrar pago",
                    style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }
    }
}

private fun formatoMonedaDetalle(simbolo: String, monto: Double): String =
    "$simbolo " + String.format(Locale.US, "%,.2f", monto)
