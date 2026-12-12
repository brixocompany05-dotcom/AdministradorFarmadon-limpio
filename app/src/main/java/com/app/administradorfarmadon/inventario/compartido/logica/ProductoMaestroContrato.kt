package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Contrato de identidad del producto maestro (R25).
 *
 * La cédula maestra es la única dueña de lo que el producto ES: nombre,
 * código, categoría, principio activo, laboratorio, presentaciones y receta.
 * También gobierna el precio de venta compartido. La ficha de cada sede
 * conserva stock, lotes, costo de compra, mínimo, ubicación y proveedor.
 *
 * Este objeto es puro: no toca Firebase. Sirve para recortar la identidad de
 * una ficha, aplicarla a otra, fusionar presentaciones y aplicar el precio
 * canónico sin perder stock, lotes ni costo.
 */
object ProductoMaestroContrato {

    /**
     * Campos que viajan en la cédula maestra.
     *
     * `presentaciones` se guarda sin `precioventa`: el precio compartido vive
     * aparte en `preciosPresentaciones` de la cédula.
     */
    val LLAVES_IDENTIDAD: List<String> = listOf(
        "nombre",
        "slug",
        "codigo",
        "codigoBarras",
        "tieneCodigoBarra",
        "codigosSecundarios",
        "categoriaId",
        "categoriaNombre",
        "categoriaPrincipal",
        "categoriasLista",
        "etiquetas",
        "principioActivo",
        "principiosActivos",
        "laboratorio",
        "tipoProducto",
        "registroSanitario",
        "concentracion",
        "concentracionUnidad",
        "concentracionFarmaceutica",
        "formaFarmaceutica",
        "empaque",
        "contenido",
        "contenidoUnidad",
        "medidaConcentracion",
        "unidadVisualInventario",
        "permiteFraccionar",
        "requiereReceta",
        "esRefrigerado",
        "temperaturaAlmacenamiento",
        "clasificacionControl",
        "condicionComercial",
        "sugerenciasEnvase",
        "sugerenciasPerfil",
        "identidadClave",
        "identidadFuzzy",
        "presentacionPrincipalId",
        "presentacionConteoId",
        "presentaciones"
    )

    /** Campos de presentación que pertenecen a la identidad, no al precio. */
    private val LLAVES_PRESENTACION: List<String> = listOf(
        "presentacionId",
        "nombre",
        "empaque",
        "cantidad",
        "unidadMedida",
        "codigoBarras",
        "presentacionPadreId",
        "esSoloConteo"
    )

    /**
     * Recorta la identidad compartida de una ficha completa.
     *
     * @param ficha Mapa real de una ficha de inventario o de la cédula.
     * @return Solo los campos de [LLAVES_IDENTIDAD], con presentaciones sin precio.
     */
    fun identidadDesdeFicha(ficha: Map<String, Any?>): Map<String, Any> {
        val identidad = linkedMapOf<String, Any>()
        for (llave in LLAVES_IDENTIDAD) {
            if (llave == "presentaciones") {
                val presentaciones = presentacionesIdentidad(ficha[llave])
                if (presentaciones.isNotEmpty()) identidad[llave] = presentaciones
            } else {
                ficha[llave]?.let { identidad[llave] = it }
            }
        }
        return identidad
    }

    /**
     * Aplica la identidad maestra sobre una ficha de sede sin tocar su stock.
     *
     * Las presentaciones se fusionan por `presentacionId`: la identidad viene
     * de la cédula y el `precioventa` actual se conserva en esta función. El
     * precio compartido se aplica después con [aplicarPrecios].
     *
     * @param ficha Ficha completa de la sede.
     * @param identidad Identidad canónica de la cédula maestra.
     * @return Copia de la ficha con la identidad actualizada.
     */
    fun aplicarIdentidad(
        ficha: Map<String, Any?>,
        identidad: Map<String, Any>
    ): Map<String, Any> {
        val resultado = ficha.toMutableMap()
        for ((llave, valor) in identidad) {
            if (llave == "presentaciones") {
                resultado[llave] = fusionarPresentaciones(ficha[llave], valor)
            } else {
                resultado[llave] = valor
            }
        }
        return resultado.filterValues { it != null }.mapValues { it.value as Any }
    }

    /**
     * Convierte las presentaciones reales en su parte de identidad.
     *
     * @param crudo Lista de mapas tal como vive en Firestore.
     * @return Presentaciones sin `precioventa`.
     */
    fun presentacionesIdentidad(crudo: Any?): List<Map<String, Any>> {
        val lista = crudo as? List<*> ?: return emptyList()
        return lista.mapNotNull { item ->
            val mapa = item as? Map<*, *> ?: return@mapNotNull null
            val limpio = linkedMapOf<String, Any>()
            for (llave in LLAVES_PRESENTACION) {
                mapa[llave]?.let { limpio[llave] = it }
            }
            if (limpio["presentacionId"].toString().isBlank()) null else limpio
        }
    }

    /**
     * Fusiona las presentaciones de la sede con las de la cédula.
     *
     * Esta función conserva el `precioventa` actual de cada presentación y
     * agrega las nuevas con precio 0. Para aplicar el precio compartido de la
     * cédula, usa [fusionarPresentacionesConPrecios]. Nunca borra una
     * presentación con historia: si la cédula ya no la lista, la ficha local la
     * conserva.
     *
     * @param crudoSede Presentaciones actuales de la ficha de sede.
     * @param crudoMaestro Presentaciones de la cédula maestra.
     * @return Lista fusionada, lista para guardar en la ficha de sede.
     */
    fun fusionarPresentaciones(
        crudoSede: Any?,
        crudoMaestro: Any?
    ): List<Map<String, Any>> {
        val sede = (crudoSede as? List<*>)
            ?.mapNotNull { it as? Map<*, *> }
            ?.mapNotNull { mapa ->
                val limpio = linkedMapOf<String, Any>()
                for ((llave, valor) in mapa) {
                    val nombre = llave?.toString() ?: continue
                    if (valor != null) limpio[nombre] = valor
                }
                limpio.takeIf { it["presentacionId"].toString().isNotBlank() }
            }
            .orEmpty()
        val maestro = presentacionesIdentidad(crudoMaestro)
        val maestroPorId = maestro.associateBy { it["presentacionId"].toString() }

        val resultado: MutableList<Map<String, Any>> = sede.map { presentacion ->
            val id = presentacion["presentacionId"].toString()
            val identidad = maestroPorId[id] ?: return@map presentacion
            val fusionada = presentacion.toMutableMap()
            identidad.forEach { (llave, valor) -> fusionada[llave] = valor }
            fusionada.toMap()
        }.toMutableList()

        for (presentacion in maestro) {
            val id = presentacion["presentacionId"].toString()
            if (resultado.none { it["presentacionId"].toString() == id }) {
                resultado += HashMap(presentacion).apply { put("precioventa", 0.0) }
            }
        }
        return resultado
    }

    /**
     * Precios de venta por presentación, tal como viven en la ficha de sede.
     *
     * La cédula guarda este mapa para que un producto heredado tenga el mismo
     * precio en todas las sedes. El stock y el costo no entran aquí.
     *
     * @param ficha Ficha completa de una sede.
     * @return Mapa `presentacionId -> precioventa`.
     */
    fun preciosDesdeFicha(ficha: Map<String, Any?>): Map<String, Double> {
        val salida = linkedMapOf<String, Double>()
        val presentaciones = ficha["presentaciones"] as? List<*> ?: emptyList<Any>()
        for (item in presentaciones) {
            val mapa = item as? Map<*, *> ?: continue
            val id = mapa["presentacionId"]?.toString()?.trim().orEmpty()
            if (id.isBlank()) continue
            val precio = (mapa["precioventa"] as? Number)?.toDouble() ?: 0.0
            salida[id] = precio.coerceAtLeast(0.0)
        }
        if (salida.isEmpty()) {
            val principal = ficha["presentacionPrincipalId"]?.toString()?.trim().orEmpty()
            val precio = (ficha["precioVenta"] as? Number)?.toDouble() ?: 0.0
            if (principal.isNotBlank()) salida[principal] = precio.coerceAtLeast(0.0)
        }
        return salida
    }

    /**
     * Precio de la presentación principal dentro de un mapa de precios.
     *
     * @param ficha Ficha que dice cuál es la presentación principal.
     * @param precios Mapa `presentacionId -> precioventa`.
     * @return Precio principal, o el primero disponible, o 0.
     */
    fun precioPrincipal(ficha: Map<String, Any?>, precios: Map<String, Double>): Double {
        val id = ficha["presentacionPrincipalId"]?.toString()?.trim().orEmpty()
        return precios[id] ?: precios.values.firstOrNull() ?: 0.0
    }

    /**
     * Aplica los precios canónicos de la cédula a una ficha de sede.
     *
     * Cambia el `precioventa` de cada presentación y el `precioVenta` raíz que
     * cobra la caja. No toca stock, lotes, costo, mínimo, ubicación ni proveedor.
     *
     * @param ficha Ficha de sede.
     * @param precios Mapa `presentacionId -> precioventa`.
     * @param principalId Presentación principal; si viene vacía se lee de la ficha.
     * @return Copia de la ficha con los precios compartidos.
     */
    fun aplicarPrecios(
        ficha: Map<String, Any?>,
        precios: Map<String, Double>,
        principalId: String = ""
    ): Map<String, Any> {
        val resultado = ficha.toMutableMap()
        val presentaciones = (ficha["presentaciones"] as? List<*>)?.map { item ->
            val mapa = (item as? Map<*, *>)?.let { crudo ->
                val limpio = linkedMapOf<String, Any>()
                for ((llave, valor) in crudo) {
                    val nombre = llave?.toString() ?: continue
                    if (valor != null) limpio[nombre] = valor
                }
                limpio
            } ?: return@map item
            val id = mapa["presentacionId"]?.toString()?.trim().orEmpty()
            val precio = precios[id]
            if (precio != null) mapa["precioventa"] = precio
            mapa
        }
        if (presentaciones != null) resultado["presentaciones"] = presentaciones

        val idPrincipal = principalId.ifBlank {
            ficha["presentacionPrincipalId"]?.toString()?.trim().orEmpty()
        }
        val precioPrincipal = precios[idPrincipal]
            ?: precios.values.firstOrNull()
            ?: (ficha["precioVenta"] as? Number)?.toDouble()
            ?: 0.0
        resultado["precioVenta"] = precioPrincipal
        return resultado.filterValues { it != null }.mapValues { it.value as Any }
    }

    /**
     * Fusiona presentaciones y aplica el precio canónico de la cédula.
     *
     * La identidad viene de la cédula; el precio también. Las presentaciones
     * locales que ya no están en la cédula se conservan para no borrar historia.
     *
     * @param crudoSede Presentaciones actuales de la sede.
     * @param crudoMaestro Presentaciones de la cédula.
     * @param precios Mapa `presentacionId -> precioventa` de la cédula.
     * @return Presentaciones fusionadas con el precio compartido.
     */
    fun fusionarPresentacionesConPrecios(
        crudoSede: Any?,
        crudoMaestro: Any?,
        precios: Map<String, Double>
    ): List<Map<String, Any>> {
        return fusionarPresentaciones(crudoSede, crudoMaestro).map { presentacion ->
            val id = presentacion["presentacionId"].toString()
            val precio = precios[id]
            if (precio != null) presentacion + ("precioventa" to precio) else presentacion
        }
    }

    /**
     * Clave de identidad canónica de una ficha.
     *
     * La ficha real ya la guarda al nacer o editarse. El respaldo solo existe
     * para fichas viejas que no la tuvieran.
     *
     * @param ficha Ficha de inventario o cédula.
     * @return Clave estable para el candado de identidad de la farmacia.
     */
    fun claveIdentidad(ficha: Map<String, Any?>): String {
        val guardada = ficha["identidadClave"]?.toString()?.trim().orEmpty()
        if (guardada.isNotBlank()) return guardada
        return listOf(
            ficha["nombre"],
            ficha["laboratorio"],
            ficha["empaque"],
            ficha["contenido"],
            ficha["contenidoUnidad"]
        ).joinToString("|") { it?.toString()?.trim()?.lowercase().orEmpty() }
    }

    /**
     * Código de barras principal de una ficha, ya limpio.
     *
     * @param ficha Ficha real.
     * @return Código principal o cadena vacía.
     */
    fun codigoPrincipal(ficha: Map<String, Any?>): String =
        CodigoBarraHelper.limpiar(ficha["codigoBarras"]?.toString().orEmpty())

    /**
     * Códigos secundarios de una ficha, sin vacíos ni repetidos.
     *
     * @param ficha Ficha real.
     * @return Lista de códigos alternativos.
     */
    fun codigosSecundarios(ficha: Map<String, Any?>): List<String> =
        (ficha["codigosSecundarios"] as? List<*>)
            ?.mapNotNull { it?.toString()?.let(CodigoBarraHelper::limpiar) }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            .orEmpty()
}
