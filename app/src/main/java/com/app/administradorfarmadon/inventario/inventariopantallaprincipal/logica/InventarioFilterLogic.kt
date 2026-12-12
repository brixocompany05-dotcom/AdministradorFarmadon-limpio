package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.BusquedaTokensHelper
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper

/**
 * Lógica pura de filtrado — sin dependencias de Android/Compose.
 * Responsable de aplicar todos los filtros a una lista de productos.
 */
object InventarioFilterLogic {

    /** Vocabulario único de "receta": unión de botón y filtro (BRIXO). */
    private val CLASIF_RECETA = listOf(
        "RX", "RX_RETENCION", "RECETA_MEDICA", "CONTROLADO",
        "ANTIBIOTICO", "PSICOTROPICO", "ESTUPEFACIENTE", "ESTUPEFACIENTES"
    )

    /** Vocabulario único de "controlado": unión de botón y filtro (BRIXO). */
    private val CLASIF_CONTROLADO = listOf(
        "CONTROLADO", "RX_RETENCION", "PSICOTROPICO", "ESTUPEFACIENTE", "ESTUPEFACIENTES"
    )

    // ── Predicados únicos (Padre R25): pestaña, botones, filtros y métricas
    // miran aquí. Si una regla cambia, cambia una vez y alcanza a todos. ──

    /**
     * Dice si se vende sin receta.
     *
     * @param p Ficha a revisar.
     * @return true si es venta libre.
     */
    fun esVentaLibre(p: PharmProduct): Boolean = p.clasificacionControl == "VENTA_LIBRE"

    /**
     * Dice si exige receta (unión BRIXO: RX, retención, receta médica,
     * controlados, o marca de receta).
     *
     * @param p Ficha a revisar.
     * @return true si pide receta.
     */
    fun esReceta(p: PharmProduct): Boolean =
        p.clasificacionControl in CLASIF_RECETA || p.controlReceta

    /**
     * Dice si es controlado (unión BRIXO: controlados, retención,
     * estupefacientes).
     *
     * @param p Ficha a revisar.
     * @return true si es controlado.
     */
    fun esControlado(p: PharmProduct): Boolean = p.clasificacionControl in CLASIF_CONTROLADO

    /**
     * Dice si necesita frío.
     *
     * @param p Ficha a revisar.
     * @return true si es refrigerado.
     */
    fun esRefrigerado(p: PharmProduct): Boolean = p.requiereRefrigeracion

    /**
     * Dice si está disponible para vender.
     *
     * @param p Ficha a revisar.
     * @return true si el estado es disponible.
     */
    fun esDisponible(p: PharmProduct): Boolean = p.status == "Disponible"

    /**
     * Dice si tiene stock bajo (híbrida BRIXO: tiene algo y el estado lo
     * dice o rompió el mínimo). Sin nada, es agotado, no bajo.
     *
     * @param p Ficha a revisar.
     * @return true si hay que reponer.
     */
    fun esStockBajo(p: PharmProduct): Boolean =
        (p.stockFisico > 0.001 || p.stock > 0) &&
            (p.status == "Stock bajo" ||
                (p.minStock > 0 &&
                    (p.stockFisico < p.minStock.toDouble() - 0.001 || p.stock < p.minStock)))

    /**
     * Dice si el stock está exactamente en el mínimo (punto de reposición).
     *
     * No es "bajo": hay que reponer, pero la existencia todavía cubre el
     * umbral que la farmacia fijó. La pantalla no puede decir "por debajo".
     *
     * @param p Ficha a revisar.
     * @return true si stock y mínimo coinciden.
     */
    fun esEnElMinimo(p: PharmProduct): Boolean {
        if (p.minStock <= 0) return false
        val stock = p.stockFisico.takeIf { it > 0.001 } ?: p.stock.toDouble()
        return kotlin.math.abs(stock - p.minStock) <= 0.001
    }

    /**
     * Dice si está agotado (el estado lo dice o el cálculo da cero).
     *
     * @param p Ficha a revisar.
     * @return true si no queda nada vendible.
     */
    fun esAgotado(p: PharmProduct): Boolean =
        p.status == "Agotado" || (p.stockFisico <= 0.001 && p.stock <= 0)

    /** Dice si el producto aún no tiene precio de venta configurado (> 0). */
    fun esSinPrecio(p: PharmProduct): Boolean = p.salePrice <= 0.0

    /**
     * Dice si tiene algo en cuarentena.
     *
     * @param p Ficha a revisar.
     * @return true si hay stock bloqueado.
     */
    fun esEnCuarentena(p: PharmProduct): Boolean =
        p.status == "En cuarentena" || p.stockBloqueado > 0

    /**
     * Dice si está por vencer (sin nada que retirar y con estado o fecha
     * dentro del plazo de aviso de su ficha).
     *
     * @param p Ficha a revisar.
     * @param hoy Hora vigente en milisegundos (reloj del servidor).
     * @return true si vence dentro del plazo.
     */
    fun esPorVencer(p: PharmProduct, hoy: Long = HoraServidor.ahoraMs()): Boolean =
        !p.tieneMercaderiaPorRetirar() && (p.status == "Por vencer" ||
            (p.expiryTimestamp in hoy..(hoy + (p.diasAlertaVencimiento.coerceIn(AlertaVencimiento.DIAS_AVISO_MINIMO, AlertaVencimiento.DIAS_AVISO_MAXIMO).toLong() * 86_400_000L)) && p.expiryDate != "—"))

    /**
     * Dice si tiene mercadería vencida por retirar.
     *
     * @param p Ficha a revisar.
     * @return true si hay algo vencido con stock.
     */
    fun esVencido(p: PharmProduct): Boolean = p.tieneMercaderiaPorRetirar()

    /**
     * Categorías reales de un producto (individual o compuesta).
     *
     * Dueña única de cómo se lee la categoría de una ficha: la usan el filtro
     * y el conteo del panel, para que el número que se promises y la lista que
     * se filtran siempre sean la misma (F1).
     *
     * @param p Ficha a revisar.
     * @return Conjunto de categorías (vacío si no tiene ninguna).
     */
    fun categoriasDe(p: PharmProduct): Set<String> =
        (p.categories + p.category.split(",").map { it.trim() })
            .filter { it.isNotBlank() }
            .toSet()

    /**
     * Dice si el producto tiene lotes con existencia real (o su stock sale de ellos).
     *
     * @param p Ficha a revisar.
     * @return true si tiene lotes con mercadería.
     */
    fun esConLotes(p: PharmProduct): Boolean =
        p.lotes.any { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 } ||
            (p.lotes.isNotEmpty() && (p.stockFisico > 0.001 || p.stock > 0))

    /**
     * Dice si el producto está estrictamente por debajo de su mínimo.
     *
     * @param p Ficha a revisar.
     * @return true si la existencia no alcanza el mínimo fijado.
     */
    fun esStockBajoMinimo(p: PharmProduct): Boolean =
        p.minStock > 0 &&
            (p.stockFisico < p.minStock.toDouble() - 0.001 || p.stock < p.minStock)

    /**
     * Dice si la DEMANDA real lo va a agotar antes de poder reponer.
     *
     * Es la inteligencia de rotación de 30 días dentro de la tabla: aunque el
     * stock esté por encima del mínimo fijo, si al ritmo de venta medido quedan
     * [RotacionStockHelper.DIAS_AUTONOMIA_ALERTA] días o menos, el producto pide
     * reposición igual. Sin ventas medidas no se avisa: la autonomía no se
     * inventa. Lo agotado ya lo cuenta [esAgotado], así que aquí se exige algo
     * en el estante.
     *
     * @param p Ficha a revisar.
     * @return true si se va a agotar por demanda en pocos días.
     */
    fun esPorReponerPorDemanda(p: PharmProduct): Boolean {
        // Un producto pausado no se está vendiendo: no pide compra por demanda.
        if (!p.activo) return false
        if (p.stockFisico <= 0.001 && p.stock <= 0) return false
        val dias = p.diasAutonomia ?: return false
        return dias <= RotacionStockHelper.DIAS_AUTONOMIA_ALERTA
    }

    /**
     * Predicado único de "hay que reponer" (R25/F1).
     *
     * Lo usan la pestaña y su contador, para que el número que se promete y las
     * filas que se muestran sean siempre el mismo conjunto: sin stock, por
     * debajo del mínimo o con la demanda real comiéndoselo.
     *
     * @param p Ficha a revisar.
     * @return true si el producto pide reposición.
     */
    fun esPorReponer(p: PharmProduct): Boolean =
        esStockBajo(p) || esAgotado(p) || esEnElMinimo(p) || esPorReponerPorDemanda(p)

    fun applyFilters(
        productos: List<PharmProduct>,
        filtros: InventarioFilterState
    ): List<PharmProduct> {
        return productos
            .filterByEstadoStock(filtros.estadoStock)
            .filterByClasificacion(filtros.clasificacion)
            .filterByCategorias(filtros.categorias)
            .filterByProveedores(filtros.proveedores)
            .filterByPrecio(filtros.precioMax)
            .filterByUbicacion(filtros.ubicacion)
            .filterByOpciones(filtros)
    }

    private fun List<PharmProduct>.filterByEstadoStock(
        estados: Set<String>
    ): List<PharmProduct> {
        if (estados.isEmpty()) return this
        val hoy = HoraServidor.ahoraMs()
        return filter { producto ->
            estados.any { estado ->
                when (estado) {
                    "Disponible" -> esDisponible(producto)
                    "Stock bajo" -> esStockBajo(producto)
                    "Agotado" -> esAgotado(producto)
                    "En cuarentena" -> esEnCuarentena(producto)
                    "Por vencer" -> esPorVencer(producto, hoy)
                    "Vencido" -> esVencido(producto)
                    else -> false
                }
            }
        }
    }

    private fun List<PharmProduct>.filterByClasificacion(
        clasificaciones: Set<String>
    ): List<PharmProduct> {
        if (clasificaciones.isEmpty()) return this
        return filter { p ->
            clasificaciones.any { c ->
                when (c) {
                    "venta_libre" -> esVentaLibre(p)
                    "receta" -> esReceta(p)
                    "controlado" -> esControlado(p)
                    "refrigerado" -> esRefrigerado(p)
                    else -> false
                }
            }
        }
    }

    private fun List<PharmProduct>.filterByCategorias(
        categorias: Set<String>
    ): List<PharmProduct> {
        if (categorias.isEmpty()) return this
        return filter { product -> categoriasDe(product).any { it in categorias } }
    }

    /**
     * Proveedores reales del universo visible para el panel de filtros.
     *
     * Incluye el proveedor base de la ficha y los proveedores registrados en
     * sus lotes, porque una compra o canje puede pertenecer a otro distribuidor.
     *
     * @param productos Universo de productos de la sede.
     * @return Opciones únicas con clave normalizada y nombre legible.
     */
    fun getProveedores(productos: List<PharmProduct>): List<ProveedorFiltroInventario> {
        val nombresPorClave = linkedMapOf<String, String>()
        productos.forEach { producto ->
            val proveedores = buildList {
                add(producto.proveedor)
                producto.lotes.forEach { add(it.proveedorNombre) }
            }
            proveedores.forEach { nombre ->
                val clave = normalizarProveedor(nombre)
                if (clave.isNotBlank()) nombresPorClave.putIfAbsent(clave, nombre.trim())
            }
        }
        return nombresPorClave.map { (clave, nombre) ->
            ProveedorFiltroInventario(clave = clave, nombre = nombre)
        }.sortedBy { it.nombre.lowercase() }
    }

    /** Claves de proveedor registradas en la ficha o cualquiera de sus lotes. */
    private fun proveedoresDe(producto: PharmProduct): Set<String> = buildList {
        add(producto.proveedor)
        producto.lotes.forEach { add(it.proveedorNombre) }
    }.map(::normalizarProveedor).filter(String::isNotBlank).toSet()

    /**
     * Normaliza el nombre del proveedor para claves de filtro y búsquedas (SSOT R25).
     *
     * Descarta etiquetas internas de sistema ("sin proveedor identificado", "carga inicial", etc.)
     * para que jamás aparezcan como píldoras de filtro ni contaminen la búsqueda.
     */
    fun normalizarProveedor(nombre: String): String {
        val limpio = BusquedaTokensHelper.quitarAcentos(nombre.trim().lowercase())
        return when (limpio) {
            "sin proveedor identificado",
            "sin_proveedor_identificado",
            "sin proveedor",
            "sin_proveedor",
            "carga inicial / ajuste",
            "carga inicial",
            "carga_inicial",
            "ajuste",
            "n/a",
            "s/p",
            "no especificado" -> ""
            else -> limpio
        }
    }

    /** Dice si una ficha o alguno de sus lotes pertenece al proveedor elegido. */
    fun coincideProveedor(producto: PharmProduct, proveedorClave: String): Boolean =
        proveedorClave in proveedoresDe(producto)

    private fun List<PharmProduct>.filterByProveedores(
        proveedores: Set<String>
    ): List<PharmProduct> {
        if (proveedores.isEmpty()) return this
        return filter { producto -> proveedores.any { coincideProveedor(producto, it) } }
    }

    private fun List<PharmProduct>.filterByPrecio(
        precioMax: Float
    ): List<PharmProduct> {
        if (precioMax >= Float.MAX_VALUE) return this
        return filter { it.purchasePrice <= precioMax }
    }

    private fun List<PharmProduct>.filterByUbicacion(
        ubicacion: String
    ): List<PharmProduct> {
        if (ubicacion.isBlank()) return this
        return filter { it.ubicacion == ubicacion }
    }

     private fun List<PharmProduct>.filterByOpciones(
        filtros: InventarioFilterState
    ): List<PharmProduct> {
        var lista = this
        if (filtros.soloConLotes) {
            lista = lista.filter { esConLotes(it) }
        }
        if (filtros.requiereReceta) {
            lista = lista.filter { esReceta(it) }
        }
        if (filtros.soloRefrigerados) {
            lista = lista.filter { esRefrigerado(it) }
        }
        if (filtros.stockBajoMinimo) {
            lista = lista.filter { esStockBajoMinimo(it) }
        }
        if (filtros.soloSinPrecio) {
            lista = lista.filter { esSinPrecio(it) }
        }
        if (filtros.soloAgotados) {
            lista = lista.filter { esAgotado(it) }
        }
        return lista
    }

    // ── Helper para poblar los desplegables del panel ──

    fun getUbicaciones(productos: List<PharmProduct>): List<String> =
        productos.map { it.ubicacion }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    /**
     * Categorías reales de toda la sede para el filtro.
     *
     * Vienen del universo completo (foto + fresco), no de la página cargada:
     * una categoría existe aunque sus productos aún no estén en pantalla.
     *
     * @param productos Universo de la sede.
     * @return Categorías ordenadas.
     */
    fun getCategorias(productos: List<PharmProduct>): List<String> =
        productos.flatMap { categoriasDe(it).toList() }
            .distinct()
            .sorted()

    /**
     * Cuenta los filtros activos para la insignia (una sola dueña, R25).
     *
     * Cada filtro cuenta una sola vez desde el estado de filtros: categorías
     * y usos van incluidos en sus conjuntos (jamás se suman dos veces desde
     * copias paralelas).
     *
     * @param filtros Estado vigente de filtros.
     * @return Cantidad de filtros activos.
     */
    fun contarFiltrosActivos(filtros: InventarioFilterState): Int =
        filtros.estadoStock.size + filtros.clasificacion.size + filtros.categorias.size +
            filtros.proveedores.size +
            (if (filtros.precioMax < Float.MAX_VALUE) 1 else 0) +
            (if (filtros.ubicacion.isNotBlank()) 1 else 0) +
            (if (filtros.soloConLotes) 1 else 0) +
            (if (filtros.requiereReceta) 1 else 0) +
            (if (filtros.soloRefrigerados) 1 else 0) +
            (if (filtros.stockBajoMinimo) 1 else 0) +
            (if (filtros.soloSinPrecio) 1 else 0) +
            (if (filtros.soloAgotados) 1 else 0)

    /**
     * Dice si hay al menos un filtro aplicado (dueña única, R25).
     *
     * Es el interruptor que decide si la tabla trabaja sobre la página cargada
     * o sobre toda la sede: sin filtros manda la paginación; con filtros, la
     * verdad completa de la sede. Se deriva de [contarFiltrosActivos] para que
     * la regla de "qué cuenta como filtro" viva en un solo lugar.
     *
     * @param filtros Estado vigente de filtros.
     * @return true si la persona tiene al menos un filtro puesto.
     */
    fun hayFiltrosActivos(filtros: InventarioFilterState): Boolean =
        contarFiltrosActivos(filtros) > 0
}





