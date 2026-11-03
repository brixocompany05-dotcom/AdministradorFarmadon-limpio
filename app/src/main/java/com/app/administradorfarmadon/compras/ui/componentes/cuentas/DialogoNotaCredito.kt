package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.CatalogoMotivosNotaCredito
import com.app.administradorfarmadon.compras.logica.montoSugeridoPorSalida
import com.app.administradorfarmadon.compras.logica.numeroNotaYaRegistrada
import com.app.administradorfarmadon.compras.logica.sugerirSiguienteNumeroDoc
import com.app.administradorfarmadon.compras.logica.textoDecimalCorto
import com.app.administradorfarmadon.compras.logica.validarMontoNc
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Diálogo modal Apple Pro para registrar Nota de Crédito / Ajuste Fiscal de Factura de Compra (R1, R3, R19, R23, R25, F3).
 *
 * Reglas de negocio gobernadas:
 * 1. Proporción Sheet compacta (~520dp) que previene desbordes y scroll en tablets.
 * 2. Modo dual: Ajuste General (monto vacío que se escribe a mano o se llena con "Todo") o Asistente por Producto Faltante/Dañado.
 * 3. En modo por producto, descuenta unidades ya ajustadas previamente en [FacturaCompra.ajustesFactura] para no sobre-acreditar.
 * 4. Pasa los datos completos del producto ([ItemFacturaCompra.productoId], [ItemFacturaCompra.productoNombre], [ItemFacturaCompra.loteNumero], cantidad)
 *    al contrato padre canónico de Firebase (SSOT R25).
 * 5. Correlativo inteligente: sugiere el siguiente consecutivo si existen series previas en la farmacia, pero no inventa números ficticios si no hay serie.
 * 6. Selector de motivo fiscal oficial en una sola fila compacta con menú desplegable nativo (cero espacio desperdiciado).
 * 7. Previsualización de liquidación tipo recibo Apple con cálculo honesto de saldo a favor generado en el servidor.
 *
 * @param factura Instancia de [FacturaCompra] objeto del ajuste.
 * @param facturasTodas Lista de facturas vigentes para comprobación de duplicados y series.
 * @param procesando Indicador de transacción en curso.
 * @param estadoFactura Estado del comprobante.
 * @param autorizadoPlata Booleano que indica si el rol posee permiso financiero.
 * @param errorNotaCredito Mensaje de error desacoplado del flujo de ajuste (R19).
 * @param simboloMoneda Símbolo monetario canónico provisto por UDF (Freno F3).
 * @param onDismiss Callback de cierre o cancelación.
 * @param onConfirmarNota Callback con número de documento, monto, motivo y rastro del producto (si aplica).
 */
@Composable
fun DialogoNotaCredito(
    factura: FacturaCompra,
    facturasTodas: List<FacturaCompra> = emptyList(),
    procesando: Boolean = false,
    estadoFactura: String? = null,
    autorizadoPlata: Boolean,
    errorNotaCredito: String? = null,
    simboloMoneda: String,
    onDismiss: () -> Unit,
    onConfirmarNota: (
        numeroDocumento: String,
        monto: Double,
        motivo: String,
        productoId: String,
        productoNombre: String,
        loteNumero: String,
        cantidad: Double
    ) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isKeyboardVisible = WindowInsets.ime.getBottom(density) > 0

    BackHandler(enabled = true) {
        when {
            isKeyboardVisible -> { keyboardController?.hide(); focusManager.clearFocus(force = true) }
            !procesando -> onDismiss()
            else -> {}
        }
    }

    val esAnulada = estadoFactura.equals("ANULADA", ignoreCase = true)
    val totalPapel = factura.totalPapel
    val totalAjustes = factura.totalAjustes
    val maximoAjustable = (totalPapel - totalAjustes).coerceAtLeast(0.0)
    val maximoAjustableRedondeado = Math.round(maximoAjustable * 100.0) / 100.0
    val totalAbonado = factura.totalAbonadoReal
    val sinSaldoAjustable = maximoAjustableRedondeado <= 0.0

    // Correlativo sugerido por la serie registrada en esta factura o en facturas del mismo proveedor (R28, F6)
    val seriesExistentes = remember(factura.id, facturasTodas) {
        val enFactura = factura.ajustesFactura.map { it.numeroDocumento }.filter { it.isNotBlank() }
        if (enFactura.isNotEmpty()) enFactura
        else facturasTodas.filter { it.proveedorId == factura.proveedorId }
            .flatMap { it.ajustesFactura.map { a -> a.numeroDocumento } }
            .filter { it.isNotBlank() }
    }
    val numeroSugerido = remember(seriesExistentes) {
        sugerirSiguienteNumeroDoc(seriesExistentes)
    }
    var numeroDocumento by remember(factura.id, numeroSugerido) {
        mutableStateOf(numeroSugerido)
    }

    // El monto nace vacío: la nota casi nunca cubre la factura completa, y un total
    // precargado se emite sin querer. "Todo" sigue llenándolo con un solo toque (R18, R22).
    var montoTexto by remember(factura.id) { mutableStateOf("") }

    // Motivo por defecto: Mercadería incompleta (el caso más habitual de farmacia)
    var motivoSeleccionado by remember(factura.id) {
        mutableStateOf(CatalogoMotivosNotaCredito.MOTIVOS.firstOrNull() ?: "Mercadería incompleta (faltó cantidad)")
    }
    var errorMonto by remember(factura.id) { mutableStateOf<String?>(null) }
    var errorDoc by remember(factura.id) { mutableStateOf<String?>(null) }

    // Comprueba si al menos un ítem de la factura tiene unidades disponibles de ajuste (R13, R26)
    val hayItemsConSaldoDisponible = remember(factura.items, factura.ajustesFactura) {
        factura.items.any { item ->
            CalculoFinancieroFactura.calcularUnidadesDisponiblesItem(item, factura.items, factura.ajustesFactura) > 0.001
        }
    }
    val tieneItemsFactura = factura.items.isNotEmpty() && hayItemsConSaldoDisponible
    var modoPorProducto by remember(factura.id) { mutableStateOf(false) }

    // Identificación por llave compuesta (productoId + loteNumero) para evitar colisiones entre lotes (R13, R26)
    val primerItemDisponible = remember(factura.items, factura.ajustesFactura) {
        factura.items.firstOrNull { item ->
            CalculoFinancieroFactura.calcularUnidadesDisponiblesItem(item, factura.items, factura.ajustesFactura) > 0.001
        } ?: factura.items.firstOrNull()
    }

    val primeraClave = primerItemDisponible?.let {
        CalculoFinancieroFactura.claveLineaFactura(it.productoId, it.loteNumero)
    } ?: ""

    var lineaSeleccionadaClave by remember(factura.id) {
        mutableStateOf(primeraClave)
    }

    val itemElegido = remember(lineaSeleccionadaClave, factura.items) {
        factura.items.find {
            CalculoFinancieroFactura.claveLineaFactura(it.productoId, it.loteNumero) == lineaSeleccionadaClave
        } ?: primerItemDisponible ?: factura.items.firstOrNull()
    }

    // Cantidad máxima disponible para la línea actual (restringido a unidades con costo/compradas, R13)
    val cantDisponibleItemActual = remember(itemElegido, factura.items, factura.ajustesFactura) {
        if (itemElegido == null) 0.0
        else CalculoFinancieroFactura.calcularUnidadesDisponiblesItem(itemElegido, factura.items, factura.ajustesFactura)
    }

    var cantidadFaltante by remember(factura.id, itemElegido) {
        val inicial = if (cantDisponibleItemActual >= 1.0) 1.0 else cantDisponibleItemActual
        mutableStateOf(inicial)
    }

    // Cálculos de precisión decimal
    val montoNumerico = montoTexto.replace(',', '.').toDoubleOrNull()?.let { Math.round(it * 100.0) / 100.0 } ?: 0.0
    val montoValido = montoNumerico > 0.0 && montoNumerico <= maximoAjustableRedondeado
    val documentoValido = numeroDocumento.trim().isNotBlank()
    val motivoValido = CatalogoMotivosNotaCredito.esValido(motivoSeleccionado)

    // Un número de nota pertenece al proveedor que la emite: se compara solo con las
    // notas de ese mismo proveedor. Dos proveedores distintos pueden repetir número
    // (cada uno lleva su serie) sin que sea un duplicado (R3, R28).
    val numeroDuplicado = numeroNotaYaRegistrada(
        numeroDocumento = numeroDocumento,
        facturas = facturasTodas.ifEmpty { listOf(factura) },
        facturaObjetivo = factura
    )

    val errorMontoVivo = when {
        montoNumerico > maximoAjustableRedondeado ->
            "El saldo ajustable bajó a $simboloMoneda ${String.format(Locale.US, "%.2f", maximoAjustableRedondeado)} en otra terminal."
        else -> errorMonto
    }

    val puedeConfirmar = autorizadoPlata && !esAnulada && !sinSaldoAjustable && documentoValido && montoValido && motivoValido && !procesando && !numeroDuplicado

    val totalDespues = (maximoAjustable - montoNumerico).coerceAtLeast(0.0)
    val saldoDespues = (totalDespues - totalAbonado).coerceAtLeast(0.0)
    val quedaraSaldada = saldoDespues <= 0.01

    Dialog(
        onDismissRequest = { if (!procesando) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        AplicarBloqueoTecladoVentana()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .wrapContentHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Cabecera Apple Pro
                    NotaCreditoHeaderApple(
                        numeroFactura = factura.numeroFactura,
                        proveedorNombre = factura.proveedorNombre.ifBlank { "PROVEEDOR GENERAL" },
                        procesando = procesando,
                        onDismiss = onDismiss
                    )

                    HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)

                    if (esAnulada) {
                        NotaCreditoFacturaAnuladaAviso()
                    } else if (sinSaldoAjustable) {
                        NotaCreditoSinSaldoAviso(simboloMoneda, totalPapel, totalAjustes)
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Mini Context Hero: 1 sola fila limpia de contexto financiero
                            NotaCreditoMiniContexto(
                                simboloMoneda = simboloMoneda,
                                totalPapel = totalPapel,
                                totalAbonado = totalAbonado,
                                maximoAjustable = maximoAjustable
                            )

                            // Conmutador de modo de automatización (solo si la factura tiene items)
                            if (tieneItemsFactura) {
                                AppleSegmentedModeSwitch(
                                    modoPorProducto = modoPorProducto,
                                    onSelectModo = { porProducto ->
                                        modoPorProducto = porProducto
                                        if (porProducto) {
                                            motivoSeleccionado = "Mercadería incompleta (faltó cantidad)"
                                            val costoUnit = itemElegido?.costoUnitario ?: 0.0
                                            val cantMax = cantDisponibleItemActual
                                            cantidadFaltante = if (cantMax >= 1.0) 1.0 else cantMax
                                            val calculado = montoSugeridoPorSalida(cantidadFaltante, costoUnit)
                                                .coerceAtMost(maximoAjustableRedondeado)
                                            montoTexto = String.format(Locale.US, "%.2f", calculado)
                                            errorMonto = null
                                        } else {
                                            // Volver al ajuste general no deja un total puesto:
                                            // se escribe el monto real o se pide "Todo".
                                            montoTexto = ""
                                            errorMonto = null
                                        }
                                    }
                                )
                            }

                            // Subpanel asistido de producto faltante (aparece suavemente si el usuario activa el modo)
                            AnimatedVisibility(
                                visible = modoPorProducto && tieneItemsFactura && itemElegido != null,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                itemElegido?.let { item ->
                                    NotaCreditoAsistenteProducto(
                                        items = factura.items,
                                        itemSeleccionado = item,
                                        cantidadFaltante = cantidadFaltante,
                                        cantidadDisponibleMax = cantDisponibleItemActual,
                                        ajustesFactura = factura.ajustesFactura,
                                        simboloMoneda = simboloMoneda,
                                        onSelectProducto = { nuevoItem ->
                                            lineaSeleccionadaClave = CalculoFinancieroFactura.claveLineaFactura(nuevoItem.productoId, nuevoItem.loteNumero)
                                            val dispNuevo = CalculoFinancieroFactura.calcularUnidadesDisponiblesItem(nuevoItem, factura.items, factura.ajustesFactura)
                                            cantidadFaltante = if (dispNuevo >= 1.0) 1.0 else dispNuevo
                                            val calculado = montoSugeridoPorSalida(cantidadFaltante, nuevoItem.costoUnitario)
                                                .coerceAtMost(maximoAjustableRedondeado)
                                            montoTexto = String.format(Locale.US, "%.2f", calculado)
                                            errorMonto = null
                                        },
                                        onCambiarCantidad = { delta ->
                                            val cantMax = cantDisponibleItemActual
                                            val minCant = if (cantMax >= 1.0) 1.0 else cantMax
                                            val nuevaCant = (cantidadFaltante + delta).coerceIn(minCant, cantMax)
                                            cantidadFaltante = nuevaCant
                                            val calculado = montoSugeridoPorSalida(nuevaCant, item.costoUnitario)
                                                .coerceAtMost(maximoAjustableRedondeado)
                                            montoTexto = String.format(Locale.US, "%.2f", calculado)
                                            errorMonto = null
                                        }
                                    )
                                }
                            }

                            // Formulario Agrupado Inset Estilo Apple (1 fila por campo, cero desorden)
                            Surface(
                                color = EstiloApple.fondoTarjeta,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    // Fila 1: Número de documento (Autocompletado si hay serie, o vacío para ingresar)
                                    FilaDocumentoApple(
                                        numeroDocumento = numeroDocumento,
                                        numeroSugerido = numeroSugerido,
                                        errorDoc = errorDoc,
                                        numeroDuplicado = numeroDuplicado,
                                        habilitado = !procesando && autorizadoPlata,
                                        onValueChange = {
                                            numeroDocumento = it.uppercase()
                                            errorDoc = null
                                        },
                                        onRestaurarSugerido = {
                                            numeroDocumento = numeroSugerido
                                            errorDoc = null
                                        }
                                    )

                                    HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f), thickness = 0.5.dp)

                                    // Fila 2: Monto a acreditar (Destacado con botón 'Todo')
                                    FilaMontoApple(
                                        montoTexto = montoTexto,
                                        maximoAjustable = maximoAjustableRedondeado,
                                        simboloMoneda = simboloMoneda,
                                        errorMonto = errorMontoVivo,
                                        habilitado = !procesando && autorizadoPlata,
                                        esModoPorProducto = modoPorProducto,
                                        onMontoChange = {
                                            montoTexto = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                            errorMonto = validarMontoNc(montoTexto, maximoAjustableRedondeado, simboloMoneda)
                                        },
                                        onLlenarTotal = {
                                            if (modoPorProducto && itemElegido != null) {
                                                cantidadFaltante = cantDisponibleItemActual
                                                val calculado = montoSugeridoPorSalida(cantDisponibleItemActual, itemElegido.costoUnitario)
                                                    .coerceAtMost(maximoAjustableRedondeado)
                                                montoTexto = String.format(Locale.US, "%.2f", calculado)
                                                errorMonto = null
                                            } else {
                                                montoTexto = String.format(Locale.US, "%.2f", maximoAjustableRedondeado)
                                                errorMonto = null
                                            }
                                        }
                                    )

                                    HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f), thickness = 0.5.dp)

                                    // Fila 3: Motivo Oficial (1 Sola Fila con Selector Apple Nativo)
                                    FilaMotivoApple(
                                        motivoSeleccionado = motivoSeleccionado,
                                        habilitado = !procesando && autorizadoPlata,
                                        onMotivoSeleccionado = { motivoSeleccionado = it }
                                    )
                                }
                            }

                            // Errores o advertencias de rol
                            if (!autorizadoPlata) {
                                Text(
                                    text = "Esta acción requiere rol de Administración para registrar ajustes contables.",
                                    style = TextStyle(fontSize = 11.5.sp, color = EstiloApple.rojo, fontWeight = FontWeight.Medium)
                                )
                            }
                            if (errorNotaCredito != null) {
                                Text(
                                    text = errorNotaCredito,
                                    style = TextStyle(fontSize = 11.5.sp, color = EstiloApple.rojo, fontWeight = FontWeight.Medium)
                                )
                            }

                            // Aviso de salida física: la nota mueve dinero, no inventario.
                            // Solo aparece en los motivos donde la mercadería sí sale del
                            // almacén (R3, R13: el stock nunca cambia en silencio).
                            if (CatalogoMotivosNotaCredito.exigeSalidaFisica(motivoSeleccionado)) {
                                AvisoSalidaFisicaNotaCredito()
                            }

                            // Recibo de impacto en vivo: solo cuando ya hay un monto real.
                            if (montoNumerico > 0.0) {
                                NotaCreditoReciboImpacto(
                                    simboloMoneda = simboloMoneda,
                                    totalPapel = totalPapel,
                                    totalAjustes = totalAjustes,
                                    totalDespues = totalDespues,
                                    totalAbonado = totalAbonado,
                                    saldoDespues = saldoDespues,
                                    montoNumerico = montoNumerico,
                                    quedaraSaldada = quedaraSaldada
                                )
                            }
                        }

                        // Footer de acción Apple Pro
                        HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EstiloApple.fondoTarjeta)
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                                color = EstiloApple.fondoTarjeta,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clickable(enabled = !procesando) { onDismiss() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Cancelar",
                                        style = TextStyle(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EstiloApple.textoSecundario
                                        )
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (puedeConfirmar) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .weight(1.8f)
                                    .height(40.dp)
                                    .clickable(enabled = puedeConfirmar) {
                                        if (!puedeConfirmar) return@clickable
                                        keyboardController?.hide()
                                        focusManager.clearFocus()

                                        if (modoPorProducto && itemElegido != null) {
                                            val montoCalculado = montoSugeridoPorSalida(cantidadFaltante, itemElegido.costoUnitario)
                                                .coerceAtMost(maximoAjustableRedondeado)
                                            onConfirmarNota(
                                                numeroDocumento.trim().uppercase(),
                                                montoCalculado,
                                                motivoSeleccionado.trim(),
                                                itemElegido.productoId,
                                                itemElegido.productoNombre,
                                                itemElegido.loteNumero,
                                                cantidadFaltante
                                            )
                                        } else {
                                            onConfirmarNota(
                                                numeroDocumento.trim().uppercase(),
                                                montoNumerico,
                                                motivoSeleccionado.trim(),
                                                "",
                                                "",
                                                "",
                                                0.0
                                            )
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (procesando) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        // El monto solo se anuncia cuando existe: nunca un
                                        // "S/ 0.00" que parezca una nota de cero (R3).
                                        Text(
                                            text = if (montoNumerico > 0.0) {
                                                "Emitir Nota · $simboloMoneda ${String.format(Locale.US, "%.2f", montoNumerico)}"
                                            } else {
                                                "Emitir Nota"
                                            },
                                            style = TextStyle(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// COMPONENTES AUXILIARES DEDICADOS ESTILO APPLE PRO (R23, F7)
// =========================================================================

/** Cabecera limpia Apple Sheet con título y botón circular de cierre */
@Composable
private fun NotaCreditoHeaderApple(
    numeroFactura: String,
    proveedorNombre: String,
    procesando: Boolean,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Nota de Crédito",
                style = TextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = EstiloApple.textoTitulo,
                    letterSpacing = (-0.3).sp
                )
            )
            Text(
                text = "Factura N° $numeroFactura · $proveedorNombre",
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = EstiloApple.textoSecundario
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = { if (!procesando) onDismiss() },
            enabled = !procesando,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .border(0.8.dp, EstiloApple.bordeTarjeta, CircleShape)
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Cerrar",
                tint = EstiloApple.textoSecundario,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/** Mini barra horizontal de contexto financiero */
@Composable
private fun NotaCreditoMiniContexto(
    simboloMoneda: String,
    totalPapel: Double,
    totalAbonado: Double,
    maximoAjustable: Double
) {
    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Factura Papel:", style = TextStyle(fontSize = 11.5.sp, color = EstiloApple.textoMuted, fontWeight = FontWeight.Medium))
                Text("$simboloMoneda ${String.format(Locale.US, "%.2f", totalPapel)}", style = TextStyle(fontSize = 12.5.sp, color = EstiloApple.textoTitulo, fontWeight = FontWeight.Bold))
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Abonado:", style = TextStyle(fontSize = 11.5.sp, color = EstiloApple.textoMuted, fontWeight = FontWeight.Medium))
                Text("$simboloMoneda ${String.format(Locale.US, "%.2f", totalAbonado)}", style = TextStyle(fontSize = 12.5.sp, color = EstiloApple.verde, fontWeight = FontWeight.Bold))
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Máx. Ajustable:", style = TextStyle(fontSize = 11.5.sp, color = EstiloApple.textoMuted, fontWeight = FontWeight.Medium))
                Text("$simboloMoneda ${String.format(Locale.US, "%.2f", maximoAjustable)}", style = TextStyle(fontSize = 13.sp, color = EstiloApple.acento, fontWeight = FontWeight.ExtraBold))
            }
        }
    }
}

/** Control segmentado de estilo Apple para alternar entre Ajuste General o Por Producto */
@Composable
private fun AppleSegmentedModeSwitch(
    modoPorProducto: Boolean,
    onSelectModo: (Boolean) -> Unit
) {
    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(9.dp),
        modifier = Modifier.fillMaxWidth().height(34.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val bgGeneral by animateColorAsState(if (!modoPorProducto) EstiloApple.segmentoActivo else Color.Transparent, label = "bgGen")
            val fgGeneral by animateColorAsState(if (!modoPorProducto) EstiloApple.textoTitulo else EstiloApple.textoSecundario, label = "fgGen")

            val bgProd by animateColorAsState(if (modoPorProducto) EstiloApple.segmentoActivo else Color.Transparent, label = "bgProd")
            val fgProd by animateColorAsState(if (modoPorProducto) EstiloApple.textoTitulo else EstiloApple.textoSecundario, label = "fgProd")

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(7.dp))
                    .background(bgGeneral)
                    .clickable { onSelectModo(false) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⚡ Ajuste General",
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fgGeneral)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(7.dp))
                    .background(bgProd)
                    .clickable { onSelectModo(true) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "📦 Por Producto Faltante",
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fgProd)
                )
            }
        }
    }
}

/** Subpanel asistido que calcula automáticamente el importe por producto faltante o devuelto */
@Composable
private fun NotaCreditoAsistenteProducto(
    items: List<ItemFacturaCompra>,
    itemSeleccionado: ItemFacturaCompra,
    cantidadFaltante: Double,
    cantidadDisponibleMax: Double,
    ajustesFactura: List<com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura>,
    simboloMoneda: String,
    onSelectProducto: (ItemFacturaCompra) -> Unit,
    onCambiarCantidad: (Double) -> Unit
) {
    var expandirMenuProducto by remember { mutableStateOf(false) }

    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🔍 Producto de la factura:",
                    style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = EstiloApple.acento)
                )
                Text(
                    text = "Costo Unit: $simboloMoneda ${String.format(Locale.US, "%.2f", itemSeleccionado.costoUnitario)}",
                    style = TextStyle(fontSize = 11.sp, color = EstiloApple.textoMuted)
                )
            }

            // Desplegable de selección del producto
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clickable { expandirMenuProducto = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val maxItemAcreditable = CalculoFinancieroFactura.calcularMaximoAcreditableItem(
                            itemSeleccionado.cantidadComprada,
                            itemSeleccionado.cantidadTotal
                        )
                        val yaAjustada = CalculoFinancieroFactura.calcularUnidadesAjustadasDeLinea(
                            itemSeleccionado,
                            items,
                            ajustesFactura
                        )
                        val dispTexto = if (yaAjustada > 0.001) {
                            "(${textoDecimalCorto(cantidadDisponibleMax)} disp. de ${textoDecimalCorto(maxItemAcreditable)})"
                        } else {
                            "(${textoDecimalCorto(maxItemAcreditable)} facturados)"
                        }

                        val etiquetaSeleccionada = buildString {
                            append(itemSeleccionado.productoNombre.ifBlank { "Producto" })
                            if (itemSeleccionado.loteNumero.isNotBlank()) {
                                append(" · Lote: ")
                                append(itemSeleccionado.loteNumero)
                            }
                            append(" ")
                            append(dispTexto)
                        }

                        Text(
                            text = etiquetaSeleccionada,
                            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = EstiloApple.textoTitulo),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Default.ArrowDropDown, null, tint = EstiloApple.acento, modifier = Modifier.size(18.dp))
                    }
                }

                DropdownMenu(
                    expanded = expandirMenuProducto,
                    onDismissRequest = { expandirMenuProducto = false },
                    modifier = Modifier.background(EstiloApple.fondoTarjeta)
                ) {
                    items.forEach { item ->
                        val disp = CalculoFinancieroFactura.calcularUnidadesDisponiblesItem(item, items, ajustesFactura)
                        val estaAgotado = disp <= 0.001
                        val maxItemAcreditable = CalculoFinancieroFactura.calcularMaximoAcreditableItem(
                            item.cantidadComprada,
                            item.cantidadTotal
                        )

                        val nombreOpcion = buildString {
                            append(item.productoNombre.ifBlank { "Producto" })
                            if (item.loteNumero.isNotBlank()) {
                                append(" · Lote: ")
                                append(item.loteNumero)
                            }
                        }

                        DropdownMenuItem(
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = nombreOpcion,
                                        style = TextStyle(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (estaAgotado) EstiloApple.textoMuted else EstiloApple.textoTitulo
                                        )
                                    )
                                    val detalleTexto = if (estaAgotado) {
                                        "Totalmente acreditado en notas anteriores (${textoDecimalCorto(maxItemAcreditable)} un.)"
                                    } else {
                                        "Costo: $simboloMoneda ${String.format(Locale.US, "%.2f", item.costoUnitario)} · ${textoDecimalCorto(disp)} disponibles"
                                    }
                                    Text(
                                        text = detalleTexto,
                                        style = TextStyle(fontSize = 10.5.sp, color = if (estaAgotado) EstiloApple.rojo else EstiloApple.textoSecundario)
                                    )
                                }
                            },
                            enabled = !estaAgotado,
                            onClick = {
                                onSelectProducto(item)
                                expandirMenuProducto = false
                            }
                        )
                    }
                }
            }

            // Stepper de cantidad no entregada
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cantidad faltante o dañada:",
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = EstiloApple.textoSecundario)
                )

                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.height(30.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clickable { onCambiarCantidad(-1.0) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("−", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = EstiloApple.acento))
                        }

                        Text(
                            text = textoDecimalCorto(cantidadFaltante),
                            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = EstiloApple.textoTitulo),
                            modifier = Modifier.width(36.dp),
                            textAlign = TextAlign.Center
                        )

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clickable { onCambiarCantidad(1.0) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = EstiloApple.acento))
                        }
                    }
                }
            }
        }
    }
}

/** Fila Inset 1: N° Documento */
@Composable
private fun FilaDocumentoApple(
    numeroDocumento: String,
    numeroSugerido: String,
    errorDoc: String?,
    numeroDuplicado: Boolean,
    habilitado: Boolean,
    onValueChange: (String) -> Unit,
    onRestaurarSugerido: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "N° Documento",
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = EstiloApple.textoTitulo)
            )
            if (numeroSugerido.isNotBlank() && numeroDocumento == numeroSugerido) {
                Surface(
                    color = EstiloApple.acento.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "Sugerido",
                        style = TextStyle(fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = EstiloApple.acento),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            } else if (numeroSugerido.isNotBlank() && numeroDocumento != numeroSugerido) {
                Surface(
                    color = EstiloApple.fondoPista,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.clickable(onClick = onRestaurarSugerido)
                ) {
                    Text(
                        text = "⚡ Usar $numeroSugerido",
                        style = TextStyle(fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = EstiloApple.acento),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }

        BasicTextField(
            value = numeroDocumento,
            onValueChange = onValueChange,
            enabled = habilitado,
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (errorDoc != null || numeroDuplicado) EstiloApple.rojo else EstiloApple.textoTitulo,
                textAlign = TextAlign.End
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            decorationBox = { innerTextField ->
                if (numeroDocumento.isBlank()) {
                    Text(
                        text = "Ej: NC01-00001234",
                        style = TextStyle(fontSize = 13.sp, color = EstiloApple.textoMuted, textAlign = TextAlign.End),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                innerTextField()
            },
            modifier = Modifier.width(170.dp)
        )
    }

    if (numeroDuplicado) {
        Text(
            text = "Este número ya fue registrado.",
            style = TextStyle(fontSize = 10.5.sp, color = EstiloApple.rojo),
            modifier = Modifier.padding(start = 14.dp, bottom = 6.dp)
        )
    } else if (errorDoc != null) {
        Text(
            text = errorDoc,
            style = TextStyle(fontSize = 10.5.sp, color = EstiloApple.rojo),
            modifier = Modifier.padding(start = 14.dp, bottom = 6.dp)
        )
    }
}

/** Fila Inset 2: Monto a Acreditar */
@Composable
private fun FilaMontoApple(
    montoTexto: String,
    maximoAjustable: Double,
    simboloMoneda: String,
    errorMonto: String?,
    habilitado: Boolean,
    esModoPorProducto: Boolean = false,
    onMontoChange: (String) -> Unit,
    onLlenarTotal: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Monto a Acreditar",
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = EstiloApple.textoTitulo)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "$simboloMoneda",
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = EstiloApple.textoMuted)
            )

            BasicTextField(
                value = montoTexto,
                onValueChange = onMontoChange,
                enabled = habilitado && !esModoPorProducto,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (errorMonto != null) EstiloApple.rojo else if (esModoPorProducto) EstiloApple.textoTitulo else EstiloApple.acento,
                    textAlign = TextAlign.End
                ),
                cursorBrush = SolidColor(EstiloApple.acento),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                decorationBox = { innerTextField ->
                    // La casilla vacía se ve como casilla, no como un monto en cero (R18).
                    if (montoTexto.isBlank()) {
                        Text(
                            text = "0.00",
                            style = TextStyle(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = EstiloApple.textoMuted,
                                textAlign = TextAlign.End
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    innerTextField()
                },
                modifier = Modifier.width(90.dp)
            )

            Surface(
                color = EstiloApple.acento.copy(alpha = 0.10f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(0.8.dp, EstiloApple.acento.copy(alpha = 0.3f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = habilitado, onClick = onLlenarTotal)
            ) {
                Text(
                    text = "Todo",
                    style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EstiloApple.acento),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                )
            }
        }
    }

    if (errorMonto != null) {
        Text(
            text = errorMonto,
            style = TextStyle(fontSize = 10.5.sp, color = EstiloApple.rojo),
            modifier = Modifier.padding(start = 14.dp, bottom = 6.dp)
        )
    }
}

/** Fila Inset 3: Motivo Oficial (1 sola fila limpia con menú desplegable nativo) */
@Composable
private fun FilaMotivoApple(
    motivoSeleccionado: String,
    habilitado: Boolean,
    onMotivoSeleccionado: (String) -> Unit
) {
    var expandirMenuMotivo by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = habilitado) { expandirMenuMotivo = true }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Motivo Fiscal",
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = EstiloApple.textoTitulo)
        )

        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = motivoSeleccionado,
                    style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = EstiloApple.acento),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 240.dp)
                )
                Icon(
                    Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(16.dp)
                )
            }

            DropdownMenu(
                expanded = expandirMenuMotivo,
                onDismissRequest = { expandirMenuMotivo = false },
                modifier = Modifier.background(EstiloApple.fondoTarjeta)
            ) {
                CatalogoMotivosNotaCredito.MOTIVOS.forEach { motivo ->
                    val esActual = motivo == motivoSeleccionado
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = motivo,
                                    style = TextStyle(
                                        fontSize = 12.sp,
                                        fontWeight = if (esActual) FontWeight.Bold else FontWeight.Normal,
                                        color = if (esActual) EstiloApple.acento else EstiloApple.textoTitulo
                                    )
                                )
                                if (esActual) {
                                    Icon(Icons.Default.Check, null, tint = EstiloApple.acento, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        onClick = {
                            onMotivoSeleccionado(motivo)
                            expandirMenuMotivo = false
                        }
                    )
                }
            }
        }
    }
}

/** Recibo de impacto financiero resumido en 2 líneas */
@Composable
private fun NotaCreditoReciboImpacto(
    simboloMoneda: String,
    totalPapel: Double,
    totalAjustes: Double,
    totalDespues: Double,
    totalAbonado: Double,
    saldoDespues: Double,
    montoNumerico: Double,
    quedaraSaldada: Boolean
) {
    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Nuevo total factura tras ajuste:",
                    style = TextStyle(fontSize = 12.sp, color = EstiloApple.textoSecundario)
                )
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", totalDespues)}",
                    style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = EstiloApple.textoTitulo)
                )
            }

            HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Impacto contable:",
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = EstiloApple.textoTitulo)
                )

                if (quedaraSaldada) {
                    val creditoNuevo = CalculoFinancieroFactura.calcularCreditoNuevoPorNotaCredito(
                        totalPapel = totalPapel,
                        totalAjustesPrevios = totalAjustes,
                        montoNuevaNc = montoNumerico,
                        totalAbonadoVigente = totalAbonado
                    )
                    val textoExceso = if (creditoNuevo > 0.01) " (+$simboloMoneda ${String.format(Locale.US, "%.2f", creditoNuevo)} a favor)" else ""
                    Text(
                        text = "Factura 100% SALDADA$textoExceso",
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EstiloApple.verde)
                    )
                } else {
                    Text(
                        text = "Saldo restante: $simboloMoneda ${String.format(Locale.US, "%.2f", saldoDespues)}",
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = EstiloApple.acento)
                    )
                }
            }
        }
    }
}

/**
 * Aviso honesto para los motivos donde la mercadería sale del almacén (R3, R13).
 *
 * La nota de crédito ajusta el dinero de la factura; el inventario no se toca solo.
 * La salida física se registra desde el lote del producto, para que nadie crea que
 * el stock ya quedó cuadrado.
 */
@Composable
private fun AvisoSalidaFisicaNotaCredito() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = EstiloApple.ambar,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(15.dp)
        )
        Text(
            text = "Esto ajusta el dinero de la factura. La mercadería que sale del almacén " +
                "se descuenta aparte: registra la devolución desde el lote en Inventario.",
            style = TextStyle(fontSize = 11.5.sp, color = EstiloApple.textoSecundario),
            modifier = Modifier.weight(1f)
        )
    }
}

/** Aviso informativo cuando la factura está anulada */
@Composable
private fun NotaCreditoFacturaAnuladaAviso() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = EstiloApple.rojo.copy(alpha = 0.08f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, EstiloApple.rojo.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = EstiloApple.rojo, modifier = Modifier.size(32.dp))
                Text("FACTURA ANULADA", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = EstiloApple.rojo))
                Text(
                    "Una factura anulada carece de saldo pendiente. No es posible asociarle notas de crédito.",
                    style = TextStyle(fontSize = 12.sp, color = EstiloApple.textoSecundario),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Aviso informativo cuando la factura ya no tiene saldo ajustable */
@Composable
private fun NotaCreditoSinSaldoAviso(
    simboloMoneda: String,
    totalPapel: Double,
    totalAjustes: Double
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = EstiloApple.ambar.copy(alpha = 0.08f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, EstiloApple.ambar.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = EstiloApple.ambar, modifier = Modifier.size(32.dp))
                Text("FACTURA TOTALMENTE AJUSTADA", style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = EstiloApple.textoTitulo))
                Text(
                    text = "El total de papel ($simboloMoneda ${String.format(Locale.US, "%.2f", totalPapel)}) ya fue cubierto en su totalidad por notas de crédito previas ($simboloMoneda ${String.format(Locale.US, "%.2f", totalAjustes)}).",
                    style = TextStyle(fontSize = 12.sp, color = EstiloApple.textoSecundario),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
