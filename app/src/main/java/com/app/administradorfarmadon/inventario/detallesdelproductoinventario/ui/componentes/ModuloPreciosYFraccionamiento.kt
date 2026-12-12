package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.CrearContrato
import com.app.administradorfarmadon.inventario.compartido.logica.JerarquiaEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrecioCompartido
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.OpcionesPresentacionPrecios
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ReglaAltaPresentacion
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.UUID

/**
 * Estados del ciclo de guardado de precios y presentaciones en Firebase.
 */
enum class EstadoGuardadoPrecios {
    INACTIVO,
    GUARDANDO,
    EXITO,
    ERROR
}

/**
 * Asegura que todas las presentaciones cuenten con un identificador único no vacío
 * y nombres comerciales legibles, previniendo choques de recomposición y deadlocks de validación (R22/R25).
 *
 * @param lista Colección de presentaciones a normalizar.
 * @param cantMaster Contenido numérico del envase maestro.
 * @param empaqueBase Nombre del envase base.
 * @return Lista de presentaciones limpias y consistentes.
 */
@Suppress("LongParameterList")
internal fun normalizarPresentaciones(
    lista: List<PresentacionProducto>,
    cantMaster: Double,
    empaqueBase: String,
    unidadBase: String,
    raizId: String = "",
    formaFarmaceutica: String = "",
    permiteFraccionar: Boolean = true
): List<PresentacionProducto> {
    val conIdentidad = lista.mapIndexed { idx, pres ->
        val id = if (pres.presentacionId.isNotBlank()) pres.presentacionId else UUID.randomUUID().toString()
        val nombreDefecto = if (idx == 0) {
            CrearContrato.nombrePresentacion(empaqueBase, cantMaster, unidadBase)
        } else {
            ""
        }
        pres.copy(
            presentacionId = id,
            nombre = if (idx == 0) pres.nombre.ifBlank { nombreDefecto } else pres.nombre
        )
    }
    // La jerarquía se completa una sola vez aquí: la pantalla y el guardado
    // hablan del mismo árbol y una ficha vieja queda migrada sin preguntar.
    return JerarquiaEmpaques.normalizarPadres(
        presentaciones = conIdentidad,
        contenidoMaestro = cantMaster,
        unidadMaestra = unidadBase,
        empaqueMaestro = empaqueBase,
        raizId = raizId,
        formaFarmaceutica = formaFarmaceutica,
        permiteFraccionar = permiteFraccionar
    )
}

/**
 * Módulo 2: Configuración Enterprise de Precios, Presentaciones y Fraccionamiento.
 *
 * Dueño único del borrador: quitar una presentación siempre pide confirmación
 * antes de sacarla de la lista, y el cambio se aplica al guardar.
 *
 * @param product Ficha del producto en inventario.
 * @param precioCosto Costo de adquisición de referencia.
 * @param isPrivileged Indica si el usuario cuenta con permisos de edición comercial.
 * @param precioCompartido Rastro de la cédula maestra: sedes y último cambio.
 * @param precioCompartidoError Causa real si el rastro compartido no se pudo leer.
 * @param onGuardarPrecios Callback para persistir los cambios atómicamente en Firestore incluyendo la base de concurrencia (R26).
 * @param guardandoEnCurso Candado del VM: si sigue guardando (giro en medio), los botones se quedan quietos.
 * @param borradorExterno Borrador preservado externamente para resistir cambios de pestaña (R10/R22).
 * @param onBorradorChanged Notifica cambios del borrador hacia el contenedor superior.
 */
@Composable
fun ModuloPreciosYFraccionamiento(
    product: MoldeProductos,
    precioCosto: Double,
    isPrivileged: Boolean,
    precioCompartido: PrecioCompartido = PrecioCompartido(),
    precioCompartidoError: String? = null,
    mostrarAlcanceMultisede: Boolean = false,
    onGuardarPrecios: (
        presentaciones: List<PresentacionProducto>,
        presentacionesOriginales: List<PresentacionProducto>,
        presentacionConteoId: String,
        presentacionConteoOriginal: String,
        onComplete: (Result<Unit>) -> Unit
    ) -> Unit,
    guardandoEnCurso: Boolean = false,
    borradorExterno: List<PresentacionProducto>? = null,
    onBorradorChanged: ((List<PresentacionProducto>?) -> Unit)? = null,
    borradorConteoExterno: String? = null,
    onBorradorConteoChanged: ((String?) -> Unit)? = null,
    creandoPresentacion: Boolean? = null,
    onCreandoPresentacionChange: ((Boolean) -> Unit)? = null
) {
    val empaqueBase = product.empaque.ifBlank { "Caja" }
    val (cantFromContenido, unitFromContenido) = CatalogoEmpaques.separarContenidoYUnidad(product.contenido)
    val cantMasterRaw = cantFromContenido.replace(',', '.').toDoubleOrNull() ?: cantFromContenido.toDoubleOrNull() ?: 1.0
    val unitMaster = product.contenidoUnidad.ifBlank { unitFromContenido }.ifBlank { product.unidadBase }.ifBlank { empaqueBase }
    // El límite del envase completo se compara en la misma unidad base que las
    // presentaciones (ml/g), no en la unidad cruda del contenido.
    val cantMaster = com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades.aUnidadBase(cantMasterRaw, unitMaster)
    val normalizarBorrador: (List<PresentacionProducto>) -> List<PresentacionProducto> = { lista ->
        val raizBorrador = product.presentacionPrincipalId.ifBlank {
            lista.firstOrNull {
                it.empaque.equals(empaqueBase, ignoreCase = true) &&
                    kotlin.math.abs(it.cantidad - cantMaster) <= 0.0001
            }?.presentacionId ?: lista.firstOrNull()?.presentacionId.orEmpty()
        }
        normalizarPresentaciones(
            lista = lista,
            cantMaster = cantMaster,
            empaqueBase = empaqueBase,
            unidadBase = unitMaster,
            raizId = raizBorrador,
            formaFarmaceutica = product.formaFarmaceutica,
            permiteFraccionar = product.permiteFraccionar
        )
    }

    // Línea base guardada en base de datos al momento de abrir la edición (R26 para detectar choques)
    var presentacionesOriginalesBase by remember(product.indice) {
        mutableStateOf(
            if (product.presentaciones.isNotEmpty()) {
                normalizarBorrador(product.presentaciones)
            } else {
                emptyList()
            }
        )
    }

    // El borrador se siembra una vez por producto, respetando el borrador preservado si existía (R10/R22)
    var presentacionesState by remember(product.indice) {
        mutableStateOf(
            if (borradorExterno != null && borradorExterno.isNotEmpty()) {
                normalizarBorrador(borradorExterno)
            } else if (product.presentaciones.isNotEmpty()) {
                normalizarBorrador(product.presentaciones)
            } else {
                listOf(
                    // Misma forma que al nacer el producto (CrearContrato.presentacionNacimiento):
                    // cantidad y unidad en la unidad base ("1500" ml) y el nombre con lo que la
                    // persona declaró ("Botella x 1.5 L"). Etiquetarla "1500 L" hace que el
                    // candado de contenido, que compara en la unidad base, la tome por un envase
                    // mil veces más grande del que es.
                    PresentacionProducto(
                        presentacionId = UUID.randomUUID().toString(),
                        nombre = CrearContrato.nombrePresentacion(empaqueBase, cantMasterRaw, unitMaster),
                        empaque = empaqueBase,
                        cantidad = cantMaster,
                        unidadMedida = com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades.unidadBaseDe(unitMaster, empaqueBase),
                        codigoBarras = product.codigo,
                        precioventa = 0.0
                    )
                )
            }
        )
    }

    // Línea base guardada en Firestore para este producto (escucha en vivo)
    var presentacionesGuardadas by remember(product.indice) {
        mutableStateOf<List<PresentacionProducto>>(
            if (product.presentaciones.isNotEmpty()) normalizarBorrador(product.presentaciones) else emptyList()
        )
    }

    var conteoOriginalBase by remember(product.indice) {
        mutableStateOf(product.presentacionConteoId)
    }
    var conteoGuardado by remember(product.indice) {
        mutableStateOf(
            product.presentacionConteoId.ifBlank {
                JerarquiaEmpaques.resolver(product).presentacionConteoId
            }
        )
    }
    var conteoState by remember(product.indice) {
        mutableStateOf(
            borradorConteoExterno ?: conteoGuardado
        )
    }

    // Escucha en vivo de la política comercial guardada. Si nadie tocó el borrador,
    // el borrador se pone al día con el servidor: así se ven los códigos internos
    // que genera el guardado y no queda un "cambio pendiente" fantasma. Si la
    // persona ya escribió algo, su trabajo NUNCA se pisa (R10/R22).
    LaunchedEffect(product.presentaciones, product.presentacionConteoId) {
        if (product.presentaciones.isEmpty()) return@LaunchedEffect
        val normalizadas = normalizarBorrador(product.presentaciones)
        val conteoFresco = product.presentacionConteoId.ifBlank {
            JerarquiaEmpaques.resolver(product).presentacionConteoId
        }
        val borradorSinTocar = sonListasPresentacionesIdenticas(presentacionesState, presentacionesGuardadas) &&
            conteoState == conteoGuardado
        val borradorYaEsLaVerdad = sonListasPresentacionesIdenticas(presentacionesState, normalizadas) &&
            conteoState == conteoFresco
        presentacionesGuardadas = normalizadas
        conteoGuardado = conteoFresco
        if (presentacionesOriginalesBase.isEmpty() || borradorSinTocar || borradorYaEsLaVerdad) {
            presentacionesOriginalesBase = normalizadas
            conteoOriginalBase = product.presentacionConteoId
        }
        if (borradorSinTocar) {
            presentacionesState = normalizadas
            conteoState = conteoFresco
            onBorradorChanged?.invoke(null)
            onBorradorConteoChanged?.invoke(null)
        }
    }

    var revisionFormulario by remember { mutableIntStateOf(0) }

    val hayCambios = remember(presentacionesState, presentacionesGuardadas, conteoState, conteoGuardado) {
        if (presentacionesGuardadas.isNotEmpty()) {
            !sonListasPresentacionesIdenticas(presentacionesState, presentacionesGuardadas) ||
                conteoState != conteoGuardado
        } else {
            presentacionesState.any { it.precioventa > 0.0 } ||
                presentacionesState.size > 1 ||
                conteoState.isNotBlank()
        }
    }

    val puedeAgregarPresentacion = remember(presentacionesState, presentacionesGuardadas) {
        !ReglaAltaPresentacion.hayPresentacionEnCreacion(
            presentaciones = presentacionesState,
            presentacionesGuardadas = presentacionesGuardadas
        )
    }

    var estadoGuardado by remember { mutableStateOf(EstadoGuardadoPrecios.INACTIVO) }
    var mensajeErrorGuardado by remember { mutableStateOf("") }

    // Candado efectivo: el del VM sobrevive al giro; si él sigue guardando, los botones se quedan quietos
    val guardandoEfectivo = estadoGuardado == EstadoGuardadoPrecios.GUARDANDO || guardandoEnCurso
    val estadoEfectivo = if (guardandoEfectivo) EstadoGuardadoPrecios.GUARDANDO else estadoGuardado

    val ejecutarGuardado = guardar@{
        if (guardandoEfectivo) return@guardar
        estadoGuardado = EstadoGuardadoPrecios.GUARDANDO
        mensajeErrorGuardado = ""
        onGuardarPrecios(
            presentacionesState,
            presentacionesOriginalesBase,
            conteoState,
            conteoOriginalBase
        ) { result ->
            result.fold(
                onSuccess = {
                    estadoGuardado = EstadoGuardadoPrecios.EXITO
                    presentacionesGuardadas = presentacionesState.map { it.copy() }
                    presentacionesOriginalesBase = presentacionesState.map { it.copy() }
                    conteoGuardado = conteoState
                    conteoOriginalBase = conteoState
                    onBorradorChanged?.invoke(null)
                    onBorradorConteoChanged?.invoke(null)
                    revisionFormulario++
                },
                onFailure = { error ->
                    estadoGuardado = EstadoGuardadoPrecios.ERROR
                    mensajeErrorGuardado = TraductorErroresHumanos.traducir(error, "guardar los precios").texto()
                }
            )
        }
    }

    LaunchedEffect(estadoGuardado) {
        if (estadoGuardado == EstadoGuardadoPrecios.EXITO) {
            delay(1800)
            estadoGuardado = EstadoGuardadoPrecios.INACTIVO
        }
    }

    var mostrarAlertaConfirmacionPerdida by remember { mutableStateOf(false) }
    var mostrarConfirmacionPrecioCompartido by remember { mutableStateOf(false) }

    // Precio de la presentación principal: es el que se comparte en la cédula.
    // Se compara contra la última verdad guardada para avisar solo cuando el
    // monto cambia de verdad, no cuando se renombra una presentación.
    val precioPrincipalAnterior = remember(presentacionesGuardadas, product.presentacionPrincipalId) {
        presentacionesGuardadas.firstOrNull { it.presentacionId == product.presentacionPrincipalId }?.precioventa
            ?: presentacionesGuardadas.firstOrNull()?.precioventa
            ?: 0.0
    }
    val precioPrincipalNuevo = remember(presentacionesState, product.presentacionPrincipalId) {
        presentacionesState.firstOrNull { it.presentacionId == product.presentacionPrincipalId }?.precioventa
            ?: presentacionesState.firstOrNull()?.precioventa
            ?: 0.0
    }
    val hayCambioPrecioCompartido = remember(precioPrincipalAnterior, precioPrincipalNuevo) {
        kotlin.math.abs(precioPrincipalNuevo - precioPrincipalAnterior) > 0.001
    }

    val costoUnitarioBase = if (precioCosto > 0.0) {
        precioCosto
    } else {
        val costoLotes = CostoRealLote.calcularCostoReferenciaProducto(product.lotes.values)
        if (costoLotes > 0.0) costoLotes else if (product.lotes.isEmpty() && product.precioCompra > 0.0) product.precioCompra else 0.0
    }

    val limiteContenido = if (cantMaster > 0.0) cantMaster else 0.0

    // Texto REAL de la ficha para la tarjeta del envase maestro ("1.5 L"), no la
    // cantidad interna convertida a unidad base ("1500.0 ml"): la persona lee lo
    // que declaró al crear el producto.
    val contenidoMaestroTexto = remember(product.contenido, product.contenidoUnidad, cantMaster, unitMaster) {
        val cant = product.contenido.trim()
        val uni = product.contenidoUnidad.trim()
        when {
            cant.isNotBlank() && uni.isNotBlank() -> "$cant $uni"
            cant.isNotBlank() -> cant
            else -> "${formatearCantidadPresentacion(cantMaster)} $unitMaster".trim()
        }
    }

    val raizPresentacionId = product.presentacionPrincipalId.ifBlank {
        presentacionesState.firstOrNull {
            it.empaque.equals(empaqueBase, ignoreCase = true) &&
                kotlin.math.abs(it.cantidad - cantMaster) <= 0.0001
        }?.presentacionId
            ?: presentacionesState.firstOrNull()?.presentacionId.orEmpty()
    }

    val validacion = remember(
        presentacionesState,
        presentacionesGuardadas,
        costoUnitarioBase,
        limiteContenido,
        product.permiteFraccionar,
        product.formaFarmaceutica,
        conteoState,
        raizPresentacionId
    ) {
        PreciosYFraccionamientoValidator.validar(
            presentaciones = presentacionesState,
            costoBaseUnitario = costoUnitarioBase,
            permiteFraccionar = product.permiteFraccionar,
            limiteContenidoMaestro = limiteContenido,
            formaFarmaceutica = product.formaFarmaceutica,
            idsPresentacionesGuardadas = presentacionesGuardadas.map { it.presentacionId }.toSet(),
            empaqueMaestro = empaqueBase,
            unidadMaestra = unitMaster,
            presentacionPrincipalId = raizPresentacionId,
            presentacionConteoId = conteoState
        )
    }

    if (mostrarConfirmacionPrecioCompartido && mostrarAlcanceMultisede) {
        val sedes = precioCompartido.sedes
        DialogoAppleConfirmacion(
            titulo = "Precio compartido",
            mensaje = when {
                sedes > 1 -> "Este precio se comparte con $sedes sedes que tienen este producto. Si lo guardas, todas ellas venderán a ${MonedaHelper.formatearSimple(precioPrincipalNuevo)}."
                sedes == 1 -> "Este precio queda en la cédula maestra. Hoy solo esta sede tiene el producto; las próximas sedes lo heredarán."
                else -> "Este precio vive en la cédula maestra y se comparte con las sedes que tengan el producto. Si lo guardas, se aplicará a todas."
            },
            detalleAdicional = "Antes ${MonedaHelper.formatearSimple(precioPrincipalAnterior)} · Ahora ${MonedaHelper.formatearSimple(precioPrincipalNuevo)}",
            textoConfirmar = "Guardar para todas",
            textoCancelar = "Revisar",
            esDestructivo = false,
            icono = Icons.Outlined.Info,
            onConfirmar = {
                mostrarConfirmacionPrecioCompartido = false
                if (validacion.hayVentaAPerdida) {
                    mostrarAlertaConfirmacionPerdida = true
                } else {
                    ejecutarGuardado()
                }
            },
            onCancelar = { mostrarConfirmacionPrecioCompartido = false }
        )
    }

    if (mostrarAlertaConfirmacionPerdida) {
        val costoFormateado = MonedaHelper.formatearSimple(costoUnitarioBase)
        DialogoAppleConfirmacion(
            titulo = "Venta a Pérdida Detectada",
            mensaje = "Una o más presentaciones tienen un precio menor a su costo real proporcional de adquisición ($costoFormateado por unidad).",
            detalleAdicional = "¿Deseas guardar esta política de precios como una oferta especial o promoción comercial?",
            textoConfirmar = "Confirmar y Guardar",
            textoCancelar = "Revisar Precios",
            esDestructivo = false,
            icono = Icons.Outlined.WarningAmber,
            onConfirmar = {
                mostrarAlertaConfirmacionPerdida = false
                ejecutarGuardado()
            },
            onCancelar = {
                mostrarAlertaConfirmacionPerdida = false
            }
        )
    }

    var selectedIndex by remember(product.indice) { mutableIntStateOf(0) }
    // La selección se lee SIEMPRE acotada a la lista: si otra terminal quita una
    // presentación, nunca se pide una fila que no existe ni se escribe estado
    // mientras la pantalla se está dibujando.
    val indiceSeguro = selectedIndex.coerceIn(0, (presentacionesState.size - 1).coerceAtLeast(0))
    LaunchedEffect(presentacionesState.size) {
        if (selectedIndex != indiceSeguro) selectedIndex = indiceSeguro
    }
    val selectedPres = presentacionesState.getOrNull(indiceSeguro)

    // Un solo selector abierto a la vez: tocar otro envase o unidad lo cambia
    // en un solo toque, sin cerrar y volver a tocar.
    var selectorAbierto by remember(product.indice) { mutableStateOf<String?>(null) }
    val interaccionFondo = remember { MutableInteractionSource() }
    BackHandler(enabled = selectorAbierto != null) {
        selectorAbierto = null
    }

    // Catálogo de presentaciones: la forma farmacéutica filtra lo que la ficha
    // admite, y los datos históricos de cada presentación siguen visibles para
    // poder corregirlos sin romper una ficha vieja.
    val opcionesPresentacion = remember(
        product.tipoProducto,
        product.principioActivo,
        product.formaFarmaceutica,
        empaqueBase,
        unitMaster,
        presentacionesState
    ) {
        OpcionesPresentacionPrecios.calcular(
            tipoProducto = product.tipoProducto,
            principioActivo = product.principioActivo,
            formaFarmaceutica = product.formaFarmaceutica,
            empaqueBase = empaqueBase,
            unidadBase = unitMaster,
            presentaciones = presentacionesState
        )
    }

    var mostrarCrearLocal by remember(product.indice) { mutableStateOf(false) }
    val mostrarCrearPresentacion = creandoPresentacion ?: mostrarCrearLocal
    val setMostrarCrearPresentacion: (Boolean) -> Unit = { v ->
        mostrarCrearLocal = v
        onCreandoPresentacionChange?.invoke(v)
    }
    var animacionNuevaPresentacion by remember(product.indice) { mutableStateOf<String?>(null) }

    BackHandler(enabled = mostrarCrearPresentacion) {
        setMostrarCrearPresentacion(false)
    }

    val esSellado = !product.permiteFraccionar
    val agregarNuevaPresentacion: () -> Unit = {
        selectorAbierto = null
        setMostrarCrearPresentacion(true)
    }

    val crearPresentacionConfirmada: (PresentacionProducto) -> Unit = { nueva ->
        val lista = (presentacionesState + nueva).toMutableList()
        presentacionesState = lista
        selectedIndex = lista.size - 1
        onBorradorChanged?.invoke(lista)
        setMostrarCrearPresentacion(false)
        animacionNuevaPresentacion = "${nueva.nombre} · ${MonedaHelper.formatearSimple(nueva.precioventa)}"
    }

    if (animacionNuevaPresentacion != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = {},
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            com.app.administradorfarmadon.inventario.compartido.ui.apple.OverlayExitoAccionLote(
                visible = true,
                tipo = com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote.CREAR_PRESENTACION,
                detalle = animacionNuevaPresentacion.orEmpty(),
                modifier = Modifier.fillMaxSize(),
                onAnimacionTerminada = { animacionNuevaPresentacion = null }
            )
        }
    }

    /**
     * Aplica un cambio de la tarjeta manteniendo la cadena de máximo 3 niveles
     * (toda presentación secundaria cuelga directamente de la raíz).
     */
    @Suppress("LongParameterList")
    fun actualizarPresentacion(
        index: Int,
        nuevoNombre: String,
        nuevoEmpaque: String,
        nuevaCantidad: Double,
        nuevaUnidad: String,
        nuevoPrecio: Double,
        @Suppress("UNUSED_PARAMETER") nuevoPadre: String,
        @Suppress("UNUSED_PARAMETER") nuevoSoloConteo: Boolean
    ) {
        val lista = presentacionesState.toMutableList()
        val presActual = lista.getOrNull(index) ?: return
        val esBase = if (raizPresentacionId.isNotBlank()) {
            presActual.presentacionId == raizPresentacionId
        } else {
            index == 0
        }
        val actualizada = presActual.copy(
            nombre = nuevoNombre,
            empaque = nuevoEmpaque,
            cantidad = nuevaCantidad,
            unidadMedida = nuevaUnidad,
            precioventa = nuevoPrecio,
            presentacionPadreId = if (esBase) "" else raizPresentacionId,
            esSoloConteo = false
        )
        lista[index] = actualizada
        presentacionesState = lista
        onBorradorChanged?.invoke(lista)
    }

    val descartarCambios: () -> Unit = {
        val base = if (presentacionesOriginalesBase.isNotEmpty()) {
            presentacionesOriginalesBase
        } else {
            presentacionesGuardadas
        }
        presentacionesState = base.map { it.copy() }
        conteoState = conteoGuardado
        onBorradorChanged?.invoke(null)
        onBorradorConteoChanged?.invoke(null)
        revisionFormulario++
    }

    val confirmarYGuardar = {
        if (hayCambioPrecioCompartido && mostrarAlcanceMultisede) {
            mostrarConfirmacionPrecioCompartido = true
        } else if (validacion.hayVentaAPerdida) {
            mostrarAlertaConfirmacionPerdida = true
        } else {
            ejecutarGuardado()
        }
    }

    val esBaseSeleccionada = selectedPres != null && if (raizPresentacionId.isNotBlank()) {
        selectedPres.presentacionId == raizPresentacionId
    } else {
        indiceSeguro == 0
    }
    val quitarSeleccionada: (() -> Unit)? = if (selectedPres != null && !esBaseSeleccionada && isPrivileged) {
        {
            val eliminadaId = selectedPres.presentacionId
            val nuevaLista = presentacionesState.filterIndexed { i, _ -> i != indiceSeguro }.toMutableList()
            presentacionesState = nuevaLista
            selectedIndex = (indiceSeguro - 1).coerceAtLeast(0)
            if (conteoState == eliminadaId) {
                conteoState = JerarquiaEmpaques.ID_CONTEO_SUELTA
                onBorradorConteoChanged?.invoke(JerarquiaEmpaques.ID_CONTEO_SUELTA)
            }
            onBorradorChanged?.invoke(nuevaLista)
            revisionFormulario++
        }
    } else null

    // Diseño Split-View estilo Apple (iPadOS / macOS): izquierda lista de presentaciones;
    // derecha editor limpio, detalles ordenados y barra fija de guardado.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interaccionFondo,
                indication = null
            ) { selectorAbierto = null }
    ) {
        val maxAltoDisponible = maxHeight
        val usarSplitView = maxWidth >= 720.dp
        if (usarSplitView) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.Top
            ) {
                PanelListaPresentaciones(
                    presentaciones = presentacionesState,
                    selectedIndex = indiceSeguro,
                    onSelectIndex = { idx ->
                        selectorAbierto = null
                        setMostrarCrearPresentacion(false)
                        selectedIndex = idx
                    },
                    costoUnitarioBase = costoUnitarioBase,
                    limiteContenido = limiteContenido,
                    cantMaster = cantMaster,
                    empaqueBase = empaqueBase,
                    unitMaster = unitMaster,
                    product = product,
                    validacion = validacion,
                    isPrivileged = isPrivileged,
                    puedeAgregarPresentacion = puedeAgregarPresentacion,
                    puedeCrearPresentacionEnProducto = !esSellado,
                    onAgregarPresentacion = agregarNuevaPresentacion,
                    modifier = Modifier
                        .weight(0.38f)
                        .heightIn(max = maxAltoDisponible)
                        .wrapContentHeight()
                )

                if (mostrarCrearPresentacion) {
                    PanelCrearPresentacionJuego(
                        producto = product,
                        unitMaster = unitMaster,
                        limiteContenido = limiteContenido,
                        costoUnitarioBase = costoUnitarioBase,
                        empaquesDisponibles = opcionesPresentacion.empaques,
                        unidadesDisponibles = opcionesPresentacion.unidades,
                        presentacionesExistentes = presentacionesState,
                        raizPresentacionId = raizPresentacionId,
                        onCerrar = { setMostrarCrearPresentacion(false) },
                        onCrearPresentacion = crearPresentacionConfirmada,
                        modifier = Modifier
                            .weight(0.62f)
                            .heightIn(max = maxAltoDisponible)
                            .wrapContentHeight()
                    )
                } else {
                    PanelDetallePresentacion(
                    selectedPres = selectedPres,
                    selectedIndex = indiceSeguro,
                    product = product,
                    isPrivileged = isPrivileged,
                    precioCompartido = precioCompartido,
                    precioCompartidoError = precioCompartidoError,
                    mostrarAlcanceMultisede = mostrarAlcanceMultisede,
                    empaqueBase = empaqueBase,
                    unitMaster = unitMaster,
                    cantMaster = cantMaster,
                    contenidoMaestroTexto = contenidoMaestroTexto,
                    limiteContenido = limiteContenido,
                    costoUnitarioBase = costoUnitarioBase,
                    revisionFormulario = revisionFormulario,
                    empaquesDisponibles = opcionesPresentacion.empaques,
                    unidadesDisponibles = opcionesPresentacion.unidades,
                    selectorAbierto = selectorAbierto,
                    onSelectorAbiertoChange = { selectorAbierto = it },
                    validacion = validacion,
                    hayCambios = hayCambios,
                    presentacionesGuardadasVacias = presentacionesGuardadas.isEmpty(),
                    estadoGuardado = estadoEfectivo,
                    onQuitarPresentacion = quitarSeleccionada,
                    onUpdatePresentacion = { nuevoNombre, nuevoEmpaque, nuevaCant, nuevaUnidad, nuevoPrecio, nuevoPadre, nuevoSoloConteo ->
                        actualizarPresentacion(
                            index = indiceSeguro,
                            nuevoNombre = nuevoNombre,
                            nuevoEmpaque = nuevoEmpaque,
                            nuevaCantidad = nuevaCant,
                            nuevaUnidad = nuevaUnidad,
                            nuevoPrecio = nuevoPrecio,
                            nuevoPadre = nuevoPadre,
                            nuevoSoloConteo = nuevoSoloConteo
                        )
                    },
                    onDescartar = descartarCambios,
                    onGuardarClick = confirmarYGuardar,
                    modifier = Modifier
                        .weight(0.62f)
                        .heightIn(max = maxAltoDisponible)
                        .wrapContentHeight()
                )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PanelListaPresentaciones(
                    presentaciones = presentacionesState,
                    selectedIndex = indiceSeguro,
                    onSelectIndex = { idx ->
                        selectorAbierto = null
                        setMostrarCrearPresentacion(false)
                        selectedIndex = idx
                    },
                    costoUnitarioBase = costoUnitarioBase,
                    limiteContenido = limiteContenido,
                    cantMaster = cantMaster,
                    empaqueBase = empaqueBase,
                    unitMaster = unitMaster,
                    product = product,
                    validacion = validacion,
                    isPrivileged = isPrivileged,
                    puedeAgregarPresentacion = puedeAgregarPresentacion,
                    puedeCrearPresentacionEnProducto = !esSellado,
                    onAgregarPresentacion = agregarNuevaPresentacion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .wrapContentHeight()
                )

                if (mostrarCrearPresentacion) {
                    PanelCrearPresentacionJuego(
                        producto = product,
                        unitMaster = unitMaster,
                        limiteContenido = limiteContenido,
                        costoUnitarioBase = costoUnitarioBase,
                        empaquesDisponibles = opcionesPresentacion.empaques,
                        unidadesDisponibles = opcionesPresentacion.unidades,
                        presentacionesExistentes = presentacionesState,
                        raizPresentacionId = raizPresentacionId,
                        onCerrar = { setMostrarCrearPresentacion(false) },
                        onCrearPresentacion = crearPresentacionConfirmada,
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                    )
                } else {
                    PanelDetallePresentacion(
                    selectedPres = selectedPres,
                    selectedIndex = indiceSeguro,
                    product = product,
                    isPrivileged = isPrivileged,
                    precioCompartido = precioCompartido,
                    precioCompartidoError = precioCompartidoError,
                    mostrarAlcanceMultisede = mostrarAlcanceMultisede,
                    empaqueBase = empaqueBase,
                    unitMaster = unitMaster,
                    cantMaster = cantMaster,
                    contenidoMaestroTexto = contenidoMaestroTexto,
                    limiteContenido = limiteContenido,
                    costoUnitarioBase = costoUnitarioBase,
                    revisionFormulario = revisionFormulario,
                    empaquesDisponibles = opcionesPresentacion.empaques,
                    unidadesDisponibles = opcionesPresentacion.unidades,
                    selectorAbierto = selectorAbierto,
                    onSelectorAbiertoChange = { selectorAbierto = it },
                    validacion = validacion,
                    hayCambios = hayCambios,
                    presentacionesGuardadasVacias = presentacionesGuardadas.isEmpty(),
                    estadoGuardado = estadoEfectivo,
                    onQuitarPresentacion = quitarSeleccionada,
                    onUpdatePresentacion = { nuevoNombre, nuevoEmpaque, nuevaCant, nuevaUnidad, nuevoPrecio, nuevoPadre, nuevoSoloConteo ->
                        actualizarPresentacion(
                            index = indiceSeguro,
                            nuevoNombre = nuevoNombre,
                            nuevoEmpaque = nuevoEmpaque,
                            nuevaCantidad = nuevaCant,
                            nuevaUnidad = nuevaUnidad,
                            nuevoPrecio = nuevoPrecio,
                            nuevoPadre = nuevoPadre,
                            nuevoSoloConteo = nuevoSoloConteo
                        )
                    },
                    onDescartar = descartarCambios,
                    onGuardarClick = confirmarYGuardar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                )
                }
            }
        }
    }

    PreciosGuardadoDialog(
        estadoGuardado = estadoEfectivo,
        mensajeError = mensajeErrorGuardado,
        productoNombre = product.nombre,
        presentacionesCount = presentacionesState.size,
        onDismiss = { estadoGuardado = EstadoGuardadoPrecios.INACTIVO },
        onReintentar = { ejecutarGuardado() },
        onVerFresco = {
            val frescas = if (product.presentaciones.isNotEmpty()) normalizarBorrador(product.presentaciones) else presentacionesState
            val conteoFresco = product.presentacionConteoId.ifBlank {
                JerarquiaEmpaques.resolver(product).presentacionConteoId
            }
            presentacionesState = frescas
            presentacionesGuardadas = frescas
            presentacionesOriginalesBase = frescas
            conteoState = conteoFresco
            conteoGuardado = conteoFresco
            conteoOriginalBase = product.presentacionConteoId
            onBorradorChanged?.invoke(null)
            onBorradorConteoChanged?.invoke(null)
            revisionFormulario++
            estadoGuardado = EstadoGuardadoPrecios.INACTIVO
            mensajeErrorGuardado = ""
        }
    )
}

/**
 * Validador de equivalencia entre la política en memoria y la guardada en base de datos.
 *
 * @param actual Lista de presentaciones en memoria.
 * @param guardada Lista de presentaciones guardada en base de datos.
 * @return true si ambas listas tienen idénticos valores en todos sus atributos relevantes.
 */
internal fun sonListasPresentacionesIdenticas(
    actual: List<PresentacionProducto>,
    guardada: List<PresentacionProducto>
): Boolean {
    if (actual.size != guardada.size) return false
    for (i in actual.indices) {
        val a = actual[i]
        val g = guardada[i]
        if (a.nombre.trim() != g.nombre.trim()) return false
        if (a.empaque.trim() != g.empaque.trim()) return false
        if (a.cantidad != g.cantidad) return false
        if (a.unidadMedida.trim() != g.unidadMedida.trim()) return false
        if (kotlin.math.abs(a.precioventa - g.precioventa) > 0.0001) return false
        if (a.codigoBarras.trim() != g.codigoBarras.trim()) return false
        if (a.presentacionPadreId.trim() != g.presentacionPadreId.trim()) return false
        if (a.esSoloConteo != g.esSoloConteo) return false
    }
    return true
}

/**
 * Columna derecha Bento: anillo de margen comercial, tarjetas gemelas Costo / Ganancia
 * y acción de guardado.
 */
@Composable
private fun ColumnaMargenYAccionBento(
    presActiva: PresentacionProducto?,
    rentabilidad: PreciosYFraccionamientoValidator.MetricasRentabilidad?,
    hayCambios: Boolean,
    guardando: Boolean,
    puedeGuardar: Boolean,
    tieneGuardadas: Boolean,
    onDescartar: () -> Unit,
    onGuardar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val precio = presActiva?.precioventa ?: 0.0
    val costo = rentabilidad?.costoProporcional ?: 0.0
    val ganancia = rentabilidad?.ganancia ?: 0.0
    val margen = rentabilidad?.margenPorcentual ?: 0.0
    val tieneDatos = precio > 0.0001 && costo > 0.0001
    val enPerdida = tieneDatos && ganancia < -0.001

    val colorAnillo = when {
        !tieneDatos -> EstiloApple.textoMuted
        enPerdida -> EstiloApple.rojo
        else -> EstiloApple.verde
    }
    val fraccion = if (tieneDatos) {
        (margen / 100.0).toFloat().coerceIn(0.08f, 1f)
    } else 0f
    val colorPista = EstiloApple.fondoPista

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Anillo de margen comercial
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Margen",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.textoTitulo
                    )
                    Text(
                        text = when {
                            !tieneDatos -> "Sin datos"
                            enPerdida -> "Pérdida"
                            else -> "Positivo"
                        },
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = colorAnillo
                    )
                }

                Box(
                    modifier = Modifier.size(126.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 11.dp.toPx()
                        val diameter = size.minDimension - strokePx
                        val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                        val arcSize = Size(diameter, diameter)

                        drawArc(
                            color = colorPista,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        if (fraccion > 0f) {
                            drawArc(
                                color = colorAnillo,
                                startAngle = -90f,
                                sweepAngle = 360f * fraccion,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (tieneDatos) "${String.format(Locale.US, "%.1f", margen)}%" else "—",
                            style = EstiloApple.tituloGrande.copy(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = EstiloApple.textoTitulo,
                            maxLines = 1
                        )
                        Text(
                            text = "sobre venta",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = EstiloApple.textoSecundario
                        )
                    }
                }
            }
        }

        // 2. Tarjetas gemelas Costo | Ganancia
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 0.dp,
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Costo",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = EstiloApple.textoSecundario
                    )
                    Text(
                        text = if (costo > 0.0001) MonedaHelper.formatearSimple(costo) else "—",
                        style = EstiloApple.cifra.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1
                    )
                }
            }

            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 0.dp,
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Ganancia",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = EstiloApple.textoSecundario
                    )
                    Text(
                        text = if (tieneDatos) {
                            val signo = if (ganancia > 0.001) "+" else ""
                            "$signo${MonedaHelper.formatearSimple(ganancia)}"
                        } else "—",
                        style = EstiloApple.cifra.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (tieneDatos) colorAnillo else EstiloApple.textoTitulo,
                        maxLines = 1
                    )
                }
            }
        }

        // 3. Tarjeta de estado o acción de guardado
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hayCambios || guardando) {
                    BotonPastilla(
                        texto = if (guardando) "Guardando…" else "Guardar cambios",
                        onClick = onGuardar,
                        principal = true,
                        habilitado = puedeGuardar,
                        cargando = guardando,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (tieneGuardadas && !guardando) {
                        BotonPastilla(
                            texto = "Descartar",
                            onClick = onDescartar,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Precios al día",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = EstiloApple.textoSecundario
                        )
                    }
                }
            }
        }
    }
}
