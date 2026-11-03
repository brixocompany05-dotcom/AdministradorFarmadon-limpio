package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
import kotlinx.coroutines.delay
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
internal fun normalizarPresentaciones(
    lista: List<PresentacionProducto>,
    cantMaster: Double,
    empaqueBase: String
): List<PresentacionProducto> {
    return lista.mapIndexed { idx, pres ->
        val id = if (pres.presentacionId.isNotBlank()) pres.presentacionId else UUID.randomUUID().toString()
        val nombreDefecto = if (idx == 0) {
            if (cantMaster > 1 && empaqueBase.isNotBlank()) "$empaqueBase x $cantMaster" else empaqueBase.ifBlank { "Unidad Principal" }
        } else {
            pres.nombre.ifBlank { "Fracción ${idx + 1}" }
        }
        pres.copy(
            presentacionId = id,
            nombre = pres.nombre.ifBlank { nombreDefecto }
        )
    }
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
    onGuardarPrecios: (presentaciones: List<PresentacionProducto>, presentacionesOriginales: List<PresentacionProducto>, onComplete: (Result<Unit>) -> Unit) -> Unit,
    guardandoEnCurso: Boolean = false,
    borradorExterno: List<PresentacionProducto>? = null,
    onBorradorChanged: ((List<PresentacionProducto>?) -> Unit)? = null
) {
    val empaqueBase = product.empaque.ifBlank { "Caja" }
    val (cantFromContenido, unitFromContenido) = CatalogoEmpaques.separarContenidoYUnidad(product.contenido)
    val cantMasterRaw = cantFromContenido.replace(',', '.').toDoubleOrNull() ?: cantFromContenido.toDoubleOrNull() ?: 1.0
    val unitMaster = product.contenidoUnidad.ifBlank { unitFromContenido }.ifBlank { product.unidadBase }.ifBlank { empaqueBase }
    // El límite del envase completo se compara en la misma unidad base que las
    // presentaciones (ml/g), no en la unidad cruda del contenido.
    val cantMaster = com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades.aUnidadBase(cantMasterRaw, unitMaster)

    // Línea base guardada en base de datos al momento de abrir la edición (R26 para detectar choques)
    var presentacionesOriginalesBase by remember(product.indice) {
        mutableStateOf(
            if (product.presentaciones.isNotEmpty()) {
                normalizarPresentaciones(product.presentaciones, cantMaster, empaqueBase)
            } else {
                emptyList()
            }
        )
    }

    // El borrador se siembra una vez por producto, respetando el borrador preservado si existía (R10/R22)
    var presentacionesState by remember(product.indice) {
        mutableStateOf(
            if (borradorExterno != null && borradorExterno.isNotEmpty()) {
                normalizarPresentaciones(borradorExterno, cantMaster, empaqueBase)
            } else if (product.presentaciones.isNotEmpty()) {
                normalizarPresentaciones(product.presentaciones, cantMaster, empaqueBase)
            } else {
                listOf(
                    PresentacionProducto(
                        presentacionId = UUID.randomUUID().toString(),
                        nombre = if (cantMaster > 1 && empaqueBase.isNotBlank()) "$empaqueBase x $cantMaster" else empaqueBase.ifBlank { "Unidad Principal" },
                        empaque = empaqueBase,
                        cantidad = cantMaster,
                        unidadMedida = unitMaster,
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
            if (product.presentaciones.isNotEmpty()) normalizarPresentaciones(product.presentaciones, cantMaster, empaqueBase) else emptyList()
        )
    }

    // Escucha en vivo de la política comercial guardada. Si nadie tocó el borrador,
    // el borrador se pone al día con el servidor: así se ven los códigos internos
    // que genera el guardado y no queda un "cambio pendiente" fantasma. Si la
    // persona ya escribió algo, su trabajo NUNCA se pisa (R10/R22).
    LaunchedEffect(product.presentaciones) {
        if (product.presentaciones.isEmpty()) return@LaunchedEffect
        val normalizadas = normalizarPresentaciones(product.presentaciones, cantMaster, empaqueBase)
        val borradorSinTocar = sonListasPresentacionesIdenticas(presentacionesState, presentacionesGuardadas)
        // El borrador ya coincide con la verdad del servidor: no hay nada pendiente, así
        // que la base de comparación ES esa verdad. Sin esto, un guardado que sí aterrizó
        // (y cuya respuesta se perdió por un parpadeo de red) dejaba la base vieja y el
        // SIGUIENTE guardado legítimo acusaba falsamente a "otro usuario" (R9/R26).
        val borradorYaEsLaVerdad = sonListasPresentacionesIdenticas(presentacionesState, normalizadas)
        presentacionesGuardadas = normalizadas
        if (presentacionesOriginalesBase.isEmpty() || borradorSinTocar || borradorYaEsLaVerdad) {
            presentacionesOriginalesBase = normalizadas
        }
        if (borradorSinTocar) {
            presentacionesState = normalizadas
            onBorradorChanged?.invoke(null)
        }
    }

    var revisionFormulario by remember { mutableIntStateOf(0) }

    val hayCambios = remember(presentacionesState, presentacionesGuardadas) {
        if (presentacionesGuardadas.isNotEmpty()) {
            !sonListasPresentacionesIdenticas(presentacionesState, presentacionesGuardadas)
        } else {
            presentacionesState.any { it.precioventa > 0.0 } || presentacionesState.size > 1
        }
    }

    var estadoGuardado by remember { mutableStateOf(EstadoGuardadoPrecios.INACTIVO) }
    var mensajeErrorGuardado by remember { mutableStateOf("") }
    var mostrarConfirmacionDescartar by remember { mutableStateOf(false) }

    // Candado efectivo: el del VM sobrevive al giro; si él sigue guardando, los botones se quedan quietos
    val guardandoEfectivo = estadoGuardado == EstadoGuardadoPrecios.GUARDANDO || guardandoEnCurso
    val estadoEfectivo = if (guardandoEfectivo) EstadoGuardadoPrecios.GUARDANDO else estadoGuardado

    val ejecutarGuardado = guardar@{
        if (guardandoEfectivo) return@guardar
        estadoGuardado = EstadoGuardadoPrecios.GUARDANDO
        mensajeErrorGuardado = ""
        onGuardarPrecios(presentacionesState, presentacionesOriginalesBase) { result ->
            result.fold(
                onSuccess = {
                    estadoGuardado = EstadoGuardadoPrecios.EXITO
                    presentacionesGuardadas = presentacionesState.map { it.copy() }
                    presentacionesOriginalesBase = presentacionesState.map { it.copy() }
                    onBorradorChanged?.invoke(null)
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

    // Lugar de la presentación pendiente de quitar (-1 = ninguna).
    var indicePendienteEliminar by remember { mutableIntStateOf(-1) }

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

    val validacion = remember(presentacionesState, costoUnitarioBase, limiteContenido, product.permiteFraccionar) {
        PreciosYFraccionamientoValidator.validar(
            presentaciones = presentacionesState,
            costoBaseUnitario = costoUnitarioBase,
            permiteFraccionar = product.permiteFraccionar,
            limiteContenidoMaestro = limiteContenido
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

    // Catálogo reactivo a la familia física del envase maestro
    val familiaMaestra = remember(empaqueBase, unitMaster) {
        CatalogoEmpaques.detectarFamiliaFisica(empaqueBase, unitMaster)
    }
    val empaquesDisponibles = remember(familiaMaestra) {
        val lista = mutableListOf<String>()
        if (empaqueBase.isNotBlank()) lista.add(empaqueBase)
        lista.addAll(familiaMaestra.empaquesCompatibles)
        lista.addAll(CatalogoEmpaques.EMPAQUES_VALIDOS)
        lista.distinct()
    }
    val unidadesDisponibles = remember(familiaMaestra) {
        val lista = mutableListOf<String>()
        if (unitMaster.isNotBlank()) lista.add(unitMaster)
        lista.addAll(familiaMaestra.unidadesCompatibles)
        lista.addAll(CatalogoEmpaques.UNIDADES_MEDIDA_VALIDAS)
        lista.distinct()
    }

    // Las dos columnas de la pantalla. En tablet y escritorio van en línea;
    // en teléfono se apilan para que ningún campo quede aplastado.
    @Composable
    fun ColumnaFormatos(modifier: Modifier) {
        PanelListaPresentaciones(
            presentaciones = presentacionesState,
            selectedIndex = indiceSeguro,
            onSelectIndex = { selectedIndex = it },
            costoUnitarioBase = costoUnitarioBase,
            limiteContenido = limiteContenido,
            cantMaster = cantMaster,
            empaqueBase = empaqueBase,
            unitMaster = unitMaster,
            product = product,
            validacion = validacion,
            isPrivileged = isPrivileged,
            empaquesDisponibles = empaquesDisponibles,
            unidadesDisponibles = unidadesDisponibles,
            onAgregarPresentacion = { nueva ->
                val lista = (presentacionesState + nueva).toMutableList()
                presentacionesState = lista
                selectedIndex = lista.size - 1
                onBorradorChanged?.invoke(lista)
            },
            modifier = modifier
        )
    }

    @Composable
    fun ColumnaEditor(modifier: Modifier) {
        PanelDetallePresentacion(
            selectedPres = selectedPres,
            selectedIndex = indiceSeguro,
            product = product,
            presentacionesCount = presentacionesState.size,
            isPrivileged = isPrivileged,
            empaqueBase = empaqueBase,
            unitMaster = unitMaster,
            cantMaster = cantMaster,
            contenidoMaestroTexto = contenidoMaestroTexto,
            limiteContenido = limiteContenido,
            costoUnitarioBase = costoUnitarioBase,
            revisionFormulario = revisionFormulario,
            empaquesDisponibles = empaquesDisponibles,
            unidadesDisponibles = unidadesDisponibles,
            validacion = validacion,
            hayCambios = hayCambios,
            presentacionesGuardadasVacias = presentacionesGuardadas.isEmpty(),
            estadoGuardado = estadoEfectivo,
            onEliminarSeleccionada = {
                indicePendienteEliminar = indiceSeguro
            },
            onUpdatePresentacion = { nuevoNombre, nuevoEmpaque, nuevaCant, nuevaUnidad, nuevoPrecio ->
                val lista = presentacionesState.toMutableList()
                val presActual = lista.getOrNull(indiceSeguro)
                if (presActual != null) {
                    lista[indiceSeguro] = presActual.copy(
                        nombre = nuevoNombre,
                        empaque = nuevoEmpaque,
                        cantidad = nuevaCant,
                        unidadMedida = nuevaUnidad,
                        precioventa = nuevoPrecio
                    )
                    presentacionesState = lista
                    onBorradorChanged?.invoke(lista)
                }
            },
            onDescartar = {
                mostrarConfirmacionDescartar = true
            },
            onGuardarClick = {
                if (validacion.hayVentaAPerdida) {
                    mostrarAlertaConfirmacionPerdida = true
                } else {
                    ejecutarGuardado()
                }
            },
            modifier = modifier
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val esCompacto = maxWidth < 760.dp
        val altoDisponible = maxHeight

        if (esCompacto) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ColumnaFormatos(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(altoDisponible * 0.45f)
                )
                ColumnaEditor(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ColumnaFormatos(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                ColumnaEditor(
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight()
                )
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
            val frescas = if (product.presentaciones.isNotEmpty()) normalizarPresentaciones(product.presentaciones, cantMaster, empaqueBase) else presentacionesState
            presentacionesState = frescas
            presentacionesGuardadas = frescas
            presentacionesOriginalesBase = frescas
            onBorradorChanged?.invoke(null)
            revisionFormulario++
            estadoGuardado = EstadoGuardadoPrecios.INACTIVO
            mensajeErrorGuardado = ""
        }
    )

    if (mostrarConfirmacionDescartar) {
        DialogoAppleConfirmacion(
            titulo = "¿Descartar cambios?",
            mensaje = "Se revertirán todos los precios, nombres y presentaciones modificadas al último valor guardado en el servidor.",
            detalleAdicional = "Esta acción no se puede deshacer.",
            textoConfirmar = "Descartar cambios",
            textoCancelar = "Continuar editando",
            esDestructivo = true,
            icono = Icons.Outlined.DeleteOutline,
            onConfirmar = {
                mostrarConfirmacionDescartar = false
                val base = if (presentacionesOriginalesBase.isNotEmpty()) presentacionesOriginalesBase else presentacionesGuardadas
                presentacionesState = base.map { it.copy() }
                onBorradorChanged?.invoke(null)
                revisionFormulario++
            },
            onCancelar = {
                mostrarConfirmacionDescartar = false
            }
        )
    }

    val pendienteEliminar = presentacionesState.getOrNull(indicePendienteEliminar)
    if (pendienteEliminar != null) {
        DialogoAppleConfirmacion(
            titulo = "¿Quitar presentación?",
            mensaje = "Se removerá '${pendienteEliminar.nombre.ifBlank { "esta presentación" }}' de la lista de precios de venta.",
            detalleAdicional = "El cambio se aplicará definitivamente al presionar Guardar.",
            textoConfirmar = "Quitar presentación",
            textoCancelar = "Conservar presentación",
            esDestructivo = true,
            icono = Icons.Outlined.DeleteOutline,
            onConfirmar = {
                val (nuevaLista, nuevoSeleccionado) = confirmarEliminacionPresentacion(
                    presentacionesState,
                    indicePendienteEliminar,
                    indiceSeguro
                )
                presentacionesState = nuevaLista
                selectedIndex = nuevoSeleccionado
                indicePendienteEliminar = -1
                onBorradorChanged?.invoke(nuevaLista)
            },
            onCancelar = { indicePendienteEliminar = -1 }
        )
    }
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
    }
    return true
}

/**
 * Quita una presentación de la lista y reubica la selección con validación de rango (R6/R23).
 *
 * @param presentaciones Lista actual en pantalla.
 * @param indiceAEliminar Lugar de la presentación confirmada para quitar.
 * @param seleccionado Lugar seleccionado antes de quitar.
 * @return Par con la lista sin el elemento y el nuevo lugar seleccionado.
 */
internal fun confirmarEliminacionPresentacion(
    presentaciones: List<PresentacionProducto>,
    indiceAEliminar: Int,
    seleccionado: Int
): Pair<List<PresentacionProducto>, Int> {
    if (indiceAEliminar !in presentaciones.indices) {
        return presentaciones to seleccionado.coerceIn(0, (presentaciones.size - 1).coerceAtLeast(0))
    }
    val nueva = presentaciones.toMutableList()
    nueva.removeAt(indiceAEliminar)
    return nueva to (seleccionado - 1).coerceAtLeast(0)
}
