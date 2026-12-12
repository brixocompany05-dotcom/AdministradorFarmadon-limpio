package com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.EscenaVisualTutorial
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.Calendar
import compose.icons.feathericons.Check
import compose.icons.feathericons.Download
import compose.icons.feathericons.MapPin
import compose.icons.feathericons.Package
import compose.icons.feathericons.Printer
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.Search
import compose.icons.feathericons.Settings
import compose.icons.feathericons.ShoppingCart
import compose.icons.feathericons.TrendingUp
import compose.icons.feathericons.Truck
import compose.icons.feathericons.Users

data class ObjetivoPuntero(
    val x: Float,
    val y: Float
)

/**
 * Coordenadas exactas sobre las réplicas fieles de cada pantalla individual.
 */
fun objetivosPunteroPara(escena: EscenaVisualTutorial): List<ObjetivoPuntero> = when (escena) {
    EscenaVisualTutorial.POS_LISTO -> listOf(
        ObjetivoPuntero(0.30f, 0.37f),
        ObjetivoPuntero(0.30f, 0.56f),
        ObjetivoPuntero(0.78f, 0.80f)
    )
    EscenaVisualTutorial.APISUNAT -> listOf(
        ObjetivoPuntero(0.30f, 0.33f),
        ObjetivoPuntero(0.30f, 0.56f),
        ObjetivoPuntero(0.30f, 0.77f),
        ObjetivoPuntero(0.79f, 0.83f)
    )
    EscenaVisualTutorial.METODOS_PAGO -> listOf(
        ObjetivoPuntero(0.84f, 0.14f),
        ObjetivoPuntero(0.24f, 0.36f),
        ObjetivoPuntero(0.84f, 0.56f)
    )
    EscenaVisualTutorial.IMPRESORA -> listOf(
        ObjetivoPuntero(0.25f, 0.44f),
        ObjetivoPuntero(0.76f, 0.44f),
        ObjetivoPuntero(0.82f, 0.72f)
    )
    EscenaVisualTutorial.CREAR_PRODUCTO_NORMAL -> listOf(
        ObjetivoPuntero(0.66f, 0.54f),
        ObjetivoPuntero(0.58f, 0.62f),
        ObjetivoPuntero(0.90f, 0.08f)
    )
    EscenaVisualTutorial.CREAR_MEDICAMENTO -> listOf(
        ObjetivoPuntero(0.60f, 0.21f),
        ObjetivoPuntero(0.52f, 0.56f),
        ObjetivoPuntero(0.90f, 0.08f)
    )
    EscenaVisualTutorial.LOTES_FEFO -> listOf(
        ObjetivoPuntero(0.28f, 0.36f),
        ObjetivoPuntero(0.26f, 0.88f),
        ObjetivoPuntero(0.70f, 0.34f),
        ObjetivoPuntero(0.56f, 0.87f)
    )
    EscenaVisualTutorial.LOTE_AJUSTAR_CONTEO -> listOf(
        ObjetivoPuntero(0.32f, 0.44f),
        ObjetivoPuntero(0.76f, 0.46f),
        ObjetivoPuntero(0.78f, 0.85f)
    )
    EscenaVisualTutorial.LOTE_SACAR_STOCK -> listOf(
        ObjetivoPuntero(0.32f, 0.36f),
        ObjetivoPuntero(0.34f, 0.68f),
        ObjetivoPuntero(0.78f, 0.85f)
    )
    EscenaVisualTutorial.LOTE_RETENER_UNIDADES -> listOf(
        ObjetivoPuntero(0.32f, 0.36f),
        ObjetivoPuntero(0.34f, 0.68f),
        ObjetivoPuntero(0.78f, 0.85f)
    )
    EscenaVisualTutorial.LOTE_RETIRAR_LOTE -> listOf(
        ObjetivoPuntero(0.32f, 0.34f),
        ObjetivoPuntero(0.36f, 0.56f),
        ObjetivoPuntero(0.78f, 0.85f)
    )
    EscenaVisualTutorial.PRODUCTO_PRECIOS_PRESENTACIONES -> listOf(
        ObjetivoPuntero(0.26f, 0.34f),
        ObjetivoPuntero(0.26f, 0.84f),
        ObjetivoPuntero(0.68f, 0.44f),
        ObjetivoPuntero(0.68f, 0.44f),
        ObjetivoPuntero(0.66f, 0.64f),
        ObjetivoPuntero(0.84f, 0.86f)
    )
    EscenaVisualTutorial.PRODUCTO_KARDEX -> listOf(
        ObjetivoPuntero(0.46f, 0.16f),
        ObjetivoPuntero(0.42f, 0.34f),
        ObjetivoPuntero(0.52f, 0.56f)
    )
    EscenaVisualTutorial.PRODUCTO_DEMANDA -> listOf(
        ObjetivoPuntero(0.36f, 0.28f),
        ObjetivoPuntero(0.54f, 0.58f),
        ObjetivoPuntero(0.78f, 0.72f)
    )
    EscenaVisualTutorial.PRODUCTO_AJUSTES -> listOf(
        ObjetivoPuntero(0.36f, 0.34f),
        ObjetivoPuntero(0.68f, 0.42f),
        ObjetivoPuntero(0.80f, 0.84f)
    )
    EscenaVisualTutorial.COBRAR_POS -> listOf(
        ObjetivoPuntero(0.28f, 0.24f),
        ObjetivoPuntero(0.45f, 0.46f),
        ObjetivoPuntero(0.78f, 0.26f),
        ObjetivoPuntero(0.78f, 0.85f)
    )
    EscenaVisualTutorial.CAJA_ABRIR_TURNO -> listOf(
        ObjetivoPuntero(0.58f, 0.10f),
        ObjetivoPuntero(0.40f, 0.50f),
        ObjetivoPuntero(0.52f, 0.86f)
    )
    EscenaVisualTutorial.CAJA_MOVIMIENTOS_CIERRE -> listOf(
        ObjetivoPuntero(0.32f, 0.48f),
        ObjetivoPuntero(0.76f, 0.46f),
        ObjetivoPuntero(0.78f, 0.85f)
    )
    EscenaVisualTutorial.VENTAS_VER_REIMPRIMIR -> listOf(
        ObjetivoPuntero(0.42f, 0.10f),
        ObjetivoPuntero(0.24f, 0.44f),
        ObjetivoPuntero(0.56f, 0.86f)
    )
    EscenaVisualTutorial.VENTAS_ANULAR -> listOf(
        ObjetivoPuntero(0.24f, 0.44f),
        ObjetivoPuntero(0.87f, 0.86f),
        ObjetivoPuntero(0.82f, 0.62f)
    )
    EscenaVisualTutorial.DEVOLUCIONES_REEMBOLSO -> listOf(
        ObjetivoPuntero(0.75f, 0.10f),
        ObjetivoPuntero(0.74f, 0.48f),
        ObjetivoPuntero(0.64f, 0.72f),
        ObjetivoPuntero(0.55f, 0.72f)
    )
    EscenaVisualTutorial.DEVOLUCIONES_CAMBIO -> listOf(
        ObjetivoPuntero(0.64f, 0.28f),
        ObjetivoPuntero(0.64f, 0.65f),
        ObjetivoPuntero(0.72f, 0.84f)
    )
    EscenaVisualTutorial.REGLAS_CAJA -> listOf(
        ObjetivoPuntero(0.24f, 0.48f),
        ObjetivoPuntero(0.68f, 0.52f)
    )
    EscenaVisualTutorial.PERSONAL_ROLES -> listOf(
        ObjetivoPuntero(0.48f, 0.32f),
        ObjetivoPuntero(0.74f, 0.54f),
        ObjetivoPuntero(0.78f, 0.82f)
    )
    EscenaVisualTutorial.COMPRAS_CREAR_PROVEEDOR -> listOf(
        ObjetivoPuntero(0.84f, 0.22f),
        ObjetivoPuntero(0.80f, 0.36f),
        ObjetivoPuntero(0.64f, 0.62f),
        ObjetivoPuntero(0.89f, 0.20f)
    )
    EscenaVisualTutorial.COMPRAS_HACER_PEDIDO -> listOf(
        ObjetivoPuntero(0.24f, 0.34f),
        ObjetivoPuntero(0.82f, 0.48f),
        ObjetivoPuntero(0.64f, 0.84f),
        ObjetivoPuntero(0.84f, 0.84f)
    )
    EscenaVisualTutorial.COMPRAS_RECIBIR_CON_FACTURA -> listOf(
        ObjetivoPuntero(0.78f, 0.38f),
        ObjetivoPuntero(0.32f, 0.46f),
        ObjetivoPuntero(0.84f, 0.26f),
        ObjetivoPuntero(0.82f, 0.86f)
    )
    EscenaVisualTutorial.COMPRAS_RECIBIR_SIN_FACTURA -> listOf(
        ObjetivoPuntero(0.78f, 0.38f),
        ObjetivoPuntero(0.32f, 0.46f),
        ObjetivoPuntero(0.78f, 0.86f)
    )
    EscenaVisualTutorial.COMPRAS_RECIBIR_PENDIENTE -> listOf(
        ObjetivoPuntero(0.78f, 0.38f),
        ObjetivoPuntero(0.32f, 0.46f),
        ObjetivoPuntero(0.84f, 0.56f)
    )
    EscenaVisualTutorial.COMPRAS_APLICAR_SALDO_RECEPCION -> listOf(
        ObjetivoPuntero(0.76f, 0.44f),
        ObjetivoPuntero(0.86f, 0.56f),
        ObjetivoPuntero(0.78f, 0.86f)
    )
    EscenaVisualTutorial.COMPRAS_HISTORIAL -> listOf(
        ObjetivoPuntero(0.24f, 0.08f),
        ObjetivoPuntero(0.36f, 0.26f),
        ObjetivoPuntero(0.72f, 0.46f)
    )
    EscenaVisualTutorial.COMPRAS_FACTURAS_PAGAR -> listOf(
        ObjetivoPuntero(0.68f, 0.24f),
        ObjetivoPuntero(0.86f, 0.46f),
        ObjetivoPuntero(0.82f, 0.85f)
    )
    EscenaVisualTutorial.COMPRAS_FACTURAS_NOTA_CREDITO -> listOf(
        ObjetivoPuntero(0.82f, 0.85f),
        ObjetivoPuntero(0.62f, 0.48f),
        ObjetivoPuntero(0.56f, 0.76f)
    )
    EscenaVisualTutorial.COMPRAS_FACTURAS_ANULAR -> listOf(
        ObjetivoPuntero(0.24f, 0.85f),
        ObjetivoPuntero(0.42f, 0.46f),
        ObjetivoPuntero(0.52f, 0.72f)
    )
    EscenaVisualTutorial.COMPRAS_SALDO_FAVOR -> listOf(
        ObjetivoPuntero(0.24f, 0.38f),
        ObjetivoPuntero(0.68f, 0.36f),
        ObjetivoPuntero(0.58f, 0.85f)
    )
    EscenaVisualTutorial.CLIENTES_DIRECTORIO -> listOf(
        ObjetivoPuntero(0.30f, 0.42f),
        ObjetivoPuntero(0.74f, 0.48f)
    )
    EscenaVisualTutorial.ANALITICA_PANEL -> listOf(
        ObjetivoPuntero(0.76f, 0.09f),
        ObjetivoPuntero(0.34f, 0.42f)
    )
}

private fun textoProgresivo(completo: String, progreso: Float, iniciarEn: Float = 0.15f): String {
    if (progreso <= iniciarEn) return ""
    val frac = ((progreso - iniciarEn) / (0.82f - iniciarEn)).coerceIn(0f, 1f)
    val chars = (completo.length * frac).toInt().coerceIn(0, completo.length)
    return completo.take(chars)
}

@Composable
fun PantallaDemoMiniatura(
    escena: EscenaVisualTutorial,
    pasoActual: Int,
    toqueActivado: Boolean,
    progresoPaso: Float,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = escena,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
        label = "escena_demo_pantalla",
        modifier = modifier.fillMaxSize()
    ) { target ->
        when (target) {
            EscenaVisualTutorial.POS_LISTO -> DemoPantallaPosReal(pasoActual, toqueActivado, esCobro = false)
            EscenaVisualTutorial.APISUNAT -> DemoPantallaEmisorApisunatReal(pasoActual, toqueActivado, progresoPaso)
            EscenaVisualTutorial.METODOS_PAGO -> DemoPantallaMetodosPagoReal(pasoActual, toqueActivado)
            EscenaVisualTutorial.IMPRESORA -> DemoPantallaTerminalImpresoraReal(pasoActual, toqueActivado)
            EscenaVisualTutorial.CREAR_PRODUCTO_NORMAL -> DemoPantallaProductoNormalFiel(pasoActual, toqueActivado, progresoPaso)
            EscenaVisualTutorial.CREAR_MEDICAMENTO -> DemoPantallaMedicamentoFiel(pasoActual, toqueActivado, progresoPaso)
            EscenaVisualTutorial.LOTES_FEFO -> DemoPantallaLotesFefoFiel(pasoActual, toqueActivado, progresoPaso)
            EscenaVisualTutorial.LOTE_AJUSTAR_CONTEO -> DemoPantallaLoteAjustarConteo(pasoActual, toqueActivado)
            EscenaVisualTutorial.LOTE_SACAR_STOCK -> DemoPantallaLoteSacarStock(pasoActual, toqueActivado)
            EscenaVisualTutorial.LOTE_RETENER_UNIDADES -> DemoPantallaLoteRetenerUnidades(pasoActual, toqueActivado)
            EscenaVisualTutorial.LOTE_RETIRAR_LOTE -> DemoPantallaLoteRetirarLote(pasoActual, toqueActivado)
            EscenaVisualTutorial.PRODUCTO_PRECIOS_PRESENTACIONES -> DemoPantallaPreciosPresentaciones(pasoActual, toqueActivado)
            EscenaVisualTutorial.PRODUCTO_KARDEX -> DemoPantallaProductoKardex(pasoActual, toqueActivado)
            EscenaVisualTutorial.PRODUCTO_DEMANDA -> DemoPantallaProductoDemanda(pasoActual, toqueActivado)
            EscenaVisualTutorial.PRODUCTO_AJUSTES -> DemoPantallaProductoAjustes(pasoActual, toqueActivado)
            EscenaVisualTutorial.COBRAR_POS -> DemoPantallaPosReal(pasoActual, toqueActivado, esCobro = true)
            EscenaVisualTutorial.CAJA_ABRIR_TURNO -> DemoPantallaAbrirTurnoFiel(pasoActual, toqueActivado, progresoPaso)
            EscenaVisualTutorial.CAJA_MOVIMIENTOS_CIERRE -> DemoPantallaMovimientosCierreFiel(pasoActual, toqueActivado)
            EscenaVisualTutorial.VENTAS_VER_REIMPRIMIR -> DemoPantallaVentasReimprimirFiel(pasoActual, toqueActivado, progresoPaso)
            EscenaVisualTutorial.VENTAS_ANULAR -> DemoPantallaVentasAnularFiel(pasoActual, toqueActivado)
            EscenaVisualTutorial.DEVOLUCIONES_REEMBOLSO -> DemoPantallaDevolucionReembolsoFiel(pasoActual, toqueActivado)
            EscenaVisualTutorial.DEVOLUCIONES_CAMBIO -> DemoPantallaDevolucionCambioFiel(pasoActual, toqueActivado)
            EscenaVisualTutorial.REGLAS_CAJA -> DemoPantallaReglasCajaReal(pasoActual, toqueActivado)
            EscenaVisualTutorial.PERSONAL_ROLES -> DemoPantallaPersonalReal(pasoActual, toqueActivado)
            EscenaVisualTutorial.COMPRAS_CREAR_PROVEEDOR -> DemoPantallaComprasCrearProveedor(pasoActual, toqueActivado, progresoPaso)
            EscenaVisualTutorial.COMPRAS_HACER_PEDIDO -> DemoPantallaComprasHacerPedido(pasoActual, toqueActivado)
            EscenaVisualTutorial.COMPRAS_RECIBIR_CON_FACTURA -> DemoPantallaComprasRecibirConFactura(pasoActual, toqueActivado)
            EscenaVisualTutorial.COMPRAS_RECIBIR_SIN_FACTURA -> DemoPantallaComprasRecibirSinFactura(pasoActual, toqueActivado)
            EscenaVisualTutorial.COMPRAS_RECIBIR_PENDIENTE -> DemoPantallaComprasRecibirPendiente(pasoActual, toqueActivado)
            EscenaVisualTutorial.COMPRAS_APLICAR_SALDO_RECEPCION -> DemoPantallaComprasAplicarSaldoRecepcion(pasoActual, toqueActivado)
            EscenaVisualTutorial.COMPRAS_HISTORIAL -> DemoPantallaComprasHistorial(pasoActual, toqueActivado)
            EscenaVisualTutorial.COMPRAS_FACTURAS_PAGAR -> DemoPantallaComprasFacturasPagar(pasoActual, toqueActivado)
            EscenaVisualTutorial.COMPRAS_FACTURAS_NOTA_CREDITO -> DemoPantallaComprasFacturasNotaCredito(pasoActual, toqueActivado)
            EscenaVisualTutorial.COMPRAS_FACTURAS_ANULAR -> DemoPantallaComprasFacturasAnular(pasoActual, toqueActivado)
            EscenaVisualTutorial.COMPRAS_SALDO_FAVOR -> DemoPantallaComprasSaldoFavor(pasoActual, toqueActivado)
            EscenaVisualTutorial.CLIENTES_DIRECTORIO -> DemoPantallaClientesReal(pasoActual, toqueActivado)
            EscenaVisualTutorial.ANALITICA_PANEL -> DemoPantallaAnaliticaReal(pasoActual, toqueActivado)
        }
    }
}

/* ──────────────── SHELLS ──────────────── */

@Composable
private fun ShellTabletReal(
    conSidebar: Boolean = true,
    moduloActivoIdx: Int = 0,
    contenido: @Composable () -> Unit
) {
    Row(modifier = Modifier.fillMaxSize().background(EstiloApple.fondoAgrupado)) {
        if (conSidebar) {
            val iconosSidebar = listOf(FeatherIcons.ShoppingCart, FeatherIcons.Package, FeatherIcons.Truck, FeatherIcons.Users, FeatherIcons.Settings)
            Column(
                modifier = Modifier.width(40.dp).fillMaxHeight().background(EstiloApple.fondoTarjeta).padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(EstiloApple.acento))
                Spacer(modifier = Modifier.height(4.dp))
                iconosSidebar.forEachIndexed { idx, ico ->
                    val activo = idx == moduloActivoIdx
                    Box(modifier = Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (activo) EstiloApple.acento.copy(alpha = 0.14f) else Color.Transparent), contentAlignment = Alignment.Center) {
                        Icon(ico, null, tint = if (activo) EstiloApple.acento else EstiloApple.textoMuted, modifier = Modifier.size(12.dp))
                    }
                }
            }
            Box(modifier = Modifier.width(0.6.dp).fillMaxHeight().background(EstiloApple.separador.copy(alpha = 0.4f)))
        }
        Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(12.dp)) { contenido() }
    }
}

@Composable
private fun BarraSuperiorDynamicIslandPos(pestanaActiva: Int, destacarPestana: Int = -1) {
    val tabs = listOf("Nueva Venta", "Ventas del Día", "Cierre de Caja", "Devoluciones")
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta, border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta)) {
            Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEachIndexed { idx, titulo ->
                    val activa = idx == pestanaActiva
                    val destacada = idx == destacarPestana
                    Surface(
                        shape = CircleShape,
                        color = when {
                            activa -> EstiloApple.textoTitulo
                            destacada -> EstiloApple.acento.copy(alpha = 0.16f)
                            else -> Color.Transparent
                        },
                        border = if (destacada && !activa) BorderStroke(1.dp, EstiloApple.acento) else null
                    ) {
                        Text(
                            text = titulo,
                            fontSize = 10.sp,
                            fontWeight = if (activa || destacada) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                activa -> EstiloApple.fondoTarjeta
                                destacada -> EstiloApple.acento
                                else -> EstiloApple.textoSecundario
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/* ──────────────── INVENTARIO: PRODUCTO NORMAL VS MEDICAMENTO SEPARADOS ──────────────── */

@Composable
private fun DemoPantallaProductoNormalFiel(paso: Int, tap: Boolean, progreso: Float) {
    val guardado = paso == 2 && tap
    val scrollState = rememberScrollState()
    LaunchedEffect(paso, scrollState.maxValue) {
        val destino = when (paso) {
            0 -> 0
            1 -> (scrollState.maxValue * 0.55f).toInt()
            else -> scrollState.maxValue
        }
        scrollState.animateScrollTo(destino, tween(500, easing = FastOutSlowInEasing))
    }

    Column(modifier = Modifier.fillMaxSize().background(EstiloApple.fondoAgrupado)) {
        CabeceraFormProductoFiel("Nuevo producto", guardado)
        Box(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scrollState), contentAlignment = Alignment.TopCenter) {
            val nombreVal = if (paso == 0) textoProgresivo("Alcohol en gel 500 ml", progreso, 0.10f).ifEmpty { "Ej. Alcohol en gel 500 ml" } else "Alcohol en gel 500 ml"
            val codigoVal = if (paso > 0 || (paso == 0 && tap)) "775019283741" else "Opcional"
            Column(modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectorTipoProductoMini(esMedicamento = false, resaltado = false)
                Surface(shape = RoundedCornerShape(12.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(if (paso == 0) 1.dp else 0.5.dp, if (paso == 0) EstiloApple.acento else EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        MiniCampoReal("Nombre", nombreVal, paso == 0 && progreso < 0.45f, Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                            MiniCampoReal("Categoría", "Higiene y cuidado", false, Modifier.weight(1f))
                            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                MiniCampoReal("Código de barras", codigoVal, paso == 0 && tap, Modifier.weight(1f))
                                Surface(shape = RoundedCornerShape(7.dp), color = EstiloApple.acento.copy(alpha = 0.14f)) {
                                    Text("Auto", color = EstiloApple.acento, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 9.dp))
                                }
                            }
                        }
                    }
                }
                Surface(shape = RoundedCornerShape(12.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(if (paso == 1) 1.dp else 0.5.dp, if (paso == 1) EstiloApple.acento else EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            MiniCampoReal("Empaque", "Botella", paso == 1, Modifier.weight(1f))
                            MiniCampoReal("Cantidad", "1", false, Modifier.weight(0.8f))
                            MiniCampoReal("Unidad", "Unidad", false, Modifier.weight(1f))
                        }
                        MiniSwitchReal("Se puede vender por unidad", if (paso == 1 && tap) "Fraccionamiento activo" else "Solo envase completo", paso == 1 && tap, paso == 1)
                    }
                }
                Surface(shape = RoundedCornerShape(12.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(if (paso == 2) 1.dp else 0.5.dp, if (paso == 2) EstiloApple.acento else EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MiniCampoReal("Precio de venta por Botella", "S/ 12.50", paso == 2 && !tap, Modifier.fillMaxWidth())
                        if (guardado) MiniFilaReal("Alcohol en gel 500 ml creado", "Disponible para vender en mostrador ✓", true, true)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun DemoPantallaMedicamentoFiel(paso: Int, tap: Boolean, progreso: Float) {
    val esMed = paso >= 1 || tap
    val guardado = paso == 2 && tap
    val scrollState = rememberScrollState()
    LaunchedEffect(paso, esMed, scrollState.maxValue) {
        val destino = when (paso) {
            0 -> 0
            1 -> (scrollState.maxValue * 0.40f).toInt()
            else -> scrollState.maxValue
        }
        scrollState.animateScrollTo(destino, tween(500, easing = FastOutSlowInEasing))
    }

    Column(modifier = Modifier.fillMaxSize().background(EstiloApple.fondoAgrupado)) {
        CabeceraFormProductoFiel("Nuevo medicamento", guardado)
        Box(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scrollState), contentAlignment = Alignment.TopCenter) {
            Column(modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectorTipoProductoMini(esMedicamento = esMed, resaltado = paso == 0)
                Surface(shape = RoundedCornerShape(12.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        MiniCampoReal("Nombre", "Amoxicilina 500 mg", false, Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniCampoReal("Categoría", "Antibióticos", false, Modifier.weight(1f))
                            MiniCampoReal("Código de barras", "775084210093", false, Modifier.weight(1f))
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(visible = esMed) {
                    val receta = paso > 1 || (paso == 1 && (tap || progreso > 0.6f))
                    Surface(shape = RoundedCornerShape(12.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(if (paso == 1) 1.dp else 0.5.dp, if (paso == 1) EstiloApple.acento else EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Principios activos y datos clínicos", color = EstiloApple.textoSecundario, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                MiniCampoReal("Principio activo *", "Amoxicilina", paso == 1, Modifier.weight(1.2f))
                                MiniCampoReal("Concentración", "500 mg", false, Modifier.weight(0.8f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                MiniCampoReal("Forma", "Cápsula", false, Modifier.weight(1f))
                                MiniCampoReal("Laboratorio", "Medifarma", false, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                                MiniCampoReal("Registro sanitario", "EN-04821", false, Modifier.weight(0.95f))
                                Box(modifier = Modifier.weight(1.05f)) {
                                    MiniSwitchReal("Requiere receta médica", if (receta) "Solicitará receta" else "Venta libre", receta, false)
                                }
                            }
                        }
                    }
                }
                Surface(shape = RoundedCornerShape(12.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(if (paso == 2) 1.dp else 0.5.dp, if (paso == 2) EstiloApple.acento else EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            MiniCampoReal("Empaque", "Caja", false, Modifier.weight(1f))
                            MiniCampoReal("Cantidad", "100", false, Modifier.weight(0.8f))
                            MiniCampoReal("Unidad", "Cápsula", false, Modifier.weight(1f))
                        }
                        MiniSwitchReal("Se puede vender por unidad", "Caja / Blíster / Cápsula", true, false)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniTarjetaFormato("1 Caja", "S/ 45.00", EstiloApple.acento, Modifier.weight(1f))
                            MiniTarjetaFormato("1 Blíster (10)", "S/ 5.00", EstiloApple.acento, Modifier.weight(1f))
                            MiniTarjetaFormato("1 Cápsula", "S/ 0.60", EstiloApple.verde, Modifier.weight(1f))
                        }
                        MiniCampoReal("Precio de venta por Caja", "S/ 45.00", false, Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun CabeceraFormProductoFiel(titulo: String, guardado: Boolean) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Cancelar", color = EstiloApple.acento, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        Text(titulo, color = EstiloApple.textoTitulo, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)) {
                Text("? Guía", color = EstiloApple.acento, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
            }
            Surface(shape = CircleShape, color = if (guardado) EstiloApple.verde else EstiloApple.acento) {
                Text(if (guardado) "Guardado ✓" else "Guardar", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp))
            }
        }
    }
}

@Composable
private fun SelectorTipoProductoMini(esMedicamento: Boolean, resaltado: Boolean) {
    Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoCampo, border = if (resaltado) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Surface(shape = RoundedCornerShape(8.dp), color = if (!esMedicamento) EstiloApple.fondoTarjeta else Color.Transparent, modifier = Modifier.weight(1f)) {
                Text("Producto", fontSize = 10.5.sp, fontWeight = if (!esMedicamento) FontWeight.SemiBold else FontWeight.Normal, color = if (!esMedicamento) EstiloApple.textoTitulo else EstiloApple.textoSecundario, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 5.dp))
            }
            Surface(shape = RoundedCornerShape(8.dp), color = if (esMedicamento) EstiloApple.fondoTarjeta else Color.Transparent, modifier = Modifier.weight(1f)) {
                Text("Medicamento", fontSize = 10.5.sp, fontWeight = if (esMedicamento) FontWeight.SemiBold else FontWeight.Normal, color = if (esMedicamento) EstiloApple.acento else EstiloApple.textoSecundario, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 5.dp))
            }
        }
    }
}

/* ──────────────── CAJA: ABRIR TURNO VS MOVIMIENTOS Y CIERRE SEPARADOS ──────────────── */

@Composable
private fun DemoPantallaAbrirTurnoFiel(paso: Int, tap: Boolean, progreso: Float) {
    val montoTexto = when {
        paso == 2 -> "S/ 100.00"
        progreso < 0.25f -> "S/ 0.00"
        progreso < 0.50f -> "S/ 1.00"
        progreso < 0.72f -> "S/ 10.00"
        else -> "S/ 100.00"
    }
    val turnoAbierto = paso == 2 && tap

    ShellTabletReal(conSidebar = true, moduloActivoIdx = 0) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BarraSuperiorDynamicIslandPos(pestanaActiva = if (paso == 0 && !tap) 0 else 2, destacarPestana = if (paso == 0) 2 else -1)
            if (paso == 0 && !tap) {
                Surface(shape = RoundedCornerShape(16.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(20.dp)) {
                        MiniFilaReal("Caja cerrada en tu sede", "Toca 'Cierre de Caja' en la cápsula superior", false, true)
                    }
                }
            } else {
                Surface(shape = RoundedCornerShape(16.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Fondo inicial de caja", color = EstiloApple.textoSecundario, fontSize = 10.5.sp)
                            Text(montoTexto, color = if (turnoAbierto) EstiloApple.verde else EstiloApple.textoTitulo, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.width(240.dp)) {
                            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "⌫")).forEach { fila ->
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                    fila.forEach { tecla ->
                                        val presionando = paso == 1 && ((tecla == "1" && progreso in 0.20f..0.42f) || (tecla == "0" && progreso in 0.42f..0.85f))
                                        Surface(shape = RoundedCornerShape(9.dp), color = if (presionando) EstiloApple.acento.copy(alpha = 0.20f) else EstiloApple.fondoPista, border = if (presionando) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = Modifier.weight(1f).height(29.dp)) {
                                            Box(contentAlignment = Alignment.Center) { Text(tecla, color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                                        }
                                    }
                                }
                            }
                        }
                        Surface(shape = RoundedCornerShape(14.dp), color = if (turnoAbierto) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.width(240.dp)) {
                            Text(if (turnoAbierto) "Turno abierto · Gaveta S/ 100.00 ✓" else "Abrir Turno  →", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 9.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoPantallaMovimientosCierreFiel(paso: Int, tap: Boolean) {
    val retiroRegistrado = paso > 1 || (paso == 1 && tap)
    val cerrado = paso == 2 && tap
    val esperado = if (retiroRegistrado) "S/ 420.00" else "S/ 440.00"

    ShellTabletReal(conSidebar = true, moduloActivoIdx = 0) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BarraSuperiorDynamicIslandPos(pestanaActiva = 2)
            Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Turno activo · Cajero Principal", color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    Text("Fondo inicial: S/ 100.00", color = EstiloApple.textoSecundario, fontSize = 10.sp)
                }
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(if (paso == 0) 1.dp else 0.5.dp, if (paso == 0) EstiloApple.acento else EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.52f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("CONTEO DE GAVETA", color = EstiloApple.textoMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        MiniDenomFila("Billetes S/ 100", "2", "S/ 200.00")
                        MiniDenomFila("Billetes S/ 50", "4", "S/ 200.00")
                        MiniDenomFila("Monedas y sencillo", "—", "S/ 20.00")
                        Spacer(Modifier.weight(1f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Efectivo contado", color = EstiloApple.textoSecundario, fontSize = 10.5.sp)
                            Text("S/ 420.00", color = EstiloApple.textoTitulo, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.48f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(11.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("LIQUIDACIÓN Y CIERRE", color = EstiloApple.textoMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(shape = CircleShape, color = EstiloApple.fondoPista, modifier = Modifier.weight(1f)) {
                                    Text("+ Ingreso", color = EstiloApple.textoTitulo, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 5.dp))
                                }
                                Surface(shape = CircleShape, color = if (paso == 1) EstiloApple.ambar.copy(alpha = 0.16f) else EstiloApple.fondoPista, border = if (paso == 1) BorderStroke(1.dp, EstiloApple.ambar) else null, modifier = Modifier.weight(1f)) {
                                    Text("− Retiro", color = if (paso == 1) EstiloApple.ambar else EstiloApple.textoTitulo, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 5.dp))
                                }
                            }
                            MiniResumenLinea("Retiros registrados", if (retiroRegistrado) "− S/ 20.00 ✓" else "S/ 0.00")
                            MiniResumenLinea("Esperado en gaveta", esperado)
                            MiniResumenLinea("Diferencia", if (retiroRegistrado) "S/ 0.00 ✓" else "− S/ 20.00")
                        }
                        Surface(shape = CircleShape, color = if (cerrado) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                            Text(if (cerrado) "Cierre completado ✓" else "Cerrar turno", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── VENTAS DEL DÍA: VER/REIMPRIMIR VS ANULAR SEPARADOS ──────────────── */

@Composable
private fun DemoPantallaVentasReimprimirFiel(paso: Int, tap: Boolean, progreso: Float) {
    val reimpreso = paso == 2 && tap
    ShellTabletReal(conSidebar = true, moduloActivoIdx = 0) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BarraSuperiorDynamicIslandPos(pestanaActiva = if (paso == 0 && !tap) 0 else 1, destacarPestana = if (paso == 0) 1 else -1)
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.38f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(FeatherIcons.Search, null, tint = EstiloApple.textoMuted, modifier = Modifier.size(11.dp))
                                Text("B001-00142", color = EstiloApple.textoTitulo, fontSize = 10.sp)
                            }
                        }
                        MiniVentaItemLista("B001-00142", "S/ 48.00", "COMPLETADA", false, true)
                        MiniVentaItemLista("B001-00141", "S/ 18.50", "COMPLETADA", false, false)
                    }
                }
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.62f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(12.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Boleta B001-00142 · 10:24", color = EstiloApple.textoTitulo, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Surface(shape = CircleShape, color = EstiloApple.verde.copy(alpha = 0.14f)) {
                                    Text("COMPLETADA", color = EstiloApple.verde, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                            Surface(shape = RoundedCornerShape(9.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("OP. GRAV: S/ 40.68", fontSize = 9.5.sp, color = EstiloApple.textoSecundario)
                                    Text("IGV 18%: S/ 7.32", fontSize = 9.5.sp, color = EstiloApple.textoSecundario)
                                    Text("TOTAL: S/ 48.00", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = EstiloApple.textoTitulo)
                                }
                            }
                            MiniFilaReal("2x Amoxicilina 500 mg · S/ 10.00", "Lote A12 · Efectivo", false, false)
                            if (reimpreso) MiniFilaReal("Copia de ticket enviada a ticketera", "Impreso correctamente ✓", true, true)
                        }
                        Surface(shape = CircleShape, color = if (reimpreso) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                Icon(FeatherIcons.Printer, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (reimpreso) "Copia impresa ✓" else if (paso == 2 && progreso > 0.3f) "Imprimiendo..." else "Imprimir ticket", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoPantallaVentasAnularFiel(paso: Int, tap: Boolean) {
    val abreBanner = paso >= 1
    val anulado = paso == 2 && tap
    ShellTabletReal(conSidebar = true, moduloActivoIdx = 0) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BarraSuperiorDynamicIslandPos(pestanaActiva = 1)
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.38f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        MiniVentaItemLista("B001-00142", "S/ 48.00", if (anulado) "ANULADA" else "COMPLETADA", anulado, true)
                        MiniVentaItemLista("B001-00141", "S/ 18.50", "COMPLETADA", false, false)
                    }
                }
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.62f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(12.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Boleta B001-00142 · 10:24", color = EstiloApple.textoTitulo, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Surface(shape = CircleShape, color = if (anulado) EstiloApple.rojo.copy(alpha = 0.14f) else EstiloApple.verde.copy(alpha = 0.14f)) {
                                    Text(if (anulado) "ANULADA · Auditada" else "COMPLETADA", color = if (anulado) EstiloApple.rojo else EstiloApple.verde, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                            if (abreBanner) {
                                Surface(shape = RoundedCornerShape(9.dp), color = EstiloApple.rojo.copy(alpha = 0.08f), border = BorderStroke(0.9.dp, EstiloApple.rojo.copy(alpha = 0.55f)), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(if (anulado) "Anulación confirmada · Stock devuelto ✓" else "Motivo de anulación: Error en digitación / producto", color = EstiloApple.rojo, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = if (anulado) EstiloApple.verde else EstiloApple.rojo) {
                                                Text(if (anulado) "Anulada ✓" else "Confirmar Anulación", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            MiniFilaReal("2x Amoxicilina 500 mg · S/ 10.00", "Lote A12 · Efectivo", false, false)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Surface(shape = CircleShape, color = EstiloApple.rojo.copy(alpha = 0.14f), border = BorderStroke(0.8.dp, EstiloApple.rojo)) {
                                Text("Anular", color = EstiloApple.rojo, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── DEVOLUCIONES: REEMBOLSO VS CAMBIO SEPARADOS ──────────────── */

@Composable
private fun DemoPantallaDevolucionReembolsoFiel(paso: Int, tap: Boolean) {
    val cantDev = if (paso > 1 || (paso == 1 && tap)) 1 else 0
    val confirmada = paso == 3 && tap
    ShellTabletReal(conSidebar = true, moduloActivoIdx = 0) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BarraSuperiorDynamicIslandPos(pestanaActiva = if (paso == 0 && !tap) 0 else 3, destacarPestana = if (paso == 0) 3 else -1)
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.36f).fillMaxHeight()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("BUSCAR VENTA", color = EstiloApple.textoMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            MiniVentaItemLista("B001-00142", "S/ 48.00", "Seleccionada ✓", false, true)
                        }
                    }
                    Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.64f).fillMaxHeight()) {
                        Column(modifier = Modifier.padding(12.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(shape = CircleShape, color = EstiloApple.verde.copy(alpha = 0.14f)) {
                                    Text("Modo: Reembolso de dinero", color = EstiloApple.verde, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                }
                                Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("Amoxicilina 500 mg (S/ 45.00)", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                            Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta) { Text(" −  $cantDev  + ", color = EstiloApple.acento, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)) }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = EstiloApple.verde.copy(alpha = 0.14f)) { Text("Buen estado (Stock) ✓", color = EstiloApple.verde, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
                                            Surface(shape = RoundedCornerShape(6.dp), color = EstiloApple.fondoTarjeta) { Text("Merma", color = EstiloApple.textoSecundario, fontSize = 9.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
                                        }
                                    }
                                }
                                MiniCampoReal("Medio de reembolso", "Efectivo en caja · S/ 45.00", paso == 2, Modifier.fillMaxWidth())
                            }
                            Surface(shape = CircleShape, color = if (confirmada) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                                Text(if (confirmada) "Constancia lista ✓" else "Revisar y reembolsar", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
                            }
                        }
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(visible = paso == 3, enter = fadeIn(tween(200)), exit = fadeOut(tween(150)), modifier = Modifier.align(Alignment.Center)) {
                Surface(shape = RoundedCornerShape(16.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(1.dp, if (confirmada) EstiloApple.verde else EstiloApple.acento), shadowElevation = 12.dp, modifier = Modifier.width(300.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(if (confirmada) "Constancia emitida ✓" else "Confirmar reembolso", color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        MiniResumenLinea("Devuelve", "1× Amoxicilina 500 mg (Buen estado)")
                        MiniResumenLinea("Reembolso", "S/ 45.00 en Efectivo")
                        Surface(shape = CircleShape, color = if (confirmada) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                            Text(if (confirmada) "Imprimir constancia ✓" else "Confirmar Devolución", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 7.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoPantallaDevolucionCambioFiel(paso: Int, tap: Boolean) {
    val confirmada = paso == 2 && tap
    ShellTabletReal(conSidebar = true, moduloActivoIdx = 0) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BarraSuperiorDynamicIslandPos(pestanaActiva = 3)
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.padding(12.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = CircleShape, color = EstiloApple.acento.copy(alpha = 0.14f), border = BorderStroke(1.dp, EstiloApple.acento)) {
                                Text("Cambio de producto", color = EstiloApple.acento, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MiniCampoReal("Producto que devuelve", "Amoxicilina 500 mg × 1 (S/ 45.00)", false, Modifier.weight(1f))
                                MiniCampoReal("Producto nuevo que lleva", "Ibuprofeno 400 mg × 1 (S/ 45.00)", paso == 1, Modifier.weight(1f))
                            }
                            MiniCampoReal("Diferencia a cobrar o devolver", "S/ 0.00 · Cambio directo", false, Modifier.fillMaxWidth())
                        }
                        Surface(shape = CircleShape, color = if (confirmada) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                            Text(if (confirmada) "Cambio completado e impreso ✓" else "Confirmar Cambio", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── RESTO DE PANTALLAS REALES ──────────────── */

@Composable
private fun DemoPantallaPosReal(paso: Int, tap: Boolean, esCobro: Boolean) {
    ShellTabletReal(conSidebar = true, moduloActivoIdx = 0) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                val agregado = paso > 0 || (paso == 0 && tap)
                val cant = if (paso > 1 || (paso == 1 && tap)) 2 else 1
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, border = BorderStroke(if (paso == 0) 1.2.dp else 0.4.dp, if (paso == 0) EstiloApple.acento else EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(FeatherIcons.Search, null, tint = EstiloApple.acento, modifier = Modifier.size(13.dp))
                            Text("Paracetamol 500 mg...", color = EstiloApple.textoTitulo, fontSize = 11.sp)
                        }
                    }
                    if (agregado) {
                        Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, border = BorderStroke(if (paso == 1) 1.2.dp else 0.4.dp, if (paso == 1) EstiloApple.acento else EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Paracetamol 500 mg", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("Blíster × 10 · S/ 5.00 c/u", color = EstiloApple.textoSecundario, fontSize = 10.sp)
                                }
                                Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta) {
                                    Text(" −  $cant Blíster  + ", color = EstiloApple.acento, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("Escanea o busca un medicamento", color = EstiloApple.textoMuted, fontSize = 11.sp)
                        }
                    }
                }
            }

            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.42f).fillMaxHeight()) {
                val listoPos = if (!esCobro) (paso == 2 && tap) else (paso == 3 && tap)
                val totalTexto = if (paso > 1 || (paso == 1 && tap)) "S/ 10.00" else if (paso > 0 || (paso == 0 && tap)) "S/ 5.00" else "S/ 0.00"
                val esFactura = paso >= 2
                Column(modifier = Modifier.padding(12.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("Boleta" to !esFactura, "Factura" to esFactura, "Ticket" to false).forEach { (doc, act) ->
                                Surface(shape = CircleShape, color = if (act) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista) {
                                    Text(doc, color = if (act) EstiloApple.acento else EstiloApple.textoSecundario, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                        if (esFactura) MiniCampoReal("Cliente RUC", "20601234567 · Salud SAC", paso == 2, Modifier.fillMaxWidth())
                        Text("Total a cobrar", color = EstiloApple.textoSecundario, fontSize = 10.sp)
                        Text(totalTexto, color = EstiloApple.textoTitulo, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.acento.copy(alpha = 0.14f), border = BorderStroke(0.8.dp, EstiloApple.acento)) {
                                Text("Efectivo", color = EstiloApple.acento, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.fondoPista) {
                                Text("Yape / Mixto", color = EstiloApple.textoSecundario, fontSize = 9.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }
                    }
                    Surface(shape = CircleShape, color = if (listoPos) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                        Text(if (listoPos) "Cobrado $totalTexto ✓" else "Cobrar $totalTexto", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoPantallaEmisorApisunatReal(paso: Int, tap: Boolean, progreso: Float) {
    val rucOk = paso > 0 || (paso == 0 && (tap || progreso > 0.35f))
    val credOk = paso > 1 || (paso == 1 && (tap || progreso > 0.35f))
    val envOk = paso > 2 || (paso == 2 && (tap || progreso > 0.35f))
    val verificado = paso == 3 && tap

    ShellTabletReal(conSidebar = false) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Comprobantes  0", color = EstiloApple.textoSecundario, fontSize = 11.sp)
                    Text("Resumen", color = EstiloApple.textoSecundario, fontSize = 11.sp)
                }
                Surface(shape = CircleShape, color = if (verificado) EstiloApple.verde.copy(alpha = 0.14f) else EstiloApple.ambar.copy(alpha = 0.14f)) {
                    Text(if (verificado) "Emisor verificado ✓" else "Completar emisor", color = if (verificado) EstiloApple.verde else EstiloApple.ambar, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.57f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("IDENTIDAD TRIBUTARIA", color = EstiloApple.textoMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniCampoReal("RUC (11 dígitos)", if (rucOk) "20601234567" else "20XXXXXXXXX", paso == 0, Modifier.weight(1f))
                            MiniCampoReal("Razón social", if (rucOk) "FARMACIA SALUD SAC" else "Razón SUNAT", paso == 0, Modifier.weight(1.2f))
                        }
                        Text("CREDENCIALES APISUNAT", color = EstiloApple.textoMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniCampoReal("Persona ID", if (credOk) "per_94k28..." else "ID APISUNAT", paso == 1, Modifier.weight(1f))
                            MiniCampoReal("Persona Token", if (credOk) "••••••••••••" else "Token APISUNAT", paso == 1, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(shape = RoundedCornerShape(8.dp), color = if (envOk) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista, border = if (paso == 2) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = Modifier.weight(1f)) {
                                Text("Pruebas · B001/F001", color = if (envOk) EstiloApple.acento else EstiloApple.textoSecundario, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(7.dp))
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.fondoPista, modifier = Modifier.weight(1f)) {
                                Text("Producción SUNAT", color = EstiloApple.textoSecundario, fontSize = 9.5.sp, modifier = Modifier.padding(7.dp))
                            }
                        }
                    }
                }
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.43f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(12.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("LISTA DE VERIFICACIÓN SUNAT", color = EstiloApple.textoMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            MiniCheckLinea("RUC y Razón social", rucOk)
                            MiniCheckLinea("Persona ID y Token", credOk)
                            MiniCheckLinea("Ambiente y Series", envOk)
                            MiniCheckLinea("Conexión validada", verificado)
                        }
                        Surface(shape = CircleShape, color = if (verificado) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                            Text(if (verificado) "Conexión verificada ✓" else "Guardar y verificar conexión", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoPantallaMetodosPagoReal(paso: Int, tap: Boolean) {
    val activoEfectivo = paso > 1 || (paso >= 1 && tap)
    ShellTabletReal(conSidebar = false) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Métodos de cobro y pago", color = EstiloApple.textoTitulo, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta, border = BorderStroke(if (paso == 0) 1.2.dp else 0.5.dp, if (paso == 0) EstiloApple.acento else EstiloApple.bordeTarjeta)) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(FeatherIcons.MapPin, null, tint = EstiloApple.acento, modifier = Modifier.size(11.dp))
                        Text(if (paso == 0 && tap) "Sede Principal ✓" else "Sede Principal", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.35f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MiniCanalRiel("Efectivo", paso <= 1)
                        MiniCanalRiel("Yape", paso == 2)
                        MiniCanalRiel("Plin", false)
                        MiniCanalRiel("Tarjeta POS", false)
                    }
                }
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.65f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(14.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(if (paso == 2) "Yape en mostrador" else "Efectivo en caja", color = EstiloApple.textoTitulo, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            MiniSwitchReal("Habilitar en caja", "Disponible para cobrar hoy", activoEfectivo, paso >= 1)
                            if (paso == 2) MiniCampoReal("Número Yape / Titular", if (tap) "987 654 321 · Farmacia" else "Ingresa tu número", true, Modifier.fillMaxWidth())
                        }
                        Surface(shape = CircleShape, color = if (tap && paso == 2) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.align(Alignment.End)) {
                            Text(if (tap && paso == 2) "Guardado ✓" else "Guardar canal", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoPantallaTerminalImpresoraReal(paso: Int, tap: Boolean) {
    val emparejada = paso > 0 || (paso == 0 && tap)
    val ancho80 = paso > 1 || (paso == 1 && tap)
    val autoOn = paso == 2 && tap
    ShellTabletReal(conSidebar = false) {
        Surface(shape = RoundedCornerShape(16.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Terminal · Impresora térmica", color = EstiloApple.textoTitulo, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniFilaReal("XP-80 Thermal BT", if (emparejada) "Emparejada ✓" else "Tocar para vincular", emparejada, paso == 0)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniFilaReal("Ancho de papel", if (ancho80) "80 mm seleccionado ✓" else "80 mm / 58 mm", ancho80, paso == 1)
                        MiniSwitchReal("Imprimir al cobrar", "Ticket automático", autoOn, paso == 2)
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoPantallaReglasCajaReal(paso: Int, tap: Boolean) {
    ShellTabletReal(conSidebar = false) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.35f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniCanalRiel("Cobros y efectivo", false)
                    MiniCanalRiel("Descuentos", paso == 0)
                    MiniCanalRiel("Comprobantes", paso == 1)
                }
            }
            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.65f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tope de descuento sin clave", color = EstiloApple.textoTitulo, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Sin límite" to false, "Hasta 5%" to false, "Hasta 10%" to (paso == 0 || tap)).forEach { (txt, sel) ->
                            Surface(shape = CircleShape, color = if (sel) EstiloApple.acento else EstiloApple.fondoPista) {
                                Text(txt, color = if (sel) Color.White else EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                    MiniFilaReal("DNI obligatorio desde S/ 700", "Aplicado automáticamente ✓", true, paso == 1)
                }
            }
        }
    }
}

@Composable
private fun DemoPantallaPersonalReal(paso: Int, tap: Boolean) {
    ShellTabletReal(conSidebar = false) {
        Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(14.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nuevo colaborador", color = EstiloApple.textoTitulo, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cajero" to (paso == 0 && tap || paso > 0), "Vendedor" to false, "Admin" to false).forEach { (rol, sel) ->
                            Surface(shape = CircleShape, color = if (sel) EstiloApple.acento else EstiloApple.fondoPista) {
                                Text(rol, color = if (sel) Color.White else EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                    MiniCampoReal("Acceso sugerido", if (paso > 1 || (paso == 1 && tap)) "cajero@farmacia.com · Clave generada ✓" else "Tocar 'Sugerir acceso'", paso == 1, Modifier.fillMaxWidth())
                }
                Surface(shape = CircleShape, color = if (paso == 2 && tap) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.align(Alignment.End)) {
                    Text(if (paso == 2 && tap) "Cuenta creada ✓" else "Crear cuenta", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun DemoPantallaClientesReal(paso: Int, tap: Boolean) {
    ShellTabletReal(conSidebar = true, moduloActivoIdx = 3) {
        Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Clientes frecuentes", color = EstiloApple.textoTitulo, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                MiniCampoReal("DNI o RUC", if (paso == 0 && tap || paso > 0) "70458812 · María Pérez ✓" else "Registrar documento", paso == 0, Modifier.fillMaxWidth())
                MiniFilaReal("En caja POS", if (paso == 1 && tap) "Listo en 1 toque ✓" else "Aparece al escribir nombre/DNI", paso == 1 && tap, paso == 1)
            }
        }
    }
}

@Composable
private fun DemoPantallaAnaliticaReal(paso: Int, tap: Boolean) {
    val enReportes = paso >= 1
    ShellTabletReal(conSidebar = true, moduloActivoIdx = 3) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Cabecera fiel de Analítica y Reportes: tabs con subrayado + Noviembre 2026 + Actualizar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "Analítica",
                            color = if (!enReportes) EstiloApple.acento else EstiloApple.textoSecundario,
                            fontSize = 11.5.sp,
                            fontWeight = if (!enReportes) FontWeight.SemiBold else FontWeight.Medium
                        )
                        Box(
                            Modifier
                                .width(if (!enReportes) 18.dp else 0.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(if (!enReportes) EstiloApple.acento else Color.Transparent)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "Reportes",
                            color = if (enReportes) EstiloApple.acento else EstiloApple.textoSecundario,
                            fontSize = 11.5.sp,
                            fontWeight = if (enReportes) FontWeight.SemiBold else FontWeight.Medium
                        )
                        Box(
                            Modifier
                                .width(if (enReportes) 18.dp else 0.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(if (enReportes) EstiloApple.acento else Color.Transparent)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = EstiloApple.fondoPista,
                        border = BorderStroke(if (paso == 0 && tap) 1.dp else 0.5.dp, if (paso == 0 && tap) EstiloApple.acento else EstiloApple.bordeTarjeta)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(FeatherIcons.Calendar, null, tint = EstiloApple.textoTitulo, modifier = Modifier.size(10.dp))
                            Text(
                                if (paso == 0 && tap) "Noviembre 2026 ✓" else "Noviembre 2026 ▾",
                                color = EstiloApple.textoTitulo,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Surface(shape = CircleShape, color = EstiloApple.fondoPista) {
                        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                            Icon(FeatherIcons.RefreshCw, null, tint = EstiloApple.textoTitulo, modifier = Modifier.size(10.dp))
                        }
                    }
                }
            }

            if (!enReportes) {
                // Paso 0: TableroAnaliticaUnico fiel (4 KPI cards + Control de caja + Salud del inventario)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    MiniKpiAnaliticaCard("Ventas netas", "S/ 4,280.00", "28 ventas", EstiloApple.acento, Modifier.weight(1f))
                    MiniKpiAnaliticaCard("Ganancia neta", "S/ 1,343.92", "Margen 31.4%", EstiloApple.verde, Modifier.weight(1f))
                    MiniKpiAnaliticaCard("Flujo en caja", "S/ 3,920.00", "2 turnos cuadrados", EstiloApple.indigo, Modifier.weight(1f))
                    MiniKpiAnaliticaCard("Compras", "S/ 1,850.00", "Por pagar: S/ 420", EstiloApple.ambar, Modifier.weight(1f))
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Control de caja", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Ver turnos ›", color = EstiloApple.acento, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
                        }
                        MiniResumenLinea("Ingresos por ventas y cobros", "S/ 4,280.00")
                        HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.45f), thickness = 0.5.dp)
                        MiniResumenLinea("Salidas y gastos de caja", "S/ 360.00")
                        HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.45f), thickness = 0.5.dp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Diferencia acumulada", color = EstiloApple.textoSecundario, fontSize = 10.sp)
                            Text("S/ 0.00", color = EstiloApple.verde, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Salud del inventario", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                        MiniResumenLinea("Capital total en stock", "S/ 8,420.50")
                        HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.45f), thickness = 0.5.dp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Por vencer en 30 días", color = EstiloApple.textoSecundario, fontSize = 10.sp)
                            Text("S/ 180.00", color = EstiloApple.ambar, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.45f), thickness = 0.5.dp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Productos sin stock / bajo mínimo", color = EstiloApple.textoSecundario, fontSize = 10.sp)
                            Text("3", color = EstiloApple.rojo, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // Paso 1: VistaReporteMensualUnico fiel (cabecera Exportar Excel + rejilla 2x2 de reportes)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Reporte mensual · Noviembre 2026", color = EstiloApple.textoSecundario, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Surface(shape = CircleShape, color = EstiloApple.acento) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(FeatherIcons.Download, null, tint = Color.White, modifier = Modifier.size(10.dp))
                            Text("Exportar Excel", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MiniTarjetaReporteAnalitica("Resumen contable del mes", "S/ 1,343.92", "Ganancia neta · Margen 31.4%", EstiloApple.verde, destacado = tap, modifier = Modifier.weight(1f))
                    MiniTarjetaReporteAnalitica("Turnos y cierres de caja", "12 turnos", "Dif. acumulada S/ 0.00", EstiloApple.indigo, destacado = false, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MiniTarjetaReporteAnalitica("Ventas y comprobantes", "S/ 4,280.00", "28 comprobantes en el mes", EstiloApple.acento, destacado = false, modifier = Modifier.weight(1f))
                    MiniTarjetaReporteAnalitica("Compras a proveedores", "S/ 1,850.00", "4 facturas registradas", EstiloApple.ambar, destacado = false, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MiniKpiAnaliticaCard(
    titulo: String,
    valor: String,
    detalle: String,
    colorIcono: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(titulo, color = EstiloApple.textoSecundario, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(
                    modifier = Modifier.size(16.dp).clip(CircleShape).background(colorIcono.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(FeatherIcons.TrendingUp, null, tint = colorIcono, modifier = Modifier.size(9.dp))
                }
            }
            Text(valor, color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(detalle, color = EstiloApple.textoMuted, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MiniTarjetaReporteAnalitica(
    titulo: String,
    cifra: String,
    detalle: String,
    color: Color,
    destacado: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(if (destacado) 1.dp else 0.5.dp, if (destacado) EstiloApple.acento else EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(titulo, color = EstiloApple.textoSecundario, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
            Text(cifra, color = EstiloApple.textoTitulo, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(detalle, color = color, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/* ──────────────── PIEZAS MINI REUTILIZABLES ──────────────── */

@Composable
private fun MiniDenomFila(label: String, cant: String, subtotal: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = EstiloApple.textoTitulo, fontSize = 10.sp, modifier = Modifier.weight(1.2f))
        Surface(shape = CircleShape, color = EstiloApple.fondoPista) {
            Text(cant, color = EstiloApple.textoSecundario, fontSize = 9.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
        }
        Text(subtotal, color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
    }
    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
}

@Composable
private fun MiniResumenLinea(label: String, valor: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = EstiloApple.textoSecundario, fontSize = 10.sp)
        Text(valor, color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MiniVentaItemLista(serie: String, total: String, estado: String, alerta: Boolean, seleccionado: Boolean) {
    Surface(shape = RoundedCornerShape(9.dp), color = if (seleccionado) EstiloApple.acento.copy(alpha = 0.12f) else EstiloApple.fondoPista, border = if (seleccionado) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(serie, color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(estado, color = if (alerta) EstiloApple.rojo else EstiloApple.textoSecundario, fontSize = 9.sp)
            }
            Text(total, color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun MiniFilaReal(titulo: String, subtitulo: String, listo: Boolean, destacado: Boolean) {
    Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, border = if (destacado) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(titulo, color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitulo, color = if (listo) EstiloApple.verde else EstiloApple.textoSecundario, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(modifier = Modifier.size(17.dp).clip(CircleShape).background(if (listo) EstiloApple.verde else EstiloApple.fondoTarjeta), contentAlignment = Alignment.Center) {
                if (listo) Icon(FeatherIcons.Check, null, tint = Color.White, modifier = Modifier.size(10.dp))
            }
        }
    }
}

@Composable
private fun MiniCampoReal(etiqueta: String, valor: String, resaltado: Boolean, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(9.dp), color = EstiloApple.fondoPista, border = if (resaltado) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
            Text(etiqueta, color = EstiloApple.textoMuted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(valor, color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MiniCheckLinea(texto: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(modifier = Modifier.size(15.dp).clip(CircleShape).background(if (ok) EstiloApple.verde else EstiloApple.fondoPista), contentAlignment = Alignment.Center) {
            if (ok) Icon(FeatherIcons.Check, null, tint = Color.White, modifier = Modifier.size(9.dp))
        }
        Text(texto, color = if (ok) EstiloApple.textoTitulo else EstiloApple.textoSecundario, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MiniCanalRiel(nombre: String, seleccionado: Boolean) {
    Surface(shape = RoundedCornerShape(9.dp), color = if (seleccionado) EstiloApple.acento.copy(alpha = 0.12f) else Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(if (seleccionado) EstiloApple.acento else EstiloApple.textoMuted.copy(alpha = 0.4f)))
            Text(nombre, color = if (seleccionado) EstiloApple.acento else EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MiniSwitchReal(titulo: String, sub: String, on: Boolean, resaltado: Boolean) {
    Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, border = if (resaltado) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(titulo, color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, color = EstiloApple.textoSecundario, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(modifier = Modifier.size(width = 30.dp, height = 16.dp).clip(CircleShape).background(if (on) EstiloApple.verde else EstiloApple.fondoTarjeta).padding(2.dp), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color.White))
            }
        }
    }
}

@Composable
private fun MiniTarjetaFormato(titulo: String, detalle: String, color: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, modifier = modifier) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
            Text(titulo, color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detalle, color = color, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
