package com.app.administradorfarmadon.navegacion.ui

import androidx.camera.core.ExperimentalGetImage
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.app.administradorfarmadon.analitica_reportes.ui.AnaliticaReportesScreen
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PermisosSesion
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.sucursales.logica.PermisoSucursales
import com.app.administradorfarmadon.configuracion.plan.ui.GestionPlanScreen
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesViewModel
import com.app.administradorfarmadon.configuracion.sucursales.ui.SucursalesScreen
import com.app.administradorfarmadon.configuracion.ui.ConfiguracionScreen
import com.app.administradorfarmadon.configuracion.metodospago.ui.MetodosPagoScreen
import com.app.administradorfarmadon.cuentas_por_cobrar.ui.ConfiguracionFiadoScreen
import com.app.administradorfarmadon.cuentas_por_cobrar.ui.CuentasPorCobrarScreen
import com.app.administradorfarmadon.configuracion.pos.ui.PosConfigScreen
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosViewModel
import com.app.administradorfarmadon.configuracion.usuarios.ui.UsuariosScreen
import com.app.administradorfarmadon.facturacionelectronica.ui.FacturacionElectronicaScreen
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoGeneralViewModel
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.CrearProductoGeneralScreen
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoViewModel
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.EditarProductoScreen
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.InventarioScreen
import com.app.administradorfarmadon.suscripcion.vigencia.ui.PantallaMensajeBloqueo

/**
 * Grafo de Navegación Principal de la Aplicación.
 * Mapea todas las rutas de la app a sus pantallas correspondientes.
 */
@ExperimentalGetImage
@Composable
fun AppNavGraph(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    planPermiteMultiSede: Boolean = false,
    permisosModulos: Map<String, Boolean> = emptyMap(),
    sucursales: List<com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal> = emptyList(),
    soporteViewModel: com.app.administradorfarmadon.soporte.logica.SoporteViewModel? = null,
    onInventoryDetailStateChanged: (Boolean) -> Unit = {},
    onFocusModeChanged: (Boolean) -> Unit = {},
    onNavegarAModulo: (String) -> Unit = {},
    onIntentarSalirApp: () -> Unit = {}
) {
    val volverSeguro: () -> Unit = {
        if (!navController.popBackStack()) {
            onIntentarSalirApp()
        }
    }
    NavHost(
        navController = navController,
        startDestination = "inventario",
        modifier = modifier,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        // --- INVENTARIO ---
        val pantallaInventario: @Composable (String?, Boolean, Boolean, Boolean, Boolean, () -> Unit) -> Unit = { productoIdInicial, abrirEnModoEntrada, volverACrearTrasEntrada, abrirAlertasInicial, abrirTrasladosInicial, onConsumir ->
            val owner = LocalContext.current as? androidx.lifecycle.ViewModelStoreOwner
            val vmInv: com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioViewModel =
                if (owner != null) viewModel(viewModelStoreOwner = owner) else viewModel()
            InventarioScreen(
                viewModel = vmInv,
                onNavigateToCrearProducto = { navController.navigate("nuevo_producto") },
                // Código pistoleado sin dueño: la ficha nueva abre con el código ya escrito.
                onNavigateToCrearProductoConCodigo = { codigo ->
                    navController.navigate("nuevo_producto?codigo=${android.net.Uri.encode(codigo)}")
                },
                onNavigateToEditarProducto = { productId ->
                    navController.navigate("editar_producto/$productId")
                },
                onNavigateToDuplicarProducto = { productoId ->
                    navController.navigate("nuevo_producto?origen=duplicar&duplicarDe=${android.net.Uri.encode(productoId)}")
                },
                onNavigateToReposicionCompras = {
                    navController.navigate("compras_reposicion") {
                        launchSingleTop = true
                    }
                },
                onDetailStateChanged = onInventoryDetailStateChanged,
                onFocusModeChanged = onFocusModeChanged,
                productoIdInicial = productoIdInicial,
                abrirEnModoEntrada = abrirEnModoEntrada,
                volverACrearTrasEntrada = volverACrearTrasEntrada,
                abrirAlertasInicial = abrirAlertasInicial,
                abrirTrasladosInicial = abrirTrasladosInicial,
                onConsumirNavegacionDirecta = onConsumir,
                planPermiteMultiSede = planPermiteMultiSede,
                sucursalesDisponibles = sucursales
            )
        }
        composable("inventario") { backStackEntry ->
            val productoIdInicial by backStackEntry.savedStateHandle
                .getStateFlow<String?>("productoIdParaAbrir", null)
                .collectAsStateWithLifecycle()
            val abrirEnModoEntrada by backStackEntry.savedStateHandle
                .getStateFlow<Boolean>("modoEntradaParaAbrir", false)
                .collectAsStateWithLifecycle()
            val volverACrearTrasEntrada by backStackEntry.savedStateHandle
                .getStateFlow<Boolean>("volverACrearTrasEntrada", false)
                .collectAsStateWithLifecycle()
            val abrirAlertasInicial by backStackEntry.savedStateHandle
                .getStateFlow<Boolean>("abrirPanelAlertas", false)
                .collectAsStateWithLifecycle()
            val abrirTrasladosInicial by backStackEntry.savedStateHandle
                .getStateFlow<Boolean>("abrirTrasladosParaAbrir", false)
                .collectAsStateWithLifecycle()

            pantallaInventario(
                productoIdInicial,
                abrirEnModoEntrada,
                volverACrearTrasEntrada,
                abrirAlertasInicial,
                abrirTrasladosInicial,
                {
                    backStackEntry.savedStateHandle.remove<String>("productoIdParaAbrir")
                    backStackEntry.savedStateHandle.remove<Boolean>("modoEntradaParaAbrir")
                    backStackEntry.savedStateHandle.remove<Boolean>("volverACrearTrasEntrada")
                    backStackEntry.savedStateHandle.remove<Boolean>("abrirPanelAlertas")
                    backStackEntry.savedStateHandle.remove<Boolean>("abrirTrasladosParaAbrir")
                }
            )
        }

        composable(
            route = "nuevo_producto?codigo={codigo}&nombre={nombre}&proveedorId={proveedorId}&proveedorNombre={proveedorNombre}&origen={origen}&duplicarDe={duplicarDe}",
            arguments = listOf(
                androidx.navigation.navArgument("codigo") {
                    type = androidx.navigation.NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                androidx.navigation.navArgument("nombre") {
                    type = androidx.navigation.NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                androidx.navigation.navArgument("proveedorId") {
                    type = androidx.navigation.NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                androidx.navigation.navArgument("proveedorNombre") {
                    type = androidx.navigation.NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                androidx.navigation.navArgument("origen") {
                    type = androidx.navigation.NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                androidx.navigation.navArgument("duplicarDe") {
                    type = androidx.navigation.NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val vm: CrearProductoGeneralViewModel = viewModel()
            // Código que llegó pistoleado desde Inventario: la ficha nace con él
            // escrito, por la MISMA puerta que usa el escáner de la cámara. Ahí
            // mismo se avisa si el código ya fuera de otro producto.
            val codigoInicial = backStackEntry.arguments?.getString("codigo")
            val nombreInicial = backStackEntry.arguments?.getString("nombre")
            val provIdInicial = backStackEntry.arguments?.getString("proveedorId")
            val provNombreInicial = backStackEntry.arguments?.getString("proveedorNombre")
            val origen = backStackEntry.arguments?.getString("origen")
            val duplicarDe = backStackEntry.arguments?.getString("duplicarDe")

            LaunchedEffect(codigoInicial, nombreInicial, provIdInicial, provNombreInicial, duplicarDe) {
                if (!codigoInicial.isNullOrBlank()) vm.onCodigoInicialEscaneado(codigoInicial)
                if (!nombreInicial.isNullOrBlank()) {
                    val nombreDec = try { java.net.URLDecoder.decode(nombreInicial, "UTF-8") } catch (_: Exception) { nombreInicial }
                    vm.onNombreInicialSugerido(nombreDec)
                }
                if (!provIdInicial.isNullOrBlank() && !provNombreInicial.isNullOrBlank()) {
                    val idDecoded = try { java.net.URLDecoder.decode(provIdInicial, "UTF-8") } catch (_: Exception) { provIdInicial }
                    val nombreDecoded = try { java.net.URLDecoder.decode(provNombreInicial, "UTF-8") } catch (_: Exception) { provNombreInicial }
                    vm.onProveedorSelected(idDecoded, nombreDecoded)
                }
                if (!duplicarDe.isNullOrBlank()) {
                    val origenId = try { java.net.URLDecoder.decode(duplicarDe, "UTF-8") } catch (_: Exception) { duplicarDe }
                    vm.cargarCopiaParaDuplicar(origenId)
                }
            }
            CrearProductoGeneralScreen(
                viewModel = vm,
                onProductoCreado = { productoId, _ ->
                    when (origen) {
                        "duplicar" -> {
                            navController.previousBackStackEntry?.savedStateHandle?.set("productoIdParaAbrir", productoId)
                            navController.popBackStack("inventario", inclusive = false)
                        }
                        "recepcion" -> {
                            navController.previousBackStackEntry?.savedStateHandle?.set("nuevoProductoIdParaRecepcion", productoId)
                            navController.popBackStack()
                        }
                        "demanda_reposicion" -> {
                            navController.previousBackStackEntry?.savedStateHandle?.set("nuevoProductoIdDesdeDemanda", productoId)
                            navController.popBackStack()
                        }
                        else -> {
                            // "Ir al inventario" vuelve a la LISTA completa, sin abrir
                            // el detalle ni cambiar la búsqueda de la persona.
                            navController.popBackStack("inventario", inclusive = false)
                        }
                    }
                },
                onCargarStockInicial = { productoId ->
                    when (origen) {
                        "recepcion" -> {
                            navController.previousBackStackEntry?.savedStateHandle?.set("nuevoProductoIdParaRecepcion", productoId)
                            navController.popBackStack()
                        }
                        "demanda_reposicion" -> {
                            navController.previousBackStackEntry?.savedStateHandle?.set("nuevoProductoIdDesdeDemanda", productoId)
                            navController.popBackStack()
                        }
                        else -> {
                            navController.previousBackStackEntry?.savedStateHandle?.set("productoIdParaAbrir", productoId)
                            navController.previousBackStackEntry?.savedStateHandle?.set("modoEntradaParaAbrir", true)
                            // Al terminar la entrada, la ficha ofrece crear otro o volver.
                            navController.previousBackStackEntry?.savedStateHandle?.set("volverACrearTrasEntrada", true)
                            navController.popBackStack("inventario", inclusive = false)
                        }
                    }
                },
                onVerFicha = { productoId ->
                    when (origen) {
                        "recepcion" -> {
                            navController.previousBackStackEntry?.savedStateHandle?.set("nuevoProductoIdParaRecepcion", productoId)
                            navController.popBackStack()
                        }
                        "demanda_reposicion" -> {
                            navController.previousBackStackEntry?.savedStateHandle?.set("nuevoProductoIdDesdeDemanda", productoId)
                            navController.popBackStack()
                        }
                        else -> {
                            navController.previousBackStackEntry?.savedStateHandle?.set("productoIdParaAbrir", productoId)
                            navController.popBackStack("inventario", inclusive = false)
                        }
                    }
                },
                esOrigenRecepcion = origen == "recepcion",
                onAtras = {
                    if (navController.currentBackStackEntry?.destination?.route?.startsWith("nuevo_producto") == true) {
                        navController.popBackStack()
                    }
                },
            )
        }

        composable(
            route = "editar_producto/{productId}",
            arguments = listOf(androidx.navigation.navArgument("productId") { type = androidx.navigation.NavType.StringType })
        ) { backStackEntry ->
            val productId = backStackEntry.arguments?.getString("productId") ?: ""
            val vm: EditarProductoViewModel = viewModel()
            EditarProductoScreen(
                productoId = productId,
                viewModel = vm,
                onNavigateBack = {
                    if (navController.currentBackStackEntry?.destination?.route?.startsWith("editar_producto") == true) {
                        navController.popBackStack()
                    }
                },
                onSuccess = {
                    if (navController.currentBackStackEntry?.destination?.route?.startsWith("editar_producto") == true) {
                        navController.popBackStack()
                    }
                }
            )
        }

        // --- VENTAS ---
        composable("ventas") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = null,
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("ventas_nueva") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "NUEVA VENTA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("ventas_dia") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "VENTAS DEL DÍA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("ventas_devoluciones") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "DEVOLUCIONES",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("ventas_caja") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "CIERRE DE CAJA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("pos") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = null,
                onVolver = volverSeguro,
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("caja") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "CIERRE DE CAJA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("cierre_caja") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "CIERRE DE CAJA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }

        // --- DISPENSACIÓN Y LIBRO DE CONTROL DE RECETAS ---
        composable("dispensacion_recetas") {
            com.app.administradorfarmadon.ventas.recetas.ui.LibroRecetasScreen(
                onVolver = { navController.popBackStack() }
            )
        }
        composable("libro_recetas") {
            com.app.administradorfarmadon.ventas.recetas.ui.LibroRecetasScreen(
                onVolver = { navController.popBackStack() }
            )
        }
        // --- INVENTARIO Y COMPRAS ---
        val pantallaCompras: @Composable (pestana: String) -> Unit = { pestana ->
            val owner = LocalContext.current as? androidx.lifecycle.ViewModelStoreOwner
            val vm: com.app.administradorfarmadon.compras.logica.ComprasViewModel =
                if (owner != null) viewModel(viewModelStoreOwner = owner) else viewModel()
            com.app.administradorfarmadon.compras.ui.ComprasScreen(
                viewModel = vm,
                pestanaInicial = pestana,
                navController = navController,
                mostrarSedesCompartidas = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                    .hayOtrasSedesOperativas(planPermiteMultiSede, sucursales.count { it.activa }),
                onNavigateToCrearProducto = { provId, provNombre ->
                    val provIdEnc = try { java.net.URLEncoder.encode(provId, "UTF-8") } catch (_: Exception) { provId }
                    val provNombreEnc = try { java.net.URLEncoder.encode(provNombre, "UTF-8") } catch (_: Exception) { provNombre }
                    navController.navigate("nuevo_producto?proveedorId=$provIdEnc&proveedorNombre=$provNombreEnc&origen=recepcion")
                },
                onNavigateToCrearProductoDesdeDemanda = { nombreSugerido ->
                    val nomEnc = try { java.net.URLEncoder.encode(nombreSugerido, "UTF-8") } catch (_: Exception) { nombreSugerido }
                    navController.navigate("nuevo_producto?nombre=$nomEnc&origen=demanda_reposicion")
                }
            )
        }
        composable("inventario_compras") { pantallaCompras("REPOSICION") }
        composable("compras") { pantallaCompras("REPOSICION") }
        composable("compras_reposicion") { pantallaCompras("REPOSICION") }
        composable("compras_pedidos") { pantallaCompras("REPOSICION") }
        composable("gestion_compras") { pantallaCompras("REPOSICION") }
        composable("compras_proveedores") { pantallaCompras("PROVEEDORES") }
        composable("proveedores") { pantallaCompras("PROVEEDORES") }
        composable("inventario_proveedores") { pantallaCompras("PROVEEDORES") }
        composable("compras_distribuidores") { pantallaCompras("PROVEEDORES") }
        composable("compras_facturas") { pantallaCompras("CUENTAS") }
        composable("inventario_vencimientos") { pantallaInventario(null, false, false, false, false) {} }
        composable("inventario_transferencias") {
            val hayVariasSedes = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                .hayOtrasSedesOperativas(planPermiteMultiSede, sucursales.count { it.activa })
            if (hayVariasSedes && PermisosSesion.trasladarStock) {
                // Puerta real: la misma hoja de traslados que vive dentro de Inventario.
                pantallaInventario(null, false, false, false, true) {}
            } else {
                PantallaMensajeBloqueo(
                    titulo = "Traslados no disponibles",
                    mensaje = "Los traslados entre sedes requieren un plan multisede con al menos dos sedes activas y permiso de traslado."
                )
            }
        }

        // --- CLIENTES ---
        val pantallaClientes: @Composable () -> Unit = {
            val owner = LocalContext.current as? androidx.lifecycle.ViewModelStoreOwner
            val vmClientes: com.app.administradorfarmadon.clientes.logica.ClientesViewModel =
                if (owner != null) viewModel(viewModelStoreOwner = owner) else viewModel()
            com.app.administradorfarmadon.clientes.ui.ClientesScreen(
                onVolver = volverSeguro,
                onAbrirConfigPuntos = { navController.navigate("config_puntos") },
                viewModel = vmClientes
            )
        }
        composable("clientes") { pantallaClientes() }
        composable("clientes_directorio") { pantallaClientes() }
        composable("clientes_crm") { pantallaClientes() }
        composable("clientes_historial") { pantallaClientes() }

        // --- SOPORTE ---
        val pantallaSoporte: @Composable () -> Unit = {
            if (soporteViewModel != null) {
                com.app.administradorfarmadon.soporte.ui.SoporteScreen(
                    onVolver = volverSeguro,
                    onAbrirAtajoModulo = onNavegarAModulo,
                    viewModel = soporteViewModel
                )
            } else {
                com.app.administradorfarmadon.soporte.ui.SoporteScreen(
                    onVolver = volverSeguro,
                    onAbrirAtajoModulo = onNavegarAModulo
                )
            }
        }
        composable("soporte") { pantallaSoporte() }
        composable("soporte_inapp") { pantallaSoporte() }

        // --- ANALÍTICA ---
        val pantallaAnalitica: @Composable () -> Unit = {
            val owner = LocalContext.current as? androidx.lifecycle.ViewModelStoreOwner
            val vmAnalitica: com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaViewModel =
                if (owner != null) viewModel(viewModelStoreOwner = owner) else viewModel()
            AnaliticaReportesScreen(
                onVolver = volverSeguro,
                viewModel = vmAnalitica
            )
        }
        composable("analitica_reportes") { pantallaAnalitica() }
        composable("analitica") { pantallaAnalitica() }
        composable("reportes") { pantallaAnalitica() }
        composable("bi") { pantallaAnalitica() }
        composable("reportes_dashboard") { pantallaAnalitica() }
        composable("reportes_caja") { pantallaAnalitica() }
        composable("reportes_inventario") { pantallaAnalitica() }
        composable("reportes_fiscal") { pantallaAnalitica() }
        composable("reportes_ventas") { pantallaAnalitica() }
        composable("reportes_compras") { pantallaAnalitica() }
        composable("reportes_clientes") { pantallaAnalitica() }

        // --- FACTURACIÓN ELECTRÓNICA ---
        val pantallaFacturacion: @Composable (Int, (() -> Unit)?) -> Unit = { pestana, alVolver ->
            val owner = LocalContext.current as? androidx.lifecycle.ViewModelStoreOwner
            val vmDocs: com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosViewModel =
                if (owner != null) viewModel(viewModelStoreOwner = owner) else viewModel()
            val vmConfig: com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel =
                if (owner != null) viewModel(viewModelStoreOwner = owner) else viewModel()
            FacturacionElectronicaScreen(
                pestanaInicial = pestana,
                onVolver = alVolver,
                onIrASoporte = { onNavegarAModulo("soporte") },
                onOcultarBurbujaSoporte = onInventoryDetailStateChanged,
                viewModel = vmDocs,
                configViewModel = vmConfig
            )
        }
        val volverDesdeConfig: () -> Unit = {
            if (!navController.popBackStack()) {
                navigateToTab(navController, "ventas")
            }
        }
        composable("facturacion") { pantallaFacturacion(0, null) }
        composable("facturacion_electronica") { pantallaFacturacion(0, null) }
        composable("config_facturacion") { pantallaFacturacion(2, volverDesdeConfig) }
        composable("facturacion_config") { pantallaFacturacion(2, volverDesdeConfig) }
        composable("facturacion_emisor") { pantallaFacturacion(2, volverDesdeConfig) }

        // --- CONFIGURACIÓN ---
        val pantallaConfiguracion: @Composable () -> Unit = {
            ConfiguracionScreen(
                onNavigateToSucursales = { navController.navigate("config_sucursales") },
                onNavigateToPlan = { navController.navigate("config_plan") },
                onNavigateToUsuarios = { navController.navigate("config_usuarios") },
                onNavigateToMetodosPago = { navController.navigate("config_metodos_pago") },
                onNavigateToPosConfig = { navController.navigate("config_pos") },
                onNavigateToFiado = { navController.navigate("cuentas_por_cobrar") },
                onNavigateToPuntos = { navController.navigate("config_puntos") },
                onNavigateToTutoriales = { navController.navigate("config_tutoriales") },
                onLogout = onLogout,
                planPermiteMultiSede = planPermiteMultiSede
            )
        }
        composable("config_farmacia") { pantallaConfiguracion() }
        composable("configuracion") { pantallaConfiguracion() }
        composable("config_metodos_pago") {
            // Guardián de ruta: los medios de pago mueven dinero.
            if (PermisosSesion.configurarPagos) {
                MetodosPagoScreen(onBack = { navController.popBackStack() })
            } else {
                PantallaMensajeBloqueo(
                    titulo = "Acceso restringido",
                    mensaje = "El dueño de la farmacia no te habilitó la configuración de medios de pago.",
                    textoBoton = "Volver",
                    onBoton = { navController.popBackStack() }
                )
            }
        }
        val pantallaPosConfig: @Composable () -> Unit = {
            PosConfigScreen(onBack = { navController.popBackStack() })
        }
        val pantallaPosConfigProtegida: @Composable () -> Unit = {
            // Guardián de ruta: descuentos, comprobantes y reglas de caja.
            if (PermisosSesion.configurarPos) {
                pantallaPosConfig()
            } else {
                PantallaMensajeBloqueo(
                    titulo = "Acceso restringido",
                    mensaje = "El dueño de la farmacia no te habilitó las reglas de venta y caja.",
                    textoBoton = "Volver",
                    onBoton = { navController.popBackStack() }
                )
            }
        }
        composable("config_pos") { pantallaPosConfigProtegida() }
        composable("config_puntos") {
            com.app.administradorfarmadon.clientes.ui.ConfiguracionPuntosScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable("config_fiado") {
            // Guardián de ruta: el fiado lo enciende SOLO el dueño. Apagado
            // en la sede, el POS jamás ofrece la opción a nadie.
            if (PermisosSesion.esDueno) {
                ConfiguracionFiadoScreen(
                    onBack = { navController.popBackStack() },
                    onVerCuentasPorCobrar = { navController.navigate("cuentas_por_cobrar") }
                )
            } else {
                PantallaMensajeBloqueo(
                    titulo = "Acceso restringido",
                    mensaje = "Solo el dueño puede activar y configurar el fiado de la farmacia.",
                    textoBoton = "Volver",
                    onBoton = { navController.popBackStack() }
                )
            }
        }
        composable("cuentas_por_cobrar") {
            CuentasPorCobrarScreen(
                onBack = { navController.popBackStack() },
                onIrAConfigFiado = { navController.navigate("config_fiado") }
            )
        }
        composable("reglas_negocio") { pantallaPosConfigProtegida() }
        composable("hardware") { pantallaPosConfigProtegida() }

        val pantallaSucursales: @Composable () -> Unit = {
            val owner = LocalContext.current as? androidx.lifecycle.ViewModelStoreOwner
            val vm: SucursalesViewModel =
                if (owner != null) viewModel(viewModelStoreOwner = owner) else viewModel()
            SucursalesScreen(
                viewModel = vm,
                onVolver = { navController.popBackStack() },
                onIrAConfiguracionFiscal = { navController.navigate("facturacion_emisor") }
            )
        }
        composable("config_sucursales") {
            // Guardián de ruta: dueño + Sede Principal (regla única PermisoSucursales).
            // Reactivo al cambio de sede: leer la preferencia una sola vez al
            // componer dejaba la puerta con la sede anterior tras volver.
            val sucursalActualId by SessionManager.sucursalFlow.collectAsStateWithLifecycle()
            val motivoBloqueo = PermisoSucursales.mensajeBloqueo(
                esDueno = PermisosSesion.gestionarSedes,
                esSedePrincipal = sucursalActualId.equals("principal", true)
            )
            if (motivoBloqueo == null) {
                pantallaSucursales()
            } else {
                PantallaMensajeBloqueo(
                    titulo = "Acceso restringido",
                    mensaje = motivoBloqueo,
                    textoBoton = "Volver",
                    onBoton = { navController.popBackStack() }
                )
            }
        }
        composable("sucursales") {
            // Guardián de ruta: dueño + Sede Principal (regla única PermisoSucursales).
            // Reactivo al cambio de sede: leer la preferencia una sola vez al
            // componer dejaba la puerta con la sede anterior tras volver.
            val sucursalActualId by SessionManager.sucursalFlow.collectAsStateWithLifecycle()
            val motivoBloqueo = PermisoSucursales.mensajeBloqueo(
                esDueno = PermisosSesion.gestionarSedes,
                esSedePrincipal = sucursalActualId.equals("principal", true)
            )
            if (motivoBloqueo == null) {
                pantallaSucursales()
            } else {
                PantallaMensajeBloqueo(
                    titulo = "Acceso restringido",
                    mensaje = motivoBloqueo,
                    textoBoton = "Volver",
                    onBoton = { navController.popBackStack() }
                )
            }
        }

        val pantallaUsuarios: @Composable () -> Unit = {
            val owner = LocalContext.current as? androidx.lifecycle.ViewModelStoreOwner
            val vm: UsuariosViewModel =
                if (owner != null) viewModel(viewModelStoreOwner = owner) else viewModel()
            UsuariosScreen(
                viewModel = vm,
                onVolver = { navController.popBackStack() }
            )
        }
        val pantallaUsuariosProtegida: @Composable () -> Unit = {
            // Guardián de ruta: el equipo y sus permisos exigen permiso especial.
            if (PermisosSesion.gestionarPersonal) {
                pantallaUsuarios()
            } else {
                PantallaMensajeBloqueo(
                    titulo = "Acceso restringido",
                    mensaje = "El dueño de la farmacia no te habilitó la administración del personal.",
                    textoBoton = "Volver",
                    onBoton = { navController.popBackStack() }
                )
            }
        }
        composable("config_usuarios") { pantallaUsuariosProtegida() }
        composable("usuarios") { pantallaUsuariosProtegida() }

        val pantallaPlan: @Composable () -> Unit = {
            GestionPlanScreen(
                onVolver = {
                    if (!navController.popBackStack()) {
                        navigateToTab(navController, "inventario")
                    }
                }
            )
        }
        val pantallaPlanProtegida: @Composable () -> Unit = {
            // Guardián de ruta: solo la administración (misma puerta que la tarjeta).
            if (PuertaDueno.esDueno(rolNombre = SessionManager.rol)) {
                pantallaPlan()
            } else {
                PantallaMensajeBloqueo(
                    titulo = "Acceso restringido",
                    mensaje = "Solo la administración puede acceder a este módulo.",
                    textoBoton = "Volver",
                    onBoton = { navController.popBackStack() }
                )
            }
        }
        composable("config_plan") { pantallaPlanProtegida() }
        composable("plan") { pantallaPlanProtegida() }

        composable("config_tutoriales") {
            com.app.administradorfarmadon.configuracion.tutoriales.ui.TutorialesScreen(
                onVolver = { navController.popBackStack() },
                onIrARuta = { ruta ->
                    if (ruta == "configuracion") {
                        navController.popBackStack()
                    } else {
                        navController.navigate(ruta) { launchSingleTop = true }
                    }
                },
                permisosModulos = permisosModulos
            )
        }

        // Mapeos de catálogo
        composable("recetas") {
            com.app.administradorfarmadon.ventas.recetas.ui.LibroRecetasScreen(
                onVolver = { navController.popBackStack() }
            )
        }
        composable("portal_proveedores") { pantallaCompras("PROVEEDORES") }
        composable("kardex_valorizacion") { pantallaAnalitica() }
        composable("finanzas") { pantallaAnalitica() }
        composable("estado_servicio") { pantallaSoporte() }
        composable("marca_blanca") { pantallaConfiguracion() }

        // --- MÓDULOS DEL CATÁLOGO EN CONSTRUCCIÓN ---
        val modulosPendientes = listOf(
            "notificaciones", "api", "automatizaciones", "marketplace",
            "backups", "observabilidad", "ia_copiloto", "ia_sugeridor",
            "camara_qr", "gestion_documental", "telemedicina", "pagos_embebidos",
            "gamificacion", "reputacion", "rrhh",
            "localizacion", "cumplimiento", "offline", "onboarding",
            "farmacovigilancia", "preparados_magistrales", "adherencia",
            "ocr_documentos"
        )
        modulosPendientes.forEach { code ->
            composable(code) {
                PantallaEnConstruccion(
                    titulo = code.replace("_", " ").replaceFirstChar { it.uppercase() },
                    onVolver = { navController.popBackStack() }
                )
            }
        }
    }
}

private fun navigateToTab(navController: NavHostController, route: String) {
    try {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                inclusive = true
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    } catch (e: Exception) {
        android.util.Log.w("FARMADON_NAV", "Navegación a módulo sin ruta: ${e.message}", e)
    }
}
