package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import java.text.Normalizer

enum class TipoHallazgoInventario {
    CATEGORIA_DUPLICADA,
    PRODUCTO_DUPLICADO,
    PRODUCTO_PRUEBA,
    LOTE_VENCIDO,
    SIN_PRECIO_VENTA,
    SIN_PROVEEDOR_O_COSTO
}

data class HallazgoInventario(
    val id: String,
    val tipo: TipoHallazgoInventario,
    val titulo: String,
    val detalle: String,
    val idsAfectados: List<String>,
    val valorNuevo: String = "",
    val puedeCorregirAuto: Boolean,
    val etiquetaAccion: String,
    val tabDestino: Int = 0
)

data class ReporteAuditorInventario(
    val totalProductos: Int,
    val productosActivos: Int,
    val productosSanos: Int,
    val hallazgos: List<HallazgoInventario>,
    val resumenBueno: String,
    val resumenPendiente: String
)

/**
 * Escáner puro del catálogo completo: detecta duplicados reales (por nombre o código),
 * categorías repetidas por mayúsculas/tildes, lotes vencidos, precios en cero y fichas de prueba.
 */
object MotorAuditorInventario {

    private fun normalizarTexto(raw: String): String {
        val sinTildes = Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return sinTildes.replace(Regex("\\s+"), " ").trim()
    }

    fun auditar(productos: List<PharmProduct>): ReporteAuditorInventario {
        val activos = productos.filter { it.activo }
        val hallazgos = mutableListOf<HallazgoInventario>()
        val idsConProblema = mutableSetOf<String>()

        // 1. Fichas de prueba (PRUEBA_ / TEST_) sin stock
        val pruebas = activos.filter { p ->
            val n = p.name.trim().uppercase()
            val stockTotal = p.stockFisico + p.stockBloqueado + p.stockPorRetirar
            (n.startsWith("PRUEBA_") || n.startsWith("TEST_") || n == "PRUEBA") &&
                stockTotal <= 0.001
        }
        if (pruebas.isNotEmpty()) {
            pruebas.forEach { idsConProblema.add(it.id) }
            hallazgos += HallazgoInventario(
                id = "prueba_auto",
                tipo = TipoHallazgoInventario.PRODUCTO_PRUEBA,
                titulo = if (pruebas.size == 1) {
                    "Ficha de prueba activa: ${pruebas.first().name}"
                } else {
                    "${pruebas.size} fichas de prueba activas sin stock"
                },
                detalle = "Están vacías y ensucian tu lista de catálogo. Puedo pausarlas sin borrar historial.",
                idsAfectados = pruebas.map { it.id },
                puedeCorregirAuto = true,
                etiquetaAccion = if (pruebas.size == 1) "Pausar ficha" else "Pausar todas"
            )
        }

        // 2. Categorías duplicadas por mayúsculas, tildes o espacios
        val gruposCat = mutableMapOf<String, MutableList<Pair<String, String>>>()
        activos.forEach { p ->
            val cat = p.category.trim()
            if (cat.isNotBlank() && !cat.equals("Sin categoría", ignoreCase = true)) {
                val key = normalizarTexto(cat)
                gruposCat.getOrPut(key) { mutableListOf() }.add(p.id to cat)
            }
        }
        gruposCat.forEach { (key, pares) ->
            val variantes = pares.map { it.second }.distinct()
            if (variantes.size >= 2) {
                val canonica = pares.groupingBy { it.second }.eachCount()
                    .entries
                    .sortedWith(
                        compareByDescending<Map.Entry<String, Int>> { it.value }
                            .thenByDescending { it.key.firstOrNull()?.isUpperCase() == true }
                    )
                    .first().key
                val paraCorregir = pares.filter { it.second != canonica }.map { it.first }.distinct()
                if (paraCorregir.isNotEmpty()) {
                    paraCorregir.forEach { idsConProblema.add(it) }
                    hallazgos += HallazgoInventario(
                        id = "cat_$key",
                        tipo = TipoHallazgoInventario.CATEGORIA_DUPLICADA,
                        titulo = "Categoría repetida: ${variantes.joinToString(" / ")}",
                        detalle = "Unificaré ${paraCorregir.size} producto(s) bajo \"$canonica\".",
                        idsAfectados = paraCorregir,
                        valorNuevo = canonica,
                        puedeCorregirAuto = true,
                        etiquetaAccion = "Unificar"
                    )
                }
            }
        }

        // 3. Productos duplicados por nombre exacto normalizado o mismo código de barras
        val porNombre = activos
            .filter { p ->
                val n = p.name.trim().uppercase()
                !n.startsWith("PRUEBA_") && !n.startsWith("TEST_")
            }
            .groupBy { normalizarTexto(it.name) }
        porNombre.forEach { (norm, lista) ->
            if (norm.isNotBlank() && lista.size >= 2) {
                lista.forEach { idsConProblema.add(it.id) }
                val conStock = lista.filter { (it.stockFisico + it.stockBloqueado) > 0.001 }
                val sinStock = lista.filter { (it.stockFisico + it.stockBloqueado) <= 0.001 }
                val puedeAuto = conStock.size == 1 && sinStock.isNotEmpty()
                hallazgos += HallazgoInventario(
                    id = "dup_nom_$norm",
                    tipo = TipoHallazgoInventario.PRODUCTO_DUPLICADO,
                    titulo = "Producto duplicado: ${lista.first().name} (${lista.size})",
                    detalle = if (puedeAuto) {
                        "${sinStock.size} ficha(s) están en 0 stock; puedo pausar la duplicada y dejar la que tiene stock."
                    } else {
                        "Hay ${lista.size} fichas con el mismo nombre. Conviene revisarlas para evitar errores en caja."
                    },
                    idsAfectados = if (puedeAuto) sinStock.map { it.id } else lista.map { it.id },
                    puedeCorregirAuto = puedeAuto,
                    etiquetaAccion = if (puedeAuto) "Pausar duplicado" else "Abrir",
                    tabDestino = 0
                )
            }
        }

        val porCodigo = mutableMapOf<String, MutableList<PharmProduct>>()
        activos.forEach { p ->
            val codigos = (listOf(p.code) + p.secondaryCodes)
                .map { it.trim() }
                .filter { it.isNotBlank() && it.length >= 4 }
                .distinct()
            codigos.forEach { cod ->
                porCodigo.getOrPut(cod) { mutableListOf() }.add(p)
            }
        }
        porCodigo.forEach { (cod, lista) ->
            if (lista.size >= 2 && lista.map { it.id }.distinct().size >= 2) {
                val unicos = lista.distinctBy { it.id }
                unicos.forEach { idsConProblema.add(it.id) }
                hallazgos += HallazgoInventario(
                    id = "dup_cod_$cod",
                    tipo = TipoHallazgoInventario.PRODUCTO_DUPLICADO,
                    titulo = "Código repetido ($cod): ${unicos.joinToString(" · ") { it.name }}",
                    detalle = "Al escanear este código en caja podría marcar otro producto.",
                    idsAfectados = unicos.map { it.id },
                    puedeCorregirAuto = false,
                    etiquetaAccion = "Revisar",
                    tabDestino = 4
                )
            }
        }

        // 4. Lotes vencidos con stock físico
        val conVencidos = activos.filter { p ->
            p.stockPorRetirar > 0.001 || p.lotes.any { lote ->
                val d = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
                d != null && d < 0 && (lote.cantidad > 0.001 || lote.cantidadBloqueada > 0.001)
            }
        }
        conVencidos.forEach { p ->
            idsConProblema.add(p.id)
            hallazgos += HallazgoInventario(
                id = "venc_${p.id}",
                tipo = TipoHallazgoInventario.LOTE_VENCIDO,
                titulo = "Lote vencido en ${p.name}",
                detalle = "Tiene existencias vencidas que no deben quedar en mostrador.",
                idsAfectados = listOf(p.id),
                puedeCorregirAuto = false,
                etiquetaAccion = "Resolver lote",
                tabDestino = 0
            )
        }

        // 5. Productos activos sin precio de venta
        val sinPrecio = activos.filter { it.salePrice <= 0.001 }
        sinPrecio.take(8).forEach { p ->
            idsConProblema.add(p.id)
            hallazgos += HallazgoInventario(
                id = "precio_${p.id}",
                tipo = TipoHallazgoInventario.SIN_PRECIO_VENTA,
                titulo = "Sin precio de venta: ${p.name}",
                detalle = "En caja aparecería sin precio hasta que lo configures.",
                idsAfectados = listOf(p.id),
                puedeCorregirAuto = false,
                etiquetaAccion = "Poner precio",
                tabDestino = 1
            )
        }

        // 6. Productos agotados con mínimo configurado y sin proveedor
        val sinProv = activos.filter { p ->
            p.stockFisico <= 0.001 &&
                p.minStock > 0 &&
                p.proveedorId.isBlank() &&
                (p.proveedor.isBlank() || p.proveedor.equals("Sin Proveedor", ignoreCase = true)) &&
                !p.name.uppercase().startsWith("PRUEBA_")
        }
        sinProv.take(6).forEach { p ->
            idsConProblema.add(p.id)
            hallazgos += HallazgoInventario(
                id = "prov_${p.id}",
                tipo = TipoHallazgoInventario.SIN_PROVEEDOR_O_COSTO,
                titulo = "Agotado sin proveedor: ${p.name}",
                detalle = "Está en 0 y aún no tiene proveedor asignado para pedir.",
                idsAfectados = listOf(p.id),
                puedeCorregirAuto = false,
                etiquetaAccion = "Ver demanda",
                tabDestino = 3
            )
        }

        val sanos = (activos.size - idsConProblema.size).coerceAtLeast(0)
        val resumenBueno = if (sanos == activos.size) {
            "Tus ${activos.size} productos activos están ordenados, con precio y sin duplicados."
        } else {
            "$sanos de ${activos.size} productos activos están en orden y listos para vender."
        }
        val resumenPendiente = if (hallazgos.isEmpty()) {
            "No encontré duplicados, categorías repetidas ni lotes vencidos."
        } else {
            val auto = hallazgos.count { it.puedeCorregirAuto }
            if (auto > 0) {
                "Encontré ${hallazgos.size} punto(s) por revisar ($auto corregible(s) en 1 toque)."
            } else {
                "Encontré ${hallazgos.size} punto(s) para revisar."
            }
        }

        return ReporteAuditorInventario(
            totalProductos = productos.size,
            productosActivos = activos.size,
            productosSanos = sanos,
            hallazgos = hallazgos,
            resumenBueno = resumenBueno,
            resumenPendiente = resumenPendiente
        )
    }
}
