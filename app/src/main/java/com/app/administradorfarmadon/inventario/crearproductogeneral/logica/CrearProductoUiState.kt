package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques

/**
 * Estados del ciclo de vida de guardado en el panel derecho (40%).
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
    val nombre: String = "",
    val nombreSugeridoCorregido: String = "", // Sugerencia ortográfica estricta devuelta por IA
    val principioActivo: String = "",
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
    val clasificacionControl: String = "VENTA_LIBRE",
    
    // Control de flujo progresivo y cámara
    val clasificandoIa: Boolean = false,
    val sugerenciaIaAplicada: Boolean = false,
    val mensajeErrorIa: String? = null,
    // Campos que rellenó la IA (se pintan con brillo; al editarlos a mano vuelven a normal).
    val camposRellenadosIa: Set<String> = emptySet(),
    val usuarioModificoManualmente: Boolean = false,
    val mostrarCamaraScanner: Boolean = false,
    val productoExistenteDuplicado: Pair<String, String>? = null, // (productoId, nombreProducto) si el código ya existe
    // Aviso honesto, no bloqueante: la categoría se parece a una existente.
    // Se resuelve corrigiendo el campo o tocando Guardar otra vez (segundo intento = crear).
    val avisoCategoriaParecida: String? = null,    
    // Ciclo de guardado en el panel derecho (40%)
    val estadoGuardado: EstadoGuardadoProducto = EstadoGuardadoProducto.IDLE,
    val productoGuardadoNombre: String = "",
    val productoGuardadoId: String? = null,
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
    
    // Catálogos canónicos
    val empaquesDisponibles: List<String> = CatalogoEmpaques.EMPAQUES_VALIDOS,
    val unidadesDisponibles: List<String> = CatalogoEmpaques.UNIDADES_MEDIDA_VALIDAS,
    val proveedoresDisponibles: List<Proveedor> = emptyList(),
    // Diccionario propio de categorías de la farmacia (autocompletado, R12: vacío honesto si no hay).
    val categoriasDeLaFarmacia: List<com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto> = emptyList()
) {
    /**
     * Medida combinada para la base de datos (ej: "500 mg", "1.5 Litros").
     */
    val medidaConcentracion: String
        get() {
            if (cantidadContenido.isBlank()) return ""
            return if (unidadMedida.isBlank()) cantidadContenido.trim() else "${cantidadContenido.trim()} $unidadMedida".trim()
        }

    /**
     * Devuelve la lista de campos obligatorios que faltan por completar.
     */
    val camposPendientes: List<String>
        get() = buildList {
            if (nombre.trim().length < 3) add("Nombre")
            if (categoriaNombre.trim().isBlank()) add("Categoría")
            if (empaque.trim().isBlank()) add("Envase")
            if (cantidadContenido.trim().isBlank() || cantidadContenido.trim().replace(',', '.').toDoubleOrNull()?.let { it <= 0 } == true) add("Contenido")
            if (unidadMedida.trim().isBlank()) add("Unidad")
        }

    val envaseYUnidadCombinan: Boolean
        get() {
            if (empaque.isBlank() || unidadMedida.isBlank()) return true
            val familia = CatalogoEmpaques.detectarFamiliaFisica(empaque, unidadMedida)
            return familia.empaquesCompatibles.any { it.equals(empaque, ignoreCase = true) } &&
                    familia.unidadesCompatibles.any { it.equals(unidadMedida, ignoreCase = true) }
        }

    /**
     * Determina si la ficha está verdaderamente lista para ser guardada en base de datos.
     */
    val listoParaGuardar: Boolean
        get() = camposPendientes.isEmpty() && productoExistenteDuplicado == null && errores.isEmpty() && envaseYUnidadCombinan

    /**
     * Es medicamento solo por sus campos (receta, refrigerado o principio).
     * No existe tipo ni "general": del resto no tiene nada más.
     */
    val esMedicamento: Boolean
        get() = requiereReceta ||
                esRefrigerado ||
                principioActivo.isNotBlank()
}
