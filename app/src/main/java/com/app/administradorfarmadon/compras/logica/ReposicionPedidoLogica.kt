package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.UUID

// Compatibilidad de tipos delegada a com.app.administradorfarmadon.compras.modelo (R6)
typealias ItemPedidoCarrito = com.app.administradorfarmadon.compras.modelo.ItemPedidoCarrito
typealias ResumenPedidoCarrito = com.app.administradorfarmadon.compras.modelo.ResumenPedidoCarrito
typealias AporteEquipo = com.app.administradorfarmadon.compras.modelo.AporteEquipo
typealias AporteCarrito = com.app.administradorfarmadon.compras.modelo.AporteCarrito

/**
 * Lógica pura del pedido a proveedor (capa lógica, sin Compose ni Android).
 * Una sola verdad para: qué es proveedor fantasma, qué está por agotarse,
 * cómo se busca en catálogo y cómo se resume el carrito. Las pantallas solo
 * componen y recuerdan estado; jamás calculan ni duplican estas reglas.
 */

/**
 * Llaves de búsqueda del carrito de un grupo/proveedor en orden prioritario:
 * 1. id de la ficha (verdad del documento / base de datos)
 * 2. nombre de la ficha (fallback para carritos legados guardados por nombre)
 * 3. clave del grupo (si es diferente a los anteriores, ej. RUC o texto suelto)
 *
 * Una sola verdad para que la pantalla, el directorio y las pruebas busquen
 * en el mismo orden y nunca mezclen proveedores con nombres duplicados.
 */
fun clavesCarritoGrupo(clave: String, ficha: Proveedor?): List<String> {
    val resultado = mutableListOf<String>()
    val id = ficha?.id?.trim().orEmpty()
    val nombre = ficha?.nombre?.trim().orEmpty()
    val claveLimpia = clave.trim()

    if (id.isNotBlank()) {
        resultado.add(id)
    }
    if (nombre.isNotBlank() && !resultado.contains(nombre)) {
        resultado.add(nombre)
    }
    if (claveLimpia.isNotBlank() && !resultado.contains(claveLimpia)) {
        resultado.add(claveLimpia)
    }
    return resultado
}

/**
 * Carrito mostrado de una ficha: suma el borrador por id con el legado por
 * nombre SOLO cuando ese nombre identifica una única ficha (partes del mismo
 * borrador). Con homónimos el legado es inatribuible y se mantiene el primer
 * documento encontrado, sin sumar ni atribuir (R1).
 */
fun carritoMostradoDeFicha(
    claves: List<String>,
    pedidosPorProveedor: Map<String, Map<String, Int>>,
    ficha: Proveedor?,
    proveedores: List<Proveedor>
): Map<String, Int> {
    val nombreUnicoDeFicha = ficha != null && nombreIdentificaUnicamenteA(
        idFicha = ficha.id,
        nombre = ficha.nombre,
        proveedores = proveedores
    )
    if (!nombreUnicoDeFicha) {
        return claves.firstNotNullOfOrNull { pedidosPorProveedor[it] } ?: emptyMap()
    }
    val suma = mutableMapOf<String, Int>()
    claves.forEach { clave ->
        pedidosPorProveedor[clave]?.forEach { (productoId, cant) ->
            if (cant > 0) suma[productoId] = (suma[productoId] ?: 0) + cant
        }
    }
    return suma
}

/** Operaciones del carrito de reposición pendientes de confirmación en servidor. */
sealed interface OpCarrito {
    data class Sumar(val productoId: String, val delta: Int) : OpCarrito
    data class Quitar(val productoId: String) : OpCarrito
    data object Vaciar : OpCarrito
}

/**
 * El número que la pantalla debe mostrar: verdad del servidor simulando la
 * cola en su orden exacto (Vaciar borra la base, Quitar saca el producto,
 * Sumar suma y resta). Idéntico a como el servidor lo aplicará: una sola
 * verdad, un solo camino. Solo se copian los baldes tocados.
 */
fun aplicarColaACarritoServidor(
    servidor: Map<String, Map<String, Int>>,
    colas: Map<String, List<OpCarrito>>
): Map<String, Map<String, Int>> {
    val tocados = colas.keys
    val mostrado = servidor.mapValues { (prov, carro) ->
        if (prov in tocados) carro.toMutableMap() else carro
    }.toMutableMap()
    colas.forEach { (proveedor, ops) ->
        val base = mostrado[proveedor]?.toMutableMap() ?: mutableMapOf()
        var i = 0
        val lista = ops.toList()
        while (i < lista.size) {
            when (val op = lista[i]) {
                is OpCarrito.Vaciar -> {
                    base.clear()
                    i++
                }
                is OpCarrito.Quitar -> {
                    base.remove(op.productoId)
                    i++
                }
                is OpCarrito.Sumar -> {
                    val neto = mutableMapOf<String, Int>()
                    while (i < lista.size && lista[i] is OpCarrito.Sumar) {
                        val s = lista[i] as OpCarrito.Sumar
                        neto[s.productoId] = (neto[s.productoId] ?: 0) + s.delta
                        i++
                    }
                    neto.forEach { (pid, d) ->
                        if (d == 0) return@forEach
                        val nuevo = ((base[pid] ?: 0) + d).coerceAtLeast(0)
                        if (nuevo <= 0) base.remove(pid) else base[pid] = nuevo
                    }
                }
            }
        }
        if (base.isEmpty()) mostrado.remove(proveedor) else mostrado[proveedor] = base
    }
    mostrado.entries.removeIf { it.value.isEmpty() }
    return mostrado
}

/**
 * Concilia el snapshot entrante del servidor con el estado local:
 * - Si no hay operaciones locales pendientes para un proveedor, la información del servidor
 *   es la verdad definitiva (si baja de 5 a 3 o se vacía, la pantalla sí baja).
 * - Si hay cambios locales no guardados (en cola o en vuelo), solo se preservan los productos
 *   afectados por dichos cambios locales no guardados.
 */
fun conciliarSnapshotConLocalConfirmado(
    snapshot: Map<String, Map<String, Int>>,
    localConfirmado: Map<String, Map<String, Int>>,
    colas: Map<String, List<OpCarrito>> = emptyMap(),
    enVuelo: Map<String, List<OpCarrito>> = emptyMap()
): Map<String, Map<String, Int>> {
    val fusionado = snapshot.mapValues { it.value.toMutableMap() }.toMutableMap()
    val todosProveedores = (snapshot.keys + localConfirmado.keys + colas.keys + enVuelo.keys).toSet()

    for (prov in todosProveedores) {
        val opsLocales = (colas[prov].orEmpty() + enVuelo[prov].orEmpty())
        if (opsLocales.isEmpty()) {
            // Cero cambios locales pendientes para este proveedor:
            // Manda estrictamente la verdad del servidor (permite bajar o desaparecer).
            val snapProv = snapshot[prov]
            if (snapProv.isNullOrEmpty()) {
                fusionado.remove(prov)
            } else {
                fusionado[prov] = snapProv.toMutableMap()
            }
        } else {
            // Hay cambios locales pendientes:
            // Base = verdad del snapshot remoto; las deltas se aplicarán en pintarCarritoMostrado.
            if (opsLocales.any { it is OpCarrito.Vaciar }) {
                fusionado.remove(prov)
            } else {
                val snapProv = snapshot[prov]
                if (snapProv != null) {
                    fusionado[prov] = snapProv.toMutableMap()
                } else {
                    fusionado.getOrPut(prov) { mutableMapOf() }
                }
            }
        }
    }
    fusionado.entries.removeIf { it.value.isEmpty() }
    return fusionado
}

/** PIDs afectados por una lista de operaciones de carrito. */
fun pidsTocados(ops: List<OpCarrito>, baseAntes: Map<String, Int> = emptyMap()): Set<String> {
    val pids = mutableSetOf<String>()
    for (op in ops) {
        when (op) {
            is OpCarrito.Sumar -> pids.add(op.productoId)
            is OpCarrito.Quitar -> pids.add(op.productoId)
            is OpCarrito.Vaciar -> pids.addAll(baseAntes.keys)
        }
    }
    return pids
}

/**
 * Determina si el snapshot entrante ya refleja el efecto de las operaciones en vuelo
 * aplicadas sobre el estado anterior al envío.
 */
fun snapshotReflejaOps(
    baseAntes: Map<String, Int>,
    snap: Map<String, Int>,
    ops: List<OpCarrito>
): Boolean {
    if (ops.isEmpty()) return true
    val simulado = aplicarColaACarritoServidor(
        mapOf("x" to baseAntes),
        mapOf("x" to ops)
    )["x"] ?: emptyMap()
    val tocados = pidsTocados(ops, baseAntes)
    if (tocados.isEmpty() && ops.any { it is OpCarrito.Vaciar }) {
        return snap.isEmpty()
    }
    return tocados.isNotEmpty() && tocados.all { pid ->
        (simulado[pid] ?: 0) == (snap[pid] ?: 0)
    }
}

/**
 * Pintado final del carrito mostrado:
 * 1. Base consolidada: respeta el snapshot entrante y preserva solo lo local no guardado.
 * 2. Lotes en vuelo: se aplican solo si el snapshot aún NO los refleja (evita pico de doble conteo).
 * 3. Cola local: operaciones que aún no salieron a la red, aplicadas en orden sobre el total.
 */
fun pintarCarritoMostrado(
    snapshot: Map<String, Map<String, Int>>,
    localConfirmado: Map<String, Map<String, Int>>,
    colas: Map<String, List<OpCarrito>>,
    enVuelo: Map<String, List<OpCarrito>> = emptyMap(),
    baseAntesEnVuelo: Map<String, Map<String, Int>> = emptyMap()
): Map<String, Map<String, Int>> {
    val base = conciliarSnapshotConLocalConfirmado(snapshot, localConfirmado, colas, enVuelo)

    // Por proveedor: decidir si el snapshot ya refleja el lote en vuelo
    val conEnVuelo = enVuelo.mapValues { (prov, ops) ->
        if (ops.isEmpty()) return@mapValues emptyList()
        val antes = baseAntesEnVuelo[prov] ?: emptyMap()
        val snapCarro = snapshot[prov] ?: emptyMap()
        val yaEnSnap = snapshotReflejaOps(antes, snapCarro, ops)
        if (yaEnSnap) emptyList() else ops
    }.filterValues { it.isNotEmpty() }

    val baseMasVuelo = if (conEnVuelo.isNotEmpty()) {
        aplicarColaACarritoServidor(base, conEnVuelo)
    } else {
        base
    }
    return aplicarColaACarritoServidor(baseMasVuelo, colas)
}

/**
 * Fusión idempotente de un lote confirmado sobre el estado local y servidor previo:
 * Evita la doble suma si la escucha viva ya aplicó el lote mientras la escritura estaba en curso.
 */
fun fusionarLoteIdempotente(
    baseAntes: Map<String, Int>,
    actual: Map<String, Int>,
    lote: Map<String, Int>
): Map<String, Int> {
    val copia = actual.toMutableMap()
    lote.forEach { (pid, delta) ->
        val objetivo = ((baseAntes[pid] ?: 0) + delta).coerceAtLeast(0)
        val yaTiene = copia[pid] ?: 0
        val final = if (delta > 0) {
            maxOf(yaTiene, objetivo)
        } else {
            objetivo
        }
        if (final <= 0) copia.remove(pid) else copia[pid] = final
    }
    return copia
}

/**
 * Limpia el aviso de sincronía tras un lote exitoso:
 * Solo remueve de la interfaz el mensaje si coincide con el aviso de sincronía emitido,
 * protegiendo mensajes de error ajenos. Retorna (nuevoAviso, nuevoMensajeErrorUI).
 */
fun limpiarAvisoSincroniaExitoso(
    avisoActivo: String?,
    mensajeErrorActual: String?
): Pair<String?, String?> {
    val msgLimpio = if (avisoActivo != null && mensajeErrorActual == avisoActivo) null else mensajeErrorActual
    return Pair(null, msgLimpio)
}

/** Grupo que NO es un proveedor real (productos sin afiliar). Misma lista que esPlaceholderProveedor. */
fun esProveedorPlaceholder(nombre: String): Boolean =
    com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(nombre)

/** Se acaba (incluye agotados) o está en orden. */
fun esProductoPorAgotarse(producto: PharmProduct): Boolean =
    producto.stock <= 0 || (producto.minStock > 0 && producto.stock <= producto.minStock)

/**
 * Normaliza un texto para búsquedas humanas: sin mayúsculas ni tildes.
 *
 * En mostrador se escribe "drogueria" o "paracetamol" sin pensar en tildes;
 * la búsqueda debe encontrar "Droguería" y "Paracetamól" igual.
 */
fun normalizarTextoBusqueda(texto: String): String =
    java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(java.util.Locale.ROOT)

/**
 * Búsqueda humana por palabras: cada palabra escrita debe aparecer en el
 * texto, sin importar el orden ("alfa drogueria" encuentra "Droguería Alfa").
 */
fun coincideBusquedaHumana(texto: String, busqueda: String): Boolean {
    val palabras = normalizarTextoBusqueda(busqueda).split(Regex("\\s+")).filter { it.isNotBlank() }
    if (palabras.isEmpty()) return true
    val objetivo = normalizarTextoBusqueda(texto)
    return palabras.all { objetivo.contains(it) }
}

/** Búsqueda de catálogo por nombre, categoría, proveedor o código. */
fun filtrarProductosCatalogo(productos: List<PharmProduct>, busqueda: String): List<PharmProduct> {
    if (busqueda.isBlank()) return productos
    return productos.filter {
        coincideBusquedaHumana(
            texto = "${it.name} ${it.category} ${it.proveedor} ${it.code}",
            busqueda = busqueda
        )
    }
}

/** Pedido en vivo: solo lo que tiene cantidad, en el orden del catálogo. */
fun resumirCarritoProveedor(
    productos: List<PharmProduct>,
    carro: Map<String, Int>
): ResumenPedidoCarrito {
    val items = productos.mapNotNull { p ->
        val c = carro[p.id] ?: 0
        if (c > 0) ItemPedidoCarrito(p, c, c * p.purchasePrice) else null
    }
    return ResumenPedidoCarrito(
        items = items,
        unidades = items.sumOf { it.cantidad },
        subtotal = items.sumOf { it.subtotal }
    )
}

/**
 * Filtra los capítulos del directorio de reposición por una búsqueda libre.
 *
 * La búsqueda del directorio sirve para dos cosas a la vez: encontrar un
 * **proveedor** (nombre, RUC, contacto o teléfono) y encontrar un **producto**
 * dentro de los capítulos. Si el texto coincide con la ficha del proveedor se
 * conserva el capítulo completo para poder abrirlo y pedir cualquier producto;
 * si solo coincide un producto, el capítulo se recorta a las coincidencias.
 *
 * @param grupos Catálogo completo agrupado por capítulo (clave → productos).
 * @param busqueda Texto libre escrito por la persona.
 * @param proveedores Fichas de proveedor para resolver nombre, RUC y contacto.
 * @return Capítulos visibles; un mapa vacío significa "sin coincidencias".
 */
fun filtrarGruposDirectorio(
    grupos: Map<String, List<PharmProduct>>,
    busqueda: String,
    proveedores: List<Proveedor>
): Map<String, List<PharmProduct>> {
    val texto = busqueda.trim()
    if (texto.isBlank()) return grupos

    val visibles = LinkedHashMap<String, List<PharmProduct>>()
    grupos.forEach { (clave, productos) ->
        val ficha = resolverProveedorUnico(
            id = clave,
            ruc = clave,
            nombre = clave,
            proveedores = proveedores
        )
        val coincideFicha = coincideBusquedaHumana(
            texto = buildString {
                append(clave)
                if (ficha != null) {
                    append(' ').append(ficha.nombre)
                    append(' ').append(ficha.idFiscal)
                    append(' ').append(ficha.contacto)
                    append(' ').append(ficha.telefono)
                }
            },
            busqueda = texto
        )

        if (coincideFicha) {
            visibles[clave] = productos
        } else {
            val coincidencias = filtrarProductosCatalogo(productos, texto)
            if (coincidencias.isNotEmpty()) visibles[clave] = coincidencias
        }
    }
    return visibles
}

/**
 * Catálogo que debe pintar el carrito: primero los productos del proveedor y,
 * después, los productos que siguen en el pedido pero hoy están asignados a
 * otra ficha. Sin esta segunda parte el carrito mostraría menos unidades de las
 * que realmente se van a enviar (el servidor envía todo el borrador).
 *
 * Los productos que ya no existen en el inventario no se inventan aquí: se
 * detectan con [idsFueraDeInventario] para avisar y permitir quitarlos.
 *
 * @param catalogoProveedor Productos visibles del proveedor abierto.
 * @param catalogoGlobal Todos los productos del inventario activo.
 * @param carro Cantidades del borrador (productoId → unidades).
 * @return Productos en el orden del proveedor, luego los externos por nombre.
 */
fun productosDelCarrito(
    catalogoProveedor: List<PharmProduct>,
    catalogoGlobal: List<PharmProduct>,
    carro: Map<String, Int>
): List<PharmProduct> {
    val idsEnPedido = carro.filterValues { it > 0 }.keys
    if (idsEnPedido.isEmpty()) return emptyList()

    val propios = catalogoProveedor.filter { it.id in idsEnPedido }
    val idsPropios = propios.mapTo(HashSet()) { it.id }
    val externos = catalogoGlobal
        .asSequence()
        .filter { it.id in idsEnPedido && it.id !in idsPropios }
        .distinctBy { it.id }
        .sortedBy { it.name.lowercase() }
        .toList()
    return propios + externos
}

/**
 * IDs del carrito que ya no existen en el inventario activo.
 *
 * Un borrador puede conservar líneas de productos eliminados o fuera del
 * catálogo. El servidor rechaza el envío completo si encuentra uno: la pantalla
 * debe mostrarlos y permitir quitarlos en vez de dejar un pedido sin salida.
 *
 * @param carro Cantidades del borrador.
 * @param catalogoGlobal Inventario activo completo.
 * @return IDs huérfanos ordenados, sin duplicados.
 */
fun idsFueraDeInventario(
    carro: Map<String, Int>,
    catalogoGlobal: List<PharmProduct>
): List<String> {
    if (catalogoGlobal.isEmpty()) return emptyList()
    val idsVigentes = catalogoGlobal.mapTo(HashSet()) { it.id }
    return carro.filterValues { it > 0 }.keys
        .filterNot { it in idsVigentes }
        .sorted()
}

/**
 * Carrito agregado de todos los grupos fantasma ("Sin Asignar" y variantes):
 * el pedido sin proveedor suma lo disperso en varios grupos.
 */
fun agregarCarrosPlaceholder(
    pedidosPorProveedor: Map<String, Map<String, Int>>
): Map<String, Int> {
    val agregado = mutableMapOf<String, Int>()
    pedidosPorProveedor.forEach { (prov, carro) ->
        if (esProveedorPlaceholder(prov)) {
            carro.forEach { (idProd, cant) ->
                agregado[idProd] = (agregado[idProd] ?: 0) + cant
            }
        }
    }
    return agregado
}

/** Nombre corto y amable para "quién agregó": sin correo, con mayúscula. */
fun nombreCortoColaborador(clave: String): String {
    val base = clave.substringBefore('@').trim()
    if (base.isBlank()) return "Equipo"
    return base.replaceFirstChar { it.uppercase() }
}


fun resumenEquipoEnVivo(
    contribuidoresProv: Map<String, Map<String, AporteCarrito>>
): List<AporteEquipo> {
    val unidades = mutableMapOf<String, Int>()
    val ultimo = mutableMapOf<String, Long>()
    contribuidoresProv.values.forEach { porProd ->
        porProd.forEach { (quien, aporte) ->
            if (aporte.cantidad > 0 && quien.isNotBlank()) {
                unidades[quien] = (unidades[quien] ?: 0) + aporte.cantidad
                ultimo[quien] = maxOf(ultimo[quien] ?: 0L, aporte.actualizadoMs)
            }
        }
    }
    return unidades.map { (quien, u) ->
        AporteEquipo(quien, u, ultimo[quien] ?: 0L)
    }.sortedByDescending { it.unidades }
}

/**
 * Línea veraz por producto: lo mío primero ("Tú 2"), luego cada compañero con
 * su tiempo ("Pedro 3 · hace 4 min"). Sin hora (dato antiguo) = cantidad sola.
 */
fun lineaAportesProd(
    aportes: Map<String, AporteCarrito>,
    miUsuarioKey: String,
    ahoraMs: Long
): String {
    if (aportes.isEmpty()) return ""
    val partes = mutableListOf<String>()
    // "Tú" solo si tengo identidad real: "Sistema" es cajón desconocido y no
    // se apropia del aporte de nadie.
    if (miUsuarioKey != "Sistema") {
        aportes[miUsuarioKey]?.takeIf { it.cantidad > 0 }?.let {
            partes.add("Tú ${it.cantidad}")
        }
    }
    aportes.entries
        .filter { it.key != miUsuarioKey && it.value.cantidad > 0 }
        .sortedByDescending { it.value.cantidad }
        .forEach { (quien, aporte) ->
            val tiempo = haceCuantoTexto(aporte.actualizadoMs, ahoraMs)
            val nombre = nombreCortoColaborador(quien)
            partes.add(if (tiempo.isBlank()) "$nombre ${aporte.cantidad}" else "$nombre ${aporte.cantidad} · $tiempo")
        }
    return partes.joinToString(" · ")
}


/**
 * Clave visible del que toca: el NOMBRE de la persona (antes se firmaba con su
 * código y la pantalla mostraba un número). Sin nombre se usa el código.
 * Una sola regla para escribir (repositorio) y para reconocerse (pantalla).
 */
fun claveUsuarioCarrito(nombreUsuario: String, usuarioId: String): String {
    val nombreLimpio = nombreUsuario.trim().takeUnless { it.isBlank() || it.equals("Sistema", ignoreCase = true) }
    val idLimpio = usuarioId.trim().takeUnless { it.isBlank() || it.equals("Sistema", ignoreCase = true) }
    return nombreLimpio ?: idLimpio ?: "Sistema"
}

/**
 * Tiempo humano desde el último toque ("ahora mismo", "hace 4 min", "hace 2 h",
 * "hace 3 d", "¡3 meses!"). Vacío si no hay hora (dato antiguo): ahí no se inventa tiempo.
 */
fun haceCuantoTexto(actualizadoMs: Long, ahoraMs: Long): String {
    if (actualizadoMs <= 0) return ""
    val dif = (ahoraMs - actualizadoMs).coerceAtLeast(0)
    val min = dif / 60_000
    if (min < 1) return "ahora mismo"
    if (min < 60) return "hace $min min"
    val horas = min / 60
    if (horas < 24) return "hace $horas h"
    val dias = horas / 24
    if (dias < 30) return "hace $dias d"
    val meses = dias / 30
    if (meses < 12) return "¡$meses ${if (meses == 1L) "mes" else "meses"}!"
    val anios = meses / 12
    return "¡$anios ${if (anios == 1L) "año" else "años"}!"
}

/**
 * Evalúa si un borrador de pedido consumido del servidor debe ser restaurado de emergencia.
 * Rige la regla R3 (cero pérdida de datos): si el borrador fue retirado del servidor
 * pero la orden no fue confirmada con éxito ni el borrador fue restaurado previamente en el flujo,
 * es obligatorio restaurarlo en el servidor.
 */
fun debeRestaurarBorrador(
    ordenConfirmadaConExito: Boolean,
    borradorRestaurado: Boolean,
    borradorConsumido: Map<String, Int>?
): Boolean {
    if (ordenConfirmadaConExito) return false
    if (borradorRestaurado) return false
    return !borradorConsumido.isNullOrEmpty()
}

/**
 * Huella determinista de un lote de cambios del carrito (productoId -> delta).
 * Permite que reintentos de red del MISMO lote exacto reutilicen su intentId de idempotencia,
 * pero si el usuario agregó toques nuevos o cambió cantidades, genera una huella distinta
 * para que el servidor no descarte los nuevos toques (R3 / P3).
 */
fun huellaLoteCarrito(lote: Map<String, Int>): String =
    lote.entries.sortedBy { it.key }.joinToString(";") { "${it.key}:${it.value}" }

/**
 * Deltas que faltan enviar cuando un intento previo pudo (o no) haberse
 * aplicado en el servidor y el lote creció.
 * - previo: lote del intento que falló de forma ambigua (puede estar aplicado).
 * - actual: lote neto deseado ahora (base + todos los toques pendientes).
 * Devuelve solo la diferencia (actual - previo) por producto, sin deltas 0.
 */
fun deltasPendientesTrasIntento(
    previo: Map<String, Int>,
    actual: Map<String, Int>
): Map<String, Int> {
    val pids = previo.keys + actual.keys
    return pids.mapNotNull { pid ->
        val d = (actual[pid] ?: 0) - (previo[pid] ?: 0)
        if (d != 0) pid to d else null
    }.toMap()
}

/**
 * Clave determinista del documento puntero de orden viva por proveedor (P2).
 * Prioriza proveedorId sobre el nombre; si proveedorId está en blanco, usa
 * un slug seguro del nombre comercial.
 */
fun claveOrdenVivaProveedor(proveedorId: String, proveedorNombre: String): String {
    val idLimpio = proveedorId.trim()
    if (idLimpio.isNotBlank()) return idLimpio
    val slug = proveedorNombre.trim().lowercase(java.util.Locale.ROOT).replace(Regex("[^a-z0-9_]"), "_")
    return "nom_${slug.ifBlank { "sin_proveedor" }}"
}

/**
 * Clave canónica para los mapas locales del carrito (cola, en vuelo, escritores).
 * Prioriza proveedorId sobre el nombre para que dos proveedores homónimos
 * jamás compartan la misma cola ni se mezclen sus operaciones (R1).
 */
fun claveLocalProveedor(proveedorId: String, proveedorNombre: String): String {
    val idLimpio = proveedorId.trim()
    return if (idLimpio.isNotBlank()) idLimpio else proveedorNombre.trim()
}

/**
 * Evalúa si el puntero de orden viva de un proveedor debe ser liberado.
 * Regla de oro (R1): se libera únicamente si el puntero apunta exactamente a la orden que mutó
 * y si el nuevo estado es terminal (CANCELADO, RECIBIDO, COMPLETADA_AJUSTE).
 * En ENTREGA_PARCIAL u órdenes no coincidentes, el puntero permanece intacto.
 */
fun debeLiberarPuntero(
    punteroPedidoId: String,
    pedidoIdCambiado: String,
    nuevoEstado: String
): Boolean {
    val idApuntado = punteroPedidoId.trim()
    val idMutado = pedidoIdCambiado.trim()
    if (idApuntado.isBlank() || idMutado.isBlank() || idApuntado != idMutado) {
        return false
    }
    return nuevoEstado == "CANCELADO" || nuevoEstado == "RECIBIDO" || nuevoEstado == "COMPLETADA_AJUSTE"
}

/**
 * Genera un número de orden único con sufijo aleatorio para prevenir colisiones
 * entre terminales múltiples que emiten órdenes en el mismo milisegundo (Opción 5b).
 */
fun generarNumeroOrden(
    ahoraMs: Long,
    sufijo: String = UUID.randomUUID().toString().take(4).uppercase()
): String {
    return "ORD-${ahoraMs.toString().takeLast(8)}-$sufijo"
}

/**
 * Detecta los IDs de documentos cuya lectura/mapeo falló (quedaron en null).
 * Permite comunicar el fallo real a la UI sin ocultar ni descartar en silencio (R3/R9).
 */
fun <T> fallosMapeoPedidos(idsLeidos: List<String>, mapeados: List<T?>): List<String> {
    val fallos = mutableListOf<String>()
    val n = minOf(idsLeidos.size, mapeados.size)
    for (i in 0 until n) {
        if (mapeados[i] == null) {
            fallos.add(idsLeidos[i])
        }
    }
    return fallos
}

/**
 * Intenta hasta [maxIntentos] veces generar un número de orden libre usando [ahoraMs].
 * Consulta el predicado [ocupado] (en producción verifica si el documento de lock existe).
 * Devuelve el primer candidato libre o null si tras [maxIntentos] todos estaban ocupados.
 */
fun elegirNumeroOrdenLibre(
    ahoraMs: Long,
    ocupado: (String) -> Boolean,
    maxIntentos: Int = 5
): String? {
    for (i in 0 until maxIntentos) {
        val candidato = generarNumeroOrden(ahoraMs)
        if (!ocupado(candidato)) {
            return candidato
        }
    }
    return null
}
