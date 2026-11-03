package com.app.administradorfarmadon.inventario.editarproductosinventario.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.GuardasCrearProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.FocosCrearProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.CampoActivoCrearProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.PanelStudioAsistenteYTeclado
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.recibeTecladoFisico
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.tecladoFisicoCrearProducto
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoViewModel
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EstadoGuardadoEdicion
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes.BotonGuardarProductoEditarApple
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes.CabeceraEditarProductoApple
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes.EditarFormularioPanel
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes.EditarResumenPanel
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes.FormularioEditarProductoAppleLindo
import kotlinx.coroutines.launch

/**
 * Pantalla de Edición de Producto con el lenguaje visual de Apple (iOS / iPadOS).
 *
 * Comparte armazón, grupos modulares Inset Grouped y acciones con Crear Producto:
 * la persona pasa de una pantalla a la otra sin cambiar de idioma visual (R13).
 */
@Composable
fun EditarProductoScreen(
    productoId: String,
    viewModel: EditarProductoViewModel,
    onNavigateBack: () -> Unit,
    onSuccess: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val configuracion = LocalConfiguration.current
    val mostrarPanelLateral = (configuracion.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        configuracion.screenWidthDp >= 600) ||
        configuracion.screenWidthDp >= 720
    var showDiscardDialog by remember { mutableStateOf(false) }
    var mostrarAvisoGuardando by remember { mutableStateOf(false) }
    var campoActivo by remember { mutableStateOf(CampoActivoCrearProducto.NOMBRE) }
    var busquedaCategoria by rememberSaveable { mutableStateOf("") }
    var busquedaPrincipio by rememberSaveable { mutableStateOf("") }
    var indiceConcentracionAdicionalActivo by remember { mutableStateOf<Int?>(null) }
    var bannerCodigoEscaneado by remember { mutableStateOf<String?>(null) }
    val focos = remember { FocosCrearProducto() }
    val alcance = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    LaunchedEffect(productoId) {
        viewModel.init(productoId)
    }

    // El aviso verde de la pistola se apaga solo tras unos segundos (igual que en Crear).
    LaunchedEffect(bannerCodigoEscaneado) {
        if (bannerCodigoEscaneado != null) {
            kotlinx.coroutines.delay(2400)
            bannerCodigoEscaneado = null
        }
    }

    fun valorConcentracionActivo(): String {
        val indice = indiceConcentracionAdicionalActivo
        val actual = viewModel.uiState.value.let {
            if (indice != null) it.principiosActivosAdicionales.getOrNull(indice)?.concentracion.orEmpty()
            else it.concentracionFarmaceutica
        }
        return GuardasCrearProducto.valorConcentracion(actual)
    }

    fun escribirValorConcentracion(nuevo: String) {
        val indice = indiceConcentracionAdicionalActivo
        val estadoActual = viewModel.uiState.value
        if (indice != null && indice in estadoActual.principiosActivosAdicionales.indices) {
            val actual = estadoActual.principiosActivosAdicionales[indice].concentracion
            viewModel.onConcentracionPrincipioAdicionalChanged(
                indice,
                GuardasCrearProducto.concentracionConValor(actual, nuevo)
            )
        } else {
            viewModel.onConcentracionFarmaceuticaChanged(
                GuardasCrearProducto.concentracionConValor(
                    estadoActual.concentracionFarmaceutica,
                    nuevo
                )
            )
        }
    }

    fun activarCampo(campo: CampoActivoCrearProducto) {
        campoActivo = campo
        alcance.launch {
            when (campo) {
                CampoActivoCrearProducto.NOMBRE -> focos.nombreVista.bringIntoView()
                CampoActivoCrearProducto.CATEGORIA -> focos.categoria.bringIntoView()
                CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
                CampoActivoCrearProducto.CONCENTRACION,
                CampoActivoCrearProducto.FORMA_FARMACEUTICA,
                CampoActivoCrearProducto.LABORATORIO,
                CampoActivoCrearProducto.REGISTRO_SANITARIO -> focos.farmaceutico.bringIntoView()
                CampoActivoCrearProducto.PRESENTACION -> focos.presentacion.bringIntoView()
                CampoActivoCrearProducto.CODIGO_BARRAS -> focos.codigoBarras.bringIntoView()
            }
        }
    }

    fun onTeclaPulsada(char: String) {
        val estadoActual = viewModel.uiState.value
        if (campoActivo == CampoActivoCrearProducto.CATEGORIA) {
            busquedaCategoria += char
            return
        }
        if (campoActivo == CampoActivoCrearProducto.PRINCIPIO_ACTIVO) {
            busquedaPrincipio += char
            return
        }
        if (!campoActivo.aceptaTextoLibre) return
        when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE -> viewModel.onNombreChanged(estadoActual.nombre + char)
            CampoActivoCrearProducto.CONCENTRACION -> escribirValorConcentracion(valorConcentracionActivo() + char)
            CampoActivoCrearProducto.CODIGO_BARRAS -> viewModel.onCodigoBarrasChanged(estadoActual.codigoBarras + char)
            CampoActivoCrearProducto.LABORATORIO -> viewModel.onLaboratorioChanged(estadoActual.laboratorio + char)
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> viewModel.onRegistroSanitarioChanged(estadoActual.registroSanitario + char)
            CampoActivoCrearProducto.PRESENTACION -> if (!estadoActual.hasStockOrHistory) viewModel.onCantidadContenidoChanged(estadoActual.cantidadContenido + char)
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
            CampoActivoCrearProducto.FORMA_FARMACEUTICA,
            CampoActivoCrearProducto.CATEGORIA -> Unit
        }
    }

    fun onBorrarPulsado() {
        val estadoActual = viewModel.uiState.value
        if (campoActivo == CampoActivoCrearProducto.CATEGORIA) {
            if (busquedaCategoria.isNotEmpty()) busquedaCategoria = busquedaCategoria.dropLast(1)
            return
        }
        if (campoActivo == CampoActivoCrearProducto.PRINCIPIO_ACTIVO) {
            if (busquedaPrincipio.isNotEmpty()) busquedaPrincipio = busquedaPrincipio.dropLast(1)
            return
        }
        if (!campoActivo.aceptaTextoLibre) return
        when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE -> if (estadoActual.nombre.isNotEmpty()) viewModel.onNombreChanged(estadoActual.nombre.dropLast(1))
            CampoActivoCrearProducto.CONCENTRACION -> {
                val actual = valorConcentracionActivo()
                if (actual.isNotEmpty()) escribirValorConcentracion(actual.dropLast(1))
            }
            CampoActivoCrearProducto.CODIGO_BARRAS -> if (estadoActual.codigoBarras.isNotEmpty()) viewModel.onCodigoBarrasChanged(estadoActual.codigoBarras.dropLast(1))
            CampoActivoCrearProducto.LABORATORIO -> if (estadoActual.laboratorio.isNotEmpty()) viewModel.onLaboratorioChanged(estadoActual.laboratorio.dropLast(1))
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> if (estadoActual.registroSanitario.isNotEmpty()) viewModel.onRegistroSanitarioChanged(estadoActual.registroSanitario.dropLast(1))
            CampoActivoCrearProducto.PRESENTACION -> if (!estadoActual.hasStockOrHistory && estadoActual.cantidadContenido.isNotEmpty()) viewModel.onCantidadContenidoChanged(estadoActual.cantidadContenido.dropLast(1))
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
            CampoActivoCrearProducto.FORMA_FARMACEUTICA,
            CampoActivoCrearProducto.CATEGORIA -> Unit
        }
    }

    fun onSiguienteCampoPulsado() {
        val siguiente = when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE -> CampoActivoCrearProducto.CATEGORIA
            CampoActivoCrearProducto.CATEGORIA -> if (state.esMedicamento) CampoActivoCrearProducto.PRINCIPIO_ACTIVO else CampoActivoCrearProducto.PRESENTACION
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> CampoActivoCrearProducto.CONCENTRACION
            CampoActivoCrearProducto.CONCENTRACION -> CampoActivoCrearProducto.FORMA_FARMACEUTICA
            CampoActivoCrearProducto.FORMA_FARMACEUTICA -> CampoActivoCrearProducto.LABORATORIO
            CampoActivoCrearProducto.LABORATORIO -> CampoActivoCrearProducto.REGISTRO_SANITARIO
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> CampoActivoCrearProducto.PRESENTACION
            CampoActivoCrearProducto.PRESENTACION -> CampoActivoCrearProducto.CODIGO_BARRAS
            CampoActivoCrearProducto.CODIGO_BARRAS -> CampoActivoCrearProducto.NOMBRE
        }
        activarCampo(siguiente)
    }

    /**
     * La pistola física disparó: el código va directo al campo de código de
     * barras (esté donde esté el cursor) y se confirma con el aviso verde.
     * La verificación de duplicados arranca sola desde la puerta única
     * [viewModel.onCodigoBarrasChanged].
     */
    fun onCodigoEscaneado(codigo: String) {
        bannerCodigoEscaneado = codigo
        viewModel.onCodigoBarrasChanged(codigo)
    }

    fun intentarVolver() {
        if (debeAvisarSalidaDuranteGuardado(state.estadoGuardado)) {
            mostrarAvisoGuardando = true
            return
        }
        if (state.estadoGuardado == EstadoGuardadoEdicion.EXITO) {
            onSuccess()
        } else if (state.isAnyFieldChanged) {
            showDiscardDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler {
        intentarVolver()
    }

    // Todo lo visible (incluidos los diálogos) va directo, sin envolturas.
    // Aviso al intentar salir mientras se guarda: informa, no deja salir a ciegas.
    if (mostrarAvisoGuardando) {
        DialogoAccionApple(
            icono = Icons.Outlined.WarningAmber,
            colorIcono = EstiloApple.ambar,
            titulo = "Espera un momento",
            mensaje = "Estamos guardando los cambios de la ficha. En unos segundos podrás salir sin perder nada.",
            onCerrar = { mostrarAvisoGuardando = false },
            textoPrincipal = "Entendido",
            onPrincipal = { mostrarAvisoGuardando = false }
        )
    }

    // Diálogo de confirmación al descartar cambios
    if (showDiscardDialog) {
        DialogoAccionApple(
            icono = Icons.Outlined.WarningAmber,
            colorIcono = EstiloApple.ambar,
            titulo = "¿Descartar cambios no guardados?",
            mensaje = "Has modificado información en la ficha del producto. Si sales ahora, los cambios se perderán.",
            onCerrar = { showDiscardDialog = false },
            textoPrincipal = "Seguir editando",
            onPrincipal = { showDiscardDialog = false },
            textoSecundario = "Descartar y salir",
            onSecundario = {
                showDiscardDialog = false
                onNavigateBack()
            },
            colorSecundario = EstiloApple.rojo
        )
    }

    // Aviso por nombre muy parecido (typo de 2 letras): no bloquea solo.
    state.parecidoPorConfirmar?.let { similar ->
        DialogoAccionApple(
            icono = Icons.Outlined.WarningAmber,
            colorIcono = EstiloApple.ambar,
            titulo = "Se parece a un producto que ya tienes",
            mensaje = "\"${similar.descripcionVisible()}\". Si es el mismo producto con otro nombre, revisa el nombre. Si es de otro laboratorio, indícalo en la ficha. Si es distinto, confirma para guardar.",
            onCerrar = { viewModel.descartarParecido() },
            textoPrincipal = "Revisar el nombre",
            onPrincipal = { viewModel.descartarParecido() },
            textoSecundario = "Es un producto distinto, guardar",
            onSecundario = { viewModel.confirmarParecidoYGuardar() }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            // Teclado físico: el panel escribe en el campo activo por los mismos
            // caminos que en Crear Producto; la pistola va directo al código.
            // Se apaga con un diálogo encima o mientras se guarda.
            .recibeTecladoFisico(
                reclamarDeNuevo = listOf(
                    showDiscardDialog,
                    mostrarAvisoGuardando,
                    state.parecidoPorConfirmar,
                    state.estadoGuardado
                )
            )
            .tecladoFisicoCrearProducto(
                habilitado = !showDiscardDialog &&
                    !mostrarAvisoGuardando &&
                    state.parecidoPorConfirmar == null &&
                    state.estadoGuardado == EstadoGuardadoEdicion.IDLE,
                onTexto = ::onTeclaPulsada,
                onBorrar = ::onBorrarPulsado,
                onSiguiente = ::onSiguienteCampoPulsado,
                onCodigoEscaneado = ::onCodigoEscaneado,
                onRetirarEcoDirecto = ::onBorrarPulsado
            )
            .background(EstiloApple.fondoAgrupado)
    ) {
        // Pill verde: la pistola dejó el código asignado.
        BannerCodigoEscaneadoApple(
            codigo = bannerCodigoEscaneado,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp)
                .zIndex(10f)
        )

        Column(modifier = Modifier.fillMaxSize()) {

            // ── 1. CABECERA APPLE CON ISLA DINÁMICA Y GUARDAR ──
            CabeceraEditarProductoApple(
                onCerrar = ::intentarVolver,
                estado = state,
                mostrarGuardar = state.estadoGuardado == EstadoGuardadoEdicion.IDLE,
                onGuardar = viewModel::guardarCambios,
                onCambiarModoMedicamento = viewModel::onCambiarModoMedicamento
            )

            LineaFina()

            // ── 2. MESA DE TRABAJO WORKSTATION APPLE STUDIO ──
            Box(modifier = Modifier.fillMaxSize()) {
                if (state.isLoading) {
                    EsqueletoCargaFicha(modifier = Modifier.fillMaxSize())
                } else if (state.estadoGuardado == EstadoGuardadoEdicion.IDLE) {
                    if (mostrarPanelLateral) {
                        // Tablet Horizontal: Workstation Studio Pro con Teclado Flotante Independiente
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(scrollState)
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                FormularioEditarProductoAppleLindo(
                                    state = state,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    indiceConcentracionAdicionalActivo = indiceConcentracionAdicionalActivo,
                                    esModoHorizontal = true,
                                    onCambiarCampoActivo = ::activarCampo,
                                    onActivarConcentracion = { indice ->
                                        activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                                        indiceConcentracionAdicionalActivo = indice
                                    },
                                    onQuitarPrincipioAdicional = viewModel::onQuitarPrincipioActivoAdicional,
                                    onQuitarPrincipioPrincipal = viewModel::onLimpiarPrincipioActivoPrincipal,
                                    onConcentracionChange = viewModel::onConcentracionFarmaceuticaChanged,
                                    onConcentracionAdicionalChange = viewModel::onConcentracionPrincipioAdicionalChanged,
                                    onEmpaqueChange = viewModel::onEmpaqueChanged,
                                    onCantidadContenidoChange = viewModel::onCantidadContenidoChanged,
                                    onUnidadMedidaChange = viewModel::onUnidadMedidaChanged,
                                    onCondicionVentaChange = viewModel::onCondicionVentaChanged,
                                    onCondicionComercialChange = viewModel::onCondicionComercialChanged,
                                    onPermiteFraccionarChange = viewModel::onPermiteFraccionarChanged,
                                    onCategoriaChange = { cat ->
                                        viewModel.onCategoriaChanged(cat)
                                        busquedaCategoria = ""
                                    },
                                    busquedaCategoria = busquedaCategoria,
                                    onBusquedaCategoriaChange = { busquedaCategoria = it },
                                    onLaboratorioChange = viewModel::onLaboratorioChanged,
                                    onFormaFarmaceuticaChange = viewModel::onFormaFarmaceuticaChanged,
                                    onPrincipioActivoGlobalSelected = { pa ->
                                        viewModel.onPrincipioActivoGlobalSelected(pa)
                                        busquedaPrincipio = ""
                                    },
                                    onAgregarPrincipioActivo = { pa ->
                                        viewModel.onAgregarPrincipioActivo(pa)
                                        busquedaPrincipio = ""
                                    },
                                    busquedaPrincipio = busquedaPrincipio,
                                    onBusquedaPrincipioChange = { busquedaPrincipio = it },
                                    onCrearPrincipioActivoGlobal = viewModel::crearPrincipioActivoGlobal,
                                    onTocarFondo = {}
                                )

                                // Aviso claro si hay cambios realizados pero faltan campos obligatorios o hay errores
                                if (state.isAnyFieldChanged && !state.listoParaGuardar) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = EstiloApple.fondoTarjeta,
                                        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.WarningAmber,
                                                contentDescription = null,
                                                tint = EstiloApple.ambar,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Campos pendientes para guardar",
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = FDColors.TextPrimary
                                                    )
                                                )
                                                val detalle = when {
                                                    state.camposPendientes.isNotEmpty() -> "Falta completar: ${state.camposPendientes.joinToString(", ")}."
                                                    state.fieldErrors.isNotEmpty() -> "Corrige los errores indicados en el formulario."
                                                    !state.envaseYUnidadCombinan -> "El envase y la unidad elegidos no son compatibles."
                                                    else -> "Revisa los campos del formulario."
                                                }
                                                Text(
                                                    text = detalle,
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(280.dp))
                            }

                            // Panel Flotante Apple del Teclado (Completamente independiente, centrado abajo)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
                                    .zIndex(5f)
                            ) {
                                PanelStudioAsistenteYTeclado(
                                    campoActivo = campoActivo,
                                    onTecla = ::onTeclaPulsada,
                                    onBorrar = ::onBorrarPulsado,
                                    onSiguienteCampo = ::onSiguienteCampoPulsado,
                                    modifier = Modifier.widthIn(max = 700.dp)
                                )
                            }
                        }
                    } else {
                        // Pantallas angostas o vertical
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 680.dp)
                                    .fillMaxHeight()
                                    .verticalScroll(scrollState)
                                    .imePadding()
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                FormularioEditarProductoAppleLindo(
                                    state = state,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    indiceConcentracionAdicionalActivo = indiceConcentracionAdicionalActivo,
                                    esModoHorizontal = false,
                                    onCambiarCampoActivo = ::activarCampo,
                                    onActivarConcentracion = { indice ->
                                        activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                                        indiceConcentracionAdicionalActivo = indice
                                    },
                                    onQuitarPrincipioAdicional = viewModel::onQuitarPrincipioActivoAdicional,
                                    onQuitarPrincipioPrincipal = viewModel::onLimpiarPrincipioActivoPrincipal,
                                    onConcentracionChange = viewModel::onConcentracionFarmaceuticaChanged,
                                    onConcentracionAdicionalChange = viewModel::onConcentracionPrincipioAdicionalChanged,
                                    onEmpaqueChange = viewModel::onEmpaqueChanged,
                                    onCantidadContenidoChange = viewModel::onCantidadContenidoChanged,
                                    onUnidadMedidaChange = viewModel::onUnidadMedidaChanged,
                                    onCondicionVentaChange = viewModel::onCondicionVentaChanged,
                                    onCondicionComercialChange = viewModel::onCondicionComercialChanged,
                                    onPermiteFraccionarChange = viewModel::onPermiteFraccionarChanged,
                                    onCategoriaChange = { cat ->
                                        viewModel.onCategoriaChanged(cat)
                                        busquedaCategoria = ""
                                    },
                                    busquedaCategoria = busquedaCategoria,
                                    onBusquedaCategoriaChange = { busquedaCategoria = it },
                                    onLaboratorioChange = viewModel::onLaboratorioChanged,
                                    onFormaFarmaceuticaChange = viewModel::onFormaFarmaceuticaChanged,
                                    onPrincipioActivoGlobalSelected = { pa ->
                                        viewModel.onPrincipioActivoGlobalSelected(pa)
                                        busquedaPrincipio = ""
                                    },
                                    onAgregarPrincipioActivo = { pa ->
                                        viewModel.onAgregarPrincipioActivo(pa)
                                        busquedaPrincipio = ""
                                    },
                                    busquedaPrincipio = busquedaPrincipio,
                                    onBusquedaPrincipioChange = { busquedaPrincipio = it },
                                    onCrearPrincipioActivoGlobal = viewModel::crearPrincipioActivoGlobal,
                                    onTocarFondo = {}
                                )

                                if (state.isAnyFieldChanged && !state.listoParaGuardar) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = EstiloApple.fondoTarjeta,
                                        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.WarningAmber,
                                                contentDescription = null,
                                                tint = EstiloApple.ambar,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Campos pendientes para guardar",
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = FDColors.TextPrimary
                                                    )
                                                )
                                                val detalle = when {
                                                    state.camposPendientes.isNotEmpty() -> "Falta completar: ${state.camposPendientes.joinToString(", ")}."
                                                    state.fieldErrors.isNotEmpty() -> "Corrige los errores indicados en el formulario."
                                                    !state.envaseYUnidadCombinan -> "El envase y la unidad elegidos no son compatibles."
                                                    else -> "Revisa los campos del formulario."
                                                }
                                                Text(
                                                    text = detalle,
                                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(72.dp))
                            }
                        }
                    }
                } else {
                    // Guardando, éxito o error: panel centrado con checklist y recuperación
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        EditarResumenPanel(
                            state = state,
                            onSave = viewModel::guardarCambios,
                            onRetry = viewModel::reintentarGuardado,
                            onSuccessExit = onSuccess,
                            modifier = Modifier
                                .widthIn(max = 540.dp)
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Decide si salir ahora debe avisar en vez de salir.
 *
 * Solo durante el guardado: salir a mitad de una operación en vuelo la dejaría
 * abandonada, así que la pantalla avisa y se queda. En cualquier otro momento se
 * sale (o se pregunta por cambios sin guardar) sin este aviso.
 *
 * @param estado Momento del guardado en el que está la pantalla.
 * @return Verdadero solo si hay que mostrar el aviso de espera.
 */
internal fun debeAvisarSalidaDuranteGuardado(estado: EstadoGuardadoEdicion): Boolean =
    estado == EstadoGuardadoEdicion.GUARDANDO

/**
 * Esqueleto de carga de la ficha del producto centrado con lenguaje Apple.
 */
@Composable
private fun EsqueletoCargaFicha(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            FilaEsperaEsqueleto()
            PanelEsqueleto(
                modifier = Modifier.fillMaxWidth(),
                lineas = 8
            )
        }
    }
}

/**
 * Fila de espera del esqueleto: ruedita y texto que dicen qué se está cargando.
 */
@Composable
private fun FilaEsperaEsqueleto() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(
            color = EstiloApple.acento,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = "Cargando la ficha del producto…",
            style = FDType.Caption.copy(
                color = FDColors.TextSecondary,
                fontSize = 12.sp
            )
        )
    }
}

/**
 * Panel vacío del esqueleto con forma de tarjeta y líneas de relleno.
 *
 * @param modifier Espacio que ocupa dentro de la fila del esqueleto.
 * @param lineas Cantidad de líneas de relleno que dibuja.
 */
@Composable
private fun PanelEsqueleto(modifier: Modifier = Modifier, lineas: Int) {
    Surface(
        modifier = modifier,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LineaEsqueleto(ancho = 0.45f, alto = 18.dp)
            repeat(lineas) { i ->
                LineaEsqueleto(ancho = if (i % 3 == 2) 0.65f else 1f, alto = 12.dp)
            }
        }
    }
}

/**
 * Línea de relleno del esqueleto: una barra redondeada tenue.
 *
 * @param ancho Fracción del ancho disponible que ocupa (0 a 1).
 * @param alto Grosor de la barra.
 */
@Composable
private fun LineaEsqueleto(ancho: Float, alto: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth(ancho)
            .height(alto)
            .clip(RoundedCornerShape(6.dp))
            .background(FDColors.Border.copy(alpha = 0.55f))
    )
}
