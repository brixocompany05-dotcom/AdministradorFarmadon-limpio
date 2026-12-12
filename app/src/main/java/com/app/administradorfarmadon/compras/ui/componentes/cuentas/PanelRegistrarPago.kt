package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.FileText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.app.administradorfarmadon.compras.pagos.logica.EtiquetaMetodoPago
import com.app.administradorfarmadon.compras.pagos.logica.PagosMixtosEditorState
import com.app.administradorfarmadon.compras.pagos.ui.PagosMixtosEditor
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import java.util.Locale

/**
 * Workspace de registro de pago/abono a un proveedor con el lenguaje de
 * widgets de Nota de Crédito (R31, R32).
 *
 * Cabecera con badge de factura y tres tarjetas (Factura, Abonado, Saldo).
 * Izquierda: métodos de pago en filas Apple Pay. Derecha: recibo en vivo con
 * el total a pagar hoy, el saldo restante y la acción principal fija, siempre
 * visible aunque el detalle crezca.
 *
 * @param factura Factura sujeta al pago.
 * @param metodosPago Métodos de pago disponibles y habilitados.
 * @param procesando true mientras el pago viaja a Firebase.
 * @param estadoFactura Estado externo del comprobante.
 * @param mensajeError Error real devuelto por el servidor.
 * @param simboloMoneda Símbolo monetario canónico del negocio (F3).
 * @param onFacturaInvalida Aviso cuando la factura cambió en otra terminal.
 * @param onVolver Cierre sin guardar.
 * @param onGuardar Confirma monto, método principal, operación y porciones.
 */
@Composable
fun PanelRegistrarPago(
    factura: FacturaCompra,
    metodosPago: List<InstanciaPago> = emptyList(),
    procesando: Boolean = false,
    estadoFactura: String? = null,
    mensajeError: String? = null,
    simboloMoneda: String,
    onFacturaInvalida: (String) -> Unit = {},
    onVolver: () -> Unit,
    onGuardar: (
        monto: Double,
        metodoPago: String,
        numeroOperacion: String,
        pagos: List<PagoDetalle>
    ) -> Unit
) {
    val s = recordarMedidaAdaptativa()
    val esAnulada = estadoFactura.equals("ANULADA", ignoreCase = true) || factura.esAnulada
    val saldoPendiente = if (esAnulada) 0.0 else factura.saldoPendienteReal

    val focusManagerPago = LocalFocusManager.current
    val tecladoPago = LocalVioraKeyboardController.current
    val tecladoPagoAbierto = tecladoPago?.visible == true &&
        UxPrefs.tecladoVioraEnPantallaFlow.collectAsState().value

    BackHandler {
        when {
            tecladoPagoAbierto -> {
                tecladoPago?.cerrar()
                focusManagerPago.clearFocus(force = true)
            }
            !procesando -> onVolver()
        }
    }

    LaunchedEffect(factura.esAnulada) {
        if (factura.esAnulada) {
            onFacturaInvalida("La factura fue anulada desde otra tablet. Se cerró el formulario de pago.")
        }
    }

    LaunchedEffect(factura.esTotalmentePagada, factura.saldoPendienteReal, factura.esCubiertaPorNotaCredito) {
        if (!factura.esAnulada && (factura.esTotalmentePagada || factura.saldoPendienteReal <= 0.01)) {
            val causa = if (factura.esCubiertaPorNotaCredito) {
                "La factura fue cubierta por nota de crédito desde otra tablet. Se cerró el formulario de pago."
            } else {
                "La factura ya fue pagada en su totalidad desde otra tablet. Se cerró el formulario de pago."
            }
            onFacturaInvalida(causa)
        }
    }

    val opcionesMetodo = remember(metodosPago) {
        metodosPago.filter { EtiquetaMetodoPago.esValidaParaProveedor(it) }
            .map { EtiquetaMetodoPago.deInstancia(it) }
    }
    val sinMetodosReales = opcionesMetodo.isEmpty()

    val estadoEditor = remember(factura.id, opcionesMetodo) {
        PagosMixtosEditorState(
            opcionesMetodo = opcionesMetodo,
            pagosIniciales = emptyList(),
            montoMaximo = saldoPendiente
        )
    }

    // El tope vive con la factura. Si otra persona abona mientras este panel
    // está abierto, el máximo se actualiza solo (nunca se muestra un límite viejo).
    LaunchedEffect(saldoPendiente) {
        estadoEditor.actualizarMontoMaximo(saldoPendiente)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
            .despejarTecladoViora()
    ) {
        val ancho = maxWidth.value
        val gapColumnas = s.gapColumnas(ancho)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = s.padScreenH, vertical = s.padScreenV),
            verticalArrangement = Arrangement.spacedBy(s.gapLarge)
        ) {
            CabeceraRegistrarPago(
                numeroFactura = factura.numeroFactura,
                proveedorNombre = factura.proveedorNombre.ifBlank { "Proveedor" },
                procesando = procesando,
                onVolver = onVolver
            )

            ResumenPagoApple(
                simboloMoneda = simboloMoneda,
                totalFactura = factura.totalPapel,
                abonado = factura.totalAbonadoReal,
                ajustes = factura.totalAjustes,
                saldo = saldoPendiente
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gapColumnas)
            ) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EtiquetaSeccionPago("MÉTODOS DE PAGO DE LA SEDE")

                        when {
                            esAnulada -> NotaInformativaApple(
                                icono = FeatherIcons.AlertTriangle,
                                titulo = "Factura anulada",
                                texto = "No se puede registrar un pago sobre un comprobante anulado.",
                                colorIcono = EstiloApple.rojo
                            )

                            sinMetodosReales -> NotaInformativaApple(
                                icono = FeatherIcons.AlertTriangle,
                                titulo = "Sin métodos activos",
                                texto = "Activa un método para proveedores en Configuración → Métodos de Pago.",
                                colorIcono = EstiloApple.ambar
                            )

                            else -> PagosMixtosEditor(
                                estado = estadoEditor,
                                soloLectura = procesando,
                                simboloMoneda = simboloMoneda,
                            )
                        }
                    }
                }

                ReciboPagoApple(
                    estadoEditor = estadoEditor,
                    simboloMoneda = simboloMoneda,
                    saldoPendiente = saldoPendiente,
                    procesando = procesando,
                    esAnulada = esAnulada,
                    sinMetodosReales = sinMetodosReales,
                    mensajeError = mensajeError,
                    anchoRiel = s.anchoRiel(ancho),
                    onGuardar = onGuardar
                )
            }
        }
    }
}

/** Cabecera con retorno circular, título y badge de factura. */
@Composable
private fun CabeceraRegistrarPago(
    numeroFactura: String,
    proveedorNombre: String,
    procesando: Boolean,
    onVolver: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = { if (!procesando) onVolver() },
            enabled = !procesando,
            shape = CircleShape,
            color = EstiloApple.fondoPista,
            border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = FeatherIcons.ChevronLeft,
                    contentDescription = "Volver",
                    tint = EstiloApple.textoSecundario,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Registrar pago",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 22.sp,
                    letterSpacing = (-0.4).sp
                )
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = EstiloApple.acento.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.18f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = FeatherIcons.FileText,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "FACTURA ${numeroFactura.ifBlank { "SIN NÚMERO" }}",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = EstiloApple.acento,
                                letterSpacing = 0.4.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = proveedorNombre,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoSecundario
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        BotonGuiaDirecta(tutorialId = "compras_facturas_pagar")
    }
}

/** Tres cifras del comprobante: valor, lo abonado antes y el saldo vivo. */
@Composable
private fun ResumenPagoApple(
    simboloMoneda: String,
    totalFactura: Double,
    abonado: Double,
    ajustes: Double,
    saldo: Double
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TarjetaResumenApple(
            etiqueta = "Factura",
            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", totalFactura)}",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        TarjetaResumenApple(
            etiqueta = "Abonado",
            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", abonado)}",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        TarjetaResumenApple(
            etiqueta = "Saldo",
            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", saldo)}",
            detalle = if (ajustes > 0.01) {
                "− $simboloMoneda ${String.format(Locale.US, "%.2f", ajustes)} en notas"
            } else {
                null
            },
            destacada = true,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

/**
 * Recibo en vivo: total a pagar hoy, saldo restante, detalle por método,
 * errores reales y la acción principal fija fuera del scroll.
 */
@Composable
private fun ReciboPagoApple(
    estadoEditor: PagosMixtosEditorState,
    simboloMoneda: String,
    saldoPendiente: Double,
    procesando: Boolean,
    esAnulada: Boolean,
    sinMetodosReales: Boolean,
    mensajeError: String?,
    anchoRiel: androidx.compose.ui.unit.Dp,
    onGuardar: (
        monto: Double,
        metodoPago: String,
        numeroOperacion: String,
        pagos: List<PagoDetalle>
    ) -> Unit
) {
    val pagado = estadoEditor.sumaPorciones
    val queda = (saldoPendiente - pagado).coerceAtLeast(0.0)
    val montoTotal = estadoEditor.pagos.sumOf { it.monto }
    val tieneMetodo = estadoEditor.pagos.any { it.metodoPago.isNotBlank() }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier
            .width(anchoRiel)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EtiquetaSeccionPago("CÓMO VA QUEDANDO")

                TotalAPagarHoyApple(
                    simboloMoneda = simboloMoneda,
                    pagado = pagado,
                    saldoPendiente = saldoPendiente
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Queda por pagar",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.5.sp,
                            color = EstiloApple.textoSecundario
                        )
                    )
                    Text(
                        text = "$simboloMoneda ${String.format(Locale.US, "%.2f", queda)}",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            color = if (queda <= 0.01 && pagado > 0.0) {
                                EstiloApple.verde
                            } else {
                                EstiloApple.ambar
                            }
                        )
                    )
                }

                HorizontalDivider(
                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                    thickness = 0.5.dp
                )

                EtiquetaSeccionPago("DETALLE")

                if (estadoEditor.pagos.isEmpty()) {
                    Text(
                        text = "Todavía no indicaste ningún método.",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            color = EstiloApple.textoMuted
                        )
                    )
                } else {
                    estadoEditor.pagos.forEachIndexed { indice, pago ->
                        if (indice > 0) {
                            SeparadorFino()
                        }
                        FilaDetallePagoApple(
                            pago = pago,
                            simboloMoneda = simboloMoneda
                        )
                    }
                }

                if (!mensajeError.isNullOrBlank()) {
                    NotaEnLineaApple(
                        icono = FeatherIcons.AlertTriangle,
                        texto = mensajeError,
                        color = EstiloApple.rojo
                    )
                }
            }

            BotonPastilla(
                texto = if (procesando) "Guardando pago…" else "Guardar pago",
                onClick = {
                    val pagos = estadoEditor.pagos
                    onGuardar(
                        pagos.sumOf { it.monto },
                        pagos.firstOrNull()?.metodoPago ?: "",
                        pagos.firstOrNull()?.numeroOperacion ?: "",
                        pagos
                    )
                },
                icono = if (procesando) null else FeatherIcons.Check,
                principal = true,
                habilitado = !procesando && !esAnulada && estadoEditor.cuadra &&
                    montoTotal > 0.0 && tieneMetodo,
                cargando = procesando,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            )

            Text(
                text = when {
                    procesando -> "Guardando el pago… no cierres la pantalla."
                    sinMetodosReales -> "Activa un método de pago para continuar."
                    estadoEditor.cuadra -> "Listo para guardar."
                    estadoEditor.filas.isEmpty() -> "Elige al menos un método de pago."
                    else -> "Falta escribir el monto de algún método."
                },
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 10.5.sp,
                    color = EstiloApple.textoMuted
                )
            )
        }
    }
}

/** Total del pago de hoy como widget: una sola pieza con la cifra grande. */
@Composable
private fun TotalAPagarHoyApple(
    simboloMoneda: String,
    pagado: Double,
    saldoPendiente: Double
) {
    Surface(
        color = EstiloApple.acento.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "A PAGAR HOY",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = EstiloApple.acento
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", pagado)}",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        color = EstiloApple.acento
                    )
                )
                Text(
                    text = "de $simboloMoneda ${String.format(Locale.US, "%.2f", saldoPendiente)}",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 10.5.sp,
                        color = EstiloApple.textoMuted
                    )
                )
            }
        }
    }
}

/** Una porción del pago: método, operación y monto, sin tarjetas anidadas. */
@Composable
private fun FilaDetallePagoApple(
    pago: PagoDetalle,
    simboloMoneda: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = EtiquetaMetodoPago.nombreCorto(pago.metodoPago),
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (pago.numeroOperacion.isNotBlank()) {
                Text(
                    text = "Operación ${pago.numeroOperacion}",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 10.sp,
                        color = EstiloApple.textoMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", pago.monto)}",
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

/** Etiqueta de sección en mayúsculas, igual que en Nota de Crédito. */
@Composable
private fun EtiquetaSeccionPago(texto: String) {
    Text(
        text = texto,
        style = EstiloApple.auxiliar.copy(
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = EstiloApple.textoMuted
        )
    )
}
