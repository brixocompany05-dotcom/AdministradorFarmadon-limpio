package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.*
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import java.util.Locale

@Composable
fun ModuloAnaliticaYPrediccion(
    product: MoldeProductos,
    movements: List<MovimientoInventario>,
    modifier: Modifier = Modifier
) {
    val resumen = remember(product, movements) {
        AnaliticaRotacionHelper.calcular(product, movements)
    }

    val simbolo = remember { MonedaHelper.simboloMoneda() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // ── 1. TRES INDICADORES EJECUTIVOS (AMPLIOS Y SIN REPETIR INFORMACIÓN) ──
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Tarjeta 1: Salidas y Frecuencia de Demanda Real
                val freq = resumen.frecuenciaDemanda
                val colorFreq = when (freq) {
                    FrecuenciaDemanda.VENTA_DIARIA -> FDColors.Success
                    FrecuenciaDemanda.VENTA_SEMANAL -> FDColors.Primary
                    FrecuenciaDemanda.BAJA_DEMANDA -> FDColors.Warning
                    FrecuenciaDemanda.SIN_SALIDAS -> FDColors.TextSecondary
                }
                KpiCardLimpia(
                    modifier = Modifier.weight(1f),
                    titulo = "SALIDAS EN 30 DÍAS",
                    valorPrincipal = "${formatearNumero(resumen.totalVendidoUltimos30Dias)} unid.",
                    etiquetaBadge = freq.etiqueta,
                    colorBadge = colorFreq,
                    detalleInferior = resumen.ritmoDetalle,
                    icono = Icons.AutoMirrored.Outlined.TrendingUp,
                    colorIcono = colorFreq
                )

                // Tarjeta 2: Autonomía de Cobertura
                val diasAutonomia = resumen.diasStockAutonomia
                val textoAutonomia = when {
                    diasAutonomia == null -> "Sin salidas recientes para proyectar duración"
                    diasAutonomia <= 7 -> "Cobertura crítica: reponer pronto"
                    diasAutonomia <= 20 -> "Cobertura moderada para el mes"
                    else -> "Stock holgado para el mes"
                }
                val colorAutonomia = when {
                    diasAutonomia == null -> FDColors.TextSecondary
                    diasAutonomia <= 7 -> FDColors.Error
                    diasAutonomia <= 20 -> FDColors.Success
                    else -> FDColors.Primary
                }
                KpiCardLimpia(
                    modifier = Modifier.weight(1f),
                    titulo = "AUTONOMÍA DE COBERTURA",
                    valorPrincipal = if (diasAutonomia != null) "$diasAutonomia días" else "Sin rotación",
                    etiquetaBadge = if (diasAutonomia != null && diasAutonomia <= 7) "REABASTECER" else null,
                    colorBadge = FDColors.Error,
                    detalleInferior = textoAutonomia,
                    icono = Icons.Outlined.HourglassEmpty,
                    colorIcono = colorAutonomia
                )

                // Tarjeta 3: Salud Financiera y Vencimiento
                val hayRiesgo = resumen.totalDineroEnRiesgo > 0.01
                val colorSalud = if (hayRiesgo) FDColors.Error else FDColors.Success
                val valorSalud = if (hayRiesgo) {
                    "$simbolo ${String.format(Locale.US, "%.2f", resumen.totalDineroEnRiesgo)}"
                } else {
                    "Sin riesgo"
                }
                val detalleSalud = when {
                    !hayRiesgo -> "El 100% del stock vendible se despachará a tiempo"
                    resumen.totalUnidadesRiesgoVencimiento > 0.01 && resumen.totalUnidadesBloqueadas > 0.01 ->
                        "${formatearNumero(resumen.totalUnidadesRiesgoVencimiento)} unid. por caducar · ${formatearNumero(resumen.totalUnidadesBloqueadas)} unid. en cuarentena"
                    resumen.totalUnidadesRiesgoVencimiento > 0.01 ->
                        "${formatearNumero(resumen.totalUnidadesRiesgoVencimiento)} unid. con posible merma por caducidad"
                    else ->
                        "${formatearNumero(resumen.totalUnidadesBloqueadas)} unid. en cuarentena / retención operativa"
                }
                KpiCardLimpia(
                    modifier = Modifier.weight(1f),
                    titulo = "CAPITAL EN RIESGO",
                    valorPrincipal = valorSalud,
                    etiquetaBadge = if (hayRiesgo) "ATENCIÓN" else "SEGURO",
                    colorBadge = colorSalud,
                    detalleInferior = detalleSalud,
                    icono = if (hayRiesgo) Icons.Outlined.WarningAmber else Icons.Outlined.VerifiedUser,
                    colorIcono = colorSalud
                )
            }
        }

        // ── 2. DOS BLOQUES ANALÍTICOS ESPACIOSOS ──
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Bloque Izquierdo: Gráfico de Tendencia 4 Semanas
                Surface(
                    modifier = Modifier.weight(1.15f),
                    color = FDColors.SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, FDColors.Border)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "EVOLUCIÓN DE DEMANDA (ÚLTIMAS 4 SEMANAS)",
                                    style = FDType.Label.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FDColors.TextSecondary,
                                        letterSpacing = 0.5.sp
                                    )
                                )
                                Text(
                                    text = resumen.tendenciaGeneral,
                                    style = FDType.BodySmall.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FDColors.TextPrimary
                                    )
                                )
                            }
                            Surface(
                                color = FDColors.Background,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.5.dp, FDColors.Border)
                            ) {
                                Text(
                                    text = "Base: POS",
                                    style = FDType.Caption.copy(fontSize = 10.sp, color = FDColors.TextTertiary),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Barras con distribución adaptable proporcional
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            resumen.tendenciaSemanas.forEach { sem ->
                                BarraSemanalAdaptable(
                                    modifier = Modifier.weight(1f),
                                    semana = sem
                                )
                            }
                        }
                    }
                }

                // Bloque Derecho: Formatos Vendidos & Márgenes
                Surface(
                    modifier = Modifier.weight(0.95f),
                    color = FDColors.SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, FDColors.Border)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "FORMATOS DESPACHADOS & RENTABILIDAD",
                            style = FDType.Label.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FDColors.TextSecondary,
                                letterSpacing = 0.5.sp
                            )
                        )

                        if (resumen.desglosePresentaciones.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(60.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Sin salidas registradas en el último mes.",
                                    style = FDType.Caption.copy(color = FDColors.TextTertiary)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                resumen.desglosePresentaciones.take(3).forEach { pres ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = pres.presentacionNombre,
                                                style = FDType.BodySmall.copy(fontSize = 12.sp, color = FDColors.TextPrimary),
                                                maxLines = 1,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${formatearNumero(pres.unidadesVendidas)} unid. (${String.format(Locale.US, "%.0f", pres.porcentajeTotal)}%)",
                                                style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = FDColors.TextSecondary)
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (pres.porcentajeTotal / 100.0).toFloat().coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                            color = FDColors.Primary,
                                            trackColor = FDColors.Background
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

                        // Franja Financiera
                        val fin = resumen.metricasFinancieras
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DatoFinancieroCompacto("Costo Compra", "$simbolo ${String.format(Locale.US, "%.2f", fin.precioCompra)}", FDColors.TextPrimary)
                            DatoFinancieroCompacto("Precio Venta", "$simbolo ${String.format(Locale.US, "%.2f", fin.precioVenta)}", FDColors.Primary)
                            DatoFinancieroCompacto("Margen Bruto", "${String.format(Locale.US, "%.1f", fin.margenPorcentaje)}%", FDColors.Success)
                            DatoFinancieroCompacto("Inmovilizado", "$simbolo ${String.format(Locale.US, "%.2f", fin.capitalInmovilizadoStock)}", FDColors.TextSecondary)
                        }
                    }
                }
            }
        }

        // ── 3. TÍTULO DE LOTES ACTIVOS ──
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PROYECCIÓN DE SALIDA POR LOTE (${resumen.lotesAnalizados.size} ACTIVOS)",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = FDColors.TextSecondary,
                        letterSpacing = 0.5.sp
                    )
                )
                Text(
                    text = "Proyectado con ventas de los últimos 30 días",
                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextTertiary)
                )
            }
        }

        // ── 4. TARJETAS DE LOTES (LIMPIAS, SIN ANIDACIÓN NI DOBLE INFORMACIÓN) ──
        if (resumen.lotesAnalizados.isEmpty()) {
            item {
                Surface(
                    color = FDColors.SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Sin lotes activos para proyectar",
                            style = FDType.Heading3.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
                        )
                        Text(
                            text = "Este producto no cuenta con lotes con existencia física registrada.",
                            style = FDType.Caption.copy(color = FDColors.TextSecondary)
                        )
                    }
                }
            }
        } else {
            items(resumen.lotesAnalizados, key = { it.loteId.ifBlank { it.numeroLote } }) { loteProy ->
                TarjetaLoteLimpia(lote = loteProy, simbolo = simbolo)
            }
        }
    }
}

@Composable
private fun KpiCardLimpia(
    modifier: Modifier = Modifier,
    titulo: String,
    valorPrincipal: String,
    etiquetaBadge: String? = null,
    colorBadge: Color = FDColors.Primary,
    detalleInferior: String,
    icono: ImageVector,
    colorIcono: Color
) {
    Surface(
        modifier = modifier,
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titulo,
                    style = FDType.Label.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FDColors.TextSecondary,
                        letterSpacing = 0.5.sp
                    )
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(colorIcono.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icono,
                        contentDescription = null,
                        tint = colorIcono,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = valorPrincipal,
                    style = FDType.Heading2.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = FDColors.TextPrimary
                    )
                )
                if (etiquetaBadge != null) {
                    Surface(
                        color = colorBadge.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = etiquetaBadge,
                            style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = colorBadge),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = detalleInferior,
                style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextTertiary),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BarraSemanalAdaptable(
    modifier: Modifier = Modifier,
    semana: VentaSemanal
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        Text(
            text = formatearNumero(semana.unidadesVendidas),
            style = FDType.Caption.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (semana.unidadesVendidas > 0) FDColors.TextPrimary else FDColors.TextTertiary
            )
        )
        Spacer(Modifier.height(4.dp))

        val alturaMinima = 6.dp
        val alturaBarra = (80.dp * semana.porcentajeSobreMax).coerceAtLeast(alturaMinima)
        Box(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .height(alturaBarra)
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                .background(if (semana.unidadesVendidas > 0) FDColors.Primary else FDColors.Border.copy(alpha = 0.4f))
        )
        Spacer(Modifier.height(6.dp))

        Text(
            text = semana.etiqueta,
            style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = FDColors.TextSecondary),
            maxLines = 1
        )
    }
}

@Composable
private fun TarjetaLoteLimpia(
    lote: ProyeccionLote,
    simbolo: String
) {
    val (badgeBg, badgeText, badgeIcon, estadoTitulo) = when (lote.estado) {
        EstadoProyeccionLote.ROTACION_SEGURA -> Quad(
            FDColors.Success.copy(alpha = 0.12f),
            FDColors.Success,
            Icons.Default.CheckCircle,
            "ROTACIÓN SEGURA"
        )
        EstadoProyeccionLote.ROTACION_AJUSTADA -> Quad(
            FDColors.Warning.copy(alpha = 0.12f),
            FDColors.Warning,
            Icons.Default.Schedule,
            "ROTACIÓN AJUSTADA"
        )
        EstadoProyeccionLote.RIESGO_SOBRANTE -> Quad(
            FDColors.Error.copy(alpha = 0.12f),
            FDColors.Error,
            Icons.Default.ReportProblem,
            "RIESGO DE SOBRANTE"
        )
        EstadoProyeccionLote.SIN_ROTACION_ESTANCADO -> Quad(
            Color(0xFF8B5CF6).copy(alpha = 0.12f),
            Color(0xFF8B5CF6),
            Icons.Default.PauseCircleFilled,
            "PRODUCTO ESTANCADO"
        )
        EstadoProyeccionLote.VENCE_HOY_O_VENCIDO -> Quad(
            FDColors.Error.copy(alpha = 0.15f),
            FDColors.Error,
            Icons.Default.Cancel,
            "VENCIDO / CADUCO"
        )
        EstadoProyeccionLote.STOCK_EN_CUARENTENA -> Quad(
            Color(0xFFEAB308).copy(alpha = 0.15f),
            Color(0xFFCA8A04),
            Icons.Default.Lock,
            "EN CUARENTENA"
        )
    }

    Surface(
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, if (lote.dineroEnRiesgo > 0.01) FDColors.Error.copy(alpha = 0.4f) else FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Cabecera: Lote, Vencimiento y Badge de Estado
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Lote ${lote.numeroLote.ifBlank { "S/N" }}",
                        style = FDType.Heading3.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
                    )
                    Surface(
                        color = FDColors.Background,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border)
                    ) {
                        val diasTxt = if (lote.diasRestantes != null && lote.diasRestantes > 0) " · ${lote.diasRestantes} días" else ""
                        Text(
                            text = "Vence: ${lote.vencimiento}$diasTxt",
                            style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = FDColors.TextSecondary),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(0.5.dp, badgeText.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(imageVector = badgeIcon, contentDescription = null, tint = badgeText, modifier = Modifier.size(13.dp))
                        Text(
                            text = estadoTitulo,
                            style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = badgeText)
                        )
                    }
                }
            }

            // Datos cuantitativos limpios y sin duplicaciones
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val tieneBloqueadas = lote.unidadesBloqueadas > 0.01
                val stockTexto = if (tieneBloqueadas) {
                    "${formatearNumero(lote.stockVendible)} vend. (${formatearNumero(lote.stockDisponible)} tot.)"
                } else {
                    "${formatearNumero(lote.stockDisponible)} unid."
                }
                DatoCuantitativoColumna("Stock Lote", stockTexto, FDColors.TextPrimary)
                DatoCuantitativoColumna("Salida Estimada", "${formatearNumero(lote.unidadesEstimadasVenta)} unid.", FDColors.TextSecondary)
                DatoCuantitativoColumna(
                    "Sobrante al Vencer",
                    if (lote.unidadesSobrantesPorVencimiento > 0.01) "${formatearNumero(lote.unidadesSobrantesPorVencimiento)} unid." else "0 unid.",
                    if (lote.unidadesSobrantesPorVencimiento > 0.01) FDColors.Error else FDColors.Success
                )
                if (tieneBloqueadas) {
                    DatoCuantitativoColumna(
                        "En Cuarentena",
                        "${formatearNumero(lote.unidadesBloqueadas)} unid.",
                        Color(0xFFCA8A04)
                    )
                }
                DatoCuantitativoColumna(
                    "Capital en Riesgo",
                    if (lote.dineroEnRiesgo > 0.01) "$simbolo ${String.format(Locale.US, "%.2f", lote.dineroEnRiesgo)}" else "$simbolo 0.00",
                    if (lote.dineroEnRiesgo > 0.01) FDColors.Error else FDColors.TextTertiary
                )
                DatoCuantitativoColumna("Límite Canje", lote.fechaLimiteCanje, FDColors.TextSecondary)
            }

            // Franja de recomendación de 1 sola línea (sin cajas anidadas)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FDColors.Background, RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lightbulb,
                    contentDescription = null,
                    tint = if (lote.dineroEnRiesgo > 0.01) FDColors.Warning else FDColors.Primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = lote.accionSugerida,
                    style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = FDColors.TextPrimary)
                )
            }
        }
    }
}

@Composable
private fun DatoFinancieroCompacto(etiqueta: String, valor: String, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = etiqueta, style = FDType.Caption.copy(fontSize = 10.sp, color = FDColors.TextTertiary))
        Text(text = valor, style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color))
    }
}

@Composable
private fun DatoCuantitativoColumna(etiqueta: String, valor: String, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = etiqueta, style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextTertiary))
        Text(text = valor, style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = color))
    }
}

private fun formatearNumero(valor: Double): String {
    return if (kotlin.math.abs(valor - kotlin.math.round(valor)) < 0.01) {
        valor.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", valor)
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
