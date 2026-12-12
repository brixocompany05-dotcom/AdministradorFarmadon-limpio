package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.CapturaPresentaciones
import com.app.administradorfarmadon.inventario.compartido.logica.CompensacionProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.logica.OpcionResolucionRetencion
import com.app.administradorfarmadon.inventario.compartido.logica.ReglasResolucionRetencion
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BannerAlertaAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CajaComparacionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EscenarioAccionLote6436
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaResumenAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.GridMotivosAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MotivoAccionCardItem
import com.app.administradorfarmadon.inventario.compartido.ui.apple.OverlayExitoAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PillRapidaAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.StepperCantidadLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.Check
import compose.icons.feathericons.CreditCard
import compose.icons.feathericons.DollarSign
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.Trash2
import compose.icons.feathericons.Truck
import compose.icons.feathericons.Unlock
import kotlinx.coroutines.delay

/**
 * Juego de decisiones paso a paso (64% / 36%) para resolver unidades retenidas.
 *
 * Muestra una sola pregunta por paso:
 * - Paso 1: ¿Qué hacemos con lo retenido?
 * - Paso 2: ¿Cuántas unidades resuelves?
 * - Paso 3 (si aplica): ¿Por qué?
 * - Paso 4 (si es devolución al proveedor): ¿Cómo responde el proveedor? (Nota de crédito, Reposición o Reembolso)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PanelResolverRetencion(
    producto: MoldeProductos,
    lote: LoteProducto,
    procesando: Boolean,
    error: String?,
    exito: Boolean = false,
    onCerrar: () -> Unit,
    onAnimacionExitoTerminada: () -> Unit = onCerrar,
    onResolver: (
        opcion: OpcionResolucionRetencion,
        cantidad: Double,
        guia: String,
        notaCredito: String,
        motivo: String,
        compensacion: CompensacionProveedor
    ) -> Unit,
    puedeDevolverProveedor: Boolean = true
) {
    val esMuestra = lote.noValorizado
    val provNombre = lote.proveedorNombre.trim()
    val tieneProveedorReal = lote.proveedorId.isNotBlank() || (
        provNombre.isNotBlank() &&
            !provNombre.equals("Sin Proveedor", ignoreCase = true) &&
            !provNombre.equals("Sin especificar", ignoreCase = true) &&
            !provNombre.equals("N/A", ignoreCase = true)
        )
    val tieneFacturaFormal = ProductoParser.esFacturaFormal(lote.nroFactura)
    val tieneCostoValido = (lote.costoCompraUnitario.takeIf { it > 0.0 } ?: lote.costoUltimoIngresoUnitario) > 0.0
    val puedeDevolverEfectivo = puedeDevolverProveedor && tieneProveedorReal

    // Mostramos todas las opciones en Paso 1 para que, si falta proveedor, pueda tocar
    // "Devolver al proveedor" deshabilitado y ver el mensaje flotante explicando el porqué.
    val esRetiroSanitario = lote.retiroLoteActivo
    val opciones = remember(esMuestra, esRetiroSanitario) {
        if (esRetiroSanitario) {
            ReglasResolucionRetencion.opcionesParaLoteRetirado(esMuestra, puedeDevolverProveedor = true)
        } else {
            ReglasResolucionRetencion.opciones(esMuestra, puedeDevolverProveedor = true)
        }
    }
    val lenguaje = remember(producto) { LenguajeProducto(producto) }
    val retenidas = if (esRetiroSanitario) {
        (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
    } else {
        lote.cantidadBloqueada.coerceAtLeast(0.0)
    }

    var pasoActual by remember(lote.claveIdentidad) { mutableIntStateOf(1) }
    var opcion by remember(lote.claveIdentidad) { mutableStateOf<OpcionResolucionRetencion?>(null) }
    var opcionCompletada by remember(lote.claveIdentidad) { mutableStateOf<OpcionResolucionRetencion?>(null) }
    var guia by remember(lote.claveIdentidad) { mutableStateOf("") }
    var yaTieneNotaCredito by remember(lote.claveIdentidad) { mutableStateOf(false) }
    var notaCreditoNumero by remember(lote.claveIdentidad) { mutableStateOf("") }
    var motivo by remember(lote.claveIdentidad) { mutableStateOf("") }
    var compensacion by remember(lote.claveIdentidad) { mutableStateOf<CompensacionProveedor?>(null) }
    var mensajeBloqueoFlotante by remember(lote.claveIdentidad) { mutableStateOf<String?>(null) }

    LaunchedEffect(mensajeBloqueoFlotante) {
        if (mensajeBloqueoFlotante != null) {
            delay(4200L)
            mensajeBloqueoFlotante = null
        }
    }

    var indicePresentacion by remember(lote.claveIdentidad) { mutableStateOf(0) }
    var captura by remember(lote.claveIdentidad) {
        mutableStateOf(
            CapturaPresentaciones.de(lenguaje, retenidas, incluirSoloConteo = false)
                .capturarTodo()
        )
    }

    LaunchedEffect(retenidas) {
        captura = captura.limitarA(retenidas)
    }

    val indice = indicePresentacion.coerceIn(0, (captura.filas.size - 1).coerceAtLeast(0))
    val fila = captura.filas.getOrNull(indice)
    val textoCant = fila?.let { captura.textoValor(indice) } ?: "0"
    val cantActual = textoCant.toDoubleOrNull() ?: 0.0
    val etiquetaSingular = fila?.etiqueta ?: lenguaje.empaqueMaster.ifBlank { "unidad" }
    val etiquetaPlural = FormatoCantidadInventario.pluralizarUnidad(etiquetaSingular)
    val puedeRestar = cantActual > 0.0001
    val puedeSumar = fila != null && captura.ajustar(indice, 1.0).let { siguiente ->
        siguiente.totalCajas <= retenidas + 0.0001 && siguiente.totalCajas > captura.totalCajas
    }

    val restanteRetenido = (retenidas - captura.totalCajas).coerceAtLeast(0.0)
    val requiereGuia = opcion?.let { ReglasResolucionRetencion.requiereGuia(it) } == true
    val requiereMotivo = opcion?.let { ReglasResolucionRetencion.requiereMotivoBaja(it) } == true
    val totalPasos = when {
        requiereGuia -> 4
        requiereMotivo -> 3
        else -> 2
    }

    val faltaNotaCreditoInmediata = requiereGuia &&
        compensacion == CompensacionProveedor.NOTA_CREDITO &&
        yaTieneNotaCredito &&
        notaCreditoNumero.trim().isBlank()

    val puedeConfirmar = opcion != null &&
        captura.hayCaptura &&
        !captura.excedeMaximo &&
        (!requiereMotivo || motivo.isNotBlank()) &&
        (!requiereGuia || compensacion != null) &&
        !faltaNotaCreditoInmediata &&
        !procesando &&
        !exito

    val colorAcento = when (opcion) {
        OpcionResolucionRetencion.LIBERAR -> EstiloApple.verde
        OpcionResolucionRetencion.DEVOLVER_PROVEEDOR,
        OpcionResolucionRetencion.DEVOLVER_LABORATORIO -> EstiloApple.acento
        OpcionResolucionRetencion.DAR_DE_BAJA,
        OpcionResolucionRetencion.DESCARTAR_MUESTRA -> EstiloApple.rojo
        null -> EstiloApple.ambar
    }

    val cardsOpciones = remember(opciones) {
        opciones.map { op ->
            val icono = when (op) {
                OpcionResolucionRetencion.LIBERAR -> FeatherIcons.Unlock
                OpcionResolucionRetencion.DEVOLVER_PROVEEDOR,
                OpcionResolucionRetencion.DEVOLVER_LABORATORIO -> FeatherIcons.Truck
                OpcionResolucionRetencion.DAR_DE_BAJA,
                OpcionResolucionRetencion.DESCARTAR_MUESTRA -> FeatherIcons.Trash2
            }
            MotivoAccionCardItem(
                id = op.name,
                titulo = tituloCortoOpcion(op),
                subtitulo = subtituloOpcion(op),
                icono = icono
            )
        }
    }

    val cardsCompensacion = remember {
        listOf(
            MotivoAccionCardItem(
                id = CompensacionProveedor.NOTA_CREDITO.name,
                titulo = "Nota de crédito",
                subtitulo = "Descuenta de tus compras",
                icono = FeatherIcons.CreditCard
            ),
            MotivoAccionCardItem(
                id = CompensacionProveedor.CANJE.name,
                titulo = "Reposición",
                subtitulo = "Te traen producto nuevo",
                icono = FeatherIcons.RefreshCw
            ),
            MotivoAccionCardItem(
                id = CompensacionProveedor.REEMBOLSO.name,
                titulo = "Reembolso",
                subtitulo = "Devuelven el dinero",
                icono = FeatherIcons.DollarSign
            )
        )
    }

    val subtituloLote = buildString {
        append(producto.nombre)
        append(" · Lote ")
        append(lote.numero.ifBlank { "sin número" })
    }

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
                            .clickable(enabled = !procesando && !exito) { onCerrar() }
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
                            text = if (esRetiroSanitario) "Destino del lote retirado" else "Resolver retención",
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.textoTitulo
                        )
                        Text(
                            text = subtituloLote,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }

            EscenarioAccionLote6436(
                modifier = Modifier.weight(1f),
                panelIzquierdo = { modCol ->
                    TarjetaAccionLoteApple(modifier = modCol) {
                        AnimatedContent(
                            targetState = pasoActual,
                            modifier = Modifier.fillMaxWidth(),
                            transitionSpec = {
                                val haciaAdelante = targetState >= initialState
                                (fadeIn(tween(200)) + slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) {
                                    if (haciaAdelante) it / 5 else -it / 5
                                }) togetherWith (fadeOut(tween(150)) + slideOutHorizontally(tween(160)) {
                                    if (haciaAdelante) -it / 6 else it / 6
                                })
                            },
                            label = "pasosResolverRetencion"
                        ) { paso ->
                            when (paso) {
                                1 -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = if (esRetiroSanitario) {
                                                "¿Qué destino tendrá el lote retirado?"
                                            } else {
                                                "¿Qué hacemos con lo retenido?"
                                            },
                                            style = EstiloApple.tituloSeccion.copy(
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = EstiloApple.textoTitulo
                                        )
                                        Text(
                                            text = if (esRetiroSanitario) {
                                                "Tienes ${FormatoCantidadInventario.formatear(retenidas, producto)} inmovilizadas por retiro. Elige un destino:"
                                            } else {
                                                "Tienes ${FormatoCantidadInventario.formatear(retenidas, producto)} en cuarentena. Elige un camino:"
                                            },
                                            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                            color = EstiloApple.textoSecundario
                                        )

                                        OpcionesVerticalesConBloqueo(
                                            items = cardsOpciones,
                                            seleccionadoId = opcion?.name.orEmpty(),
                                            colorAcento = colorAcento,
                                            estaHabilitado = { card ->
                                                val op = opciones.firstOrNull { it.name == card.id }
                                                op != OpcionResolucionRetencion.DEVOLVER_PROVEEDOR || puedeDevolverEfectivo
                                            },
                                            habilitadoGeneral = !procesando && !exito,
                                            onSeleccionar = { card ->
                                                val elegida = opciones.firstOrNull { it.name == card.id }
                                                if (elegida == OpcionResolucionRetencion.DEVOLVER_PROVEEDOR && !puedeDevolverEfectivo) {
                                                    mensajeBloqueoFlotante = "No disponible: este lote ingresó sin proveedor (${lote.nroFactura.ifBlank { "ingreso manual" }}). Solo puedes volverlo a la venta o darlo de baja."
                                                    return@OpcionesVerticalesConBloqueo
                                                }
                                                mensajeBloqueoFlotante = null
                                                if (elegida != null) {
                                                    if (opcion != elegida) {
                                                        motivo = ""
                                                        compensacion = null
                                                    }
                                                    opcion = elegida
                                                    pasoActual = 2
                                                }
                                            }
                                        )
                                    }
                                }

                                2 -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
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
                                                    .clickable(enabled = !procesando && !exito) { pasoActual = 1 }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = FeatherIcons.ArrowLeft,
                                                        contentDescription = "Paso anterior",
                                                        tint = EstiloApple.textoSecundario,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "¿Cuántas unidades resuelves?",
                                                style = EstiloApple.tituloSeccion.copy(
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = EstiloApple.textoTitulo
                                            )
                                        }
                                        StepperCantidadLoteApple(
                                            titulo = "",
                                            subtitulo = if (esRetiroSanitario) {
                                                "Disponible en el lote retirado: ${FormatoCantidadInventario.formatear(retenidas, producto)}"
                                            } else {
                                                "Máximo en cuarentena: ${FormatoCantidadInventario.formatear(retenidas, producto)}"
                                            },
                                            etiquetaBadge = etiquetaSingular,
                                            captura = captura,
                                            indiceSeleccionado = indice,
                                            onSeleccionarPresentacion = { indicePresentacion = it },
                                            habilitado = !procesando && !exito,
                                            puedeRestar = puedeRestar,
                                            puedeSumar = puedeSumar,
                                            onMenos = { captura = captura.ajustar(indice, -1.0) },
                                            onMas = { captura = captura.ajustar(indice, 1.0) },
                                            onValorTexto = { texto ->
                                                captura = captura.conCantidad(indice, texto.toDoubleOrNull() ?: 0.0)
                                                    .limitarA(retenidas)
                                            },
                                            etiquetaUnidad = "$etiquetaPlural a resolver",
                                            colorAcento = colorAcento,
                                            botonesRapidos = {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    if (retenidas >= 2.0) {
                                                        val mitad = kotlin.math.floor(retenidas / 2.0)
                                                        PillRapidaAccionLote(
                                                            texto = "Mitad (${mitad.toInt()})",
                                                            habilitado = !procesando && !exito,
                                                            onClick = {
                                                                captura = CapturaPresentaciones.de(lenguaje, retenidas, incluirSoloConteo = false)
                                                                    .conCantidad(indice, mitad)
                                                                    .limitarA(retenidas)
                                                            }
                                                        )
                                                    }
                                                    PillRapidaAccionLote(
                                                        texto = "Resolver todo",
                                                        icono = FeatherIcons.Check,
                                                        habilitado = !procesando && !exito,
                                                        onClick = {
                                                            captura = CapturaPresentaciones.de(lenguaje, retenidas, incluirSoloConteo = false)
                                                                .capturarTodo()
                                                        }
                                                    )
                                                }
                                            }
                                        )

                                        if (totalPasos > 2) {
                                            BotonPastilla(
                                                texto = "Continuar al paso 3",
                                                icono = FeatherIcons.ArrowRight,
                                                colorFondo = colorAcento,
                                                habilitado = captura.hayCaptura && !captura.excedeMaximo && !procesando && !exito,
                                                onClick = { pasoActual = 3 },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .bounceClick()
                                            )
                                        }
                                    }
                                }

                                3 -> {
                                    val chipsMotivos = if (opcion == OpcionResolucionRetencion.DEVOLVER_PROVEEDOR) {
                                        ReglasResolucionRetencion.motivosDevolucion
                                    } else {
                                        ReglasResolucionRetencion.motivosBaja
                                    }
                                    val cardsMotivos = chipsMotivos.map { texto ->
                                        MotivoAccionCardItem(
                                            id = texto,
                                            titulo = texto,
                                            icono = FeatherIcons.Check
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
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
                                                    .clickable(enabled = !procesando && !exito) { pasoActual = 2 }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = FeatherIcons.ArrowLeft,
                                                        contentDescription = "Paso anterior",
                                                        tint = EstiloApple.textoSecundario,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "¿Por qué motivo?",
                                                style = EstiloApple.tituloSeccion.copy(
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = EstiloApple.textoTitulo
                                            )
                                        }
                                        Text(
                                            text = "Toca una opción para continuar:",
                                            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                            color = EstiloApple.textoSecundario
                                        )

                                        GridMotivosAccionLote(
                                            motivos = cardsMotivos,
                                            seleccionadoId = motivo,
                                            colorAcento = colorAcento,
                                            habilitado = !procesando && !exito,
                                            onSeleccionar = { card ->
                                                motivo = card.id
                                                if (requiereGuia) {
                                                    pasoActual = 4
                                                }
                                            }
                                        )
                                    }
                                }

                                4 -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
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
                                                    .clickable(enabled = !procesando && !exito) { pasoActual = 3 }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = FeatherIcons.ArrowLeft,
                                                        contentDescription = "Paso anterior",
                                                        tint = EstiloApple.textoSecundario,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "¿Cómo te responderá el proveedor?",
                                                style = EstiloApple.tituloSeccion.copy(
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = EstiloApple.textoTitulo
                                            )
                                        }
                                        Text(
                                            text = "Elige cómo se cerrará este reclamo cuando llegue su respuesta:",
                                            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                            color = EstiloApple.textoSecundario
                                        )

                                        OpcionesVerticalesConBloqueo(
                                            items = cardsCompensacion,
                                            seleccionadoId = compensacion?.name.orEmpty(),
                                            colorAcento = colorAcento,
                                            estaHabilitado = { card ->
                                                when (card.id) {
                                                    CompensacionProveedor.NOTA_CREDITO.name ->
                                                        tieneProveedorReal && tieneFacturaFormal && tieneCostoValido
                                                    CompensacionProveedor.REEMBOLSO.name ->
                                                        tieneProveedorReal && tieneCostoValido
                                                    else -> tieneProveedorReal
                                                }
                                            },
                                            habilitadoGeneral = !procesando && !exito,
                                            onSeleccionar = { card ->
                                                when (card.id) {
                                                    CompensacionProveedor.NOTA_CREDITO.name -> {
                                                        if (!tieneProveedorReal) {
                                                            mensajeBloqueoFlotante = "No disponible: este lote no tiene un proveedor registrado."
                                                            return@OpcionesVerticalesConBloqueo
                                                        }
                                                        if (!tieneFacturaFormal) {
                                                            mensajeBloqueoFlotante = "Nota de crédito deshabilitada: este lote ingresó sin factura de compra (${lote.nroFactura.ifBlank { "sin factura" }}). Elige Reposición o Reembolso."
                                                            return@OpcionesVerticalesConBloqueo
                                                        }
                                                        if (!tieneCostoValido) {
                                                            mensajeBloqueoFlotante = "Nota de crédito deshabilitada: el lote no tiene costo de compra registrado para descontar."
                                                            return@OpcionesVerticalesConBloqueo
                                                        }
                                                    }
                                                    CompensacionProveedor.REEMBOLSO.name -> {
                                                        if (!tieneCostoValido) {
                                                            mensajeBloqueoFlotante = "Reembolso deshabilitado: el lote no tiene costo unitario registrado."
                                                            return@OpcionesVerticalesConBloqueo
                                                        }
                                                    }
                                                }
                                                mensajeBloqueoFlotante = null
                                                compensacion = CompensacionProveedor.entries
                                                    .firstOrNull { it.name == card.id }
                                            }
                                        )

                                        if (compensacion == CompensacionProveedor.NOTA_CREDITO) {
                                            com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorSegmentadoApple(
                                                opciones = listOf(
                                                    "DESPUES" to "Llega después",
                                                    "AHORA" to "Ya la tengo"
                                                ),
                                                seleccionado = if (yaTieneNotaCredito) "AHORA" else "DESPUES",
                                                onSeleccionar = { modoNota ->
                                                    yaTieneNotaCredito = (modoNota == "AHORA")
                                                    if (!yaTieneNotaCredito) notaCreditoNumero = ""
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            if (yaTieneNotaCredito) {
                                                CampoInsetApple(
                                                    valor = notaCreditoNumero,
                                                    onValorChange = { notaCreditoNumero = it },
                                                    placeholder = "N° de Nota de Crédito (ej. NC01-00123)"
                                                )
                                            } else {
                                                Text(
                                                    text = "Se abrirá un reclamo pendiente; cuando llegue la Nota de Crédito la registras en Reclamos al proveedor.",
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                                    color = EstiloApple.textoSecundario
                                                )
                                            }
                                        }

                                        CampoInsetApple(
                                            valor = guia,
                                            onValorChange = { guia = it },
                                            placeholder = "N° de guía de remisión (opcional · ej. G001-00421)"
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                panelDerecho = { modCol ->
                    TarjetaAccionLoteApple(modifier = modCol) {
                        Text(
                            text = if (esRetiroSanitario) "Impacto en lote retirado" else "Impacto en cuarentena",
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.textoTitulo
                        )

                        val (retValor, retUnidad) = FormatoCantidadInventario.formatearResumenVisual(retenidas, producto)
                        val (restValor, restUnidad) = FormatoCantidadInventario.formatearResumenVisual(restanteRetenido, producto)
                        CajaComparacionLoteApple(
                            izqEtiqueta = if (esRetiroSanitario) "En lote retirado" else "Retenidas ahora",
                            izqValor = retValor,
                            izqUnidad = retUnidad,
                            derEtiqueta = if (esRetiroSanitario) "Quedarán en lote" else "Quedarán ret.",
                            derValor = restValor,
                            derUnidad = restUnidad,
                            colorDerecho = if (restanteRetenido <= 0.001) colorAcento else EstiloApple.textoTitulo
                        )

                        val fraccionResueltaAnim by animateFloatAsState(
                            targetValue = if (retenidas > 0.0001) {
                                (captura.totalCajas / retenidas).toFloat().coerceIn(0f, 1f)
                            } else 0f,
                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                            label = "barraResolucion"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .background(
                                    EstiloApple.ambar.copy(alpha = 0.22f),
                                    RoundedCornerShape(999.dp)
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraccionResueltaAnim)
                                    .fillMaxHeight()
                                    .align(Alignment.CenterEnd)
                                    .background(colorAcento, RoundedCornerShape(999.dp))
                            )
                        }

                        Surface(
                            color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                FilaResumenAccionLote(
                                    etiqueta = "Decisión",
                                    valor = opcion?.let { tituloCortoOpcion(it) } ?: "Sin elegir",
                                    colorValor = if (opcion == null) EstiloApple.textoMuted else EstiloApple.textoTitulo
                                )
                                HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                                FilaResumenAccionLote(
                                    etiqueta = "Cantidad",
                                    valor = if (captura.hayCaptura) captura.textoCaptura() else "0 $etiquetaPlural"
                                )
                                if (requiereMotivo) {
                                    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                                    FilaResumenAccionLote(
                                        etiqueta = "Motivo",
                                        valor = motivo.ifBlank { "Sin elegir" },
                                        colorValor = if (motivo.isBlank()) EstiloApple.textoMuted else EstiloApple.textoTitulo
                                    )
                                }
                                if (requiereGuia) {
                                    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                                    FilaResumenAccionLote(
                                        etiqueta = "Acuerdo",
                                        valor = when (compensacion) {
                                            CompensacionProveedor.NOTA_CREDITO -> "Nota de crédito"
                                            CompensacionProveedor.CANJE -> "Reposición"
                                            CompensacionProveedor.REEMBOLSO -> "Reembolso"
                                            CompensacionProveedor.SIN_COMPENSACION -> "Sin compensación"
                                            null -> "Sin elegir"
                                        },
                                        colorValor = if (compensacion == null) EstiloApple.textoMuted else EstiloApple.textoTitulo
                                    )
                                }
                            }
                        }

                        if (error != null) {
                            BannerAlertaAccionLote(
                                icono = FeatherIcons.AlertCircle,
                                texto = error,
                                color = EstiloApple.rojo
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f, fill = true))

                        val etiquetaBoton = when {
                            procesando -> "Aplicando…"
                            opcion == null -> "Elige una decisión"
                            requiereMotivo && motivo.isBlank() -> "Elige el motivo"
                            requiereGuia && compensacion == null -> "Elige nota, reposición o reembolso"
                            faltaNotaCreditoInmediata -> "Escribe el N° de Nota de Crédito"
                            opcion == OpcionResolucionRetencion.LIBERAR -> "Volver ${captura.textoCaptura()} a venta"
                            opcion == OpcionResolucionRetencion.DEVOLVER_PROVEEDOR ||
                                opcion == OpcionResolucionRetencion.DEVOLVER_LABORATORIO -> "Devolver ${captura.textoCaptura()}"
                            else -> "Dar de baja ${captura.textoCaptura()}"
                        }
                        BotonPastilla(
                            texto = etiquetaBoton,
                            icono = when (opcion) {
                                OpcionResolucionRetencion.LIBERAR -> FeatherIcons.Unlock
                                OpcionResolucionRetencion.DEVOLVER_PROVEEDOR,
                                OpcionResolucionRetencion.DEVOLVER_LABORATORIO -> FeatherIcons.Truck
                                else -> FeatherIcons.Trash2
                            },
                            colorFondo = colorAcento,
                            habilitado = puedeConfirmar,
                            cargando = procesando,
                            onClick = {
                                val opElegida = opcion ?: return@BotonPastilla
                                val compFinal = compensacion ?: CompensacionProveedor.NOTA_CREDITO
                                val notaFinal = if (compFinal == CompensacionProveedor.NOTA_CREDITO && yaTieneNotaCredito) {
                                    notaCreditoNumero.trim()
                                } else {
                                    ""
                                }
                                opcionCompletada = opElegida
                                onResolver(opElegida, captura.totalCajas, guia, notaFinal, motivo, compFinal)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick()
                        )
                    }
                }
            )
        }

        val tipoAnim = when (opcionCompletada ?: opcion) {
            OpcionResolucionRetencion.LIBERAR -> TipoAnimacionAccionLote.RESOLVER_LIBERAR
            OpcionResolucionRetencion.DEVOLVER_PROVEEDOR,
            OpcionResolucionRetencion.DEVOLVER_LABORATORIO -> {
                if (compensacion == CompensacionProveedor.REEMBOLSO) {
                    TipoAnimacionAccionLote.ENVIO_REEMBOLSO
                } else {
                    TipoAnimacionAccionLote.RESOLVER_PROVEEDOR
                }
            }
            else -> TipoAnimacionAccionLote.RESOLVER_BAJA
        }
        // Mensaje flotante explicando el porqué cuando toca una opción inhabilitada
        AnimatedVisibility(
            visible = mensajeBloqueoFlotante != null && !exito,
            enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            mensajeBloqueoFlotante?.let { msg ->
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

        OverlayExitoAccionLote(
            visible = exito,
            tipo = tipoAnim,
            detalle = if (captura.hayCaptura) {
                "${captura.textoCaptura()} · ${tipoAnim.subtituloDefault}"
            } else {
                tipoAnim.subtituloDefault
            },
            modifier = Modifier.matchParentSize(),
            onAnimacionTerminada = onAnimacionExitoTerminada
        )
    }
}

/**
 * Decisiones en filas completas de ancho total: en el panel angosto una
 * grilla de 3 columnas cortaba los títulos («Volver a l…»). Cada opción es
 * una fila legible con su check al elegirla; las deshabilitadas se muestran
 * atenuadas con explicación flotante al tocarlas.
 */
@Composable
private fun OpcionesVerticalesConBloqueo(
    items: List<MotivoAccionCardItem>,
    seleccionadoId: String,
    colorAcento: Color,
    estaHabilitado: (MotivoAccionCardItem) -> Boolean,
    habilitadoGeneral: Boolean,
    onSeleccionar: (MotivoAccionCardItem) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { item ->
            val seleccionado = item.id == seleccionadoId
            val opcionHabilitada = estaHabilitado(item)
            Surface(
                color = when {
                    seleccionado && opcionHabilitada -> colorAcento.copy(alpha = 0.10f)
                    !opcionHabilitada -> EstiloApple.fondoPista.copy(alpha = 0.55f)
                    else -> EstiloApple.fondoPista
                },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (seleccionado && opcionHabilitada) 1.5.dp else 0.5.dp,
                    color = if (seleccionado && opcionHabilitada) colorAcento else EstiloApple.bordeTarjeta
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (opcionHabilitada) 1f else 0.52f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = habilitadoGeneral) { onSeleccionar(item) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                if (seleccionado && opcionHabilitada) colorAcento.copy(alpha = 0.14f)
                                else EstiloApple.fondoTarjeta
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icono,
                            contentDescription = null,
                            tint = if (seleccionado && opcionHabilitada) colorAcento else EstiloApple.textoSecundario,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.titulo,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 14.5.sp,
                                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        item.subtitulo?.let { sub ->
                            Text(
                                text = sub,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = EstiloApple.textoSecundario,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (seleccionado && opcionHabilitada) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = FeatherIcons.Check,
                            contentDescription = null,
                            tint = colorAcento,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun tituloCortoOpcion(op: OpcionResolucionRetencion): String = when (op) {
    OpcionResolucionRetencion.LIBERAR -> "Volver a la venta"
    OpcionResolucionRetencion.DEVOLVER_PROVEEDOR -> "Devolver al proveedor"
    OpcionResolucionRetencion.DAR_DE_BAJA -> "Dar de baja"
    OpcionResolucionRetencion.DEVOLVER_LABORATORIO -> "Devolver al laboratorio"
    OpcionResolucionRetencion.DESCARTAR_MUESTRA -> "Descartar muestra"
}

private fun subtituloOpcion(op: OpcionResolucionRetencion): String = when (op) {
    OpcionResolucionRetencion.LIBERAR -> "Están bien, regresan a caja"
    OpcionResolucionRetencion.DEVOLVER_PROVEEDOR -> "Salen con guía y reclamo"
    OpcionResolucionRetencion.DAR_DE_BAJA -> "Merma con su costo real"
    OpcionResolucionRetencion.DEVOLVER_LABORATORIO -> "Retorno al laboratorio"
    OpcionResolucionRetencion.DESCARTAR_MUESTRA -> "Baja de muestra médica"
}
