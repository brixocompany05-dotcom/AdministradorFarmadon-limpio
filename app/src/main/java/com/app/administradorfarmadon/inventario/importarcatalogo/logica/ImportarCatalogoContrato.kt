package com.app.administradorfarmadon.inventario.importarcatalogo.logica

import com.app.administradorfarmadon.inventario.compartido.datos.ProductoInventario
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CrearContrato
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.JerarquiaEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.logica.PresentacionContrato
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.google.firebase.firestore.DocumentSnapshot

/**
 * Ficha de origen ya normalizada para copiarse a otra sede.
 *
 * Es una lectura de la ficha real, nunca una invención: conserva la identidad
 * comercial y las presentaciones, pero deja fuera stock, lotes, costos,
 * proveedor, ubicación y movimientos.
 */
data class ProductoImportable(
    val id: String,
    val nombre: String,
    val principioActivo: String,
    val laboratorio: String,
    val principiosActivos: List<PrincipioActivoProducto>,
    val concentracion: String,
    val concentracionUnidad: String,
    val formaFarmaceutica: String,
    val registroSanitario: String,
    val codigoBarras: String,
    val tipoProducto: String,
    val categoriaNombre: String,
    val categoriaId: String,
    val empaque: String,
    val contenido: String,
    val contenidoUnidad: String,
    val requiereReceta: Boolean,
    val esRefrigerado: Boolean,
    val permiteFraccionar: Boolean,
    val clasificacionControl: String,
    val condicionComercial: String,
    val presentaciones: List<PresentacionProducto>,
    val presentacionPrincipalId: String,
    val precioVenta: Double,
    val stockMinimoBase: Double,
    val diasAlertaVencimiento: Int,
    val fefoAutomatico: Boolean,
    val unidadVisualInventario: String,
    val codigosSecundarios: List<String>,
    val activo: Boolean
) {
    /** Una ficha sin estos datos no puede nacer con la misma forma que las demás. */
    val completa: Boolean
        get() = nombre.isNotBlank() &&
            categoriaNombre.isNotBlank() &&
            empaque.isNotBlank() &&
            contenido.isNotBlank() &&
            contenidoUnidad.isNotBlank()
}

/** Presentaciones listas para el contrato de creación. */
data class PresentacionesImportadas(
    val principalId: String,
    val mapas: List<Map<String, Any>>,
    val precioVenta: Double
)

/**
 * Reglas puras de la importación de catálogo entre sedes de la misma farmacia.
 *
 * No toca Firebase: recibe documentos reales, los normaliza y decide si una
 * ficha se puede crear, ya existe o choca con otra. Así la pantalla y el
 * repositorio usan exactamente la misma verdad.
 */
object ImportarCatalogoContrato {

    /**
     * Convierte el documento de una sede hermana en una ficha importable.
     *
     * Usa el lector canónico del inventario ([ProductoParser]) para no crear un
     * segundo criterio de lectura. Devuelve null solo si el documento no es una
     * ficha legible.
     *
     * @param doc Documento real de `.../inventario/{productoId}`.
     * @return Ficha normalizada, o null si no se puede leer.
     */
    fun desdeDocumento(doc: DocumentSnapshot): ProductoImportable? {
        if (!doc.exists()) return null
        val molde = ProductoParser.parseToMolde(doc) ?: return null
        return desdeMolde(doc, molde)
    }

    private fun desdeMolde(doc: DocumentSnapshot, molde: MoldeProductos): ProductoImportable {
        val tipo = molde.tipoProducto.trim().uppercase().ifBlank {
            if (molde.principioActivo.isNotBlank() || molde.formaFarmaceutica.isNotBlank()) {
                "MEDICAMENTO"
            } else {
                "GENERAL"
            }
        }
        val condicion = molde.condicionComercial.trim().uppercase().ifBlank {
            if (tipo == "GENERICO" || molde.nombre.contains("gener", ignoreCase = true)) {
                "GENERICO"
            } else {
                "COMERCIAL"
            }
        }
        val dosisTexto = molde.concentracionFarmaceutica.trim()
        val (dosisValor, dosisUnidad) = CatalogoFarmaceutico.separarDosis(dosisTexto)
        val concentracion = doc.getString("concentracion")?.trim().orEmpty().ifBlank { dosisValor }
        val concentracionUnidad = doc.getString("concentracionUnidad")?.trim().orEmpty().ifBlank { dosisUnidad }

        val precioRaiz = (doc.get("precioVenta") as? Number)?.toDouble()
            ?: (doc.get("precio") as? Number)?.toDouble()
            ?: 0.0
        val principalId = molde.presentacionPrincipalId.trim()
        val presentacionPrincipal = molde.presentaciones.firstOrNull {
            it.presentacionId == principalId
        } ?: molde.presentaciones.firstOrNull()
        val precioPrincipal = presentacionPrincipal?.precioventa?.takeIf { it.isFinite() && it > 0.0 }
            ?: precioRaiz.takeIf { it.isFinite() && it > 0.0 }
            ?: molde.presentaciones.firstOrNull()?.precioventa?.takeIf { it.isFinite() && it > 0.0 }
            ?: 0.0

        return ProductoImportable(
            id = doc.id,
            nombre = molde.nombre.trim(),
            principioActivo = molde.principioActivo.trim(),
            laboratorio = molde.laboratorio.trim(),
            principiosActivos = molde.principiosActivos,
            concentracion = concentracion,
            concentracionUnidad = concentracionUnidad,
            formaFarmaceutica = molde.formaFarmaceutica.trim(),
            registroSanitario = molde.registroSanitario.trim(),
            codigoBarras = molde.codigo.trim(),
            tipoProducto = tipo,
            categoriaNombre = molde.categoriaNombre.trim(),
            categoriaId = molde.categoriaId.trim(),
            empaque = molde.empaque.trim(),
            contenido = molde.contenido.trim(),
            contenidoUnidad = molde.contenidoUnidad.trim(),
            requiereReceta = molde.requiereReceta,
            esRefrigerado = molde.temperaturaAlmacenamiento.contains("REFRIG", ignoreCase = true),
            permiteFraccionar = molde.permiteFraccionar,
            clasificacionControl = molde.clasificacionControl.trim().ifBlank { "VENTA_LIBRE" },
            condicionComercial = condicion,
            presentaciones = molde.presentaciones,
            presentacionPrincipalId = principalId,
            precioVenta = precioPrincipal.coerceAtLeast(0.0),
            stockMinimoBase = molde.stockMinimoBase
                .takeIf { it.isFinite() && it > 0.0 }
                ?.coerceAtLeast(0.0)
                ?: 0.0,
            diasAlertaVencimiento = molde.diasAlertaVencimiento,
            fefoAutomatico = molde.fefoAutomatico,
            unidadVisualInventario = doc.getString("unidadVisualInventario")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: molde.empaque.trim(),
            codigosSecundarios = molde.codigosSecundarios,
            activo = molde.activo
        )
    }

    /**
     * Huella de identidad canónica, igual a la que usa el alta de productos.
     *
     * @param producto Ficha normalizada.
     * @return Clave que distingue un producto de otro.
     */
    fun claveIdentidad(producto: ProductoImportable): String =
        IdentidadProductoHelper.claveIdentidad(
            nombre = producto.nombre,
            empaque = producto.empaque,
            contenido = producto.contenido,
            unidad = producto.contenidoUnidad,
            medida = "${producto.contenido} ${producto.contenidoUnidad}".trim(),
            laboratorio = producto.laboratorio,
            dosis = producto.concentracion,
            dosisUnidad = producto.concentracionUnidad,
            formaFarmaceutica = producto.formaFarmaceutica,
            tipoProducto = producto.tipoProducto,
            condicionComercial = producto.condicionComercial
        )

    /**
     * Códigos que identifican la ficha: raíz, secundarios, presentaciones y
     * etiquetas viejas. Sirven para detectar choques antes de crear.
     *
     * @param producto Ficha normalizada.
     * @return Códigos limpios, sin vacíos ni repetidos.
     */
    fun codigos(producto: ProductoImportable): List<String> {
        val codigos = buildList {
            add(producto.codigoBarras)
            addAll(producto.codigosSecundarios)
            producto.presentaciones.forEach { presentacion ->
                add(presentacion.codigoBarras)
                addAll(presentacion.codigosAnteriores)
            }
        }
        return codigos
            .map { CodigoBarraHelper.limpiar(it) }
            .filter { it.isNotBlank() }
            .distinct()
    }

    /**
     * Arma las presentaciones canónicas que se guardarán en la sede destino.
     *
     * Conserva nombre, envase, contenido, unidad, códigos y precio de venta de
     * cada presentación. No toca stock ni lotes porque no viven aquí.
     *
     * @param producto Ficha normalizada.
     * @return Presentaciones listas y el precio de la principal.
     */
    fun presentaciones(producto: ProductoImportable): PresentacionesImportadas {
        if (producto.presentaciones.isEmpty()) {
            val cantidad = producto.contenido.replace(',', '.').toDoubleOrNull() ?: 1.0
            val unica = PresentacionContrato.mapaPresentacion(
                presentacionId = "principal",
                nombre = CrearContrato.nombrePresentacion(
                    producto.empaque,
                    cantidad,
                    producto.contenidoUnidad
                ),
                empaque = producto.empaque,
                cantidad = cantidad,
                unidadMedida = producto.contenidoUnidad,
                codigoBarras = producto.codigoBarras,
                precioventa = producto.precioVenta.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
            )
            return PresentacionesImportadas(
                principalId = "principal",
                mapas = listOf(unica),
                precioVenta = producto.precioVenta.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
            )
        }

        val principalFuente = producto.presentacionPrincipalId.trim()
        val usados = mutableSetOf<String>()
        var principalFinal = ""
        val mapas = producto.presentaciones.mapIndexed { indice, presentacion ->
            val baseId = presentacion.presentacionId.trim().ifBlank {
                if (indice == 0) "principal" else "pres_${indice + 1}"
            }
            var id = baseId
            var sufijo = 2
            while (!usados.add(id)) {
                id = "${baseId}_$sufijo"
                sufijo++
            }
            val esPrincipal = id == principalFuente ||
                (principalFuente.isBlank() && indice == 0)
            if (esPrincipal) principalFinal = id
            val precio = when {
                presentacion.precioventa.isFinite() && presentacion.precioventa > 0.0 ->
                    presentacion.precioventa
                esPrincipal && producto.precioVenta.isFinite() && producto.precioVenta > 0.0 ->
                    producto.precioVenta
                else -> 0.0
            }
            val mapa = PresentacionContrato.mapaPresentacion(
                presentacionId = id,
                nombre = CrearContrato.nombrePresentacionVisible(
                    presentacion.nombre,
                    presentacion.empaque.ifBlank { producto.empaque },
                    presentacion.cantidad,
                    presentacion.unidadMedida.ifBlank { producto.contenidoUnidad }
                ),
                empaque = presentacion.empaque.ifBlank { producto.empaque },
                cantidad = presentacion.cantidad.takeIf { it > 0.0 } ?: 1.0,
                unidadMedida = presentacion.unidadMedida.ifBlank { producto.contenidoUnidad },
                codigoBarras = presentacion.codigoBarras,
                precioventa = precio,
                presentacionPadreId = presentacion.presentacionPadreId,
                esSoloConteo = presentacion.esSoloConteo
            ).toMutableMap()
            if (presentacion.codigosAnteriores.isNotEmpty()) {
                mapa["codigosAnteriores"] = presentacion.codigosAnteriores
            }
            mapa as Map<String, Any>
        }

        val principal = principalFinal.ifBlank {
            (mapas.firstOrNull()?.get("presentacionId") as? String).orEmpty()
        }
        val precioPrincipal = mapas.firstOrNull { it["presentacionId"] == principal }
            ?.get("precioventa") as? Number
        return PresentacionesImportadas(
            principalId = principal,
            mapas = mapas,
            precioVenta = (precioPrincipal?.toDouble() ?: producto.precioVenta)
                .takeIf { it.isFinite() }
                ?.coerceAtLeast(0.0)
                ?: 0.0
        )
    }

    /**
     * Producto de alta para la sede destino. No incluye stock, lotes ni costos.
     *
     * @param producto Ficha normalizada.
     * @param clienteId Farmacia dueña.
     * @return Producto listo para la puerta canónica de creación.
     */
    fun productoInventario(producto: ProductoImportable, clienteId: String): ProductoInventario =
        ProductoInventario(
            clienteId = clienteId,
            nombre = producto.nombre,
            principioActivo = producto.principioActivo,
            laboratorio = producto.laboratorio,
            principiosActivos = producto.principiosActivos,
            concentracion = producto.concentracion,
            concentracionUnidad = producto.concentracionUnidad,
            formaFarmaceutica = producto.formaFarmaceutica,
            registroSanitario = producto.registroSanitario,
            codigoBarras = producto.codigoBarras,
            tipoProducto = producto.tipoProducto,
            categoriaId = producto.categoriaId,
            categoriaNombre = producto.categoriaNombre,
            proveedorId = "",
            proveedorNombre = "",
            empaque = producto.empaque,
            contenido = producto.contenido,
            contenidoUnidad = producto.contenidoUnidad,
            requiereReceta = producto.requiereReceta,
            esRefrigerado = producto.esRefrigerado,
            permiteFraccionar = producto.permiteFraccionar,
            clasificacionControl = producto.clasificacionControl,
            condicionComercial = producto.condicionComercial,
            estado = "ACTIVO"
        )

    /**
     * Configuración que viaja al contrato de creación con presentaciones y precios.
     *
     * @param producto Ficha normalizada.
     * @param sedeOrigenId Sede de donde se copia.
     * @param sedeOrigenNombre Nombre visible de la sede de origen.
     * @return Configuración lista para [CrearContrato.paqueteCreacion].
     */
    fun configuracionImportacion(
        producto: ProductoImportable,
        sedeOrigenId: String,
        sedeOrigenNombre: String
    ): CrearContrato.ConfiguracionImportacion {
        errorPresentaciones(producto)?.let { throw IllegalArgumentException(it) }
        val presentaciones = presentaciones(producto)
        return CrearContrato.ConfiguracionImportacion(
            sedeOrigenId = sedeOrigenId,
            sedeOrigenNombre = sedeOrigenNombre,
            productoOrigenId = producto.id,
            presentacionPrincipalId = presentaciones.principalId,
            presentaciones = presentaciones.mapas,
            precioVenta = presentaciones.precioVenta,
            stockMinimoBase = producto.stockMinimoBase,
            codigosSecundarios = producto.codigosSecundarios,
            diasAlertaVencimiento = producto.diasAlertaVencimiento,
            fefoAutomatico = producto.fefoAutomatico,
            unidadVisualInventario = producto.unidadVisualInventario
        )
    }

    /**
     * Valida que las presentaciones de la ficha respeten la jerarquía física y
     * la unidad raíz antes de copiarse a otra sede.
     *
     * @param producto Ficha normalizada de origen.
     * @return Mensaje bloqueante si hay inconsistencias, o null si es válida.
     */
    fun errorPresentaciones(producto: ProductoImportable): String? {
        if (producto.presentaciones.isEmpty()) return null
        val contenidoNum = producto.contenido.trim().replace(',', '.').toDoubleOrNull() ?: 1.0
        val contenidoBase = PerfilUnidades.aUnidadBase(contenidoNum, producto.contenidoUnidad)
        val jerarquia = JerarquiaEmpaques.resolver(
            presentaciones = producto.presentaciones,
            contenidoMaestro = contenidoBase,
            unidadMaestra = producto.contenidoUnidad,
            empaqueMaestro = producto.empaque,
            raizId = producto.presentacionPrincipalId,
            formaFarmaceutica = producto.formaFarmaceutica,
            permiteFraccionar = producto.permiteFraccionar,
            idsPresentacionesGuardadas = emptySet()
        )
        return jerarquia.errores.firstOrNull { it.esBloqueante }?.mensaje
    }

    /**
     * Decide qué hacer con una ficha comparándola contra la sede destino.
     *
     * @param producto Ficha de origen.
     * @param identidad Huella de identidad del producto.
     * @param destinoPorCodigo Código → identidad de los productos de destino.
     * @param identidadesDestino Huellas que ya existen en destino.
     * @return Estado de importación.
     */
    fun estado(
        producto: ProductoImportable,
        identidad: String,
        destinoPorCodigo: Map<String, String>,
        identidadesDestino: Set<String>
    ): EstadoProductoImportacion {
        if (!producto.activo) return EstadoProductoImportacion.PAUSADO
        if (!producto.completa || errorPresentaciones(producto) != null) {
            return EstadoProductoImportacion.INCOMPLETO
        }
        val codigoChoque = codigos(producto).firstOrNull { destinoPorCodigo.containsKey(it) }
        if (codigoChoque != null) {
            return if (destinoPorCodigo[codigoChoque] == identidad) {
                EstadoProductoImportacion.YA_EXISTE
            } else {
                EstadoProductoImportacion.CONFLICTO
            }
        }
        if (identidad in identidadesDestino) return EstadoProductoImportacion.YA_EXISTE
        return EstadoProductoImportacion.NUEVO
    }
}
