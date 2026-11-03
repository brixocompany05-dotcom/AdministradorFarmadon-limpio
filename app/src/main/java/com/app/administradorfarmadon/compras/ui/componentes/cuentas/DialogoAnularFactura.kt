package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compras.modelo.LineaAnulacionVista
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import java.util.Locale

private val MOTIVOS_ANULACION_FACTURA = listOf(
    "Me equivoqué al registrarla",
    "Está duplicada (ya existe otra igual)",
    "La mercadería nunca llegó o llegó incompleta",
    "El producto o el lote es equivocado",
    "Devolución TOTAL al proveedor",
    "Conflicto con el proveedor"
)

private fun textoRespuestaPlata(decision: String?): String = when (decision) {
    "SALDO_A_FAVOR" -> "saldo a favor del proveedor"
    "DEVOLUCION_RECIBIDA" -> "devolución ya recibida del proveedor"
    "PERDIDA" -> "pérdida declarada por el dueño"
    else -> "saldo a favor"
}

/**
 * Diálogo modal para anular una factura de compra con el estándar Apple HIG nativo.
 *
 * Estructura de Un Solo Panel sin dos columnas, sin tablas y sin aplastamiento:
 * ancho desahogado de 540dp, celdas de altura ergonómica y jerarquía visual limpia.
 */
@Composable
fun DialogoAnularFactura(
    factura: FacturaCompra,
    lineas: List<LineaAnulacionVista>,
    cargandoLineas: Boolean,
    procesando: Boolean,
    autorizadoPlata: Boolean,
    errorAnulacion: String? = null,
    saldoYaAcreditado: Double = 0.0,
    simboloMoneda: String,
    onDismiss: () -> Unit,
    onConfirmar: (motivo: String, respuestaPlata: String?, metodoDevolucion: String?, referenciaDevolucion: String?, conDevolucion: Boolean) -> Unit,
    onIrANotaCredito: (FacturaCompra) -> Unit = {}
) {
    val plataPagada = factura.plataPagadaEnFactura
    val hayDineroEnJuego = plataPagada > 0.01
    val anuladaEnVivo = factura.esAnulada

    var motivoSeleccionado by remember { mutableStateOf<String?>("Me equivoqué al registrarla") }
    var respuestaPlata by remember { mutableStateOf<String?>("SALDO_A_FAVOR") }
    var metodoDevolucion by remember { mutableStateOf<String?>(null) }
    var referenciaDevolucion by remember { mutableStateOf("") }
    var soloDeuda by remember { mutableStateOf(false) }

    var menuMotivosAbierto by remember { mutableStateOf(false) }
    var menuMetodoAbierto by remember { mutableStateOf(false) }

    val sinLineas = !cargandoLineas && lineas.isEmpty()
    val unidadesSinVolver = lineas.sumOf { it.noVuelve }.toInt()
    val totalDevuelve = lineas.sumOf { it.devuelve }.toInt()
    val hayUnidadesVendidas = unidadesSinVolver > 0

    // Si ya se vendieron unidades en mostrador, el sistema activa automáticamente soloDeuda
    // para no forzar clics ni configuraciones innecesarias a la persona.
    LaunchedEffect(hayUnidadesVendidas) {
        if (hayUnidadesVendidas) {
            soloDeuda = true
        }
    }

    val plataADecidir = (plataPagada - saldoYaAcreditado).coerceAtLeast(0.0)
    val faltaDecidirPlata = plataADecidir > 0.01
    val referenciaObligatoria = metodoDevolucion in listOf("Transferencia", "Cheque", "Depósito")
    val puedeConfirmar = !cargandoLineas && motivoSeleccionado != null &&
            (!hayUnidadesVendidas || soloDeuda) &&
            (!faltaDecidirPlata || (respuestaPlata != null && (respuestaPlata != "DEVOLUCION_RECIBIDA" || (metodoDevolucion != null && (!referenciaObligatoria || referenciaDevolucion.trim().isNotBlank())))))

    BackHandler(enabled = true) { if (!procesando) onDismiss() }

    Dialog(
        onDismissRequest = { if (!procesando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AplicarBloqueoTecladoVentana()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.55f else 0.35f))
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 460.dp, max = 540.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = EstiloApple.fondoAgrupado,
                border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.5f)),
                shadowElevation = 18.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {

                    // ── 1. CABECERA APPLE DESAHOGADA (CERO APLASTAMIENTO) ──
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Fila superior: botón cerrar 'X' + título desahogado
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
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(EstiloApple.fondoPista)
                                            .clickable(enabled = !procesando) { onDismiss() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Cerrar",
                                            tint = FDColors.TextSecondary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    Text(
                                        text = "Anular Factura ${factura.numeroFactura.ifBlank { "" }}".trim(),
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = FDColors.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (plataPagada > 0.01) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = EstiloApple.ambar.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", plataPagada)}",
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EstiloApple.ambar
                                            ),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            // Fila de metadatos en su propio renglón limpio (sin competir por ancho)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Proveedor: ${factura.proveedorNombre}",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, color = FDColors.TextSecondary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = "·",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, color = FDColors.TextTertiary)
                                )
                                Text(
                                    text = factura.fechaRegistro,
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, color = FDColors.TextSecondary)
                                )
                                Text(
                                    text = "·",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, color = FDColors.TextTertiary)
                                )
                                Text(
                                    text = if (factura.esContado) "Contado" else "Crédito",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = EstiloApple.acento)
                                )
                            }
                        }
                    }

                    // ── 2. CUERPO CONTINUO DESAHOGADO (UN SOLO PANEL) ──
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {

                        // Aviso en vivo: otra terminal ya la anuló
                        if (anuladaEnVivo) {
                            NotaInformativaApple(
                                icono = Icons.Default.WarningAmber,
                                titulo = "Factura ya anulada",
                                texto = "Esta factura ya fue anulada hace un momento en otra terminal. Cierra esta ventana para actualizar.",
                                colorIcono = EstiloApple.rojo
                            )
                        }

                        // Error real si falló el guardado en Firebase
                        errorAnulacion?.let { err ->
                            NotaInformativaApple(
                                icono = Icons.Default.WarningAmber,
                                titulo = "No se pudo anular",
                                texto = err,
                                colorIcono = EstiloApple.rojo
                            )
                        }

                        // ── GRUPO 1: MOTIVO DE ANULACIÓN (SELECTOR DE RANGO COMPLETO) ──
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "MOTIVO DE ANULACIÓN",
                                style = EstiloApple.tituloGrupo,
                                modifier = Modifier.padding(start = 12.dp)
                            )

                            Box(modifier = Modifier.fillMaxWidth()) {
                                TarjetaGrupo {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { menuMotivosAbierto = true }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Motivo",
                                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                                            )
                                            Text(
                                                text = motivoSeleccionado ?: "Selecciona el motivo…",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (motivoSeleccionado != null) EstiloApple.acento else FDColors.TextTertiary
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Icon(
                                            imageVector = if (menuMotivosAbierto) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                            contentDescription = null,
                                            tint = EstiloApple.acento,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = menuMotivosAbierto,
                                    onDismissRequest = { menuMotivosAbierto = false }
                                ) {
                                    MOTIVOS_ANULACION_FACTURA.forEach { mot ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = mot,
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 14.sp,
                                                        fontWeight = if (mot == motivoSeleccionado) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (mot == motivoSeleccionado) EstiloApple.acento else FDColors.TextPrimary
                                                    )
                                                )
                                            },
                                            onClick = {
                                                motivoSeleccionado = mot
                                                menuMotivosAbierto = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // ── GRUPO 2: COMPROBANTE Y TRATAMIENTO DE INVENTARIO ──
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "TRATAMIENTO DE INVENTARIO EN ESTANTE",
                                style = EstiloApple.tituloGrupo,
                                modifier = Modifier.padding(start = 12.dp)
                            )

                            if (cargandoLineas) {
                                TarjetaGrupo {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = EstiloApple.acento, strokeWidth = 2.dp)
                                        Text("Verificando existencias en estante…", style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, color = FDColors.TextSecondary))
                                    }
                                }
                            } else if (hayUnidadesVendidas) {
                                // Mercadería vendida: el sistema no pregunta opciones imposibles
                                TarjetaGrupo {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .background(EstiloApple.ambar.copy(alpha = 0.15f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Default.Inventory2, null, tint = EstiloApple.ambar, modifier = Modifier.size(15.dp))
                                            }
                                            Column {
                                                Text(
                                                    text = "Inventario físico: Sin cambios",
                                                    style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
                                                )
                                                Text(
                                                    text = "${if (lineas.size == 1) "La unidad ya fue vendida en mostrador" else "$unidadesSinVolver unidades ya fueron vendidas en mostrador"}.",
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, color = FDColors.TextSecondary)
                                                )
                                            }
                                        }

                                        HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.35f))

                                        Text(
                                            text = "Al haberse vendido unidades en mostrador, el inventario permanece intacto y solo se anulará el comprobante contable.",
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary, lineHeight = 16.sp)
                                        )

                                        Surface(
                                            onClick = { onIrANotaCredito(factura) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = EstiloApple.acento.copy(alpha = 0.08f),
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "¿Deseas devolver producto al proveedor? Emitir Nota de Crédito →",
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EstiloApple.acento)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Mercadería completa en estante: selector con filas amplias
                                TarjetaGrupo {
                                    // Fila 1: Devolver al proveedor
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { soloDeuda = false }
                                            .padding(horizontal = 16.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Sí, devolver mercadería al proveedor",
                                                style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            )
                                            Text(
                                                text = "Descuenta $totalDevuelve ud(s) del inventario y las devuelve a ${factura.proveedorNombre}.",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                                            )
                                        }
                                        RadioButton(
                                            selected = !soloDeuda,
                                            onClick = { soloDeuda = false },
                                            colors = RadioButtonDefaults.colors(selectedColor = EstiloApple.acento)
                                        )
                                    }

                                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.35f), modifier = Modifier.padding(start = 16.dp))

                                    // Fila 2: Solo anular comprobante
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { soloDeuda = true }
                                            .padding(horizontal = 16.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "No, solo anular comprobante (deuda/papel)",
                                                style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            )
                                            Text(
                                                text = "Para errores de digitación o duplicados: el inventario físico no se toca.",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                                            )
                                        }
                                        RadioButton(
                                            selected = soloDeuda,
                                            onClick = { soloDeuda = true },
                                            colors = RadioButtonDefaults.colors(selectedColor = EstiloApple.acento)
                                        )
                                    }
                                }
                            }
                        }

                        // ── GRUPO 3: DESTINO DEL DINERO PAGADO (CELDAS COMPLETAS SIN APLASTAR) ──
                        if (hayDineroEnJuego && faltaDecidirPlata) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "¿QUÉ PASA CON $simboloMoneda ${String.format(Locale.US, "%.2f", plataADecidir)} PAGADOS?",
                                    style = EstiloApple.tituloGrupo,
                                    modifier = Modifier.padding(start = 12.dp)
                                )

                                TarjetaGrupo {
                                    // Opción 1: Saldo a favor (Default)
                                    val esSaldo = respuestaPlata == "SALDO_A_FAVOR"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                respuestaPlata = "SALDO_A_FAVOR"
                                                metodoDevolucion = null
                                                referenciaDevolucion = ""
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Saldo a favor con el proveedor",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = if (esSaldo) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (esSaldo) EstiloApple.acento else FDColors.TextPrimary
                                                )
                                            )
                                            Text(
                                                text = "Queda como crédito disponible para tus próximas compras a ${factura.proveedorNombre}.",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                                            )
                                        }
                                        if (esSaldo) {
                                            Icon(Icons.Default.Check, null, tint = EstiloApple.acento, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.35f), modifier = Modifier.padding(start = 16.dp))

                                    // Opción 2: Devolución ya recibida
                                    val esDevuelto = respuestaPlata == "DEVOLUCION_RECIBIDA"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { respuestaPlata = "DEVOLUCION_RECIBIDA" }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Devolución ya recibida",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = if (esDevuelto) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (esDevuelto) EstiloApple.acento else FDColors.TextPrimary
                                                )
                                            )
                                            Text(
                                                text = "El proveedor ya reembolsó el dinero en mano o cuenta.",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                                            )
                                        }
                                        if (esDevuelto) {
                                            Icon(Icons.Default.Check, null, tint = EstiloApple.acento, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    // Despliegue de método si eligió ya recibido
                                    AnimatedVisibility(
                                        visible = esDevuelto,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(EstiloApple.fondoPista.copy(alpha = 0.5f))
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = EstiloApple.fondoTarjeta,
                                                    border = BorderStroke(0.5.dp, EstiloApple.separador),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { menuMetodoAbierto = true }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            text = metodoDevolucion ?: "Selecciona método de devolución… *",
                                                            style = EstiloApple.cuerpo.copy(
                                                                fontSize = 13.5.sp,
                                                                color = if (metodoDevolucion != null) FDColors.TextPrimary else FDColors.TextTertiary
                                                            )
                                                        )
                                                        Icon(Icons.Default.ArrowDropDown, null, tint = EstiloApple.acento)
                                                    }
                                                }

                                                DropdownMenu(
                                                    expanded = menuMetodoAbierto,
                                                    onDismissRequest = { menuMetodoAbierto = false }
                                                ) {
                                                    listOf("Efectivo", "Transferencia", "Yape", "Plin", "Cheque", "Depósito").forEach { m ->
                                                        DropdownMenuItem(
                                                            text = { Text(m) },
                                                            onClick = {
                                                                metodoDevolucion = m
                                                                menuMetodoAbierto = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = referenciaDevolucion,
                                                onValueChange = { referenciaDevolucion = it },
                                                placeholder = { Text("N° de operación o cheque (opcional)", fontSize = 13.sp) },
                                                singleLine = true,
                                                textStyle = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                                                shape = RoundedCornerShape(10.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedContainerColor = EstiloApple.fondoTarjeta,
                                                    unfocusedContainerColor = EstiloApple.fondoTarjeta,
                                                    focusedBorderColor = EstiloApple.acento,
                                                    unfocusedBorderColor = EstiloApple.separador
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            )

                                            if ((metodoDevolucion ?: "").equals("Efectivo", ignoreCase = true)) {
                                                Text(
                                                    text = "💡 Recuerda ingresar ese efectivo a Caja (POS → INGRESO manual) para que cuadre el turno.",
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = EstiloApple.ambar)
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.35f), modifier = Modifier.padding(start = 16.dp))

                                    // Opción 3: Pérdida
                                    val esPerdida = respuestaPlata == "PERDIDA"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                respuestaPlata = "PERDIDA"
                                                metodoDevolucion = null
                                                referenciaDevolucion = ""
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Declarar como pérdida",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = if (esPerdida) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (esPerdida) EstiloApple.acento else FDColors.TextPrimary
                                                )
                                            )
                                            Text(
                                                text = "El dinero no se recuperará (aprobado por administración).",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                                            )
                                        }
                                        if (esPerdida) {
                                            Icon(Icons.Default.Check, null, tint = EstiloApple.acento, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // ── GRUPO 4: RESUMEN DE IMPACTO (LO QUE QUEDARÁ REGISTRADO) ──
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "QUEDARÁ REGISTRADO EN EL SISTEMA",
                                style = EstiloApple.tituloGrupo,
                                modifier = Modifier.padding(start = 12.dp)
                            )

                            TarjetaGrupo {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Comprobante
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Default.Receipt, null, tint = EstiloApple.rojo, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "Factura ${factura.numeroFactura.ifBlank { "sin número" }} queda ANULADA.",
                                            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                        )
                                    }

                                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.25f))

                                    // Inventario
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Default.Inventory2, null, tint = EstiloApple.acento, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = if (soloDeuda || hayUnidadesVendidas) "Inventario físico intacto (sin tocar estante)."
                                            else "$totalDevuelve ud(s) salen del estante y vuelven al proveedor.",
                                            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, color = FDColors.TextSecondary)
                                        )
                                    }

                                    // Dinero
                                    if (hayDineroEnJuego && faltaDecidirPlata) {
                                        HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.25f))

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Default.Payments, null, tint = EstiloApple.ambar, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = "$simboloMoneda ${String.format(Locale.US, "%.2f", plataADecidir)} quedan como ${textoRespuestaPlata(respuestaPlata)}.",
                                                style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, color = FDColors.TextSecondary)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ── 3. BOTONES DE ACCIÓN AL PIE DESAHOGADOS ──
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BotonPastilla(
                                texto = if (procesando) "Anulando factura…" else "Anular Factura ${factura.numeroFactura.ifBlank { "" }}".trim(),
                                onClick = {
                                    if (!anuladaEnVivo) {
                                        onConfirmar(
                                            motivoSeleccionado ?: "",
                                            respuestaPlata,
                                            metodoDevolucion,
                                            referenciaDevolucion,
                                            !soloDeuda && !sinLineas
                                        )
                                    }
                                },
                                principal = true,
                                habilitado = !procesando && puedeConfirmar && !anuladaEnVivo,
                                cargando = procesando,
                                colorFondo = EstiloApple.rojo,
                                colorTexto = Color.White,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            )

                            BotonPastilla(
                                texto = "No anular, conservar factura",
                                onClick = { if (!procesando) onDismiss() },
                                habilitado = !procesando,
                                colorFondo = Color.Transparent,
                                colorTexto = EstiloApple.acento,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
