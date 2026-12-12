package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.logica.CapturaPresentaciones
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BadgePillAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BannerAlertaAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CajaComparacionLoteApple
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
import compose.icons.feathericons.Bookmark
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Lock
import compose.icons.feathericons.Package
import compose.icons.feathericons.Shield

private val MOTIVOS_RETENCION_CARDS = listOf(
    MotivoAccionCardItem("Control de calidad", "Control de calidad", FeatherIcons.CheckCircle),
    MotivoAccionCardItem("Revisión DIGEMID", "Revisión DIGEMID", FeatherIcons.Shield),
    MotivoAccionCardItem("Envase observado", "Envase observado", FeatherIcons.Package),
    MotivoAccionCardItem("Reserva interna", "Reserva interna", FeatherIcons.Bookmark)
)

/**
 * Panel Apple Expressive UI (64% / 36%) para retener unidades de un lote en cuarentena.
 *
 * @param producto Ficha viva del producto.
 * @param lote Lote que se está mirando.
 * @param procesando Verdadero mientras se guarda.
 * @param error Causa real del último fallo.
 * @param onVolver Vuelve al detalle del lote.
 * @param onConfirmar Guarda la retención con cantidad y motivo.
 */
@Composable
internal fun PanelRetenerUnidades(
    producto: MoldeProductos,
    lote: LoteProducto,
    procesando: Boolean,
    error: String?,
    exito: Boolean = false,
    onVolver: () -> Unit,
    onAnimacionExitoTerminada: () -> Unit = onVolver,
    onConfirmar: (cantidad: Double, motivo: String) -> Unit
) {
    val lenguaje = remember(producto) { LenguajeProducto(producto) }
    val disponible = lote.cantidad

    var indiceSeleccionado by remember(lote.claveIdentidad) { mutableStateOf(0) }
    var motivoSeleccionado by remember(lote.claveIdentidad) { mutableStateOf("") }
    var captura by remember(lote.claveIdentidad) {
        mutableStateOf(CapturaPresentaciones.de(lenguaje, disponible, incluirSoloConteo = false))
    }

    LaunchedEffect(disponible) {
        captura = captura.limitarA(disponible)
    }

    val indice = indiceSeleccionado.coerceIn(0, (captura.filas.size - 1).coerceAtLeast(0))
    val fila = captura.filas.getOrNull(indice)
    val textoCantidad = fila?.let { captura.textoValor(indice) } ?: "0"
    val cantidad = textoCantidad.toDoubleOrNull() ?: 0.0
    val etiquetaSingular = fila?.etiqueta ?: lenguaje.empaqueMaster.ifBlank { "unidad" }
    val etiquetaPlural = FormatoCantidadInventario.pluralizarUnidad(etiquetaSingular)
    val puedeRestar = cantidad > 0.0001
    val puedeSumar = fila != null && captura.ajustar(indice, 1.0).let { siguiente ->
        siguiente.totalCajas <= disponible + 0.0001 &&
            siguiente.totalCajas > captura.totalCajas
    }
    val puedeConfirmar = !procesando &&
        motivoSeleccionado.isNotBlank() &&
        captura.hayCaptura &&
        !captura.excedeMaximo

    val restante = (disponible - captura.totalCajas).coerceAtLeast(0.0)
    val totalRetenidoTrasAccion = lote.cantidadBloqueada + captura.totalCajas

    val subtitulo = buildString {
        append(producto.nombre)
        append(" · Lote ")
        append(lote.numero.ifBlank { "sin número" })
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            CabeceraAccionLoteApple(
                titulo = "Retener unidades",
                subtitulo = subtitulo,
                procesando = procesando || exito,
                tutorialId = "lote_retener_unidades",
                onVolver = onVolver
            )

            EscenarioAccionLote6436(
                modifier = Modifier.weight(1f),
                panelIzquierdo = { modCol ->
                    Column(
                        modifier = modCol,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        TarjetaAccionLoteApple {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Elige el motivo",
                                    style = EstiloApple.tituloSeccion.copy(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EstiloApple.textoTitulo
                                )
                                Text(
                                    text = "Las unidades retenidas no se venden en caja",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                    color = EstiloApple.textoSecundario
                                )
                            }

                            GridMotivosAccionLote(
                                motivos = MOTIVOS_RETENCION_CARDS,
                                seleccionadoId = motivoSeleccionado,
                                colorAcento = EstiloApple.ambar,
                                habilitado = !procesando && !exito,
                                onSeleccionar = { motivoSeleccionado = it.id }
                            )
                        }

                        if (disponible <= 0.0001) {
                            BannerAlertaAccionLote(
                                icono = FeatherIcons.AlertCircle,
                                texto = "Este lote ya no tiene unidades disponibles en mostrador para retener.",
                                color = EstiloApple.ambar
                            )
                        }

                        AnimatedVisibility(
                            visible = motivoSeleccionado.isNotBlank() && disponible > 0.0001,
                            enter = fadeIn(tween(220)) + expandVertically(tween(260, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
                        ) {
                            TarjetaAccionLoteApple(modifier = Modifier.fillMaxWidth()) {
                                StepperCantidadLoteApple(
                                    titulo = "2 · ¿Cuántas unidades retienes?",
                                    subtitulo = "Máximo permitido en POS: ${FormatoCantidadInventario.formatear(disponible, producto)}",
                                    etiquetaBadge = etiquetaSingular,
                                    captura = captura,
                                    indiceSeleccionado = indice,
                                    onSeleccionarPresentacion = { indiceSeleccionado = it },
                                    habilitado = !procesando && !exito,
                                    puedeRestar = puedeRestar,
                                    puedeSumar = puedeSumar,
                                    onMenos = { captura = captura.ajustar(indice, -1.0) },
                                    onMas = { captura = captura.ajustar(indice, 1.0) },
                                    onValorTexto = { texto ->
                                        captura = captura.conCantidad(indice, texto.toDoubleOrNull() ?: 0.0).limitarA(disponible)
                                    },
                                    etiquetaUnidad = "$etiquetaPlural a retener",
                                    colorAcento = EstiloApple.ambar,
                                    botonesRapidos = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (disponible >= 2.0) {
                                                val mitad = kotlin.math.floor(disponible / 2.0)
                                                PillRapidaAccionLote(
                                                    texto = "Mitad (${formatearNumeroSimple(mitad)})",
                                                    habilitado = !procesando && !exito,
                                                    onClick = {
                                                        captura = CapturaPresentaciones.de(lenguaje, disponible, incluirSoloConteo = false)
                                                            .conCantidad(indice, mitad)
                                                            .limitarA(disponible)
                                                    }
                                                )
                                            }
                                            PillRapidaAccionLote(
                                                texto = "Retener todo",
                                                icono = FeatherIcons.Lock,
                                                habilitado = !procesando && !exito && disponible > 0.0001,
                                                onClick = {
                                                    captura = CapturaPresentaciones.de(lenguaje, disponible, incluirSoloConteo = false)
                                                        .capturarTodo()
                                                }
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                },
                panelDerecho = { modCol ->
                    TarjetaAccionLoteApple(modifier = modCol) {
                        Text(
                            text = "Disponibilidad en mostrador",
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.textoTitulo
                        )

                        val (dispValor, dispUnidad) = FormatoCantidadInventario.formatearResumenVisual(disponible, producto)
                        val (restValor, restUnidad) = FormatoCantidadInventario.formatearResumenVisual(restante, producto)
                        CajaComparacionLoteApple(
                            izqEtiqueta = "Disponible ahora",
                            izqValor = dispValor,
                            izqUnidad = dispUnidad,
                            derEtiqueta = "Quedará disp.",
                            derValor = restValor,
                            derUnidad = restUnidad,
                            colorDerecho = if (restante <= 0.001) EstiloApple.ambar else EstiloApple.textoTitulo
                        )

                        // Barra visual simétrica de proporción disponible vs retenido
                        val fraccionRetenidaAnim by animateFloatAsState(
                            targetValue = if (disponible > 0.0001) {
                                (captura.totalCajas / disponible).toFloat().coerceIn(0f, 1f)
                            } else 0f,
                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                            label = "barraRetencion"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .background(
                                    EstiloApple.verde.copy(alpha = 0.20f),
                                    RoundedCornerShape(999.dp)
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraccionRetenidaAnim)
                                    .fillMaxHeight()
                                    .align(Alignment.CenterEnd)
                                    .background(EstiloApple.ambar, RoundedCornerShape(999.dp))
                            )
                        }

                    Surface(
                        color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "En cuarentena / reserva",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                    color = EstiloApple.textoSecundario
                                )
                                BadgePillAccionLote(
                                    texto = "${FormatoCantidadInventario.formatear(totalRetenidoTrasAccion, producto)} retenidas",
                                    color = EstiloApple.ambar
                                )
                            }
                            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                            FilaResumenAccionLote(
                                etiqueta = "Motivo",
                                valor = motivoSeleccionado.ifBlank { "Sin elegir" },
                                colorValor = if (motivoSeleccionado.isBlank()) EstiloApple.textoMuted else EstiloApple.textoTitulo
                            )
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

                    BotonPastilla(
                        texto = when {
                            procesando -> "Reteniendo…"
                            captura.hayCaptura -> "Retener ${captura.textoCaptura()}"
                            else -> "Retener unidades"
                        },
                        icono = FeatherIcons.Lock,
                        colorFondo = EstiloApple.ambar,
                        onClick = { onConfirmar(captura.totalCajas, motivoSeleccionado) },
                        habilitado = puedeConfirmar,
                        cargando = procesando,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick()
                    )
                }
            }
        )
    }

        OverlayExitoAccionLote(
            visible = exito,
            tipo = TipoAnimacionAccionLote.RETENER_UNIDADES,
            detalle = if (captura.hayCaptura) {
                "${captura.textoCaptura()} apartadas por $motivoSeleccionado"
            } else {
                TipoAnimacionAccionLote.RETENER_UNIDADES.subtituloDefault
            },
            modifier = Modifier.matchParentSize(),
            onAnimacionTerminada = onAnimacionExitoTerminada
        )
    }
}

private fun formatearNumeroSimple(valor: Double): String {
    val redondeado = kotlin.math.round(valor)
    return if (kotlin.math.abs(valor - redondeado) < 0.001) {
        redondeado.toInt().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')
    }
}
