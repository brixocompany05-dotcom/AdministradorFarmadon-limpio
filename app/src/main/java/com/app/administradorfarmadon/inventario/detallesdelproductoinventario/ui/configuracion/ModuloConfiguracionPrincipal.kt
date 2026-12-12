package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ProgresoBorrado
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.Edit3
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleUnidades
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalisisGeminiProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalizadorGeminiProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ConfiguracionAutomaticaProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.MotorAdaptativoProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResultadoAnalisisGemini
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.RitmoReposicion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.SugerenciaConfiguracionProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.CampoConfiguracion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Módulo 5: Configuración Operativa y Políticas de Inventario estilo Apple iPadOS.
 *
 * Formulario Agrupado Inset Continuo (Apple Settings HIG):
 * - Elimina la división en dos columnas con paneles vacíos y clics sucesivos.
 * - Centraliza toda la configuración del producto en un lienzo continuo y ergonómico (760dp máx).
 * - 4 secciones temáticas agrupadas: Ubicación, Control de Stock, Código de Barras y Operación.
 * - Autoguardado reactivo en tiempo real con protección de concurrencia y reintentos idempotentes.
 */
@Composable
fun ModuloConfiguracionPrincipal(
    product: MoldeProductos,
    movements: List<MovimientoInventario> = emptyList(),
    progresoBorrado: ProgresoBorrado? = null,
    movimientosVentana: List<MovimientoInventario> = emptyList(),
    ventanaCargando: Boolean = false,
    ventanaError: String? = null,
    ritmoProveedor: RitmoReposicion? = null,
    ritmoCargando: Boolean = false,
    ubicacionesDisponibles: List<String>,
    onGuardarConfiguracion: (campos: Set<CampoConfiguracion>, ubicacion: String, stockMinimo: Double, activo: Boolean, diasAlertaVencimiento: Int, nuevoCodigo: String?, ubicacionSecundaria: String, onComplete: (Result<Unit>) -> Unit) -> Unit,
    onCambiarConfiguracionAutomatica: (Boolean, (Result<Unit>) -> Unit) -> Unit = { _, _ -> },
    onAplicarConfiguracionAutomatica: (Double, Int, Double, Int, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onGenerarCodigoUnico: suspend () -> String = { "" },
    onVerificarDuplicadoCodigo: suspend (String) -> String? = { null },
    onMarcarEtiquetaImpresa: (Map<String, Int>) -> Unit = {},
    isPrivileged: Boolean = true,
    onEditarProducto: (() -> Unit)? = null,
    onSolicitarEliminarBorrado: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()

    // Foto del servidor con la que nacen los borradores de esta ficha. Es la base
    // para distinguir lo que esta persona escribió de lo que cambió otro equipo.
    val fichaInicial = remember(product.indice) { FichaConfiguracionServidor.desde(product) }

    // Borrador reactivo por producto (clave = id): lo que la persona escribe no
    // se borra cuando la escucha emite de nuevo; se resiembra al cambiar de ficha.
    val codigoOriginal = fichaInicial.codigo
    var ubicacionState by remember(product.indice) { mutableStateOf(fichaInicial.ubicacion) }
    var ubicacionSecundariaState by remember(product.indice) { mutableStateOf(fichaInicial.ubicacionSecundaria) }
    var stockMinimoState by remember(product.indice) { mutableStateOf(fichaInicial.stockMinimo) }
    var diasState by remember(product.indice) { mutableStateOf(fichaInicial.dias) }
    var activoState by remember(product.indice) { mutableStateOf(fichaInicial.activo) }
    var codigoState by remember(product.indice) { mutableStateOf(codigoOriginal) }
    var autoState by remember(product.indice) { mutableStateOf(product.configuracionAutomatica) }
    var autoAplicadoEnSesion by remember(product.indice) { mutableStateOf(false) }

    var codigoPendiente by remember(product.indice) { mutableStateOf<String?>(null) }
    var estadoAuto by remember { mutableStateOf(EstadoAutoGuardado.REPOSO) }
    var mensajeError by remember { mutableStateOf<String?>(null) }
    var ultimoCampo by remember(product.indice) { mutableStateOf<CampoConfiguracion?>(null) }
    var pendientes by remember(product.indice) { mutableStateOf(emptySet<CampoConfiguracion>()) }
    var baseServidor by remember(product.indice) { mutableStateOf(fichaInicial) }

    // Adopción reactiva de cambios en vivo sin pisar el trabajo escrito
    LaunchedEffect(product) {
        val llegada = FichaConfiguracionServidor.desde(product)
        val previa = baseServidor
        if (ubicacionState.trim() == previa.ubicacion) ubicacionState = llegada.ubicacion
        if (ubicacionSecundariaState.trim() == previa.ubicacionSecundaria) ubicacionSecundariaState = llegada.ubicacionSecundaria
        if (kotlin.math.abs(stockMinimoState - previa.stockMinimo) < 0.0001) stockMinimoState = llegada.stockMinimo
        if (diasState == previa.dias) diasState = llegada.dias
        if (activoState == previa.activo) activoState = llegada.activo
        if (codigoState.trim() == previa.codigo) codigoState = llegada.codigo
        baseServidor = llegada
        autoState = product.configuracionAutomatica
    }

    fun persistir(
        campo: CampoConfiguracion? = null,
        nuevaUbicacion: String = ubicacionState,
        nuevaUbicacionSecundaria: String = ubicacionSecundariaState,
        nuevoStockMinimo: Double = stockMinimoState,
        nuevoActivo: Boolean = activoState,
        nuevosDias: Int = diasState,
        nuevoCodigo: String? = null,
        camposExtra: Set<CampoConfiguracion> = emptySet(),
        forzar: Boolean = false
    ) {
        val campoEfectivo = campo ?: ultimoCampo ?: return
        ultimoCampo = campoEfectivo
        val codigoAEnviar = nuevoCodigo ?: if (CampoConfiguracion.CODIGO in pendientes) codigoPendiente else null
        val ubiLimpia = nuevaUbicacion.trim()
        val secFinal = if (nuevaUbicacionSecundaria.isBlank()) ""
        else if (nuevaUbicacionSecundaria.trim().equals(ubiLimpia, ignoreCase = true)) ""
        else nuevaUbicacionSecundaria.trim()

        val cambioCodigo = codigoAEnviar != null && codigoAEnviar.trim() != codigoState
        val cambioUbicacion = ubiLimpia != ubicacionState.trim()
        val cambioSecundaria = secFinal != ubicacionSecundariaState.trim()
        val cambioStock = kotlin.math.abs(nuevoStockMinimo - stockMinimoState) > 0.0001
        val cambioActivo = nuevoActivo != activoState
        val cambioDias = nuevosDias != diasState

        if (!forzar && estadoAuto != EstadoAutoGuardado.ERROR && !cambioCodigo && !cambioUbicacion && !cambioSecundaria && !cambioStock && !cambioActivo && !cambioDias) {
            return
        }

        // Si la persona cambia el mínimo o el aviso a mano, toma el control:
        // el ajuste automático se apaga para no volver a pisarle el valor.
        if (!forzar && autoState &&
            (campoEfectivo == CampoConfiguracion.STOCK_MINIMO || campoEfectivo == CampoConfiguracion.VENCIMIENTO)
        ) {
            autoState = false
            onCambiarConfiguracionAutomatica(false) { }
        }

        ubicacionState = ubiLimpia
        ubicacionSecundariaState = secFinal
        stockMinimoState = nuevoStockMinimo
        activoState = nuevoActivo
        diasState = nuevosDias
        if (codigoAEnviar != null) codigoState = codigoAEnviar.trim()

        val camposAEnviar = pendientes + campoEfectivo + camposExtra
        estadoAuto = EstadoAutoGuardado.GUARDANDO
        mensajeError = null
        scope.launch {
            onGuardarConfiguracion(camposAEnviar, ubiLimpia, nuevoStockMinimo, nuevoActivo, nuevosDias, codigoAEnviar, secFinal) { res ->
                if (res.isSuccess) {
                    pendientes = pendientes - camposAEnviar
                    if (CampoConfiguracion.CODIGO in camposAEnviar) codigoPendiente = null
                    if (pendientes.isEmpty()) {
                        estadoAuto = EstadoAutoGuardado.GUARDADO
                        scope.launch {
                            delay(2500)
                            if (estadoAuto == EstadoAutoGuardado.GUARDADO) estadoAuto = EstadoAutoGuardado.REPOSO
                        }
                    }
                } else {
                    pendientes = pendientes + camposAEnviar
                    if (codigoAEnviar != null) codigoPendiente = codigoAEnviar
                    estadoAuto = EstadoAutoGuardado.ERROR
                    AnalizadorGeminiProducto.invalidarCache(product.indice)
                    mensajeError = TraductorErroresHumanos.traducir(res.exceptionOrNull(), "guardar la configuración").texto()
                }
            }
        }
    }

    val unidadMenu = product.inventarioPerfilUnidadSingular.ifBlank { product.empaque }.ifBlank { product.unidadBase }.ifBlank { product.inventarioPerfilUnidadContenido }.ifBlank { "Unidad" }
    val guardando = estadoAuto == EstadoAutoGuardado.GUARDANDO

    // La sugerencia usa la ventana real de 30 días y el ritmo medido del
    // proveedor. Si el mes falló, no se calcula: se muestra la causa.
    val resumenAnalitico = remember(product, movimientosVentana, ventanaCargando, ventanaError) {
        if (ventanaCargando || ventanaError != null) null
        else AnaliticaRotacionHelper.calcular(product, movimientosVentana)
    }
    val sugerencia = remember(product, resumenAnalitico, ritmoProveedor) {
        resumenAnalitico?.let {
            ConfiguracionAutomaticaProducto.calcular(product, it, ritmoProveedor)
        }
    }

    var analisisGemini by remember(product.indice) { mutableStateOf<AnalisisGeminiProducto?>(null) }
    var analizandoGemini by remember(product.indice) { mutableStateOf(false) }
    var errorGemini by remember(product.indice) { mutableStateOf<String?>(null) }
    var geminiIniciadoParaProducto by remember(product.indice) { mutableStateOf(false) }
    var mostrarDiagnosticoEnVivo by remember(product.indice) { mutableStateOf(false) }
    var cardsEditandoDoctor by remember(product.indice) { mutableStateOf<Set<String>>(emptySet()) }

    val perfilLocal = remember(product, resumenAnalitico, ritmoProveedor) {
        resumenAnalitico?.let {
            val lead = ritmoProveedor?.tiempoReposicionDias ?: 0
            MotorAdaptativoProducto.evaluar(product, it, lead)
        }
    }

    fun ejecutarAnalisisGemini(forzar: Boolean = false) {
        val resumenActual = resumenAnalitico ?: return
        val perfil = perfilLocal ?: return
        val productoIdObjetivo = product.indice
        if (!forzar) {
            AnalizadorGeminiProducto.obtenerDeCache(product, resumenActual)?.let { cacheado ->
                analisisGemini = cacheado
                errorGemini = null
                return
            }
        }
        if (analizandoGemini) return
        analizandoGemini = true
        errorGemini = null
        scope.launch {
            val res = AnalizadorGeminiProducto.analizar(
                producto = product,
                resumen = resumenActual,
                ritmo = ritmoProveedor,
                perfil = perfil,
                movimientosRecientes = movimientosVentana.ifEmpty { movements },
                forzarReevaluacion = forzar
            )
            // Si la persona cambió de producto mientras Gemini respondía, ignoramos el resultado viejo.
            if (product.indice != productoIdObjetivo) return@launch
            when (res) {
                is ResultadoAnalisisGemini.Exito -> {
                    analisisGemini = res.analisis
                    errorGemini = null
                }
                is ResultadoAnalisisGemini.NoDisponible -> {
                    errorGemini = res.motivoHumano
                }
            }
            analizandoGemini = false
        }
    }

    fun aplicarRecomendacionDoctor(ia: AnalisisGeminiProducto) {
        if (guardando || cardsEditandoDoctor.isNotEmpty()) return
        val hayCambioStockOAlerta =
            kotlin.math.abs(ia.stockMinimoSugerido - stockMinimoState) > 0.001 ||
                ia.diasAlertaSugeridos != diasState
        if (!hayCambioStockOAlerta) return

        // Solo iluminamos la tarjeta que realmente cambia en la base de datos.
        cardsEditandoDoctor = setOf("STOCK_CONTROL")
        resumenAnalitico?.let {
            analisisGemini = AnalizadorGeminiProducto.registrarAplicacionEnCache(product, it, ia)
        }
        persistir(
            campo = CampoConfiguracion.STOCK_MINIMO,
            nuevoStockMinimo = ia.stockMinimoSugerido,
            nuevosDias = ia.diasAlertaSugeridos,
            camposExtra = setOf(CampoConfiguracion.VENCIMIENTO)
        )
        scope.launch {
            delay(1600)
            cardsEditandoDoctor = emptySet()
        }
    }

    LaunchedEffect(product.indice, resumenAnalitico != null, ritmoCargando) {
        if (resumenAnalitico != null && !ritmoCargando && !geminiIniciadoParaProducto) {
            geminiIniciadoParaProducto = true
            ejecutarAnalisisGemini(forzar = false)
        }
    }

    // Si la persona asigna la ubicación manualmente en la tarjeta derecha, el Doctor lo
    // refleja al instante sin gastar otra llamada a Gemini.
    LaunchedEffect(ubicacionState) {
        val actual = analisisGemini ?: return@LaunchedEffect
        if (ubicacionState.isNotBlank() && actual.sugerenciaUbicacion.isNotBlank()) {
            analisisGemini = actual.copy(
                sugerenciaUbicacion = "",
                diagnosticoHumano = "Todo en orden: alertas y ubicación listas.",
                razonamientoDatos = "El producto quedó configurado y listo para mostrador."
            )
        }
    }

    /**
     * Aplica la sugerencia como una sola escritura atómica de los dos campos.
     *
     * @param s Sugerencia calculada con datos reales.
     */
    fun aplicarSugerencia(s: SugerenciaConfiguracionProducto) {
        val minimo = s.stockMinimoBase ?: return
        val dias = s.diasAlertaVencimiento ?: return
        persistir(
            campo = CampoConfiguracion.STOCK_MINIMO,
            nuevoStockMinimo = minimo,
            nuevosDias = dias,
            camposExtra = setOf(CampoConfiguracion.VENCIMIENTO)
        )
    }

    // El ajuste automático ahora lo decide y aplica Gemini cuando la persona abre el Doctor en vivo.

    // ── FORMULARIO INTELIGENTE IPADOS (2 COLUMNAS EN TABLET HORIZONTAL / 1 COLUMNA EN PANTALLA ESTRECHA) ──
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val esTabletAncho = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AgenteAjustesVivoApple(
                unidad = product.empaque.ifBlank { "Unidad" },
                stockMinimoActual = stockMinimoState,
                diasVencimientoActual = diasState,
                perfilLocal = perfilLocal,
                analisisGemini = analisisGemini,
                analizando = analizandoGemini,
                aplicandoAjuste = cardsEditandoDoctor.isNotEmpty(),
                errorGemini = errorGemini,
                isGuardando = guardando,
                onAbrirDiagnostico = {
                    mostrarDiagnosticoEnVivo = true
                    if (analisisGemini == null && !analizandoGemini) {
                        ejecutarAnalisisGemini(forzar = false)
                    }
                },
                onAplicarRecomendacion = { ia -> aplicarRecomendacionDoctor(ia) }
            )

            OverlayDiagnosticoAgenteApple(
                visible = mostrarDiagnosticoEnVivo,
                nombreProducto = product.nombre.ifBlank { "Producto" },
                unidad = product.empaque.ifBlank { "Unidad" },
                stockMinimoActual = stockMinimoState,
                diasVencimientoActual = diasState,
                perfilLocal = perfilLocal,
                analisisGemini = analisisGemini,
                analizando = analizandoGemini,
                errorGemini = errorGemini,
                isGuardando = guardando,
                onCerrar = { mostrarDiagnosticoEnVivo = false },
                onReanalizar = { ejecutarAnalisisGemini(forzar = true) },
                onAplicarRecomendacion = { ia -> aplicarRecomendacionDoctor(ia) }
            )
            if (estadoAuto == EstadoAutoGuardado.ERROR) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutoSaveBadge(
                        estado = estadoAuto,
                        mensajeError = mensajeError,
                        onReintentar = { persistir(forzar = true) }
                    )
                }
            }

            if (esTabletAncho) {
                // ── VISTA TABLET HORIZONTAL: 2 COLUMNAS 52% / 48% ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // COLUMNA IZQUIERDA (52%): Alertas de stock y vencimiento + Catálogo y estado
                    Column(
                        modifier = Modifier.weight(0.52f),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        MarcoCardTrabajandoDoctorApple(trabajando = "STOCK_CONTROL" in cardsEditandoDoctor) {
                            SeccionControlStockApple(
                            stockMinimo = stockMinimoState,
                            stockTotal = product.stockDisponibleUnidades,
                            producto = product,
                            unidad = unidadMenu,
                            diasVencimiento = diasState,
                            sugerencia = sugerencia,
                            cargandoSugerencia = ventanaCargando || ritmoCargando,
                            errorSugerencia = ventanaError,
                            autoActivo = autoState,
                            onCambiarAuto = { nuevo ->
                                autoState = nuevo
                                onCambiarConfiguracionAutomatica(nuevo) { resultado ->
                                    if (resultado.isFailure) autoState = !nuevo
                                }
                            },
                            onAplicarSugerencia = { sugerencia?.let { aplicarSugerencia(it) } },
                            onStockMinimoChange = { persistir(CampoConfiguracion.STOCK_MINIMO, nuevoStockMinimo = it.coerceAtLeast(0.0)) },
                            onAjustarStockMinimo = { delta ->
                                persistir(
                                    CampoConfiguracion.STOCK_MINIMO,
                                    nuevoStockMinimo = (stockMinimoState + delta).coerceAtLeast(0.0)
                                )
                            },
                            onDiasVencimientoChange = { persistir(CampoConfiguracion.VENCIMIENTO, nuevosDias = it) },
                            isGuardando = guardando
                            )
                        }

                        if (isPrivileged && onEditarProducto != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(EstiloApple.fondoTarjeta)
                                .border(0.8.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(16.dp))
                                .clickable(onClick = onEditarProducto)
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Edit3,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Editar datos generales del producto",
                                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    text = "Nombre, categoría, principio activo y descripción",
                                    style = EstiloApple.cuerpoPequeno,
                                    color = FDColors.TextSecondary
                                )
                            }
                            Icon(
                                imageVector = FeatherIcons.ChevronRight,
                                contentDescription = null,
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    SeccionOperacionCatalogoApple(
                            isActivo = activoState,
                            product = product,
                            movements = movements,
                            progresoBorrado = progresoBorrado,
                            isPrivileged = isPrivileged,
                            onActivoChange = { persistir(CampoConfiguracion.ACTIVO, nuevoActivo = it) },
                            onSolicitarEliminarBorrado = onSolicitarEliminarBorrado,
                            
                            isGuardando = guardando
                        )
                    }

                    // COLUMNA DERECHA (48%): Ubicación en botica + Código y etiqueta térmica
                    Column(
                        modifier = Modifier.weight(0.48f),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        SeccionUbicacionApple(
                            ubicacionPrincipal = ubicacionState,
                            ubicacionSecundaria = ubicacionSecundariaState,
                            ubicacionesDisponibles = ubicacionesDisponibles,
                            onUbicacionPrincipalChange = { persistir(CampoConfiguracion.UBICACION, nuevaUbicacion = it) },
                            onUbicacionSecundariaChange = { persistir(CampoConfiguracion.UBICACION_SECUNDARIA, nuevaUbicacionSecundaria = it) },
                            isGuardando = guardando
                        )

                        SeccionCodigoBarrasApple(
                            producto = product.copy(
                                productoBase = product.productoBase.copy(codigo = codigoState),
                                loteInfo = product.loteInfo.copy(ubicacion = ubicacionState)
                            ),
                            codigoActual = codigoState,
                            onCodigoChange = { persistir(CampoConfiguracion.CODIGO, nuevoCodigo = it) },
                            onGenerarCodigoUnico = onGenerarCodigoUnico,
                            onVerificarDuplicadoCodigo = onVerificarDuplicadoCodigo,
                            onMarcarEtiquetaImpresa = onMarcarEtiquetaImpresa,
                            isGuardando = guardando
                        )
                    }
                }
            } else {
                // ── VISTA COMPACTA: COLUMNA ÚNICA CENTRADA ──
                Column(
                    modifier = Modifier
                        .widthIn(max = 700.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    MarcoCardTrabajandoDoctorApple(trabajando = "STOCK_CONTROL" in cardsEditandoDoctor) {
                        SeccionControlStockApple(
                        stockMinimo = stockMinimoState,
                        stockTotal = product.stockDisponibleUnidades,
                        producto = product,
                        unidad = unidadMenu,
                        diasVencimiento = diasState,
                        sugerencia = sugerencia,
                        cargandoSugerencia = ventanaCargando || ritmoCargando,
                        errorSugerencia = ventanaError,
                        autoActivo = autoState,
                        onCambiarAuto = { nuevo ->
                            autoState = nuevo
                            onCambiarConfiguracionAutomatica(nuevo) { resultado ->
                                if (resultado.isFailure) autoState = !nuevo
                            }
                        },
                        onAplicarSugerencia = { sugerencia?.let { aplicarSugerencia(it) } },
                        onStockMinimoChange = { persistir(CampoConfiguracion.STOCK_MINIMO, nuevoStockMinimo = it.coerceAtLeast(0.0)) },
                        onAjustarStockMinimo = { delta ->
                            persistir(
                                CampoConfiguracion.STOCK_MINIMO,
                                nuevoStockMinimo = (stockMinimoState + delta).coerceAtLeast(0.0)
                            )
                        },
                        onDiasVencimientoChange = { persistir(CampoConfiguracion.VENCIMIENTO, nuevosDias = it) },
                        isGuardando = guardando
                        )
                    }

                    MarcoCardTrabajandoDoctorApple(trabajando = "UBICACION" in cardsEditandoDoctor) {
                        SeccionUbicacionApple(
                            ubicacionPrincipal = ubicacionState,
                            ubicacionSecundaria = ubicacionSecundariaState,
                            ubicacionesDisponibles = ubicacionesDisponibles,
                            onUbicacionPrincipalChange = { persistir(CampoConfiguracion.UBICACION, nuevaUbicacion = it) },
                            onUbicacionSecundariaChange = { persistir(CampoConfiguracion.UBICACION_SECUNDARIA, nuevaUbicacionSecundaria = it) },
                            isGuardando = guardando
                        )
                    }

                    SeccionCodigoBarrasApple(
                        producto = product.copy(
                            productoBase = product.productoBase.copy(codigo = codigoState),
                            loteInfo = product.loteInfo.copy(ubicacion = ubicacionState)
                        ),
                        codigoActual = codigoState,
                        onCodigoChange = { persistir(CampoConfiguracion.CODIGO, nuevoCodigo = it) },
                        onGenerarCodigoUnico = onGenerarCodigoUnico,
                        onVerificarDuplicadoCodigo = onVerificarDuplicadoCodigo,
                        onMarcarEtiquetaImpresa = onMarcarEtiquetaImpresa,
                        isGuardando = guardando
                    )

                    if (isPrivileged && onEditarProducto != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(EstiloApple.fondoTarjeta)
                                .border(0.8.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(16.dp))
                                .clickable(onClick = onEditarProducto)
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Edit3,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Editar datos generales del producto",
                                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    text = "Nombre, categoría, principio activo y descripción",
                                    style = EstiloApple.cuerpoPequeno,
                                    color = FDColors.TextSecondary
                                )
                            }
                            Icon(
                                imageVector = FeatherIcons.ChevronRight,
                                contentDescription = null,
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    MarcoCardTrabajandoDoctorApple(trabajando = "MOSTRADOR" in cardsEditandoDoctor) {
                        SeccionOperacionCatalogoApple(
                            isActivo = activoState,
                            product = product,
                            movements = movements,
                            progresoBorrado = progresoBorrado,
                            isPrivileged = isPrivileged,
                            onActivoChange = { persistir(CampoConfiguracion.ACTIVO, nuevoActivo = it) },
                            onSolicitarEliminarBorrado = onSolicitarEliminarBorrado,
                            
                            isGuardando = guardando
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

/**
 * Valores vigentes de la ficha tal como los conoce el servidor.
 */
internal data class FichaConfiguracionServidor(
    val ubicacion: String,
    val ubicacionSecundaria: String,
    val stockMinimo: Double,
    val dias: Int,
    val activo: Boolean,
    val codigo: String
) {
    companion object {
        fun desde(p: MoldeProductos) = FichaConfiguracionServidor(
            ubicacion = p.ubicacion.trim(),
            ubicacionSecundaria = p.ubicacionSecundaria.trim(),
            stockMinimo = p.stockMinimoBase,
            dias = if (p.diasAlertaVencimiento in AlertaVencimiento.DIAS_AVISO_MINIMO..AlertaVencimiento.DIAS_AVISO_MAXIMO) {
                p.diasAlertaVencimiento
            } else {
                AlertaVencimiento.DIAS_AVISO_DEFECTO
            },
            activo = p.activo,
            codigo = p.codigo.trim()
        )
    }
}
