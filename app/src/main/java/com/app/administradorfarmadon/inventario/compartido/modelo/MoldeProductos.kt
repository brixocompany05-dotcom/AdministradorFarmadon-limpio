@file:Suppress("DEPRECATION")

package com.app.administradorfarmadon.inventario.compartido.modelo

import com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote


/**
 * MoldeProductos  -  Fachada UNIFICADA con fuente única.
 * Fuente real: productoBase + precioStock + loteInfo (3 objetos).
 * Los 65 vars antiguos delegan a esos 3  -  no hay duplicación, no hay dato a medias.
 * Nuevas pantallas: usen ProductoBase / PrecioStock / LoteInfo directo.
 * Pantallas viejas: siguen usando molde.nombre etc. (delegado).
 */
data class MoldeProductos(
    var productoBase: ProductoBase = ProductoBase(),
    var precioStock: PrecioStock = PrecioStock(),
    var loteInfo: LoteInfo = LoteInfo(),
    var reposicionInfo: ReposicionInfo = ReposicionInfo()
) {
    var indice: String
        get() = productoBase.indice
        set(value) { productoBase.indice = value }

    var nombre: String
        get() = productoBase.nombre
        set(value) { productoBase.nombre = value }

    var codigo: String
        get() = productoBase.codigo
        set(value) { productoBase.codigo = value }

    var categoriaPrincipal: String
        get() = productoBase.categoriaPrincipal
        set(value) { productoBase.categoriaPrincipal = value }

    var etiquetas: List<String>
        get() = productoBase.etiquetas
        set(value) { productoBase.etiquetas = value }

    var categoriaNombre: String
        get() = productoBase.categoriaNombre
        set(value) { productoBase.categoriaNombre = value }

    var categoriasLista: List<String>
        get() = productoBase.categoriasLista
        set(value) { productoBase.categoriasLista = value }

    var empaque: String
        get() = precioStock.empaque
        set(value) { precioStock.empaque = value }

    var precioCompra: Double
        get() = precioStock.precioCompra
        set(value) { precioStock.precioCompra = value }

    var stockMinimoBase: Double
        get() = precioStock.stockMinimoBase
        set(value) { precioStock.stockMinimoBase = value }

    var unidadBase: String
        get() = precioStock.unidadBase
        set(value) { precioStock.unidadBase = value }

    var unidadVisualInventario: String
        get() = precioStock.unidadVisualInventario
        set(value) { precioStock.unidadVisualInventario = value }

    var presentacionPrincipalId: String
        get() = precioStock.presentacionPrincipalId
        set(value) { precioStock.presentacionPrincipalId = value }

    /**
     * Identidad de la presentación intermedia elegida para el conteo físico en
     * estante (`Raíz → Envase interno → Unidad base`). Vacío = sin envase
     * intermedio explícito.
     */
    var presentacionConteoId: String
        get() = precioStock.presentacionConteoId
        set(value) { precioStock.presentacionConteoId = value }

    val precioVenta: Double
        get() = presentaciones.firstOrNull { it.presentacionId == presentacionPrincipalId }?.precioventa
            ?: presentaciones.firstOrNull()?.precioventa
            ?: 0.0

    var requiereReceta: Boolean
        get() = productoBase.requiereReceta
        set(value) { productoBase.requiereReceta = value }

    /** Fabricante; parte de la identidad comercial del producto. */
    var laboratorio: String
        get() = productoBase.laboratorio
        set(value) { productoBase.laboratorio = value }

    /** Principios activos del producto; el primero es el principal. */
    var principiosActivos: List<PrincipioActivoProducto>
        get() = productoBase.principiosActivos
        set(value) { productoBase.principiosActivos = value }

    var activo: Boolean
        get() = productoBase.activo
        set(value) { productoBase.activo = value }

    var tieneCodigoBarra: Boolean
        get() = productoBase.tieneCodigoBarra
        set(value) { productoBase.tieneCodigoBarra = value }

    var slug: String
        get() = productoBase.slug
        set(value) { productoBase.slug = value }

    var concentracion: String
        get() = productoBase.concentracion
        set(value) { productoBase.concentracion = value }

    var concentracionUnidad: String
        get() = productoBase.concentracionUnidad
        set(value) { productoBase.concentracionUnidad = value }

    var contenido: String
        get() = productoBase.contenido
        set(value) { productoBase.contenido = value }

    var contenidoUnidad: String
        get() = productoBase.contenidoUnidad
        set(value) { productoBase.contenidoUnidad = value }

    var ubicacionId: String
        get() = loteInfo.ubicacionId
        set(value) { loteInfo.ubicacionId = value }

    var ubicacion: String
        get() = loteInfo.ubicacion
        set(value) { loteInfo.ubicacion = value }

    var ubicacionSecundaria: String
        get() = loteInfo.ubicacionSecundaria
        set(value) { loteInfo.ubicacionSecundaria = value }

    var proveedorBaseId: String
        get() = loteInfo.proveedorBaseId
        set(value) { loteInfo.proveedorBaseId = value }

    var proveedorBaseNombre: String
        get() = loteInfo.proveedorBaseNombre
        set(value) { loteInfo.proveedorBaseNombre = value }

    var clasificacionControl: String
        get() = loteInfo.clasificacionControl
        set(value) { loteInfo.clasificacionControl = value }

    var temperaturaAlmacenamiento: String
        get() = loteInfo.temperaturaAlmacenamiento
        set(value) { loteInfo.temperaturaAlmacenamiento = value }

    var inventarioPerfilUnidadSingular: String
        get() = precioStock.inventarioPerfilUnidadSingular
        set(value) { precioStock.inventarioPerfilUnidadSingular = value }

    var inventarioPerfilUnidadPlural: String
        get() = precioStock.inventarioPerfilUnidadPlural
        set(value) { precioStock.inventarioPerfilUnidadPlural = value }

    var inventarioPerfilContenidoPorUnidad: String
        get() = precioStock.inventarioPerfilContenidoPorUnidad
        set(value) { precioStock.inventarioPerfilContenidoPorUnidad = value }

    var inventarioPerfilUnidadContenido: String
        get() = precioStock.inventarioPerfilUnidadContenido
        set(value) { precioStock.inventarioPerfilUnidadContenido = value }

    var inventarioPerfilResumen: String
        get() = precioStock.inventarioPerfilResumen
        set(value) { precioStock.inventarioPerfilResumen = value }

    var basePorUnidad: Double
        get() = precioStock.basePorUnidad
        set(value) { precioStock.basePorUnidad = value }

    var auditCreatedByEmail: String
        get() = loteInfo.auditCreatedByEmail
        set(value) { loteInfo.auditCreatedByEmail = value }

    var auditCreatedAt: String
        get() = loteInfo.auditCreatedAt
        set(value) { loteInfo.auditCreatedAt = value }

    var auditEditedAt: String
        get() = loteInfo.auditEditedAt
        set(value) { loteInfo.auditEditedAt = value }

    var creadoPorUid: String
        get() = loteInfo.creadoPorUid
        set(value) { loteInfo.creadoPorUid = value }

    var creadoEnMillis: Long
        get() = loteInfo.creadoEnMillis
        set(value) { loteInfo.creadoEnMillis = value }

    var categoriaId: String
        get() = productoBase.categoriaId
        set(value) { productoBase.categoriaId = value }

    var sugerenciasEnvase: List<String>
        get() = productoBase.sugerenciasEnvase
        set(value) { productoBase.sugerenciasEnvase = value }

    var sugerenciasPerfil: List<String>
        get() = productoBase.sugerenciasPerfil
        set(value) { productoBase.sugerenciasPerfil = value }

    var principioActivo: String
        get() = productoBase.principioActivo
        set(value) { productoBase.principioActivo = value }

    var tipoProducto: String
        get() = productoBase.tipoProducto
        set(value) { productoBase.tipoProducto = value }

    var registroSanitario: String
        get() = productoBase.registroSanitario
        set(value) { productoBase.registroSanitario = value }

    var concentracionFarmaceutica: String
        get() = productoBase.concentracionFarmaceutica
        set(value) { productoBase.concentracionFarmaceutica = value }

    var formaFarmaceutica: String
        get() = productoBase.formaFarmaceutica
        set(value) { productoBase.formaFarmaceutica = value }

    var condicionComercial: String
        get() = productoBase.condicionComercial
        set(value) { productoBase.condicionComercial = value }

    var presentaciones: MutableList<PresentacionProducto>
        get() = precioStock.presentaciones
        set(value) { precioStock.presentaciones = value }

    /** Verdad de precio: hay al menos una presentación con precio de venta mayor a 0. */
    val tienePrecioVenta: Boolean
        get() = presentaciones.any { it.precioventa > 0.0 }

    var lotes: Map<String, LoteProducto>
        get() = loteInfo.lotes
        set(value) { loteInfo.lotes = value }

    var lotePrioritarioId: String
        get() = loteInfo.lotePrioritarioId
        set(value) { loteInfo.lotePrioritarioId = value }

    var lotePrioritarioPor: String
        get() = loteInfo.lotePrioritarioPor
        set(value) { loteInfo.lotePrioritarioPor = value }

    var lotePrioritarioPorRol: String
        get() = loteInfo.lotePrioritarioPorRol
        set(value) { loteInfo.lotePrioritarioPorRol = value }

    var fefoAutomatico: Boolean
        get() = loteInfo.fefoAutomatico
        set(value) { loteInfo.fefoAutomatico = value }

    var diasAlertaVencimiento: Int
        get() = loteInfo.diasAlertaVencimiento
        set(value) { loteInfo.diasAlertaVencimiento = value }

    var configuracionAutomatica: Boolean
        get() = loteInfo.configuracionAutomatica
        set(value) { loteInfo.configuracionAutomatica = value }

    var configuracionAutoAplicadaMs: Long
        get() = loteInfo.configuracionAutoAplicadaMs
        set(value) { loteInfo.configuracionAutoAplicadaMs = value }

    var proximaRevisionAutomaticaMs: Long
        get() = loteInfo.proximaRevisionAutomaticaMs
        set(value) { loteInfo.proximaRevisionAutomaticaMs = value }

    var demandaDiariaFisica: Double
        get() = reposicionInfo.demandaDiariaFisica
        set(value) { reposicionInfo.demandaDiariaFisica = value }

    var tiempoReposicionDias: Int
        get() = reposicionInfo.tiempoReposicionDias
        set(value) { reposicionInfo.tiempoReposicionDias = value }

    var cicloCompraDias: Int
        get() = reposicionInfo.cicloCompraDias
        set(value) { reposicionInfo.cicloCompraDias = value }

    var reposicionActualizadaMs: Long
        get() = reposicionInfo.actualizadoMs
        set(value) { reposicionInfo.actualizadoMs = value }

    var codigosSecundarios: List<String>
        get() = precioStock.codigosSecundarios
        set(value) { precioStock.codigosSecundarios = value }

    var etiquetaPendienteReimpresion: Boolean
        get() = loteInfo.etiquetaPendienteReimpresion
        set(value) { loteInfo.etiquetaPendienteReimpresion = value }

    var etiquetaPendienteDetalle: String
        get() = loteInfo.etiquetaPendienteDetalle
        set(value) { loteInfo.etiquetaPendienteDetalle = value }

    var etiquetaPendientePresentacionId: String
        get() = loteInfo.etiquetaPendientePresentacionId
        set(value) { loteInfo.etiquetaPendientePresentacionId = value }

    var etiquetaPendientePrecio: Double
        get() = loteInfo.etiquetaPendientePrecio
        set(value) { loteInfo.etiquetaPendientePrecio = value }

    var etiquetasPendientesLista: List<EtiquetaPendienteItem>
        get() = loteInfo.etiquetasPendientesLista
        set(value) { loteInfo.etiquetasPendientesLista = value }

    var etiquetasImpresasPreviamente: Boolean
        get() = loteInfo.etiquetasImpresasPreviamente
        set(value) { loteInfo.etiquetasImpresasPreviamente = value }

    var etiquetasImpresasPorPresentacion: Map<String, Int>
        get() = loteInfo.etiquetasImpresasPorPresentacion
        set(value) { loteInfo.etiquetasImpresasPorPresentacion = value }

    var permiteFraccionar: Boolean
        get() = precioStock.permiteFraccionar
        set(value) { precioStock.permiteFraccionar = value }

    // Compatibilidad: constructor con los 65 campos antiguos (88 pantallas existentes)
    constructor(
        indice: String = "",
        nombre: String = "",
        codigo: String = "",
        categoriaPrincipal: String = "",
        etiquetas: List<String> = emptyList(),
        categoriaNombre: String = "",
        categoriasLista: List<String> = emptyList(),
        empaque: String = "",
        precioCompra: Double = 0.0,
        stockMinimoBase: Double = 0.0,
        unidadBase: String = "",
        unidadVisualInventario: String = "",
        presentacionPrincipalId: String = "",
        requiereReceta: Boolean = false,
        activo: Boolean = true,
        tieneCodigoBarra: Boolean = false,
        slug: String = "",
        concentracion: String = "",
        concentracionUnidad: String = "",
        contenido: String = "",
        contenidoUnidad: String = "",
        ubicacionId: String = "",
        ubicacion: String = "",
        ubicacionSecundaria: String = "",
        proveedorBaseId: String = "",
        proveedorBaseNombre: String = "",
        clasificacionControl: String = "",
        temperaturaAlmacenamiento: String = "",
        inventarioPerfilUnidadSingular: String = "",
        inventarioPerfilUnidadPlural: String = "",
        inventarioPerfilContenidoPorUnidad: String = "",
        inventarioPerfilUnidadContenido: String = "",
        inventarioPerfilResumen: String = "",
        basePorUnidad: Double = 0.0,
        auditCreatedByEmail: String = "",
        auditCreatedAt: String = "",
        auditEditedAt: String = "",
        creadoPorUid: String = "",
        creadoEnMillis: Long = 0L,
        categoriaId: String = "",
        sugerenciasEnvase: List<String> = emptyList(),
        sugerenciasPerfil: List<String> = emptyList(),
        principioActivo: String = "",
        laboratorio: String = "",
        principiosActivos: List<PrincipioActivoProducto> = emptyList(),
        tipoProducto: String = "",
        registroSanitario: String = "",
        concentracionFarmaceutica: String = "",
        formaFarmaceutica: String = "",
        condicionComercial: String = "",
        presentaciones: MutableList<PresentacionProducto> = mutableListOf(),
        lotes: Map<String, LoteProducto> = emptyMap(),
        diasAlertaVencimiento: Int = AlertaVencimiento.DIAS_AVISO_DEFECTO,
        codigosSecundarios: List<String> = emptyList(),
        etiquetaPendienteReimpresion: Boolean = false,
        etiquetaPendienteDetalle: String = "",
        etiquetaPendientePresentacionId: String = "",
        etiquetaPendientePrecio: Double = 0.0,
        etiquetasPendientesLista: List<EtiquetaPendienteItem> = emptyList(),
        etiquetasImpresasPreviamente: Boolean = false,
        permiteFraccionar: Boolean = false
    ) : this() {
        this.indice = indice
        this.nombre = nombre
        this.codigo = codigo
        this.categoriaPrincipal = categoriaPrincipal
        this.etiquetas = etiquetas
        this.categoriaNombre = categoriaNombre
        this.categoriasLista = categoriasLista
        this.empaque = empaque
        this.precioCompra = precioCompra
        this.stockMinimoBase = stockMinimoBase
        this.unidadBase = unidadBase
        this.unidadVisualInventario = unidadVisualInventario
        this.presentacionPrincipalId = presentacionPrincipalId
        this.requiereReceta = requiereReceta
        this.activo = activo
        this.tieneCodigoBarra = tieneCodigoBarra
        this.slug = slug
        this.concentracion = concentracion
        this.concentracionUnidad = concentracionUnidad
        this.contenido = contenido
        this.contenidoUnidad = contenidoUnidad
        this.ubicacionId = ubicacionId
        this.ubicacion = ubicacion
        this.ubicacionSecundaria = ubicacionSecundaria
        this.proveedorBaseId = proveedorBaseId
        this.proveedorBaseNombre = proveedorBaseNombre
        this.clasificacionControl = clasificacionControl
        this.temperaturaAlmacenamiento = temperaturaAlmacenamiento
        this.inventarioPerfilUnidadSingular = inventarioPerfilUnidadSingular
        this.inventarioPerfilUnidadPlural = inventarioPerfilUnidadPlural
        this.inventarioPerfilContenidoPorUnidad = inventarioPerfilContenidoPorUnidad
        this.inventarioPerfilUnidadContenido = inventarioPerfilUnidadContenido
        this.inventarioPerfilResumen = inventarioPerfilResumen
        this.basePorUnidad = basePorUnidad
        this.auditCreatedByEmail = auditCreatedByEmail
        this.auditCreatedAt = auditCreatedAt
        this.auditEditedAt = auditEditedAt
        this.creadoPorUid = creadoPorUid
        this.creadoEnMillis = creadoEnMillis
        this.categoriaId = categoriaId
        this.sugerenciasEnvase = sugerenciasEnvase
        this.sugerenciasPerfil = sugerenciasPerfil
        this.principioActivo = principioActivo
        this.laboratorio = laboratorio
        this.principiosActivos = principiosActivos
        this.tipoProducto = tipoProducto
        this.registroSanitario = registroSanitario
        this.concentracionFarmaceutica = concentracionFarmaceutica
        this.formaFarmaceutica = formaFarmaceutica
        this.condicionComercial = condicionComercial
        this.presentaciones = presentaciones
        this.lotes = lotes
        this.diasAlertaVencimiento = diasAlertaVencimiento
        this.codigosSecundarios = codigosSecundarios
        this.etiquetaPendienteReimpresion = etiquetaPendienteReimpresion
        this.etiquetaPendienteDetalle = etiquetaPendienteDetalle
        this.etiquetaPendientePresentacionId = etiquetaPendientePresentacionId
        this.etiquetaPendientePrecio = etiquetaPendientePrecio
        this.etiquetasPendientesLista = etiquetasPendientesLista
        this.etiquetasImpresasPreviamente = etiquetasImpresasPreviamente
        this.permiteFraccionar = permiteFraccionar
    }

}

data class EtiquetaPendienteItem(
    var presentacionId: String = "",
    var nombre: String = "",
    var precio: Double = 0.0,
    var cantidad: Int = 1
)

data class PresentacionProducto(
    var presentacionId: String = "",
    var nombre: String = "",
    var empaque: String = "",
    var cantidad: Double = 0.0,
    var unidadMedida: String = "",
    var precioventa: Double = 0.0,
    var codigoBarras: String = "",
    /**
     * Códigos que ESTA presentación tuvo antes (etiquetas físicas ya impresas en la tienda).
     * Jamás se borran mientras el producto viva: escanear la etiqueta vieja debe seguir
     * cobrando ESTA presentación al precio actual, nunca dar "no existe" ni otra presentación.
     */
    var codigosAnteriores: List<String> = emptyList(),
    /**
     * Identidad del envase que contiene físicamente esta presentación.
     *
     * Vacío = envase raíz (el que manda el stock). Un blíster dentro de una
     * caja apunta al id de la caja; una tableta suelta se deriva como hija del
     * envase más pequeño declarado. La jerarquía se guarda para que el conteo
     * y la validación no tengan que adivinar qué contiene a qué.
     */
    var presentacionPadreId: String = "",
    /**
     * Verdadero cuando la presentación existe solo para contar el estante
     * (ej. un blíster dentro de una caja sellada) y no se vende suelta.
     * Las presentaciones de conteo no tienen precio propio ni código de
     * barras y nunca aparecen en la caja.
     */
    var esSoloConteo: Boolean = false
) {
    /** Verdadero si esta presentación puede venderse tal como está configurada. */
    val esVendible: Boolean
        get() = !esSoloConteo && precioventa > 0.0
}

/**
 * Resultado de resolución de código para mostrador de caja o inventario.
 * Si una presentación fue descontinuada/eliminada pero la etiqueta física sigue en el estante,
 * devuelve el cálculo proporcional seguro sin romper la operación.
 */
data class ResolvedProductPresentation(
    val presentacionId: String,
    val nombrePresentacion: String,
    val cantidadUnidades: Int,
    val precioVenta: Double,
    val esDescontinuada: Boolean = false
)

/**
 * Resuelve de forma infalible la presentación, cantidad y precio que corresponden a un código escaneado.
 */
fun MoldeProductos.resolverPresentacionPorCodigo(codigoEscaneado: String): ResolvedProductPresentation {
    val codLimpio = codigoEscaneado.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase()
    val presentacionesVendibles = presentaciones.filter { !it.esSoloConteo }
    val precioBaseUnitario = (presentacionesVendibles.firstOrNull { it.cantidad == 1.0 }
        ?: presentacionesVendibles.firstOrNull())?.let {
        if (it.cantidad > 0) it.precioventa / it.cantidad else it.precioventa
    } ?: 0.0
    val presPrincipal = presentacionesVendibles.maxByOrNull { it.cantidad }
        ?: presentacionesVendibles.firstOrNull()

    fun resolverFallbackDeConteo(cantidadConteo: Double): ResolvedProductPresentation {
        val equivalenteVendible = presentacionesVendibles.firstOrNull {
            kotlin.math.abs(it.cantidad - cantidadConteo) <= 0.0001
        }
        val destino = equivalenteVendible ?: presPrincipal
        return if (destino != null) {
            ResolvedProductPresentation(
                presentacionId = destino.presentacionId,
                nombrePresentacion = destino.nombre,
                cantidadUnidades = destino.cantidad.coerceAtLeast(1.0).toInt(),
                precioVenta = destino.precioventa,
                esDescontinuada = equivalenteVendible == null
            )
        } else {
            ResolvedProductPresentation(
                presentacionId = "sin_presentacion_vendible",
                nombrePresentacion = nombre.ifBlank { "Producto" },
                cantidadUnidades = 1,
                precioVenta = 0.0,
                esDescontinuada = true
            )
        }
    }

    // 1. Coincidencia directa en códigos personalizados de presentaciones vendibles
    val coincidenciaDirecta = presentacionesVendibles.firstOrNull {
        it.codigoBarras.isNotBlank() && it.codigoBarras.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase() == codLimpio
    }
    if (coincidenciaDirecta != null) {
        return ResolvedProductPresentation(
            presentacionId = coincidenciaDirecta.presentacionId,
            nombrePresentacion = coincidenciaDirecta.nombre,
            cantidadUnidades = coincidenciaDirecta.cantidad.coerceAtLeast(1.0).toInt(),
            precioVenta = coincidenciaDirecta.precioventa
        )
    }

    // 1.5 ETIQUETA VIEJA FÍSICA: solo sobre presentaciones vendibles.
    val porAlias = presentacionesVendibles.firstOrNull { pres ->
        pres.codigosAnteriores.any { it.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase() == codLimpio }
    }
    if (porAlias != null) {
        return ResolvedProductPresentation(
            presentacionId = porAlias.presentacionId,
            nombrePresentacion = porAlias.nombre,
            cantidadUnidades = porAlias.cantidad.coerceAtLeast(1.0).toInt(),
            precioVenta = porAlias.precioventa
        )
    }

    // Si la etiqueta física pertenecía a una presentación marcada «Solo conteo»,
    // jamás devolver ese ID al carrito: resolver a su equivalente vendible o a la principal.
    val coincidenciaConteo = presentaciones.firstOrNull { pres ->
        pres.esSoloConteo && (
            (pres.codigoBarras.isNotBlank() && pres.codigoBarras.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase() == codLimpio) ||
                pres.codigosAnteriores.any { it.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase() == codLimpio }
            )
    }
    if (coincidenciaConteo != null) {
        return resolverFallbackDeConteo(coincidenciaConteo.cantidad)
    }

    // 2. Extraer sufijo de fracción (-B{cant} o -U{cant}) solo sobre vendibles
    val matchFraccion = Regex("-(B|U)(\\d+)$", RegexOption.IGNORE_CASE).find(codLimpio)
    if (matchFraccion != null) {
        val cantidad = matchFraccion.groupValues[2].toIntOrNull() ?: 1

        // 2.1 Buscar si existe una presentación vendible con esa misma cantidad
        val presPorCantidad = presentacionesVendibles.firstOrNull { it.cantidad == cantidad.toDouble() }
        if (presPorCantidad != null) {
            return ResolvedProductPresentation(
                presentacionId = presPorCantidad.presentacionId,
                nombrePresentacion = presPorCantidad.nombre,
                cantidadUnidades = cantidad,
                precioVenta = presPorCantidad.precioventa
            )
        }

        // Si el sufijo corresponde a una presentación marcada solo conteo y no
        // existe vendible equivalente, nunca exponer ID ni precio fantasma si es sellado.
        val conteoPorCantidad = presentaciones.firstOrNull {
            it.esSoloConteo && kotlin.math.abs(it.cantidad - cantidad.toDouble()) <= 0.0001
        }
        if (conteoPorCantidad != null && !permiteFraccionar && presPrincipal != null) {
            return resolverFallbackDeConteo(cantidad.toDouble())
        }

        // 2.2 Fallback: La presentación fue eliminada, pero la etiqueta física tiene la cantidad
        val precioCalculado = com.app.administradorfarmadon.base_datos.MonedaHelper.redondearMoneda(precioBaseUnitario * cantidad)
        val nombreGenerico = if (cantidad == 1) "Unidad suelta" else "Fracción x $cantidad unidades"
        return ResolvedProductPresentation(
            presentacionId = "descontinuada_$cantidad",
            nombrePresentacion = nombreGenerico,
            cantidadUnidades = cantidad,
            precioVenta = precioCalculado,
            esDescontinuada = true
        )
    }

    // 3. Código base del producto (Caja o presentación vendible principal)
    return if (presPrincipal != null) {
        ResolvedProductPresentation(
            presentacionId = presPrincipal.presentacionId,
            nombrePresentacion = presPrincipal.nombre,
            cantidadUnidades = presPrincipal.cantidad.coerceAtLeast(1.0).toInt(),
            precioVenta = presPrincipal.precioventa
        )
    } else {
        ResolvedProductPresentation(
            presentacionId = "base",
            nombrePresentacion = "Unidad",
            cantidadUnidades = 1,
            precioVenta = precioBaseUnitario
        )
    }
}

// -- REGLA ÚNICA DE UNIDADES ------------------------------------------------
// lote.cantidad          = unidades FÍSICAS del producto (cajas, frascos, etc.)
// PresentacionProducto.cantidad = unidades de CONTENIDO en esa presentación (tabletas, mL, etc.)
// factorContenido        = cantidad de la presentación mayor = contenido declarado al crear el producto
//
// EJEMPLO: Panadol 180 Tab, stock 3 Cajas
//   Vender "1 Caja"    (cantidad=180) -> 180/180 = 1.0 caja  -> quedan 2 Cajas (360 Tab)
//   Vender "1 Tableta" (cantidad=1)   -> 1/180   = 0.00556 c -> quedan 2.994 Cajas (539 Tab)
//
// EL MÓDULO DE VENTAS DEBE USAR UnidadVentaHelper.stockFisicoParaVender()
// para calcular cuánto descontar del lote. Nunca descontar presentacion.cantidad directo.
// --------------------------------------------------------------------------

/**
 * Stock disponible en UNIDADES FÍSICAS (cajas, frascos).
 * Es la suma de lote.cantidad de todos los lotes vigentes, no bloqueados y no retirados.
 */
val MoldeProductos.stockDisponibleFisico: Double
    get() = lotes.values.filter {
        val estado = FechaVencimientoHelper.clasificarLote(it.vencimiento)
        !it.retiroLoteActivo && estado != EstadoVencimientoLote.VENCIDO
    }.sumOf { it.cantidad.coerceAtLeast(0.0) }

/**
 * Stock que la empresa puede vender de verdad.
 *
 * Excluye muestras, donaciones, lotes retirados y lotes vencidos. No exige costo propio:
 * un lote comercial hereda el costo de referencia del producto y sigue siendo
 * mercadería física. Para la caja, la regla estricta sigue siendo
 * [VendibilidadLote.esVendible].
 */
val MoldeProductos.stockVendible: Double
    get() = lotes.values
        .filter {
            !it.noValorizado &&
                !it.retiroLoteActivo &&
                FechaVencimientoHelper.clasificarLote(it.vencimiento) != EstadoVencimientoLote.VENCIDO
        }
        .sumOf { it.cantidad.coerceAtLeast(0.0) }

val MoldeProductos.stockPorRetirarFisico: Double
    get() = lotes.values.sumOf { lote ->
        val cant = (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
        val estado = FechaVencimientoHelper.clasificarLote(lote.vencimiento)
        if (estado == EstadoVencimientoLote.VENCIDO) cant else 0.0
    }

val MoldeProductos.stockBloqueadoFisico: Double
    get() = lotes.values.sumOf { lote ->
        val estado = FechaVencimientoHelper.clasificarLote(lote.vencimiento)
        if (estado == EstadoVencimientoLote.VENCIDO) {
            0.0
        } else if (lote.retiroLoteActivo) {
            (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
        } else {
            lote.cantidadBloqueada.coerceAtLeast(0.0)
        }
    }

/** Alias de compatibilidad  -  apunta a stockDisponibleFisico. */
val MoldeProductos.stockDisponibleUnidades: Double
    get() = stockDisponibleFisico

val MoldeProductos.stockFisicoTotalUnidades: Double
    get() = lotes.values.sumOf { (it.cantidad + it.cantidadBloqueada).coerceAtLeast(0.0) }

val MoldeProductos.stockTotalUnidades: Double
    get() = stockDisponibleFisico

/**
 * Stock disponible expresado en UNIDADES DE CONTENIDO (tabletas, mL)  -  SOLO PARA MOSTRAR.
 * Nunca usar este valor para calcular descuentos: el cálculo correcto es UnidadVentaHelper.
 */
val MoldeProductos.stockDisponibleEnContenido: Double
    get() {
        val factor = com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
            .factorContenido(contenido, presentaciones, contenidoUnidad)
        return stockDisponibleFisico * factor
    }

/**
 * Valida si hay stock suficiente para vender la presentación dada.
 * Delega directamente a UnidadVentaHelper.calcularDescuentoFEFO (Fuente Única de Verdad).
 */
fun MoldeProductos.validarDisponibilidadVenta(presentacion: PresentacionProducto): Pair<Boolean, String?> {
    val res = com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
        .calcularDescuentoFEFO(this, presentacion)
    return res.fold(
        onSuccess = { true to null },
        onFailure = { false to (it.message ?: "Stock insuficiente.") }
    )
}

/**
 * Calcula el número máximo de unidades enteras disponibles para la venta de una presentación,
 * considerando lotes vigentes con costo (FEFO) y factor de contenido (R3/Sanitaria/Negocio).
 */
fun MoldeProductos.calcularStockMaximoPresentacion(presentacionId: String): Int {
    val pres = presentaciones.firstOrNull { it.presentacionId == presentacionId }
        ?: PresentacionProducto(
            presentacionId = presentacionId,
            nombre = empaque.ifBlank { "Unidad" },
            empaque = empaque.ifBlank { "Unidad" },
            cantidad = 1.0,
            unidadMedida = unidadBase.ifBlank { "unidad" },
            precioventa = precioVenta,
            codigoBarras = codigo
        )
    val fisicoPorUnidad = com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
        .resolverFisicoPorUnidad(this, pres)
    if (fisicoPorUnidad <= 0.0) return Int.MAX_VALUE

    val stockFisicoDisponible = lotes.values
        .filter {
            com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote
                .esVendible(it, precioCompra)
        }
        .sumOf { it.cantidad.coerceAtLeast(0.0) }

    return (stockFisicoDisponible / fisicoPorUnidad).toInt().coerceAtLeast(0)
}

/**
 * Unidades FÍSICAS de inventario que consume UNA unidad de la presentación
 * (ej: caja de 100 → 1.0; tableta suelta → 0.0056). Fuente única para que el
 * mostrador y la cola offline resten en la misma unidad que el stock físico.
 * Si la presentación no existe, se asume 1 (comportamiento histórico seguro).
 */
fun MoldeProductos.fisicoPorUnidadDePresentacion(presentacionId: String): Double {
    val pres = presentaciones.firstOrNull { it.presentacionId == presentacionId }
        ?: return 1.0
    return com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
        .resolverFisicoPorUnidad(this, pres).coerceAtLeast(0.0)
}

/**
 * Variante para presentaciones resueltas por escáner que ya no existen en el
 * catálogo (`descontinuada_N`, donde N son unidades de contenido): convierte
 * ese contenido a físico con el factor vigente del producto. Si la presentación
 * vive en el catálogo, delega a [fisicoPorUnidadDePresentacion].
 */
fun MoldeProductos.fisicoPorUnidadDeResuelto(presentacionId: String, cantidadContenido: Double): Double {
    if (presentacionId.equals("MASTER", ignoreCase = true)) {
        return 1.0
    }
    if (presentaciones.any { it.presentacionId == presentacionId }) {
        return fisicoPorUnidadDePresentacion(presentacionId)
    }
    val factor = com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper.factorContenido(contenido, presentaciones, contenidoUnidad)
    val unidadProducto = contenidoUnidad.ifBlank { empaque }
    val cantUnidadProd = com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades.normalizarA(
        cantidadContenido.toDouble(),
        unidadProducto,
        unidadProducto
    )
    return com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
        .stockFisicoParaVender(cantUnidadProd, factor).coerceAtLeast(0.0)
}
