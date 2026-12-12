package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.app.administradorfarmadon.inventario.compartido.ui.apple.OverlayExitoAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.logica.CompensacionProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.ReemplazoSeleccionado
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BannerAlertaAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EscenarioAccionLote6436
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaResumenAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaAccionLoteApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.CreditCard
import compose.icons.feathericons.DollarSign
import compose.icons.feathericons.RefreshCw
import kotlinx.coroutines.delay

/**
 * Panel de reclamos abiertos con el proveedor (R18, R22, R25).
 *
 * La mercadería ya salió del almacén: lo único que falta es cerrar el dinero.
 * Cada expediente se muestra como una tarjeta con **una acción principal
 * visible** —anotar la nota, recibir la reposición o confirmar el reembolso— y
 * una salida secundaria para cuando el proveedor no compensa. Nada queda
 * escondido detrás de un texto tocable.
 *
 * @param producto Ficha del producto (formato de cantidades).
 * @param reclamos Expedientes del producto.
 * @param procesando Verdadero mientras el servidor confirma.
 * @param error Causa real del último fallo.
 * @param onCerrar Cierre del panel.
 * @param onRegistrarNota Cierra con la nota de crédito recibida.
 * @param onRecibirReposicion Registra la mercadería de reemplazo y cierra.
 * @param onCerrarReclamo Cierra con rechazo del proveedor.
 */
@Composable
internal fun PanelReclamosProveedor(
    producto: MoldeProductos,
    reclamos: List<ExpedienteReclamoProveedor>,
    procesando: Boolean,
    error: String?,
    onCerrar: () -> Unit,
    onRegistrarNota: (ExpedienteReclamoProveedor, String) -> Unit,
    onRecibirReposicion: (ExpedienteReclamoProveedor, ReemplazoSeleccionado) -> Unit,
    onCerrarReclamo: (ExpedienteReclamoProveedor, String) -> Unit,
    onConfirmarReembolso: (
        reclamo: ExpedienteReclamoProveedor,
        medio: String,
        referencia: String,
        entrarACaja: Boolean
    ) -> Unit = { _, _, _, _ -> },
    productosReemplazo: List<MoldeProductos> = emptyList(),
    buscandoReemplazo: Boolean = false,
    errorBusquedaReemplazo: String? = null,
    onBuscarReemplazo: (String, ExpedienteReclamoProveedor) -> Unit = { _, _ -> },
    animacionExito: TipoAnimacionAccionLote? = null,
    onAnimacionExitoTerminada: () -> Unit = {}
) {
    val pendientes = remember(reclamos) {
        reclamos.filter { EstadoReclamoProveedor.estaPendiente(it.estado) }
    }
    var reclamoSeleccionadoId by remember(pendientes.size) {
        mutableStateOf(if (pendientes.size == 1) pendientes.first().id else null)
    }
    val reclamoActivo = pendientes.firstOrNull { it.id == reclamoSeleccionadoId }
        ?: if (pendientes.size == 1) pendientes.first() else null

    val acuerdoInicial = remember(reclamoActivo?.id) {
        val raw = reclamoActivo?.modalidadCompensacion?.trim().orEmpty()
        if (raw.isBlank()) null
        else {
            val parsed = CompensacionProveedor.desde(raw)
            val facturaOk = parsed != CompensacionProveedor.NOTA_CREDITO ||
                ProductoParser.esFacturaFormal(reclamoActivo?.facturaOrigen.orEmpty())
            parsed.takeIf { it != CompensacionProveedor.SIN_COMPENSACION && facturaOk }
        }
    }
    var pasoActual by remember(reclamoActivo?.id) {
        mutableIntStateOf(if (acuerdoInicial != null) 2 else 1)
    }
    var modoElegido by remember(reclamoActivo?.id) {
        mutableStateOf<CompensacionProveedor?>(acuerdoInicial)
    }
    var notaCredito by remember(reclamoActivo?.id) { mutableStateOf("") }
    var medioReembolso by remember(reclamoActivo?.id) { mutableStateOf<String?>(null) }
    var referenciaReembolso by remember(reclamoActivo?.id) { mutableStateOf("") }
    var mostrarReposicion by remember(reclamoActivo?.id) { mutableStateOf(false) }
    var confirmarRechazo by remember(reclamoActivo?.id) { mutableStateOf(false) }
    var avisoBloqueoNota by remember(reclamoActivo?.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(avisoBloqueoNota) {
        if (avisoBloqueoNota != null) {
            delay(4200L)
            avisoBloqueoNota = null
        }
    }

    Dialog(
        onDismissRequest = { if (!procesando) onCerrar() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
            Surface(
                color = EstiloApple.fondoAgrupado,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Cabecera limpia estilo Apple: solo flecha atrás y título
                        Surface(
                            color = EstiloApple.fondoAgrupado,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = EstiloApple.fondoTarjeta,
                                    shape = CircleShape,
                                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !procesando) {
                                            if (pendientes.size > 1 && reclamoActivo != null) {
                                                reclamoSeleccionadoId = null
                                            } else {
                                                onCerrar()
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = FeatherIcons.ArrowLeft,
                                            contentDescription = "Volver",
                                            tint = FDColors.TextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = "Resolver reclamo al proveedor",
                                        style = EstiloApple.tituloSeccion.copy(
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = EstiloApple.textoTitulo
                                    )
                                    Text(
                                        text = if (reclamoActivo != null) {
                                            "${producto.nombre} · Lote ${reclamoActivo.loteNumero.ifBlank { "sin número" }}"
                                        } else {
                                            "${producto.nombre} · ${pendientes.size} reclamos pendientes"
                                        },
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                        }

                        if (pendientes.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    EstadoSinReclamos()
                                    BotonPastilla(
                                        texto = "Volver al producto",
                                        onClick = onCerrar,
                                        principal = true
                                    )
                                }
                            }
                        } else if (reclamoActivo == null) {
                            // Pantalla independiente de selección cuando hay 2+ reclamos pendientes
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 32.dp, vertical = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Elige qué reclamo pendiente quieres cerrar:",
                                    style = EstiloApple.tituloSeccion.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = FDColors.TextPrimary
                                )
                                pendientes.forEach { item ->
                                    val cantFmt = FormatoCantidadInventario.formatear(item.cantidadDevuelta, producto)
                                    Surface(
                                        color = EstiloApple.fondoTarjeta,
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable(enabled = !procesando) {
                                                reclamoSeleccionadoId = item.id
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 18.dp, vertical = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(EstiloApple.ambar.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.LocalShipping,
                                                    contentDescription = null,
                                                    tint = EstiloApple.ambar,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "$cantFmt · Lote ${item.loteNumero.ifBlank { "sin número" }}",
                                                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                                                    color = FDColors.TextPrimary
                                                )
                                                Text(
                                                    text = listOfNotNull(
                                                        item.proveedorNombre.ifBlank { null },
                                                        "Factura ${item.facturaOrigen.ifBlank { "sin factura" }}",
                                                        item.modalidadCompensacion.takeIf { it.isNotBlank() }?.let {
                                                            when (CompensacionProveedor.desde(it)) {
                                                                CompensacionProveedor.REEMBOLSO -> "Reembolso"
                                                                CompensacionProveedor.CANJE -> "Reposición"
                                                                CompensacionProveedor.NOTA_CREDITO -> "Nota de crédito"
                                                                CompensacionProveedor.SIN_COMPENSACION -> null
                                                            }
                                                        }
                                                    ).joinToString(" · "),
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                                    color = FDColors.TextSecondary
                                                )
                                            }
                                            Text(
                                                text = MonedaHelper.formatear(item.montoTotal),
                                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold),
                                                color = FDColors.TextPrimary
                                            )
                                            Icon(
                                                imageVector = FeatherIcons.ChevronRight,
                                                contentDescription = null,
                                                tint = FDColors.TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            val tieneFacturaFormal = ProductoParser.esFacturaFormal(reclamoActivo.facturaOrigen)
                            val colorAcento = modoElegido?.color() ?: EstiloApple.ambar
                            val cantFmt = FormatoCantidadInventario.formatear(reclamoActivo.cantidadDevuelta, producto)

                            EscenarioAccionLote6436(
                                modifier = Modifier.weight(1f),
                                panelIzquierdo = { modCol ->
                                    TarjetaAccionLoteApple(modifier = modCol) {
                                        AnimatedContent(
                                            targetState = pasoActual,
                                            modifier = Modifier.weight(1f, fill = true),
                                            transitionSpec = {
                                                val adelante = targetState >= initialState
                                                (fadeIn(tween(200)) + slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) {
                                                    if (adelante) it / 5 else -it / 5
                                                }) togetherWith (fadeOut(tween(150)) + slideOutHorizontally(tween(160)) {
                                                    if (adelante) -it / 6 else it / 6
                                                })
                                            },
                                            label = "pasosReclamoProveedor"
                                        ) { paso ->
                                            when (paso) {
                                                1 -> {
                                                    Column(
                                                        modifier = Modifier.fillMaxSize(),
                                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        Text(
                                                            text = "¿Cómo te respondió el proveedor?",
                                                            style = EstiloApple.tituloSeccion.copy(
                                                                fontSize = 18.sp,
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            color = EstiloApple.textoTitulo
                                                        )
                                                        Text(
                                                            text = "Elige una sola opción para avanzar:",
                                                            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                                            color = EstiloApple.textoSecundario
                                                        )

                                                        Surface(
                                                            color = EstiloApple.fondoPista.copy(alpha = 0.55f),
                                                            shape = RoundedCornerShape(16.dp),
                                                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                                val opcionesResp = listOf(
                                                                    Triple(CompensacionProveedor.NOTA_CREDITO, "Nota de crédito", "Descuenta en factura o queda a favor"),
                                                                    Triple(CompensacionProveedor.CANJE, "Reposición", "Traen mercadería nueva en reemplazo"),
                                                                    Triple(CompensacionProveedor.REEMBOLSO, "Reembolso", "Devuelven el dinero")
                                                                )
                                                                opcionesResp.forEachIndexed { idx, (opComp, titComp, subComp) ->
                                                                    val selec = modoElegido == opComp
                                                                    val hab = opComp != CompensacionProveedor.NOTA_CREDITO || tieneFacturaFormal
                                                                    val ico = when (opComp) {
                                                                        CompensacionProveedor.NOTA_CREDITO -> FeatherIcons.CreditCard
                                                                        CompensacionProveedor.CANJE -> FeatherIcons.RefreshCw
                                                                        else -> FeatherIcons.DollarSign
                                                                    }
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .alpha(if (hab) 1f else 0.45f)
                                                                            .background(
                                                                                if (selec) EstiloApple.fondoTarjeta
                                                                                else Color.Transparent
                                                                            )
                                                                            .clickable(enabled = !procesando) {
                                                                                if (!hab) {
                                                                                    avisoBloqueoNota = "Nota de crédito no disponible: este lote ingresó sin factura formal (${reclamoActivo.facturaOrigen.ifBlank { "sin factura" }}). Elige Reposición o Reembolso."
                                                                                } else {
                                                                                    avisoBloqueoNota = null
                                                                                    modoElegido = opComp
                                                                                    pasoActual = 2
                                                                                }
                                                                            }
                                                                            .padding(horizontal = 16.dp, vertical = 13.dp),
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = ico,
                                                                            contentDescription = null,
                                                                            tint = if (hab) FDColors.TextPrimary else FDColors.TextDisabled,
                                                                            modifier = Modifier.size(18.dp)
                                                                        )
                                                                        Column(
                                                                            modifier = Modifier.weight(1f),
                                                                            verticalArrangement = Arrangement.spacedBy(1.dp)
                                                                        ) {
                                                                            Text(
                                                                                text = titComp,
                                                                                style = EstiloApple.cuerpoPequeno.copy(
                                                                                    fontSize = 14.sp,
                                                                                    fontWeight = FontWeight.SemiBold
                                                                                ),
                                                                                color = FDColors.TextPrimary
                                                                            )
                                                                            Text(
                                                                                text = subComp,
                                                                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                                                color = FDColors.TextSecondary
                                                                            )
                                                                        }
                                                                        Icon(
                                                                            imageVector = FeatherIcons.ChevronRight,
                                                                            contentDescription = null,
                                                                            tint = FDColors.TextTertiary,
                                                                            modifier = Modifier.size(16.dp)
                                                                        )
                                                                    }
                                                                    if (idx < opcionesResp.lastIndex) {
                                                                        HorizontalDivider(
                                                                            color = EstiloApple.bordeTarjeta,
                                                                            thickness = 0.5.dp,
                                                                            modifier = Modifier.padding(start = 46.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }

                                                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)

                                                        Text(
                                                            text = "¿El proveedor rechazó el reclamo y no compensará? Cerrar como pérdida",
                                                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                                            color = EstiloApple.rojo,
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .clickable(enabled = !procesando) { confirmarRechazo = true }
                                                                .padding(vertical = 4.dp)
                                                        )
                                                    }
                                                }

                                                2 -> {
                                                    val modo = modoElegido ?: CompensacionProveedor.CANJE
                                                    Column(
                                                        modifier = Modifier.fillMaxSize(),
                                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                        ) {
                                                            Surface(
                                                                color = EstiloApple.fondoPista,
                                                                shape = CircleShape,
                                                                modifier = Modifier
                                                                    .size(30.dp)
                                                                    .clip(CircleShape)
                                                                    .clickable(enabled = !procesando) { pasoActual = 1 }
                                                            ) {
                                                                Box(contentAlignment = Alignment.Center) {
                                                                    Icon(
                                                                        imageVector = FeatherIcons.ArrowLeft,
                                                                        contentDescription = "Volver a opciones",
                                                                        tint = EstiloApple.textoSecundario,
                                                                        modifier = Modifier.size(15.dp)
                                                                    )
                                                                }
                                                            }
                                                            Text(
                                                                text = when (modo) {
                                                                    CompensacionProveedor.NOTA_CREDITO -> "Ingresa el N° de Nota de Crédito"
                                                                    CompensacionProveedor.CANJE -> "Registra el lote de reemplazo"
                                                                    else -> "¿Cómo te devolvió el dinero?"
                                                                },
                                                                style = EstiloApple.tituloSeccion.copy(
                                                                    fontSize = 18.sp,
                                                                    fontWeight = FontWeight.Bold
                                                                ),
                                                                color = EstiloApple.textoTitulo
                                                            )
                                                        }
                                                        if (acuerdoInicial != null) {
                                                            Text(
                                                                text = when (modo) {
                                                                    CompensacionProveedor.NOTA_CREDITO ->
                                                                        "Ya habías acordado Nota de crédito. Solo anota el número para aplicarla."
                                                                    CompensacionProveedor.CANJE ->
                                                                        "Ya habías acordado Reposición. Solo registra el lote nuevo que llegó."
                                                                    else ->
                                                                        "Ya habías acordado Reembolso. Solo confirma por dónde llegó el dinero."
                                                                },
                                                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                                                color = EstiloApple.textoSecundario
                                                            )
                                                        }

                                                        Text(
                                                            text = when (modo) {
                                                                CompensacionProveedor.NOTA_CREDITO ->
                                                                    "Se descontará de la factura ${reclamoActivo.facturaOrigen} en Compras → Facturas (o quedará como Saldo a favor si ya estaba pagada)."
                                                                CompensacionProveedor.CANJE ->
                                                                    "Ingresará el nuevo lote directo a Inventario → Lotes y quedará anotado en el Kardex."
                                                                else -> when (medioReembolso) {
                                                                    "EFECTIVO_CAJA" ->
                                                                        "Entrará ${MonedaHelper.formatear(reclamoActivo.montoTotal)} al cajón de Caja del turno actual y quedará en el historial."
                                                                    "EFECTIVO_FUERA" ->
                                                                        "Quedará en el historial como efectivo recibido fuera de caja (sin tocar el cajón)."
                                                                    "TRANSFERENCIA" ->
                                                                        "Quedará en el historial como ingreso por Transferencia / Yape (sin tocar el cajón)."
                                                                    else ->
                                                                        "Elige por dónde entró el dinero:"
                                                                }
                                                            },
                                                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                                            color = FDColors.TextSecondary
                                                        )

                                                        when (modo) {
                                                            CompensacionProveedor.NOTA_CREDITO -> {
                                                                CampoInsetApple(
                                                                    valor = notaCredito,
                                                                    onValorChange = { notaCredito = it },
                                                                    placeholder = "N° de Nota de Crédito (ej. NC01-00123)",
                                                                    habilitado = !procesando,
                                                                    modifier = Modifier.fillMaxWidth()
                                                                )
                                                            }
                                                            CompensacionProveedor.CANJE -> {
                                                                BotonPastilla(
                                                                    texto = "Elegir producto y nuevo lote",
                                                                    onClick = {
                                                                        onBuscarReemplazo("", reclamoActivo)
                                                                        mostrarReposicion = true
                                                                    },
                                                                    principal = true,
                                                                    colorFondo = colorAcento,
                                                                    habilitado = !procesando,
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .bounceClick()
                                                                )
                                                            }
                                                            else -> {
                                                                val acentoReembolso = EstiloApple.verde
                                                                val medios = listOf(
                                                                    Triple("EFECTIVO_CAJA", "Efectivo en Caja", "Entra al turno actual de caja"),
                                                                    Triple("EFECTIVO_FUERA", "Efectivo fuera de Caja", "Dinero recibido sin tocar cajón"),
                                                                    Triple("TRANSFERENCIA", "Transferencia / Yape", "Depósito directo a cuenta del negocio")
                                                                )
                                                                Surface(
                                                                    color = EstiloApple.fondoPista.copy(alpha = 0.55f),
                                                                    shape = RoundedCornerShape(16.dp),
                                                                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                                                    modifier = Modifier.fillMaxWidth()
                                                                ) {
                                                                    Column(modifier = Modifier.fillMaxWidth()) {
                                                                        medios.forEachIndexed { idx, (idMedio, titMedio, subMedio) ->
                                                                            val selecM = medioReembolso == idMedio
                                                                            val icoMedio = when (idMedio) {
                                                                                "EFECTIVO_CAJA" -> Icons.Outlined.Payments
                                                                                "EFECTIVO_FUERA" -> FeatherIcons.DollarSign
                                                                                else -> FeatherIcons.CreditCard
                                                                            }
                                                                            Row(
                                                                                modifier = Modifier
                                                                                    .fillMaxWidth()
                                                                                    .background(
                                                                                        if (selecM) EstiloApple.fondoTarjeta
                                                                                        else Color.Transparent
                                                                                    )
                                                                                    .clickable(enabled = !procesando) {
                                                                                        medioReembolso = idMedio
                                                                                        if (idMedio != "TRANSFERENCIA") referenciaReembolso = ""
                                                                                    }
                                                                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                                                                verticalAlignment = Alignment.CenterVertically,
                                                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                                            ) {
                                                                                Icon(
                                                                                    imageVector = icoMedio,
                                                                                    contentDescription = null,
                                                                                    tint = if (selecM) acentoReembolso else FDColors.TextSecondary,
                                                                                    modifier = Modifier.size(18.dp)
                                                                                )
                                                                                Column(
                                                                                    modifier = Modifier.weight(1f),
                                                                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                                                                ) {
                                                                                    Text(
                                                                                        text = titMedio,
                                                                                        style = EstiloApple.cuerpoPequeno.copy(
                                                                                            fontSize = 14.sp,
                                                                                            fontWeight = FontWeight.SemiBold
                                                                                        ),
                                                                                        color = FDColors.TextPrimary
                                                                                    )
                                                                                    Text(
                                                                                        text = subMedio,
                                                                                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                                                        color = FDColors.TextSecondary
                                                                                    )
                                                                                }
                                                                                Box(
                                                                                    modifier = Modifier
                                                                                        .size(22.dp)
                                                                                        .clip(CircleShape)
                                                                                        .background(
                                                                                            if (selecM) acentoReembolso
                                                                                            else EstiloApple.bordeTarjeta.copy(alpha = 0.45f)
                                                                                        ),
                                                                                    contentAlignment = Alignment.Center
                                                                                ) {
                                                                                    if (selecM) {
                                                                                        Icon(
                                                                                            imageVector = FeatherIcons.Check,
                                                                                            contentDescription = null,
                                                                                            tint = Color.White,
                                                                                            modifier = Modifier.size(13.dp)
                                                                                        )
                                                                                    }
                                                                                }
                                                                            }
                                                                            if (idx < medios.lastIndex) {
                                                                                HorizontalDivider(
                                                                                    color = EstiloApple.bordeTarjeta,
                                                                                    thickness = 0.5.dp,
                                                                                    modifier = Modifier.padding(start = 46.dp)
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                                if (medioReembolso == "TRANSFERENCIA") {
                                                                    CampoInsetApple(
                                                                        valor = referenciaReembolso,
                                                                        onValorChange = { referenciaReembolso = it },
                                                                        placeholder = "N° de operación o referencia (opcional)",
                                                                        habilitado = !procesando,
                                                                        modifier = Modifier.fillMaxWidth()
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (pasoActual == 2) {
                                            Spacer(modifier = Modifier.weight(1f, fill = true))
                                            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                                            Text(
                                                text = "¿El proveedor rechazó el reclamo y no compensará? Cerrar como pérdida",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                                color = EstiloApple.rojo,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable(enabled = !procesando) { confirmarRechazo = true }
                                                    .padding(vertical = 4.dp)
                                            )
                                        }
                                    }
                                },
                                panelDerecho = { modCol ->
                                    TarjetaAccionLoteApple(modifier = modCol) {
                                        Text(
                                            text = "Resumen del reclamo",
                                            style = EstiloApple.tituloSeccion.copy(
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = EstiloApple.textoTitulo
                                        )

                                        Surface(
                                            color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                FilaResumenAccionLote(etiqueta = "Cantidad devuelta", valor = cantFmt)
                                                HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                                                FilaResumenAccionLote(
                                                    etiqueta = "Proveedor",
                                                    valor = reclamoActivo.proveedorNombre.ifBlank { "Sin especificar" }
                                                )
                                                HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                                                FilaResumenAccionLote(
                                                    etiqueta = "Factura",
                                                    valor = reclamoActivo.facturaOrigen.ifBlank { "Sin factura" }
                                                )
                                                HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                                                FilaResumenAccionLote(
                                                    etiqueta = "Valor",
                                                    valor = MonedaHelper.formatear(reclamoActivo.montoTotal)
                                                )
                                                HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                                                FilaResumenAccionLote(
                                                    etiqueta = "Respuesta",
                                                    valor = when (modoElegido) {
                                                        CompensacionProveedor.NOTA_CREDITO -> "Nota de crédito"
                                                        CompensacionProveedor.CANJE -> "Reposición"
                                                        CompensacionProveedor.REEMBOLSO -> "Reembolso"
                                                        else -> "Sin elegir"
                                                    },
                                                    colorValor = if (modoElegido == null) EstiloApple.textoMuted else EstiloApple.textoTitulo
                                                )
                                            }
                                        }

                                        if (!error.isNullOrBlank()) {
                                            BannerAlertaAccionLote(
                                                icono = FeatherIcons.AlertCircle,
                                                texto = error,
                                                color = EstiloApple.rojo
                                            )
                                        }

                                        Spacer(modifier = Modifier.weight(1f, fill = true))

                                        val puedeConfirmarFinal = when (modoElegido) {
                                            CompensacionProveedor.NOTA_CREDITO -> !procesando && notaCredito.trim().length >= 2
                                            CompensacionProveedor.REEMBOLSO -> !procesando && medioReembolso != null
                                            else -> false
                                        }
                                        if (modoElegido != CompensacionProveedor.CANJE) {
                                            BotonPastilla(
                                                texto = when {
                                                    procesando -> "Guardando…"
                                                    modoElegido == null -> "Elige una respuesta"
                                                    modoElegido == CompensacionProveedor.NOTA_CREDITO -> "Guardar nota y cerrar"
                                                    medioReembolso == null -> "Elige por qué medio"
                                                    else -> "Confirmar reembolso"
                                                },
                                                icono = FeatherIcons.Check,
                                                colorFondo = colorAcento,
                                                habilitado = puedeConfirmarFinal,
                                                cargando = procesando,
                                                onClick = {
                                                    when (modoElegido) {
                                                        CompensacionProveedor.NOTA_CREDITO ->
                                                            onRegistrarNota(reclamoActivo, notaCredito.trim())
                                                        CompensacionProveedor.REEMBOLSO -> {
                                                            val medioLabel = when (medioReembolso) {
                                                                "EFECTIVO_CAJA" -> "Efectivo en Caja"
                                                                "EFECTIVO_FUERA" -> "Efectivo fuera de Caja"
                                                                else -> "Transferencia / Yape / Plin"
                                                            }
                                                            onConfirmarReembolso(
                                                                reclamoActivo,
                                                                medioLabel,
                                                                referenciaReembolso.trim(),
                                                                medioReembolso == "EFECTIVO_CAJA"
                                                            )
                                                        }
                                                        else -> Unit
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .bounceClick()
                                            )
                                        }
                                    }
                                }
                            )

                            if (mostrarReposicion) {
                                DialogoReposicionProveedor(
                                    producto = producto,
                                    reclamo = reclamoActivo,
                                    productos = productosReemplazo,
                                    buscando = buscandoReemplazo,
                                    error = errorBusquedaReemplazo ?: error,
                                    procesando = procesando,
                                    onBuscar = { texto -> onBuscarReemplazo(texto, reclamoActivo) },
                                    onConfirmar = { reemplazo ->
                                        mostrarReposicion = false
                                        onRecibirReposicion(reclamoActivo, reemplazo)
                                    },
                                    onCerrar = { if (!procesando) mostrarReposicion = false }
                                )
                            }

                            if (confirmarRechazo) {
                                DialogoCerrarSinCompensacion(
                                    producto = producto,
                                    reclamo = reclamoActivo,
                                    procesando = procesando,
                                    onCerrar = { confirmarRechazo = false },
                                    onConfirmarPerdida = { motivoFinal ->
                                        confirmarRechazo = false
                                        onCerrarReclamo(reclamoActivo, motivoFinal)
                                    }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = avisoBloqueoNota != null,
                        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                        exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = 18.dp)
                    ) {
                        avisoBloqueoNota?.let { msg ->
                            Surface(
                                color = EstiloApple.fondoTarjeta,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, EstiloApple.ambar.copy(alpha = 0.55f)),
                                shadowElevation = 10.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.AlertCircle,
                                        contentDescription = null,
                                        tint = EstiloApple.ambar,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = msg,
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                    if (animacionExito != null) {
                        OverlayExitoAccionLote(
                            visible = true,
                            tipo = animacionExito,
                            modifier = Modifier.fillMaxSize(),
                            onAnimacionTerminada = onAnimacionExitoTerminada
                        )
                    }
                }
            }
        }
    }
}

/**
 * Cabecera del panel con el conteo real de cierres pendientes.
 */
@Composable
private fun CabeceraReclamos(
    pendientes: Int,
    procesando: Boolean,
    onCerrar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 14.dp, top = 18.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(EstiloApple.ambar.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.LocalShipping,
                contentDescription = null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(19.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Cerrar reclamos con el proveedor",
                style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
            Text(
                text = if (pendientes == 1) {
                    "1 mercadería devuelta espera el cierre del dinero"
                } else {
                    "$pendientes mercaderías devueltas esperan el cierre del dinero"
                },
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            color = EstiloApple.fondoPista,
            shape = CircleShape,
            modifier = Modifier
                .size(30.dp)
                .clickable(enabled = !procesando) { onCerrar() }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Cerrar",
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

/**
 * Estado vacío: todo cerrado, sin ruido.
 */
@Composable
private fun EstadoSinReclamos() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Receipt,
            contentDescription = null,
            tint = EstiloApple.verde,
            modifier = Modifier.size(30.dp)
        )
        Text(
            text = "Todo cerrado",
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary
        )
        Text(
            text = "No queda ninguna devolución esperando nota, reposición o reembolso.",
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = FDColors.TextSecondary
        )
    }
}

/**
 * Tarjeta de un expediente: qué salió, cómo se paga la factura y la acción
 * exacta que falta, siempre visible.
 */
@Composable
private fun TarjetaReclamoProveedor(
    producto: MoldeProductos,
    reclamo: ExpedienteReclamoProveedor,
    procesando: Boolean,
    onRegistrarNota: (String) -> Unit,
    onRecibirReposicion: (ReemplazoSeleccionado) -> Unit,
    onCerrarReclamo: (String) -> Unit,
    productosReemplazo: List<MoldeProductos>,
    buscandoReemplazo: Boolean,
    errorBusquedaReemplazo: String?,
    errorOperacion: String?,
    onBuscarReemplazo: (String) -> Unit
) {
    val compensacionInicial = CompensacionProveedor.desde(reclamo.modalidadCompensacion)
    var modoElegido by remember(reclamo.id) { mutableStateOf(compensacionInicial) }
    val tieneFacturaFormal = com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
        .esFacturaFormal(reclamo.facturaOrigen)
    val cantidad = FormatoCantidadInventario.formatear(reclamo.cantidadDevuelta, producto)
    var notaCredito by remember(reclamo.id) { mutableStateOf("") }
    var mostrarReposicion by remember(reclamo.id) { mutableStateOf(false) }
    var confirmarRechazo by remember(reclamo.id) { mutableStateOf(false) }
    var avisoBloqueoNota by remember(reclamo.id) { mutableStateOf<String?>(null) }
    val color = modoElegido.color()

    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                InsigniaCapsula(
                    texto = "Mercadería devuelta · Pendiente",
                    color = EstiloApple.ambar,
                    colorTexto = EstiloApple.ambar
                )
                InsigniaCapsula(
                    texto = when (modoElegido) {
                        CompensacionProveedor.CANJE -> "Reposición"
                        CompensacionProveedor.NOTA_CREDITO -> "Nota de crédito"
                        CompensacionProveedor.REEMBOLSO -> "Reembolso"
                        CompensacionProveedor.SIN_COMPENSACION -> "Pérdida"
                    },
                    color = color,
                    colorTexto = color
                )
            }

            // ── Qué salió y cuánto vale ──
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = modoElegido.icono(),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${cantidad} · lote ${reclamo.loteNumero.ifBlank { "sin número" }}",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            reclamo.proveedorNombre.ifBlank { null },
                            "Factura ${reclamo.facturaOrigen.ifBlank { "sin factura" }}"
                        ).joinToString(" · "),
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = MonedaHelper.formatear(reclamo.montoTotal),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary
                )
            }

            // ── La factura manda: cómo se pagó y cuándo vence ──
            FilaCondicionFactura(reclamo)

            HorizontalDivider(
                color = EstiloApple.separador.copy(alpha = 0.5f),
                thickness = 0.5.dp
            )

            // ── Paso 1: Elegir cómo respondió finalmente el proveedor ──
            Text(
                text = "1 · ¿Cómo te respondió el proveedor?",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    CompensacionProveedor.NOTA_CREDITO to "Nota de crédito",
                    CompensacionProveedor.CANJE to "Reposición",
                    CompensacionProveedor.REEMBOLSO to "Reembolso"
                ).forEach { (opcionComp, tituloComp) ->
                    val seleccionado = modoElegido == opcionComp
                    val habilitadoOpcion = opcionComp != CompensacionProveedor.NOTA_CREDITO || tieneFacturaFormal
                    Surface(
                        color = when {
                            seleccionado -> opcionComp.color().copy(alpha = 0.12f)
                            !habilitadoOpcion -> EstiloApple.fondoPista.copy(alpha = 0.45f)
                            else -> EstiloApple.fondoTarjeta
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (seleccionado) 1.4.dp else 0.5.dp,
                            color = if (seleccionado) opcionComp.color() else EstiloApple.bordeTarjeta
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !procesando) {
                                if (!habilitadoOpcion) {
                                    avisoBloqueoNota = "Nota de crédito no disponible: este lote no tiene factura formal (${reclamo.facturaOrigen.ifBlank { "sin factura" }}). Usa Reposición o Reembolso."
                                } else {
                                    avisoBloqueoNota = null
                                    modoElegido = opcionComp
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = opcionComp.icono(),
                                contentDescription = null,
                                tint = if (habilitadoOpcion) opcionComp.color() else FDColors.TextDisabled,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = tituloComp,
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (habilitadoOpcion) FDColors.TextPrimary else FDColors.TextDisabled,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (avisoBloqueoNota != null) {
                Surface(
                    color = EstiloApple.ambar.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = avisoBloqueoNota.orEmpty(),
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            // ── Paso 2: Dónde se reflejará automáticamente al confirmar ──
            Surface(
                color = color.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.5.dp, color.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Dónde se reflejará al guardar:",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = color
                    )
                    Text(
                        text = when (modoElegido) {
                            CompensacionProveedor.NOTA_CREDITO ->
                                "Se descontará de la factura ${reclamo.facturaOrigen} en Compras → Facturas (y si ya estaba pagada, quedará como Saldo a favor del proveedor)."
                            CompensacionProveedor.CANJE ->
                                "Ingresará el nuevo lote directo a Inventario → Lotes y quedará registrado en el Kardex."
                            CompensacionProveedor.REEMBOLSO ->
                                "Cerrará este reclamo dejando constancia del dinero devuelto por el proveedor en el historial."
                            CompensacionProveedor.SIN_COMPENSACION ->
                                "Cerrará el reclamo registrando el motivo final en el historial."
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextPrimary
                    )
                }
            }

            when (modoElegido) {
                CompensacionProveedor.NOTA_CREDITO -> {
                    CampoInsetApple(
                        valor = notaCredito,
                        onValorChange = { notaCredito = it },
                        placeholder = "N° de la nota de crédito",
                        habilitado = !procesando,
                        modifier = Modifier.fillMaxWidth()
                    )
                    BotonPastilla(
                        texto = "Guardar nota y cerrar reclamo",
                        onClick = { onRegistrarNota(notaCredito.trim()) },
                        principal = true,
                        habilitado = !procesando && notaCredito.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                CompensacionProveedor.CANJE -> {
                    BotonPastilla(
                        texto = "Elegir reemplazo",
                        onClick = {
                            onBuscarReemplazo("")
                            mostrarReposicion = true
                        },
                        principal = true,
                        habilitado = !procesando,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                CompensacionProveedor.REEMBOLSO -> {
                    BotonPastilla(
                        texto = "Confirmar reembolso y cerrar",
                        onClick = { onCerrarReclamo("Reembolso confirmado por el proveedor") },
                        principal = true,
                        habilitado = !procesando,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                CompensacionProveedor.SIN_COMPENSACION -> {
                    BotonPastilla(
                        texto = "Cerrar como pérdida",
                        onClick = { onCerrarReclamo("El proveedor no compensa; la farmacia asume la pérdida") },
                        principal = true,
                        habilitado = !procesando,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (modoElegido != CompensacionProveedor.SIN_COMPENSACION) {
                Surface(
                    onClick = { if (!procesando) confirmarRechazo = true },
                    enabled = !procesando,
                    shape = RoundedCornerShape(50),
                    color = EstiloApple.rojo.copy(alpha = 0.05f),
                    border = BorderStroke(
                        0.8.dp,
                        EstiloApple.rojo.copy(alpha = 0.30f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "El proveedor no compensa",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.rojo,
                        modifier = Modifier.padding(vertical = 10.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }

    if (confirmarRechazo) {
        DialogoCerrarSinCompensacion(
            producto = producto,
            reclamo = reclamo,
            procesando = procesando,
            onCerrar = { confirmarRechazo = false },
            onConfirmarPerdida = { motivoFinal ->
                confirmarRechazo = false
                onCerrarReclamo(motivoFinal)
            }
        )
    }

    if (mostrarReposicion) {
        DialogoReposicionProveedor(
            producto = producto,
            reclamo = reclamo,
            productos = productosReemplazo,
            buscando = buscandoReemplazo,
            error = errorBusquedaReemplazo ?: errorOperacion,
            procesando = procesando,
            onBuscar = onBuscarReemplazo,
            // No se cierra al confirmar: si la red falla, lo escrito sigue ahí
            // para reintentar. Al guardar bien, el reclamo desaparece y el
            // diálogo se va con su tarjeta (R10, R30).
            onConfirmar = onRecibirReposicion,
            onCerrar = { mostrarReposicion = false }
        )
    }
}

/**
 * Línea de la factura: condición de pago real y vencimiento cuando es crédito.
 *
 * Sin esto, la persona no sabe si la nota de crédito descuenta una deuda o
 * devuelve dinero ya pagado.
 */
@Composable
private fun FilaCondicionFactura(reclamo: ExpedienteReclamoProveedor) {
    val condicion = reclamo.condicionPago.trim().uppercase()
    val esCredito = condicion.contains("CREDITO") || condicion.contains("CRÉDITO")
    val texto = when {
        esCredito && reclamo.vencimientoPago.isNotBlank() ->
            "Al crédito · vence ${reclamo.vencimientoPago}"
        esCredito -> "Al crédito"
        condicion.isBlank() -> "Condición de pago sin registrar"
        else -> "Al contado"
    }
    val color = when {
        esCredito -> EstiloApple.ambar
        condicion.isBlank() -> FDColors.TextTertiary
        else -> EstiloApple.verde
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = texto,
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = color
        )
        if (reclamo.guiaRetiro.isNotBlank()) {
            Text(
                text = "· Guía ${reclamo.guiaRetiro}",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Título de la acción que falta según el acuerdo con el proveedor.
 */
private fun accionTitulo(compensacion: CompensacionProveedor): String = when (compensacion) {
    CompensacionProveedor.CANJE -> "Falta recibir la reposición"
    CompensacionProveedor.NOTA_CREDITO -> "Falta anotar la nota de crédito"
    CompensacionProveedor.REEMBOLSO -> "Falta confirmar el reembolso"
    CompensacionProveedor.SIN_COMPENSACION -> "Falta cerrar la pérdida"
}

/**
 * Explicación de una línea de lo que hace la acción principal.
 */
private fun accionAyuda(compensacion: CompensacionProveedor): String = when (compensacion) {
    CompensacionProveedor.CANJE ->
        "Escribe el lote y el vencimiento que llegaron: entra con el costo de la factura."
    CompensacionProveedor.NOTA_CREDITO ->
        "Escribe el número que el proveedor te dio: el reclamo queda cerrado."
    CompensacionProveedor.REEMBOLSO ->
        "Confirma cuando el dinero ya esté devuelto: el reclamo queda cerrado."
    CompensacionProveedor.SIN_COMPENSACION ->
        "Cierra el reclamo asumiendo la pérdida con su monto real."
}

/**
 * Icono de la forma de compensación.
 */
private fun CompensacionProveedor.icono(): ImageVector = when (this) {
    CompensacionProveedor.CANJE -> Icons.Outlined.SwapHoriz
    CompensacionProveedor.NOTA_CREDITO -> Icons.Outlined.Receipt
    CompensacionProveedor.REEMBOLSO -> Icons.Outlined.Payments
    CompensacionProveedor.SIN_COMPENSACION -> Icons.Outlined.Block
}

/**
 * Color de la forma de compensación.
 */
private fun CompensacionProveedor.color(): Color = when (this) {
    CompensacionProveedor.CANJE -> EstiloApple.acento
    CompensacionProveedor.NOTA_CREDITO -> EstiloApple.verde
    CompensacionProveedor.REEMBOLSO -> EstiloApple.acento
    CompensacionProveedor.SIN_COMPENSACION -> EstiloApple.rojo
}

/**
 * Diálogo ejecutivo de cierre sin compensación (R18, R31, R33).
 *
 * Muestra qué mercadería salió, la pérdida contable exacta y el efecto sobre
 * la factura de origen, con motivos de cierre en 1 toque editables en sitio.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoCerrarSinCompensacion(
    producto: MoldeProductos,
    reclamo: ExpedienteReclamoProveedor,
    procesando: Boolean,
    onCerrar: () -> Unit,
    onConfirmarPerdida: (String) -> Unit
) {
    val motivosRapidos = listOf(
        "Política del proveedor",
        "Fuera de plazo de canje",
        "Vencimiento no cubierto",
        "Rechazo comercial"
    )
    var motivoTexto by remember(reclamo.id) { mutableStateOf(motivosRapidos.first()) }
    val condicionUpper = reclamo.condicionPago.trim().uppercase()
    val esCredito = condicionUpper.contains("CREDITO") || condicionUpper.contains("CRÉDITO")
    val cantidadTexto = FormatoCantidadInventario.formatear(reclamo.cantidadDevuelta, producto)
    val perdidaTexto = MonedaHelper.formatear(reclamo.montoTotal)
    val impactoFactura = when {
        esCredito && reclamo.facturaOrigen.isNotBlank() ->
            "Factura ${reclamo.facturaOrigen} al crédito queda sin nota de crédito; la deuda no baja."
        esCredito ->
            "Compra al crédito sin nota de crédito; el saldo por pagar no disminuye."
        reclamo.facturaOrigen.isNotBlank() ->
            "Factura ${reclamo.facturaOrigen} al contado se cierra sin reembolso ni canje."
        else ->
            "Mercadería ya descontada del lote; se registra pérdida neta en inventario."
    }

    Dialog(
        onDismissRequest = { if (!procesando) onCerrar() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 700.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.rojo.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = EstiloApple.rojo,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cerrar sin compensación",
                            style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "La farmacia asume la pérdida contable",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.rojo
                        )
                    }
                    Surface(
                        color = EstiloApple.fondoPista,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(30.dp)
                            .clickable(enabled = !procesando) { onCerrar() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Cerrar",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Surface(
                    color = EstiloApple.fondoSubbloque,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.6.dp, EstiloApple.rojo.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = producto.nombre.ifBlank { reclamo.productoNombre },
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Lote ${reclamo.loteNumero.ifBlank { "sin número" }} · Salió $cantidadTexto",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "PÉRDIDA",
                                    style = EstiloApple.tituloColumna.copy(fontSize = 10.sp),
                                    color = EstiloApple.rojo
                                )
                                Text(
                                    text = perdidaTexto,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EstiloApple.rojo
                                )
                            }
                        }
                        HorizontalDivider(
                            color = EstiloApple.separador.copy(alpha = 0.45f),
                            thickness = 0.5.dp
                        )
                        Text(
                            text = impactoFactura,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "MOTIVO DEL RECHAZO (1 TOQUE)",
                        style = EstiloApple.tituloColumna.copy(fontSize = 11.sp),
                        color = EstiloApple.textoMuted
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        motivosRapidos.forEach { sugerido ->
                            val activo = motivoTexto.trim().equals(sugerido, ignoreCase = true)
                            Surface(
                                color = if (activo) {
                                    EstiloApple.rojo.copy(alpha = 0.14f)
                                } else {
                                    EstiloApple.fondoSubbloque
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    0.9.dp,
                                    if (activo) EstiloApple.rojo.copy(alpha = 0.5f) else EstiloApple.bordeSubbloque
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = !procesando) { motivoTexto = sugerido }
                            ) {
                                Text(
                                    text = sugerido,
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (activo) EstiloApple.rojo else FDColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    CampoInsetApple(
                        valor = motivoTexto,
                        onValorChange = { motivoTexto = it },
                        placeholder = "Detalle para auditoría de merma",
                        habilitado = !procesando,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BotonPastilla(
                        texto = "Volver",
                        onClick = onCerrar,
                        habilitado = !procesando,
                        modifier = Modifier.weight(1f)
                    )
                    BotonPastilla(
                        texto = "Registrar pérdida y cerrar",
                        onClick = {
                            val detalleFinal = "El proveedor no compensa (${motivoTexto.trim()}). " +
                                "Pérdida asumida: $perdidaTexto."
                            onConfirmarPerdida(detalleFinal)
                        },
                        principal = true,
                        colorFondo = EstiloApple.rojo,
                        colorTexto = Color.White,
                        habilitado = !procesando && motivoTexto.trim().isNotBlank(),
                        cargando = procesando,
                        modifier = Modifier.weight(1.6f)
                    )
                }
            }
        }
        }
    }
}
