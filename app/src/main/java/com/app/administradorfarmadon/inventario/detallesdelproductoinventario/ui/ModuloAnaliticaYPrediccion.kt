package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.Clock
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica.IndicadoresEjecutivosProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica.PanelComportamientoComercial
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica.TablaProyeccionLotes

/**
 * Modos de visualización analítica (dos lecturas del mismo producto).
 */
enum class ModoAnalitica {
    PULSO_COMERCIAL,
    RADAR_LOTES
}

/**
 * Módulo de Analítica de Demanda y Proyección por Lotes, en lenguaje iOS.
 *
 * La pantalla se lee como una página de Ajustes de iOS, de arriba hacia abajo:
 * 1. Título grande y la base del cálculo (qué periodo se está mirando).
 * 2. Veredicto de salud del producto y sus tres indicadores clave.
 * 3. Control segmentado para alternar entre el pulso comercial y el radar de
 *    lotes, con el contenido animado para que el cambio se sienta fluido.
 *
 * En pantalla ancha conviven dos columnas; en pantalla estrecha todo se apila
 * para que ninguna cifra ni texto se corte.
 *
 * @param product Producto analizado.
 * @param movements Historial del MES del producto (ventana real de 30 días,
 *   leída por fecha: ver `observarMovimientosVentana`).
 * @param movimientosCargando true mientras llega el historial.
 * @param periodoTruncado true cuando el tope de seguridad recortó el mes: se
 *   avisa en el encabezado para que nadie lea un mes a medias como mes completo.
 * @param errorLectura Causa real si el mes no se pudo leer (R28/F6).
 * @param onReintentar Vuelve a pedir el mes.
 * @param modifier Modificador del módulo.
 */
@Composable
fun ModuloAnaliticaYPrediccion(
    product: MoldeProductos,
    movements: List<MovimientoInventario>,
    movimientosCargando: Boolean = false,
    periodoTruncado: Boolean = false,
    errorLectura: String? = null,
    onReintentar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Un mes que no se pudo leer NO es un mes sin ventas (R28/F6): se dice la
    // causa real con su salida, en vez de dibujar cuatro semanas en cero.
    if (errorLectura != null) {
        EnterpriseEmptyState(
            icon = Icons.Outlined.CloudOff,
            title = "No se pudo leer el mes completo",
            description = errorLectura,
            buttonText = "Reintentar",
            onAction = onReintentar
        )
        return
    }

    if (movimientosCargando && movements.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PanelCargandoAnalitica()
        }
        return
    }

    val resumen = remember(product, movements) {
        AnaliticaRotacionHelper.calcular(product, movements)
    }

    val simbolo = remember { MonedaHelper.simboloMoneda() }
    var modoActual by remember { mutableStateOf(ModoAnalitica.PULSO_COMERCIAL) }

    // Paginación determinista de 5 en 5 lotes para el Radar
    val tamanoPagina = 5
    val totalLotes = resumen.lotesAnalizados.size
    val totalPaginas = remember(totalLotes) { (totalLotes + tamanoPagina - 1) / tamanoPagina.coerceAtLeast(1) }
    var paginaActual by remember(totalLotes) { mutableIntStateOf(0) }
    val paginaValida = paginaActual.coerceIn(0, (totalPaginas - 1).coerceAtLeast(0))

    val lotesPagina = remember(resumen.lotesAnalizados, paginaValida) {
        if (totalLotes == 0) emptyList()
        else resumen.lotesAnalizados.drop(paginaValida * tamanoPagina).take(tamanoPagina)
    }

    val scrollState = rememberScrollState()

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // A partir de aquí el ancho manda: en columnas anchas hay dos columnas,
        // en teléfono todo se apila (nada de hacinamiento).
        val esCompacto = maxWidth < 640.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── 1. TÍTULO Y BASE DEL CÁLCULO ──
            EncabezadoAnalitica(periodoTruncado = periodoTruncado)

            // ── 2. VEREDICTO E INDICADORES ──
            IndicadoresEjecutivosProducto(
                resumen = resumen,
                simbolo = simbolo,
                esCompacto = esCompacto
            )

            // ── 3. CONTROL SEGMENTADO DE LOS DOS MODOS ──
            SelectorPestanasAnalitica(
                modoSeleccionado = modoActual,
                onSeleccionarModo = { modoActual = it },
                totalLotes = totalLotes,
                hayRiesgoMerma = resumen.totalDineroEnRiesgo > 0.01
            )

            // ── 4. CONTENIDO DINÁMICO ANIMADO ──
            AnimatedContent(
                targetState = modoActual,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
                },
                label = "TransicionModoAnalitica"
            ) { modo ->
                when (modo) {
                    ModoAnalitica.PULSO_COMERCIAL -> {
                        PanelComportamientoComercial(
                            resumen = resumen,
                            simbolo = simbolo,
                            esCompacto = esCompacto
                        )
                    }
                    ModoAnalitica.RADAR_LOTES -> {
                        TablaProyeccionLotes(
                            lotes = lotesPagina,
                            totalLotes = totalLotes,
                            paginaActual = paginaValida,
                            totalPaginas = totalPaginas,
                            onPaginaAnterior = { if (paginaValida > 0) paginaActual = paginaValida - 1 },
                            onPaginaSiguiente = { if (paginaValida < totalPaginas - 1) paginaActual = paginaValida + 1 },
                            simbolo = simbolo,
                            esCompacto = esCompacto
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
        }
    }
}

/**
 * Título grande de la pantalla, el periodo que se está mirando y una frase
 * que explica de entrada qué se va a ver.
 *
 * @param periodoTruncado true si el tope de seguridad recortó el mes; se avisa
 *   aquí mismo para que nadie lea unas semanas cortas como mes completo (R3).
 */
@Composable
private fun EncabezadoAnalitica(periodoTruncado: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Analítica de demanda",
                style = EstiloApple.tituloGrande,
                color = FDColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            InsigniaCapsula(
                texto = if (periodoTruncado) "30 días · parcial" else "Últimos 30 días",
                color = if (periodoTruncado) EstiloApple.ambar else FDColors.TextSecondary
            )
        }
        Text(
            text = "Cómo se ha movido este producto y qué lote vence primero.",
            style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
        )
        if (periodoTruncado) {
            Text(
                text = "El mes tiene más movimientos de los que se pueden traer de una vez: las semanas más antiguas pueden salir cortas.",
                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                color = EstiloApple.ambar
            )
        }
    }
}

/**
 * Control segmentado de iOS para elegir la lectura de la analítica.
 *
 * @param modoSeleccionado Modo visible ahora mismo.
 * @param onSeleccionarModo Aviso al cambiar de modo.
 * @param totalLotes Cuántos lotes se analizan en el radar.
 * @param hayRiesgoMerma true cuando hay capital en riesgo (avisa en rojo).
 */
@Composable
private fun SelectorPestanasAnalitica(
    modoSeleccionado: ModoAnalitica,
    onSeleccionarModo: (ModoAnalitica) -> Unit,
    totalLotes: Int,
    hayRiesgoMerma: Boolean
) {
    SegmentoAppleControl(
        segmentos = listOf(
            SegmentoApple(
                clave = ModoAnalitica.PULSO_COMERCIAL.name,
                etiqueta = "Pulso comercial"
            ),
            SegmentoApple(
                clave = ModoAnalitica.RADAR_LOTES.name,
                etiqueta = "Radar de lotes",
                conteo = totalLotes,
                colorAlerta = if (hayRiesgoMerma) EstiloApple.rojo else null
            )
        ),
        seleccionado = modoSeleccionado.name,
        onSeleccion = { clave ->
            onSeleccionarModo(
                if (clave == ModoAnalitica.RADAR_LOTES.name) ModoAnalitica.RADAR_LOTES else ModoAnalitica.PULSO_COMERCIAL
            )
        },
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Indicador sutil de carga analítica para evitar brincos visuales o alertas
 * de quiebra falsas mientras Firestore descarga y consolida el historial.
 *
 * También lo usa el reporte de Mermas mientras llega el mismo mes, para que
 * las dos pestañas cuenten la espera igual.
 */
@Composable
internal fun PanelCargandoAnalitica(modifier: Modifier = Modifier) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.Clock,
                        contentDescription = null,
                        tint = EstiloApple.grisIcono,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Consolidando rotación y ventas",
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Cruzando salidas en mostrador, devoluciones y proyección de caducidad.",
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}
