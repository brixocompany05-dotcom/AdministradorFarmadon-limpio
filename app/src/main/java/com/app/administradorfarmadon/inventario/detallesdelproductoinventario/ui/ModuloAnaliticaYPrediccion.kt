package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.Clock
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalisisGeminiDemanda
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalizadorGeminiDemanda
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.MotorDiagnosticoDemanda
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.MotorRecomendacionAnalitica
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProveedorHabitualProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResultadoGeminiDemanda
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.RitmoReposicion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica.AgenteDemandaVivoApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica.AsignarProveedorRapido
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica.CardRentabilidadYCapitalVisual
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica.PanelRecomendacionAnalitica
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica.ResumenLotesAnalitica
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica.SeccionTendenciaSemanal
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica.TableroMetricasProducto

/**
 * Módulo de Analítica de Demanda, en lenguaje iOS.
 *
 * Una sola pantalla, sin selectores: la persona ve la decisión, el estado del
 * stock, el tiempo del proveedor, el pronóstico de cada lote y la ganancia del
 * mes. El contenido se centra con un ancho máximo para no estirarse en tablet.
 *
 * @param product Producto analizado.
 * @param movements Historial del MES del producto (ventana real de 30 días,
 *   leída por fecha: ver `observarMovimientosVentana`).
 * @param movimientosCargando true mientras llega el historial.
 * @param periodoTruncado true cuando el tope de seguridad recortó el mes: se
 *   avisa en el encabezado para que nadie lea un mes a medias como mes completo.
 * @param errorLectura Causa real si el mes no se pudo leer (R28/F6).
 * @param ritmoProveedor Tiempo de reposición, ciclo de compra y variabilidad
 *   medidos de los pedidos reales del proveedor. Null mientras no haya
 *   historial: la tarjeta lo explica y no inventa cantidad.
 * @param errorRitmo Causa real si el ritmo no se pudo leer. Se muestra en vez
 *   de fingir que el proveedor no tiene historial (R28/F6).
 * @param ritmoCargando true mientras se miden los pedidos del proveedor.
 * @param onReintentar Vuelve a pedir el mes.
 * @param onVerDevoluciones Abre el Kardex filtrado por devoluciones.
 * @param onVerLote Abre el lote tocado en «Lotes y Stock».
 * @param onAjustarPrecio Lleva a «Precios y Presentaciones» para corregir el margen.
 * @param desgloseAbierto Estado del desglose, conservado al cambiar de pestaña.
 * @param semanaSeleccionada Semana elegida en el gráfico, conservada al volver.
 * @param scrollState Posición de lectura conservada al cambiar de pestaña.
 * @param proveedores Proveedores activos para asignar sin salir de la ficha.
 * @param cargandoProveedores true mientras se leen los proveedores.
 * @param asignandoProveedor true mientras se guarda el vínculo.
 * @param onNecesitaProveedores Pide la lista de proveedores al abrir el menú.
 * @param onAsignarProveedor Asigna el proveedor elegido al producto abierto.
 * @param onDefinirMinimo Lleva a los ajustes del producto para definir el mínimo.
 * @param modifier Modificador del módulo.
 */
@Composable
fun ModuloAnaliticaYPrediccion(
    product: MoldeProductos,
    movements: List<MovimientoInventario>,
    scrollState: ScrollState,
    movimientosCargando: Boolean = false,
    periodoTruncado: Boolean = false,
    errorLectura: String? = null,
    ritmoProveedor: RitmoReposicion? = null,
    ritmoCargando: Boolean = false,
    errorRitmo: String? = null,
    onReintentar: () -> Unit = {},
    onVerDevoluciones: () -> Unit = {},
    onVerLote: (String) -> Unit = {},
    onAjustarPrecio: () -> Unit = {},
    desgloseAbierto: Boolean = false,
    onDesgloseAbiertoChange: (Boolean) -> Unit = {},
    semanaSeleccionada: Int? = null,
    onSemanaSeleccionadaChange: (Int?) -> Unit = {},
    proveedores: List<Proveedor> = emptyList(),
    cargandoProveedores: Boolean = false,
    asignandoProveedor: Boolean = false,
    onNecesitaProveedores: () -> Unit = {},
    onAsignarProveedor: (Proveedor) -> Unit = {},
    onDefinirMinimo: () -> Unit = {},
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
    val recomendacion = remember(product, resumen, ritmoProveedor, errorRitmo, ritmoCargando) {
        MotorRecomendacionAnalitica.calcular(
            producto = product,
            resumen = resumen,
            ritmo = ritmoProveedor,
            falloRitmo = errorRitmo,
            cargandoRitmo = ritmoCargando
        )
    }
    val diagnosticoDemanda = remember(product, resumen, ritmoProveedor, movements) {
        MotorDiagnosticoDemanda.evaluar(
            producto = product,
            resumen = resumen,
            ritmo = ritmoProveedor,
            movimientos = movements
        )
    }

    var analisisGeminiDemanda by remember(product.indice, diagnosticoDemanda) {
        mutableStateOf(AnalizadorGeminiDemanda.obtenerDeCache(product, diagnosticoDemanda))
    }
    var analizandoGeminiDemanda by remember(product.indice) { mutableStateOf(false) }
    var geminiTerminadoParaHuella by remember(product.indice, diagnosticoDemanda) {
        mutableStateOf(AnalizadorGeminiDemanda.obtenerDeCache(product, diagnosticoDemanda) != null)
    }

    LaunchedEffect(product.indice, movimientosCargando, ritmoCargando, diagnosticoDemanda) {
        if (!movimientosCargando && !ritmoCargando) {
            val cached = AnalizadorGeminiDemanda.obtenerDeCache(product, diagnosticoDemanda)
            if (cached != null) {
                analisisGeminiDemanda = cached
                analizandoGeminiDemanda = false
                geminiTerminadoParaHuella = true
                return@LaunchedEffect
            }
            analizandoGeminiDemanda = true
            val pidObjetivo = product.indice
            val res = AnalizadorGeminiDemanda.analizar(product, resumen, diagnosticoDemanda)
            if (product.indice == pidObjetivo) {
                if (res is ResultadoGeminiDemanda.Exito) {
                    analisisGeminiDemanda = res.analisis
                }
                analizandoGeminiDemanda = false
                geminiTerminadoParaHuella = true
            }
        }
    }

    val esperandoAgenteDemanda = movimientosCargando || ritmoCargando ||
        analizandoGeminiDemanda || (!geminiTerminadoParaHuella && analisisGeminiDemanda == null)

    val simbolo = remember { MonedaHelper.simboloMoneda() }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        // El ancho máximo evita que las tarjetas se estiren en la tablet.
        val esCompacto = maxWidth < 700.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1100.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── 1. ANÁLISIS DE DEMANDA Y PEDIDO PRECARGADO ──
            AgenteDemandaVivoApple(
                producto = product,
                diagnostico = diagnosticoDemanda,
                analisisGemini = analisisGeminiDemanda,
                analizando = esperandoAgenteDemanda,
                proveedores = proveedores,
                cargandoProveedores = cargandoProveedores,
                asignandoProveedor = asignandoProveedor,
                onNecesitaProveedores = onNecesitaProveedores,
                onAsignarProveedor = onAsignarProveedor,
                onAjustarPrecio = onAjustarPrecio
            )

            // ── 1B. INDICADORES CLAVE DE DEMANDA Y COBERTURA ──
            TableroMetricasProducto(
                resumen = resumen,
                producto = product,
                ritmo = ritmoProveedor,
                ritmoCargando = ritmoCargando,
                errorRitmo = errorRitmo,
                esCompacto = esCompacto,
                onVerDevoluciones = onVerDevoluciones
            )

            // ── 2. GRID VISUAL VÍVIDO TIPO APPLE (RENTABILIDAD, DEMANDA Y LOTES) ──
            if (esCompacto) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    CardRentabilidadYCapitalVisual(
                        resumen = resumen,
                        producto = product,
                        simbolo = simbolo,
                        onAjustarPrecio = onAjustarPrecio
                    )
                    SeccionTendenciaSemanal(
                        resumen = resumen,
                        onVerDevoluciones = onVerDevoluciones,
                        semanaSeleccionada = semanaSeleccionada,
                        onSemanaSeleccionadaChange = onSemanaSeleccionadaChange
                    )
                    ResumenLotesAnalitica(
                        lotes = resumen.lotesAnalizados,
                        producto = product,
                        simbolo = simbolo,
                        onVerLote = onVerLote
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(0.46f),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CardRentabilidadYCapitalVisual(
                            resumen = resumen,
                            producto = product,
                            simbolo = simbolo,
                            onAjustarPrecio = onAjustarPrecio
                        )
                    }
                    Column(
                        modifier = Modifier.weight(0.54f),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SeccionTendenciaSemanal(
                            resumen = resumen,
                            onVerDevoluciones = onVerDevoluciones,
                            semanaSeleccionada = semanaSeleccionada,
                            onSemanaSeleccionadaChange = onSemanaSeleccionadaChange
                        )
                        ResumenLotesAnalitica(
                            lotes = resumen.lotesAnalizados,
                            producto = product,
                            simbolo = simbolo,
                            onVerLote = onVerLote
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
        }
    }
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
                    text = "Leyendo tus ventas",
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Cruzando ventas, devoluciones y vencimientos.",
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}
