package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.compras.modelo.LineaAnulacionVista
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ALTURA_DOCK_VIORA_DP
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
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
 * Diálogo de anulación de una factura de compra con el lenguaje de widgets
 * de Nota de Crédito (R31, R32).
 *
 * La persona ve de un vistazo cuánto vale la factura, cuánto pagó y cuánto
 * queda; elige el motivo en un mosaico visible, decide el inventario en un
 * control segmentado y el destino del dinero con píldoras. El pie con la
 * acción destructiva queda fijo fuera del scroll.
 *
 * @param factura Factura que se va a anular.
 * @param lineas Líneas reales de inventario para calcular qué vuelve al proveedor.
 * @param cargandoLineas true mientras se verifican existencias.
 * @param procesando true mientras la anulación viaja a Firebase.
 * @param autorizadoPlata Rol con permiso financiero.
 * @param errorAnulacion Error real devuelto por el servidor.
 * @param saldoYaAcreditado Dinero ya cubierto por notas previas.
 * @param simboloMoneda Símbolo monetario canónico del negocio (F3).
 * @param onDismiss Cierre sin anular.
 * @param onConfirmar Confirma motivo, destino del dinero y devolución física.
 * @param onIrANotaCredito Abre la Nota de Crédito cuando hay mercadería que devolver.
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
    metodosDevolucion: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onConfirmar: (motivo: String, respuestaPlata: String?, metodoDevolucion: String?, referenciaDevolucion: String?, conDevolucion: Boolean, devolverRetenidas: Boolean) -> Unit,
    onIrANotaCredito: (FacturaCompra) -> Unit = {}
) {
    val plataPagada = factura.plataPagadaEnFactura
    val hayDineroEnJuego = plataPagada > 0.01
    val anuladaEnVivo = factura.esAnulada

    val permiteSaldoAFavor = factura.proveedorId.isNotBlank()
    var motivoSeleccionado by remember { mutableStateOf<String?>("Me equivoqué al registrarla") }
    var respuestaPlata by remember {
        mutableStateOf<String?>(if (permiteSaldoAFavor) "SALDO_A_FAVOR" else "DEVOLUCION_RECIBIDA")
    }
    var metodoDevolucion by remember { mutableStateOf<String?>(null) }
    var referenciaDevolucion by remember { mutableStateOf("") }
    var soloDeuda by remember { mutableStateOf(false) }
    var devolverRetenidas by remember { mutableStateOf(false) }

    // El medio real de devolución sale del catálogo de la sede. "Efectivo" se
    // conserva siempre porque es un medio físico válido, aunque no esté cargado
    // como cuenta de pago (R1, R7). No se inventan medios que la sede no usa.
    val opcionesDevolucion = remember(metodosDevolucion) {
        (listOf("Efectivo") + metodosDevolucion)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
    }

    val sinLineas = !cargandoLineas && lineas.isEmpty()
    val unidadesSinVolver = lineas.sumOf { it.noVuelve }
    val disponibleQueVuelve = lineas.sumOf { kotlin.math.min(it.entro, it.hoy) }
    val retenidoQuePuedeVolver = lineas.sumOf { linea ->
        (linea.entro - kotlin.math.min(linea.entro, linea.hoy))
            .coerceIn(0.0, linea.retenido)
    }
    val retenidoQueVuelve = if (devolverRetenidas) retenidoQuePuedeVolver else 0.0
    val totalRetenido = lineas.sumOf { it.retenido }
    val unidadesQueVuelven = disponibleQueVuelve + retenidoQueVuelve
    val unidadesQuedanRetenidas = (totalRetenido - retenidoQueVuelve).coerceAtLeast(0.0)
    val totalDevuelve = unidadesQueVuelven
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
        (
            !faltaDecidirPlata || (
                respuestaPlata != null && (
                    respuestaPlata != "DEVOLUCION_RECIBIDA" || (
                        metodoDevolucion != null && (
                            !referenciaObligatoria || referenciaDevolucion.trim().isNotBlank()
                            )
                        )
                    )
                )
            )

    BackHandler(enabled = true) { if (!procesando) onDismiss() }

    // Una sola línea de ticket con el impacto real de la anulación, sin repetir
    // lo que ya dicen el inventario y el destino del dinero (R31).
    val resumenImpacto = buildString {
        append(
            when {
                soloDeuda || hayUnidadesVendidas || sinLineas || totalDevuelve < 0.001 ->
                    "Inventario intacto"
                kotlin.math.abs(totalDevuelve - 1.0) < 0.0001 -> "1 unidad vuelve al proveedor"
                else -> "${com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper.formatearCantidad(totalDevuelve)} unidades vuelven al proveedor"
            }
        )
        if (!soloDeuda && !hayUnidadesVendidas) {
            if (retenidoQueVuelve > 0.001) {
                append(
                    if (kotlin.math.abs(retenidoQueVuelve - 1.0) < 0.0001) {
                        " · 1 retenida devuelta"
                    } else {
                        " · ${
                            com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
                                .formatearCantidad(retenidoQueVuelve)
                        } retenidas devueltas"
                    }
                )
            }
            if (unidadesQuedanRetenidas > 0.001) {
                append(
                    if (kotlin.math.abs(unidadesQuedanRetenidas - 1.0) < 0.0001) {
                        " · 1 queda en retención"
                    } else {
                        " · ${
                            com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
                                .formatearCantidad(unidadesQuedanRetenidas)
                        } quedan en retención"
                    }
                )
            }
        }
        if (hayDineroEnJuego && faltaDecidirPlata) {
            val destino = when (respuestaPlata) {
                "DEVOLUCION_RECIBIDA" -> if (metodoDevolucion != null) {
                    "devueltos por $metodoDevolucion"
                } else {
                    "devueltos"
                }
                "PERDIDA" -> "en pérdida"
                else -> "a favor"
            }
            append(" · $simboloMoneda ${String.format(Locale.US, "%.2f", plataADecidir)} $destino")
        }
    }

    Dialog(
        onDismissRequest = { if (!procesando) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        AplicarBloqueoTecladoVentana()

        val tecladoAnular = LocalVioraKeyboardController.current
        val focusManagerAnular = LocalFocusManager.current
        val tecladoVioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
        val tecladoAnularVisible = tecladoAnular?.visible == true && tecladoVioraHabilitado

        LaunchedEffect(respuestaPlata, metodoDevolucion) {
            if (respuestaPlata != "DEVOLUCION_RECIBIDA" || metodoDevolucion == null) {
                tecladoAnular?.cerrar()
            }
        }

        ContenedorVentanaConTecladoViora {
            BackHandler(enabled = !procesando && tecladoAnularVisible) {
                tecladoAnular?.cerrar()
                focusManagerAnular.clearFocus(force = true)
            }
            Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = if (tecladoAnularVisible) Alignment.TopCenter else Alignment.Center
            ) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .heightIn(max = 720.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    CabeceraAnulacionApple(
                        numeroFactura = factura.numeroFactura,
                        proveedorNombre = factura.proveedorNombre.ifBlank { "Proveedor" },
                        fecha = factura.fechaRegistro,
                        esContado = factura.esContado,
                        procesando = procesando,
                        onDismiss = onDismiss
                    )

                    HorizontalDivider(
                        color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                        thickness = 0.5.dp
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ResumenAnulacionApple(
                            simboloMoneda = simboloMoneda,
                            totalFactura = factura.totalPapel,
                            pagado = plataPagada,
                            saldo = factura.saldoPendienteReal
                        )

                        if (anuladaEnVivo) {
                            NotaInformativaApple(
                                icono = Icons.Default.WarningAmber,
                                titulo = "Factura ya anulada",
                                texto = "Otra terminal la anuló hace un momento. Cierra esta ventana para actualizar.",
                                colorIcono = EstiloApple.rojo
                            )
                        }

                        errorAnulacion?.let { err ->
                            NotaInformativaApple(
                                icono = Icons.Default.WarningAmber,
                                titulo = "No se pudo anular",
                                texto = err,
                                colorIcono = EstiloApple.rojo
                            )
                        }

                        SeccionMotivoAnulacionApple(
                            motivoSeleccionado = motivoSeleccionado,
                            habilitado = !procesando,
                            onSeleccionar = { motivoSeleccionado = it }
                        )

                        SeccionInventarioAnulacionApple(
                            cargandoLineas = cargandoLineas,
                            hayUnidadesVendidas = hayUnidadesVendidas,
                            unidadesSinVolver = unidadesSinVolver,
                            lineas = lineas,
                            unidadesQueVuelven = unidadesQueVuelven,
                            unidadesQuedanRetenidas = unidadesQuedanRetenidas,
                            retenidoQuePuedeVolver = retenidoQuePuedeVolver,
                            devolverRetenidas = devolverRetenidas,
                            sinLineas = sinLineas,
                            soloDeuda = soloDeuda,
                            habilitado = !procesando,
                            onSoloDeudaCambia = { soloDeuda = it },
                            onDevolverRetenidasCambia = { devolverRetenidas = it },
                            onIrANotaCredito = { onIrANotaCredito(factura) }
                        )

                        if (hayDineroEnJuego && faltaDecidirPlata) {
                            SeccionDineroAnulacionApple(
                                simboloMoneda = simboloMoneda,
                                montoADecidir = plataADecidir,
                                permiteSaldoAFavor = permiteSaldoAFavor,
                                respuestaPlata = respuestaPlata,
                                metodoDevolucion = metodoDevolucion,
                                referenciaDevolucion = referenciaDevolucion,
                                referenciaObligatoria = referenciaObligatoria,
                                metodosDevolucion = opcionesDevolucion,
                                habilitado = !procesando,
                                onRespuestaCambia = { nuevo ->
                                    respuestaPlata = nuevo
                                    if (nuevo != "DEVOLUCION_RECIBIDA") {
                                        metodoDevolucion = null
                                        referenciaDevolucion = ""
                                    }
                                },
                                onMetodoCambia = { metodoDevolucion = it },
                                onReferenciaCambia = { referenciaDevolucion = it }
                            )
                        }

                        if (!autorizadoPlata) {
                            Text(
                                text = "Esta acción requiere rol de Administración.",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, color = EstiloApple.rojo)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                        thickness = 0.5.dp
                    )

                    PieAnulacionApple(
                        procesando = procesando,
                        habilitado = puedeConfirmar && !anuladaEnVivo,
                        resumenImpacto = resumenImpacto,
                        onConfirmar = {
                            if (!anuladaEnVivo) {
                                onConfirmar(
                                    motivoSeleccionado ?: "",
                                    respuestaPlata,
                                    metodoDevolucion,
                                    referenciaDevolucion,
                                    !soloDeuda && !sinLineas,
                                    devolverRetenidas
                                )
                            }
                        },
                        onConservar = { if (!procesando) onDismiss() }
                    )

                }
            }
        }
        }
        }
    }
}

/**
 * Cabecera con título, badge de factura y proveedor. El cierre queda arriba a
 * la derecha, lejos de la acción destructiva del pie (R31).
 */
@Composable
private fun CabeceraAnulacionApple(
    numeroFactura: String,
    proveedorNombre: String,
    fecha: String,
    esContado: Boolean,
    procesando: Boolean,
    onDismiss: () -> Unit
) {
    val subtitulo = buildList {
        add(proveedorNombre)
        if (fecha.isNotBlank()) add(fecha)
        add(if (esContado) "Contado" else "Crédito")
    }.joinToString(" · ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = "Anular factura",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 20.sp,
                        letterSpacing = (-0.4).sp
                    )
                )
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
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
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
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoSecundario
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BotonGuiaDirecta(tutorialId = "compras_facturas_anular")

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
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = EstiloApple.textoSecundario,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

/** Tres cifras en tarjetas: factura, pagado y saldo. La cifra en juego va acentuada. */
@Composable
private fun ResumenAnulacionApple(
    simboloMoneda: String,
    totalFactura: Double,
    pagado: Double,
    saldo: Double
) {
    val destacarPagado = pagado > 0.01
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
            etiqueta = "Pagado",
            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", pagado)}",
            destacada = destacarPagado,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        TarjetaResumenApple(
            etiqueta = "Saldo",
            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", saldo)}",
            destacada = !destacarPagado,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

/** Motivo en una fila compacta con panel flotante Apple, igual que Nota de Crédito. */
@Composable
private fun SeccionMotivoAnulacionApple(
    motivoSeleccionado: String?,
    habilitado: Boolean,
    onSeleccionar: (String) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }
    var alturaFilaPx by remember { mutableStateOf(0) }
    val densidad = LocalDensity.current

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "MOTIVO DE ANULACIÓN",
            style = EstiloApple.tituloGrupo.copy(fontSize = 9.5.sp, letterSpacing = 0.6.sp),
            color = EstiloApple.textoMuted
        )
        TarjetaGrupo {
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coordenadas ->
                            alturaFilaPx = coordenadas.size.height
                        }
                        .clickable(enabled = habilitado) { expandido = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalOffer,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Motivo",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = EstiloApple.textoSecundario
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = motivoSeleccionado ?: "Elige uno",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.acento
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 250.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Elegir motivo",
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (expandido && habilitado) {
                    Popup(
                        alignment = Alignment.TopStart,
                        offset = IntOffset(
                            0,
                            alturaFilaPx + with(densidad) { 6.dp.roundToPx() }
                        ),
                        onDismissRequest = { expandido = false },
                        properties = PopupProperties(
                            focusable = true,
                            dismissOnClickOutside = true
                        )
                    ) {
                        Surface(
                            color = EstiloApple.fondoTarjeta,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
                            shadowElevation = 18.dp,
                            modifier = Modifier.width(390.dp)
                        ) {
                            Column(modifier = Modifier.padding(6.dp)) {
                                MOTIVOS_ANULACION_FACTURA.forEachIndexed { indice, motivo ->
                                    if (indice > 0) {
                                        HorizontalDivider(
                                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.45f),
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        )
                                    }
                                    FilaOpcionMotivoAnulacion(
                                        texto = motivo,
                                        activa = motivo == motivoSeleccionado,
                                        onClick = {
                                            onSeleccionar(motivo)
                                            expandido = false
                                        }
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

/** Fila cómoda de una opción dentro del panel de motivos. */
@Composable
private fun FilaOpcionMotivoAnulacion(
    texto: String,
    activa: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (activa) EstiloApple.acento.copy(alpha = 0.09f) else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = texto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (activa) EstiloApple.acento else EstiloApple.textoTitulo
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (activa) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Motivo seleccionado",
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Inventario en un control segmentado (devolver o solo comprobante). Si ya se
 * vendió mercadería, no se ofrece una opción imposible: se explica el estado.
 */
@Composable
private fun SeccionInventarioAnulacionApple(
    cargandoLineas: Boolean,
    hayUnidadesVendidas: Boolean,
    unidadesSinVolver: Double,
    lineas: List<LineaAnulacionVista>,
    unidadesQueVuelven: Double,
    unidadesQuedanRetenidas: Double,
    retenidoQuePuedeVolver: Double,
    devolverRetenidas: Boolean,
    sinLineas: Boolean,
    soloDeuda: Boolean,
    habilitado: Boolean,
    onSoloDeudaCambia: (Boolean) -> Unit,
    onDevolverRetenidasCambia: (Boolean) -> Unit,
    onIrANotaCredito: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "¿QUÉ HACEMOS CON LA MERCADERÍA?",
            style = EstiloApple.tituloGrupo.copy(fontSize = 9.5.sp, letterSpacing = 0.6.sp),
            color = EstiloApple.textoMuted
        )

        when {
            cargandoLineas -> {
                TarjetaGrupo {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PulsoActividadAnulacion()
                        Text(
                            text = "Verificando existencias…",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = EstiloApple.textoSecundario
                        )
                    }
                }
            }

            hayUnidadesVendidas -> {
                TarjetaGrupo {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CapsulaIconoAnulacion(
                                icono = Icons.Default.Inventory2,
                                color = EstiloApple.ambar
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "Inventario físico: sin cambios",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Text(
                                    text = if (kotlin.math.abs(unidadesSinVolver - 1.0) < 0.0001) {
                                        "La unidad ya se vendió en mostrador."
                                    } else {
                                        "${com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper.formatearCantidad(unidadesSinVolver)} unidades ya se vendieron en mostrador."
                                    },
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.5.sp,
                                        color = EstiloApple.textoSecundario
                                    )
                                )
                            }
                        }
                        NotaEnLineaApple(
                            icono = Icons.AutoMirrored.Filled.ReceiptLong,
                            texto = "Si devuelves mercadería, usa una Nota de Crédito.",
                            color = EstiloApple.acento,
                            accionTexto = "Emitir",
                            onAccion = onIrANotaCredito
                        )
                    }
                }
            }

            sinLineas -> {
                TarjetaGrupo {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = "Esta factura no tiene líneas para devolver.",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.5.sp,
                                color = EstiloApple.textoSecundario
                            )
                        )
                    }
                }
            }

            else -> {
                TarjetaGrupo {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectorBooleanoSegmentadoApple(
                            activo = !soloDeuda,
                            onToggle = { devolver -> onSoloDeudaCambia(!devolver) },
                            etiquetaFalso = "Solo comprobante",
                            etiquetaVerdadero = "Devolver al proveedor",
                            habilitado = habilitado
                        )
                        if (!soloDeuda) {
                            // Desglose real por producto: disponible y retenida.
                            lineas.filter { it.entro > 0.001 }.forEach { linea ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = linea.productoNombre,
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = EstiloApple.textoTitulo,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (linea.loteNumero.isNotBlank()) {
                                            Text(
                                                text = "Lote ${linea.loteNumero}",
                                                style = EstiloApple.auxiliar.copy(fontSize = 10.sp),
                                                color = EstiloApple.textoMuted
                                            )
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(
                                                "${
                                                    com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
                                                        .formatearCantidad(linea.hoy)
                                                } disp"
                                            )
                                            if (linea.retenido > 0.001) {
                                                append(
                                                    " · ${
                                                        com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
                                                            .formatearCantidad(linea.retenido)
                                                    } retenida"
                                                )
                                            }
                                        },
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = if (linea.retenido > 0.001) EstiloApple.ambar else EstiloApple.textoSecundario
                                    )
                                }
                            }

                            if (retenidoQuePuedeVolver > 0.001) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Devolver también las retenidas",
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = EstiloApple.textoTitulo
                                        )
                                        Text(
                                            text = "Si el proveedor no las acepta, déjalas en retención y resuélvelas como merma.",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 10.5.sp,
                                                lineHeight = 14.sp
                                            ),
                                            color = EstiloApple.textoSecundario
                                        )
                                    }
                                    InterruptorApple(
                                        activo = devolverRetenidas,
                                        enabled = habilitado,
                                        onToggle = { onDevolverRetenidasCambia(!devolverRetenidas) }
                                    )
                                }
                            }

                            Text(
                                text = buildString {
                                    if (unidadesQueVuelven > 0.001) {
                                        append(
                                            "${
                                                com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
                                                    .formatearCantidad(unidadesQueVuelven)
                                            } "
                                        )
                                        append(
                                            if (kotlin.math.abs(unidadesQueVuelven - 1.0) < 0.0001) {
                                                "unidad vuelve"
                                            } else {
                                                "unidades vuelven"
                                            }
                                        )
                                        append(" al proveedor")
                                    } else {
                                        append("No sale mercadería")
                                    }
                                    if (unidadesQuedanRetenidas > 0.001) {
                                        append(
                                            " · ${
                                                com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
                                                    .formatearCantidad(unidadesQuedanRetenidas)
                                            } "
                                        )
                                        append(
                                            if (kotlin.math.abs(unidadesQuedanRetenidas - 1.0) < 0.0001) {
                                                "queda"
                                            } else {
                                                "quedan"
                                            }
                                        )
                                        append(" en retención")
                                    }
                                },
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                ),
                                color = if (unidadesQuedanRetenidas > 0.001) EstiloApple.ambar else EstiloApple.textoSecundario
                            )
                        } else {
                            Text(
                                text = "El inventario físico no se toca; solo se anula el comprobante.",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = EstiloApple.textoSecundario
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Destino del dinero pagado: segmentado de tres opciones y, solo cuando el
 * proveedor ya devolvió, método en píldoras y referencia en línea.
 */
@Composable
private fun SeccionDineroAnulacionApple(
    simboloMoneda: String,
    montoADecidir: Double,
    permiteSaldoAFavor: Boolean = true,
    respuestaPlata: String?,
    metodoDevolucion: String?,
    referenciaDevolucion: String,
    referenciaObligatoria: Boolean,
    metodosDevolucion: List<String>,
    habilitado: Boolean,
    onRespuestaCambia: (String) -> Unit,
    onMetodoCambia: (String) -> Unit,
    onReferenciaCambia: (String) -> Unit
) {
    val seleccion = respuestaPlata ?: if (permiteSaldoAFavor) "SALDO_A_FAVOR" else "DEVOLUCION_RECIBIDA"
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "¿QUÉ PASA CON $simboloMoneda ${String.format(Locale.US, "%.2f", montoADecidir)}?",
            style = EstiloApple.tituloGrupo.copy(fontSize = 9.5.sp, letterSpacing = 0.6.sp),
            color = EstiloApple.textoMuted
        )
        TarjetaGrupo {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (permiteSaldoAFavor) {
                    OpcionDineroAnulacionApple(
                        titulo = "Saldo a favor",
                        detalle = "Queda como crédito para las próximas compras.",
                        icono = Icons.Default.LocalOffer,
                        activa = seleccion == "SALDO_A_FAVOR",
                        habilitado = habilitado,
                        onClick = { onRespuestaCambia("SALDO_A_FAVOR") }
                    )
                }
                OpcionDineroAnulacionApple(
                    titulo = "El proveedor ya devolvió",
                    detalle = "Reembolsó el dinero; registra el medio y la referencia.",
                    icono = Icons.Default.Payments,
                    activa = seleccion == "DEVOLUCION_RECIBIDA",
                    habilitado = habilitado,
                    onClick = { onRespuestaCambia("DEVOLUCION_RECIBIDA") }
                )
                OpcionDineroAnulacionApple(
                    titulo = "Pérdida",
                    detalle = "El dinero no se recuperará (aprobado por administración).",
                    icono = Icons.Default.WarningAmber,
                    activa = seleccion == "PERDIDA",
                    habilitado = habilitado,
                    onClick = { onRespuestaCambia("PERDIDA") }
                )

                if (seleccion == "DEVOLUCION_RECIBIDA") {
                    PildorasMetodoDevolucion(
                        metodos = metodosDevolucion,
                        metodoSeleccionado = metodoDevolucion,
                        habilitado = habilitado,
                        onSeleccionar = onMetodoCambia
                    )

                    CampoReferenciaAnulacion(
                        valor = referenciaDevolucion,
                        metodo = metodoDevolucion,
                        obligatorio = referenciaObligatoria,
                        habilitado = habilitado,
                        onValorCambio = onReferenciaCambia
                    )

                    if (metodoDevolucion.equals("Efectivo", ignoreCase = true)) {
                        NotaEnLineaApple(
                            icono = Icons.Default.Payments,
                            texto = "Ingresa este efectivo a Caja para que cuadre el turno.",
                            color = EstiloApple.ambar
                        )
                    }
                }
            }
        }
    }
}

/** Opción de destino del dinero como fila Apple, distinta del segmentado de inventario. */
@Composable
private fun OpcionDineroAnulacionApple(
    titulo: String,
    detalle: String,
    icono: ImageVector,
    activa: Boolean,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (activa) EstiloApple.acento.copy(alpha = 0.08f) else EstiloApple.fondoPista,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (activa) EstiloApple.acento.copy(alpha = 0.35f) else Color.Transparent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = habilitado, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        if (activa) EstiloApple.acento.copy(alpha = 0.14f)
                        else EstiloApple.fondoTarjeta
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = if (activa) EstiloApple.acento else EstiloApple.textoSecundario,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detalle,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = EstiloApple.textoSecundario,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (activa) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Píldoras de método de devolución: una sola capa, sin desplegable gris. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PildorasMetodoDevolucion(
    metodos: List<String>,
    metodoSeleccionado: String?,
    habilitado: Boolean,
    onSeleccionar: (String) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        metodos.forEach { metodo ->
            val activa = metodo.equals(metodoSeleccionado, ignoreCase = true)
            Surface(
                color = if (activa) {
                    EstiloApple.acento.copy(alpha = 0.12f)
                } else {
                    EstiloApple.fondoPista
                },
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    if (activa) EstiloApple.acento.copy(alpha = 0.35f) else Color.Transparent
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = habilitado) { onSeleccionar(metodo) }
            ) {
                Text(
                    text = metodo,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.sp,
                        fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (activa) EstiloApple.acento else EstiloApple.textoSecundario
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/** Referencia en una sola línea compacta, sin etiqueta flotante ni caja doble. */
@Composable
private fun CampoReferenciaAnulacion(
    valor: String,
    metodo: String?,
    obligatorio: Boolean,
    habilitado: Boolean,
    onValorCambio: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val estadoValor = rememberTextoSincronizado(valor, onValorCambio)
        BasicTextFieldAutoAjustable(
            value = estadoValor.value,
            onValueChange = { estadoValor.onValueChange(it) },
            enabled = habilitado,
            singleLine = true,
            textStyle = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                color = EstiloApple.textoTitulo
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .vioraKeyboard(
                    idCampo = "anular_referencia",
                    etiqueta = "N° de operación de devolución",
                    valorActual = estadoValor.value.text,
                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                    habilitado = habilitado,
                    placeholder = "Ej: OP-001234",
                    longitudMaxima = 35,
                    alCambiarValor = { estadoValor.onTextoDirecto(it) }
                ),
            decorationBox = { campo ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(EstiloApple.fondoCampo, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "N° de operación",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            color = EstiloApple.textoSecundario
                        )
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (valor.isBlank()) {
                            Text(
                                text = "Opcional",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 12.5.sp,
                                    color = EstiloApple.textoMuted
                                )
                            )
                        }
                        campo()
                    }
                }
            }
        )
        if (obligatorio && valor.isBlank()) {
            Text(
                text = "Obligatorio para ${metodo ?: "este método"}.",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 10.5.sp,
                    color = EstiloApple.rojo
                )
            )
        }
    }
}

/** Ícono en su cápsula suave, sin colores decorativos. */
@Composable
private fun CapsulaIconoAnulacion(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color
) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/** Punto de actividad sutil mientras se verifican las existencias. */
@Composable
private fun PulsoActividadAnulacion() {
    val transicion = rememberInfiniteTransition(label = "pulsoAnulacion")
    val alfa by transicion.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alfaPulsoAnulacion"
    )
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(EstiloApple.acento.copy(alpha = alfa))
    )
}

/** Pie fijo: una sola acción destructiva y la salida silenciosa. */
@Composable
private fun PieAnulacionApple(
    procesando: Boolean,
    habilitado: Boolean,
    resumenImpacto: String,
    onConfirmar: () -> Unit,
    onConservar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoTarjeta)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // El impacto se lee como resumen, no como texto pegado al botón.
        Surface(
            color = EstiloApple.fondoPista,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "RESUMEN DE LA ANULACIÓN",
                    style = EstiloApple.tituloGrupo.copy(fontSize = 9.5.sp, letterSpacing = 0.6.sp),
                    color = EstiloApple.textoMuted
                )
                Text(
                    text = resumenImpacto,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = EstiloApple.textoTitulo,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BotonPastilla(
                texto = "Conservar factura",
                onClick = onConservar,
                habilitado = !procesando,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            )
            BotonPastilla(
                texto = if (procesando) "Anulando factura…" else "Anular factura",
                onClick = onConfirmar,
                icono = if (procesando) null else Icons.Default.Block,
                principal = true,
                habilitado = habilitado && !procesando,
                cargando = procesando,
                colorFondo = EstiloApple.rojo,
                colorTexto = Color.White,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            )
        }
    }
}
