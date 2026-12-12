package com.app.administradorfarmadon.inventario.editarproductosinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.logica.GuardasFichaProducto

/**
 * Decide si una carga que termina tarde todavía vale.
 *
 * Cada pedido de ficha lleva un turno creciente: solo vale la respuesta cuyo turno
 * sea el último pedido y cuyo producto siga siendo el que está en pantalla. Una
 * respuesta tardía (buena o mala) se ignora para que jamás pinte datos ni errores
 * de un producto sobre otro.
 *
 * @param turno Turno del pedido cuya respuesta terminó.
 * @param correlativoActual Último turno pedido.
 * @param productoActual Producto que está en pantalla ahora.
 * @param productoPedido Producto que pidió la respuesta tardía.
 * @return Verdadero solo si la respuesta sigue vigente.
 */
internal fun esCargaVigente(turno: Int, correlativoActual: Int, productoActual: String, productoPedido: String): Boolean =
    turno == correlativoActual && productoActual == productoPedido

/**
 * Conserva la explicación de un conflicto sobre la ficha recién cargada.
 *
 * Tras un conflicto la pantalla trae la verdad vigente: sin esto, la carga
 * exitosa limpiaría la explicación y la persona vería cambiar los campos sin
 * saber por qué. Con aviso, la ficha muestra la verdad y el aviso sigue
 * visible hasta que la persona toque un campo o guarde de nuevo. Sin aviso
 * (carga normal) no hace nada.
 *
 * @param aviso Explicación del conflicto, o null en una carga normal.
 * @return Estado con el aviso visible sobre la ficha vigente, o igual.
 */
internal fun EditarProductoUiState.conAvisoTrasCarga(aviso: String?): EditarProductoUiState =
    if (aviso == null) this else copy(
        estadoGuardado = EstadoGuardadoEdicion.ERROR,
        mensajeErrorGuardado = aviso
    )

/**
 * Estados del ciclo de guardado de edición de producto en vivo.
 */
enum class EstadoGuardadoEdicion {
    IDLE,
    GUARDANDO,
    EXITO,
    ERROR
}

/**
 * Instantánea limpia de la ficha técnica al momento de cargar o guardar.
 * Base de comparación exacta para evitar falsos "cambios pendientes" o diálogos espurios al salir.
 */
data class ProductoFichaSnapshot(
    val nombre: String = "",
    val principioActivo: String = "",
    /** Fabricante; parte de la identidad comercial del producto. */
    val laboratorio: String = "",
    /** Lista completa de principios; el primero es el principal. */
    val principiosActivos: List<PrincipioActivoProducto> = emptyList(),
    val concentracionFarmaceutica: String = "",
    val formaFarmaceutica: String = "",
    val registroSanitario: String = "",
    val categoriaNombre: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val empaque: String = "",
    val cantidadContenido: String = "",
    val unidadMedida: String = "",
    val codigoBarras: String = "",
    val requiereReceta: Boolean = false,
    val esRefrigerado: Boolean = false,
    val permiteFraccionar: Boolean = false,
    val condicionComercial: String = "",
    val clasificacionControl: String = ""
)

/**
 * Estado inmutable de la pantalla de Edición de Producto Enterprise.
 * 100% Simétrico y reflejo exacto de la pantalla de Creación de Producto.
 */
data class EditarProductoUiState(
    val clienteId: String = "",
    val productoId: String = "",
    val isLoading: Boolean = true,
    val estadoGuardado: EstadoGuardadoEdicion = EstadoGuardadoEdicion.IDLE,
    val mensajeErrorGuardado: String? = null,
    /**
     * Verdadero solo cuando el último fallo se puede resolver reintentando:
     * internet, sesión vencida o permiso denegado (R28). Un error de negocio
     * (dato inválido, stock, código repetido) se corrige en la ficha y no
     * muestra el botón de reintentar.
     */
    val errorReintentable: Boolean = false,
    // Checklist real del guardado (mismo idioma visual que Crear): la pantalla
    // solo enciende el paso que el guardado avisa cuando de verdad ocurre.
    val faseVerificacionActual: com.app.administradorfarmadon.inventario.compartido.logica.FaseVerificacion? = null,
    val fasesCompletadas: List<com.app.administradorfarmadon.inventario.compartido.logica.FaseVerificacion> = emptyList(),
    // Paso exacto donde se detuvo un intento fallido (se muestra en rojo con su causa real).
    val faseFallida: com.app.administradorfarmadon.inventario.compartido.logica.FaseVerificacion? = null,
    // Aviso por nombre muy parecido (typo de 2 letras) con la misma presentación:
    // no bloquea solo; la persona confirma si es un producto distinto.
    val parecidoPorConfirmar: com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar? = null,
    // Confirmación humana del aviso de parecido: salta el aviso una sola vez.
    // Vive en el estado (no en una variable suelta) para un solo flujo.
    val permitirParecidoPendiente: Boolean = false,
    /**
     * Verdadero cuando la persona pidió convertir un medicamento en producto
     * general y hay ficha clínica que borrar. La pantalla pide confirmación
     * antes de ejecutar el borrado; cancelar deja todo como estaba.
     */
    val confirmarCambioAGeneral: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap(),
    
    // Producto Original para comparación exacta de cambios
    val originalProduct: MoldeProductos? = null,
    val baselineSnapshot: ProductoFichaSnapshot? = null,
    // Versión de la ficha que se abrió: el guardado la compara dentro de la
    // transacción y rechaza sin pisar si otro guardó en el medio.
    val versionFicha: Long = 0L,

    // Datos de la Ficha Técnica (Identidad exacta de Crear Producto)
    val nombre: String = "",
    val tipoProducto: String = "",
    val principioActivo: String = "",
    val laboratorio: String = "",
    val principioActivoId: String = "",
    val principiosActivosAdicionales: List<PrincipioActivoProducto> = emptyList(),
    val concentracionFarmaceutica: String = "",
    val formaFarmaceutica: String = "",
    val registroSanitario: String = "",
    val categoriaNombre: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val empaque: String = "",
    
    // Contenido (numérico) y Unidad de Medida (selector canónico)
    val cantidadContenido: String = "",
    val unidadMedida: String = "",
    
    val codigoBarras: String = "",
    val productoExistenteDuplicado: Pair<String, String>? = null,
    // Aviso honesto, no bloqueante: la categoría se parece a una existente.
    val avisoCategoriaParecida: String? = null,
    // Texto para el que ya se advirtió typo: guardarlo de nuevo es a propósito.
    // Vive en el estado y se reinicia con cada producto.
    val advertenciaCategoriaPara: String? = null,

    // Condiciones Sanitarias (solo para medicamentos)
    val requiereReceta: Boolean = false,
    val esRefrigerado: Boolean = false,
    val permiteFraccionar: Boolean = false,
    val condicionComercial: String = "",
    val clasificacionControl: String = "",

    // Catálogos válidos canónicos abreviados
    val empaquesDisponibles: List<String> = CatalogoEmpaques.EMPAQUES_VALIDOS,
    val unidadesDisponibles: List<String> = CatalogoEmpaques.UNIDADES_MEDIDA_VALIDAS,
    val proveedoresDisponibles: List<Proveedor> = emptyList(),
    // Diccionario propio de categorías de la farmacia (autocompletado).
    val categoriasDeLaFarmacia: List<com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto> = emptyList(),
    /** Catálogo global de categorías; se suma a las locales para elegir. */
    val estadoCategoriasGlobales: EstadoCatalogo<com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto> = EstadoCatalogo.Cargando,
    /** Catálogo global de principios activos. */
    val estadoPrincipiosActivosGlobales: EstadoCatalogo<PrincipioActivoGlobal> = EstadoCatalogo.Cargando,
    /** Catálogo global de laboratorios. */
    val estadoLaboratoriosGlobales: EstadoCatalogo<com.app.administradorfarmadon.inventario.compartido.modelo.LaboratorioGlobal> = EstadoCatalogo.Cargando,
    val creandoPrincipioActivoGlobal: Boolean = false,
    val errorPrincipioActivoGlobal: String? = null,

    // Candado Físico: Reflejo directo de existencias en estante, lotes o Kardex
    val tieneHistorialFisico: Boolean = false,
    val stockDocFisico: Double = 0.0
) {
    /**
     * Unidades de concentración coherentes con la forma farmacéutica elegida.
     */
    val unidadesConcentracionDisponibles: List<String>
        get() = CatalogoFarmaceutico.obtenerUnidadesConcentracionPorForma(formaFarmaceutica)

    /**
     * Formas farmacéuticas que no contradicen el envase, la unidad de contenido
     * ni la dosis escrita. Con el envase sin elegir devuelve el catálogo
     * completo: la lista solo filtra cuando la persona ya eligió presentación.
     */
    val formasFarmaceuticasDisponibles: List<String>
        get() = CatalogoFarmaceutico.obtenerFormasCompatibles(
            empaque = empaque,
            unidadContenido = unidadMedida,
            concentracionFarmaceutica = concentracionFarmaceutica
        )

    /**
     * Dice si la pareja envase + unidad es la misma que ya estaba guardada.
     *
     * Una ficha vieja no queda atrapada por una regla nueva: puede conservar
     * su presentación al editarse. Si la persona cambia envase o unidad, la
     * validación estricta vuelve a aplicar.
     */
    val parejaFisicaHeredada: Boolean
        get() = originalProduct?.let { original ->
            original.empaque.equals(empaque.trim(), ignoreCase = true) &&
                original.contenidoUnidad.equals(unidadMedida.trim(), ignoreCase = true)
        } == true

    /**
     * Empaques compatibles con la unidad y la forma farmacéutica de la ficha.
     */
    val empaquesCompatiblesFicha: List<String>
        get() {
            val porUnidad = CatalogoEmpaques.obtenerEmpaquesPorUnidad(unidadMedida)
            val base = if (esMedicamento) {
                CatalogoFarmaceutico.obtenerEmpaquesPorForma(formaFarmaceutica, porUnidad)
            } else {
                porUnidad
            }
            return if (parejaFisicaHeredada && empaque.isNotBlank() &&
                base.none { it.equals(empaque.trim(), ignoreCase = true) }
            ) {
                base + empaque.trim()
            } else {
                base
            }
        }

    /**
     * Unidades de contenido compatibles con el envase y la forma farmacéutica de la ficha.
     */
    val unidadesContenidoCompatiblesFicha: List<String>
        get() {
            val porEmpaque = CatalogoEmpaques.obtenerUnidadesPorEmpaque(empaque)
            val base = if (esMedicamento) {
                CatalogoFarmaceutico.obtenerUnidadesContenidoPorForma(formaFarmaceutica, empaque, porEmpaque)
            } else {
                porEmpaque
            }
            return if (parejaFisicaHeredada && unidadMedida.isNotBlank() &&
                base.none { it.equals(unidadMedida.trim(), ignoreCase = true) }
            ) {
                base + unidadMedida.trim()
            } else {
                base
            }
        }

    /**
     * Regla física canónica: si el empaque, unidad o cantidad permiten fraccionar la presentación.
     */
    val permiteFraccionarFicha: Boolean
        get() = CatalogoEmpaques.permiteFraccionarPresentacion(empaque, unidadMedida, cantidadContenido)

    /**
     * Ficha limpia para abrir otro producto.
     *
     * Apaga la ficha anterior (campos, base de comparación, candado, checklist y
     * avisos) y deja la pantalla en "cargando" para el producto pedido. Si la carga
     * falla, el error se muestra sobre un formulario vacío, nunca sobre los datos
     * del producto anterior. Los catálogos (proveedores, categorías) se conservan
     * porque no pertenecen a la ficha.
     *
     * @param clienteId Farmacia activa.
     * @param productoId Producto que se va a abrir.
     * @return Estado en carga sin restos del producto anterior.
     */
    fun fichaLimpiaPara(clienteId: String, productoId: String): EditarProductoUiState = copy(
        clienteId = clienteId,
        productoId = productoId,
        isLoading = true,
        estadoGuardado = EstadoGuardadoEdicion.IDLE,
        mensajeErrorGuardado = null,
        errorReintentable = false,
        faseVerificacionActual = null,
        fasesCompletadas = emptyList(),
        faseFallida = null,
        parecidoPorConfirmar = null,
        permitirParecidoPendiente = false,
        confirmarCambioAGeneral = false,
        fieldErrors = emptyMap(),
        originalProduct = null,
        baselineSnapshot = null,
        versionFicha = 0L,
        nombre = "",
        tipoProducto = "",
        principioActivo = "",
        laboratorio = "",
        principioActivoId = "",
        principiosActivosAdicionales = emptyList(),
        concentracionFarmaceutica = "",
        formaFarmaceutica = "",
        registroSanitario = "",
        categoriaNombre = "",
        proveedorId = "",
        proveedorNombre = "",
        empaque = "",
        cantidadContenido = "",
        unidadMedida = "",
        codigoBarras = "",
        productoExistenteDuplicado = null,
        avisoCategoriaParecida = null,
        advertenciaCategoriaPara = null,
        requiereReceta = false,
        esRefrigerado = false,
        permiteFraccionar = false,
        condicionComercial = "",
        clasificacionControl = "",
        empaquesDisponibles = CatalogoEmpaques.EMPAQUES_VALIDOS,
        unidadesDisponibles = CatalogoEmpaques.UNIDADES_MEDIDA_VALIDAS,
        tieneHistorialFisico = false,
        stockDocFisico = 0.0
    )

    /**
     * Reaplica lo que la persona escribió mientras la ficha no cargaba.
     *
     * Cuando la carga anterior falló (sin base), la pantalla muestra un formulario
     * vacío donde la persona pudo escribir. Al llegar la verdad del servidor, cada
     * campo de texto que ya trae algo escrito se conserva como cambio pendiente y
     * solo los vacíos toman el valor del servidor. Los interruptores siempre toman
     * el valor del servidor: un "apagado" no se distingue de "sin tocar". Los avisos
     * de validación se conservan solo para los campos que mantuvieron lo escrito.
     * Con base previa no hace nada: ese texto ya es verdad confirmada, no escritura.
     *
     * @param previo Estado en pantalla justo antes de aplicar la ficha del servidor.
     * @return Estado con la escritura conservada sobre la ficha del servidor.
     */
    fun reaplicarLoEscrito(previo: EditarProductoUiState): EditarProductoUiState {
        if (previo.baselineSnapshot != null) return this
        val mantieneNombre = previo.nombre.isNotBlank()
        val mantienePrincipioActivo = previo.principioActivo.isNotBlank()
        val mantieneLaboratorio = previo.laboratorio.isNotBlank()
        val mantieneConcentracionFarmaceutica = previo.concentracionFarmaceutica.isNotBlank()
        val mantieneFormaFarmaceutica = previo.formaFarmaceutica.isNotBlank()
        val mantieneRegistroSanitario = previo.registroSanitario.isNotBlank()
        val mantieneCategoria = previo.categoriaNombre.isNotBlank()
        val mantieneCodigo = previo.codigoBarras.isNotBlank()
        val mantieneCantidad = previo.cantidadContenido.isNotBlank()
        val mantieneUnidad = previo.unidadMedida.isNotBlank()
        val mantieneCondicionComercial = previo.condicionComercial.isNotBlank()
        val mantieneClasificacionControl = previo.clasificacionControl.isNotBlank()
        val erroresMantenidos = fieldErrors.toMutableMap()
        if (!mantieneNombre) erroresMantenidos.remove("nombre")
        if (!mantienePrincipioActivo) erroresMantenidos.remove("principioActivo")
        if (!mantieneLaboratorio) erroresMantenidos.remove("laboratorio")
        if (!mantieneConcentracionFarmaceutica) erroresMantenidos.remove("concentracionFarmaceutica")
        if (!mantieneFormaFarmaceutica) erroresMantenidos.remove("formaFarmaceutica")
        if (!mantieneRegistroSanitario) erroresMantenidos.remove("registroSanitario")
        if (!mantieneCategoria) erroresMantenidos.remove("categoria")
        if (!mantieneCodigo) erroresMantenidos.remove("codigoBarras")
        if (!mantieneCantidad) erroresMantenidos.remove("cantidadContenido")
        if (!mantieneUnidad) erroresMantenidos.remove("unidadMedida")
        if (!mantieneCondicionComercial) erroresMantenidos.remove("condicionComercial")
        if (!mantieneClasificacionControl) erroresMantenidos.remove("condicionVenta")
        return copy(
            nombre = previo.nombre.ifBlank { nombre },
            tipoProducto = tipoProducto,
            principioActivo = previo.principioActivo.ifBlank { principioActivo },
            laboratorio = previo.laboratorio.ifBlank { laboratorio },
            principioActivoId = if (previo.principioActivoId.isNotBlank()) previo.principioActivoId else principioActivoId,
            principiosActivosAdicionales = if (previo.principiosActivosAdicionales.isNotEmpty()) {
                previo.principiosActivosAdicionales
            } else {
                principiosActivosAdicionales
            },
            concentracionFarmaceutica = previo.concentracionFarmaceutica.ifBlank { concentracionFarmaceutica },
            formaFarmaceutica = previo.formaFarmaceutica.ifBlank { formaFarmaceutica },
            registroSanitario = previo.registroSanitario.ifBlank { registroSanitario },
            categoriaNombre = previo.categoriaNombre.ifBlank { categoriaNombre },
            proveedorId = if (previo.proveedorId.isNotBlank()) previo.proveedorId else proveedorId,
            proveedorNombre = if (previo.proveedorId.isNotBlank()) previo.proveedorNombre else proveedorNombre,
            empaque = previo.empaque.ifBlank { empaque },
            cantidadContenido = previo.cantidadContenido.ifBlank { cantidadContenido },
            unidadMedida = previo.unidadMedida.ifBlank { unidadMedida },
            codigoBarras = previo.codigoBarras.ifBlank { codigoBarras },
            condicionComercial = previo.condicionComercial.ifBlank { condicionComercial },
            clasificacionControl = previo.clasificacionControl.ifBlank { clasificacionControl },
            fieldErrors = erroresMantenidos
        )
    }

    val medidaConcentracion: String
        get() = if (cantidadContenido.isBlank()) "" else if (unidadMedida.isBlank()) cantidadContenido.trim() else "${cantidadContenido.trim()} $unidadMedida".trim()

    /** Principios completos; el primero es el principal de la ficha con dosis normalizada. */
    val principiosActivosParaGuardar: List<PrincipioActivoProducto>
        get() = buildList {
            if (principioActivo.trim().isNotBlank()) {
                val dosisNormalizada = CatalogoFarmaceutico.normalizarDosisTexto(concentracionFarmaceutica.trim())
                add(
                    PrincipioActivoProducto(
                        principioId = principioActivoId.trim(),
                        nombre = principioActivo.trim(),
                        concentracion = dosisNormalizada,
                        principal = true
                    )
                )
            }
            addAll(
                principiosActivosAdicionales.map {
                    it.copy(
                        concentracion = CatalogoFarmaceutico.normalizarDosisTexto(it.concentracion.trim()),
                        principal = false
                    )
                }
            )
        }

    /** Categorías del selector: las locales más las globales que aún no tienen copia local. */
    val categoriasParaSelector: List<com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto>
        get() {
            val locales = categoriasDeLaFarmacia
            val globales = (estadoCategoriasGlobales as? EstadoCatalogo.Disponible)?.items.orEmpty()
            val llavesLocales = locales.map { CatalogoEmpaques.llaveCategoria(it.nombre) }.toSet()
            return (locales + globales.filter {
                CatalogoEmpaques.llaveCategoria(it.nombre) !in llavesLocales
            }).distinctBy { CatalogoEmpaques.llaveCategoria(it.nombre) }
        }

    /** Estado que consume el selector de categoría (globales incluidas). */
    val estadoCategoriasParaSelector: EstadoCatalogo<com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto>
        get() = EstadoCatalogo.Disponible(
            items = categoriasParaSelector,
            sincronizando = (estadoCategoriasGlobales as? EstadoCatalogo.Disponible)?.sincronizando == true
        )

    /** Categorías contra las que se resuelve el nombre: locales + globales. */
    val categoriasParaResolver: List<com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto>
        get() = (estadoCategoriasParaSelector as? EstadoCatalogo.Disponible)?.items.orEmpty()

    /**
     * Un producto es medicamento si tiene principio activo, concentración, forma farmacéutica,
     * receta, refrigeración o clasificación sanitaria de control.
     * Si no tiene ningún dato clínico ni principio activo, vuelve limpiamente a producto general (R25).
     */
    val esMedicamento: Boolean
        get() = (tipoProducto.equals("MEDICAMENTO", ignoreCase = true) && (principioActivo.isNotBlank() || principiosActivosAdicionales.isNotEmpty() || concentracionFarmaceutica.isNotBlank() || formaFarmaceutica.isNotBlank())) ||
                principioActivo.trim().isNotBlank() ||
                principiosActivosAdicionales.isNotEmpty() ||
                concentracionFarmaceutica.trim().isNotBlank() ||
                formaFarmaceutica.trim().isNotBlank() ||
                requiereReceta ||
                esRefrigerado ||
                (clasificacionControl.isNotBlank() && clasificacionControl != "VENTA_LIBRE")

    /**
     * Modo elegido por la persona: General o Ficha Médica.
     *
     * Es distinto de [esMedicamento]: una ficha médica recién abierta puede
     * todavía no tener datos clínicos, pero la pantalla debe mostrar sus campos
     * y la isla debe marcar "Médico". El modo manda la interfaz; [esMedicamento]
     * sigue describiendo si ya hay datos clínicos reales.
     */
    val modoMedicamento: Boolean
        get() = tipoProducto.equals("MEDICAMENTO", ignoreCase = true) || esMedicamento

    /**
     * Candado de la PRESENTACIÓN FÍSICA: verdadero cuando la ficha ya tiene
     * historia o stock.
     *
     * Bloquea envase, contenido y unidad (son los que dan significado al stock
     * y al Kardex). El nombre y el principio activo NO se bloquean: corregirlos
     * no cambia cuánto hay ni cómo se lee la historia. Usa la MISMA cuenta que
     * se muestra en pantalla ([stockActualFisico]) y un solo umbral (0.001).
     */
    val hasStockOrHistory: Boolean
        get() {
            if (tieneHistorialFisico) return true
            if (stockActualFisico > 0.001) return true
            val orig = originalProduct ?: return false
            return orig.loteInfo.lotes.isNotEmpty()
        }

    val stockActualFisico: Double
        get() = maxOf(stockDocFisico, originalProduct?.stockDisponibleFisico ?: 0.0)

    /**
     * Motivo exacto del candado de la presentación física.
     *
     * Distingue stock real de historial: un producto con 0 en stock pero con
     * movimientos no puede decir "bloqueado por existencias (0)".
     */
    val motivoBloqueoPresentacion: String?
        get() {
            if (!hasStockOrHistory) return null
            if (stockActualFisico > 0.001) {
                val stock = if (stockActualFisico % 1.0 == 0.0) {
                    stockActualFisico.toInt().toString()
                } else {
                    String.format(java.util.Locale.US, "%.2f", stockActualFisico)
                }
                return "Envase, contenido y unidad bloqueados por existencias ($stock)"
            }
            return "Envase, contenido y unidad bloqueados por historial de movimientos"
        }

    /** Motivo del candado de la ficha clínica cuando el producto ya tiene responsabilidades. */
    val motivoBloqueoClinico: String?
        get() {
            if (!hasStockOrHistory) return null
            return if (stockActualFisico > 0.001) {
                "Ficha clínica bloqueada por existencias; el stock ya está registrado con estos datos."
            } else {
                "Ficha clínica bloqueada por historial de movimientos; el historial ya está registrado con estos datos."
            }
        }

    /**
     * Ficha clínica antigua a la que le faltan datos obligatorios.
     *
     * Se calcula contra la base cargada, no contra lo que la persona escribe:
     * así la pantalla no cambia de modo a mitad de la reparación. Con stock o
     * historial, una ficha incompleta se puede completar (es una reparación),
     * pero el tipo no cambia y no se pueden quitar principios.
     */
    val fichaClinicaPorCompletar: Boolean
        get() {
            if (!modoMedicamento) return false
            val base = baselineSnapshot ?: return false
            return base.principioActivo.isBlank() ||
                base.concentracionFarmaceutica.isBlank() ||
                base.formaFarmaceutica.isBlank() ||
                base.laboratorio.isBlank() ||
                base.registroSanitario.isBlank() ||
                CondicionVenta.desdeClave(base.clasificacionControl) == null ||
                base.condicionComercial.isBlank()
        }

    val maxPresentacionSecundaria: Double
        get() {
            val orig = originalProduct ?: return 0.0
            val principalId = orig.presentacionPrincipalId.ifBlank { productoId }
            return orig.presentaciones
                .filter { it.presentacionId != principalId }
                .maxOfOrNull { it.cantidad } ?: 0.0
        }

    val contenidoMenorQuePresentacion: Boolean
        get() {
            val cantNum = cantidadContenido.trim().replace(',', '.').toDoubleOrNull() ?: return false
            val maxPres = maxPresentacionSecundaria
            return maxPres > 1.0 && cantNum > 1.0 && cantNum < maxPres
        }

    val envaseYUnidadCombinan: Boolean
        get() = run {
            if (!parejaFisicaHeredada && !CatalogoEmpaques.combinaEnvaseYUnidad(empaque, unidadMedida)) {
                return@run false
            }
            if (CatalogoEmpaques.errorCantidadYUnidad(cantidadContenido, unidadMedida) != null) return@run false
            if (modoMedicamento) {
                val errCoherencia = GuardasFichaProducto.erroresDeCoherencia(
                    esMedicamento = true,
                    formaFarmaceutica = formaFarmaceutica,
                    unidadMedida = unidadMedida,
                    concentracionFarmaceutica = concentracionFarmaceutica,
                    empaque = empaque,
                    permitirParejaHeredada = parejaFisicaHeredada
                )
                if (errCoherencia.isNotEmpty()) return@run false
            }
            true
        }

    val camposPendientes: List<String>
        get() = buildList {
            // La ficha de mostrador no es un trámite de 7 campos: el
            // medicamento nace con lo esencial (nombre, categoría, principio
            // activo y presentación); concentración, forma, laboratorio,
            // registro sanitario y condiciones se completan cuando la persona
            // los tenga a mano y no bloquean el guardado.
            if (nombre.trim().length < 3) add("Nombre")
            if (categoriaNombre.trim().isBlank()) add("Categoría")
            if (modoMedicamento && principioActivo.trim().isBlank()) add("Principio activo")
            // Las dosis de los principios ADICIONALES sí las exige la puerta
            // del guardado: una ficha que las trae incompletas se corrige aquí.
            principiosActivosAdicionales.forEach { principio ->
                val (valAdi, uniAdi) = CatalogoFarmaceutico.separarDosis(principio.concentracion)
                val uniAdiNorm = CatalogoFarmaceutico.normalizarUnidadConcentracion(uniAdi)
                if (principio.concentracion.trim().isBlank() ||
                    !CatalogoFarmaceutico.esDosisValida(valAdi, uniAdiNorm)
                ) {
                    add("Concentración de ${principio.nombre}")
                }
            }
            if (empaque.trim().isBlank()) add("Envase")
            if (cantidadContenido.trim().isBlank() ||
                cantidadContenido.trim().replace(',', '.').toDoubleOrNull()?.let { it <= 0 } == true ||
                GuardasFichaProducto.contenidoSuperaTope(cantidadContenido) ||
                CatalogoEmpaques.errorCantidadYUnidad(cantidadContenido, unidadMedida) != null
            ) {
                add("Contenido")
            }
            if (unidadMedida.trim().isBlank()) add("Unidad")
        }

    val listoParaGuardar: Boolean
        get() = baselineSnapshot != null &&
                isAnyFieldChanged &&
                camposPendientes.isEmpty() &&
                productoExistenteDuplicado == null &&
                fieldErrors.isEmpty() &&
                envaseYUnidadCombinan &&
                !contenidoMenorQuePresentacion

    /**
     * Texto único del botón de guardar, para que la cabecera y el panel
     * derecho digan exactamente lo mismo. Evita el botón que se ve activo
     * pero no hace nada.
     */
    val textoBotonGuardar: String
        get() = when {
            !isAnyFieldChanged -> "Sin cambios pendientes"
            productoExistenteDuplicado != null -> "Código de barras duplicado"
            avisoCategoriaParecida != null -> "Guardar otra vez: crear categoría nueva"
            contenidoMenorQuePresentacion -> "Contenido menor a presentación ($maxPresentacionSecundaria)"
            !envaseYUnidadCombinan -> "Envase y unidad no combinan"
            listoParaGuardar -> "Guardar cambios"
            else -> "Completa los campos requeridos (*)"
        }

    /**
     * Versión corta para la cabecera, donde el espacio compite con Cancelar y
     * el tipo de ficha. Dice la misma verdad que [textoBotonGuardar], sin
     * desbordar la barra en tabletas angostas.
     */
    val textoBotonGuardarCorto: String
        get() = when {
            listoParaGuardar -> "Guardar cambios"
            !isAnyFieldChanged -> "Sin cambios"
            productoExistenteDuplicado != null -> "Código duplicado"
            avisoCategoriaParecida != null -> "Confirmar categoría"
            contenidoMenorQuePresentacion -> "Revisa el contenido"
            !envaseYUnidadCombinan -> "Revisa envase"
            else -> "Faltan datos"
        }

    /**
     * Si el último intento falló, tocar cualquier campo limpia el error y el
     * checklist para empezar de cero (espejo de Crear: una sola dueña).
     * Si ya se había guardado, tocar un campo abre un ciclo nuevo: lo guardado
     * queda guardado y lo recién tocado vuelve a contar como cambio pendiente.
     */
    fun limpiarEstadoGuardado(): EditarProductoUiState {
        // Si la ficha nunca cargó, el aviso de carga no se borra al escribir:
        // la persona necesita seguir viendo "Reintentar carga" y su texto se
        // conserva para reaplicarlo cuando la ficha llegue.
        val errorDeCarga = baselineSnapshot == null && estadoGuardado == EstadoGuardadoEdicion.ERROR
        if (errorDeCarga) {
            return copy(
                estadoGuardado = EstadoGuardadoEdicion.ERROR,
                mensajeErrorGuardado = mensajeErrorGuardado,
                errorReintentable = errorReintentable,
                faseVerificacionActual = null,
                fasesCompletadas = emptyList(),
                faseFallida = null
            )
        }
        val nuevoEstado = if (estadoGuardado == EstadoGuardadoEdicion.ERROR || estadoGuardado == EstadoGuardadoEdicion.EXITO) EstadoGuardadoEdicion.IDLE else estadoGuardado
        return copy(
            estadoGuardado = nuevoEstado,
            mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else mensajeErrorGuardado,
            errorReintentable = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) false else errorReintentable,
            faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else faseVerificacionActual,
            fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else fasesCompletadas,
            faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else faseFallida
        )
    }

    /**
     * Verdadero cuando lo que está en pantalla difiere de la base guardada.
     *
     * Se recalcula siempre contra la base vigente (recién cargada o recién
     * guardada): ni siquiera el éxito lo apaga, porque corregir después de guardar
     * debe volver a habilitar el guardado. Sin base, cualquier dato escrito cuenta.
     */
    val isAnyFieldChanged: Boolean
        get() {
            // Guardado no congela: la base se recalcula al guardar y manda la comparación,
            // así corregir después de guardar vuelve a contar como cambio pendiente.
            val base = baselineSnapshot
            if (base != null) {
                return nombre.trim().lowercase() != base.nombre.trim().lowercase() ||
                        principioActivo.trim().lowercase() != base.principioActivo.trim().lowercase() ||
                        principiosActivosParaGuardar != base.principiosActivos ||
                        laboratorio.trim().lowercase() != base.laboratorio.trim().lowercase() ||
                        concentracionFarmaceutica.trim().lowercase() != base.concentracionFarmaceutica.trim().lowercase() ||
                        formaFarmaceutica.trim().lowercase() != base.formaFarmaceutica.trim().lowercase() ||
                        registroSanitario.trim().lowercase() != base.registroSanitario.trim().lowercase() ||
                        categoriaNombre.trim().lowercase() != base.categoriaNombre.trim().lowercase() ||
                        proveedorId.trim() != base.proveedorId.trim() ||
                        proveedorNombre.trim().lowercase() != base.proveedorNombre.trim().lowercase() ||
                        empaque.trim().lowercase() != base.empaque.trim().lowercase() ||
                        cantidadContenido.trim() != base.cantidadContenido.trim() ||
                        unidadMedida.trim().lowercase() != base.unidadMedida.trim().lowercase() ||
                        codigoBarras.trim() != base.codigoBarras.trim() ||
                        requiereReceta != base.requiereReceta ||
                        esRefrigerado != base.esRefrigerado ||
                        permiteFraccionar != base.permiteFraccionar ||
                        condicionComercial.trim().lowercase() != base.condicionComercial.trim().lowercase() ||
                        clasificacionControl.trim().uppercase() != base.clasificacionControl.trim().uppercase()
            }
            // Sin base (la ficha no cargó): cualquier dato escrito cuenta como
            // cambio, igual que al crear. Salir sin avisar lo perdería.
            return nombre.trim().isNotBlank() || codigoBarras.trim().isNotBlank() ||
                    principioActivo.trim().isNotBlank() || concentracionFarmaceutica.trim().isNotBlank() ||
                    principiosActivosAdicionales.isNotEmpty() ||
                    laboratorio.trim().isNotBlank() ||
                    formaFarmaceutica.trim().isNotBlank() || registroSanitario.trim().isNotBlank() ||
                    categoriaNombre.trim().isNotBlank() ||
                    proveedorId.trim().isNotBlank() || proveedorNombre.trim().isNotBlank() || empaque.trim().isNotBlank() ||
                    cantidadContenido.trim().isNotBlank() || unidadMedida.trim().isNotBlank() ||
                    requiereReceta || esRefrigerado || permiteFraccionar ||
                    condicionComercial.trim().isNotBlank() || clasificacionControl.trim().isNotBlank()
        }

    /**
     * Cantidad de principios adicionales que ya estaban guardados y quedan
     * protegidos cuando el producto tiene stock o historial.
     */
    val cantidadPrincipiosAdicionalesProtegidos: Int
        get() {
            if (!hasStockOrHistory) return 0
            val base = baselineSnapshot ?: return 0
            val adicionalesBase = base.principiosActivos.count { !it.principal }
            return if (adicionalesBase > 0) adicionalesBase else (base.principiosActivos.size - 1).coerceAtLeast(0)
        }

    /**
     * Indica si la concentración de un principio adicional puede editarse
     * (ficha editable, componente recién agregado o dosis original vacía).
     */
    fun puedeEditarDosisAdicional(indice: Int): Boolean {
        if (!hasStockOrHistory || fichaClinicaPorCompletar) return true
        if (indice >= cantidadPrincipiosAdicionalesProtegidos) return true
        val baseAdicionales = baselineSnapshot?.principiosActivos?.filterNot { it.principal }.orEmpty()
        return baseAdicionales.getOrNull(indice)?.concentracion.isNullOrBlank()
    }
}
