package com.app.administradorfarmadon.inventario.crearproductogeneral.ui

import android.content.res.Configuration
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.BannerCampoFaltanteApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.BotonGuardarFichaApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CabeceraProductoApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.FocosCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CampoActivoCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CAMPOS_EXCLUSIVOS_MEDICAMENTO
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.generarCodigoEan13Interno
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.mensajeCampoFaltanteApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.mensajeValidacionApple
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.recibeTecladoFisico
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.tecladoFisicoCrearProducto
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.DialogoTutorialContextual
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadCategoria
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadLaboratorio
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadPrincipioActivo
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LocalAccionLimpiar
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LocalAccionPegar
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoGeneralViewModel
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.EstadoGuardadoProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.GuardasCrearProducto
import com.app.administradorfarmadon.inventario.compartido.logica.GuardasFichaProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.FichaHeredable
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoIaSugerencia
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.ui.producto.FormularioProductoAppleLimpio
import com.app.administradorfarmadon.inventario.compartido.ui.producto.FormularioProductoFichaApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Ancho mínimo (dp) para trabajar con dos columnas en horizontal: formulario a la izquierda
 * y dock de teclado dedicado a la derecha. En cualquier tablet u orientación horizontal
 * de más de 600dp activa este layout para que el teclado nunca tape el formulario.
 */
private val ANCHO_DOS_COLUMNAS = 600.dp

/**
 * Alto del teclado táctil en la versión compacta (pantallas angostas).
 *
 * Sin panel lateral, el teclado vive en la barra de abajo. Este alto cabe
 * junto con la línea de estado y el botón de guardar sin tapar la ficha.
 */
private val ALTO_TECLADO_COMPACTO = 290.dp

/**
 * Cuántos valores debe tener un catálogo para que merece la pena buscar.
 *
 * Con pocas opciones, buscar es ruido: se elige con un toque. A partir de
 * este número el panel suma el buscador y el teclado para filtrar.
 */
private const val UMBRAL_BUSQUEDA_CATALOGO = 8

/**
 * Pantalla de creación con una barra superior clara y controles al estilo iOS.
 * En tablet horizontal el formulario y la vista previa comparten el mismo
 * desplazamiento vertical para recorrer juntos ambas columnas.
 *
 * @param onProductoCreado Aviso al terminar el alta.
 * @param onCargarStockInicial Aviso para abrir la entrada de stock inicial.
 * @param esOrigenRecepcion true si el alta nació de una factura de recepción.
 * @param onAtras Aviso para volver sin guardar.
 */
@Composable
fun CrearProductoGeneralScreen(
    viewModel: CrearProductoGeneralViewModel,
    onProductoCreado: (id: String, nombre: String) -> Unit,
    onCargarStockInicial: (String) -> Unit = {},
    onVerFicha: (String) -> Unit = {},
    esOrigenRecepcion: Boolean = false,
    onAtras: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val categoriasParaSelector = remember(state.categoriasParaResolver) {
        state.categoriasParaResolver.map { it.nombre }.sorted()
    }
    val laboratoriosParaSelector = remember(state.estadoLaboratoriosEnTexto) {
        (state.estadoLaboratoriosEnTexto as? EstadoCatalogo.Disponible)?.items.orEmpty()
    }
    val tecladoEnPantalla by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val configuracion = LocalConfiguration.current
    val mostrarPanelLateral = (configuracion.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        configuracion.screenWidthDp >= ANCHO_DOS_COLUMNAS.value) ||
        configuracion.screenWidthDp >= 720
    var mostrarDialogoDescartar by remember { mutableStateOf(false) }
    var saliendo by remember { mutableStateOf(false) }
    fun salirUnaVez() {
        if (saliendo) return
        saliendo = true
        onAtras()
    }
    var bannerCodigoEscaneado by remember { mutableStateOf<String?>(null) }
    var avisoCampoFaltante by remember { mutableStateOf<Pair<String, String>?>(null) }
    var avisoCampoFaltanteVersion by remember { mutableIntStateOf(0) }
    var campoActivo by remember { mutableStateOf(CampoActivoCrearProducto.NOMBRE) }
    var selectorAbiertoId by remember { mutableStateOf<String?>(null) }
    var busquedaCategoria by rememberSaveable { mutableStateOf("") }
    var busquedaPrincipio by rememberSaveable { mutableStateOf("") }
    var busquedaForma by rememberSaveable { mutableStateOf("") }
    var busquedaLaboratorio by rememberSaveable { mutableStateOf("") }
    var busquedaEmpaque by rememberSaveable { mutableStateOf("") }
    var busquedaUnidad by rememberSaveable { mutableStateOf("") }
    var busquedaUnidadConcentracion by rememberSaveable { mutableStateOf("") }
    var tecladoMinimizado by rememberSaveable { mutableStateOf(false) }
    // null = concentración principal; índice = concentración de un principio adicional.
    var indiceConcentracionAdicionalActivo by remember { mutableStateOf<Int?>(null) }
    val densidad = LocalDensity.current
    val focusManager = LocalFocusManager.current

    /**
     * Cierra el selector abierto y deja limpios los buscadores de catálogo.
     *
     * La pantalla es dueña de esta decisión para que Atrás, Escape, un toque
     * en una zona vacía o cualquier acción exterior puedan cerrarlo sin
     * depender del formulario.
     */
    fun cerrarSelector() {
        if (selectorAbiertoId == null) return
        selectorAbiertoId = null
        busquedaCategoria = ""
        busquedaPrincipio = ""
        busquedaForma = ""
        busquedaLaboratorio = ""
        busquedaEmpaque = ""
        busquedaUnidad = ""
    }

    // Un solo conteo para los dos botones: la cabecera (horizontal) y la barra
    // inferior (vertical) reciben este mismo estado ya resuelto.
    val esperaParedAntiPrisa = recordarParedAntiPrisa(state)
    var mostrarGuiaProducto by remember { mutableStateOf(false) }

    // Los errores de guardado no se muestran rojos dentro del formulario: viajan
    // al mismo aviso flotante de arriba que explica y deja la pantalla usable.
    LaunchedEffect(state.mensajeErrorGuardado) {
        val errorGuardado = state.mensajeErrorGuardado
        if (!errorGuardado.isNullOrBlank()) {
            avisoCampoFaltante = "No se pudo guardar" to errorGuardado
        }
    }

    /** Escribe la concentración completa (chip o borrar todo) en la fila activa. */
    fun escribirConcentracionCompleta(nueva: String) {
        val indice = indiceConcentracionAdicionalActivo
        if (indice != null && indice in state.principiosActivosAdicionales.indices) {
            viewModel.onConcentracionPrincipioAdicionalChanged(indice, nueva)
        } else {
            viewModel.onConcentracionFarmaceuticaChanged(nueva)
        }
    }

    val focos = remember { FocosCrearProducto() }
    val alcance = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    /**
     * Activa un campo del formulario y asegura su visibilidad suave en pantalla.
     * El teclado permanece siempre visible y listo para escribir.
     */
    fun activarCampo(campo: CampoActivoCrearProducto) {
        campoActivo = campo
        tecladoMinimizado = false
        alcance.llevarAlCampo {
            when (campo) {
                CampoActivoCrearProducto.NOMBRE -> focos.nombreVista.bringIntoView()
                CampoActivoCrearProducto.CATEGORIA -> focos.categoria.bringIntoView()
                CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
                CampoActivoCrearProducto.CONCENTRACION,
                CampoActivoCrearProducto.UNIDAD_CONCENTRACION,
                CampoActivoCrearProducto.FORMA_FARMACEUTICA,
                CampoActivoCrearProducto.LABORATORIO,
                CampoActivoCrearProducto.REGISTRO_SANITARIO -> focos.farmaceutico.bringIntoView()
                CampoActivoCrearProducto.EMPAQUE,
                CampoActivoCrearProducto.PRESENTACION,
                CampoActivoCrearProducto.UNIDAD_MEDIDA,
                CampoActivoCrearProducto.PRECIO_VENTA -> focos.presentacion.bringIntoView()
                CampoActivoCrearProducto.CODIGO_BARRAS -> focos.codigoBarras.bringIntoView()
            }
        }
    }

    /**
     * Lleva la vista al campo dueño del error priorizado.
     *
     * Mantiene el contexto del teclado físico y prepara el selector cuando el
     * formulario lo controla desde la pantalla. Así la píldora no queda como un
     * aviso sin destino.
     */
    fun guiarAErrorValidacion(campoClave: String?) {
        when (campoClave) {
            "nombre" -> activarCampo(CampoActivoCrearProducto.NOMBRE)
            "categoria" -> {
                activarCampo(CampoActivoCrearProducto.CATEGORIA)
                selectorAbiertoId = "categoria"
            }

            "codigoBarras" -> activarCampo(CampoActivoCrearProducto.CODIGO_BARRAS)
            "principioActivo" -> {
                activarCampo(CampoActivoCrearProducto.PRINCIPIO_ACTIVO)
                selectorAbiertoId = "principio_activo"
            }

            "concentracionFarmaceutica" -> {
                indiceConcentracionAdicionalActivo = null
                activarCampo(CampoActivoCrearProducto.CONCENTRACION)
            }

            "formaFarmaceutica" -> {
                activarCampo(CampoActivoCrearProducto.FORMA_FARMACEUTICA)
                selectorAbiertoId = "forma_farmaceutica"
            }

            "laboratorio" -> {
                activarCampo(CampoActivoCrearProducto.LABORATORIO)
                selectorAbiertoId = "laboratorio"
            }

            "registroSanitario" -> activarCampo(CampoActivoCrearProducto.REGISTRO_SANITARIO)
            "condicionComercial" -> alcance.llevarAlCampo { focos.condicionComercial.bringIntoView() }
            "empaque" -> {
                activarCampo(CampoActivoCrearProducto.EMPAQUE)
                selectorAbiertoId = "empaque"
            }

            "cantidadContenido" -> activarCampo(CampoActivoCrearProducto.PRESENTACION)
            "unidadMedida" -> {
                activarCampo(CampoActivoCrearProducto.UNIDAD_MEDIDA)
                selectorAbiertoId = "unidad_medida"
            }

            "principiosAdicionales" -> {
                val pendiente = state.camposPendientes.firstOrNull { it.startsWith("Concentración de ") }
                val nombrePrincipio = pendiente?.removePrefix("Concentración de ")?.trim()
                val indice = state.principiosActivosAdicionales.indexOfFirst { it.nombre.trim() == nombrePrincipio }
                activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                indiceConcentracionAdicionalActivo = indice.takeIf { it >= 0 }
            }

            else -> Unit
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
        if (campoActivo == CampoActivoCrearProducto.FORMA_FARMACEUTICA) {
            busquedaForma += char
            return
        }
        if (campoActivo == CampoActivoCrearProducto.LABORATORIO) {
            // El texto tecleado filtra el catálogo de laboratorios; el valor
            // elegido se fija al tocar una opción o al crear uno nuevo.
            busquedaLaboratorio += char
            return
        }
        if (campoActivo == CampoActivoCrearProducto.EMPAQUE) {
            busquedaEmpaque += char
            return
        }
        if (campoActivo == CampoActivoCrearProducto.UNIDAD_MEDIDA) {
            busquedaUnidad += char
            return
        }
        if (campoActivo == CampoActivoCrearProducto.UNIDAD_CONCENTRACION) {
            busquedaUnidadConcentracion += char
            return
        }
        if (!campoActivo.aceptaTextoLibre) return
        when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE -> viewModel.onNombreChanged(estadoActual.nombre + char)
            // La dosis es UN texto en la ficha ("500 mg"): el teclado físico
            // escribe tal cual lo que la persona ve, sin partir valor y
            // unidad (partirlo descartaba la "m" y guardaba "500 g").
            CampoActivoCrearProducto.CONCENTRACION -> {
                val indice = indiceConcentracionAdicionalActivo
                val actual = if (indice != null && indice in estadoActual.principiosActivosAdicionales.indices) {
                    estadoActual.principiosActivosAdicionales[indice].concentracion
                } else {
                    estadoActual.concentracionFarmaceutica
                }
                escribirConcentracionCompleta(actual + char)
            }
            CampoActivoCrearProducto.CODIGO_BARRAS -> viewModel.onCodigoBarrasChanged(estadoActual.codigoBarras + char)
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> viewModel.onRegistroSanitarioChanged(estadoActual.registroSanitario + char)
            CampoActivoCrearProducto.PRESENTACION -> viewModel.onCantidadContenidoChanged(estadoActual.cantidadContenido + char)
            CampoActivoCrearProducto.PRECIO_VENTA -> viewModel.onPrecioVentaChanged(estadoActual.precioVentaTexto + char)
            else -> Unit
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
        if (campoActivo == CampoActivoCrearProducto.FORMA_FARMACEUTICA) {
            if (busquedaForma.isNotEmpty()) busquedaForma = busquedaForma.dropLast(1)
            return
        }
        if (campoActivo == CampoActivoCrearProducto.LABORATORIO) {
            if (busquedaLaboratorio.isNotEmpty()) busquedaLaboratorio = busquedaLaboratorio.dropLast(1)
            return
        }
        if (campoActivo == CampoActivoCrearProducto.EMPAQUE) {
            if (busquedaEmpaque.isNotEmpty()) busquedaEmpaque = busquedaEmpaque.dropLast(1)
            return
        }
        if (campoActivo == CampoActivoCrearProducto.UNIDAD_MEDIDA) {
            if (busquedaUnidad.isNotEmpty()) busquedaUnidad = busquedaUnidad.dropLast(1)
            return
        }
        if (campoActivo == CampoActivoCrearProducto.UNIDAD_CONCENTRACION) {
            if (busquedaUnidadConcentracion.isNotEmpty()) busquedaUnidadConcentracion = busquedaUnidadConcentracion.dropLast(1)
            return
        }
        if (!campoActivo.aceptaTextoLibre) return
        when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE -> if (estadoActual.nombre.isNotEmpty()) viewModel.onNombreChanged(estadoActual.nombre.dropLast(1))
            CampoActivoCrearProducto.CONCENTRACION -> {
                val indice = indiceConcentracionAdicionalActivo
                val actual = if (indice != null && indice in estadoActual.principiosActivosAdicionales.indices) {
                    estadoActual.principiosActivosAdicionales[indice].concentracion
                } else {
                    estadoActual.concentracionFarmaceutica
                }
                if (actual.isNotEmpty()) escribirConcentracionCompleta(actual.dropLast(1))
            }
            CampoActivoCrearProducto.CODIGO_BARRAS -> if (estadoActual.codigoBarras.isNotEmpty()) viewModel.onCodigoBarrasChanged(estadoActual.codigoBarras.dropLast(1))
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> if (estadoActual.registroSanitario.isNotEmpty()) viewModel.onRegistroSanitarioChanged(estadoActual.registroSanitario.dropLast(1))
            CampoActivoCrearProducto.PRESENTACION -> if (estadoActual.cantidadContenido.isNotEmpty()) viewModel.onCantidadContenidoChanged(estadoActual.cantidadContenido.dropLast(1))
            CampoActivoCrearProducto.PRECIO_VENTA -> if (estadoActual.precioVentaTexto.isNotEmpty()) {
                viewModel.onPrecioVentaChanged(estadoActual.precioVentaTexto.dropLast(1))
            }
            else -> Unit
        }
    }

    fun onBorrarTodoPulsado() {
        when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE -> viewModel.onNombreChanged("")
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> {
                busquedaPrincipio = ""
                viewModel.onPrincipioActivoChanged("")
            }
            CampoActivoCrearProducto.CONCENTRACION -> escribirConcentracionCompleta("")
            CampoActivoCrearProducto.FORMA_FARMACEUTICA -> {
                busquedaForma = ""
                viewModel.onFormaFarmaceuticaChanged("")
            }
            CampoActivoCrearProducto.CODIGO_BARRAS -> viewModel.onCodigoBarrasChanged("")
            CampoActivoCrearProducto.CATEGORIA -> {
                busquedaCategoria = ""
                viewModel.onCategoriaSelected("")
            }
            CampoActivoCrearProducto.LABORATORIO -> {
                busquedaLaboratorio = ""
                viewModel.onLaboratorioChanged("")
            }
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> viewModel.onRegistroSanitarioChanged("")
            CampoActivoCrearProducto.PRESENTACION -> viewModel.onCantidadContenidoChanged("")
            CampoActivoCrearProducto.PRECIO_VENTA -> viewModel.onPrecioVentaChanged("")
            CampoActivoCrearProducto.EMPAQUE -> {
                busquedaEmpaque = ""
                viewModel.onEmpaqueSelected("", state.unidadMedida)
            }
            CampoActivoCrearProducto.UNIDAD_MEDIDA -> {
                busquedaUnidad = ""
                viewModel.onUnidadMedidaSelected("")
            }
            CampoActivoCrearProducto.UNIDAD_CONCENTRACION -> {
                busquedaUnidadConcentracion = ""
                val (dosisVal, _) = CatalogoFarmaceutico.separarDosis(state.concentracionFarmaceutica)
                viewModel.onConcentracionFarmaceuticaChanged(CatalogoFarmaceutico.unirDosis(dosisVal, ""))
            }
        }
    }

    val clipboardManager = LocalClipboardManager.current
    fun onPegarPulsado() {
        val textoPegado = clipboardManager.getText()?.text?.trim() ?: return
        if (textoPegado.isNotEmpty()) {
            onTeclaPulsada(textoPegado)
        }
    }

    /**
     * Atajo del panel: un valor listo para usar en el campo activo.
     *
     * En los campos de texto libre el atajo se suma al valor que ya hay. En los
     * campos de catálogo el atajo ES el valor: se elige el elemento real del
     * catálogo (con su id cuando es un principio activo), nunca un texto suelto.
     *
     * @param chip Valor del atajo pulsado.
     */
    fun onChipPulsado(chip: String) {
        val estadoActual = viewModel.uiState.value
        val prefijo = chip.removePrefix("+ ").trim()
        when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE -> {
                val actual = estadoActual.nombre.trim()
                val nuevo = if (actual.isEmpty()) prefijo else "$actual $prefijo"
                viewModel.onNombreChanged(nuevo)
            }
            CampoActivoCrearProducto.CONCENTRACION -> escribirConcentracionCompleta(prefijo)
            // Los campos de catálogo no usan atajos: su lista completa la
            // muestra el panel derecho, de un toque o escribiendo en el
            // buscador. El laboratorio tampoco: filtra la lista del catálogo.
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
            CampoActivoCrearProducto.FORMA_FARMACEUTICA,
            CampoActivoCrearProducto.CATEGORIA,
            CampoActivoCrearProducto.LABORATORIO,
            CampoActivoCrearProducto.EMPAQUE,
            CampoActivoCrearProducto.UNIDAD_MEDIDA,
            CampoActivoCrearProducto.UNIDAD_CONCENTRACION,
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> Unit
            CampoActivoCrearProducto.CODIGO_BARRAS -> viewModel.onCodigoBarrasChanged(estadoActual.codigoBarras + prefijo)
            CampoActivoCrearProducto.PRESENTACION -> viewModel.onCantidadContenidoChanged(chip)
            CampoActivoCrearProducto.PRECIO_VENTA -> viewModel.onPrecioVentaChanged(chip)
        }
    }

    fun onSiguienteCampoPulsado() {
        val siguiente = when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE ->
                if (state.esMedicamento) CampoActivoCrearProducto.PRINCIPIO_ACTIVO
                else CampoActivoCrearProducto.CATEGORIA
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> CampoActivoCrearProducto.CONCENTRACION
            CampoActivoCrearProducto.CONCENTRACION -> CampoActivoCrearProducto.UNIDAD_CONCENTRACION
            CampoActivoCrearProducto.UNIDAD_CONCENTRACION -> CampoActivoCrearProducto.FORMA_FARMACEUTICA
            CampoActivoCrearProducto.FORMA_FARMACEUTICA -> CampoActivoCrearProducto.LABORATORIO
            CampoActivoCrearProducto.LABORATORIO -> CampoActivoCrearProducto.REGISTRO_SANITARIO
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> CampoActivoCrearProducto.CATEGORIA
            CampoActivoCrearProducto.CATEGORIA -> CampoActivoCrearProducto.EMPAQUE
            CampoActivoCrearProducto.EMPAQUE -> CampoActivoCrearProducto.PRESENTACION
            CampoActivoCrearProducto.PRESENTACION -> CampoActivoCrearProducto.UNIDAD_MEDIDA
            CampoActivoCrearProducto.UNIDAD_MEDIDA -> CampoActivoCrearProducto.CODIGO_BARRAS
            CampoActivoCrearProducto.CODIGO_BARRAS -> CampoActivoCrearProducto.PRECIO_VENTA
            CampoActivoCrearProducto.PRECIO_VENTA -> CampoActivoCrearProducto.NOMBRE
        }
        // Al entrar o salir de Concentración, la fila adicional vuelve a la
        // principal para que el teclado nunca escriba en una fila invisible.
        if (campoActivo == CampoActivoCrearProducto.CONCENTRACION ||
            siguiente == CampoActivoCrearProducto.CONCENTRACION
        ) {
            indiceConcentracionAdicionalActivo = null
        }
        activarCampo(siguiente)
    }

    /**
     * La pistola física disparó: el código va directo al campo de código de
     * barras (esté donde esté el cursor) y se confirma con el aviso verde.
     * La búsqueda en esta sede y en las demás arranca sola desde la puerta
     * única [viewModel.onCodigoBarrasDetectado].
     */
    fun onCodigoEscaneado(codigo: String) {
        cerrarSelector()
        bannerCodigoEscaneado = codigo
        viewModel.onCodigoBarrasDetectado(codigo)
    }

    /**
     * Alterna entre ficha de medicamento y producto general.
     *
     * Al pasar a General se oculta toda la sección médica: si el foco estaba
     * en un campo que deja de existir (o en la concentración de un principio
     * adicional), regresa al Nombre y cierra la fila adicional para que el
     * teclado nunca escriba en un campo invisible.
     */
    fun cambiarModoMedicamento(esMedicamento: Boolean) {
        cerrarSelector()
        if (!esMedicamento &&
            (campoActivo in CAMPOS_EXCLUSIVOS_MEDICAMENTO || indiceConcentracionAdicionalActivo != null)
        ) {
            campoActivo = CampoActivoCrearProducto.NOMBRE
            indiceConcentracionAdicionalActivo = null
        }
        viewModel.onCambiarModoMedicamento(esMedicamento)
    }

    /**
     * Guarda y, si falta algo, lleva la ficha al primer campo pendiente.
     *
     * La validación del ViewModel es síncrona: cuando vuelve,
     * `camposPendientes` ya está actualizado. El botón nunca se apaga por
     * datos faltantes, así que este toque siempre produce una explicación
     * visible y lleva a la persona al campo correcto.
     *
     * Antes de desplazar se fija el campo activo: el teclado táctil escribe
     * en el campo al que se saltó, no en el anterior. Al fijarlo por la puerta
     * única [activarCampo], el panel derecho muestra exactamente lo que ese
     * campo necesita (el teclado, o su catálogo). El tipo de producto, la
     * condición de venta y la condición comercial solo se desplazan: no son
     * campos de texto ni de catálogo.
     */
    fun guardarYEnfocar() {
        cerrarSelector()
        viewModel.guardarProducto()
        val estado = viewModel.uiState.value
        // Si el guardado ya arrancó, el panel de guardado toma la pantalla:
        // no hay formulario al que saltar.
        if (estado.estadoGuardado != EstadoGuardadoProducto.IDLE) return

        // La causa exacta vive en el estado único. Se proyecta a la píldora
        // superior y al campo dueño; no se repite como texto rojo en el input.
        val validacion = mensajeValidacionApple(estado.errores)
        if (validacion != null) {
            avisoCampoFaltante = validacion.titulo to validacion.subtitulo
            avisoCampoFaltanteVersion += 1
            guiarAErrorValidacion(validacion.campoClave)
            return
        }

        val pendientes = estado.camposPendientes
        if (pendientes.isEmpty()) return
        val primerPendiente = pendientes.first()
        avisoCampoFaltante = mensajeCampoFaltanteApple(primerPendiente)
        avisoCampoFaltanteVersion += 1
        when (primerPendiente) {
            "Nombre" -> activarCampo(CampoActivoCrearProducto.NOMBRE)

            "Categoría" -> {
                activarCampo(CampoActivoCrearProducto.CATEGORIA)
                selectorAbiertoId = "categoria"
            }

            "Principio activo" -> {
                activarCampo(CampoActivoCrearProducto.PRINCIPIO_ACTIVO)
                selectorAbiertoId = "principio_activo"
            }

            "Concentración" -> {
                activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                indiceConcentracionAdicionalActivo = null
            }

            "Forma farmacéutica" -> {
                activarCampo(CampoActivoCrearProducto.FORMA_FARMACEUTICA)
                selectorAbiertoId = "forma_farmaceutica"
            }

            "Laboratorio" -> {
                activarCampo(CampoActivoCrearProducto.LABORATORIO)
                selectorAbiertoId = "laboratorio"
            }

            "Registro sanitario" -> activarCampo(CampoActivoCrearProducto.REGISTRO_SANITARIO)
            "Condición de venta" -> alcance.llevarAlCampo { focos.condicionVenta.bringIntoView() }
            "Condición comercial" -> alcance.llevarAlCampo { focos.condicionComercial.bringIntoView() }

            "Envase" -> {
                activarCampo(CampoActivoCrearProducto.EMPAQUE)
                selectorAbiertoId = "empaque"
            }

            "Unidad" -> {
                activarCampo(CampoActivoCrearProducto.UNIDAD_MEDIDA)
                selectorAbiertoId = "unidad_medida"
            }

            "Contenido" -> activarCampo(CampoActivoCrearProducto.PRESENTACION)

            else -> {
                // "Concentración de <principio adicional>" y cualquier pendiente
                // nuevo viven en la tarjeta del medicamento.
                if (primerPendiente.startsWith("Concentración de ")) {
                    val principio = primerPendiente.removePrefix("Concentración de ").trim()
                    val indice = state.principiosActivosAdicionales.indexOfFirst {
                        it.nombre.trim() == principio
                    }
                    activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                    indiceConcentracionAdicionalActivo = indice.takeIf { it >= 0 }
                } else {
                    alcance.llevarAlCampo { focos.presentacion.bringIntoView() }
                }
            }
        }
    }

    LaunchedEffect(bannerCodigoEscaneado) {
        if (bannerCodigoEscaneado != null) {
            kotlinx.coroutines.delay(2400)
            bannerCodigoEscaneado = null
        }
    }

    LaunchedEffect(avisoCampoFaltante, avisoCampoFaltanteVersion) {
        if (avisoCampoFaltante != null) {
            kotlinx.coroutines.delay(3200)
            avisoCampoFaltante = null
        }
    }

    /**
     * Intenta salir de la ficha según en qué punto está el guardado.
     */
    fun intentarSalir() {
        cerrarSelector()
        if (GuardasCrearProducto.debeAvisarGuardandoEnCurso(state.estadoGuardado)) {
            viewModel.onSalidaPedidaDuranteGuardado()
            return
        }
        if (state.estadoGuardado == EstadoGuardadoProducto.EXITO) {
            onProductoCreado(state.productoGuardadoId ?: "", state.productoGuardadoNombre)
        } else if (state.tieneDatosSinGuardar) {
            mostrarDialogoDescartar = true
        } else {
            salirUnaVez()
        }
    }

    val tecladoVioraPadre = LocalVioraKeyboardController.current
    LaunchedEffect(tecladoVioraPadre) {
        tecladoVioraPadre?.cerrar()
    }
    ProveedorTecladoVioraSiFalta {
    val tecladoVioraCrear = LocalVioraKeyboardController.current
    var selectorAnterior by remember { mutableStateOf<String?>(null) }
    // Selectores sin buscador cierran el teclado al abrirse; los selectores con
    // buscador integrado (principio, categoría, laboratorio, forma, envase, unidad)
    // conservan su foco para escribir en el popover con teclado físico o iPadOS.
    LaunchedEffect(selectorAbiertoId) {
        if (selectorAnterior != null && selectorAbiertoId == null) {
            tecladoVioraCrear?.cerrar()
        }
        selectorAnterior = selectorAbiertoId
        if (selectorAbiertoId == "condicion_comercial") {
            tecladoVioraCrear?.cerrar()
            focusManager.clearFocus(force = true)
        }
    }
    LaunchedEffect(state.estadoGuardado) {
        if (state.estadoGuardado != EstadoGuardadoProducto.IDLE) {
            tecladoVioraCrear?.cerrar()
            focusManager.clearFocus(force = true)
        }
    }
    BackHandler {
        when {
            tecladoVioraCrear?.sesionActiva != null -> {
                tecladoVioraCrear.cerrar()
                focusManager.clearFocus(force = true)
            }
            selectorAbiertoId != null -> cerrarSelector()
            else -> {
                focusManager.clearFocus(force = true)
                intentarSalir()
            }
        }
    }

    // Salida que quedó pendiente durante el guardado: si terminó bien, sale
    // sola al inventario; si falló o volvió al reposo, se queda para mostrar
    // el error o el aviso que corresponda.
    LaunchedEffect(state.estadoGuardado, state.salidaPendienteTrasGuardado) {
        if (!state.salidaPendienteTrasGuardado) return@LaunchedEffect
        if (state.estadoGuardado == EstadoGuardadoProducto.EXITO) {
            viewModel.onSalidaPendienteConsumida()
            onProductoCreado(state.productoGuardadoId ?: "", state.productoGuardadoNombre)
        } else if (state.estadoGuardado != EstadoGuardadoProducto.GUARDANDO) {
            viewModel.onSalidaPendienteConsumida()
        }
    }

    // Todo lo visible (diálogos incluidos) va aquí; nada lo envuelve.
    // ── AVISO: CÓDIGO DE BARRAS YA EXISTENTE ──
    state.productoExistenteDuplicado?.takeIf { !state.avisoDuplicadoPospuesto }?.let { (prodId, nombreExistente) ->
        DialogoAccionApple(
            icono = Icons.Outlined.Inventory2,
            colorIcono = EstiloApple.ambar,
            titulo = "Código de barras ya registrado",
            mensaje = "El código ingresado ya pertenece a \"$nombreExistente\" en el inventario de esta farmacia.",
            onCerrar = { viewModel.posponerAvisoDuplicado() },
            textoPrincipal = "Ingresar stock / ver producto",
            onPrincipal = {
                viewModel.descartarProductoDuplicadoDetectado()
                onCargarStockInicial(prodId)
            }
        )
    }

    // ── AVISO: NOMBRE MUY PARECIDO A OTRO PRODUCTO (typo de 2 letras) ──
    // No bloquea solo: la persona decide si es un producto distinto.
    state.parecidoPorConfirmar?.let { similar ->
        val mensajeParecido = if (state.esMedicamento) {
            "\"${similar.descripcionVisible()}\". Si es el mismo producto con otro nombre, revisa el nombre. Si es de otro laboratorio, concentración o envase, indícalo en la ficha. Si es distinto, confirma para crearlo."
        } else {
            "\"${similar.descripcionVisible()}\". Si es el mismo producto con otro nombre, revisa el nombre comercial (incluyendo la marca en el nombre) o la presentación (envase y contenido). Si es distinto, confirma para crearlo."
        }
        DialogoAccionApple(
            icono = Icons.Outlined.WarningAmber,
            colorIcono = EstiloApple.ambar,
            titulo = "Se parece a un producto que ya tienes",
            mensaje = mensajeParecido,
            onCerrar = { viewModel.descartarParecido() },
            textoPrincipal = "Revisar el nombre",
            onPrincipal = { viewModel.descartarParecido() },
            textoSecundario = "Es un producto distinto, crear",
            onSecundario = { viewModel.confirmarParecidoYCrear() }
        )
    }

    // ── AVISO: CATEGORÍA MUY PARECIDA A UNA EXISTENTE ──
    // El primer "Guardar" jamás se queda mudo: la persona decide con la
    // verdad a la vista si es la misma categoría o una nueva (R19/R28).
    state.avisoCategoriaParecida?.let { mensaje ->
        DialogoAccionApple(
            icono = Icons.Outlined.WarningAmber,
            colorIcono = EstiloApple.ambar,
            titulo = "Se parece a una categoría que ya tienes",
            mensaje = mensaje,
            onCerrar = { viewModel.descartarAvisoCategoriaParecida() },
            textoPrincipal = "Revisar la categoría",
            onPrincipal = { viewModel.descartarAvisoCategoriaParecida() },
            textoSecundario = "Es distinta, crear",
            onSecundario = { viewModel.confirmarCategoriaNuevaYCrear() }
        )
    }

    // Espera honesta: la persona pidió salir a mitad del guardado. El
    // diálogo se queda hasta que termina (no se pierde como un brindis).
    if (state.salidaPendienteTrasGuardado && state.estadoGuardado == EstadoGuardadoProducto.GUARDANDO) {
        DialogoGuardandoEnCurso()
    }

    if (mostrarDialogoDescartar) {
        DialogoDescartarLimpioApple(
            titulo = "¿Salir sin guardar?",
            mensaje = "Perderás los datos que ingresaste en esta ficha.",
            onCerrar = { mostrarDialogoDescartar = false },
            onDescartar = {
                mostrarDialogoDescartar = false
                salirUnaVez()
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .despejarTecladoViora()
            // Teclado físico: escribe en el campo activo por los mismos
            // caminos que el panel derecho. Se apaga con un diálogo encima
            // o mientras se guarda. La pistola física dispara su código
            // directo al campo de código de barras desde aquí mismo.
            .recibeTecladoFisico(
                reclamarDeNuevo = listOf(
                    mostrarDialogoDescartar,
                    state.productoExistenteDuplicado,
                    state.parecidoPorConfirmar,
                    state.avisoCategoriaParecida,
                    state.estadoGuardado
                )
            )
            .tecladoFisicoCrearProducto(
                habilitado = !mostrarDialogoDescartar &&
                    state.productoExistenteDuplicado == null &&
                    state.parecidoPorConfirmar == null &&
                    state.avisoCategoriaParecida == null &&
                    state.estadoGuardado == EstadoGuardadoProducto.IDLE,
                onTexto = ::onTeclaPulsada,
                onBorrar = ::onBorrarPulsado,
                onBorrarTodo = ::onBorrarTodoPulsado,
                onPegar = ::onPegarPulsado,
                onSiguiente = ::onSiguienteCampoPulsado,
                onCodigoEscaneado = ::onCodigoEscaneado,
                onTecleoHumano = {
                    if (UxPrefs.minimizarTecladoProductoAlTeclear) {
                        tecladoMinimizado = true
                    }
                },
                onEscape = ::cerrarSelector
            )
            .cierraSelectorAlTocarFondo(::cerrarSelector)
    ) {
        // Pill verde: la pistola dejó el código asignado.
        BannerCodigoEscaneadoApple(
            codigo = bannerCodigoEscaneado,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp)
                .zIndex(10f)
        )

        // Píldora Dynamic Island: la validación de Guardar baja desde arriba,
        // respeta la barra de estado y se recrea en cada intento para volver a animarse.
        key(avisoCampoFaltanteVersion) {
            BannerCampoFaltanteApple(
                titulo = avisoCampoFaltante?.first,
                subtitulo = avisoCampoFaltante?.second,
                onDismiss = { avisoCampoFaltante = null },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                    .padding(top = 10.dp)
                    .zIndex(12f)
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            if (state.estadoGuardado == EstadoGuardadoProducto.IDLE) {
                FormularioProductoAppleLimpio(
                    titulo = "Nuevo producto",
                    esMedicamento = state.esMedicamento,
                    bloquearCambioTipo = false,
                    onCambiarTipo = ::cambiarModoMedicamento,
                    nombre = state.nombre,
                    onNombreChange = viewModel::onNombreChanged,
                    // Guardar proyecta sus errores a la píldora superior. No se
                    // repite el texto rojo debajo de cada campo en esta pantalla.
                    errorNombre = null,
                    categoria = state.categoriaNombre,
                    // La misma lista de Editar: orden alfabético para que la
                    // categoría que la persona busca esté siempre donde la vio.
                    categoriasDisponibles = categoriasParaSelector,
                    onCategoriaChange = viewModel::onCategoriaSelected,
                    errorCategoria = null,
                    codigoBarras = state.codigoBarras,
                    onCodigoBarrasChange = viewModel::onCodigoBarrasChanged,
                    onGenerarCodigo = {
                        viewModel.onCodigoBarrasChanged(generarCodigoEan13Interno())
                    },
                    errorCodigoBarras = null,
                    principioActivo = state.principioActivo,
                    estadoPrincipiosActivos = state.estadoPrincipiosActivosGlobales,
                    onPrincipioActivoGlobalSelected = viewModel::onPrincipioActivoGlobalSelected,
                    onPrincipioActivoGlobalCrear = { nombre, agregar, requiereRevision ->
                        viewModel.crearPrincipioActivoGlobal(nombre, agregar, requiereRevision)
                    },
                    creandoPrincipioActivo = state.creandoPrincipioActivoGlobal,
                    errorPrincipioActivoGlobal = state.errorPrincipioActivoGlobal,
                    selectorPrincipioAbierto = selectorAbiertoId == "principio_activo",
                    onSelectorPrincipioAbrirChange = { abrir ->
                        if (abrir) {
                            viewModel.onDescartarErrorPrincipioActivoGlobal()
                            activarCampo(CampoActivoCrearProducto.PRINCIPIO_ACTIVO)
                            selectorAbiertoId = "principio_activo"
                        } else {
                            selectorAbiertoId = null
                        }
                    },
                    selectorAbiertoId = selectorAbiertoId,
                    onSelectorAbiertoChange = { id -> selectorAbiertoId = id },
                    busquedaPrincipio = busquedaPrincipio,
                    onBusquedaPrincipioChange = { busquedaPrincipio = it },
                    errorPrincipioActivo = null,
                    principiosAdicionales = state.principiosActivosAdicionales,
                    onAgregarPrincipioActivo = viewModel::onAgregarPrincipioActivo,
                    onQuitarPrincipioAdicional = viewModel::onQuitarPrincipioActivoAdicional,
                    onQuitarPrincipioPrincipal = viewModel::onQuitarPrincipioActivoPrincipal,
                    onConcentracionAdicionalChange = viewModel::onConcentracionPrincipioAdicionalChanged,
                    onConcentracionPrincipalTocada = {
                        indiceConcentracionAdicionalActivo = null
                        activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                    },
                    onConcentracionAdicionalTocada = { indice ->
                        indiceConcentracionAdicionalActivo = indice
                        activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                    },
                    errorPrincipiosAdicionales = null,
                    concentracionFarmaceutica = state.concentracionFarmaceutica,
                    onConcentracionFarmaceuticaChange = viewModel::onConcentracionFarmaceuticaChanged,
                    errorConcentracion = null,
                    formaFarmaceutica = state.formaFarmaceutica,
                    formasDisponibles = state.formasFarmaceuticasDisponibles,
                    onFormaFarmaceuticaChange = viewModel::onFormaFarmaceuticaChanged,
                    errorFormaFarmaceutica = null,
                    laboratorio = state.laboratorio,
                    laboratoriosDisponibles = laboratoriosParaSelector,
                    onLaboratorioSelected = viewModel::onLaboratorioChanged,
                    errorLaboratorio = null,
                    registroSanitario = state.registroSanitario,
                    onRegistroSanitarioChange = viewModel::onRegistroSanitarioChanged,
                    errorRegistroSanitario = null,
                    requiereReceta = state.requiereReceta,
                    onRequiereRecetaChange = { requiere ->
                        viewModel.onCondicionVentaChanged(
                            if (requiere) CondicionVenta.RECETA_MEDICA.clave else CondicionVenta.VENTA_LIBRE.clave
                        )
                    },
                    condicionComercial = state.condicionComercial,
                    onCondicionComercialChange = viewModel::onCondicionComercialChanged,
                    errorCondicionComercial = null,
                    empaque = state.empaque,
                    empaquesDisponibles = state.empaquesCompatiblesFicha,
                    onEmpaqueChange = { emp -> viewModel.onEmpaqueSelected(emp) },
                    errorEmpaque = null,
                    cantidadContenido = state.cantidadContenido,
                    onCantidadContenidoChange = viewModel::onCantidadContenidoChanged,
                    errorCantidad = null,
                    unidadMedida = state.unidadMedida,
                    unidadesDisponibles = state.unidadesContenidoCompatiblesFicha,
                    onUnidadMedidaChange = viewModel::onUnidadMedidaSelected,
                    errorUnidad = null,
                    permiteFraccionar = state.permiteFraccionar,
                    onPermiteFraccionarChange = viewModel::onPermiteFraccionarChanged,
                    onCampoTocado = ::activarCampo,
                    mostrarPrecio = true,
                    precioEditable = true,
                    precioVentaTexto = state.precioVentaTexto,
                    onPrecioVentaChange = viewModel::onPrecioVentaChanged,
                    bloquearIdentidadFisica = false,
                    estaGuardando = state.estadoGuardado == EstadoGuardadoProducto.GUARDANDO,
                    puedeGuardar = !esperaParedAntiPrisa.activa && state.estadoGuardado != EstadoGuardadoProducto.GUARDANDO,
                    mensajeErrorGeneral = state.mensajeErrorGuardado,
                    onCancelar = ::intentarSalir,
                    onGuardar = ::guardarYEnfocar,
                    onAbrirGuia = { mostrarGuiaProducto = true }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(EstiloApple.fondoAgrupado),
                    contentAlignment = Alignment.Center
                ) {
                    CrearResumenPanel(
                        state = state,
                        onRegistrarOtro = {
                            viewModel.onRegistrarOtroProducto()
                            campoActivo = CampoActivoCrearProducto.NOMBRE
                            indiceConcentracionAdicionalActivo = null
                        },
                        onSalir = { onProductoCreado(state.productoGuardadoId ?: "", state.productoGuardadoNombre) },
                        onReintentar = viewModel::onReintentarGuardado,
                        onEditar = viewModel::onVolverAEditarTrasError,
                        onCancelarGuardado = viewModel::cancelarGuardadoYVolverAEditar,
                        onPrecioChange = viewModel::onPrecioVentaChanged,
                        onGuardarPrecio = viewModel::guardarPrecioInicial,
                        onCargarStockInicial = onCargarStockInicial,
                        onVerFicha = onVerFicha,
                        esOrigenRecepcion = esOrigenRecepcion,
                        modifier = Modifier
                            .widthIn(max = if (state.estadoGuardado == EstadoGuardadoProducto.GUARDANDO) 380.dp else 430.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp)
                    )
                }
            }
        }
    DialogoTutorialContextual(
        visible = mostrarGuiaProducto,
        tutorialId = if (state.esMedicamento) "crear_medicamento" else "crear_producto_normal",
        onCerrar = { mostrarGuiaProducto = false }
    )
    }
    }
}



/**
 * La propuesta de la ayuda, en el flujo de la pantalla.
 *
 * Nace FUERA del panel de resumen y lo empuja hacia abajo (en pantalla angosta
 * empuja el formulario y queda encima de la barra). Entra desde arriba con
 * desvanecido y escala suave, como una tarjeta que se apoya sobre la mesa.
 * No es un diálogo y no tapa ningún campo.
 *
 * @param sugerencia Propuesta de la ayuda (null = no hay nada que mostrar).
 * @param visible true solo con propuesta pendiente.
 * @param nombreActual Nombre escrito, para el contexto de la tarjeta.
 * @param onUsar Aviso para aplicar la propuesta.
 * @param onDescartar Aviso para descartarla.
 * @param modifier Modificador del contenedor (ancho y márgenes los decide la pantalla).
 */
@Composable
private fun SugerenciaAyudaEnFlujo(
    sugerencia: ProductoIaSugerencia?,
    visible: Boolean,
    nombreActual: String,
    onUsar: () -> Unit,
    onDescartar: () -> Unit,
    modifier: Modifier = Modifier
) {
    AvisoEntraEnFlujo(visible = visible, modifier = modifier) {
        sugerencia?.let { propuesta ->
            TarjetaSugerenciaIa(
                sugerencia = propuesta,
                nombreActual = nombreActual,
                onUsar = onUsar,
                onDescartar = onDescartar,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * La ficha que ya existe en otra sede del negocio, en el flujo de la pantalla.
 *
 * Ocupa el MISMO lugar que la propuesta de la ayuda y nunca convive con ella:
 * dos tarjetas apiladas serían dos decisiones mezcladas. La ficha de otra sede
 * tiene prioridad porque es un dato real del inventario, no una interpretación.
 *
 * @param ficha Ficha encontrada (null = no hay nada que mostrar).
 * @param onUsar Aviso para heredar la ficha al formulario.
 * @param onDescartar Aviso para cerrarla sin cambiar nada.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun FichaOtraSedeEnFlujo(
    ficha: FichaHeredable?,
    onUsar: () -> Unit,
    onDescartar: () -> Unit,
    modifier: Modifier = Modifier
) {
    AvisoEntraEnFlujo(visible = ficha != null, modifier = modifier) {
        ficha?.let { encontrada ->
            TarjetaFichaOtraSede(
                ficha = encontrada,
                onUsar = onUsar,
                onDescartar = onDescartar,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Entrada y salida compartida de los avisos que se apoyan sobre la mesa.
 *
 * Una sola animación para todas las propuestas: entran desde arriba con
 * desvanecido y escala suave, y se van sin dejar hueco.
 *
 * @param visible true para mostrarlo.
 * @param modifier Modificador del contenedor.
 * @param contenido Tarjeta que se dibuja cuando está visible.
 */
@Composable
private fun AvisoEntraEnFlujo(
    visible: Boolean,
    modifier: Modifier = Modifier,
    contenido: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(120)) +
            slideInVertically(animationSpec = tween(140)) { alto -> -alto / 4 } +
            scaleIn(initialScale = 0.98f, animationSpec = tween(120)),
        exit = fadeOut(animationSpec = tween(100)) +
            slideOutVertically(animationSpec = tween(100)) { alto -> -alto / 4 } +
            scaleOut(targetScale = 0.98f, animationSpec = tween(100)),
        modifier = modifier.graphicsLayer { alpha = if (visible) 1f else 0f }
    ) {
        contenido()
    }
}

/**
 * Aviso de espera mientras la app guarda (la persona pidió salir).
 *
 * Bloquea hasta que el guardado termina: no se puede perder como un brindis
 * fugaz ni deja salir a mitad de la operación. Al terminar, la salida
 * pendiente se resuelve sola (en éxito sale, en error se queda mostrando).
 */
@Composable
private fun DialogoGuardandoEnCurso() {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp)),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, FDColors.Border),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = EstiloApple.acento,
                    modifier = Modifier.size(40.dp),
                    strokeWidth = 3.dp
                )
                Text(
                    text = "Guardando el producto…",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = GuardasCrearProducto.mensajeGuardandoEnCurso(),
                    style = EstiloApple.cuerpo.copy(fontSize = 14.sp, color = FDColors.TextSecondary),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Lleva la vista a una sección sin tumbar la pantalla si el ancla ya no está
 * montada (por ejemplo, un cambio de orientación en el mismo toque).
 *
 * El fallo queda registrado: si el ancla no está montada, la persona igual ve
 * el error en el formulario; cualquier otro fallo se guarda en el log para el
 * programador en vez de desaparecer en silencio (R19).
 *
 * @param accion Desplazamiento a ejecutar.
 */
private fun CoroutineScope.llevarAlCampo(accion: suspend () -> Unit) {
    launch {
        try {
            accion()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            // El campo ya no está en pantalla: la persona ve el error en el formulario.
            Log.w("CrearProducto", "Ancla de campo no montada: ${e.message}")
        } catch (e: Exception) {
            Log.e("CrearProducto", "No se pudo llevar la vista al campo pendiente", e)
        }
    }
}
