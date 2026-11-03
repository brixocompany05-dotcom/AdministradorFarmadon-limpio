package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.compras.modelo.DetalleEnCaminoOrden
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Consultas puras de Compras (capa lógica, sin Compose ni Android).
 * Todo lo que deriva listas (agrupar, filtrar, deudas, pedidos activos) vive
 * aquí con entradas explícitas, para que la pantalla lo memorice por insumo:
 * un toque al carrito NO recalcula el catálogo. Misma regla, un solo lugar.
 */

/** Valores que NO son un proveedor real (vacío honesto o nombre antiguo sin proveedor). */
fun esPlaceholderProveedor(nombre: String): Boolean =
    nombre.isBlank() || listOf(
        "N/A", "NA", "Genérico", "Generico", "GENÉRICO", "GENERICO",
        "Sin asignar", "Sin Asignar", "SIN ASIGNAR",
        "Sin Proveedor", "SIN PROVEEDOR",
        "Droguería General / Sin Asignar", "Droguería General - Sin Asignar", "DROGUERIA GENERAL",
        "Ninguno", "Por Asignar"
    ).any { it.equals(nombre.trim(), ignoreCase = true) }

/**
 * PUERTA ÚNICA PARA RESOLVER PROVEEDOR (D3):
 * 1) proveedorId == id (verdad absoluta).
 * 2) si no hay id: rucProveedor == idFiscal (segunda verdad).
 * 3) si no hay ruc: nombre SOLO si es único en la lista (count <= 1).
 *    Si hay 2 con mismo nombre, no adivinar: retornar null + aviso "hay 2 con ese nombre, elige por RUC".
 */
fun resolverProveedorConAviso(
    id: String? = null,
    ruc: String? = null,
    nombre: String? = null,
    proveedores: List<Proveedor>
): Pair<Proveedor?, String?> {
    val idLimpio = id?.trim().orEmpty()
    if (idLimpio.isNotBlank()) {
        val porId = proveedores.find { it.id.trim().isNotBlank() && it.id.trim() == idLimpio }
        if (porId != null) return Pair(porId, null)
    }

    val rucLimpio = ruc?.trim().orEmpty()
    if (rucLimpio.isNotBlank()) {
        val porRuc = proveedores.find { it.idFiscal.trim().isNotBlank() && it.idFiscal.trim().equals(rucLimpio, ignoreCase = true) }
        if (porRuc != null) return Pair(porRuc, null)
    }

    val nombreLimpio = nombre?.trim().orEmpty()
    if (nombreLimpio.isNotBlank() && !esPlaceholderProveedor(nombreLimpio)) {
        // En caso de que el valor pasado en el campo nombre contenga el id o el RUC:
        val porIdEnNombre = proveedores.find { it.id.trim().isNotBlank() && it.id.trim() == nombreLimpio }
        if (porIdEnNombre != null) return Pair(porIdEnNombre, null)
        val porRucEnNombre = proveedores.find { it.idFiscal.trim().isNotBlank() && it.idFiscal.trim().equals(nombreLimpio, ignoreCase = true) }
        if (porRucEnNombre != null) return Pair(porRucEnNombre, null)

        val coincidencias = proveedores.filter { it.nombre.trim().equals(nombreLimpio, ignoreCase = true) }
        if (coincidencias.size == 1) {
            return Pair(coincidencias.first(), null)
        } else if (coincidencias.size > 1) {
            return Pair(null, "hay 2 con ese nombre, elige por RUC")
        }
    }
    return Pair(null, null)
}

fun resolverProveedorUnico(
    id: String? = null,
    ruc: String? = null,
    nombre: String? = null,
    proveedores: List<Proveedor>
): Proveedor? = resolverProveedorConAviso(id, ruc, nombre, proveedores).first

/**
 * ¿El nombre del proveedor identifica una única ficha activa?
 * Solo entonces el borrador legado guardado por nombre pertenece sin duda a esa
 * ficha y puede absorberse/sumarse a su carrito por id. Con homónimos el legado
 * es inatribuible y no se toca (R1).
 */
fun nombreIdentificaUnicamenteA(
    idFicha: String,
    nombre: String,
    proveedores: List<Proveedor>
): Boolean {
    if (idFicha.isBlank() || nombre.isBlank()) return false
    return resolverProveedorUnico(id = null, ruc = null, nombre = nombre, proveedores = proveedores)?.id == idFicha
}

/**
 * PIEZA 1: Una sola verdad para la pertenencia y resolución de proveedores.
 * La llave que manda en la base de datos es proveedorId.
 * Fallback honesto: si el producto no tiene proveedorId registrado (producto legado),
 * se busca correspondencia por RUC o Nombre único, ignorando placeholders.
 */
fun proveedorDeProducto(p: PharmProduct, proveedores: List<Proveedor>): Proveedor? {
    val id = p.proveedorId.trim()
    if (id.isNotBlank()) {
        return proveedores.find { it.id == id }
    }
    val texto = p.proveedor.trim()
    if (texto.isBlank() || esPlaceholderProveedor(texto)) return null

    return resolverProveedorUnico(
        id = null,
        ruc = texto.takeIf { it.all { ch -> ch.isDigit() } },
        nombre = texto,
        proveedores = proveedores
    )
}

fun perteneceAProveedor(
    p: PharmProduct,
    proveedor: Proveedor,
    todosLosProveedores: List<Proveedor> = emptyList()
): Boolean {
    val id = p.proveedorId.trim()
    if (id.isNotBlank()) {
        return id == proveedor.id.trim()
    }
    // Fallback legado solo si no tiene ID asignado:
    val texto = p.proveedor.trim()
    if (texto.isBlank() || esPlaceholderProveedor(texto)) return false

    // 2. Coincidencia por RUC
    val rucProv = proveedor.idFiscal.trim()
    if (rucProv.isNotBlank() && texto.equals(rucProv, ignoreCase = true)) return true

    // 3. Coincidencia por nombre SOLO SI es único
    val nombreProv = proveedor.nombre.trim()
    if (nombreProv.isNotBlank() && texto.equals(nombreProv, ignoreCase = true)) {
        if (todosLosProveedores.isNotEmpty()) {
            val coincidencias = todosLosProveedores.count { it.nombre.trim().equals(nombreProv, ignoreCase = true) }
            if (coincidencias > 1) return false
        }
        return true
    }
    return false
}

/** Alias para compatibilidad */
fun productoPerteneceAProveedor(p: PharmProduct, prov: Proveedor): Boolean =
    perteneceAProveedor(p, prov)

fun estaSinProveedor(p: PharmProduct, proveedores: List<Proveedor>): Boolean =
    proveedorDeProducto(p, proveedores) == null

fun resolverProveedorProducto(p: PharmProduct, proveedores: List<Proveedor>): String =
    proveedorDeProducto(p, proveedores)?.nombre ?: "Sin Proveedor"

// ── DEUDA CONTABLE VINCULADA POR PROVEEDOR (las anuladas deben 0 por construcción) ──
fun facturaPerteneceAProveedor(
    factura: FacturaCompra,
    proveedor: Proveedor,
    todosLosProveedores: List<Proveedor> = emptyList()
): Boolean {
    // 1. Si la factura tiene proveedorId -> coincide SOLO si factura.proveedorId == prov.id
    if (factura.proveedorId.isNotBlank()) {
        return factura.proveedorId.trim() == proveedor.id.trim()
    }
    // 2. Si no tiene proveedorId pero tiene RUC -> coincide SOLO si factura.rucProveedor == prov.idFiscal
    if (factura.rucProveedor.isNotBlank()) {
        return proveedor.idFiscal.isNotBlank() && factura.rucProveedor.trim() == proveedor.idFiscal.trim()
    }
    // 3. Si no tiene ni proveedorId ni RUC -> coincide por nombre SOLO SI no hay 2 proveedores con ese nombre en la base
    val factNom = factura.proveedorNombre.trim()
    val provNom = proveedor.nombre.trim()
    if (factNom.isNotBlank() && provNom.isNotBlank() && factNom.equals(provNom, ignoreCase = true)) {
        if (todosLosProveedores.isNotEmpty()) {
            val coincidencias = todosLosProveedores.count { it.nombre.trim().equals(factNom, ignoreCase = true) }
            if (coincidencias > 1) {
                // Hay ambigüedad (2 o más proveedores con el mismo nombre y la factura no tiene ID ni RUC):
                // No atribuir la deuda a ninguno hasta que el usuario la vincule.
                return false
            }
        }
        return true
    }
    return false
}

fun deudaPendienteProveedor(
    facturas: List<FacturaCompra>,
    proveedor: Proveedor,
    todosLosProveedores: List<Proveedor> = emptyList()
): Double {
    return facturas
        .filter { facturaPerteneceAProveedor(it, proveedor, todosLosProveedores) && !it.esAnulada && !it.esTotalmentePagada }
        .sumOf { it.saldoPendienteReal }
}

fun facturasPendientesCountProveedor(
    facturas: List<FacturaCompra>,
    proveedor: Proveedor,
    todosLosProveedores: List<Proveedor> = emptyList()
): Int {
    return facturas
        .count { facturaPerteneceAProveedor(it, proveedor, todosLosProveedores) && !it.esAnulada && !it.esTotalmentePagada }
}

fun facturasPagadasCountProveedor(
    facturas: List<FacturaCompra>,
    proveedor: Proveedor,
    todosLosProveedores: List<Proveedor> = emptyList()
): Int {
    return facturas
        .count { facturaPerteneceAProveedor(it, proveedor, todosLosProveedores) && !it.esAnulada && it.esTotalmentePagada }
}

// ── PRODUCTOS AGRUPADOS POR PROVEEDOR COMERCIAL ──
fun agruparProductosPorProveedor(
    todosLosProductos: List<PharmProduct>,
    proveedores: List<Proveedor>,
    busquedaQuery: String
): Map<String, List<PharmProduct>> {
    val query = busquedaQuery.trim()
    val filtrados = if (query.isBlank()) todosLosProductos
    else todosLosProductos.filter {
        it.name.contains(query, ignoreCase = true) ||
            it.proveedor.contains(query, ignoreCase = true) ||
            it.category.contains(query, ignoreCase = true) ||
            it.code.contains(query)
    }
    return filtrados.groupBy { p ->
        val prov = proveedorDeProducto(p, proveedores)
        if (prov != null) {
            prov.id.ifBlank { prov.nombre }
        } else {
            "Sin Proveedor"
        }
    }
}

/** Órdenes ENVIADO/PARCIAL por producto: escudo anti doble pedido. */
fun pedidosEnCaminoPorProducto(
    pedidosAbiertos: List<PedidoCompra>
): Map<String, ProductoEnCamino> {
    val unidades = mutableMapOf<String, Int>()
    val ordenes = mutableMapOf<String, MutableSet<String>>()
    // Desglose por orden: el aviso debe decir de DÓNDE viene cada parte del total.
    val detalle = mutableMapOf<String, MutableMap<String, Triple<String, String, Int>>>()
    pedidosAbiertos
        .filter { it.estado == "ENVIADO" || it.estado == "ENTREGA_PARCIAL" }
        .forEach { orden ->
            val numOrden = orden.numeroOrden.ifBlank { "S/N" }
            val provNombre = orden.proveedorNombre.ifBlank { "Sin proveedor" }
            orden.items.forEach { item ->
                val saldo = item.cantidadPendiente
                if (saldo > 0) {
                    unidades[item.productoId] = (unidades[item.productoId] ?: 0) + saldo
                    ordenes.getOrPut(item.productoId) { mutableSetOf() }.add(numOrden)
                    val porOrden = detalle.getOrPut(item.productoId) { mutableMapOf() }
                    val previo = porOrden[numOrden]
                    porOrden[numOrden] = Triple(numOrden, provNombre, (previo?.third ?: 0) + saldo)
                }
            }
        }
    return unidades.mapValues { (id, u) ->
        ProductoEnCamino(
            unidades = u,
            ordenes = ordenes[id]?.toList() ?: emptyList(),
            detalle = detalle[id]?.values
                ?.map { DetalleEnCaminoOrden(it.first, it.second, it.third) }
                ?.sortedByDescending { it.unidadesPendientes }
                ?: emptyList()
        )
    }
}

fun enCaminoDeProducto(enCaminoPorProducto: Map<String, ProductoEnCamino>, producto: PharmProduct): Int =
    enCaminoPorProducto[producto.id]?.unidades ?: 0

// ── PEDIDOS ACTIVOS EN PREPARACIÓN (UN PEDIDO POR PROVEEDOR) ──
/**
 * Un borrador por ficha, no por documento: las claves que resuelven a la misma
 * ficha (id y legado por nombre) se fusionan sumando cantidades por producto.
 * Las claves que no resuelven (Sin Proveedor, nombre ambiguo) conservan su
 * grupo propio sin atribuirse a ninguna ficha (R1).
 */
fun pedidosActivosPorProveedor(
    pedidosPorProveedor: Map<String, Map<String, Int>>,
    todosLosProductos: List<PharmProduct>,
    proveedores: List<Proveedor>
): List<PedidoProveedor> {
    data class GrupoActivo(
        val ficha: Proveedor?,
        val clavePropia: String,
        val cantidades: MutableMap<String, Int> = mutableMapOf()
    )

    val grupos = LinkedHashMap<String, GrupoActivo>()
    pedidosPorProveedor.forEach { (clave, carro) ->
        val ficha = resolverProveedorUnico(id = clave, ruc = clave, nombre = clave, proveedores = proveedores)
        val idGrupo = ficha?.id ?: clave
        val grupo = grupos.getOrPut(idGrupo) { GrupoActivo(ficha, clave) }
        val prodsProv = todosLosProductos.filter { p ->
            if (ficha != null) perteneceAProveedor(p, ficha, proveedores)
            else resolverProveedorProducto(p, proveedores) == clave
        }
        prodsProv.forEach { p ->
            val cant = carro[p.id] ?: 0
            if (cant > 0) grupo.cantidades[p.id] = (grupo.cantidades[p.id] ?: 0) + cant
        }
    }

    val resultado = mutableListOf<PedidoProveedor>()
    grupos.forEach { (_, grupo) ->
        val ficha = grupo.ficha
        val items = todosLosProductos.mapNotNull { p ->
            val pertenece = if (ficha != null) perteneceAProveedor(p, ficha, proveedores)
            else resolverProveedorProducto(p, proveedores) == grupo.clavePropia
            if (!pertenece) return@mapNotNull null
            val cant = grupo.cantidades[p.id] ?: 0
            if (cant > 0) {
                ItemPedidoCompra(
                    productoId = p.id,
                    productoNombre = p.name,
                    presentacion = p.empaque.ifBlank { "Und" },
                    categoria = p.category,
                    codigo = p.code,
                    precioCompra = Math.round(p.purchasePrice * 100.0) / 100.0,
                    cantidad = cant
                )
            } else null
        }
        if (items.isNotEmpty()) {
            resultado.add(
                PedidoProveedor(
                    proveedorId = ficha?.id ?: grupo.clavePropia,
                    proveedorNombre = ficha?.nombre ?: grupo.clavePropia,
                    proveedorRuc = ficha?.idFiscal ?: "",
                    proveedorTelefono = ficha?.telefono ?: "",
                    items = items
                )
            )
        }
    }
    return resultado.sortedByDescending { it.totalInversion }
}

// ── 2. DIRECTORIO DE PROVEEDORES ──
fun seleccionarProveedorEntidad(
    proveedores: List<Proveedor>,
    proveedorSeleccionadoId: String?
): Proveedor? =
    if (proveedorSeleccionadoId.isNullOrBlank()) null
    else proveedores.find { it.id == proveedorSeleccionadoId }

fun productosDelProveedorSeleccionado(
    todosLosProductos: List<PharmProduct>,
    facturas: List<FacturaCompra> = emptyList(),
    proveedores: List<Proveedor>,
    proveedorSeleccionadoId: String?
): List<PharmProduct> {
    val prov = seleccionarProveedorEntidad(proveedores, proveedorSeleccionadoId) ?: return emptyList()
    return todosLosProductos.filter { p -> perteneceAProveedor(p, prov) }
}

fun filtrarProveedoresDirectorio(
    proveedores: List<Proveedor>,
    busquedaQuery: String
): List<Proveedor> {
    if (busquedaQuery.isBlank()) return proveedores
    return proveedores.filter {
        it.nombre.contains(busquedaQuery, ignoreCase = true) ||
            it.idFiscal.contains(busquedaQuery) ||
            it.contacto.contains(busquedaQuery, ignoreCase = true) ||
            it.telefono.contains(busquedaQuery)
    }
}

/**
 * Plata que esta factura YA devolvió como saldo a favor vía notas de crédito.
 * Al anular, solo queda por decidir el resto: así jamás se acredita dos veces.
 */
fun saldoYaAcreditadoPorNotas(proveedor: Proveedor?, facturaId: String): Double {
    if (proveedor == null || facturaId.isBlank()) return 0.0
    return proveedor.historialSaldoAFavor
        .filter { it.tipo == "SALDO_A_FAVOR_NOTA_CREDITO" && it.facturaId == facturaId }
        .sumOf { it.monto.coerceAtLeast(0.0) }
}

/**
 * Siguiente número de documento sugerido según la serie que ya usaste en esta
 * factura ("F001-00012" → "F001-00013", conserva ceros). Vacío si no hay serie
 * que continuar: ahí sí lo dicta el papel del proveedor.
 */
fun sugerirSiguienteNumeroDoc(existentes: List<String>): String {
    data class Serie(val prefijo: String, val numero: Long, val ancho: Int)
    val series = existentes.mapNotNull { raw ->
        val t = raw.trim()
        if (t.isBlank()) return@mapNotNull null
        val digitos = t.takeLastWhile { it.isDigit() }
        if (digitos.isBlank()) return@mapNotNull null
        val num = digitos.toLongOrNull() ?: return@mapNotNull null
        Serie(t.dropLast(digitos.length), num, digitos.length)
    }
    // La serie se elige por el número más alto (la más avanzada manda).
    val mejor = series.maxByOrNull { it.numero } ?: return ""
    val siguiente = mejor.numero + 1
    if (siguiente <= 0) return ""
    return mejor.prefijo + siguiente.toString().padStart(mejor.ancho, '0')
}

/** Monto calculado de la línea: unidades × costo unitario del papel (redondeado). */
fun montoSugeridoPorSalida(cantidad: Double, costoUnitario: Double): Double =
    Math.round(cantidad * costoUnitario * 100.0) / 100.0

/**
 * Indica si el número de nota de crédito ya fue usado **por el mismo proveedor**.
 *
 * La numeración de una nota de crédito pertenece a quien la emite: dos proveedores
 * distintos pueden tener el mismo número sin que exista duplicado. Solo cuenta como
 * repetido el número que ya vive en una nota del mismo proveedor (R3, R28).
 *
 * @param numeroDocumento Número dictado o sugerido; se compara sin espacios ni mayúsculas.
 * @param facturas Facturas cargadas en pantalla (todas las del proveedor y de otros).
 * @param facturaObjetivo Factura que se está ajustando: define el proveedor de referencia.
 */
fun numeroNotaYaRegistrada(
    numeroDocumento: String,
    facturas: List<FacturaCompra>,
    facturaObjetivo: FacturaCompra
): Boolean {
    val buscado = numeroDocumento.trim()
    if (buscado.isBlank()) return false
    return facturas.any { otra ->
        esDelMismoProveedor(otra, facturaObjetivo) &&
            otra.ajustesFactura.any { it.numeroDocumento.trim().equals(buscado, ignoreCase = true) }
    }
}

/**
 * Dos facturas son del mismo proveedor por identificador y, en facturas antiguas sin
 * identificador, por nombre exacto (nunca por nombre vacío: ahí no se afirma nada).
 */
private fun esDelMismoProveedor(a: FacturaCompra, b: FacturaCompra): Boolean {
    val idA = a.proveedorId.trim()
    val idB = b.proveedorId.trim()
    if (idA.isNotBlank() && idB.isNotBlank()) return idA == idB
    val nombreA = a.proveedorNombre.trim()
    val nombreB = b.proveedorNombre.trim()
    return nombreA.isNotBlank() && nombreA.equals(nombreB, ignoreCase = true)
}

/** Texto corto para cantidades/montos autocompletados ("20" en vez de "20.00"). */
fun textoDecimalCorto(valor: Double): String =
    if (valor % 1.0 == 0.0) valor.toInt().toString()
    else String.format(java.util.Locale.US, "%.2f", valor)

/** Error del monto de la nota, o null si está bien (una sola regla en los dos lados). */
fun validarMontoNc(texto: String, maximoAjustable: Double, simboloMoneda: String): String? {
    if (texto.isBlank()) return null
    val mParse = texto.replace(',', '.').toDoubleOrNull() ?: return "Ese monto no es un número válido (ej. 150.50)."
    val m = Math.round(mParse * 100.0) / 100.0
    val maximo = Math.round(maximoAjustable * 100.0) / 100.0
    if (m <= 0.0) return "Ingresa un monto mayor a 0."
    if (m > maximo) {
        return "El monto supera el máximo ajustable de $simboloMoneda " +
            String.format(java.util.Locale.US, "%.2f", maximo)
    }
    return null
}

// ── FASE 1 · Funciones puras extraídas del repositorio (una sola verdad, testeables) ──

/**
 * Mensaje honesto de fallo por lotes (verdad completa al usuario).
 * Si se quita el conteo "X de Y", las pruebas deben fallar.
 */
fun mensajeFalloDeLote(
    indice: Int,
    totalLotes: Int,
    exitosos: Int,
    solicitados: Int,
    causa: String?
): String {
    val causaLimpia = causa?.takeIf { it.isNotBlank() } ?: "error desconocido"
    return if (exitosos > 0) {
        "Error en lote ${indice + 1} de $totalLotes: $causaLimpia. " +
            "Se completaron exitosamente $exitosos de $solicitados productos antes de la interrupción. " +
            "Puedes reintentar: lo ya movido no se duplica."
    } else {
        "Error en lote 1 de $totalLotes: $causaLimpia. No se modificó ningún producto."
    }
}

/**
 * Rótulo descriptivo para la cantidad de pedidos en camino al intentar archivar o dar de baja un proveedor.
 */
fun formatearCantidadPedidosEnCamino(cant: Int): String = if (cant >= 51) "más de 50" else "$cant"

/**
 * Antecedentes para decidir si una ficha es basura elegible.
 * Una sola regla, dos fuentes de lectura (preflight UI + transacción).
 */
data class AntecedentesFicha(
    val saldo: Double = 0.0,
    val tieneFacturasPorId: Boolean = false,
    val tieneFacturasPorNombre: Boolean = false,
    val tienePedidosPorId: Boolean = false,
    val tienePedidosPorNombre: Boolean = false,
    val tieneReclamosPorId: Boolean = false,
    val tieneReclamosPorNombre: Boolean = false,
    val tieneProductosPorId: Boolean = false,
    val tieneProductosLegadosPorNombre: Boolean = false,
    val nombreLegado: String = "",
    val tieneProductosLegadosPorRuc: Boolean = false,
    val rucLegado: String = ""
)

/**
 * Decisión pura del candado de ficha basura.
 * Retorna null si es 100% elegible (0 saldo, 0 facturas, 0 pedidos, 0 reclamos, 0 productos).
 * Retorna el motivo humano si tiene antecedentes.
 */
fun evaluarFichaBasura(a: AntecedentesFicha): String? {
    if (kotlin.math.abs(a.saldo) > 0.01) {
        return "Tiene un saldo a favor de ${String.format(java.util.Locale.US, "%.2f", a.saldo)}. " +
            "Debe darse de baja para conservar el saldo cobrable."
    }
    if (a.tieneFacturasPorId) {
        return "Cuenta con facturas registradas en el historial contable. " +
            "Debe darse de baja para conservar la historia de compras."
    }
    if (a.tieneFacturasPorNombre) {
        return "Cuenta con facturas registradas bajo su nombre. " +
            "Debe darse de baja para conservar la historia de compras."
    }
    if (a.tienePedidosPorId) {
        return "Tiene órdenes de compra asociadas. Debe darse de baja."
    }
    if (a.tienePedidosPorNombre) {
        return "Tiene órdenes de compra registradas bajo su nombre. Debe darse de baja."
    }
    if (a.tieneReclamosPorId) {
        return "Tiene expedientes de reclamo asociados. Debe mantenerse archivado."
    }
    if (a.tieneReclamosPorNombre) {
        return "Tiene expedientes de reclamo registrados bajo su nombre. Debe mantenerse archivado."
    }
    if (a.tieneProductosPorId) {
        return "Tiene productos asignados en inventario. Desvincula o transfiere los productos primero."
    }
    if (a.tieneProductosLegadosPorNombre) {
        val n = a.nombreLegado.ifBlank { "registrado" }
        return "Tiene productos legados en inventario asociados a '$n'. Desvincula o transfiérelos primero."
    }
    if (a.tieneProductosLegadosPorRuc) {
        return "Tiene productos legados en inventario con su RUC '${a.rucLegado}'. " +
            "Desvincula o transfiérelos primero."
    }
    return null
}

/**
 * Agrupación pura de legados por proveedor (verdad única).
 * Solo productos sin proveedorId cuyo texto coincide con un proveedor activo.
 */
fun agruparLegadosPorProveedor(
    productos: List<PharmProduct>,
    proveedoresActivos: List<Proveedor>
): Map<Proveedor, List<String>> {
    val mapa = mutableMapOf<Proveedor, MutableList<String>>()
    for (p in productos) {
        if (p.proveedorId.trim().isBlank()) {
            val match = proveedorDeProducto(p, proveedoresActivos)
            if (match != null) {
                mapa.getOrPut(match) { mutableListOf() }.add(p.id)
            }
        }
    }
    return mapa
}
