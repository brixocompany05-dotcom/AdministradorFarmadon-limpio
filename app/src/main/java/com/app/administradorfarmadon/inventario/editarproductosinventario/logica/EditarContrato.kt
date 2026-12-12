package com.app.administradorfarmadon.inventario.editarproductosinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.PresentacionContrato
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.google.firebase.firestore.FieldValue

/**
 * Padre de la edición de producto (R25).
 *
 * Editar toca ficha y auditoría (más candados de identidad y código por sus
 * propias dueñas): los dos mapas nacen aquí desde los mismos valores, con la
 * misma forma que al nacer (CrearContrato) donde la llave existe en ambos.
 * Puro JVM: se prueba con tests unitarios.
 */
object EditarContrato {

    /**
     * Llave de la versión de ficha (dueña única, R25).
     *
     * Cada guardado de edición la sube en 1 dentro de la misma transacción.
     * Si dos personas editan a la vez, la segunda ve que la versión cambió y
     * su guardado se rechaza sin pisar a la primera.
     */
    const val CAMPO_FICHA_VERSION = "fichaVersion"

    /** Paquete completo de la edición, listo para escribir. */
    data class PaqueteEdicion(
        val ficha: Map<String, Any>,
        val auditoria: Map<String, Any>
    )

    /** Llaves siempre presentes en la ficha editada, en orden. */
    val LLAVES_FICHA: List<String> = listOf(
        "nombre",
        "slug",
        "principioActivo",
        "laboratorio",
        "principiosActivos",
        "concentracion",
        "concentracionUnidad",
        // La dosis de las fichas viejas vivía en texto libre. Al editar se
        // borra para que la dosis tenga una sola fuente canónica.
        "concentracionFarmaceutica",
        "formaFarmaceutica",
        "registroSanitario",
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
        "medidaConcentracion",
        "unidadVisualInventario",
        "codigo",
        "codigoBarras",
        "tieneCodigoBarra",
        "requiereReceta",
        "esRefrigerado",
        "temperaturaAlmacenamiento",
        "clasificacionControl",
        "condicionComercial",
        "permiteFraccionar",
        "sugerenciasEnvase",
        "sugerenciasPerfil",
        "busquedaIndice",
        "busquedaTokens",
        "identidadClave",
        "identidadFuzzy",
        CAMPO_FICHA_VERSION,
        "actualizadoEn",
        "actualizadoEl",
        "actualizadoPor"
    )

    /**
     * Llaves de la presentación física, en orden.
     *
     * Solo se escriben cuando la física cambió: un renombrado no debe degradar
     * `unidadBase` (ml → L). La dosis ya no vive aquí: se escribe siempre en la
     * ficha, porque es un dato clínico y no un derivado del envase.
     */
    val LLAVES_FISICA: List<String> = listOf(
        "unidadBase"
    )

    /** Llaves de la presentación base, solo cuando su física cambió. */
    val LLAVES_PRESENTACIONES: List<String> = listOf(
        "presentacionPrincipalId",
        "presentaciones"
    )

    /** Llaves condicionales de la ficha, en el orden en que se agregan. */
    val LLAVES_CONDICIONALES: List<String> = listOf(
        "codigosSecundarios",
        ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD,
        ActividadProductoHelper.CAMPO_ULTIMA_ACTIVIDAD_EN,
        "etiquetaPendienteReimpresion",
        "etiquetaPendienteDetalle"
    )

    /** Llaves de la auditoría de edición, en orden. */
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

    /**
     * Dice si la ficha vigente YA tiene exactamente lo que este intento quería escribir.
     *
     * ¿Por qué existe? Si el Wi-Fi parpadea justo después de guardar, la ficha se
     * escribe en el servidor pero la confirmación no llega. Al tocar "Reintentar",
     * el formulario manda la versión original y chocaría contra su PROPIO guardado,
     * acusando a "otra persona" (R9/R26). Con esta comparación, el reintento de la
     * misma intención se reconoce como ya aplicado y no se escribe ni se audita dos
     * veces.
     *
     * Compara solo lo que la persona decidió (los campos que viajan en
     * [ProductoFichaSnapshot]) y es conservadora: si algún valor no coincide con
     * certeza, responde false y el conflicto real se informa como siempre. Se
     * toleran diferencias de forma (espacios, mayúsculas, "1,5" vs "1.5", el plural
     * o los tildes de la categoría) que no cambian el dato guardado.
     *
     * @param intentada Valores que este intento quiere dejar escritos.
     * @param vigente Valores que el servidor tiene ahora mismo.
     * @return true si el guardado anterior ya dejó exactamente esos valores.
     */
    fun edicionYaAplicada(
        intentada: ProductoFichaSnapshot,
        vigente: ProductoFichaSnapshot
    ): Boolean {
        fun texto(valor: String): String =
            valor.trim().replace(Regex("\\s+"), " ").lowercase()

        return texto(intentada.nombre) == texto(vigente.nombre) &&
            texto(intentada.principioActivo) == texto(vigente.principioActivo) &&
            texto(intentada.laboratorio) == texto(vigente.laboratorio) &&
            intentada.principiosActivos == vigente.principiosActivos &&
            dosisEquivalente(
                intentada.concentracionFarmaceutica,
                vigente.concentracionFarmaceutica
            ) &&
            texto(intentada.formaFarmaceutica) == texto(vigente.formaFarmaceutica) &&
            texto(intentada.registroSanitario) == texto(vigente.registroSanitario) &&
            CatalogoEmpaques.llaveCategoria(intentada.categoriaNombre) ==
            CatalogoEmpaques.llaveCategoria(vigente.categoriaNombre) &&
            texto(intentada.proveedorId) == texto(vigente.proveedorId) &&
            texto(intentada.proveedorNombre) == texto(vigente.proveedorNombre) &&
            texto(intentada.empaque) == texto(vigente.empaque) &&
            cantidadEquivalente(intentada.cantidadContenido, vigente.cantidadContenido) &&
            texto(intentada.unidadMedida) == texto(vigente.unidadMedida) &&
            CodigoBarraHelper.limpiar(intentada.codigoBarras).let { codigoIntentado ->
                // Si la persona no escribió código, el servidor pudo generarlo
                // (o conservar el anterior). Ese código no forma parte de lo que
                // la persona decidió y no debe romper el reintento del mismo intento.
                codigoIntentado.isBlank() ||
                    codigoIntentado == CodigoBarraHelper.limpiar(vigente.codigoBarras)
            } &&
            intentada.requiereReceta == vigente.requiereReceta &&
            intentada.esRefrigerado == vigente.esRefrigerado &&
            intentada.permiteFraccionar == vigente.permiteFraccionar &&
            texto(intentada.condicionComercial) == texto(vigente.condicionComercial) &&
            texto(intentada.clasificacionControl) == texto(vigente.clasificacionControl)
    }

    /**
     * Compara dos cantidades escritas tolerando coma decimal y ceros de sobra.
     *
     * @param a Primera cantidad tal como está escrita.
     * @param b Segunda cantidad tal como está escrita.
     * @return true si representan el mismo número, o el mismo texto si no son números.
     */
    private fun cantidadEquivalente(a: String, b: String): Boolean {
        val numA = a.trim().replace(',', '.').toDoubleOrNull()
        val numB = b.trim().replace(',', '.').toDoubleOrNull()
        if (numA != null && numB != null) return kotlin.math.abs(numA - numB) < 0.0001
        return a.trim().replace(Regex("\\s+"), " ") == b.trim().replace(Regex("\\s+"), " ")
    }

    /**
     * Compara dos dosis tolerando la forma en que se escribieron.
     *
     * "500mg", "500 mg" y "500 + 125 MG" son la misma dosis para el reintento
     * de un guardado que sí aterrizó. Si el texto no es una dosis de catálogo,
     * se compara tal cual: no se inventa una equivalencia.
     *
     * @param a Primera dosis escrita o guardada.
     * @param b Segunda dosis escrita o guardada.
     * @return true si representan la misma dosis canónica.
     */
    private fun dosisEquivalente(a: String, b: String): Boolean =
        CatalogoFarmaceutico.normalizarDosisTexto(a)
            .equals(CatalogoFarmaceutico.normalizarDosisTexto(b), ignoreCase = true)

    /**
     * Arma el paquete completo de la edición.
     *
     * Los valores llegan ya resueltos desde la puerta (limpieza, decisiones y
     * listas finales donde nace el dato); aquí solo se garantiza la forma.
     *
     * Los campos que pueden quedar intactos llegan como null y NO se escriben:
     * así un cambio de nombre no pisa la dosis, la unidad base ni la
     * presentación que otra pantalla (Precios) pudo haber ajustado. El update
     * es parcial, por lo que lo omitido se conserva tal cual.
     *
     * @param concentracion Valor de la dosis real ("500", "500/125").
     * @param concentracionUnidad Unidad de catálogo de la dosis ("mg", "mg/5mL").
     * @param unidadBase Unidad base nueva, o null para conservar la guardada.
     * @param presentacionesFinal Presentaciones a escribir, o null si su física no cambió.
     * @param categoriasLista Lista final de categorías (no se colapsa a una).
     * @param nombreAnterior Nombre previo, para la auditoría (null si no cambió).
     * @param principioActivoAnterior Principio previo, para la auditoría.
     * @param codigosSecundarios Lista final de alias, o null si la llave no va.
     * @param sellarActividad Verdadero si se sellan las marcas de actividad.
     * @param marcarReimpresion Verdadero si el código o el nombre cambiaron con etiquetas impresas.
     * @param detalleReimpresion Motivo para la persona ("Nombre actualizado a …").
     * @param versionFicha Versión nueva de la ficha (la vigente + 1, ya resuelta en la puerta).
     * @return Paquete listo para escribir.
     */
    @Suppress("LongParameterList")
    fun paqueteEdicion(
        productoId: String,
        nombre: String,
        slug: String,
        principioActivo: String,
        laboratorio: String = "",
        principiosActivos: List<Map<String, Any>> = emptyList(),
        concentracion: String,
        concentracionUnidad: String,
        formaFarmaceutica: String,
        registroSanitario: String,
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
        unidadBase: String?,
        codLimpio: String,
        requiereReceta: Boolean,
        esRefrigerado: Boolean,
        temperatura: String,
        clasificacionControl: String,
        condicionComercial: String,
        permiteFraccionar: Boolean,
        busquedaIndice: String,
        busquedaTokens: List<String>,
        identidadClave: String,
        identidadFuzzy: List<String>,
        versionFicha: Long,
        actorUid: String,
        actorEmail: String,
        codigosSecundarios: List<String>?,
        sellarActividad: Boolean,
        marcarReimpresion: Boolean,
        principalId: String,
        presentacionesFinal: List<Map<String, Any>>?,
        categoriasLista: List<String>,
        detalleReimpresion: String? = null,
        nombreAnterior: String? = null,
        principioActivoAnterior: String? = null
    ): PaqueteEdicion {
        // La dosis se separa en valor y unidad de catálogo; el espejo del
        // envase se deriva SOLO del contenido, jamás de la dosis. Las fichas
        // viejas pierden su texto libre para que la dosis tenga una sola fuente.
        val (dosisValor, dosisUnidadDetectada) = CatalogoFarmaceutico.separarDosis(concentracion)
        val dosisUnidadFinal = CatalogoFarmaceutico.normalizarUnidadConcentracion(
            concentracionUnidad.ifBlank { dosisUnidadDetectada }
        )
        val medidaEnvase = listOf(contenido.trim(), contenidoUnidad.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val ficha = linkedMapOf<String, Any>(
            "nombre" to nombre,
            "slug" to slug,
            "principioActivo" to principioActivo,
            "laboratorio" to laboratorio,
            "principiosActivos" to principiosActivos,
            "concentracion" to dosisValor,
            "concentracionUnidad" to dosisUnidadFinal,
            "concentracionFarmaceutica" to FieldValue.delete(),
            "formaFarmaceutica" to formaFarmaceutica,
            "registroSanitario" to registroSanitario,
            "tipoProducto" to tipoProductoMapeado,
            "categoriaId" to catId,
            "categoriaNombre" to catFinal,
            "categoriaPrincipal" to catFinal,
            "categoriasLista" to categoriasLista,
            "etiquetas" to etiquetas,
            "proveedorId" to proveedorId,
            "proveedorNombre" to proveedorNombre,
            "proveedor" to proveedorNombre,
            "proveedorBaseNombre" to proveedorNombre,
            "empaque" to empaque,
            "contenido" to contenido,
            "contenidoUnidad" to contenidoUnidad,
            "medidaConcentracion" to medidaEnvase,
            "unidadVisualInventario" to empaque,
            "codigo" to codLimpio,
            "codigoBarras" to codLimpio,
            "tieneCodigoBarra" to codLimpio.isNotBlank(),
            "requiereReceta" to requiereReceta,
            "esRefrigerado" to esRefrigerado,
            "temperaturaAlmacenamiento" to temperatura,
            "clasificacionControl" to clasificacionControl,
            "condicionComercial" to condicionComercial,
            "permiteFraccionar" to permiteFraccionar,
            "sugerenciasEnvase" to CatalogoEmpaques.obtenerEmpaquesCompatibles(empaque, contenidoUnidad),
            "sugerenciasPerfil" to CatalogoEmpaques.obtenerUnidadesCompatibles(empaque, contenidoUnidad),
            "busquedaIndice" to busquedaIndice,
            "busquedaTokens" to busquedaTokens,
            "identidadClave" to identidadClave,
            "identidadFuzzy" to identidadFuzzy,
            CAMPO_FICHA_VERSION to versionFicha,
            "actualizadoEn" to FieldValue.serverTimestamp(),
            "actualizadoEl" to FieldValue.serverTimestamp(),
            "actualizadoPor" to actorUid
        )
        // La unidad base solo se reescribe cuando la presentación física
        // cambió: un simple renombrado no debe degradar "ml" a "L". Con null
        // se conserva lo guardado (update parcial).
        if (unidadBase != null) {
            ficha["unidadBase"] = unidadBase
        }
        if (codigosSecundarios != null) {
            ficha["codigosSecundarios"] = codigosSecundarios
        }
        if (sellarActividad) {
            ActividadProductoHelper.aplicarMarcaActividad(ficha)
        }
        if (marcarReimpresion) {
            ficha["etiquetaPendienteReimpresion"] = true
            ficha["etiquetaPendienteDetalle"] = detalleReimpresion ?: "Código actualizado a $codLimpio"
        }
        // La presentación base solo se reescribe cuando cambió su física. Si el
        // cambio fue solo de nombre, se conserva tal como la dejó Precios.
        if (presentacionesFinal != null) {
            ficha["presentacionPrincipalId"] = principalId
            ficha["presentaciones"] = presentacionesFinal
        }
        val auditoria = buildMap {
            put("evento", "EDICION_PRODUCTO")
            put("productoId", productoId)
            put("productoNombre", nombre)
            put("tipoProducto", tipoProductoCrudo)
            put("categoriaNombre", catFinal)
            put("actorUid", actorUid)
            put("actorEmail", actorEmail)
            put("fecha", FieldValue.serverTimestamp())
            // Antes/después de lo que se puede corregir con historia: sin esto
            // una auditoría no permite reconstruir qué cambió.
            if (!nombreAnterior.isNullOrBlank()) put("nombreAnterior", nombreAnterior)
            if (!principioActivoAnterior.isNullOrBlank()) put("principioActivoAnterior", principioActivoAnterior)
        }
        return PaqueteEdicion(ficha, auditoria)
    }

    /**
     * Sincroniza la presentación base con los datos nuevos del formulario.
     *
     * Si la ficha no tenía presentaciones (producto antiguo), crea la base con
     * la forma canónica. Si tenía, actualiza nombre, envase, cantidad, unidad
     * y código de la base y conserva su precio; el código viejo queda como
     * alias para que las etiquetas impresas sigan cobrando. Las demás
     * presentaciones quedan intactas.
     *
     * @param presRaw Lista cruda guardada en la ficha.
     * @param productoId Identidad del producto (dueño de la base nueva).
     * @param principalId Identidad de la presentación base.
     * @param nombrePresentacion Nombre físico de la presentación ("Botella x 1.5"),
     *                           derivado del envase y el contenido, no del nombre comercial.
     * @param empaque Envase nuevo del formulario.
     * @param cantidadBase Contenido nuevo en unidad base (ml/g/und).
     * @param unidadMedida Unidad base de la presentación (ml/g/und).
     * @param codAnterior Código guardado antes de editar.
     * @param codNuevo Código final del formulario.
     * @param precioBase Precio que hereda la base si la ficha vieja no tenía
     *                   presentaciones: nunca se inventa un precio en cero.
     * @param sincronizarFisica true si cambió la presentación física; false
     *                           actualiza solo el código (un cambio de código
     *                           no debe renombrar ni recomputar la cantidad).
     * @return Lista final lista para guardar.
     */
    @Suppress("LongParameterList")
    fun sincronizarPresentaciones(
        presRaw: List<*>,
        productoId: String,
        principalId: String,
        nombrePresentacion: String,
        empaque: String,
        cantidadBase: Double,
        unidadMedida: String,
        codAnterior: String,
        codNuevo: String,
        precioBase: Double = 0.0,
        sincronizarFisica: Boolean = true
    ): List<Map<String, Any>> {
        if (presRaw.isEmpty()) {
            return listOf(
                PresentacionContrato.mapaPresentacion(
                    presentacionId = productoId,
                    nombre = nombrePresentacion,
                    empaque = empaque,
                    cantidad = cantidadBase,
                    unidadMedida = unidadMedida,
                    codigoBarras = codNuevo,
                    precioventa = precioBase.coerceAtLeast(0.0)
                )
            )
        }
        return presRaw.filterIsInstance<Map<*, *>>().map { raw ->
            @Suppress("UNCHECKED_CAST")
            val mutable = (raw as Map<String, Any>).toMutableMap()
            if (mutable["presentacionId"] == principalId) {
                // La presentación base es la raíz del árbol: no cuelga de
                // ninguna otra y siempre se vende.
                mutable["presentacionPadreId"] = ""
                mutable["esSoloConteo"] = false
                if (sincronizarFisica) {
                    mutable["nombre"] = nombrePresentacion
                    mutable["empaque"] = empaque
                    mutable["cantidad"] = cantidadBase
                    mutable["unidadMedida"] = unidadMedida
                }
                if (codAnterior.isNotBlank() && codAnterior != codNuevo) {
                    val anteriores = (mutable["codigosAnteriores"] as? List<*>)?.mapNotNull { it?.toString() }
                        ?: emptyList()
                    mutable["codigosAnteriores"] = (anteriores + codAnterior)
                        .map { CodigoBarraHelper.limpiar(it) }
                        .filter { it.isNotBlank() && it != codNuevo }
                        .distinct()
                }
                mutable["codigoBarras"] = codNuevo
            }
            mutable
        }
    }
}
