package com.app.administradorfarmadon.inventario.crearproductogeneral.datos

import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Resultado de la búsqueda de una ficha técnica en otras sedes del mismo negocio.
 */
sealed class ResultadoBusquedaOtraSede {
    data class Encontrada(val ficha: FichaHeredable) : ResultadoBusquedaOtraSede()
    data object NoExiste : ResultadoBusquedaOtraSede()
    data class Fallo(val causa: String) : ResultadoBusquedaOtraSede()
}

/**
 * Envase de nacimiento de un producto, tal como lo guarda una ficha real.
 *
 * Es un dato leído del inventario, nunca inventado: si la ficha no guarda su
 * envase o su contenido, aquí llega vacío.
 *
 * @param empaque Envase (ej: "Caja").
 * @param cantidad Contenido por envase en la unidad que escribió la persona
 *                 (ej: 100.0 para una caja, 1.5 para una botella).
 * @param unidadMedida Unidad de ese contenido (ej: "Tab", "L").
 */
data class PresentacionHeredada(
    val empaque: String = "",
    val cantidad: Double = 0.0,
    val unidadMedida: String = ""
) {
    /** Texto corto y legible para la persona (ej: "Caja · 100 Tab"). */
    val detalle: String
        get() = listOf(empaque.trim(), contenidoTexto)
            .filter { it.isNotBlank() }
            .joinToString(" · ")

    /**
     * Contenido sin la unidad, sin decimales inventados ("100", "1.5").
     *
     * Dueño único de ese formato: lo usan la descripción visible y el campo del
     * formulario, para que la ficha heredada se lea y se guarde igual.
     */
    val cantidadTexto: String
        get() = when {
            cantidad <= 0.0 -> ""
            cantidad % 1.0 == 0.0 -> cantidad.toLong().toString()
            else -> java.math.BigDecimal.valueOf(cantidad).stripTrailingZeros().toPlainString()
        }

    /** Contenido con su unidad (ej: "100 Tab"). */
    private val contenidoTexto: String
        get() = listOf(cantidadTexto, unidadMedida.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
}

/**
 * Ficha que YA existe en otra sede del mismo negocio (R25).
 *
 * Cuando el dueño abre una sucursal nueva o recibe un medicamento comercial
 * que ya vende en otra sede, no tiene por qué teclear otra vez el nombre, la
 * concentración, la categoría, el envase y las presentaciones. Esta es la
 * ficha real de la otra sede, lista para heredarse en un toque.
 *
 * Reglas que protege:
 * - Es la MISMA farmacia (`clienteId`): jamás cruza negocios (R1).
 * - Solo aporta datos de identidad comercial: no trae stock, lotes, precios
 *   ni movimientos de la otra sede. La ficha nueva nace con stock en 0.
 * - Nunca se aplica sola: la persona decide.
 * - El envase es el de la RAÍZ del documento, no una presentación de venta:
 *   una caja de 100 no nace como blíster de 10.
 *
 * @param productoId Documento del producto en la otra sede (trazabilidad).
 * @param sucursalId Sede donde se encontró.
 * @param sucursalNombre Nombre legible de esa sede.
 * @param nombre Nombre del producto.
 * @param principioActivo Principio activo, si la ficha lo guarda.
 * @param laboratorio Fabricante de la ficha, si lo guarda.
 * @param categoriaNombre Categoría del diccionario de la farmacia.
 * @param empaque Envase de la ficha (raíz del documento).
 * @param contenido Contenido de la ficha tal como lo escribió la persona
 *                  (ej: "100", "1.5").
 * @param contenidoUnidad Unidad de ese contenido (ej: "Tab", "L").
 * @param requiereReceta Si exige receta.
 * @param esRefrigerado Si exige cadena de frío.
 * @param clasificacionControl Clasificación sanitaria (antibiótico, controlado…).
 * @param presentacionRespaldo Presentación de nacimiento de una ficha antigua
 *                             que no guardó el envase en la raíz. Solo se usa
 *                             como respaldo; nunca manda sobre los campos
 *                             canónicos ni permite elegir un envase fraccionado.
 */
data class FichaHeredable(
    val productoId: String = "",
    val sucursalId: String = "",
    val sucursalNombre: String = "",
    val nombre: String = "",
    val principioActivo: String = "",
    val laboratorio: String = "",
    val principiosActivos: List<com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto> = emptyList(),
    val categoriaNombre: String = "",
    val empaque: String = "",
    val contenido: String = "",
    val contenidoUnidad: String = "",
    val requiereReceta: Boolean = false,
    val esRefrigerado: Boolean = false,
    val clasificacionControl: String = "VENTA_LIBRE",
    val formaFarmaceutica: String = "",
    val registroSanitario: String = "",
    val condicionComercial: String = "",
    val concentracionFarmaceutica: String = "",
    val presentacionRespaldo: PresentacionHeredada? = null,
    /** Precio de venta con el que la ficha se vende hoy (0 = sin precio fijado). */
    val precioVenta: Double = 0.0,
    /** Proveedor habitual de la ficha de origen, si lo tiene. */
    val proveedorId: String = "",
    val proveedorNombre: String = ""
) {
    /**
     * Envase canónico con el que nace la ficha en esta sede.
     *
     * Sale SIEMPRE de la raíz del documento (`empaque`, `contenido`,
     * `contenidoUnidad`): es lo que la persona escribió al crear el producto y
     * lo que forma su identidad. Las presentaciones de venta (blíster, unidad
     * suelta) viven convertidas a la unidad base y jamás son el envase matriz.
     *
     * Solo si una ficha antigua no guardó esa pareja en la raíz se usa su
     * presentación de nacimiento como respaldo, para no perder el envase.
     */
    val envaseCanonico: PresentacionHeredada
        get() {
            val raiz = PresentacionHeredada(
                empaque = empaque.trim(),
                cantidad = contenido.trim().replace(',', '.').toDoubleOrNull() ?: 0.0,
                unidadMedida = contenidoUnidad.trim()
            )
            val completa = raiz.empaque.isNotBlank() &&
                raiz.cantidad > 0.0 &&
                raiz.unidadMedida.isNotBlank()
            // El respaldo solo vale si es un envase usable: una presentación
            // inventada por el lector (sin unidad real) no debe llenar la ficha
            // con un contenido que nadie escribió (R11).
            val respaldo = presentacionRespaldo?.takeIf {
                it.cantidad > 0.0 && CatalogoEmpaques.normalizarUnidad(it.unidadMedida).isNotBlank()
            }
            return if (completa) raiz else respaldo ?: raiz
        }

    companion object {
        /**
         * Construye la ficha heredable desde el documento real de otra sede.
         *
         * Usa el lector canónico del inventario ([MoldeProductos]) para no
         * inventar un segundo criterio de lectura: lo que la app entiende por
         * "producto" es exactamente lo que se hereda.
         *
         * @param producto Ficha leída del inventario de la otra sede.
         * @param sucursalId Sede donde vive esa ficha.
         * @param sucursalNombre Nombre legible de esa sede.
         * @return Ficha lista para mostrar y heredar.
         */
        fun desde(
            producto: MoldeProductos,
            sucursalId: String,
            sucursalNombre: String
        ): FichaHeredable {
            // Respaldo honesto para fichas nacidas antes del contrato de raíz:
            // su primera presentación es la de nacimiento. No se ofrecen las
            // demás (blíster, unidad suelta) porque no son el envase del código.
            val respaldo = producto.presentaciones.firstOrNull()?.let { pres ->
                PresentacionHeredada(
                    empaque = pres.empaque.ifBlank { producto.empaque }.trim(),
                    cantidad = pres.cantidad,
                    unidadMedida = pres.unidadMedida.trim()
                )
            }
            return FichaHeredable(
                productoId = producto.indice,
                sucursalId = sucursalId,
                sucursalNombre = sucursalNombre,
                nombre = producto.nombre.trim(),
                principioActivo = producto.principioActivo.trim(),
                laboratorio = producto.laboratorio.trim(),
                principiosActivos = producto.principiosActivos,
                categoriaNombre = producto.categoriaNombre.trim(),
                empaque = producto.empaque.trim(),
                contenido = producto.contenido.trim(),
                contenidoUnidad = producto.contenidoUnidad.trim(),
                requiereReceta = producto.requiereReceta,
                esRefrigerado = producto.temperaturaAlmacenamiento.contains("REFRIG", ignoreCase = true),
                clasificacionControl = producto.clasificacionControl.trim(),
                formaFarmaceutica = producto.formaFarmaceutica.trim(),
                registroSanitario = producto.registroSanitario.trim(),
                condicionComercial = producto.condicionComercial.trim(),
                concentracionFarmaceutica = producto.concentracionFarmaceutica.trim(),
                presentacionRespaldo = respaldo?.takeIf { it.detalle.isNotBlank() },
                precioVenta = producto.precioVenta,
                proveedorId = producto.proveedorBaseId.trim(),
                proveedorNombre = producto.proveedorBaseNombre.trim()
            )
        }
    }
}
