package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.ReparacionIdentidadRepository
import kotlinx.coroutines.launch

/**
 * Diálogo ejecutivo de Verificación y Optimización del Catálogo.
 * Proporciona diagnóstico claro, reporte con indicadores legibles y lenguaje
 * humano profesional para el personal de la farmacia.
 */
@Composable
fun DialogoReparacionIdentidad(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val repo = remember { ReparacionIdentidadRepository() }

    var ejecutando by remember { mutableStateOf(false) }
    var hechos by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var reporte by remember { mutableStateOf<ReparacionIdentidadRepository.ReporteReparacion?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun ejecutarReparacion() {
        if (ejecutando) return
        ejecutando = true
        error = null
        reporte = null
        hechos = 0
        total = 0
        scope.launch {
            try {
                reporte = repo.reparar(
                    clienteId = SessionManager.clienteIdGarantizado,
                    sucursalId = SessionManager.sucursalIdEfectiva
                ) { h, t ->
                    hechos = h
                    total = t
                }
            } catch (e: Exception) {
                error = e.message ?: "No se pudo completar la verificación. Revisa tu conexión e inténtalo de nuevo."
            } finally {
                ejecutando = false
            }
        }
    }

    Dialog(onDismissRequest = { if (!ejecutando) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier
                .widthIn(min = 520.dp, max = 560.dp)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // ── 1. CABECERA EJECUTIVA ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FDColors.Primary.copy(alpha = 0.12f),
                            border = BorderStroke(0.5.dp, FDColors.Primary.copy(alpha = 0.25f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.VerifiedUser,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "VERIFICACIÓN DEL CATÁLOGO",
                                style = FDType.Heading2.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "Integridad de productos y detección de duplicados",
                                style = FDType.Caption.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp
                                ),
                                color = FDColors.TextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = { if (!ejecutando) onDismiss() },
                        enabled = !ejecutando,
                        modifier = Modifier
                            .size(36.dp)
                            .padding(2.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = FDColors.Surface,
                            border = BorderStroke(0.5.dp, FDColors.Border),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.6f), thickness = 0.5.dp)

                // ── 2. CUERPO PRINCIPAL SEGÚN ESTADO ──
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // ESTADO INICIAL (Antes de ejecutar y sin reporte previo)
                    if (reporte == null && !ejecutando && error == null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = FDColors.Surface,
                            border = BorderStroke(1.dp, FDColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "¿Qué hace esta verificación?",
                                    style = FDType.Body.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = FDColors.TextPrimary
                                )

                                Text(
                                    text = "Analiza todos los productos de esta sede para asegurar que las búsquedas, ventas e inventario funcionen de forma rápida y sin errores.",
                                    style = FDType.Body.copy(
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.sp
                                    ),
                                    color = FDColors.TextSecondary
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PuntoInformativo("Comprueba la integridad única de cada producto")
                                    PuntoInformativo("Detecta fichas duplicadas con el mismo nombre y presentación")
                                    PuntoInformativo("No altera precios, existencias ni elimina registros")
                                }
                            }
                        }
                    }

                    // ESTADO EN EJECUCIÓN (Progreso)
                    if (ejecutando) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = FDColors.Surface,
                            border = BorderStroke(1.dp, FDColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Sync,
                                        contentDescription = null,
                                        tint = FDColors.Primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Verificando catálogo...",
                                            style = FDType.Body.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                        Text(
                                            text = if (total <= 0) "Preparando inventario..." else "Revisando $hechos de $total productos",
                                            style = FDType.Caption.copy(fontSize = 12.sp),
                                            color = FDColors.TextSecondary
                                        )
                                    }
                                }

                                val progreso = if (total > 0) hechos.toFloat() / total.toFloat() else 0f
                                LinearProgressIndicator(
                                    progress = { progreso.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = FDColors.Primary,
                                    trackColor = FDColors.Primary.copy(alpha = 0.15f)
                                )

                                Text(
                                    text = "Por favor mantén esta pantalla abierta hasta completar el análisis.",
                                    style = FDType.Caption.copy(fontSize = 11.5.sp),
                                    color = FDColors.TextTertiary
                                )
                            }
                        }
                    }

                    // ESTADO ERROR
                    error?.let { msj ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = FDColors.Error.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = FDColors.Error,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = msj,
                                    style = FDType.Body.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                                    color = FDColors.Error
                                )
                            }
                        }
                    }

                    // ESTADO REPORTE FINALIZADO
                    reporte?.let { r ->
                        // Tarjeta de estado de éxito o advertencia
                        if (r.conflictos.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = FDColors.Success.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = FDColors.Success,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Catálogo en perfecto estado",
                                            style = FDType.Body.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = FDColors.Success
                                        )
                                        Text(
                                            text = "Se han verificado ${r.totalProductos} productos. Tu inventario no presenta duplicados ni inconsistencias.",
                                            style = FDType.Caption.copy(fontSize = 12.sp, lineHeight = 16.sp),
                                            color = FDColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = FDColors.Warning.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Warning,
                                            contentDescription = null,
                                            tint = FDColors.Warning,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "Atención: ${r.conflictos.size} producto(s) duplicado(s)",
                                                style = FDType.Body.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = FDColors.Warning
                                            )
                                            Text(
                                                text = "Existen productos con el mismo nombre y presentación. Te recomendamos revisar sus fichas:",
                                                style = FDType.Caption.copy(fontSize = 12.sp, lineHeight = 16.sp),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                    }

                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                                    ) {
                                        r.conflictos.forEach { c ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.ContentCopy,
                                                    contentDescription = null,
                                                    tint = FDColors.TextTertiary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "${c.nombreA}  ↔  ${c.nombreB}",
                                                    style = FDType.Caption.copy(
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Medium
                                                    ),
                                                    color = FDColors.TextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Cuadrícula de Resumen de Métricas (KPI Cards)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TarjetaKpi(
                                etiqueta = "Analizados",
                                valor = r.totalProductos.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            TarjetaKpi(
                                etiqueta = "Al día",
                                valor = r.yaEstabanBien.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            TarjetaKpi(
                                etiqueta = "Optimizados",
                                valor = r.reparados.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // ── 3. BOTONES DE ACCIÓN EN EL PIE ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (reporte == null) {
                        FDBotonSecundario(
                            texto = "CANCELAR",
                            onClick = onDismiss,
                            habilitado = !ejecutando,
                            modifier = Modifier.weight(1f)
                        )

                        FDBotonPrimario(
                            texto = "INICIAR VERIFICACIÓN",
                            onClick = { ejecutarReparacion() },
                            habilitado = !ejecutando,
                            cargando = ejecutando,
                            icono = Icons.Outlined.VerifiedUser,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        FDBotonSecundario(
                            texto = "VOLVER A VERIFICAR",
                            onClick = { ejecutarReparacion() },
                            habilitado = !ejecutando,
                            modifier = Modifier.weight(1f)
                        )

                        FDBotonPrimario(
                            texto = "ENTENDIDO",
                            onClick = onDismiss,
                            habilitado = !ejecutando,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PuntoInformativo(texto: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "•",
            style = FDType.Body.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = FDColors.Primary
        )
        Text(
            text = texto,
            style = FDType.Caption.copy(
                fontSize = 12.sp,
                lineHeight = 16.sp
            ),
            color = FDColors.TextSecondary
        )
    }
}

@Composable
private fun TarjetaKpi(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = FDColors.Surface,
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = valor,
                style = FDType.Heading2.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = etiqueta,
                style = FDType.Caption.copy(
                    fontSize = 11.sp
                ),
                color = FDColors.TextTertiary
            )
        }
    }
}

