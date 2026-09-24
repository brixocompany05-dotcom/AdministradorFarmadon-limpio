package com.app.administradorfarmadon.inventario.editarproductosinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques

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
    val categoriaNombre: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val empaque: String = "",
    val cantidadContenido: String = "",
    val unidadMedida: String = "",
    val codigoBarras: String = "",
    val requiereReceta: Boolean = false,
    val esRefrigerado: Boolean = false,
    val permiteFraccionar: Boolean = false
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
    // Checklist real del guardado (mismo idioma visual que Crear): la pantalla
    // solo enciende el paso que el guardado avisa cuando de verdad ocurre.
    val faseVerificacionActual: com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion? = null,
    val fasesCompletadas: List<com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion> = emptyList(),
    // Paso exacto donde se detuvo un intento fallido (se muestra en rojo con su causa real).
    val faseFallida: com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion? = null,
    // Aviso por nombre muy parecido (typo de 2 letras) con la misma presentación:
    // no bloquea solo; la persona confirma si es un producto distinto.
    val parecidoPorConfirmar: com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    
    // Producto Original para comparación exacta de cambios
    val originalProduct: MoldeProductos? = null,
    val baselineSnapshot: ProductoFichaSnapshot? = null,

    // Datos de la Ficha Técnica (Identidad exacta de Crear Producto)
    val nombre: String = "",
    val principioActivo: String = "",
    val categoriaNombre: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val empaque: String = "",
    
    // Contenido (numérico) y Unidad de Medida (selector canónico)
    val cantidadContenido: String = "",
    val unidadMedida: String = "",
    
    val codigoBarras: String = "",
    val productoExistenteDuplicado: Pair<String, String>? = null,
    val mostrarCamaraScanner: Boolean = false,
    // Aviso honesto, no bloqueante: la categoría se parece a una existente.
    val avisoCategoriaParecida: String? = null,

    // Condiciones Sanitarias (solo para medicamentos)
    val requiereReceta: Boolean = false,
    val esRefrigerado: Boolean = false,
    val permiteFraccionar: Boolean = false,

    // Catálogos válidos canónicos abreviados
    val empaquesDisponibles: List<String> = CatalogoEmpaques.EMPAQUES_VALIDOS,
    val unidadesDisponibles: List<String> = CatalogoEmpaques.UNIDADES_MEDIDA_VALIDAS,
    val proveedoresDisponibles: List<Proveedor> = emptyList(),
    // Diccionario propio de categorías de la farmacia (autocompletado).
    val categoriasDeLaFarmacia: List<com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto> = emptyList(),

    // Candado Físico: Reflejo directo de existencias en estante, lotes o Kardex
    val tieneHistorialFisico: Boolean = false,
    val stockDocFisico: Double = 0.0
) {
    val medidaConcentracion: String
        get() = if (cantidadContenido.isBlank()) "" else if (unidadMedida.isBlank()) cantidadContenido.trim() else "${cantidadContenido.trim()} $unidadMedida".trim()

    val esMedicamento: Boolean
        get() = requiereReceta ||
                esRefrigerado ||
                principioActivo.isNotBlank()

    val hasStockOrHistory: Boolean
        get() {
            if (tieneHistorialFisico) return true
            val orig = originalProduct ?: return false
            return orig.stockDisponibleFisico > 0.0 || orig.loteInfo.lotes.isNotEmpty()
        }

    val stockActualFisico: Double
        get() = maxOf(stockDocFisico, originalProduct?.stockDisponibleFisico ?: 0.0)

    val maxPresentacionSecundaria: Int
        get() {
            val orig = originalProduct ?: return 0
            val principalId = orig.presentacionPrincipalId.ifBlank { productoId }
            return orig.presentaciones
                .filter { it.presentacionId != principalId }
                .maxOfOrNull { it.cantidad } ?: 0
        }

    val contenidoMenorQuePresentacion: Boolean
        get() {
            val cantNum = cantidadContenido.trim().replace(',', '.').toDoubleOrNull()?.toInt() ?: return false
            val maxPres = maxPresentacionSecundaria
            return maxPres > 1 && cantNum in 1 until maxPres
        }

    val envaseYUnidadCombinan: Boolean
        get() {
            if (empaque.isBlank() || unidadMedida.isBlank()) return true
            val familia = CatalogoEmpaques.detectarFamiliaFisica(empaque, unidadMedida)
            return familia.empaquesCompatibles.any { it.equals(empaque, ignoreCase = true) } &&
                    familia.unidadesCompatibles.any { it.equals(unidadMedida, ignoreCase = true) }
        }

    val camposPendientes: List<String>
        get() = buildList {
            if (nombre.trim().length < 3) add("Nombre")
            if (categoriaNombre.trim().isBlank()) add("Categoría")
            if (empaque.trim().isBlank()) add("Envase")
            if (cantidadContenido.trim().isBlank() || cantidadContenido.trim().replace(',', '.').toDoubleOrNull()?.let { it <= 0 } == true) add("Contenido")
            if (unidadMedida.trim().isBlank()) add("Unidad")
        }

    val listoParaGuardar: Boolean
        get() = isAnyFieldChanged &&
                camposPendientes.isEmpty() &&
                productoExistenteDuplicado == null &&
                fieldErrors.isEmpty() &&
                envaseYUnidadCombinan &&
                !contenidoMenorQuePresentacion

    val isAnyFieldChanged: Boolean
        get() {
            if (estadoGuardado == EstadoGuardadoEdicion.EXITO) return false
            val base = baselineSnapshot
            if (base != null) {
                return nombre.trim().lowercase() != base.nombre.trim().lowercase() ||
                        principioActivo.trim().lowercase() != base.principioActivo.trim().lowercase() ||
                        categoriaNombre.trim().lowercase() != base.categoriaNombre.trim().lowercase() ||
                        proveedorId.trim() != base.proveedorId.trim() ||
                        proveedorNombre.trim().lowercase() != base.proveedorNombre.trim().lowercase() ||
                        empaque.trim().lowercase() != base.empaque.trim().lowercase() ||
                        cantidadContenido.trim() != base.cantidadContenido.trim() ||
                        unidadMedida.trim().lowercase() != base.unidadMedida.trim().lowercase() ||
                        codigoBarras.trim() != base.codigoBarras.trim() ||
                        requiereReceta != base.requiereReceta ||
                        esRefrigerado != base.esRefrigerado ||
                        permiteFraccionar != base.permiteFraccionar
            }
            return false
        }
}
