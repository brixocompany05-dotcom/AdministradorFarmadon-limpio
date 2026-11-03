package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosUiState
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaContadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaInformativaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo

/**
 * Pestaña de resumen: el tablero de cifras de la facturación electrónica.
 *
 * Se lee como un panel de estadísticas y no como una lista de móvil:
 * 1. La cifra que importa (monto facturado) protagonista, con la base y el
 *    impuesto desglosados debajo.
 * 2. Una fila de contadores cortos (emitidos, aceptados, en cola…).
 * 3. El desglose por tipo de comprobante en columnas con su barra de
 *    proporción, para ver de un vistazo cómo se reparte.
 *
 * La moneda y el impuesto salen de la configuración vigente de la farmacia
 * (Freno F3), nunca están escritos a mano.
 *
 * @param state Estado global de documentos fiscales con métricas agregadas del servidor.
 * @param monedaSimbolo Símbolo monetario a utilizar en los indicadores de importe (por defecto el de sesión).
 */
@Composable
fun PestanaResumen(
    state: FacturacionDocumentosUiState,
    monedaSimbolo: String = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
) {
    val scroll = rememberScrollState()
    val simFiscal = monedaSimbolo.ifBlank { "S/" }
    val etiqImp = com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder.etiquetaImpuesto(
        com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.impuestoCodigo,
        com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.impuestoTasa.takeIf { it >= 0 } ?: 18.0
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── 1. CIFRA PROTAGONISTA ──
        TarjetaMontoFacturado(
            monto = state.montoTotalFacturado,
            simbolo = simFiscal,
            base = state.baseGravadaTotal,
            impuesto = state.igvTotal,
            etiquetaImpuesto = etiqImp
        )

        // ── 2. CONTADORES DE ESTADO ──
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columnas = when {
                maxWidth >= 980.dp -> 5
                maxWidth >= 640.dp -> 3
                else -> 2
            }
            val tarjetas = listOf(
                TarjetaContadorData("Emitidos", state.totalDocumentos.toString(), "Comprobantes registrados", Icons.AutoMirrored.Filled.ReceiptLong, EstiloApple.acento),
                TarjetaContadorData("Aceptados", state.totalAceptados.toString(), "Con constancia SUNAT", Icons.Default.CheckCircle, EstiloApple.verde),
                TarjetaContadorData("En cola", state.totalSoloPendientes.toString(), "Esperando envío", Icons.Default.HourglassEmpty, EstiloApple.ambar),
                TarjetaContadorData("En trámite", state.totalEnviados.toString(), "Esperando respuesta", Icons.Default.Schedule, EstiloApple.acento),
                TarjetaContadorData("Requieren atención", state.totalRequierenAtencion.toString(), "Rechazados o quemados", Icons.Default.WarningAmber, if (state.totalRequierenAtencion > 0) EstiloApple.rojo else FDColors.TextTertiary)
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                tarjetas.chunked(columnas).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        fila.forEach { dato ->
                            TarjetaContadorApple(
                                titulo = dato.titulo,
                                valor = dato.valor,
                                detalle = dato.detalle,
                                icono = dato.icono,
                                color = dato.color,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // Completa la última fila para que no queden huecos desiguales.
                        repeat(columnas - fila.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // ── 3. DESGLOSE POR TIPO DE COMPROBANTE ──
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TituloGrupo("Desglose por tipo de comprobante")

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columnas = when {
                    maxWidth >= 980.dp -> 4
                    maxWidth >= 640.dp -> 2
                    else -> 1
                }
                val total = state.totalDocumentos.coerceAtLeast(1)
                val tipos = listOf(
                    TarjetaTipoData("Boletas de venta", state.totalBoletas, Icons.Default.Receipt, EstiloApple.acento),
                    TarjetaTipoData("Facturas electrónicas", state.totalFacturas, Icons.Default.Business, EstiloApple.acento),
                    TarjetaTipoData("Notas de crédito", state.totalNotasCredito, Icons.Default.RemoveCircleOutline, EstiloApple.ambar),
                    TarjetaTipoData("Comunicaciones de baja", state.totalBajas, Icons.Default.Cancel, FDColors.TextTertiary)
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    tipos.chunked(columnas).forEach { fila ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            fila.forEach { tipo ->
                                TarjetaTipoComprobante(
                                    nombre = tipo.nombre,
                                    cantidad = tipo.cantidad,
                                    proporcion = tipo.cantidad.toFloat() / total,
                                    icono = tipo.icono,
                                    color = tipo.color,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columnas - fila.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // ── 4. EXPLICACIÓN OPERATIVA ──
        NotaInformativaApple(
            icono = Icons.Default.Info,
            titulo = "Cómo viaja un comprobante a SUNAT",
            texto = "Los comprobantes generados en el mostrador viajan a SUNAT a través del servicio oficial APISUNAT. Si no hay conexión a internet, quedan en cola de contingencia (pendientes) y se reintentan solos cuando vuelve la conectividad. Solo suma al monto facturado lo que SUNAT aceptó con constancia."
        )

        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * Datos de un contador corto del tablero.
 */
private data class TarjetaContadorData(
    val titulo: String,
    val valor: String,
    val detalle: String,
    val icono: ImageVector,
    val color: Color
)

/**
 * Datos de una columna del desglose por tipo de comprobante.
 */
private data class TarjetaTipoData(
    val nombre: String,
    val cantidad: Int,
    val icono: ImageVector,
    val color: Color
)

/**
 * Tarjeta protagonista del tablero: la cifra que resume la facturación, con la
 * base gravada y el impuesto desglosados y un icono grande y discreto.
 *
 * @param monto Monto total facturado (solo comprobantes aceptados).
 * @param simbolo Símbolo de la moneda del negocio.
 * @param base Base gravada.
 * @param impuesto Impuesto aplicado.
 * @param etiquetaImpuesto Nombre del impuesto ("IGV", "IVA", etc.).
 */
@Composable
private fun TarjetaMontoFacturado(
    monto: Double,
    simbolo: String,
    base: Double,
    impuesto: Double,
    etiquetaImpuesto: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MONTO FACTURADO",
                    style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$simbolo ${MonedaHelper.formatearNumero(monto)}",
                    style = EstiloApple.cifra.copy(fontSize = 38.sp),
                    color = FDColors.TextPrimary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Column {
                        Text(
                            text = "Base gravada",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary
                        )
                        Text(
                            text = "$simbolo ${MonedaHelper.formatearNumero(base)}",
                            style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary
                        )
                    }
                    Column {
                        Text(
                            text = etiquetaImpuesto,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary
                        )
                        Text(
                            text = "$simbolo ${MonedaHelper.formatearNumero(impuesto)}",
                            style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.acento.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Payments,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

/**
 * Columna del desglose por tipo de comprobante: nombre, cantidad y la barra
 * que muestra qué parte del total representa.
 *
 * @param nombre Nombre del tipo de comprobante.
 * @param cantidad Cantidad emitida.
 * @param proporcion Parte del total (0 a 1).
 * @param icono Icono del tipo.
 * @param color Color de la barra.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun TarjetaTipoComprobante(
    nombre: String,
    cantidad: Int,
    proporcion: Float,
    icono: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = nombre,
                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp, color = FDColors.TextSecondary),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }

            Text(
                text = cantidad.toString(),
                style = EstiloApple.cifra.copy(fontSize = 26.sp),
                color = FDColors.TextPrimary,
                maxLines = 1
            )

            // Barra de proporción: se ve de un vistazo cómo se reparte el total.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(EstiloApple.fondoPista)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(proporcion.coerceIn(0f, 1f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(color)
                )
            }

            Text(
                text = "${(proporcion * 100).toInt()}% del total",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                color = FDColors.TextTertiary
            )
        }
    }
}
