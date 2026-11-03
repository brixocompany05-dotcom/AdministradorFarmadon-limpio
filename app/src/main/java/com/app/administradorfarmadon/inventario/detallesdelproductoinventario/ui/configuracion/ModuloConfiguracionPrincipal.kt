package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleUnidades
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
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
    ubicacionesDisponibles: List<String>,
    onGuardarConfiguracion: (campos: Set<CampoConfiguracion>, ubicacion: String, stockMinimo: Double, activo: Boolean, diasAlertaVencimiento: Int, nuevoCodigo: String?, ubicacionSecundaria: String, fefoAutomatico: Boolean, onComplete: (Result<Unit>) -> Unit) -> Unit,
    onGenerarCodigoUnico: suspend () -> String = { "" },
    onVerificarDuplicadoCodigo: suspend (String) -> String? = { null },
    onMarcarEtiquetaImpresa: () -> Unit = {},
    isPrivileged: Boolean = true,
    onEliminarProducto: (motivo: String, onComplete: (Result<Unit>) -> Unit) -> Unit = { _, _ -> },
    onEliminadoExito: () -> Unit = {}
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
    var fefoState by remember(product.indice) { mutableStateOf(fichaInicial.fefo) }
    var activoState by remember(product.indice) { mutableStateOf(fichaInicial.activo) }
    var codigoState by remember(product.indice) { mutableStateOf(codigoOriginal) }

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
        if (fefoState == previa.fefo) fefoState = llegada.fefo
        if (activoState == previa.activo) activoState = llegada.activo
        if (codigoState.trim() == previa.codigo) codigoState = llegada.codigo
        baseServidor = llegada
    }

    fun persistir(
        campo: CampoConfiguracion? = null,
        nuevaUbicacion: String = ubicacionState,
        nuevaUbicacionSecundaria: String = ubicacionSecundariaState,
        nuevoStockMinimo: Double = stockMinimoState,
        nuevoActivo: Boolean = activoState,
        nuevosDias: Int = diasState,
        nuevoCodigo: String? = null,
        nuevoFefo: Boolean = fefoState,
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
        val cambioFefo = nuevoFefo != fefoState

        if (!forzar && estadoAuto != EstadoAutoGuardado.ERROR && !cambioCodigo && !cambioUbicacion && !cambioSecundaria && !cambioStock && !cambioActivo && !cambioDias && !cambioFefo) {
            return
        }

        ubicacionState = ubiLimpia
        ubicacionSecundariaState = secFinal
        stockMinimoState = nuevoStockMinimo
        activoState = nuevoActivo
        diasState = nuevosDias
        fefoState = nuevoFefo
        if (codigoAEnviar != null) codigoState = codigoAEnviar.trim()

        val camposAEnviar = pendientes + campoEfectivo
        estadoAuto = EstadoAutoGuardado.GUARDANDO
        mensajeError = null
        scope.launch {
            onGuardarConfiguracion(camposAEnviar, ubiLimpia, nuevoStockMinimo, nuevoActivo, nuevosDias, codigoAEnviar, secFinal, nuevoFefo) { res ->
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
                    mensajeError = TraductorErroresHumanos.traducir(res.exceptionOrNull(), "guardar la configuración").texto()
                }
            }
        }
    }

    val unidadMenu = product.inventarioPerfilUnidadSingular.ifBlank { product.empaque }.ifBlank { product.unidadBase }.ifBlank { product.inventarioPerfilUnidadContenido }.ifBlank { "Unidad" }
    val guardando = estadoAuto == EstadoAutoGuardado.GUARDANDO

    // ── FORMULARIO CONTINUO CENTRADO ESTILO APPLE SETTINGS ──
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Cabecera sutil con estado de autoguardado a la derecha
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "POLÍTICAS Y AJUSTES DEL PRODUCTO",
                    style = EstiloApple.tituloGrupo.copy(fontSize = 11.5.sp, letterSpacing = 0.5.sp),
                    color = EstiloApple.grisGrupo
                )
                AutoSaveBadge(
                    estado = estadoAuto,
                    mensajeError = mensajeError,
                    onReintentar = { persistir(forzar = true) }
                )
            }

            // ── SECCIÓN 1: UBICACIÓN Y LOGÍSTICA EN TIENDA ──
            SeccionUbicacionApple(
                ubicacionPrincipal = ubicacionState,
                ubicacionSecundaria = ubicacionSecundariaState,
                ubicacionesDisponibles = ubicacionesDisponibles,
                onUbicacionPrincipalChange = { persistir(CampoConfiguracion.UBICACION, nuevaUbicacion = it) },
                onUbicacionSecundariaChange = { persistir(CampoConfiguracion.UBICACION_SECUNDARIA, nuevaUbicacionSecundaria = it) },
                isGuardando = guardando
            )

            // ── SECCIÓN 2: CONTROL DE STOCK Y REABASTECIMIENTO ──
            SeccionControlStockApple(
                stockMinimo = stockMinimoState,
                stockTotal = product.stockDisponibleUnidades,
                unidad = unidadMenu,
                diasVencimiento = diasState,
                fefoAutomatico = fefoState,
                lotes = product.lotes,
                onStockMinimoChange = { persistir(CampoConfiguracion.STOCK_MINIMO, nuevoStockMinimo = it.coerceAtLeast(0.0)) },
                onDiasVencimientoChange = { persistir(CampoConfiguracion.VENCIMIENTO, nuevosDias = it) },
                onFefoChange = { persistir(CampoConfiguracion.FEFO, nuevoFefo = it) },
                isGuardando = guardando
            )

            // ── SECCIÓN 3: CÓDIGO DE BARRAS Y GÓNDOLA ──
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

            // ── SECCIÓN 4: OPERACIÓN EN CATÁLOGO ──
            SeccionOperacionCatalogoApple(
                isActivo = activoState,
                product = product,
                movements = movements,
                isPrivileged = isPrivileged,
                onActivoChange = { persistir(CampoConfiguracion.ACTIVO, nuevoActivo = it) },
                onEliminarProducto = onEliminarProducto,
                onEliminadoExito = onEliminadoExito,
                isGuardando = guardando
            )

            Spacer(modifier = Modifier.height(24.dp))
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
    val fefo: Boolean,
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
            fefo = p.fefoAutomatico,
            activo = p.activo,
            codigo = p.codigo.trim()
        )
    }
}
