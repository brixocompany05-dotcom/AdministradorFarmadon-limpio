package com.app.administradorfarmadon.inventario.editarproductosinventario.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.DialogoTutorialContextual
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.logica.GuardasFichaProducto
import com.app.administradorfarmadon.inventario.compartido.ui.producto.FormularioProductoAppleLimpio
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.FocosCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CampoActivoCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CAMPOS_EXCLUSIVOS_MEDICAMENTO

import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.recibeTecladoFisico
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.tecladoFisicoCrearProducto
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoViewModel
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LocalAccionLimpiar
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LocalAccionPegar
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EstadoGuardadoEdicion
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.BannerCampoFaltanteApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CabeceraProductoApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.generarCodigoEan13Interno
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.mensajeCampoFaltanteApple
import com.app.administradorfarmadon.inventario.compartido.ui.producto.FormularioProductoFichaApple
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes.EditarResumenPanel
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes.toFarmacologicoProductoUi
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes.toIdentificacionProductoUi
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes.toPresentacionProductoUi
import com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes.toCrearProductoUiState
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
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
    var saliendo by remember { mutableStateOf(false) }
    fun salirUnaVez() {
        if (saliendo) return
        saliendo = true
        onNavigateBack()
    }
    var mostrarAvisoGuardando by remember { mutableStateOf(false) }
    var campoActivo by remember { mutableStateOf(CampoActivoCrearProducto.NOMBRE) }
    var selectorAbiertoId by remember { mutableStateOf<String?>(null) }
    var busquedaCategoria by rememberSaveable { mutableStateOf("") }
    var busquedaPrincipio by rememberSaveable { mutableStateOf("") }
    var busquedaForma by rememberSaveable { mutableStateOf("") }
    var busquedaLaboratorio by rememberSaveable { mutableStateOf("") }
    var busquedaEmpaque by rememberSaveable { mutableStateOf("") }
    var busquedaUnidad by rememberSaveable { mutableStateOf("") }
    var busquedaUnidadConcentracion by rememberSaveable { mutableStateOf("") }
    var indiceConcentracionAdicionalActivo by remember { mutableStateOf<Int?>(null) }
    var bannerCodigoEscaneado by remember { mutableStateOf<String?>(null) }
    var avisoCampoFaltante by remember { mutableStateOf<Pair<String, String>?>(null) }
    var tecladoMinimizado by rememberSaveable { mutableStateOf(false) }
    val focos = remember { FocosCrearProducto() }
    val alcance = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    /**
     * Cierra el selector abierto y deja limpios los buscadores de catálogo.
     *
     * La pantalla es dueña de esta decisión para que Atrás, Escape, un toque
     * en una zona vacía o cualquier acción exterior puedan cerrarlo sin
     * depender del formulario.
     */
    fun cerrarSelector() {
        // Limpia selectores y búsquedas de catálogo activo
        selectorAbiertoId = null
        busquedaEmpaque = ""
        busquedaUnidad = ""
        busquedaUnidadConcentracion = ""
        busquedaCategoria = ""
        busquedaPrincipio = ""
        busquedaForma = ""
        busquedaLaboratorio = ""
    }

    LaunchedEffect(productoId) {
        viewModel.init(productoId)
    }

    // Si el tipo o la protección de la ficha cambian, el teclado no puede
    // quedarse apuntando a un campo que dejó de existir o de ser editable.
    LaunchedEffect(
        state.modoMedicamento,
        state.hasStockOrHistory,
        state.fichaClinicaPorCompletar
    ) {
        if (campoActivo !in camposDisponiblesParaEdicion(state)) {
            campoActivo = CampoActivoCrearProducto.NOMBRE
            indiceConcentracionAdicionalActivo = null
        }
        cerrarSelector()
    }

    // El aviso verde de la pistola se apaga solo tras unos segundos (igual que en Crear).
    LaunchedEffect(bannerCodigoEscaneado) {
        if (bannerCodigoEscaneado != null) {
            kotlinx.coroutines.delay(2400)
            bannerCodigoEscaneado = null
        }
    }

    // Los errores de guardado no se muestran rojos dentro de la ficha: viajan al
    // aviso flotante de arriba, que explica y deja la pantalla usable.
    LaunchedEffect(state.mensajeErrorGuardado) {
        val errorGuardado = state.mensajeErrorGuardado
        if (!errorGuardado.isNullOrBlank()) {
            avisoCampoFaltante = "No se pudo guardar" to errorGuardado
        }
    }

    fun activarCampo(campo: CampoActivoCrearProducto) {
        campoActivo = campo
        tecladoMinimizado = false
        alcance.launch {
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

    /** Índice del principio adicional por nombre, para el foco del teclado. */
    fun estadoPrincipioPara(nombrePrincipio: String): Int? =
        viewModel.uiState.value.principiosActivosAdicionales
            .indexOfFirst { it.nombre.trim() == nombrePrincipio }
            .takeIf { it >= 0 }

    /**
     * Desplaza la ficha hasta el primer campo pendiente y fija el teclado
     * en él. Es la misma bitácora de campos que dibuja la pantalla.
     *
     * @param pendiente Primer pendiente tal como lo nombra el estado.
     */
    fun llevarAlCampoPendiente(pendiente: String) {
        when (pendiente) {
            "Nombre" -> {
                activarCampo(CampoActivoCrearProducto.NOMBRE)
                alcance.llevarAlCampo { focos.nombreVista.bringIntoView() }
            }

            "Categoría" -> {
                activarCampo(CampoActivoCrearProducto.CATEGORIA)
                alcance.llevarAlCampo { focos.categoria.bringIntoView() }
            }

            "Principio activo" -> {
                activarCampo(CampoActivoCrearProducto.PRINCIPIO_ACTIVO)
                alcance.llevarAlCampo { focos.farmaceutico.bringIntoView() }
            }

            "Concentración" -> {
                activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                indiceConcentracionAdicionalActivo = null
                alcance.llevarAlCampo { focos.farmaceutico.bringIntoView() }
            }

            "Forma farmacéutica" -> {
                selectorAbiertoId = "forma_farmaceutica"
                alcance.llevarAlCampo { focos.farmaceutico.bringIntoView() }
            }

            "Laboratorio" -> {
                selectorAbiertoId = "laboratorio"
                alcance.llevarAlCampo { focos.farmaceutico.bringIntoView() }
            }

            "Registro sanitario" -> {
                activarCampo(CampoActivoCrearProducto.REGISTRO_SANITARIO)
                alcance.llevarAlCampo { focos.farmaceutico.bringIntoView() }
            }

            "Condición de venta" -> alcance.llevarAlCampo { focos.condicionVenta.bringIntoView() }

            "Condición comercial" -> alcance.llevarAlCampo { focos.condicionComercial.bringIntoView() }

            "Envase" -> {
                selectorAbiertoId = "empaque"
                alcance.llevarAlCampo { focos.presentacion.bringIntoView() }
            }

            "Unidad" -> {
                selectorAbiertoId = "unidad_medida"
                alcance.llevarAlCampo { focos.presentacion.bringIntoView() }
            }

            "Contenido" -> {
                activarCampo(CampoActivoCrearProducto.PRESENTACION)
                alcance.llevarAlCampo { focos.presentacion.bringIntoView() }
            }

            else -> {
                if (pendiente.startsWith("Concentración de ")) {
                    val principio = pendiente.removePrefix("Concentración de ").trim()
                    val indice = estadoPrincipioPara(principio)
                    activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                    indiceConcentracionAdicionalActivo = indice
                    alcance.llevarAlCampo { focos.farmaceutico.bringIntoView() }
        
                    activarCampo(CampoActivoCrearProducto.NOMBRE)
                }
            }
        }
    }

    /**
     * Guarda y, si falta algo, lleva la ficha al primer campo pendiente.
     *
     * Misma regla que crear: el botón nunca se apaga por datos faltantes;
     * un toque explica y lleva a la persona al campo correcto. Solo se
     * bloquea mientras se guarda o cuando no hay cambios pendientes.
     *
     * Con campos pendientes o con el envase/cantidad inválidos, se guía
     * directo al campo sin tocar la validación ni desplazar la pantalla a
     * un panel de error: la validación sigue siendo la del ViewModel. Lo
     * que no se puede resolver aquí (categoría parecida, duplicados que el
     * ViewModel detecta, red, conflicto con otra persona) viaja por
     * [EditarProductoViewModel.guardarCambios] con su aviso propio.
     */
    fun guardarYEnfocar() {
        cerrarSelector()
        val estado = viewModel.uiState.value
        if (!estado.isAnyFieldChanged) return

        val pendiente = estado.camposPendientes.firstOrNull()
        if (pendiente != null) {
            avisoCampoFaltante = mensajeCampoFaltanteApple(pendiente)
            llevarAlCampoPendiente(pendiente)
            return
        }
        if (estado.productoExistenteDuplicado != null) {
            avisoCampoFaltante = "Código de barras duplicado" to "Este código ya pertenece a otro producto"
            activarCampo(CampoActivoCrearProducto.CODIGO_BARRAS)
            alcance.llevarAlCampo { focos.codigoBarras.bringIntoView() }
            return
        }
        if (!estado.envaseYUnidadCombinan || estado.contenidoMenorQuePresentacion) {
            avisoCampoFaltante = "Revisa la presentación" to "Verifica el envase, cantidad y unidad"
            activarCampo(CampoActivoCrearProducto.PRESENTACION)
            alcance.llevarAlCampo { focos.presentacion.bringIntoView() }
            return
        }
        viewModel.guardarCambios()
    }


    fun escribirConcentracionCompleta(nueva: String) {
        val indice = indiceConcentracionAdicionalActivo
        if (indice != null && indice in state.principiosActivosAdicionales.indices) {
            viewModel.onConcentracionPrincipioAdicionalChanged(indice, nueva)
        } else {
            viewModel.onConcentracionFarmaceuticaChanged(nueva)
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
            CampoActivoCrearProducto.PRESENTACION -> if (!estadoActual.hasStockOrHistory) viewModel.onCantidadContenidoChanged(estadoActual.cantidadContenido + char)
            // El precio no se edita en esta ficha: se fija desde Precios y
            // Presentaciones. Rama inerte, explícita para el contrato del teclado.
            CampoActivoCrearProducto.PRECIO_VENTA,
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
            CampoActivoCrearProducto.FORMA_FARMACEUTICA,
            CampoActivoCrearProducto.LABORATORIO,
            CampoActivoCrearProducto.EMPAQUE,
            CampoActivoCrearProducto.UNIDAD_MEDIDA,
            CampoActivoCrearProducto.UNIDAD_CONCENTRACION,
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
            CampoActivoCrearProducto.PRESENTACION -> if (!estadoActual.hasStockOrHistory && estadoActual.cantidadContenido.isNotEmpty()) viewModel.onCantidadContenidoChanged(estadoActual.cantidadContenido.dropLast(1))
            CampoActivoCrearProducto.PRECIO_VENTA,
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
            CampoActivoCrearProducto.FORMA_FARMACEUTICA,
            CampoActivoCrearProducto.LABORATORIO,
            CampoActivoCrearProducto.EMPAQUE,
            CampoActivoCrearProducto.UNIDAD_MEDIDA,
            CampoActivoCrearProducto.UNIDAD_CONCENTRACION,
            CampoActivoCrearProducto.CATEGORIA -> Unit
        }
    }

    fun onBorrarTodoPulsado() {
        when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE -> viewModel.onNombreChanged("")
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> {
                busquedaPrincipio = ""
                viewModel.onLimpiarPrincipioActivoPrincipal()
            }
            CampoActivoCrearProducto.CONCENTRACION -> escribirConcentracionCompleta("")
            CampoActivoCrearProducto.FORMA_FARMACEUTICA -> {
                busquedaForma = ""
                viewModel.onFormaFarmaceuticaChanged("")
            }
            CampoActivoCrearProducto.CODIGO_BARRAS -> viewModel.onCodigoBarrasChanged("")
            CampoActivoCrearProducto.CATEGORIA -> {
                busquedaCategoria = ""
                viewModel.onCategoriaChanged("")
            }
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> viewModel.onRegistroSanitarioChanged("")
            CampoActivoCrearProducto.PRESENTACION -> if (!viewModel.uiState.value.hasStockOrHistory) viewModel.onCantidadContenidoChanged("")
            CampoActivoCrearProducto.LABORATORIO -> {
                busquedaLaboratorio = ""
                viewModel.onLaboratorioChanged("")
            }
            CampoActivoCrearProducto.EMPAQUE -> busquedaEmpaque = ""
            CampoActivoCrearProducto.UNIDAD_MEDIDA -> busquedaUnidad = ""
            // El precio no se edita en esta ficha: se fija desde Precios y
            // Presentaciones. Rama inerte, explícita para el contrato del teclado.
            CampoActivoCrearProducto.PRECIO_VENTA -> Unit
            CampoActivoCrearProducto.UNIDAD_CONCENTRACION -> {
                busquedaUnidadConcentracion = ""
                val (dosisVal, _) = CatalogoFarmaceutico.separarDosis(viewModel.uiState.value.concentracionFarmaceutica)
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

    fun onSiguienteCampoPulsado() {
        val estadoActual = viewModel.uiState.value
        if (campoActivo == CampoActivoCrearProducto.CONCENTRACION &&
            estadoActual.esMedicamento &&
            CampoActivoCrearProducto.UNIDAD_CONCENTRACION in camposDisponiblesParaEdicion(estadoActual)
        ) {
            activarCampo(CampoActivoCrearProducto.UNIDAD_CONCENTRACION)
            return
        }
        if (campoActivo == CampoActivoCrearProducto.UNIDAD_CONCENTRACION &&
            CampoActivoCrearProducto.FORMA_FARMACEUTICA in camposDisponiblesParaEdicion(estadoActual)
        ) {
            activarCampo(CampoActivoCrearProducto.FORMA_FARMACEUTICA)
            return
        }
        val campos = camposDisponiblesParaEdicion(estadoActual)
        val actual = campos.indexOf(campoActivo)
        val siguiente = if (actual >= 0) {
            campos[(actual + 1) % campos.size]
        } else {
            campos.first()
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
     * La verificación de duplicados arranca sola desde la puerta única
     * [viewModel.onCodigoBarrasChanged].
     */
    fun onCodigoEscaneado(codigo: String) {
        cerrarSelector()
        bannerCodigoEscaneado = codigo
        viewModel.onCodigoBarrasChanged(codigo)
    }

    fun intentarVolver() {
        cerrarSelector()
        if (state.confirmarCambioAGeneral) return
        if (debeAvisarSalidaDuranteGuardado(state.estadoGuardado)) {
            mostrarAvisoGuardando = true
            return
        }
        if (state.estadoGuardado == EstadoGuardadoEdicion.EXITO) {
            onSuccess()
        } else if (state.isAnyFieldChanged) {
            showDiscardDialog = true
        } else {
            salirUnaVez()
        }
    }

    val tecladoVioraPadre = LocalVioraKeyboardController.current
    LaunchedEffect(tecladoVioraPadre) {
        tecladoVioraPadre?.cerrar()
    }
    ProveedorTecladoVioraSiFalta {
    val tecladoVioraEditar = LocalVioraKeyboardController.current
    val focusManagerEditar = androidx.compose.ui.platform.LocalFocusManager.current
    BackHandler {
        when {
            tecladoVioraEditar?.sesionActiva != null -> {
                tecladoVioraEditar.cerrar()
                focusManagerEditar.clearFocus(force = true)
            }
            selectorAbiertoId != null -> cerrarSelector()
            !tecladoMinimizado -> tecladoMinimizado = true
            else -> intentarVolver()
        }
    }

    // Todo lo visible (incluidos los diálogos) va directo, sin envolturas.
    // Aviso al intentar salir mientras se guarda: informa, no deja salir a ciegas.
    if (mostrarAvisoGuardando) {
        DialogoAccionApple(
            icono = FeatherIcons.AlertTriangle,
            colorIcono = EstiloApple.ambar,
            titulo = "Espera un momento",
            mensaje = "Estamos guardando los cambios de la ficha. En unos segundos podrás salir sin perder nada.",
            onCerrar = { mostrarAvisoGuardando = false },
            textoPrincipal = "Entendido",
            onPrincipal = { mostrarAvisoGuardando = false }
        )
    }

    // Diálogo limpio de confirmación al descartar cambios
    if (showDiscardDialog) {
        DialogoDescartarLimpioApple(
            titulo = "¿Salir sin guardar?",
            mensaje = "Perderás los cambios realizados en esta ficha.",
            onCerrar = { showDiscardDialog = false },
            onDescartar = {
                showDiscardDialog = false
                salirUnaVez()
            }
        )
    }

    // Convertir un medicamento en producto general borra su ficha clínica.
    // Es una decisión grande: se explica y se confirma; cancelar no toca nada.
    if (state.confirmarCambioAGeneral) {
        DialogoAccionApple(
            icono = FeatherIcons.AlertTriangle,
            colorIcono = EstiloApple.ambar,
            titulo = "¿Convertir a producto general?",
            mensaje = "Se borrará la ficha clínica: principio, concentración, forma, laboratorio, registro, condición, régimen y refrigerado. El stock y el historial no se tocan.",
            onCerrar = viewModel::cancelarCambioAGeneral,
            textoPrincipal = "Seguir como medicamento",
            onPrincipal = viewModel::cancelarCambioAGeneral,
            textoSecundario = "Convertir a general",
            onSecundario = viewModel::confirmarCambioAGeneral,
            colorSecundario = EstiloApple.rojo
        )
    }

    // Aviso por nombre muy parecido (typo de 2 letras): no bloquea solo.
    state.parecidoPorConfirmar?.let { similar ->
        DialogoAccionApple(
            icono = FeatherIcons.AlertTriangle,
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

    var mostrarGuiaProducto by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .despejarTecladoViora()
            // Teclado físico: el panel escribe en el campo activo por los mismos
            // caminos que en Crear Producto; la pistola va directo al código.
            // Se apaga con un diálogo encima o mientras se guarda.
            .recibeTecladoFisico(
                reclamarDeNuevo = listOf(
                    showDiscardDialog,
                    mostrarAvisoGuardando,
                    state.confirmarCambioAGeneral,
                    state.parecidoPorConfirmar,
                    state.estadoGuardado
                )
            )
            .tecladoFisicoCrearProducto(
                habilitado = !showDiscardDialog &&
                    !mostrarAvisoGuardando &&
                    !state.confirmarCambioAGeneral &&
                    state.parecidoPorConfirmar == null &&
                    state.estadoGuardado == EstadoGuardadoEdicion.IDLE,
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

        LaunchedEffect(avisoCampoFaltante) {
            if (avisoCampoFaltante != null) {
                kotlinx.coroutines.delay(3200)
                avisoCampoFaltante = null
            }
        }

        // Pill Dynamic Island: campo obligatorio faltante o error de validación.
        BannerCampoFaltanteApple(
            titulo = avisoCampoFaltante?.first,
            subtitulo = avisoCampoFaltante?.second,
            onDismiss = { avisoCampoFaltante = null },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp)
                .zIndex(12f)
        )

        Column(modifier = Modifier.fillMaxSize()) {
            val guardandoBtn = state.estadoGuardado == EstadoGuardadoEdicion.GUARDANDO
            Box(modifier = Modifier.fillMaxSize()) {
                if (state.isLoading) {
                    EsqueletoCargaFicha(modifier = Modifier.fillMaxSize())
                } else if (state.estadoGuardado == EstadoGuardadoEdicion.IDLE) {
                    FormularioProductoAppleLimpio(
                        titulo = "Editar producto",
                        esMedicamento = state.modoMedicamento,
                        bloquearCambioTipo = state.hasStockOrHistory,
                        onCambiarTipo = viewModel::onCambiarModoMedicamento,
                        nombre = state.nombre,
                        onNombreChange = viewModel::onNombreChanged,
                        errorNombre = state.fieldErrors["nombre"],
                        categoria = state.categoriaNombre,
                        categoriasDisponibles = state.categoriasParaSelector.map { it.nombre },
                        onCategoriaChange = viewModel::onCategoriaChanged,
                        errorCategoria = state.fieldErrors["categoria"],
                        codigoBarras = state.codigoBarras,
                        onCodigoBarrasChange = viewModel::onCodigoBarrasChanged,
                        onGenerarCodigo = {
                            viewModel.onCodigoBarrasChanged(generarCodigoEan13Interno())
                        },
                        errorCodigoBarras = state.fieldErrors["codigoBarras"],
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
                        busquedaPrincipio = busquedaPrincipio,
                        onBusquedaPrincipioChange = { busquedaPrincipio = it },
                        errorPrincipioActivo = state.fieldErrors["principioActivo"],
                        principiosAdicionales = state.principiosActivosAdicionales,
                        onAgregarPrincipioActivo = viewModel::onAgregarPrincipioActivo,
                        onQuitarPrincipioAdicional = viewModel::onQuitarPrincipioActivoAdicional,
                        onQuitarPrincipioPrincipal = if (!state.hasStockOrHistory) {
                            viewModel::onQuitarPrincipioActivoPrincipal
                        } else null,
                        onConcentracionAdicionalChange = viewModel::onConcentracionPrincipioAdicionalChanged,
                        onConcentracionPrincipalTocada = {
                            indiceConcentracionAdicionalActivo = null
                            activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                        },
                        onConcentracionAdicionalTocada = { indice ->
                            indiceConcentracionAdicionalActivo = indice
                            activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                        },
                        errorPrincipiosAdicionales = state.fieldErrors["principiosAdicionales"],
                        permitirAgregarPrincipios = true,
                        cantidadPrincipiosProtegidos = state.cantidadPrincipiosAdicionalesProtegidos,
                        puedeEditarDosisAdicional = state::puedeEditarDosisAdicional,
                        concentracionFarmaceutica = state.concentracionFarmaceutica,
                        onConcentracionFarmaceuticaChange = viewModel::onConcentracionFarmaceuticaChanged,
                        errorConcentracion = state.fieldErrors["concentracionFarmaceutica"],
                        formaFarmaceutica = state.formaFarmaceutica,
                        formasDisponibles = state.formasFarmaceuticasDisponibles,
                        onFormaFarmaceuticaChange = viewModel::onFormaFarmaceuticaChanged,
                        errorFormaFarmaceutica = state.fieldErrors["formaFarmaceutica"],
                        laboratorio = state.laboratorio,
                        laboratoriosDisponibles = (state.estadoLaboratoriosGlobales as? EstadoCatalogo.Disponible)
                            ?.items.orEmpty().map { it.nombre }.filter { it.isNotBlank() },
                        onLaboratorioSelected = viewModel::onLaboratorioChanged,
                        errorLaboratorio = state.fieldErrors["laboratorio"],
                        registroSanitario = state.registroSanitario,
                        onRegistroSanitarioChange = viewModel::onRegistroSanitarioChanged,
                        errorRegistroSanitario = state.fieldErrors["registroSanitario"],
                        requiereReceta = state.requiereReceta,
                        onRequiereRecetaChange = { requiere ->
                            viewModel.onCondicionVentaChanged(
                                if (requiere) CondicionVenta.RECETA_MEDICA else CondicionVenta.VENTA_LIBRE
                            )
                        },
                        condicionComercial = state.condicionComercial,
                        onCondicionComercialChange = viewModel::onCondicionComercialChanged,
                        errorCondicionComercial = state.fieldErrors["condicionComercial"],
                        empaque = state.empaque,
                        empaquesDisponibles = state.empaquesDisponibles,
                        onEmpaqueChange = viewModel::onEmpaqueChanged,
                        errorEmpaque = state.fieldErrors["empaque"],
                        cantidadContenido = state.cantidadContenido,
                        onCantidadContenidoChange = viewModel::onCantidadContenidoChanged,
                        errorCantidad = state.fieldErrors["cantidadContenido"],
                        unidadMedida = state.unidadMedida,
                        unidadesDisponibles = state.unidadesDisponibles,
                        onUnidadMedidaChange = viewModel::onUnidadMedidaChanged,
                        errorUnidad = state.fieldErrors["unidadMedida"],
                        permiteFraccionar = state.permiteFraccionar,
                        onPermiteFraccionarChange = viewModel::onPermiteFraccionarChanged,
                        onCampoTocado = ::activarCampo,
                        mostrarPrecio = false,
                        precioEditable = false,
                        precioVentaTexto = "",
                        bloquearIdentidadFisica = state.hasStockOrHistory,
                        estaGuardando = guardandoBtn,
                        puedeGuardar = !guardandoBtn && state.isAnyFieldChanged,
                        mensajeErrorGeneral = state.mensajeErrorGuardado,
                        onAbrirGuia = { mostrarGuiaProducto = true },
                        onCancelar = ::intentarVolver,
                        onGuardar = ::guardarYEnfocar
                    )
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
                            onCorregir = viewModel::volverALaFicha,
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

    DialogoTutorialContextual(
        visible = mostrarGuiaProducto,
        tutorialId = if (state.modoMedicamento) "crear_medicamento" else "crear_producto_normal",
        onCerrar = { mostrarGuiaProducto = false }
    )
    }
}

/**
 * Desplaza la ficha hasta el campo con el ancla pedida.
 *
 * El fallo queda registrado: si el ancla no está montada, la persona igual ve
 * el error en el formulario; cualquier otro fallo se guarda en el log para
 * el programador en vez de desaparecer en silencio (R19).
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
            Log.w("EditarProducto", "Ancla de campo no montada: ${e.message}")
        } catch (e: Exception) {
            Log.e("EditarProducto", "No se pudo llevar la vista al campo pendiente", e)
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
 * Campos de la ficha de edición que el teclado puede recorrer ahora.
 *
 * Se derivan del mismo estado que dibuja la pantalla: la ficha clínica solo
 * aparece cuando el producto es medicamento y no está protegida como lectura
 * completa; la presentación física solo se edita cuando no hay stock ni
 * historial. Así Tab nunca cae en un campo invisible o bloqueado.
 *
 * @param state Estado vigente de la ficha.
 * @return Campos visibles y editables, en el orden de recorrido.
 */
internal fun camposDisponiblesParaEdicion(
    state: EditarProductoUiState
): List<CampoActivoCrearProducto> = buildList {
    add(CampoActivoCrearProducto.NOMBRE)
    add(CampoActivoCrearProducto.CATEGORIA)
    if (state.modoMedicamento &&
        (!state.hasStockOrHistory || state.fichaClinicaPorCompletar)
    ) {
        addAll(CAMPOS_EXCLUSIVOS_MEDICAMENTO)
    }
    if (!state.hasStockOrHistory) {
        add(CampoActivoCrearProducto.PRESENTACION)
    }
    add(CampoActivoCrearProducto.CODIGO_BARRAS)
}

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
    var mostrarGuiaProducto by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth(ancho)
            .height(alto)
            .clip(RoundedCornerShape(6.dp))
            .background(FDColors.Border.copy(alpha = 0.55f))
    )
}
