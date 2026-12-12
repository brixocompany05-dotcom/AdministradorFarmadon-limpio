package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BadgePillAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BannerAlertaAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CajaComparacionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EscenarioAccionLote6436
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaResumenAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PillRapidaAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.StepperCantidadLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaAccionLoteApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.Check
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.RefreshCw
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AccionAjusteConteo
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AjusteConteoRegla
import com.app.administradorfarmadon.inventario.compartido.logica.CapturaPresentaciones
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.OverlayExitoAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote

/**
 * Panel flotante para cuadrar el conteo del estante contra el sistema (R25).
 *
 * La persona no elige una sola unidad ni convierte mentalmente: escribe lo que
 * ve, "1 caja + 9 tabletas", y el panel calcula la diferencia. Un solo botón
 * dice exactamente lo que va a pasar ("Descontar 1 tableta").
 *
 * Reglas que protege:
 * - La diferencia se calcula sobre el disponible real del lote; la cuarentena
 *   se cuenta aparte y se avisa.
 * - Si el conteo coincide, no hay nada que guardar: el botón se apaga.
 * - Solo quien puede operar inventario ajusta; el permiso se verifica antes.
 *
 * @param producto Ficha viva del producto.
 * @param loteInicial Lote que la persona estaba mirando en la tabla de lotes.
 * @param procesando Verdadero mientras hay un guardado en vuelo.
 * @param mensajeError Causa real del último fallo de guardado.
 * @param reintentoDisponible Verdadero si reintentar con la misma identidad es seguro.
 * @param errorRequiereReabrir Verdadero si el fallo se resuelve cerrando el registro.
 * @param puedeAjustar Verdadero si el rol puede operar inventario.
 * @param onRegistrarEntrada Registra el sobrante con la puerta canónica de entrada.
 * @param onRegistrarSalida Registra el faltante con la puerta canónica de salida.
 * @param onReintentar Repite el último intento con su misma identidad.
 * @param onCorregir Limpia el error para cambiar los datos.
 * @param onCerrarRegistro Vuelve a la ficha.
 * @param modifier Modificador del panel.
 */
@Composable
fun PanelAjustarStock(
    producto: MoldeProductos,
    procesando: Boolean,
    mensajeError: String?,
    reintentoDisponible: Boolean,
    errorRequiereReabrir: Boolean,
    puedeAjustar: Boolean,
    onRegistrarEntrada: (lote: String, vencimiento: String, cantidad: Double, tipo: String, motivo: String, costo: Double) -> Unit,
    onRegistrarSalida: (lote: String, cantidad: Double, tipo: String, motivo: String) -> Unit,
    onReintentar: () -> Unit,
    onCorregir: () -> Unit,
    onCerrarRegistro: () -> Unit,
    loteInicial: LoteProducto? = null,
    exito: Boolean = false,
    embebido: Boolean = false,
    modifier: Modifier = Modifier
) {
    // Ajuste por cada lote en contexto (BRIXO): el lote llega del inspector
    // donde la persona ya está; no hay selector global que cambiar de lote.
    val loteSeleccionado = remember(producto.lotes, loteInicial) {
        val clave = loteInicial?.claveIdentidad
        if (clave != null) {
            producto.lotes.values.firstOrNull { it.claveIdentidad == clave } ?: loteInicial
        } else {
            null
        }
    }

    val lenguaje = remember(producto) { LenguajeProducto(producto) }
    // En un envase de contenido continuo (botella, frasco, tubo, pote, gotero),
    // una unidad abierta es una fracción real del contenido. Se escribe sobre
    // el envase (2.5), nunca sobre una fila "ml" que parecería una presentación
    // suelta que el producto no tiene.
    val permiteFraccionEnvase = lenguaje.admiteFraccionDeEnvase

    val sistema = loteSeleccionado?.cantidad ?: 0.0
    val cuarentena = loteSeleccionado?.cantidadBloqueada ?: 0.0

    // El sistema se reparte en las presentaciones REALES del producto (caja,
    // blíster, tableta) y desde ahí se corrige. No se limita al sistema: un
    // conteo puede encontrar más unidades de las registradas.
    var captura by remember(loteInicial?.claveIdentidad) {
        mutableStateOf(
            CapturaPresentaciones.de(lenguaje)
                .precargar(loteSeleccionado?.cantidad ?: 0.0)
        )
    }
    val contadas = captura.totalCajas

    val decision = AjusteConteoRegla.diferencia(contadas, sistema)
    val accion = decision?.accion ?: AccionAjusteConteo.CUADRA

    val diasDelLote = loteSeleccionado?.let { FechaVencimientoHelper.diasHastaVencer(it.vencimiento) }
    val loteVencido = diasDelLote != null && diasDelLote <= 0
    val fechaDelLoteIlegible = loteSeleccionado != null && diasDelLote == null
    val ingresoBloqueado = accion == AccionAjusteConteo.INGRESAR &&
        loteSeleccionado != null && (loteVencido || fechaDelLoteIlegible)

    val hayDiferencia = accion != AccionAjusteConteo.CUADRA
    val puedeGuardar = loteSeleccionado != null && decision != null && hayDiferencia &&
        puedeAjustar && !procesando && !exito && !ingresoBloqueado

    val hayCambiosPendientes = kotlin.math.abs(contadas - sistema) > 0.0001

    var pedirConfirmacion by remember { mutableStateOf(false) }
    var exitoConfirmado by remember { mutableStateOf(false) }
    val cerrarPanel: () -> Unit = {
        when {
            procesando || exito -> Unit
            hayCambiosPendientes -> pedirConfirmacion = true
            else -> onCerrarRegistro()
        }
    }
    LaunchedEffect(exito, embebido) {
        if (exito) {
            exitoConfirmado = true
            if (!embebido) {
                kotlinx.coroutines.delay(1200)
                exitoConfirmado = false
                onCerrarRegistro()
            }
        } else if (exitoConfirmado && !procesando) {
            exitoConfirmado = false
            onCerrarRegistro()
        }
    }

    val ejecutarAjuste: () -> Unit = {
        val lote = loteSeleccionado
        val decidido = decision
        if (lote != null && decidido != null && puedeGuardar && !procesando) {
            val motivo = "Ajuste por conteo físico (sistema ${FormatoCantidadInventario.formatear(sistema, producto)}, " +
                "contado ${FormatoCantidadInventario.formatear(contadas, producto)})"
            when (decidido.accion) {
                AccionAjusteConteo.INGRESAR -> onRegistrarEntrada(
                    lote.numero.trim().uppercase(),
                    lote.vencimiento,
                    redondearCantidad(decidido.sobrante),
                    "SOBRANTE",
                    motivo,
                    0.0
                )
                AccionAjusteConteo.DESCONTAR -> onRegistrarSalida(
                    lote.numero.trim().uppercase(),
                    redondearCantidad(decidido.faltante),
                    "ERROR_INVENTARIO",
                    motivo
                )
                AccionAjusteConteo.CUADRA -> Unit
            }
        }
    }

    val tituloDiferencia: String
    val colorDiferencia: Color
    when {
        ingresoBloqueado -> {
            tituloDiferencia = if (loteVencido) "Lote vencido · solo descuento" else "Sin fecha · solo descuento"
            colorDiferencia = EstiloApple.ambar
        }
        !puedeAjustar -> {
            tituloDiferencia = "Solo lectura"
            colorDiferencia = FDColors.TextSecondary
        }
        loteSeleccionado == null -> {
            tituloDiferencia = "Elige un lote"
            colorDiferencia = FDColors.TextSecondary
        }
        accion == AccionAjusteConteo.CUADRA -> {
            tituloDiferencia = "Cuadra"
            colorDiferencia = EstiloApple.verde
        }
        accion == AccionAjusteConteo.INGRESAR -> {
            val textoCant = FormatoCantidadInventario.formatear(decision?.sobrante ?: 0.0, producto)
            tituloDiferencia = "+ $textoCant"
            colorDiferencia = EstiloApple.verde
        }
        else -> {
            val textoCant = FormatoCantidadInventario.formatear(decision?.faltante ?: 0.0, producto)
            tituloDiferencia = "− $textoCant"
            colorDiferencia = EstiloApple.rojo
        }
    }

    val etiquetaAccion = when {
        procesando -> "Guardando…"
        accion == AccionAjusteConteo.CUADRA -> "Listo"
        accion == AccionAjusteConteo.INGRESAR ->
            "Ingresar ${FormatoCantidadInventario.formatear(decision?.sobrante ?: 0.0, producto)}"
        else ->
            "Descontar ${FormatoCantidadInventario.formatear(decision?.faltante ?: 0.0, producto)}"
    }
    val accionBoton: () -> Unit = if (accion == AccionAjusteConteo.CUADRA) cerrarPanel else ejecutarAjuste
    val botonHabilitado = if (accion == AccionAjusteConteo.CUADRA) {
        !procesando && !exito && loteSeleccionado != null
    } else {
        puedeGuardar
    }

    /**
     * Contenido del ajuste sin depender del diálogo. En modo embebido vive
     * dentro del inspector del lote: la persona no pierde de vista la tabla ni
     * la ficha, y la cabecera la pone el inspector con su botón volver.
     */
    val cuerpoPanel: @Composable () -> Unit = {
        // Misma hoja Apple que Inventario: radio 16 + pelo fino, sin sombra dura.
        Surface(
            modifier = if (embebido) {
                modifier.fillMaxSize()
            } else {
                modifier
                    .widthIn(max = 880.dp)
                    .fillMaxWidth(0.94f)
                    .heightIn(max = 720.dp)
            },
            shape = if (embebido) RoundedCornerShape(0.dp) else RoundedCornerShape(EstiloApple.radioTarjeta),
            color = EstiloApple.fondoTarjeta,
            border = if (embebido) null else BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 0.dp
        ) {
            Box(modifier = if (embebido) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (embebido) Modifier.fillMaxHeight() else Modifier)
                ) {
            if (!embebido) {
            // ── CABECERA ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 14.dp, top = 18.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.acento.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ajustar stock",
                        style = EstiloApple.tituloSeccion.copy(fontSize = 20.sp),
                        color = FDColors.TextPrimary
                    )
                    val detalleLote = buildString {
                        append(producto.nombre)
                        loteSeleccionado?.let {
                            append(" · Lote ${it.numero}")
                            if (it.vencimiento.isNotBlank()) append(" · vence ${it.vencimiento}")
                        }
                    }
                    Text(
                        text = detalleLote,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .clickable(enabled = !procesando) { cerrarPanel() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            SeparadorFino()
            } else {
                CabeceraEmbebidaPanelStock(
                    titulo = "Ajustar conteo",
                    subtitulo = buildString {
                        append(producto.nombre)
                        loteSeleccionado?.let {
                            append(" · Lote ${it.numero}")
                            if (it.vencimiento.isNotBlank()) append(" · vence ${it.vencimiento}")
                        }
                    },
                    procesando = procesando || exito,
                    onVolver = cerrarPanel
                )
                SeparadorFino()
            }

            // ── CUERPO ──
            Column(
                modifier = Modifier
                    .weight(1f, fill = embebido)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CONTEO FÍSICO",
                        style = EstiloApple.tituloGrupo,
                        color = EstiloApple.grisGrupo
                    )
                    if (permiteFraccionEnvase) {
                        Text(
                            text = "Admite fracción (ej. 2.5)",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = FDColors.TextTertiary
                        )
                    }
                }

                TarjetaGrupo {
                    captura.filas.forEachIndexed { indice, fila ->
                        if (indice > 0) SeparadorFino()
                        FilaCantidadCompacta(
                            fila = fila,
                            valorTexto = captura.textoValor(indice),
                            habilitado = !procesando,
                            onValor = { captura = captura.conCantidad(indice, it) },
                            onMenos = { captura = captura.ajustar(indice, -1.0) },
                            onMas = { captura = captura.ajustar(indice, 1.0) }
                        )
                    }
                }

                // Balance visual: Sistema vs Contado + píldora de diferencia sin prosa
                val proporcionBalance = when {
                    sistema <= 0.0001 && contadas <= 0.0001 -> 1f
                    sistema <= 0.0001 -> 1f
                    else -> (contadas / sistema).toFloat().coerceIn(0f, 1f)
                }
                val progresoAnimado by animateFloatAsState(
                    targetValue = proporcionBalance,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    label = "balanceConteo"
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoPista.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Sistema",
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                    color = FDColors.TextTertiary
                                )
                                Text(
                                    text = FormatoCantidadInventario.formatear(sistema, producto),
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = FDColors.TextSecondary
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Contado",
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                    color = FDColors.TextTertiary
                                )
                                Text(
                                    text = FormatoCantidadInventario.formatear(contadas, producto),
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = FDColors.TextPrimary
                                )
                            }

                            Surface(
                                color = colorDiferencia.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = tituloDiferencia,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colorDiferencia,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(EstiloApple.fondoPista)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(progresoAnimado)
                                    .clip(RoundedCornerShape(50))
                                    .background(colorDiferencia)
                            )
                        }

                        if (cuarentena > 0.001) {
                            Text(
                                text = "Cuarentena: ${FormatoCantidadInventario.formatear(cuarentena, producto)}",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                    }
                }

                mensajeError?.let { err ->
                    AvisoErrorAjuste(
                        mensaje = err,
                        reintentoDisponible = reintentoDisponible,
                        errorRequiereReabrir = errorRequiereReabrir,
                        puedeElegirOtroLote = false,
                        procesando = procesando,
                        onReintentar = onReintentar,
                        onCorregir = onCorregir,
                        onElegirOtroLote = { onCorregir() },
                        onCerrar = onCerrarRegistro
                    )
                }
            }

            SeparadorFino()

            // ── PIE ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Cancelar",
                    style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
                    color = if (procesando) FDColors.TextTertiary else FDColors.TextSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !procesando) { cerrarPanel() }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
                Spacer(modifier = Modifier.weight(1f))
                BotonPastilla(
                    texto = etiquetaAccion,
                    onClick = accionBoton,
                    principal = true,
                    habilitado = botonHabilitado,
                    cargando = procesando,
                    modifier = Modifier.widthIn(min = 220.dp)
                )
            }
        }

                if (exito) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(EstiloApple.fondoTarjeta.copy(alpha = 0.98f))
                            .pointerInput(Unit) { detectTapGestures { } },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = EstiloApple.verde,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Ajuste guardado",
                                style = EstiloApple.tituloSeccion.copy(fontSize = 20.sp),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "El stock y el Kardex ya están actualizados.",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (embebido) {
        var indicePresentacion by remember(loteInicial?.claveIdentidad) { mutableStateOf(0) }
        val indice = indicePresentacion.coerceIn(0, (captura.filas.size - 1).coerceAtLeast(0))
        val filaActual = captura.filas.getOrNull(indice)
        val cantActual = filaActual?.let { captura.textoValor(indice).toDoubleOrNull() } ?: 0.0
        val etiquetaSingular = filaActual?.etiqueta ?: lenguaje.empaqueMaster.ifBlank { "unidad" }
        val etiquetaPlural = FormatoCantidadInventario.pluralizarUnidad(etiquetaSingular)
        val subtituloLote = buildString {
            append(producto.nombre)
            append(" · Lote ")
            append(loteSeleccionado?.numero?.ifBlank { "sin número" } ?: "sin número")
        }
        val estadoLoteResumen = buildString {
            when {
                loteSeleccionado == null -> append("Sin lote")
                loteVencido -> append("Vencido")
                else -> append("Vigente")
            }
            loteSeleccionado?.vencimiento?.takeIf { it.isNotBlank() }?.let {
                append(" · ")
                append(it)
            }
        }

        Box(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                CabeceraAccionLoteApple(
                    titulo = "Ajustar conteo",
                    subtitulo = subtituloLote,
                    procesando = procesando,
                    tutorialId = "lote_ajustar_conteo",
                    onVolver = cerrarPanel
                )

                EscenarioAccionLote6436(
                    modifier = Modifier.weight(1f),
                    panelIzquierdo = { modCol ->
                        TarjetaAccionLoteApple(modifier = modCol) {
                            StepperCantidadLoteApple(
                                titulo = "Conteo físico",
                                subtitulo = "Ingresa la cantidad real contada en el estante",
                                etiquetaBadge = etiquetaSingular,
                                captura = captura,
                                indiceSeleccionado = indice,
                                onSeleccionarPresentacion = { indicePresentacion = it },
                                habilitado = !procesando && puedeAjustar && loteSeleccionado != null,
                                puedeRestar = cantActual > 0.0001,
                                puedeSumar = true,
                                onMenos = { captura = captura.ajustar(indice, -1.0) },
                                onMas = { captura = captura.ajustar(indice, 1.0) },
                                onValorTexto = { texto ->
                                    captura = captura.conCantidad(indice, texto.toDoubleOrNull() ?: 0.0)
                                },
                                etiquetaUnidad = "$etiquetaPlural contadas",
                                colorAcento = EstiloApple.acento,
                                botonesRapidos = {
                                    PillRapidaAccionLote(
                                        texto = "+1",
                                        habilitado = !procesando && puedeAjustar,
                                        onClick = { captura = captura.ajustar(indice, 1.0) }
                                    )
                                    PillRapidaAccionLote(
                                        texto = "+5",
                                        habilitado = !procesando && puedeAjustar,
                                        onClick = { captura = captura.ajustar(indice, 5.0) }
                                    )
                                    PillRapidaAccionLote(
                                        texto = "+10",
                                        habilitado = !procesando && puedeAjustar,
                                        onClick = { captura = captura.ajustar(indice, 10.0) }
                                    )
                                    PillRapidaAccionLote(
                                        texto = "Igualar al sistema",
                                        icono = FeatherIcons.RefreshCw,
                                        habilitado = !procesando && loteSeleccionado != null,
                                        onClick = {
                                            captura = CapturaPresentaciones.de(lenguaje).precargar(sistema)
                                        }
                                    )
                                }
                            )
                        }
                    },
                    panelDerecho = { modCol ->
                        TarjetaAccionLoteApple(modifier = modCol) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Resumen del ajuste",
                                    style = EstiloApple.tituloSeccion.copy(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EstiloApple.textoTitulo
                                )
                                BadgePillAccionLote(
                                    texto = tituloDiferencia,
                                    color = colorDiferencia
                                )
                            }

                            val (sistemaValor, sistemaUnidad) = FormatoCantidadInventario.formatearResumenVisual(sistema, producto)
                            val (contadoValor, contadoUnidad) = FormatoCantidadInventario.formatearResumenVisual(contadas, producto)
                            CajaComparacionLoteApple(
                                izqEtiqueta = "Sistema",
                                izqValor = sistemaValor,
                                izqUnidad = sistemaUnidad,
                                derEtiqueta = "Contado",
                                derValor = contadoValor,
                                derUnidad = contadoUnidad,
                                colorDerecho = if (hayDiferencia) colorDiferencia else EstiloApple.textoTitulo
                            )

                            val proporcionBalance = when {
                                sistema <= 0.0001 && contadas <= 0.0001 -> 1f
                                sistema <= 0.0001 -> 1f
                                else -> (contadas / sistema).toFloat().coerceIn(0f, 1f)
                            }
                            val progresoAnimado by animateFloatAsState(
                                targetValue = proporcionBalance,
                                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                                label = "balanceConteoEmbebido"
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progresoAnimado)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(colorDiferencia)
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
                                        etiqueta = "Presentación",
                                        valor = etiquetaSingular
                                    )
                                    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                                    FilaResumenAccionLote(
                                        etiqueta = "Estado del lote",
                                        valor = estadoLoteResumen
                                    )
                                }
                            }

                            if (ingresoBloqueado) {
                                BannerAlertaAccionLote(
                                    icono = FeatherIcons.AlertCircle,
                                    texto = if (loteVencido) {
                                        "Este lote está vencido: solo permite descontar faltantes."
                                    } else {
                                        "Sin fecha de vencimiento legible: solo permite descontar faltantes."
                                    },
                                    color = EstiloApple.ambar
                                )
                            }

                            mensajeError?.let { err ->
                                AvisoErrorAjuste(
                                    mensaje = err,
                                    reintentoDisponible = reintentoDisponible,
                                    errorRequiereReabrir = errorRequiereReabrir,
                                    puedeElegirOtroLote = false,
                                    procesando = procesando,
                                    onReintentar = onReintentar,
                                    onCorregir = onCorregir,
                                    onElegirOtroLote = { onCorregir() },
                                    onCerrar = onCerrarRegistro
                                )
                            }

                            Spacer(modifier = Modifier.weight(1f, fill = true))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BotonPastilla(
                                    texto = "Cancelar",
                                    onClick = cerrarPanel,
                                    habilitado = !procesando,
                                    modifier = Modifier.weight(0.4f)
                                )
                                BotonPastilla(
                                    texto = if (accion == AccionAjusteConteo.CUADRA) "Listo" else if (procesando) "Guardando…" else "Guardar conteo",
                                    icono = FeatherIcons.Check,
                                    onClick = accionBoton,
                                    principal = true,
                                    habilitado = botonHabilitado,
                                    cargando = procesando,
                                    modifier = Modifier
                                        .weight(0.6f)
                                        .bounceClick()
                                )
                            }
                        }
                    }
                )
            }

            OverlayExitoAccionLote(
                visible = exito,
                tipo = TipoAnimacionAccionLote.AJUSTAR_CONTEO,
                detalle = "Conteo sincronizado (${FormatoCantidadInventario.formatear(contadas, producto)})",
                modifier = Modifier.matchParentSize(),
                onAnimacionTerminada = onCerrarRegistro
            )
        }
    } else {
        Dialog(
            onDismissRequest = { if (!procesando && !exito) cerrarPanel() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnClickOutside = false
            )
        ) {
            ContenedorVentanaConTecladoViora {
                cuerpoPanel()
            }
        }
    }

    if (pedirConfirmacion) {
        DialogoAccionApple(
            icono = Icons.Outlined.RemoveCircleOutline,
            colorIcono = EstiloApple.ambar,
            titulo = "¿Descartar cambios?",
            mensaje = "Se perderá el conteo editado.",
            onCerrar = { pedirConfirmacion = false },
            textoPrincipal = "Seguir editando",
            onPrincipal = { pedirConfirmacion = false },
            textoSecundario = "Descartar",
            onSecundario = {
                pedirConfirmacion = false
                onCerrarRegistro()
            },
            colorSecundario = EstiloApple.rojo
        )
    }
}

/**
 * Redondea una cantidad a cuatro decimales para que el Kardex no guarde
 * ruido binario (0.10000000000000009 en vez de 0.1).
 *
 * @param valor Cantidad en cajas del envase maestro.
 * @return Cantidad limpia.
 */
private fun redondearCantidad(valor: Double): Double =
    kotlin.math.round(valor * 10000.0) / 10000.0

private fun formatearNumAjuste(valor: Double): String {
    val redondeado = kotlin.math.round(valor)
    return if (kotlin.math.abs(valor - redondeado) < 0.001) {
        redondeado.toInt().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')
    }
}
