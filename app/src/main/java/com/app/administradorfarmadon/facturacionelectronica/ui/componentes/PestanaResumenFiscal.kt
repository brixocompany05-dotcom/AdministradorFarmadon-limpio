package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosUiState
import com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.ArrowUpRight
import compose.icons.feathericons.BarChart2
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Clock
import compose.icons.feathericons.DollarSign
import compose.icons.feathericons.Layers
import compose.icons.feathericons.Send
import compose.icons.feathericons.Shield
import kotlin.math.roundToInt

/**
 * Tablero ejecutivo Bento de Facturación Electrónica bajo estándar 2026+ (Apple HIG + M3E).
 *
 * Proyecta únicamente la verdad fiscal del servidor (R12/SUNAT) en tarjetas planas
 * de una sola capa (0.5.dp, cero Card-inside-Card), 90% neutro con indicadores
 * mínimos de `7.dp` y cifras tabulares (`tnum`).
 */
@Composable
fun PestanaResumen(
    state: FacturacionDocumentosUiState,
    onVerDocumentos: (String) -> Unit,
    onEnviarPendientes: () -> Unit
) {
    val simbolo = SessionManager.monedaSimbolo.ifBlank { "S/" }
    val etiquetaImp = FacturacionPayloadBuilder.etiquetaImpuesto(
        SessionManager.impuestoCodigo,
        SessionManager.impuestoTasa
    )
    val totalDocs = state.totalDocumentos
    val pctOk = if (totalDocs > 0) {
        ((state.totalAceptados.toDouble() / totalDocs.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    } else 0

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
    ) {
        val esAncho = maxWidth >= 820.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 1080.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Fila superior simétrica: Hero Facturación + Matriz 2x2 de KPIs accionables
                if (esAncho) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        TarjetaHeroFacturadoBento(
                            simbolo = simbolo,
                            state = state,
                            etiquetaImpuesto = etiquetaImp,
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight()
                        )

                        GrillaKpisFiscalesBento(
                            state = state,
                            onVerDocumentos = onVerDocumentos,
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    TarjetaHeroFacturadoBento(
                        simbolo = simbolo,
                        state = state,
                        etiquetaImpuesto = etiquetaImp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    GrillaKpisFiscalesBento(
                        state = state,
                        onVerDocumentos = onVerDocumentos,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Fila inferior simétrica: Distribución por comprobante + Canal OSE
                if (esAncho) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        TarjetaDistribucionComprobantesBento(
                            state = state,
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight()
                        )
                        TarjetaCanalOseSaludBento(
                            state = state,
                            porcentajeOk = pctOk,
                            onEnviarPendientes = onEnviarPendientes,
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    TarjetaDistribucionComprobantesBento(
                        state = state,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TarjetaCanalOseSaludBento(
                        state = state,
                        porcentajeOk = pctOk,
                        onEnviarPendientes = onEnviarPendientes,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaHeroFacturadoBento(
    simbolo: String,
    state: FacturacionDocumentosUiState,
    etiquetaImpuesto: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        InsigniaIconoApple(
                            icono = FeatherIcons.DollarSign,
                            color = EstiloApple.verde
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Facturación aceptada",
                                style = EstiloApple.tituloSeccion.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.textoTitulo
                                )
                            )
                            Text(
                                text = "Comprobantes validados con CDR ante SUNAT",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    color = EstiloApple.textoSecundario
                                )
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.verde)
                        )
                        Text(
                            text = "CDR válido",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = EstiloApple.textoSecundario
                            )
                        )
                    }
                }

                Text(
                    text = "$simbolo ${MonedaHelper.formatearNumero(state.montoTotalFacturado)}",
                    style = EstiloApple.tituloGrande.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        color = EstiloApple.textoTitulo
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = EstiloApple.separador.copy(alpha = 0.45f)
                )

                // Sub-métricas planas divididas por pelo (cero tarjetas anidadas)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Base imponible",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                color = EstiloApple.textoMuted
                            )
                        )
                        Text(
                            text = "$simbolo ${MonedaHelper.formatearNumero(state.baseGravadaTotal)}",
                            style = EstiloApple.cifra.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                color = EstiloApple.textoTitulo
                            )
                        )
                    }

                    VerticalDivider(
                        thickness = 0.5.dp,
                        color = EstiloApple.separador.copy(alpha = 0.45f)
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = etiquetaImpuesto,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                color = EstiloApple.textoMuted
                            )
                        )
                        Text(
                            text = "$simbolo ${MonedaHelper.formatearNumero(state.igvTotal)}",
                            style = EstiloApple.cifra.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                color = EstiloApple.textoTitulo
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GrillaKpisFiscalesBento(
    state: FacturacionDocumentosUiState,
    onVerDocumentos: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = state.totalDocumentos.coerceAtLeast(1)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarjetaKpiResumenBento(
                titulo = "Aceptados",
                valor = state.totalAceptados,
                porcentaje = ((state.totalAceptados * 100.0) / total).roundToInt(),
                icono = FeatherIcons.CheckCircle,
                colorPunto = EstiloApple.verde,
                onClick = { onVerDocumentos(FacturacionDocumento.ESTADO_ACEPTADO) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            TarjetaKpiResumenBento(
                titulo = "En trámite",
                valor = state.totalEnviados,
                porcentaje = ((state.totalEnviados * 100.0) / total).roundToInt(),
                icono = FeatherIcons.Clock,
                colorPunto = EstiloApple.acento,
                onClick = { onVerDocumentos(FacturacionDocumento.ESTADO_ENVIADO) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarjetaKpiResumenBento(
                titulo = "En cola",
                valor = state.totalSoloPendientes,
                porcentaje = ((state.totalSoloPendientes * 100.0) / total).roundToInt(),
                icono = FeatherIcons.Layers,
                colorPunto = EstiloApple.ambar,
                onClick = { onVerDocumentos("PENDIENTE") },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            TarjetaKpiResumenBento(
                titulo = "Requieren atención",
                valor = state.totalRequierenAtencion,
                porcentaje = ((state.totalRequierenAtencion * 100.0) / total).roundToInt(),
                icono = FeatherIcons.AlertTriangle,
                colorPunto = if (state.totalRequierenAtencion > 0) EstiloApple.rojo else EstiloApple.grafito,
                onClick = { onVerDocumentos("ATENCION") },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun TarjetaKpiResumenBento(
    titulo: String,
    valor: Int,
    porcentaje: Int,
    icono: ImageVector,
    colorPunto: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .toqueApple(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colorPunto)
                    )
                    Icon(
                        imageVector = icono,
                        contentDescription = null,
                        tint = EstiloApple.textoSecundario,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "$porcentaje%",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                            color = EstiloApple.textoSecundario
                        )
                    )
                    Icon(
                        imageVector = FeatherIcons.ArrowUpRight,
                        contentDescription = null,
                        tint = EstiloApple.textoMuted,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = valor.toString(),
                    style = EstiloApple.tituloGrande.copy(
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        color = EstiloApple.textoTitulo
                    )
                )
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.5.sp,
                        color = EstiloApple.textoSecundario
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TarjetaDistribucionComprobantesBento(
    state: FacturacionDocumentosUiState,
    modifier: Modifier = Modifier
) {
    val maxConteo = maxOf(
        state.totalBoletas,
        state.totalFacturas,
        state.totalNotasCredito,
        state.totalBajas,
        1
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InsigniaIconoApple(
                        icono = FeatherIcons.BarChart2,
                        color = EstiloApple.acento
                    )
                    Text(
                        text = "Distribución por comprobante",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.textoTitulo
                        )
                    )
                }
                Text(
                    text = if (state.totalDocumentos == 1) "1 emitido" else "${state.totalDocumentos} emitidos",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                        color = EstiloApple.textoMuted
                    )
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                FilaDistribucionBarra(
                    sigla = "B",
                    titulo = "Boletas de venta",
                    conteo = state.totalBoletas,
                    maximo = maxConteo,
                    colorBarra = EstiloApple.acento
                )
                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                FilaDistribucionBarra(
                    sigla = "F",
                    titulo = "Facturas electrónicas",
                    conteo = state.totalFacturas,
                    maximo = maxConteo,
                    colorBarra = EstiloApple.indigo
                )
                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                FilaDistribucionBarra(
                    sigla = "NC",
                    titulo = "Notas de crédito",
                    conteo = state.totalNotasCredito,
                    maximo = maxConteo,
                    colorBarra = EstiloApple.ambar
                )
                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                FilaDistribucionBarra(
                    sigla = "CB",
                    titulo = "Comunicaciones de baja",
                    conteo = state.totalBajas,
                    maximo = maxConteo,
                    colorBarra = EstiloApple.rojo
                )
            }
        }
    }
}

@Composable
private fun FilaDistribucionBarra(
    sigla: String,
    titulo: String,
    conteo: Int,
    maximo: Int,
    colorBarra: Color
) {
    val proporcion = (conteo.toFloat() / maximo.toFloat()).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(EstiloApple.fondoPista)
                        .padding(vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = sigla,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.textoSecundario
                        )
                    )
                }
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoTitulo
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = conteo.toString(),
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = EstiloApple.textoTitulo
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
        ) {
            if (conteo > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = proporcion.coerceAtLeast(0.03f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(colorBarra)
                )
            }
        }
    }
}

@Composable
private fun TarjetaCanalOseSaludBento(
    state: FacturacionDocumentosUiState,
    porcentajeOk: Int,
    onEnviarPendientes: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emisorActivo = state.emisor?.estaCompleta == true
    val enProduccion = state.emisor?.modo == "PRODUCCION"

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InsigniaIconoApple(
                        icono = FeatherIcons.Shield,
                        color = EstiloApple.indigo
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Canal OSE y contingencia",
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.textoTitulo
                            )
                        )
                        Text(
                            text = "Estado de transmisión con APISUNAT",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                color = EstiloApple.textoSecundario
                            )
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    FilaEstadoCanalInset(
                        etiqueta = "Estado del emisor",
                        valor = if (emisorActivo) "Verificado y listo" else "Pendiente de configurar",
                        colorPunto = if (emisorActivo) EstiloApple.verde else EstiloApple.ambar
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                    FilaEstadoCanalInset(
                        etiqueta = "Aceptación CDR",
                        valor = "$porcentajeOk% aceptados",
                        colorPunto = when {
                            state.totalDocumentos == 0 -> EstiloApple.grafito
                            porcentajeOk >= 80 -> EstiloApple.verde
                            porcentajeOk >= 40 -> EstiloApple.ambar
                            else -> EstiloApple.rojo
                        }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                    FilaEstadoCanalInset(
                        etiqueta = "Cola automática",
                        valor = if (state.totalPendientesEnCola > 0) "${state.totalPendientesEnCola} en espera" else "Al día (0 pendientes)",
                        colorPunto = if (state.totalPendientesEnCola > 0) EstiloApple.ambar else EstiloApple.verde
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                    FilaEstadoCanalInset(
                        etiqueta = "Anulados y bajas",
                        valor = if (state.totalAnulados == 1) "1 documento" else "${state.totalAnulados} documentos",
                        colorPunto = null
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                    FilaEstadoCanalInset(
                        etiqueta = "Entorno APISUNAT",
                        valor = if (enProduccion) "Producción real" else "Sandbox / Pruebas",
                        colorPunto = if (enProduccion) EstiloApple.verde else EstiloApple.ambar
                    )
                }
            }

            if (state.totalPendientesEnCola > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                BotonPastilla(
                    texto = if (state.enviandoLote) "Transmitiendo lote…" else "Enviar ${state.totalPendientesEnCola} pendientes",
                    onClick = onEnviarPendientes,
                    icono = FeatherIcons.Send,
                    principal = !state.enviandoLote,
                    cargando = state.enviandoLote,
                    habilitado = !state.enviandoLote,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun FilaEstadoCanalInset(
    etiqueta: String,
    valor: String,
    colorPunto: Color?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                color = EstiloApple.textoSecundario
            )
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (colorPunto != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(colorPunto)
                )
            }
            Text(
                text = valor,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = EstiloApple.textoTitulo
                )
            )
        }
    }
}

@Composable
internal fun InsigniaIconoApple(
    icono: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                Brush.verticalGradient(
                    listOf(color, color.copy(alpha = 0.82f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}
