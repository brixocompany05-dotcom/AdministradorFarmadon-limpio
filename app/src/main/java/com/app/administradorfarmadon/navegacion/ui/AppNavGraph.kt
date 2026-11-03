package com.app.administradorfarmadon.navegacion.ui

import androidx.camera.core.ExperimentalGetImage
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.sucursales.logica.PermisoSucursales
import com.app.administradorfarmadon.configuracion.plan.ui.GestionPlanScreen
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesViewModel
import com.app.administradorfarmadon.configuracion.sucursales.ui.SucursalesScreen
import com.app.administradorfarmadon.configuracion.ui.ConfiguracionScreen
import com.app.administradorfarmadon.configuracion.metodospago.ui.MetodosPagoScreen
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
    onInventoryDetailStateChanged: (Boolean) -> Unit = {},
    onFocusModeChanged: (Boolean) -> Unit = {}
) {
    NavHost(
        navController = navController,
        startDestination = "inventario",
        modifier = modifier,
        enterTransition = { fadeIn(animationSpec = androidx.compose.animation.core.tween(150)) },
        exitTransition = { fadeOut(animationSpec = androidx.compose.animation.core.tween(150)) },
        popEnterTransition = { fadeIn(animationSpec = androidx.compose.animation.core.tween(150)) },
        popExitTransition = { fadeOut(animationSpec = androidx.compose.animation.core.tween(150)) }
    ) {
        // --- INVENTARIO ---
        val pantallaInventario: @Composable (String?, Boolean, Boolean, () -> Unit) -> Unit = { productoIdInicial, abrirEnModoEntrada, volverACrearTrasEntrada, onConsumir ->
            InventarioScreen(
                onNavigateToCrearProducto = { navController.navigate("nuevo_producto") },
                // Código pistoleado sin dueño: la ficha nueva abre con el código ya escrito.
                onNavigateToCrearProductoConCodigo = { codigo ->
                    navController.navigate("nuevo_producto?codigo=${android.net.Uri.encode(codigo)}")
                },
                onNavigateToEditarProducto = { productId ->
                    navController.navigate("editar_producto/$productId")
                },
                onDetailStateChanged = onInventoryDetailStateChanged,
                onFocusModeChanged = onFocusModeChanged,
                productoIdInicial = productoIdInicial,
                abrirEnModoEntrada = abrirEnModoEntrada,
                volverACrearTrasEntrada = volverACrearTrasEntrada,
                onConsumirNavegacionDirecta = onConsumir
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

            pantallaInventario(
                productoIdInicial,
                abrirEnModoEntrada,
                volverACrearTrasEntrada,
                {
                    backStackEntry.savedStateHandle.remove<String>("productoIdParaAbrir")
                    backStackEntry.savedStateHandle.remove<Boolean>("modoEntradaParaAbrir")
                    backStackEntry.savedStateHandle.remove<Boolean>("volverACrearTrasEntrada")
                }
            )
        }

        composable(
            route = "nuevo_producto?codigo={codigo}&proveedorId={proveedorId}&proveedorNombre={proveedorNombre}&origen={origen}",
            arguments = listOf(
                androidx.navigation.navArgument("codigo") {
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
                }
            )
        ) { backStackEntry ->
            val vm: CrearProductoGeneralViewModel = viewModel()
            // Código que llegó pistoleado desde Inventario: la ficha nace con él
            // escrito, por la MISMA puerta que usa el escáner de la cámara. Ahí
            // mismo se avisa si el código ya fuera de otro producto.
            val codigoInicial = backStackEntry.arguments?.getString("codigo")
            val provIdInicial = backStackEntry.arguments?.getString("proveedorId")
            val provNombreInicial = backStackEntry.arguments?.getString("proveedorNombre")
            val origen = backStackEntry.arguments?.getString("origen")

            LaunchedEffect(codigoInicial, provIdInicial, provNombreInicial) {
                if (!codigoInicial.isNullOrBlank()) vm.onCodigoInicialEscaneado(codigoInicial)
                if (!provIdInicial.isNullOrBlank() && !provNombreInicial.isNullOrBlank()) {
                    val idDecoded = try { java.net.URLDecoder.decode(provIdInicial, "UTF-8") } catch (_: Exception) { provIdInicial }
                    val nombreDecoded = try { java.net.URLDecoder.decode(provNombreInicial, "UTF-8") } catch (_: Exception) { provNombreInicial }
                    vm.onProveedorSelected(idDecoded, nombreDecoded)
                }
            }
            CrearProductoGeneralScreen(
                viewModel = vm,
                onProductoCreado = { productoId, _ ->
                    if (origen == "recepcion") {
                        navController.previousBackStackEntry?.savedStateHandle?.set("nuevoProductoIdParaRecepcion", productoId)
                        navController.popBackStack()
                    } else {
                        // "Ir al inventario" vuelve a la LISTA completa, sin abrir
                        // el detalle ni cambiar la búsqueda de la persona.
                        navController.popBackStack("inventario", inclusive = false)
                    }
                },
                onCargarStockInicial = { productoId ->
                    if (origen == "recepcion") {
                        navController.previousBackStackEntry?.savedStateHandle?.set("nuevoProductoIdParaRecepcion", productoId)
                        navController.popBackStack()
                    } else {
                        navController.previousBackStackEntry?.savedStateHandle?.set("productoIdParaAbrir", productoId)
                        navController.previousBackStackEntry?.savedStateHandle?.set("modoEntradaParaAbrir", true)
                        // Al terminar la entrada, la ficha ofrece crear otro o volver.
                        navController.previousBackStackEntry?.savedStateHandle?.set("volverACrearTrasEntrada", true)
                        navController.popBackStack("inventario", inclusive = false)
                    }
                },
                esOrigenRecepcion = origen == "recepcion",
                onAtras = { navController.popBackStack() },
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
                onNavigateBack = { navController.popBackStack() },
                onSuccess = { navController.popBackStack() }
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
                onVolver = { navController.popBackStack() },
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

        // --- DISPENSACIÓN ---
        composable("dispensacion_recetas") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "NUEVA VENTA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("dispensacion_controlados") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "NUEVA VENTA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("dispensacion_adulto") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "NUEVA VENTA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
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
                onNavigateToCrearProducto = { provId, provNombre ->
                    val provIdEnc = try { java.net.URLEncoder.encode(provId, "UTF-8") } catch (_: Exception) { provId }
                    val provNombreEnc = try { java.net.URLEncoder.encode(provNombre, "UTF-8") } catch (_: Exception) { provNombre }
                    navController.navigate("nuevo_producto?proveedorId=$provIdEnc&proveedorNombre=$provNombreEnc&origen=recepcion")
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
        composable("inventario_vencimientos") { pantallaInventario(null, false, false) {} }
        composable("inventario_transferencias") { PantallaEnConstruccion("Transferencias entre Sucursales") { navController.popBackStack() } }

        // --- CLIENTES ---
        val pantallaClientes: @Composable () -> Unit = {
            com.app.administradorfarmadon.clientes.ui.ClientesScreen(
                onVolver = { navController.popBackStack() }
            )
        }
        composable("clientes") { pantallaClientes() }
        composable("clientes_directorio") { pantallaClientes() }
        composable("clientes_crm") { pantallaClientes() }
        composable("clientes_puntos") { pantallaClientes() }
        composable("clientes_historial") { pantallaClientes() }

        // --- SOPORTE ---
        val pantallaSoporte: @Composable () -> Unit = {
            com.app.administradorfarmadon.soporte.ui.SoporteScreen(
                onVolver = { navController.popBackStack() }
            )
        }
        composable("soporte") { pantallaSoporte() }
        composable("soporte_inapp") { pantallaSoporte() }

        // --- ANALÍTICA ---
        val pantallaAnalitica: @Composable () -> Unit = {
            AnaliticaReportesScreen(
                onVolver = { navController.popBackStack() }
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
        val pantallaFacturacion: @Composable (Int) -> Unit = { pestana ->
            FacturacionElectronicaScreen(
                pestanaInicial = pestana,
                onVolver = { navController.popBackStack() }
            )
        }
        composable("facturacion") { pantallaFacturacion(0) }
        composable("facturacion_electronica") { pantallaFacturacion(0) }
        composable("config_facturacion") { pantallaFacturacion(2) }
        composable("facturacion_config") { pantallaFacturacion(2) }
        composable("facturacion_emisor") { pantallaFacturacion(2) }

        // --- CONFIGURACIÓN ---
        val pantallaConfiguracion: @Composable () -> Unit = {
            ConfiguracionScreen(
                onNavigateToSucursales = { navController.navigate("config_sucursales") },
                onNavigateToPlan = { navController.navigate("config_plan") },
                onNavigateToUsuarios = { navController.navigate("config_usuarios") },
                onNavigateToMetodosPago = { navController.navigate("config_metodos_pago") },
                onNavigateToPosConfig = { navController.navigate("config_pos") },
                onLogout = onLogout
            )
        }
        composable("config_farmacia") { pantallaConfiguracion() }
        composable("configuracion") { pantallaConfiguracion() }
        composable("config_metodos_pago") { MetodosPagoScreen(onBack = { navController.popBackStack() }) }
        val pantallaPosConfig: @Composable () -> Unit = {
            PosConfigScreen(onBack = { navController.popBackStack() })
        }
        composable("config_pos") { pantallaPosConfig() }
        composable("reglas_negocio") { pantallaPosConfig() }
        composable("hardware") { pantallaPosConfig() }

        val pantallaSucursales: @Composable () -> Unit = {
            val vm: SucursalesViewModel = viewModel()
            SucursalesScreen(
                viewModel = vm,
                onVolver = { navController.popBackStack() },
                onIrAConfiguracionFiscal = { navController.navigate("facturacion_electronica") }
            )
        }
        composable("config_sucursales") {
            // Guardián de ruta: dueño + Sede Principal (regla única PermisoSucursales).
            val motivoBloqueo = PermisoSucursales.mensajeBloqueo(
                esDueno = PuertaDueno.esDueno(rolNombre = SessionManager.rol),
                esSedePrincipal = SessionManager.sucursalIdEfectiva.equals("principal", true)
            )
            if (motivoBloqueo == null) {
                pantallaSucursales()
            } else {
                PantallaMensajeBloqueo(
                    titulo = "Acceso restringido",
                    mensaje = motivoBloqueo
                )
            }
        }
        composable("sucursales") {
            // Guardián de ruta: dueño + Sede Principal (regla única PermisoSucursales).
            val motivoBloqueo = PermisoSucursales.mensajeBloqueo(
                esDueno = PuertaDueno.esDueno(rolNombre = SessionManager.rol),
                esSedePrincipal = SessionManager.sucursalIdEfectiva.equals("principal", true)
            )
            if (motivoBloqueo == null) {
                pantallaSucursales()
            } else {
                PantallaMensajeBloqueo(
                    titulo = "Acceso restringido",
                    mensaje = motivoBloqueo
                )
            }
        }

        val pantallaUsuarios: @Composable () -> Unit = {
            val vm: UsuariosViewModel = viewModel()
            UsuariosScreen(
                viewModel = vm,
                onVolver = { navController.popBackStack() }
            )
        }
        composable("config_usuarios") { pantallaUsuarios() }
        composable("usuarios") { pantallaUsuarios() }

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
                    mensaje = "Solo la administración puede acceder a este módulo."
                )
            }
        }
        composable("config_plan") { pantallaPlanProtegida() }
        composable("plan") { pantallaPlanProtegida() }

        // Mapeos de catálogo
        composable("recetas") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "NUEVA VENTA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("sustancias_controladas") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "NUEVA VENTA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
            )
        }
        composable("cupones_campanas") {
            com.app.administradorfarmadon.ventas.ui.PuntoVentaScreen(
                pestanaInicial = "NUEVA VENTA",
                onVolver = { navController.popBackStack() },
                onNavigate = { ruta -> navController.navigate(ruta) }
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
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    } catch (e: Exception) {
        android.util.Log.w("FARMADON_NAV", "Navegación a módulo sin ruta: ${e.message}", e)
    }
}
