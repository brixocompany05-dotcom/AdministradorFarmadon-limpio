package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.logica.PresentacionContrato
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.google.firebase.firestore.FieldValue

/**
 * Padre del nacimiento de producto (R25).
 *
 * Crear toca ficha, auditoría y kardex (más candados de identidad y código por
 * sus propias dueñas): los tres mapas nacen aquí desde los mismos valores.
 * Puro JVM: se prueba con tests unitarios.
 */
object CrearContrato {

    /** Paquete completo del nacimiento, listo para escribir. */
    data class PaqueteCreacion(
        val ficha: Map<String, Any>,
        val auditoria: Map<String, Any>,
        val kardex: Map<String, Any>
    )

    /** Llaves canónicas de la ficha al nacer, en orden. */
    val LLAVES_FICHA: List<String> = listOf(
        "id",
        "indice",
        "presentacionPrincipalId",
        "clienteId",
        "farmaciaId",
        "sucursalId",
        "nombre",
        "slug",
        "principioActivo",
        "laboratorio",
        "principiosActivos",
        "formaFarmaceutica",
        "registroSanitario",
        "codigo",
        "codigoBarras",
        "tieneCodigoBarra",
        "codigosSecundarios",
        "tipoProducto",
        "categoriaId",
        "categoriaNombre",
        "categoriaPrincipal",
        "categoriasLista",
        "etiquetas",
        "proveedorId",
        "proveedorNombre",
        "proveedor",
        "proveedorBaseNombre",
        "empaque",
        "contenido",
        "contenidoUnidad",
        "concentracion",
        "concentracionUnidad",
        "medidaConcentracion",
        "unidadBase",
        "unidadVisualInventario",
        "requiereReceta",
        "esRefrigerado",
        "temperaturaAlmacenamiento",
        "clasificacionControl",
        "condicionComercial",
        "sugerenciasEnvase",
        "sugerenciasPerfil",
        "ubicacion",
        "stock",
        "stockTotal",
        "stockMinimo",
        "stockMinimoBase",
        "vencimientoMasCercano",
        "diasAlertaVencimiento",
        "fefoAutomatico",
        "precioCompra",
        "activo",
        "permiteFraccionar",
        "estado",
        "presentaciones",
        "busquedaIndice",
        "busquedaTokens",
        "identidadClave",
        "identidadFuzzy",
        "creadoEn",
        "creadoEl",
        "creadoPor",
        "actualizadoEn",
        "actualizadoEl",
        "actualizadoPor"
    )

    /** Llaves de la auditoría de creación, en orden. */
    val LLAVES_AUDITORIA: List<String> = listOf(
        "evento",
        "productoId",
        "productoNombre",
        "tipoProducto",
        "categoriaNombre",
        "actorUid",
        "actorEmail",
        "fecha"
    )

    /** Llaves del kardex de creación, en orden. */
    val LLAVES_KARDEX: List<String> = listOf(
        "id",
        "tipo",
        "productoId",
        "productoNombre",
        "empaque",
        "empaqueComercial",
        "cantidad",
        "cantidadTotal",
        "cantidadComercial",
        "costoTotal",
        "referenciaNumero",
        "motivo",
        "notas",
        "usuarioNombre",
        "usuarioEmail",
        "origen",
        "fecha",
        "fechaMs"
    )

    /**
     * Presentación con la que nace un producto, en el idioma de la persona.
     *
     * @param nombre Texto legible con el número que escribió la persona
     *               ("Caja x 500", "Frasco x 1.5").
     * @param cantidad Contenido en la unidad base del perfil (ml/g/Tab).
     * @param unidadMedida Unidad base del perfil.
     */
    data class PresentacionNacimiento(
        val nombre: String,
        val cantidad: Double,
        val unidadMedida: String
    )

    /**
     * Decide la presentación de nacimiento desde la propia ficha, sin copias.
     *
     * La cantidad se guarda en la unidad base del perfil (ml/g), que es la misma
     * que leen la venta, Precios y Recepción; el nombre conserva el número que
     * la persona escribió ("Frasco x 1.5", "Caja x 500"). Así vender un envase
     * descuenta un envase y no 0.001 ni 500.
     *
     * @param empaque Envase del catálogo (ya normalizado).
     * @param contenido Cantidad tal como la escribió la persona ("1.5", "500").
     * @param unidad Unidad tal como la eligió la persona ("L", "mg", "Tab").
     * @return Presentación lista para el mapa canónico.
     */
    fun presentacionNacimiento(
        empaque: String,
        contenido: String,
        unidad: String
    ): PresentacionNacimiento {
        val cantidad = contenido.trim().replace(',', '.').toDoubleOrNull()
            ?: throw IllegalArgumentException("El contenido del producto debe ser un número mayor a cero.")
        if (cantidad <= 0.0) {
            throw IllegalArgumentException("El contenido del producto debe ser mayor a cero.")
        }
        val envase = empaque.trim()
        val unidadLimpia = unidad.trim()
        val cantidadBase = PerfilUnidades.aUnidadBase(cantidad, unidadLimpia)
        if (cantidadBase <= 0.0) {
            throw IllegalArgumentException("El contenido del producto debe ser mayor a cero.")
        }
        val nombre = if (cantidad != 1.0 && envase.isNotBlank()) {
            "$envase x ${formatearCantidad(cantidad)}"
        } else {
            envase.ifBlank { "Unidad" }
        }
        return PresentacionNacimiento(
            nombre = nombre,
            cantidad = cantidadBase,
            unidadMedida = PerfilUnidades.unidadBaseDe(unidadLimpia, envase)
        )
    }

    /** Escribe la cantidad sin decimales basura: 1500.0 → "1500", 1.5 → "1.5". */
    private fun formatearCantidad(cantidad: Double): String =
        if (cantidad % 1.0 == 0.0) cantidad.toLong().toString()
        else java.math.BigDecimal(cantidad).stripTrailingZeros().toPlainString()

    /**
     * Arma el paquete completo del nacimiento.
     *
     * Los valores llegan ya resueltos desde la puerta (limpieza, topes y
     * decisiones donde nace el dato); aquí solo se garantiza la forma.
     *
     * La presentación nace con la cantidad y la unidad TAL COMO las escribió la
     * persona ("30 Tab", "1.5 L"), porque de esa pareja depende el descuento de
     * stock al vender. No se recibe aparte: se deriva del propio contenido de la
     * ficha ([presentacionNacimiento]), así jamás lo contradice.
     *
     * La dosis real se escribe en `concentracion` + `concentracionUnidad` con
     * una unidad de [CatalogoFarmaceutico]. `medidaConcentracion` queda como
     * espejo del envase ("30 Tab") para los lectores viejos y jamás se usa como
     * dosis. `unidadBase` es aparte: la unidad mínima del perfil (ml/g) que usan
     * el stock mínimo y el kardex.
     *
     * @return Paquete listo para escribir.
     */
    @Suppress("LongParameterList")
    fun paqueteCreacion(
        productoId: String,
        clienteId: String,
        sucursalId: String,
        nombre: String,
        slug: String,
        principioActivo: String,
        laboratorio: String = "",
        principiosActivos: List<Map<String, Any>> = emptyList(),
        codLimpio: String,
        tipoProductoMapeado: String,
        tipoProductoCrudo: String,
        catId: String,
        catFinal: String,
        etiquetas: List<String>,
        proveedorId: String,
        proveedorNombre: String,
        empaque: String,
        contenido: String,
        contenidoUnidad: String,
        concentracion: String,
        concentracionUnidad: String = "",
        formaFarmaceutica: String = "",
        registroSanitario: String = "",
        requiereReceta: Boolean,
        esRefrigerado: Boolean,
        temperatura: String,
        clasificacionControl: String,
        condicionComercial: String,
        permiteFraccionar: Boolean,
        unidadBase: String,
        busquedaIndice: String,
        busquedaTokens: List<String>,
        identidadClave: String,
        identidadFuzzy: List<String>,
        actorUid: String,
        actorEmail: String,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long
    ): PaqueteCreacion {
        val presentacion = presentacionNacimiento(empaque, contenido, contenidoUnidad)
        // El envase se refleja aparte de la dosis. La dosis se separa en valor
        // y unidad de catálogo; si la puerta ya la mandó separada, se respeta.
        val medidaEnvase = listOf(contenido.trim(), contenidoUnidad.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val (dosisValor, dosisUnidadDetectada) = CatalogoFarmaceutico.separarDosis(concentracion)
        val dosisUnidadFinal = CatalogoFarmaceutico.normalizarUnidadConcentracion(
            concentracionUnidad.ifBlank { dosisUnidadDetectada }
        )
        val esMedicamento = tipoProductoMapeado.equals("MEDICAMENTO", ignoreCase = true)
        val laboratorioFinal = if (esMedicamento) laboratorio.trim() else ""
        val ficha = linkedMapOf<String, Any>(
            "id" to productoId,
            "indice" to productoId,
            "presentacionPrincipalId" to productoId,
            "clienteId" to clienteId,
            "farmaciaId" to clienteId,
            "sucursalId" to sucursalId,
            "nombre" to nombre,
            "slug" to slug,
            "principioActivo" to principioActivo,
            "laboratorio" to laboratorioFinal,
            "principiosActivos" to principiosActivos,
            "formaFarmaceutica" to formaFarmaceutica,
            "registroSanitario" to registroSanitario,
            "codigo" to codLimpio,
            "codigoBarras" to codLimpio,
            "tieneCodigoBarra" to codLimpio.isNotBlank(),
            "codigosSecundarios" to emptyList<String>(),
            "tipoProducto" to tipoProductoMapeado,
            "categoriaId" to catId,
            "categoriaNombre" to catFinal,
            "categoriaPrincipal" to catFinal,
            "categoriasLista" to listOf(catFinal),
            "etiquetas" to etiquetas,
            "proveedorId" to proveedorId,
            "proveedorNombre" to proveedorNombre,
            "proveedor" to proveedorNombre,
            "proveedorBaseNombre" to proveedorNombre,
            "empaque" to empaque,
            "contenido" to contenido,
            "contenidoUnidad" to contenidoUnidad,
            "concentracion" to dosisValor,
            "concentracionUnidad" to dosisUnidadFinal,
            "medidaConcentracion" to medidaEnvase,
            "unidadBase" to unidadBase,
            "unidadVisualInventario" to empaque,
            "requiereReceta" to requiereReceta,
            "esRefrigerado" to esRefrigerado,
            "temperaturaAlmacenamiento" to temperatura,
            "clasificacionControl" to clasificacionControl,
            "condicionComercial" to condicionComercial,
            "sugerenciasEnvase" to CatalogoEmpaques.obtenerEmpaquesCompatibles(empaque, contenidoUnidad),
            "sugerenciasPerfil" to CatalogoEmpaques.obtenerUnidadesCompatibles(empaque, contenidoUnidad),
            "ubicacion" to "",
            "stock" to 0.0,
            "stockTotal" to 0.0,
            "stockMinimo" to 0.0,
            "stockMinimoBase" to 0.0,
            "vencimientoMasCercano" to "",
            "diasAlertaVencimiento" to AlertaVencimiento.DIAS_AVISO_DEFECTO,
            "fefoAutomatico" to true,
            "precioCompra" to 0.0,
            "activo" to true,
            "permiteFraccionar" to permiteFraccionar,
            "estado" to "ACTIVO",
            "presentaciones" to listOf(
                PresentacionContrato.mapaPresentacion(
                    presentacionId = productoId,
                    nombre = presentacion.nombre,
                    empaque = empaque,
                    cantidad = presentacion.cantidad,
                    unidadMedida = presentacion.unidadMedida,
                    codigoBarras = codLimpio,
                    precioventa = 0.0
                )
            ),
            "busquedaIndice" to busquedaIndice,
            "busquedaTokens" to busquedaTokens,
            "identidadClave" to identidadClave,
            "identidadFuzzy" to identidadFuzzy,
            "creadoEn" to FieldValue.serverTimestamp(),
            "creadoEl" to FieldValue.serverTimestamp(),
            "creadoPor" to actorUid,
            "actualizadoEn" to FieldValue.serverTimestamp(),
            // Las mismas llaves que escribe Editar: la ficha nace con la forma
            // completa y no cambia de forma en la primera edición.
            "actualizadoEl" to FieldValue.serverTimestamp(),
            "actualizadoPor" to actorUid
        )
        val auditoria = mapOf(
            "evento" to "CREACION_PRODUCTO",
            "productoId" to productoId,
            "productoNombre" to nombre,
            "tipoProducto" to tipoProductoCrudo,
            "categoriaNombre" to catFinal,
            "actorUid" to actorUid,
            "actorEmail" to actorEmail,
            "fecha" to FieldValue.serverTimestamp()
        )
        val kardex = mapOf(
            "id" to "creacion_$productoId",
            "tipo" to "CREACION_PRODUCTO",
            "productoId" to productoId,
            "productoNombre" to nombre,
            "empaque" to empaque,
            "empaqueComercial" to empaque,
            "cantidad" to 0.0,
            "cantidadTotal" to 0.0,
            "cantidadComercial" to 0.0,
            "costoTotal" to 0.0,
            "referenciaNumero" to "Alta de Catálogo",
            "motivo" to "Creación de producto nuevo en catálogo",
            "notas" to "Registrado en categoría: $catFinal",
            "usuarioNombre" to usuarioNombre,
            "usuarioEmail" to usuarioEmail,
            "origen" to "CREACION_PRODUCTO",
            "fecha" to FieldValue.serverTimestamp(),
            "fechaMs" to ahoraMs
        )
        return PaqueteCreacion(ficha, auditoria, kardex)
    }
}
