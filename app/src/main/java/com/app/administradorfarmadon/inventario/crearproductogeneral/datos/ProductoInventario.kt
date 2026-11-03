package com.app.administradorfarmadon.inventario.crearproductogeneral.datos

data class ProductoInventario(
    val id: String = "",
    val clienteId: String = "",
    val nombre: String = "",
    val principioActivo: String = "",
    /** Fabricante; distingue dos marcas con el mismo genérico y presentación. */
    val laboratorio: String = "",
    /** Principios activos; el primero es el principal. */
    val principiosActivos: List<com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto> = emptyList(),
    /**
     * Dosis real por unidad (valor): "500", "500/125". No es el contenido del
     * envase ("100 Tab"); esa pareja vive en [contenido] y [contenidoUnidad].
     */
    val concentracion: String = "",
    /** Unidad canónica de la dosis ("mg", "mg/5mL"). */
    val concentracionUnidad: String = "",
    val formaFarmaceutica: String = "",
    val registroSanitario: String = "",
    val codigoBarras: String = "",
    val tipoProducto: String = "MEDICAMENTO",
    val categoriaId: String = "",
    val categoriaNombre: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val empaque: String = "",
    val contenido: String = "",
    val contenidoUnidad: String = "",
    val requiereReceta: Boolean = false,
    val esRefrigerado: Boolean = false,
    val permiteFraccionar: Boolean = false,
    val clasificacionControl: String = "VENTA_LIBRE", // "VENTA_LIBRE" | "RECETA_MEDICA" | "ANTIBIOTICO" | "CONTROLADO" | "PSICOTROPICO" | "ESTUPEFACIENTE"
    /**
     * Condición comercial canónica ("COMERCIAL" | "GENERICO"). Obligatoria en
     * la construcción: sin valor por defecto, ningún llamador puede dejarla
     * caer en silencio (fue la causa de que un medicamento no pudiera nacer).
     */
    val condicionComercial: String, // "COMERCIAL" | "GENERICO"
    val estado: String = "ACTIVO",
    val creadoEn: Any? = null,
    val creadoPor: String = "",
    val actualizadoEn: Any? = null
)
