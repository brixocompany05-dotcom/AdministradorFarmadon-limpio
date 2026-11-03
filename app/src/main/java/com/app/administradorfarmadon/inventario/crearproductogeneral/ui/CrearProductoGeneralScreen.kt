package com.app.administradorfarmadon.inventario.crearproductogeneral.ui

import android.content.res.Configuration
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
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
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadCategoria
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadLaboratorio
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadPrincipioActivo
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoGeneralViewModel
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.EstadoGuardadoProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.GuardasCrearProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.FichaHeredable
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoIaSugerencia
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
 * Campos que solo existen en la ficha de medicamento: al tocar General no
 * pueden quedarse con el foco ni con una fila de concentración abierta.
 */
private val CAMPOS_EXCLUSIVOS_MEDICAMENTO = setOf(
    CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
    CampoActivoCrearProducto.CONCENTRACION,
    CampoActivoCrearProducto.FORMA_FARMACEUTICA,
    CampoActivoCrearProducto.LABORATORIO,
    CampoActivoCrearProducto.REGISTRO_SANITARIO
)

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
    esOrigenRecepcion: Boolean = false,
    onAtras: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val configuracion = LocalConfiguration.current
    val mostrarPanelLateral = (configuracion.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        configuracion.screenWidthDp >= ANCHO_DOS_COLUMNAS.value) ||
        configuracion.screenWidthDp >= 720
    var mostrarDialogoDescartar by remember { mutableStateOf(false) }
    var bannerCodigoEscaneado by remember { mutableStateOf<String?>(null) }
    var campoActivo by remember { mutableStateOf(CampoActivoCrearProducto.NOMBRE) }
    var busquedaCategoria by rememberSaveable { mutableStateOf("") }
    var busquedaPrincipio by rememberSaveable { mutableStateOf("") }
    var busquedaForma by rememberSaveable { mutableStateOf("") }
    var busquedaLaboratorio by rememberSaveable { mutableStateOf("") }
    var tecladoMinimizado by rememberSaveable { mutableStateOf(false) }
    // null = concentración principal; índice = concentración de un principio adicional.
    var indiceConcentracionAdicionalActivo by remember { mutableStateOf<Int?>(null) }
    // Un solo conteo para los dos botones: la cabecera (horizontal) y la barra
    // inferior (vertical) reciben este mismo estado ya resuelto.
    val esperaParedAntiPrisa = recordarParedAntiPrisa(state)

    /**
     * Valor que el panel derecho está editando en Concentración.
     *
     * Devuelve solo el número tanto en la concentración principal como en la
     * de un principio adicional (la unidad vive en su propio selector).
     * Lee el estado vigente del ViewModel para que una ráfaga rápida no parta
     * de una foto vieja.
     */
    fun valorConcentracionActivo(): String {
        val indice = indiceConcentracionAdicionalActivo
        val actual = viewModel.uiState.value.let {
            if (indice != null) it.principiosActivosAdicionales.getOrNull(indice)?.concentracion.orEmpty()
            else it.concentracionFarmaceutica
        }
        return GuardasCrearProducto.valorConcentracion(actual)
    }

    /** Escribe el valor de la concentración activa conservando su unidad. */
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
        if (!campoActivo.aceptaTextoLibre) return
        when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE -> viewModel.onNombreChanged(estadoActual.nombre + char)
            CampoActivoCrearProducto.CONCENTRACION -> escribirValorConcentracion(valorConcentracionActivo() + char)
            CampoActivoCrearProducto.CODIGO_BARRAS -> viewModel.onCodigoBarrasChanged(estadoActual.codigoBarras + char)
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> viewModel.onRegistroSanitarioChanged(estadoActual.registroSanitario + char)
            CampoActivoCrearProducto.PRESENTACION -> viewModel.onCantidadContenidoChanged(estadoActual.cantidadContenido + char)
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
        if (!campoActivo.aceptaTextoLibre) return
        when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE -> if (estadoActual.nombre.isNotEmpty()) viewModel.onNombreChanged(estadoActual.nombre.dropLast(1))
            CampoActivoCrearProducto.CONCENTRACION -> {
                val actual = valorConcentracionActivo()
                if (actual.isNotEmpty()) escribirValorConcentracion(actual.dropLast(1))
            }
            CampoActivoCrearProducto.CODIGO_BARRAS -> if (estadoActual.codigoBarras.isNotEmpty()) viewModel.onCodigoBarrasChanged(estadoActual.codigoBarras.dropLast(1))
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> if (estadoActual.registroSanitario.isNotEmpty()) viewModel.onRegistroSanitarioChanged(estadoActual.registroSanitario.dropLast(1))
            CampoActivoCrearProducto.PRESENTACION -> if (estadoActual.cantidadContenido.isNotEmpty()) viewModel.onCantidadContenidoChanged(estadoActual.cantidadContenido.dropLast(1))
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
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> Unit
            CampoActivoCrearProducto.CODIGO_BARRAS -> viewModel.onCodigoBarrasChanged(estadoActual.codigoBarras + prefijo)
            CampoActivoCrearProducto.PRESENTACION -> viewModel.onCantidadContenidoChanged(chip)
        }
    }

    fun onSiguienteCampoPulsado() {
        val siguiente = when (campoActivo) {
            CampoActivoCrearProducto.NOMBRE ->
                if (state.esMedicamento) CampoActivoCrearProducto.PRINCIPIO_ACTIVO
                else CampoActivoCrearProducto.CATEGORIA
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> CampoActivoCrearProducto.CONCENTRACION
            CampoActivoCrearProducto.CONCENTRACION -> CampoActivoCrearProducto.FORMA_FARMACEUTICA
            CampoActivoCrearProducto.FORMA_FARMACEUTICA -> CampoActivoCrearProducto.LABORATORIO
            CampoActivoCrearProducto.LABORATORIO -> CampoActivoCrearProducto.REGISTRO_SANITARIO
            CampoActivoCrearProducto.REGISTRO_SANITARIO -> CampoActivoCrearProducto.CATEGORIA
            CampoActivoCrearProducto.CATEGORIA -> CampoActivoCrearProducto.PRESENTACION
            CampoActivoCrearProducto.PRESENTACION -> CampoActivoCrearProducto.CODIGO_BARRAS
            CampoActivoCrearProducto.CODIGO_BARRAS -> CampoActivoCrearProducto.NOMBRE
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
        viewModel.guardarProducto()
        val estado = viewModel.uiState.value
        // Si el guardado ya arrancó, el panel de guardado toma la pantalla:
        // no hay formulario al que saltar.
        if (estado.estadoGuardado != EstadoGuardadoProducto.IDLE) return
        val pendientes = estado.camposPendientes
        if (pendientes.isEmpty()) {
            // Un código corto no está "vacío": vive en errores, no en la lista
            // de campos pendientes. Si es el único problema, la persona debe
            // verlo en su fila, no quedarse con un aviso sin destino.
            if (estado.errores.containsKey("codigoBarras")) {
                activarCampo(CampoActivoCrearProducto.CODIGO_BARRAS)
                alcance.llevarAlCampo { focos.codigoBarras.bringIntoView() }
            }
            return
        }
        val primerPendiente = pendientes.first()
        when (primerPendiente) {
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
                activarCampo(CampoActivoCrearProducto.FORMA_FARMACEUTICA)
                alcance.llevarAlCampo { focos.farmaceutico.bringIntoView() }
            }

            "Laboratorio" -> {
                activarCampo(CampoActivoCrearProducto.LABORATORIO)
                alcance.llevarAlCampo { focos.farmaceutico.bringIntoView() }
            }

            "Registro sanitario" -> {
                activarCampo(CampoActivoCrearProducto.REGISTRO_SANITARIO)
                alcance.llevarAlCampo { focos.farmaceutico.bringIntoView() }
            }

            "Condición de venta" -> alcance.llevarAlCampo { focos.condicionVenta.bringIntoView() }

            "Condición comercial" -> alcance.llevarAlCampo { focos.condicionComercial.bringIntoView() }

            "Envase", "Contenido", "Unidad" -> {
                activarCampo(CampoActivoCrearProducto.PRESENTACION)
                alcance.llevarAlCampo { focos.presentacion.bringIntoView() }
            }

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
                    alcance.llevarAlCampo { focos.farmaceutico.bringIntoView() }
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

    /**
     * Intenta salir de la ficha según en qué punto está el guardado.
     */
    fun intentarSalir() {
        if (GuardasCrearProducto.debeAvisarGuardandoEnCurso(state.estadoGuardado)) {
            viewModel.onSalidaPedidaDuranteGuardado()
            return
        }
        if (state.estadoGuardado == EstadoGuardadoProducto.EXITO) {
            onProductoCreado(state.productoGuardadoId ?: "", state.productoGuardadoNombre)
        } else if (state.tieneDatosSinGuardar) {
            mostrarDialogoDescartar = true
        } else {
            onAtras()
        }
    }

    BackHandler {
        intentarSalir()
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
        DialogoAccionApple(
            icono = Icons.Outlined.WarningAmber,
            colorIcono = EstiloApple.ambar,
            titulo = "¿Descartar cambios en la ficha?",
            mensaje = "Tienes información ingresada para este producto. Si sales ahora, los datos no guardados se perderán.",
            onCerrar = { mostrarDialogoDescartar = false },
            textoPrincipal = "Seguir editando",
            onPrincipal = { mostrarDialogoDescartar = false },
            textoSecundario = "Descartar y salir",
            onSecundario = {
                mostrarDialogoDescartar = false
                onAtras()
            },
            colorSecundario = EstiloApple.rojo
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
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
            if (state.estadoGuardado == EstadoGuardadoProducto.IDLE) {
                CabeceraCrearProductoApple(
                    onCerrar = ::intentarSalir,
                    estado = state,
                    pared = esperaParedAntiPrisa,
                    mostrarGuardar = true,
                    onGuardar = ::guardarYEnfocar,
                    onCambiarModoMedicamento = ::cambiarModoMedicamento
                )
                LineaFina()
            }

            if (mostrarPanelLateral && state.estadoGuardado == EstadoGuardadoProducto.IDLE) {
                LineaEstadoFichaApple(
                    state = state,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 5.dp)
                )
                LineaFina()
            }

            if (state.estadoGuardado == EstadoGuardadoProducto.IDLE) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    // ── CONTENIDO PRINCIPAL SCROLLABLE ──
                    if (mostrarPanelLateral) {
                        // Tablet Horizontal: Workstation Studio Pro con Teclado Flotante Independiente
                        Box(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Área de contenido scrollable arriba
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(scrollState)
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SugerenciaAyudaEnFlujo(
                                    sugerencia = state.sugerenciaPendienteIa,
                                    visible = state.sugerenciaPendienteIa != null && state.fichaOtraSede == null,
                                    nombreActual = state.nombre,
                                    onUsar = viewModel::aplicarSugerenciaIa,
                                    onDescartar = viewModel::descartarSugerenciaIa,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FichaOtraSedeEnFlujo(
                                    ficha = state.fichaOtraSede,
                                    onUsar = viewModel::aplicarFichaOtraSede,
                                    onDescartar = viewModel::descartarFichaOtraSede,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FormularioCrearProductoAppleLindo(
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
                                    onQuitarPrincipioPrincipal = viewModel::onQuitarPrincipioActivoPrincipal,
                                    onConcentracionChange = viewModel::onConcentracionFarmaceuticaChanged,
                                    onConcentracionAdicionalChange = viewModel::onConcentracionPrincipioAdicionalChanged,
                                    onEmpaqueYUnidadChange = { emp, uni ->
                                        viewModel.onEmpaqueSelected(emp)
                                        viewModel.onUnidadMedidaSelected(uni)
                                    },
                                    onCantidadContenidoChange = viewModel::onCantidadContenidoChanged,
                                    onUnidadMedidaChange = { uni ->
                                        viewModel.onUnidadMedidaSelected(uni)
                                    },
                                    onCondicionVentaChange = { cv ->
                                        viewModel.onCondicionVentaChanged(cv)
                                    },
                                    onCondicionComercialChange = { cc ->
                                        viewModel.onCondicionComercialChanged(cc)
                                    },
                                    onPermiteFraccionarChange = { fr ->
                                        viewModel.onPermiteFraccionarChanged(fr)
                                    },
                                    onEjecutarAnalisisIa = viewModel::ejecutarAnalisisIa,
                                    onCategoriaChange = { cat ->
                                        viewModel.onCategoriaSelected(cat)
                                        busquedaCategoria = ""
                                    },
                                    busquedaCategoria = busquedaCategoria,
                                    onBusquedaCategoriaChange = { busquedaCategoria = it },
                                    onLaboratorioChange = { lab ->
                                        viewModel.onLaboratorioChanged(lab)
                                    },
                                    onFormaFarmaceuticaChange = { ff ->
                                        viewModel.onFormaFarmaceuticaChanged(ff)
                                    },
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
                                    busquedaForma = busquedaForma,
                                    onBusquedaFormaChange = { busquedaForma = it },
                                    busquedaLaboratorio = busquedaLaboratorio,
                                    onBusquedaLaboratorioChange = { busquedaLaboratorio = it },
                                    onEsRefrigeradoChange = viewModel::onEsRefrigeradoChanged,
                                    onCrearPrincipioActivoGlobal = viewModel::crearPrincipioActivoGlobal,
                                    onCambiarModoMedicamento = ::cambiarModoMedicamento,
                                    onTocarFondo = {}
                                )
                                // Espaciador ergonómico para permitir scroll completo sobre el teclado flotante
                                Spacer(modifier = Modifier.height(if (tecladoMinimizado) 32.dp else if (campoActivo.esNumerico) 190.dp else 230.dp))
                            }

                            // Panel Flotante Apple del Teclado (Con arrastre para ocultar y levantar)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
                                    .zIndex(5f)
                            ) {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !tecladoMinimizado,
                                    enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                                    exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 }
                                ) {
                                    PanelStudioAsistenteYTeclado(
                                        campoActivo = campoActivo,
                                        onTecla = ::onTeclaPulsada,
                                        onBorrar = ::onBorrarPulsado,
                                        onSiguienteCampo = ::onSiguienteCampoPulsado,
                                        onMinimizar = { tecladoMinimizado = true },
                                        modifier = Modifier.widthIn(max = if (campoActivo.esNumerico) 310.dp else 620.dp)
                                    )
                                }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = tecladoMinimizado,
                                    enter = fadeIn(tween(180)) + scaleIn(tween(180)),
                                    exit = fadeOut(tween(160)) + scaleOut(tween(160))
                                ) {
                                    BurbujaTecladoApple(
                                        campoActivo = campoActivo,
                                        onClick = { tecladoMinimizado = false }
                                    )
                                }
                            }
                        }
                    } else {
                        // Pantallas angostas o vertical: Centrado compacto
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 760.dp)
                                    .fillMaxHeight()
                                    .verticalScroll(scrollState)
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SugerenciaAyudaEnFlujo(
                                    sugerencia = state.sugerenciaPendienteIa,
                                    visible = state.sugerenciaPendienteIa != null && state.fichaOtraSede == null,
                                    nombreActual = state.nombre,
                                    onUsar = viewModel::aplicarSugerenciaIa,
                                    onDescartar = viewModel::descartarSugerenciaIa,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FichaOtraSedeEnFlujo(
                                    ficha = state.fichaOtraSede,
                                    onUsar = viewModel::aplicarFichaOtraSede,
                                    onDescartar = viewModel::descartarFichaOtraSede,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FormularioCrearProductoAppleLindo(
                                    state = state,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    indiceConcentracionAdicionalActivo = indiceConcentracionAdicionalActivo,
                                    onCambiarCampoActivo = ::activarCampo,
                                    onActivarConcentracion = { indice ->
                                        activarCampo(CampoActivoCrearProducto.CONCENTRACION)
                                        indiceConcentracionAdicionalActivo = indice
                                    },
                                    onQuitarPrincipioAdicional = viewModel::onQuitarPrincipioActivoAdicional,
                                    onQuitarPrincipioPrincipal = viewModel::onQuitarPrincipioActivoPrincipal,
                                    onConcentracionChange = viewModel::onConcentracionFarmaceuticaChanged,
                                    onConcentracionAdicionalChange = viewModel::onConcentracionPrincipioAdicionalChanged,
                                    onEmpaqueYUnidadChange = { emp, uni ->
                                        viewModel.onEmpaqueSelected(emp)
                                        viewModel.onUnidadMedidaSelected(uni)
                                    },
                                    onCantidadContenidoChange = viewModel::onCantidadContenidoChanged,
                                    onUnidadMedidaChange = { uni ->
                                        viewModel.onUnidadMedidaSelected(uni)
                                    },
                                    onCondicionVentaChange = { cv ->
                                        viewModel.onCondicionVentaChanged(cv)
                                    },
                                    onCondicionComercialChange = { cc ->
                                        viewModel.onCondicionComercialChanged(cc)
                                    },
                                    onPermiteFraccionarChange = { fr ->
                                        viewModel.onPermiteFraccionarChanged(fr)
                                    },
                                    onEjecutarAnalisisIa = viewModel::ejecutarAnalisisIa,
                                    onCategoriaChange = { cat ->
                                        viewModel.onCategoriaSelected(cat)
                                        busquedaCategoria = ""
                                    },
                                    busquedaCategoria = busquedaCategoria,
                                    onBusquedaCategoriaChange = { busquedaCategoria = it },
                                    onLaboratorioChange = { lab ->
                                        viewModel.onLaboratorioChanged(lab)
                                    },
                                    onFormaFarmaceuticaChange = { ff ->
                                        viewModel.onFormaFarmaceuticaChanged(ff)
                                    },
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
                                    busquedaForma = busquedaForma,
                                    onBusquedaFormaChange = { busquedaForma = it },
                                    busquedaLaboratorio = busquedaLaboratorio,
                                    onBusquedaLaboratorioChange = { busquedaLaboratorio = it },
                                    onEsRefrigeradoChange = viewModel::onEsRefrigeradoChanged,
                                    onCrearPrincipioActivoGlobal = viewModel::crearPrincipioActivoGlobal,
                                    onCambiarModoMedicamento = ::cambiarModoMedicamento,
                                    onTocarFondo = {}
                                )
                                LineaEstadoFichaApple(
                                    state = state,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                                BotonGuardarProductoApple(
                                    state = state,
                                    pared = esperaParedAntiPrisa,
                                    onSave = ::guardarYEnfocar,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                                Spacer(modifier = Modifier.height(if (tecladoMinimizado) 32.dp else if (campoActivo.esNumerico) 190.dp else 230.dp))
                            }
                        }
                    }

                    // ── ELEMENTO FLOTANTE: SOLO EN MODO COMPACTO / VERTICAL ──
                    if (!mostrarPanelLateral) {
                        // Estado A: Burbuja Flotante (Minimizado)
                        androidx.compose.animation.AnimatedVisibility(
                            visible = tecladoMinimizado,
                            enter = fadeIn(tween(180)) + scaleIn(tween(180)),
                            exit = fadeOut(tween(160)) + scaleOut(tween(160)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                        ) {
                            BurbujaTecladoApple(
                                campoActivo = campoActivo,
                                onClick = { tecladoMinimizado = false }
                            )
                        }

                        // Estado B: Teclado Flotante Compacto (Expandido)
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !tecladoMinimizado,
                            enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 2 },
                            exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 2 },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            TecladoAppleCrearProducto(
                                campoActivo = campoActivo,
                                onTecla = ::onTeclaPulsada,
                                onBorrar = ::onBorrarPulsado,
                                onBorrarTodo = ::onBorrarTodoPulsado,
                                onChipSugerido = ::onChipPulsado,
                                onSiguienteCampo = ::onSiguienteCampoPulsado,
                                compacto = true,
                                modifier = Modifier.widthIn(max = if (campoActivo.esNumerico) 310.dp else 640.dp)
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(EstiloApple.fondoAgrupado),
                    contentAlignment = Alignment.Center
                ) {
                    CrearResumenPanel(
                        state = state,
                        onRegistrarOtro = viewModel::onRegistrarOtroProducto,
                        onSalir = { onProductoCreado(state.productoGuardadoId ?: "", state.productoGuardadoNombre) },
                        onReintentar = viewModel::onReintentarGuardado,
                        onEditar = viewModel::onVolverAEditarTrasError,
                        onCancelarGuardado = viewModel::cancelarGuardadoYVolverAEditar,
                        onPrecioChange = viewModel::onPrecioVentaChanged,
                        onGuardarPrecio = viewModel::guardarPrecioInicial,
                        onCargarStockInicial = onCargarStockInicial,
                        esOrigenRecepcion = esOrigenRecepcion,
                        modifier = Modifier
                            .widthIn(max = if (state.estadoGuardado == EstadoGuardadoProducto.GUARDANDO) 380.dp else 480.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp)
                    )
                }
            }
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
        enter = fadeIn(animationSpec = tween(180)) +
            slideInVertically(animationSpec = tween(220)) { alto -> -alto / 3 } +
            scaleIn(initialScale = 0.96f, animationSpec = tween(200)),
        exit = fadeOut(animationSpec = tween(120)) +
            slideOutVertically(animationSpec = tween(140)) { alto -> -alto / 4 } +
            scaleOut(targetScale = 0.97f, animationSpec = tween(120)),
        modifier = modifier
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

/**
 * Anclas de la ficha: a dónde lleva a la persona cuando falta un dato.
 *
 * Los BringIntoViewRequester viven en los contenedores reales (tarjeta,
 * fila o sección) y el FocusRequester va DIRECTO al editor de texto: así el
 * salto al campo no rompe el teclado ni lo hace parpadear.
 *
 * @param nombre Editor de texto del nombre.
 * @param nombreVista Contenedor del nombre (para el desplazamiento).
 * @param categoria Fila de la categoría.
 * @param farmaceutico Tarjeta con los datos del medicamento.
 * @param presentacion Sección de presentación (envase, contenido y unidad).
 * @param condicionVenta Selector de la condición de venta.
 * @param condicionComercial Selector de la condición comercial.
 * @param codigoBarras Fila del código de barras.
 */
data class FocosCrearProducto(
    val nombre: FocusRequester = FocusRequester(),
    val nombreVista: BringIntoViewRequester = BringIntoViewRequester(),
    val categoria: BringIntoViewRequester = BringIntoViewRequester(),
    val farmaceutico: BringIntoViewRequester = BringIntoViewRequester(),
    val presentacion: BringIntoViewRequester = BringIntoViewRequester(),
    val condicionVenta: BringIntoViewRequester = BringIntoViewRequester(),
    val condicionComercial: BringIntoViewRequester = BringIntoViewRequester(),
    val codigoBarras: BringIntoViewRequester = BringIntoViewRequester()
)
