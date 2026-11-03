package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.FichaHeredable
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.PresentacionSugeridaIa
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoIaSugerencia

/**
 * Estados del ciclo de vida del guardado y su confirmación.
 */
enum class EstadoGuardadoProducto {
    IDLE,       // Ficha lista para interactuar y guardar
    GUARDANDO,  // Subiendo a la base de datos (animación de carga)
    EXITO,      // Guardado confirmado (animación de éxito + registrar otro / salir)
    ERROR       // Falla de red o servidor (animación de error + botón de reintento)
}

/**
 * Estado inmutable de la pantalla de Creación de Producto.
 * Inicia 100% limpio sin datos falsos ni valores pre-rellenados por defecto.
 */
data class CrearProductoUiState(
    val clienteId: String = "",
    val usuarioActualUid: String = "",
    /**
     * Identidad estable del borrador: el mismo formulario apunta siempre al
     * mismo documento de Firestore. Si se pierde la respuesta de un guardado y
     * la persona reintenta, el producto no se duplica.
     */
    val productoIdBorrador: String = "",
    val nombre: String = "",
    val nombreSugeridoCorregido: String = "", // Sugerencia ortográfica estricta devuelta por IA
    val principioActivo: String = "",
    /** Id del catálogo global del primer principio (vacío si es anterior a la lista). */
    val principioActivoId: String = "",
    /** Principios adicionales; el primero de la ficha es el principal. */
    val principiosActivosAdicionales: List<PrincipioActivoProducto> = emptyList(),
    /**
     * Fabricante del producto. Distingue dos marcas con el mismo genérico y la
     * misma presentación; vacío conserva la identidad anterior.
     */
    val laboratorio: String = "",
    /** Concentración farmacológica independiente del contenido físico del envase. */
    val concentracionFarmaceutica: String = "",
    val formaFarmaceutica: String = "",
    val registroSanitario: String = "",
    val codigoBarras: String = "",
    val categoriaId: String = "",
    val categoriaNombre: String = "", // 100% limpio al iniciar: la lupa la rellena, la persona la escribe.
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val empaque: String = "", // 100% limpio al iniciar
    
    // Separación clara: Cantidad y Unidad
    val cantidadContenido: String = "",
    val unidadMedida: String = "", // 100% limpio al iniciar

    val requiereReceta: Boolean = false,
    val esRefrigerado: Boolean = false,
    val permiteFraccionar: Boolean = false,
    /**
     * Condición de venta elegida por la persona o propuesta por la ayuda.
     * Vacía = todavía no se eligió: para un medicamento es un pendiente real,
     * no una venta libre silenciosa. Se guarda con la clave de [CondicionVenta].
     */
    val clasificacionControl: String = "",
    /**
     * Condición comercial elegida (COMERCIAL o GENERICO).
     * Obligatoria para medicamentos.
     */
    val condicionComercial: String = "",
    val esMedicamentoManual: Boolean = false,
    
    // Control de flujo progresivo
    val clasificandoIa: Boolean = false,
    val sugerenciaIaAplicada: Boolean = false,
    val mensajeErrorIa: String? = null,
    // Campos que rellenó la IA (se pintan con brillo; al editarlos a mano vuelven a normal).
    val camposRellenadosIa: Set<String> = emptySet(),
    val presentacionesSugeridasIa: List<PresentacionSugeridaIa> = emptyList(),
    /**
     * Propuesta completa de la ayuda. NO se aplica sola: la persona decide con
     * "Usar" (llena los campos vacíos) o "Descartar" (no cambia nada).
     */
    val sugerenciaPendienteIa: ProductoIaSugerencia? = null,
    val usuarioModificoManualmente: Boolean = false,
    /** Aviso de duplicado escondido con Atrás (el código y el bloqueo siguen). */
    val avisoDuplicadoPospuesto: Boolean = false,
    val productoExistenteDuplicado: Pair<String, String>? = null, // (productoId, nombreProducto) si el código ya existe
    /**
     * Ficha que ya existe en OTRA sede del mismo negocio, lista para heredarse
     * con un toque (R25). Nunca se aplica sola y nunca trae stock: la ficha de
     * esta sede nace en cero.
     */
    val fichaOtraSede: FichaHeredable? = null,
    /** Aviso o fallo cuando la búsqueda en otras sedes no se pudo realizar por red. */
    val mensajeErrorOtraSede: String? = null,
    // Aviso honesto, no bloqueante: la categoría se parece a una existente.
    // Se muestra como diálogo con dos salidas: corregir el campo o crear la
    // categoría nueva a propósito. Nunca se queda en un toque mudo.
    val avisoCategoriaParecida: String? = null,
    // Texto para el que ya se advirtió typo: guardarlo de nuevo es a propósito.
    // Vive en el estado y se reinicia con cada producto nuevo.
    val advertenciaCategoriaPara: String? = null,
    // Ciclo de guardado reflejado por la vista de confirmación.
    val estadoGuardado: EstadoGuardadoProducto = EstadoGuardadoProducto.IDLE,
    val productoGuardadoNombre: String = "",
    val productoGuardadoId: String? = null,
    /**
     * Presentación que nació con la ficha, en palabras de la persona
     * (ej: "Botella · 1.5 L"). El precio del éxito se pregunta sobre ELLA,
     * nunca sobre una unidad supuesta.
     */
    val presentacionGuardadaDetalle: String = "",
    /** true si el éxito corresponde a un borrador que ya se había guardado antes. */
    val productoYaExistia: Boolean = false,
    // Precio de venta que la persona puede fijar justo después del alta.
    // Vive en el estado (no en la pantalla) para sobrevivir al giro y para que
    // la UI solo dibuje: el dueño del dato es este estado.
    val precioVentaTexto: String = "",
    val guardandoPrecio: Boolean = false,
    /** true cuando el precio inicial ya quedó escrito en la ficha. */
    val precioFijado: Boolean = false,
    /** Precio real que quedó guardado (para mostrarlo, nunca para adivinarlo). */
    val precioGuardado: Double = 0.0,
    val mensajeErrorPrecio: String? = null,
    /** true si el error permite reintentar tal cual (red/sesión/permiso). */
    val errorPermiteReintentar: Boolean = true,
    val mensajeErrorGuardado: String? = null,
    val errores: Map<String, String> = emptyMap(),
    // Checklist real del guardado: la pantalla solo enciende el paso que el
    // guardado avisa en el momento exacto en que ocurre (sin teatro).
    val faseVerificacionActual: FaseVerificacion? = null,
    val fasesCompletadas: List<FaseVerificacion> = emptyList(),
    // Paso exacto donde se detuvo un intento fallido (se muestra en rojo con su causa real).
    val faseFallida: FaseVerificacion? = null,
    // Aviso por nombre muy parecido (typo de 2 letras) con la misma presentación:
    // no bloquea solo; la persona confirma si es un producto distinto.
    val parecidoPorConfirmar: com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar? = null,
    // Confirmación humana del aviso de parecido: salta el aviso una sola vez.
    // Vive en el estado (no en una variable suelta) para un solo flujo.
    val permitirParecidoPendiente: Boolean = false,
    // La persona pidió salir mientras se guardaba: al terminar sale sola.
    // Vive en el estado para sobrevivir al giro de la pantalla.
    val salidaPendienteTrasGuardado: Boolean = false,
    



    // Catálogos que llegan de internet: su estado es la única fuente de verdad
    // para saber si la lista todavía no llegó, está sincronizando o no hay acceso.
    val estadoProveedores: EstadoCatalogo<Proveedor> = EstadoCatalogo.Cargando,
    val estadoCategorias: EstadoCatalogo<CategoriaProducto> = EstadoCatalogo.Cargando,
    /** Catálogo global de principios activos: cualquier farmacia lo alimenta. */
    val estadoPrincipiosActivosGlobales: EstadoCatalogo<PrincipioActivoGlobal> = EstadoCatalogo.Cargando,
    /** Categorías globales compartidas; se suman a las locales en el selector. */
    val estadoCategoriasGlobales: EstadoCatalogo<CategoriaProducto> = EstadoCatalogo.Cargando,
    /** Catálogo global de laboratorios. */
    val estadoLaboratoriosGlobales: EstadoCatalogo<com.app.administradorfarmadon.inventario.compartido.modelo.LaboratorioGlobal> = EstadoCatalogo.Cargando,
    val creandoPrincipioActivoGlobal: Boolean = false,
    val errorPrincipioActivoGlobal: String? = null
) {
    /** Proveedores visibles: solo si la nube ya entregó una lista. */
    val proveedoresDisponibles: List<Proveedor>
        get() = (estadoProveedores as? EstadoCatalogo.Disponible)?.items.orEmpty()

    /** Categorías locales: base de la resolución transaccional del producto. */
    val categoriasDeLaFarmacia: List<CategoriaProducto>
        get() = (estadoCategorias as? EstadoCatalogo.Disponible)?.items.orEmpty()

    /** Categorías contra las que se resuelve el nombre: locales + globales. */
    val categoriasParaResolver: List<CategoriaProducto>
        get() = (estadoCategoriasParaSelector as? EstadoCatalogo.Disponible)?.items.orEmpty()

    /** Principios activos que ya existen en el catálogo global. */
    val principiosActivosGlobalesDisponibles: List<PrincipioActivoGlobal>
        get() = (estadoPrincipiosActivosGlobales as? EstadoCatalogo.Disponible)?.items.orEmpty()

    /**
     * Laboratorios del catálogo global en texto plano, con su estado honesto.
     *
     * El selector de la fila de laboratorio necesita los nombres y también
     * necesita saber si la lista sigue llegando, si la nube la confirmó vacía
     * o si le negaron el acceso: un catálogo sin permiso no puede verse como
     * "sin coincidencias" (R28).
     */
    val estadoLaboratoriosEnTexto: EstadoCatalogo<String>
        get() = when (val estado = estadoLaboratoriosGlobales) {
            is EstadoCatalogo.Disponible -> EstadoCatalogo.Disponible(
                items = estado.items.map { it.nombre }.filter { it.isNotBlank() },
                sincronizando = estado.sincronizando
            )

            is EstadoCatalogo.Cargando -> EstadoCatalogo.Cargando
            is EstadoCatalogo.SinAcceso -> EstadoCatalogo.SinAcceso(estado.mensaje)
        }

    /**
     * Categorías del panel derecho en texto plano, con su estado honesto.
     *
     * El panel necesita los nombres y también necesita saber si la lista sigue
     * llegando, si la nube la confirmó vacía o si le negaron el acceso: un
     * catálogo sin permiso no puede verse como "catálogo vacío" (R28).
     */
    val estadoCategoriasEnTexto: EstadoCatalogo<String>
        get() = when (val estado = estadoCategoriasParaSelector) {
            is EstadoCatalogo.Disponible -> EstadoCatalogo.Disponible(
                items = estado.items.map { it.nombre }.filter { it.isNotBlank() },
                sincronizando = estado.sincronizando
            )

            is EstadoCatalogo.Cargando -> EstadoCatalogo.Cargando
            is EstadoCatalogo.SinAcceso -> EstadoCatalogo.SinAcceso(estado.mensaje)
        }

    /**
     * Principios activos globales en texto plano, con su estado honesto.
     *
     * Mismo criterio que [estadoCategoriasEnTexto]: el panel derecho dice la
     * verdad del catálogo en vez de mostrar una lista vacía cuando lo que pasó
     * fue que no se pudo leer (R28).
     */
    val estadoPrincipiosActivosGlobalesEnTexto: EstadoCatalogo<String>
        get() = when (val estado = estadoPrincipiosActivosGlobales) {
            is EstadoCatalogo.Disponible -> EstadoCatalogo.Disponible(
                items = estado.items.map { it.nombre }.filter { it.isNotBlank() },
                sincronizando = estado.sincronizando
            )

            is EstadoCatalogo.Cargando -> EstadoCatalogo.Cargando
            is EstadoCatalogo.SinAcceso -> EstadoCatalogo.SinAcceso(estado.mensaje)
        }

    /**
     * Categorías para el selector: las locales de la farmacia más las globales
     * que todavía no tienen copia local. La resolución del guardado sigue
     * usando solo [categoriasDeLaFarmacia]; si la persona elige una global
     * nueva, el guardado crea su copia local y el producto queda enlazado a
     * ella, mientras la global ya alimenta a las demás farmacias.
     */
    val estadoCategoriasParaSelector: EstadoCatalogo<CategoriaProducto>
        get() {
            val locales = (estadoCategorias as? EstadoCatalogo.Disponible)?.items.orEmpty()
            val globales = (estadoCategoriasGlobales as? EstadoCatalogo.Disponible)?.items.orEmpty()
            val llavesLocales = locales.map { CatalogoEmpaques.llaveCategoria(it.nombre) }.toSet()
            val soloGlobales = globales.filter {
                CatalogoEmpaques.llaveCategoria(it.nombre) !in llavesLocales
            }
            val union = (locales + soloGlobales)
                .distinctBy { CatalogoEmpaques.llaveCategoria(it.nombre) }
            return when {
                estadoCategorias is EstadoCatalogo.Cargando &&
                    estadoCategoriasGlobales is EstadoCatalogo.Cargando -> EstadoCatalogo.Cargando

                estadoCategorias is EstadoCatalogo.SinAcceso &&
                    estadoCategoriasGlobales is EstadoCatalogo.SinAcceso -> estadoCategorias

                else -> EstadoCatalogo.Disponible(
                    items = union,
                    sincronizando = (estadoCategorias as? EstadoCatalogo.Disponible)?.sincronizando == true ||
                        (estadoCategoriasGlobales as? EstadoCatalogo.Disponible)?.sincronizando == true
                )
            }
        }
    /** Principios activos completos; el primero es el principal. */
    val principiosActivosParaGuardar: List<PrincipioActivoProducto>
        get() = buildList {
            if (principioActivo.trim().isNotBlank()) {
                add(
                    PrincipioActivoProducto(
                        principioId = principioActivoId.trim(),
                        nombre = principioActivo.trim(),
                        concentracion = CatalogoFarmaceutico.normalizarDosisTexto(concentracionFarmaceutica),
                        principal = true
                    )
                )
            }
            addAll(
                principiosActivosAdicionales.map {
                    it.copy(
                        concentracion = CatalogoFarmaceutico.normalizarDosisTexto(it.concentracion),
                        principal = false
                    )
                }
            )
        }

    /** Medida combinada para la base de datos (ej: "500 mg", "1.5 Litros"). */
    val medidaConcentracion: String
        get() {
            if (cantidadContenido.isBlank()) return ""
            return if (unidadMedida.isBlank()) cantidadContenido.trim() else "${cantidadContenido.trim()} $unidadMedida".trim()
        }

    /**
     * Fuente única de verdad (R25): el producto es un medicamento cuando tiene
     * principio activo o algún dato sanitario cargado (IA, otra sede o manual).
     * Si no tiene fórmula ni exigencia sanitaria, es un producto general sin
     * obligar a la persona a elegir el tipo a mano.
     */
    val esMedicamento: Boolean
        get() = esMedicamentoManual ||
            principioActivo.trim().isNotBlank() ||
            principiosActivosAdicionales.isNotEmpty() ||
            concentracionFarmaceutica.trim().isNotBlank() ||
            formaFarmaceutica.trim().isNotBlank() ||
            registroSanitario.trim().isNotBlank() ||
            requiereReceta ||
            esRefrigerado ||
            (clasificacionControl.isNotBlank() && !clasificacionControl.equals("VENTA_LIBRE", ignoreCase = true)) ||
            condicionComercial.isNotBlank()

    /**
     * Campos obligatorios que faltan, en el MISMO orden en que se ven en la
     * ficha: Nombre, Categoría, los datos del medicamento (solo si aplica) y
     * la Presentación.
     *
     * Ese orden es el que usa la línea "Falta: …" y el salto al primer campo,
     * para que la guía coincida con lo que el ojo encuentra al subir.
     */
    val camposPendientes: List<String>
        get() = buildList {
            if (nombre.trim().length < 3) add("Nombre")
            if (categoriaNombre.trim().isBlank()) add("Categoría")
            if (esMedicamento) {
                if (principioActivo.trim().isBlank()) add("Principio activo")
                val (valPrin, uniPrin) = CatalogoFarmaceutico.separarDosis(concentracionFarmaceutica)
                val uniPrinNorm = CatalogoFarmaceutico.normalizarUnidadConcentracion(uniPrin)
                if (concentracionFarmaceutica.trim().isBlank() ||
                    !CatalogoFarmaceutico.esDosisValida(valPrin, uniPrinNorm) ||
                    CatalogoFarmaceutico.errorFormaYConcentracion(formaFarmaceutica, uniPrinNorm) != null
                ) {
                    add("Concentración")
                }
                principiosActivosAdicionales.forEach { principio ->
                    val (valAdi, uniAdi) = CatalogoFarmaceutico.separarDosis(principio.concentracion)
                    val uniAdiNorm = CatalogoFarmaceutico.normalizarUnidadConcentracion(uniAdi)
                    if (principio.concentracion.trim().isBlank() ||
                        !CatalogoFarmaceutico.esDosisValida(valAdi, uniAdiNorm) ||
                        CatalogoFarmaceutico.errorFormaYConcentracion(formaFarmaceutica, uniAdiNorm) != null
                    ) {
                        add("Concentración de ${principio.nombre}")
                    }
                }
                if (formaFarmaceutica.trim().isBlank()) add("Forma farmacéutica")
            }
            // El laboratorio se elige justo antes de la presentación en la ficha.
            if (esMedicamento && laboratorio.trim().isBlank()) add("Laboratorio")
            if (esMedicamento && registroSanitario.trim().isBlank()) add("Registro sanitario")
            if (empaque.trim().isBlank()) add("Envase")
            if (cantidadContenido.trim().isBlank() ||
                cantidadContenido.trim().replace(',', '.').toDoubleOrNull()?.let { it <= 0 } == true ||
                GuardasCrearProducto.contenidoSuperaTope(cantidadContenido) ||
                CatalogoEmpaques.errorCantidadYUnidad(cantidadContenido, unidadMedida) != null
            ) add("Contenido")
            if (unidadMedida.trim().isBlank()) add("Unidad")
            // La condición de venta vive en "Venta y cuidados", después de la
            // presentación: por eso se revisa al final. Es obligatoria para
            // medicamentos; sin una clave reconocida el producto no debe nacer
            // como venta libre.
            if (esMedicamento && CondicionVenta.desdeClave(clasificacionControl) == null) {
                add("Condición de venta")
            }
            if (esMedicamento && condicionComercial.isBlank()) {
                add("Condición comercial")
            }
        }

    /**
     * Las opciones ofrecidas se muestran solo si siguen vacíos envase, cantidad y unidad.
     * Si la persona llena algo a mano, se esconden solas: nada la persigue.
     */
    val mostrarSugerenciasPresentacion: Boolean
        get() = presentacionesSugeridasIa.isNotEmpty() &&
            empaque.isBlank() && cantidadContenido.isBlank() && unidadMedida.isBlank()

    val envaseYUnidadCombinan: Boolean
        get() = run {
            if (!CatalogoEmpaques.combinaEnvaseYUnidad(empaque, unidadMedida)) return@run false
            if (CatalogoEmpaques.errorCantidadYUnidad(cantidadContenido, unidadMedida) != null) return@run false
            if (esMedicamento) {
                val errCoherencia = GuardasCrearProducto.erroresDeCoherencia(
                    esMedicamento = true,
                    formaFarmaceutica = formaFarmaceutica,
                    unidadMedida = unidadMedida,
                    concentracionFarmaceutica = concentracionFarmaceutica,
                    empaque = empaque
                )
                if (errCoherencia.isNotEmpty()) return@run false
            }
            true
        }

    /**
     * Unidades de concentración coherentes con la forma farmacéutica elegida.
     */
    val unidadesConcentracionDisponibles: List<String>
        get() = CatalogoFarmaceutico.obtenerUnidadesConcentracionPorForma(formaFarmaceutica)

    /**
     * Formas farmacéuticas que no contradicen el envase, la unidad de contenido ni la dosis.
     */
    val formasFarmaceuticasDisponibles: List<String>
        get() = CatalogoFarmaceutico.obtenerFormasCompatibles(
            empaque = empaque,
            unidadContenido = unidadMedida,
            concentracionFarmaceutica = concentracionFarmaceutica
        )

    /**
     * Envases que combinan con la unidad del contenido y con la forma farmacéutica.
     */
    val empaquesCompatiblesFicha: List<String>
        get() {
            val porUnidad = CatalogoEmpaques.obtenerEmpaquesPorUnidad(unidadMedida)
            return if (esMedicamento) {
                CatalogoFarmaceutico.obtenerEmpaquesPorForma(formaFarmaceutica, porUnidad)
            } else {
                porUnidad
            }
        }

    /**
     * Unidades de contenido que combinan con el envase y con la forma farmacéutica.
     */
    val unidadesContenidoCompatiblesFicha: List<String>
        get() {
            val porEmpaque = CatalogoEmpaques.obtenerUnidadesPorEmpaque(empaque)
            return if (esMedicamento) {
                CatalogoFarmaceutico.obtenerUnidadesContenidoPorForma(formaFarmaceutica, porEmpaque)
            } else {
                porEmpaque
            }
        }

    /**
     * Dice si la presentación actual puede venderse fraccionada (envase divisible y más de 1 unidad contable).
     */
    val puedeFraccionarPresentacion: Boolean
        get() = CatalogoEmpaques.permiteFraccionarPresentacion(empaque, unidadMedida, cantidadContenido)

    /**
     * Determina si la ficha está verdaderamente lista para ser guardada en base de datos.
     */
    val listoParaGuardar: Boolean
        get() = camposPendientes.isEmpty() && productoExistenteDuplicado == null && errores.isEmpty() && envaseYUnidadCombinan

    /**
     * Si hay datos sin guardar (aviso al salir).
     *
     * Mira TODOS los campos, no solo los primeros: salir con categoría,
     * envase o toggles llenos también avisa. No depende de banderas que se
     * pueden olvidar de encender.
     */
    val tieneDatosSinGuardar: Boolean
        get() = nombre.isNotBlank() || codigoBarras.isNotBlank() ||
            principioActivo.isNotBlank() || concentracionFarmaceutica.isNotBlank() ||
            principiosActivosAdicionales.isNotEmpty() ||
            formaFarmaceutica.isNotBlank() || registroSanitario.isNotBlank() ||
            laboratorio.isNotBlank() ||
            categoriaNombre.isNotBlank() ||
            proveedorNombre.isNotBlank() || empaque.isNotBlank() ||
            cantidadContenido.isNotBlank() || unidadMedida.isNotBlank() ||
            requiereReceta || esRefrigerado || permiteFraccionar ||
            clasificacionControl.isNotBlank() || condicionComercial.isNotBlank() ||
            esMedicamentoManual


    /**
     * Cuántos campos obligatorios faltan en una sección de la ficha.
     *
     * @param seccion Sección que se quiere medir.
     * @return Cantidad de pendientes de esa sección (0 = completa).
     */
    fun pendientesDe(seccion: SeccionFicha): Int =
        camposPendientes.count { SeccionFicha.deCampo(it) == seccion }

    fun limpiarEstadoGuardado(): CrearProductoUiState {
        val nuevoEstado = if (estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else estadoGuardado
        return copy(
            estadoGuardado = nuevoEstado,
            mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else mensajeErrorGuardado,
            faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else faseVerificacionActual,
            fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else fasesCompletadas,
            faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else faseFallida,
            errorPermiteReintentar = if (nuevoEstado == EstadoGuardadoProducto.IDLE) true else errorPermiteReintentar
        )
    }
}
