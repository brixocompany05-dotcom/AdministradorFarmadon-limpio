package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.repartirConsumoNotas
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.RecorteDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ReglaDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Panel contable para la gestión financiera de saldos y créditos con el proveedor (Fase 5).
 *
 * Permite:
 * 1. Consultar el saldo a favor disponible por cada nota de crédito individual.
 * 2. Aplicar crédito por nota a otra factura pendiente del mismo proveedor.
 * 3. Registrar un reembolso con comprobante de respaldo (sin afirmar entrada a Caja).
 * 4. Declarar una pérdida formal identificando qué créditos se declaran perdidos.
 * 5. Consultar el historial detallado de movimientos contables del saldo.
 *
 * La aplicación de crédito reparte las notas seleccionadas en orden hasta cubrir exactamente
 * el saldo pendiente de la factura destino (el resto queda disponible para la próxima compra)
 * y el procesamiento lo gobierna el Padre mediante [procesando] (UDF / R25).
 *
 * Cada movimiento del historial que nació de una factura con marca **tocable** abre esa
 * factura de origen mediante [onAbrirFacturaOrigen]; si no trae factura, o si esa factura
 * no está entre las [facturasProveedor] cargadas, la fila queda estática y sin indicador
 * de acción (R3: jamás una fila que prometa un destino inexistente).
 *
 * Este bloque vive DENTRO del documento continuo de la ficha: no trae tarjeta
 * propia, se apoya en la superficie del panel y sus secciones se separan con
 * reglas de pelo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PanelEstadoCuentaProveedor(
    proveedor: Proveedor,
    facturasProveedor: List<FacturaCompra> = emptyList(),
    simboloMoneda: String,
    procesando: Boolean = false,
    onAplicarCreditoFactura: (facturaId: String, consumos: List<ComandoOperacionCompras.ConsumoCreditoNota>, notas: String, onComplete: (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onRegistrarReembolso: (comprobante: String, consumos: List<ComandoOperacionCompras.ConsumoCreditoNota>, motivo: String, onComplete: (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onDeclararSaldoPerdido: (motivo: String, consumos: List<ComandoOperacionCompras.ConsumoCreditoNota>, onComplete: (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    onAbrirFacturaOrigen: (facturaId: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val saldoCrudo = proveedor.saldoAFavor
    val saldoAFavor = saldoCrudo.coerceAtLeast(0.0)
    val saldoCorrupto = saldoCrudo < -0.01

    val creditosDisponibles = remember(proveedor) { proveedor.calcularCreditosDisponibles() }
    val facturasPendientes = remember(facturasProveedor) {
        facturasProveedor.filter { it.saldoPendienteReal > 0.01 && !it.esAnulada }
    }

    var modoSaldo by remember(proveedor.id) { mutableStateOf<String?>(null) } // "APLICAR", "REEMBOLSO", "PERDIDO"
    var detalleComprobante by remember(proveedor.id) { mutableStateOf("") }
    var motivoTexto by remember(proveedor.id) { mutableStateOf("") }
    var facturaDestinoSeleccionadaId by remember(proveedor.id) { mutableStateOf("") }
    var notasSeleccionadasMap by remember(proveedor.id) { mutableStateOf<Map<String, Double>>(emptyMap()) }

    var mensajeSaldo by remember(proveedor.id) { mutableStateOf<String?>(null) }
    var mensajeSaldoEsError by remember(proveedor.id) { mutableStateOf(false) }

    // Selección VIGENTE derivada (UDF / R25): lo que la persona marcó, reconciliado al
    // instante contra el saldo vivo de cada nota. Si otra terminal consumió o redujo
    // un crédito mientras este panel está abierto, las notas agotadas se desmarcan
    // solas y las demás cuentan con su saldo real. Se DERIVA en cada lectura (sin
    // reescribir el estado marcado): nadie confirma con saldos viejos y ningún clic
    // del usuario puede perderse por una emisión en vivo.
    val notasSeleccionadasVigentes: Map<String, Double> = notasSeleccionadasMap
        .mapNotNull { (creditoId, monto) ->
            creditosDisponibles.firstOrNull { it.creditoId == creditoId }
                ?.let { credito -> creditoId to minOf(monto, credito.montoDisponible) }
        }
        .toMap()

    RecorteDocumentoApple(
        color = if (saldoAFavor > 0.01) EstiloApple.verde.copy(alpha = 0.09f) else EstiloApple.fondoCampo,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "El proveedor te debe",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (saldoCorrupto) {
                            "Saldo negativo en servidor: avisa a soporte, no se oculta."
                        } else if (saldoAFavor > 0.01) {
                            if (creditosDisponibles.isNotEmpty()) {
                                "Puedes aplicarlo a una factura pendiente o pedir el reembolso."
                            } else {
                                "Puedes pedir el reembolso o darlo por perdido."
                            }
                        } else {
                            "Sin saldos ni créditos pendientes con este proveedor."
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = if (saldoCorrupto) EstiloApple.rojo else FDColors.TextSecondary
                    )
                }
                Text(
                    text = "$simboloMoneda " + String.format(Locale.US, "%.2f", saldoCrudo),
                    style = EstiloApple.cifra.copy(fontSize = 24.sp),
                    color = if (saldoCorrupto) EstiloApple.rojo else if (saldoAFavor > 0.01) EstiloApple.verde else FDColors.TextTertiary
                )
            }

            if (saldoAFavor > 0.01) {
                // Las tres acciones se reparten en varias líneas cuando no caben:
                // el riel estrecho no debe apretar los botones ni cortar sus textos.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (creditosDisponibles.isNotEmpty()) {
                        BotonPastilla(
                            texto = "Aplicar a una factura",
                            icono = Icons.Default.Assignment,
                            destacado = true,
                            onClick = {
                                modoSaldo = if (modoSaldo == "APLICAR") null else "APLICAR"
                                detalleComprobante = ""
                                motivoTexto = ""
                                mensajeSaldo = null
                                facturaDestinoSeleccionadaId = facturasPendientes.firstOrNull()?.id.orEmpty()
                                notasSeleccionadasMap = creditosDisponibles.associate { it.creditoId to it.montoDisponible }
                            },
                            habilitado = !procesando
                        )
                    }
                    BotonPastilla(
                        texto = "Pedir reembolso",
                        icono = Icons.Default.Payments,
                        onClick = {
                            modoSaldo = if (modoSaldo == "REEMBOLSO") null else "REEMBOLSO"
                            detalleComprobante = ""
                            motivoTexto = ""
                            mensajeSaldo = null
                            notasSeleccionadasMap = creditosDisponibles.associate { it.creditoId to it.montoDisponible }
                        },
                        habilitado = !procesando
                    )
                    BotonPastilla(
                        texto = "Dar por perdido",
                        icono = Icons.Default.Warning,
                        onClick = {
                            modoSaldo = if (modoSaldo == "PERDIDO") null else "PERDIDO"
                            detalleComprobante = ""
                            motivoTexto = ""
                            mensajeSaldo = null
                            notasSeleccionadasMap = creditosDisponibles.associate { it.creditoId to it.montoDisponible }
                        },
                        habilitado = !procesando
                    )
                }

                if (modoSaldo != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReglaDocumentoApple(sangria = 0.dp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when (modoSaldo) {
                                "APLICAR" -> "Aplicar el saldo a una factura"
                                "REEMBOLSO" -> "Pedir el reembolso"
                                else -> "Dar el saldo por perdido"
                            },
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary
                        )

                        // Consumo efectivo derivado (UDF / R25): en APLICAR, las notas marcadas se
                        // reparten en su orden hasta cubrir el saldo pendiente de la factura destino.
                        val facturaDestino = facturasPendientes.firstOrNull { it.id == facturaDestinoSeleccionadaId }
                        val consumosEfectivos = repartirConsumoNotas(
                            creditosDisponibles = creditosDisponibles,
                            seleccionadas = notasSeleccionadasVigentes,
                            tope = if (modoSaldo == "APLICAR") facturaDestino?.saldoPendienteReal else null
                        )
                        val brutoSeleccionado = notasSeleccionadasVigentes.values.sum()
                        val montoSeleccionado = if (creditosDisponibles.isNotEmpty()) {
                            consumosEfectivos.values.sum()
                        } else {
                            saldoAFavor
                        }
                        // Si las notas marcadas superan el saldo pendiente, el reparto solo consume
                        // hasta cubrirlo y este valor guarda cuánto se cubrió de la factura destino.
                        val saldoCubiertoPorNotas: Double? = if (
                            modoSaldo == "APLICAR" && facturaDestino != null &&
                            brutoSeleccionado > montoSeleccionado + 0.001
                        ) facturaDestino.saldoPendienteReal else null

                        // Selector de notas si hay notas disponibles
                        if (creditosDisponibles.isNotEmpty()) {
                            Text(
                                text = "Selecciona qué notas consumir:",
                                style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                creditosDisponibles.forEach { c ->
                                    val checked = notasSeleccionadasVigentes.containsKey(c.creditoId)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (checked) EstiloApple.acento.copy(alpha = 0.10f) else Color.Transparent
                                            )
                                            .clickable {
                                                notasSeleccionadasMap = if (checked) {
                                                    notasSeleccionadasMap - c.creditoId
                                                } else {
                                                    notasSeleccionadasMap + (c.creditoId to c.montoDisponible)
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (checked) {
                                                Icons.Default.CheckCircle
                                            } else {
                                                Icons.Default.RadioButtonUnchecked
                                            },
                                            contentDescription = null,
                                            tint = if (checked) EstiloApple.acento else FDColors.TextTertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = c.numeroDocumento,
                                                style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                                color = FDColors.TextPrimary
                                            )
                                            if (c.facturaOrigen.isNotBlank()) {
                                                Text(
                                                    text = "Origen: Factura ${c.facturaOrigen}",
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                    color = FDColors.TextTertiary
                                                )
                                            }
                                            if (modoSaldo == "APLICAR" && checked && saldoCubiertoPorNotas != null) {
                                                val efectivo = consumosEfectivos[c.creditoId] ?: 0.0
                                                Text(
                                                    text = if (efectivo > 0.0001) {
                                                        "Se usará: $simboloMoneda ${String.format(Locale.US, "%.2f", efectivo)}"
                                                    } else {
                                                        "No se usará: la factura queda cubierta con las notas ya elegidas."
                                                    },
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                                    color = if (efectivo > 0.0001) EstiloApple.acento else FDColors.TextTertiary
                                                )
                                            }
                                        }
                                        Text(
                                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", c.montoDisponible)} disp.",
                                            style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                            color = if (checked) EstiloApple.verde else FDColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = (if (modoSaldo == "APLICAR" && facturaDestino != null) "Se aplicará a la factura: " else "Monto seleccionado: ") +
                                "$simboloMoneda " + String.format(Locale.US, "%.2f", montoSeleccionado),
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary
                        )
                        if (saldoCubiertoPorNotas != null) {
                            Text(
                                text = "Cubre el saldo pendiente de $simboloMoneda ${String.format(Locale.US, "%.2f", saldoCubiertoPorNotas)}. " +
                                    "Quedan $simboloMoneda ${String.format(Locale.US, "%.2f", brutoSeleccionado - montoSeleccionado)} disponibles en las notas para la próxima compra.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary
                            )
                        }

                        // Si es APLICAR: selector de factura
                        if (modoSaldo == "APLICAR") {
                            if (facturasPendientes.isEmpty()) {
                                Text(
                                    text = "Este proveedor no tiene facturas con saldo pendiente para aplicar crédito.",
                                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                                    color = EstiloApple.ambar
                                )
                            } else {
                                Text(
                                    text = "Selecciona la factura destino:",
                                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                                    color = FDColors.TextSecondary
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    facturasPendientes.forEach { fac ->
                                        val seleccionada = fac.id == facturaDestinoSeleccionadaId
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (seleccionada) EstiloApple.acento.copy(alpha = 0.10f) else Color.Transparent
                                                )
                                                .clickable { facturaDestinoSeleccionadaId = fac.id }
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (seleccionada) {
                                                    Icons.Default.CheckCircle
                                                } else {
                                                    Icons.Default.RadioButtonUnchecked
                                                },
                                                contentDescription = null,
                                                tint = if (seleccionada) EstiloApple.acento else FDColors.TextTertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Factura ${fac.numeroFactura.ifBlank { fac.id }}",
                                                    style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                                    color = FDColors.TextPrimary
                                                )
                                                Text(
                                                    text = "Saldo pendiente: $simboloMoneda ${String.format(Locale.US, "%.2f", fac.saldoPendienteReal)}",
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                    color = FDColors.TextSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Si es REEMBOLSO: comprobante
                        if (modoSaldo == "REEMBOLSO") {
                            CampoEtiquetaApple(
                                valor = detalleComprobante,
                                onValorCambio = { detalleComprobante = it },
                                etiqueta = "Comprobante o referencia del reembolso",
                                habilitado = !procesando,
                                textoAyuda = "Registro administrativo de reembolso. No ingresa automáticamente a Caja física."
                            )
                        }

                        // Si es PERDIDO: motivo
                        if (modoSaldo == "PERDIDO") {
                            CampoEtiquetaApple(
                                valor = motivoTexto,
                                onValorCambio = { motivoTexto = it },
                                etiqueta = "Motivo de la pérdida (mínimo 5 letras)",
                                habilitado = !procesando
                            )
                        }

                        BotonPastilla(
                            texto = if (procesando) "Guardando…" else "Confirmar",
                            icono = Icons.Default.Check,
                            principal = true,
                            cargando = procesando,
                            habilitado = !procesando,
                            onClick = {
                                val consumos = consumosEfectivos.map { (cId, m) ->
                                    val notaObj = creditosDisponibles.find { it.creditoId == cId }
                                    ComandoOperacionCompras.ConsumoCreditoNota(
                                        creditoId = cId,
                                        notaCreditoId = cId,
                                        numeroDocumento = notaObj?.numeroDocumento.orEmpty(),
                                        monto = m
                                    )
                                }
                                val montoTotal = if (consumos.isNotEmpty()) consumos.sumOf { it.monto } else montoSeleccionado

                                when {
                                    montoTotal <= 0.0 -> {
                                        mensajeSaldo = "Selecciona al menos una nota o saldo mayor a cero."
                                        mensajeSaldoEsError = true
                                    }
                                    modoSaldo == "APLICAR" && facturaDestinoSeleccionadaId.isBlank() -> {
                                        mensajeSaldo = "Selecciona una factura destino."
                                        mensajeSaldoEsError = true
                                    }
                                    modoSaldo == "REEMBOLSO" && detalleComprobante.trim().isBlank() -> {
                                        mensajeSaldo = "Indica el comprobante o referencia del reembolso."
                                        mensajeSaldoEsError = true
                                    }
                                    modoSaldo == "PERDIDO" && motivoTexto.trim().length < 5 -> {
                                        mensajeSaldo = "El motivo de la pérdida debe tener al menos 5 letras."
                                        mensajeSaldoEsError = true
                                    }
                                    else -> {
                                        mensajeSaldo = null
                                        when (modoSaldo) {
                                            "APLICAR" -> {
                                                onAplicarCreditoFactura(facturaDestinoSeleccionadaId, consumos, "Crédito aplicado a factura") { res ->
                                                    if (res.isSuccess) {
                                                        mensajeSaldo = "Crédito aplicado exitosamente a la factura."
                                                        mensajeSaldoEsError = false
                                                        modoSaldo = null
                                                    } else {
                                                        mensajeSaldo = mensajeFalloSaldoHumano(res.exceptionOrNull()?.message, "aplicar crédito")
                                                        mensajeSaldoEsError = true
                                                    }
                                                }
                                            }
                                            "REEMBOLSO" -> {
                                                onRegistrarReembolso(detalleComprobante.trim(), consumos, "Reembolso de crédito") { res ->
                                                    if (res.isSuccess) {
                                                        mensajeSaldo = "Reembolso registrado exitosamente."
                                                        mensajeSaldoEsError = false
                                                        modoSaldo = null
                                                    } else {
                                                        mensajeSaldo = mensajeFalloSaldoHumano(res.exceptionOrNull()?.message, "registrar reembolso")
                                                        mensajeSaldoEsError = true
                                                    }
                                                }
                                            }
                                            "PERDIDO" -> {
                                                onDeclararSaldoPerdido(motivoTexto.trim(), consumos) { res ->
                                                    if (res.isSuccess) {
                                                        mensajeSaldo = "Pérdida declarada con justificación."
                                                        mensajeSaldoEsError = false
                                                        modoSaldo = null
                                                    } else {
                                                        mensajeSaldo = mensajeFalloSaldoHumano(res.exceptionOrNull()?.message, "declarar pérdida")
                                                        mensajeSaldoEsError = true
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        mensajeSaldo?.let { msg ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (mensajeSaldoEsError) EstiloApple.rojo.copy(alpha = 0.10f) else EstiloApple.verde.copy(alpha = 0.12f)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (mensajeSaldoEsError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (mensajeSaldoEsError) EstiloApple.rojo else EstiloApple.verde,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = msg,
                                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                                    color = if (mensajeSaldoEsError) EstiloApple.rojo else EstiloApple.verde
                                )
                            }
                        }
                    }
                }
            }

            // Historial de movimientos del saldo y créditos
            val historialSaldo = proveedor.historialSaldoAFavor.sortedByDescending { it.fechaMs }
            if (historialSaldo.isNotEmpty()) {
                var verHistorialSaldo by remember(proveedor.id) { mutableStateOf(false) }
                BotonPastilla(
                    texto = if (verHistorialSaldo) "Ocultar movimientos" else "Ver movimientos (${historialSaldo.size})",
                    icono = if (verHistorialSaldo) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    onClick = { verHistorialSaldo = !verHistorialSaldo },
                    modifier = Modifier.fillMaxWidth()
                )
                if (verHistorialSaldo) {
                    Column {
                        historialSaldo.forEachIndexed { indice, mov ->
                            val esIngreso = mov.tipo == "SALDO_A_FAVOR_ANULACION" || mov.tipo == "SALDO_A_FAVOR_NOTA_CREDITO"
                            // Enlace a la factura de origen: solo si el movimiento trae factura
                            // Y esa factura ya está cargada en pantalla. Si no, la fila queda
                            // estática y sin chevron, para no prometer un destino que no se
                            // podría abrir (R3; criterio B.1 del plan).
                            val facturaOrigenCargada =
                                mov.facturaId.isNotBlank() && facturasProveedor.any { it.id == mov.facturaId }
                            // La fila tocable usa el toque del módulo (se hunde y vuelve),
                            // no la onda de Android: es una fila de documento, no un botón
                            // del sistema (R18, F7).
                            val toqueFila: Modifier = if (facturaOrigenCargada) {
                                Modifier.toqueApple { onAbrirFacturaOrigen(mov.facturaId) }
                            } else {
                                Modifier
                            }
                            Column {
                                if (indice > 0) {
                                    ReglaDocumentoApple(sangria = 0.dp)
                                }
                                Column(
                                    modifier = toqueFila.padding(vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = etiquetaMovimientoSaldo(mov.tipo),
                                            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                            color = if (esIngreso) EstiloApple.verde else EstiloApple.ambar,
                                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = (if (esIngreso) "+" else "-") + "$simboloMoneda " + String.format(Locale.US, "%.2f", kotlin.math.abs(mov.monto)),
                                                style = EstiloApple.cifra.copy(fontSize = 15.sp),
                                                color = FDColors.TextPrimary
                                            )
                                            if (facturaOrigenCargada) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = "Abrir la factura de origen",
                                                    tint = FDColors.TextTertiary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = (mov.motivo.ifBlank { mov.documento }).ifBlank { "Movimiento registrado" },
                                        style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                                        color = FDColors.TextSecondary
                                    )
                                    Text(
                                        text = (mov.fechaLegible.ifBlank { "—" }) + (if (mov.usuarioNombre.isNotBlank()) " · ${mov.usuarioNombre}" else ""),
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                        color = FDColors.TextTertiary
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

/** Traducción en español claro de cada tipo de movimiento del saldo a favor (R3, R11). */
internal fun etiquetaMovimientoSaldo(tipo: String): String {
    return when (tipo) {
        "SALDO_COBRADO_EFECTIVO", "COBRO_EFECTIVO" -> "Cobrado"
        "REEMBOLSO_CREDITO", "REEMBOLSO_SALDO_A_FAVOR" -> "Reembolsado"
        "SALDO_A_FAVOR_NOTA_CREDITO" -> "Crédito por nota de crédito"
        "SALDO_A_FAVOR_ANULACION" -> "Saldo a favor por anulación"
        "USO_CREDITO_FACTURA", "USO_SALDO_A_FAVOR" -> "Crédito aplicado a factura"
        "SALDO_USADO_RECEPCION" -> "Usado en recepción"
        "SALDO_DECLARADO_PERDIDO", "PERDIDA" -> "Declarado perdido"
        else -> tipo.ifBlank { "Movimiento" }
    }
}

/**
 * Traduce el rebote del servidor a palabras humanas y tranquilas (R3, R10, R26).
 *
 * Cuando dos terminales usan el mismo crédito casi al mismo tiempo, el servidor
 * protege el dinero y rechaza al segundo con un mensaje técnico ("la nota solo
 * tiene X disponible…"). En pantalla eso se explica por lo que realmente pasó:
 * el crédito cambió en otra terminal y los saldos ya se reconciliaron en vivo,
 * así que la persona solo necesita revisar y volver a intentar.
 *
 * @param causa Mensaje técnico original del servidor (para los casos no reconocidos).
 * @param accion Acción en infinitivo para el mensaje genérico ("aplicar crédito", etc.).
 */
internal fun mensajeFalloSaldoHumano(causa: String?, accion: String): String {
    val detalle = causa.orEmpty().ifBlank { "desconocido" }
    return if (
        detalle.contains("solo tiene", ignoreCase = true) ||
        detalle.contains("no existe o no tiene saldo", ignoreCase = true) ||
        detalle.contains("no puedes aplicar", ignoreCase = true)
    ) {
        "Este crédito acaba de usarse o reducirse en otra terminal. Los saldos ya se actualizaron en pantalla: revisa las notas y vuelve a intentar."
    } else {
        "No se pudo $accion: $detalle"
    }
}
