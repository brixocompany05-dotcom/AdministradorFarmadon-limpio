package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.ResumenCajaHoy
import java.util.Locale
internal object CerebroLocalChatbot {
    /**
     * Respuesta determinista de caja: 2-3 líneas, números de punteros reales.
     * Las líneas de comprobantes solo salen si la persona tiene el módulo
     * de Facturación asignado (`verComprobantes`).
     */
    fun construirRespuestaCaja(
        r: ResumenCajaHoy,
        idResp: String,
        verComprobantes: Boolean = true,
        verVentas: Boolean = true
    ): MensajeChatInventario {
        val simbolo = MonedaHelper.simboloMoneda()
        fun fmt(v: Double): String = "$simbolo ${String.format(Locale.US, "%.2f", v)}"
        val texto = buildString {
            // Sin Ventas/dinero (respuesta solo de comprobantes) ninguna
            // línea de arqueo sale, ni siquiera «no hay caja abierta».
            if (verVentas) {
                if (r.cajaAbiertaHoy) {
                    append("Hoy van ${fmt(r.totalVentasHoy)} en ${r.cantidadVentasHoy} ventas.")
                    append("\nEn efectivo debería haber ${fmt(r.efectivoEsperado)}.")
                    if (r.nombresHoy.size > 1) {
                        append("\nTurnos abiertos: ${r.nombresHoy.joinToString(", ")}.")
                    }
                } else {
                    append("No hay ninguna caja abierta hoy.")
                    if (r.cantidadVentasHoy > 0) {
                        append("\nHoy se vendieron ${fmt(r.totalVentasHoy)} en ${r.cantidadVentasHoy} ventas (turno ya cerrado).")
                    }
                }
                if (r.nombresSinCerrar.isNotEmpty()) {
                    append("\nOjo: ${r.nombresSinCerrar.size} turno(s) sin cerrar de un día anterior (${r.nombresSinCerrar.joinToString(", ")}). Cíerralo(s) en Caja.")
                }
            }
            if (verComprobantes && r.faltantesEmitir > 0) {
                append("\nTe faltan ${r.faltantesEmitir} comprobante(s) por emitir.")
            }
            if (verComprobantes && r.rechazados > 0) {
                append("\nOjo: ${r.rechazados} rechazado(s) por revisar en Facturación.")
            }
        }
        val textoFinal = texto.ifBlank {
            "Hoy no tienes comprobantes por emitir ni rechazados."
        }
        return MensajeChatInventario(
            id = idResp,
            esUsuario = false,
            texto = textoFinal,
            textoVoz = textoFinal
        )
    }

    /**
     * Respuestas locales deterministas para las preguntas de conteo/lista y
     * para los chips propios: salen de los datos en vivo ya presentes en
     * pantalla (sin red, en milisegundos) y los chips de pedido devuelven
     * siempre una propuesta concreta — nunca el bucle de repetir la misma
     * pregunta. Lo que no encaja aquí devuelve null y sigue a Gemini.
     */
    fun responderLocal(
        mensajeUsuario: String,
        productos: List<PharmProduct>,
        reporte: ReporteAuditorInventario,
        idResp: String,
        precioWebRef: PrecioWeb? = null
    ): MensajeChatInventario? {
        val msg = ChatbotInventarioGemini.norm(mensajeUsuario)
        if (msg.isBlank()) return null

        val activos = productos.filter { it.activo }
        val simbolo = MonedaHelper.simboloMoneda()

        fun respuesta(
            texto: String,
            relacionados: List<PharmProduct> = emptyList(),
            opciones: List<String> = emptyList(),
            propuesta: PropuestaAccionChatbot? = null
        ) = MensajeChatInventario(
            id = idResp,
            esUsuario = false,
            texto = texto,
            textoVoz = texto,
            propuesta = propuesta,
            productosRelacionados = relacionados,
            // Sin el módulo de Compras, ni los botones de pedido/proveedor
            // nuevo se ofrecen: nadie toca lo que su rol no le asignó.
            opcionesRapidas = if (ChatbotInventarioGemini.tieneModulo(PermisosChatbot.MODULO_COMPRAS)) {
                opciones
            } else {
                opciones.filterNot { opt ->
                    val o = ChatbotInventarioGemini.norm(opt)
                    o.contains("pedido") || o.startsWith("pedir") || o.contains("crear proveedor")
                }
            }
        )

        fun fmtPrecio(v: Double): String = "$simbolo ${String.format(Locale.US, "%.2f", v)}"

        fun lineaWeb(pw: PrecioWeb): String {
            val rango = if (pw.min == pw.max) fmtPrecio(pw.min) else "${fmtPrecio(pw.min)} – ${fmtPrecio(pw.max)}"
            return if (pw.fuentes.isEmpty()) {
                "En internet: $rango."
            } else {
                "En internet: $rango (${pw.fuentes.joinToString(", ")})."
            }
        }

        fun esSinProveedor(p: PharmProduct): Boolean =
            p.proveedorId.isBlank() &&
                (p.proveedor.isBlank() || p.proveedor.equals("Sin Proveedor", ignoreCase = true))

        fun pedidoPorCriterio(
            candidatos: List<PharmProduct>,
            cantidadesSugeridas: Map<String, Int> = emptyMap(),
            fraseInicial: String? = null
        ): MensajeChatInventario {
            if (candidatos.isEmpty()) {
                return respuesta("No hay productos en ese criterio ahora mismo. Tu inventario está cubierto en ese punto.")
            }
            val conProveedor = candidatos.filter { !esSinProveedor(it) }
            val sinProveedor = candidatos.filter { esSinProveedor(it) }
            if (conProveedor.isNotEmpty()) {
                val texto = if (fraseInicial != null) {
                    if (sinProveedor.isEmpty()) fraseInicial
                    else "$fraseInicial ${sinProveedor.size} quedaron sin proveedor."
                } else if (sinProveedor.isEmpty()) {
                    "Preparé ${conProveedor.size} producto(s) para pedir."
                } else {
                    "Preparé ${conProveedor.size} producto(s) para pedir. ${sinProveedor.size} quedaron sin proveedor."
                }
                return respuesta(
                    texto = texto,
                    propuesta = PropuestaAccionChatbot(
                        tipo = TipoAccionChatbot.ARMAR_PEDIDO,
                        resumenConfirmacion = texto,
                        idsProductos = conProveedor.map { it.id },
                        nombresProductos = conProveedor.map { it.name },
                        cantidadesPorId = conProveedor.associate { p ->
                            p.id to (cantidadesSugeridas[p.id] ?: maxOf(1, p.minStock - p.stock))
                        }
                    )
                )
            }
            val proveedoresReales = activos.map { it.proveedor.trim() }
                .filter { it.isNotBlank() && !it.equals("Sin Proveedor", ignoreCase = true) }
                .distinct()
                .take(6)
            return if (sinProveedor.size == 1) {
                respuesta(
                    texto = "¿A cuál proveedor asignamos a ${sinProveedor.first().name}?",
                    opciones = proveedoresReales.take(5) + "Crear proveedor nuevo"
                )
            } else {
                respuesta(
                    texto = "Esos ${sinProveedor.size} productos están sin proveedor. ¿A cuál le asignamos proveedor primero?",
                    opciones = sinProveedor.take(3).map { it.name }
                )
            }
        }

        // 1) Pedido por criterio (chips propios y texto equivalente): directo a propuesta.
        val pideAgotados = msg == "productos agotados" || msg == "armar pedido con agotados" ||
            (msg.contains("pedido") && (msg.contains("agotado") || msg.contains("sin stock")))
        val pideMinimo = msg == "stock en minimo" ||
            (msg.contains("pedido") && msg.contains("minimo"))
        val pideReponer = msg == "todos por reponer" ||
            (msg.contains("pedido") && msg.contains("reponer"))
        val pideAcaban = msg.contains("pedir") && msg.contains("acab")
        // Todo pedido es del módulo de Compras: sin la asignación, se corta
        // antes de armar propuesta alguna (los chips caen siempre aquí).
        if ((pideAgotados || pideMinimo || pideReponer || pideAcaban ||
                (msg.contains("pedido") && (msg.contains("del dia") || msg.contains("de hoy")))) &&
            !ChatbotInventarioGemini.tieneModulo(PermisosChatbot.MODULO_COMPRAS)
        ) {
            return respuesta(
                texto = PermisosChatbot.mensajeSinPermiso(CapacidadChatbot.COMPRAS),
                opciones = listOf("Resumen del inventario", "Por vencer")
            )
        }
        if (pideAcaban) {
            val candidatos = activos.filter { p ->
                p.stockFisico <= 0.001 || ((p.diasAutonomia ?: Int.MAX_VALUE) <= 7)
            }
            val sugeridas = candidatos.associate { p ->
                p.id to (p.cantidadSugeridaCompra ?: maxOf(1, p.minStock - p.stock))
            }
            return pedidoPorCriterio(
                candidatos,
                cantidadesSugeridas = sugeridas,
                fraseInicial = "Preparé el pedido de lo que se está acabando:"
            )
        }
        val pideDia = msg.contains("pedido") && (msg.contains("del dia") || msg.contains("de hoy"))
        if (pideDia) {
            // Pedido del día = lo que falta + lo que está en mínimo + lo que
            // se acaba esta semana, con cantidades por rotación real.
            val candidatos = activos.filter { p ->
                p.stockFisico <= 0.001 ||
                    (p.minStock > 0 && p.stock <= p.minStock) ||
                    ((p.diasAutonomia ?: Int.MAX_VALUE) <= 7)
            }
            val sugeridas = candidatos.associate { p ->
                val porRotacion = p.cantidadSugeridaCompra ?: 0
                val porMinimo = maxOf(0, p.minStock - p.stock)
                p.id to maxOf(1, porRotacion, porMinimo)
            }
            return pedidoPorCriterio(
                candidatos,
                cantidadesSugeridas = sugeridas,
                fraseInicial = "Preparé el pedido del día: lo que falta, lo que está en mínimo y lo que se acaba esta semana."
            )
        }
        if (pideAgotados || pideMinimo || pideReponer) {
            val candidatos = activos.filter { p ->
                when {
                    pideAgotados -> p.stockFisico <= 0.001
                    pideMinimo -> p.minStock > 0 && p.stock <= p.minStock
                    else -> p.stockFisico <= 0.001 || (p.minStock > 0 && p.stock <= p.minStock)
                }
            }
            return pedidoPorCriterio(candidatos)
        }

        // Órdenes de acción jamás las secuestra una rama informativa: van
        // a Gemini a proponer la acción validada. (P. ej. "ingresa 1 frasco,
        // vence 12/2028" NO es una consulta de vencimientos, y "saca el
        // lote que está por vencer" tampoco.)
        val esOrdenAccion = listOf(
            // "entra" a secas NO: está dentro de "inventario" y secuestraba
            // toda consulta local que nombrara al inventario.
            "ingresa", "ingresar", "ingres", "entrar", "entran", "entrando", "sin compra", "saca", "sacar", "retira", "retirar",
            "reten", "libera", "ajusta", "ajustar", "ajust", "de baja", "devolver", "devuelve",
            "canjea", "canjear", "prioriza", "priorizar", "elimina", "eliminar"
        ).any { msg.contains(it) }
        if (esOrdenAccion) return null

        // 2a) Lo que se va a acabar: autonomía por rotación real (30 días).
        // Es una CONSULTA: solo informa. El pedido se carga cuando lo piden.
        val preguntaPorAcabarse = listOf(
            "a acabar", "acabarse", "acabando", "quedarse sin", "se acaba esta semana", "se acaba pronto", "se acaba hoy", "se acaba ya"
        ).any { msg.contains(it) }
        if (preguntaPorAcabarse) {
            val proximos = activos
                .mapNotNull { p -> p.diasAutonomia?.let { dias -> p to dias } }
                .filter { (_, dias) -> dias <= 7 }
                .sortedBy { (_, dias) -> dias }
            if (proximos.isEmpty()) {
                return respuesta("Ningún producto medido se queda sin stock esta semana. Los que no tienen ventas recientes no se pueden proyectar todavía.")
            }
            return respuesta(
                texto = "Estos se acaban esta semana al ritmo de venta actual:\n" +
                    proximos.take(8).joinToString("\n") { (p, dias) ->
                        "• ${p.name} (${p.stockHumanReadable.ifBlank { "${p.stock} und" }} · ~$dias días)"
                    },
                relacionados = proximos.take(5).map { (p, _) -> p },
                opciones = listOf("Pedir los que se acaban", "Resumen del inventario")
            )
        }

        // 2) Conteos y listas cortas.
        val sinStock = activos.filter { it.stockFisico <= 0.001 }
        if ((msg.contains("sin stock") || msg.contains("agotado")) &&
            (msg.contains("cuant") || msg.contains("hay") || msg.contains("cuales") || msg.contains("lista"))
        ) {
            return respuesta(
                texto = if (sinStock.isEmpty()) {
                    "No tienes productos sin stock ahora mismo."
                } else {
                    if (sinStock.size == 1) {
                        "Hay 1 producto sin stock en esta sede."
                    } else {
                        "Hay ${sinStock.size} productos sin stock en esta sede."
                    }
                },
                relacionados = sinStock.take(5),
                opciones = listOf("Armar pedido con agotados", "Por vencer", "Resumen del inventario")
            )
        }

        if (msg.contains("sin precio")) {
            val sinPrecio = activos.filter { it.salePrice <= 0.001 }
            return respuesta(
                texto = if (sinPrecio.isEmpty()) {
                    "Todos tus productos activos tienen precio de venta."
                } else {
                    "Hay ${sinPrecio.size} producto${if (sinPrecio.size == 1) "" else "s"} sin precio de venta:\n" +
                        sinPrecio.take(5).joinToString("\n") { "• ${it.name}" }
                },
                relacionados = sinPrecio.take(5),
                opciones = listOf("Productos agotados", "Resumen del inventario")
            )
        }

        if (msg.contains("venc")) {
            val ahoraMs = System.currentTimeMillis()
            val en30Dias = ahoraMs + 30L * 24L * 60L * 60L * 1000L
            val proximos = activos.filter { p ->
                p.stockFisico > 0.001 &&
                    ((p.expiryTimestamp in 1..en30Dias) || p.status == "Por vencer")
            }.sortedBy { it.expiryTimestamp }.take(5)
            return respuesta(
                texto = if (proximos.isEmpty()) {
                    "Ningún producto con stock vence en los próximos 30 días."
                } else {
                    "Estos vencen pronto:\n" + proximos.joinToString("\n") { p ->
                        "• ${p.name} (${p.expiryDate.ifBlank { "sin fecha" }})"
                    }
                },
                relacionados = proximos,
                opciones = listOf("Productos agotados", "Resumen del inventario")
            )
        }

        if (msg.contains("duplicad") || msg.contains("repetid")) {
            val dups = reporte.hallazgos.filter { it.tipo == TipoHallazgoInventario.PRODUCTO_DUPLICADO }
            val rel = dups.flatMap { h -> activos.filter { it.id in h.idsAfectados } }.distinctBy { it.id }.take(5)
            return respuesta(
                texto = if (dups.isEmpty()) {
                    "No encontré productos ni categorías duplicados."
                } else {
                    "Encontré ${dups.size} caso(s) duplicado(s):\n" +
                        dups.take(5).joinToString("\n") { "• ${it.titulo}" }
                },
                relacionados = rel
            )
        }

        if (msg.contains("vale") && msg.contains("inventario") || msg == "valor y stock") {
            // El valor a costo es dinero: misma puerta que los costos en ficha.
            if (!ChatbotInventarioGemini.puedeCostos()) {
                return respuesta(
                    texto = PermisosChatbot.mensajeSinPermiso(CapacidadChatbot.COSTOS),
                    opciones = listOf("Resumen del inventario", "Por vencer")
                )
            }
            val total = activos.sumOf { (it.stockFisico * it.purchasePrice).coerceAtLeast(0.0) }
            val enMinimo = activos.count { it.minStock > 0 && it.stock <= it.minStock }
            return respuesta(
                texto = "Tu stock vale ${fmtPrecio(total)} a costo en ${activos.size} productos activos. " +
                    "Sin stock: ${sinStock.size} · En mínimo: $enMinimo.",
                opciones = listOf("Armar pedido con agotados", "Por vencer")
            )
        }

        if (msg.contains("resumen") || msg.contains("como esta") || msg.contains("estado del inventario")) {
            return respuesta(
                texto = "${reporte.resumenBueno} ${reporte.resumenPendiente}",
                opciones = listOf("Productos agotados", "Por vencer", "Sin precio")
            )
        }

        // 3) Precio o stock de UN producto detectado en la pregunta.
        val detectado = ChatbotInventarioGemini.detectarProductosParaInvestigar(mensajeUsuario, activos)
            .firstOrNull()
            ?.let { id -> activos.firstOrNull { it.id == id } }
        if (detectado != null && (msg.contains("donde esta") || msg.contains("ubicac"))) {
            return respuesta(
                texto = if (detectado.ubicacion.isNotBlank()) {
                    "${detectado.name} está en ${detectado.ubicacion}."
                } else {
                    "${detectado.name} no tiene ubicación registrada en su ficha."
                },
                relacionados = listOf(detectado)
            )
        }
        if (detectado != null && msg.contains("proveedor")) {
            val provNombre = detectado.proveedor.trim()
            return if (provNombre.isNotBlank() && !provNombre.equals("Sin Proveedor", ignoreCase = true)) {
                respuesta(
                    texto = "${detectado.name} se compra a $provNombre.",
                    relacionados = listOf(detectado)
                )
            } else {
                respuesta(
                    texto = "${detectado.name} no tiene proveedor asignado todavía.",
                    relacionados = listOf(detectado),
                    opciones = listOf("Crear proveedor nuevo", "Productos agotados")
                )
            }
        }
        // Sugerencia de precio: UNA sola recomendación equilibrada (quien
        // pregunta no quiere un menú que pensar). Piso sano desde el costo
        // real y, si hay mercado web, su punto medio por encima del piso.
        val esRecomendacionPrecio = msg.contains("recomiendas") || msg.contains("recomendar") ||
            msg.contains("pongo") || msg.contains("ponerle") || msg.contains("le pongo") ||
            msg.contains("a cuanto lo vendo") || msg.contains("cuanto lo vendo") ||
            msg.contains("precio justo") || (msg.contains("precio") && msg.contains("suger"))
        if (detectado != null && esRecomendacionPrecio) {
            // Recomendar precio vive del costo y termina cambiándolo: en la
            // ficha eso pide el mismo permiso. Sin él, ni costo ni margen.
            if (!ChatbotInventarioGemini.puedeCostos()) {
                return respuesta(
                    texto = PermisosChatbot.mensajeSinPermiso(CapacidadChatbot.COSTOS)
                )
            }
            val costoRef = detectado.costosCompraPresentacion.values
                .filter { it.costo > 0 }
                .maxByOrNull { it.fechaMs }
                ?: if (detectado.purchasePrice > 0) {
                    com.app.administradorfarmadon.inventario.compartido.modelo.CostoCompraPresentacion(
                        costo = detectado.purchasePrice
                    )
                } else {
                    null
                }
            if (costoRef == null) {
                val textoSinCosto = "${detectado.name}: todavía no tienes un costo registrado para sugerirte un precio."
                return respuesta(
                    texto = if (precioWebRef != null) "$textoSinCosto\n${lineaWeb(precioWebRef)}" else textoSinCosto,
                    relacionados = emptyList()
                )
            }
            fun redondeoAmable(valor: Double): Double = kotlin.math.ceil(valor * 2.0) / 2.0
            val pisoCosto = redondeoAmable(costoRef.costo / (1.0 - 0.30))
            val puntoMedioWeb = precioWebRef?.let { (it.min + it.max) / 2.0 }
            // Techo sano: el mercado nunca dispara el precio a lo absurdo
            // (máx. +25% sobre el precio actual si ya tiene precio).
            val techoSano = if (detectado.salePrice > 0) {
                maxOf(pisoCosto, detectado.salePrice * 1.25)
            } else {
                Double.MAX_VALUE
            }
            val recomendado = redondeoAmable(
                minOf(maxOf(pisoCosto, puntoMedioWeb ?: pisoCosto), techoSano)
            )
            val margenRecomendado = ((recomendado - costoRef.costo) / recomendado * 100).toInt()
            val yaEstaBien = detectado.salePrice > 0 &&
                kotlin.math.abs(detectado.salePrice - recomendado) < 0.01
            val textoSugerencia = buildString {
                append(detectado.name)
                append("\nTu costo: ${fmtPrecio(costoRef.costo)}")
                if (costoRef.fechaLegible.isNotBlank()) {
                    append(" (${costoRef.proveedorNombre.ifBlank { "última compra" }} · ${costoRef.fechaLegible.substringBefore(" ")})")
                }
                append("\nTu precio de venta hoy: ${if (detectado.salePrice > 0) fmtPrecio(detectado.salePrice) else "sin precio"}")
                if (precioWebRef != null) append("\n${lineaWeb(precioWebRef)}")
                if (yaEstaBien) {
                    append("\nDéjalo a ${fmtPrecio(recomendado)} · ya está bien puesto (${margenRecomendado}% de ganancia)")
                } else {
                    append("\nRecomiendo ${fmtPrecio(recomendado)} · ${margenRecomendado}% de ganancia")
                }
            }
            val sufijoPresentacion = detectado.presentation.trim()
                .takeIf { it.isNotBlank() }
                ?.let { " ($it)" }
                .orEmpty()
            return respuesta(
                texto = textoSugerencia,
                relacionados = emptyList(),
                opciones = if (yaEstaBien) {
                    emptyList()
                } else {
                    listOf("Ponle ${fmtPrecio(recomendado)} a ${detectado.name}$sufijoPresentacion")
                }
            )
        }
        if (detectado != null && (msg.contains("precio") || msg.contains("cuesta") || msg.contains("valor"))) {
            val empaque = detectado.empaque.ifBlank { detectado.presentation }
            return respuesta(
                texto = if (detectado.salePrice > 0) {
                    "${detectado.name} cuesta ${fmtPrecio(detectado.salePrice)}" +
                        if (empaque.isNotBlank()) " en su presentación de ${empaque.lowercase()}." else "."
                } else {
                    "${detectado.name} todavía no tiene precio de venta."
                },
                relacionados = listOf(detectado)
            )
        }
        if (detectado != null && (msg.contains("stock") || msg.contains("queda") || msg.contains("disponible"))) {
            return respuesta(
                texto = "${detectado.name}: ${detectado.stockHumanReadable.ifBlank { "${detectado.stock} und" }} disponibles.",
                relacionados = listOf(detectado)
            )
        }

        return null
    }
}
