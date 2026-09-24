package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoIaSugerencia

/**
 * Puerta única de aplicación de la IA al formulario de Crear.
 * La IA autorellena lo que sabe. Nada inventado. Nunca borra.
 *
 * - Solo rellena campos vacíos: no pisa lo que la persona ya escribió.
 * - Es medicamento solo por sus campos (receta, refrigerado o principio):
 *   no existe tipo ni "general" en el formulario.
 * - Receta y refrigerado solo se encienden; nunca apagan lo marcado.
 * - Nunca toca fraccionable: es decisión de la farmacia.
 * - Devuelve qué campos rellenó (se pintan con brillo; al editarlos
 *   a mano vuelven a normal).
 * - Si la IA falla: no toca nada (el llamador muestra el aviso con la causa real).
 */
object ReglaAplicacionIa {

    const val CAMPO_CATEGORIA = "categoriaNombre"
    const val CAMPO_PRINCIPIO = "principioActivo"
    const val CAMPO_EMPAQUE = "empaque"
    const val CAMPO_CANTIDAD = "cantidadContenido"
    const val CAMPO_UNIDAD = "unidadMedida"
    const val CAMPO_RECETA = "requiereReceta"
    const val CAMPO_REFRI = "esRefrigerado"

    fun aplicar(
        estado: CrearProductoUiState,
        sugerencia: ProductoIaSugerencia,
        nombreLlamada: String
    ): CrearProductoUiState {
        if (!sugerencia.exitoIa) return estado.copy(clasificandoIa = false)

        val categoriaFinal = if (estado.categoriaNombre.isBlank() &&
            sugerencia.categoriaNombre.isNotBlank() &&
            !ReglaCategoriaIa.esProhibida(sugerencia.categoriaNombre)
        ) {
            CatalogoEmpaques.limpiarCategoria(sugerencia.categoriaNombre)
        } else {
            estado.categoriaNombre
        }

        val principioFinal = if (estado.principioActivo.isBlank()) {
            sugerencia.principioActivo.trim()
        } else {
            estado.principioActivo
        }

        val empaqueFinal = if (estado.empaque.isBlank() && sugerencia.empaque.isNotBlank()) {
            CatalogoEmpaques.normalizarEmpaque(sugerencia.empaque)
        } else {
            estado.empaque
        }

        val cantidadFinal = if (estado.cantidadContenido.isBlank()) {
            sugerencia.cantidadContenido.trim()
        } else {
            estado.cantidadContenido
        }

        val unidadFinal = if (estado.unidadMedida.isBlank() && sugerencia.unidadMedida.isNotBlank()) {
            val normalizada = CatalogoEmpaques.normalizarUnidad(sugerencia.unidadMedida)
            if (normalizada.isBlank()) "" else normalizada
        } else {
            estado.unidadMedida
        }

        val recetaFinal = estado.requiereReceta || sugerencia.requiereReceta
        val refriFinal = estado.esRefrigerado || sugerencia.esRefrigerado
        val esMedicamentoFinal = recetaFinal || refriFinal || principioFinal.isNotBlank()
        val clasificacionFinal = if (!esMedicamentoFinal) {
            "VENTA_LIBRE"
        } else if (sugerencia.clasificacionControl.isNotBlank()) {
            sugerencia.clasificacionControl.uppercase()
        } else {
            estado.clasificacionControl
        }

        val correccion = if (sugerencia.nombreCorregido.isNotBlank() &&
            !sugerencia.nombreCorregido.equals(nombreLlamada, ignoreCase = true)
        ) {
            sugerencia.nombreCorregido
        } else {
            ""
        }

        // Badge honesto: solo "detectado" si la IA aportó algo real.
        // Un éxito totalmente vacío no enciende el badge (sería mentira).
        val aportoAlgo = categoriaFinal != estado.categoriaNombre ||
            principioFinal != estado.principioActivo ||
            empaqueFinal != estado.empaque ||
            cantidadFinal != estado.cantidadContenido ||
            unidadFinal != estado.unidadMedida ||
            (recetaFinal && !estado.requiereReceta) ||
            (refriFinal && !estado.esRefrigerado) ||
            correccion.isNotBlank()

        // Campos que de verdad rellenó esta pasada (para el brillo IA).
        val clavesNuevas = buildSet {
            if (categoriaFinal != estado.categoriaNombre) add(CAMPO_CATEGORIA)
            if (principioFinal != estado.principioActivo) add(CAMPO_PRINCIPIO)
            if (empaqueFinal != estado.empaque) add(CAMPO_EMPAQUE)
            if (cantidadFinal != estado.cantidadContenido) add(CAMPO_CANTIDAD)
            if (unidadFinal != estado.unidadMedida) add(CAMPO_UNIDAD)
            if (recetaFinal && !estado.requiereReceta) add(CAMPO_RECETA)
            if (refriFinal && !estado.esRefrigerado) add(CAMPO_REFRI)
        }

        return estado.copy(
            clasificandoIa = false,
            sugerenciaIaAplicada = aportoAlgo,
            mensajeErrorIa = null,
            camposRellenadosIa = estado.camposRellenadosIa + clavesNuevas,
            nombreSugeridoCorregido = correccion,
            categoriaNombre = categoriaFinal,
            principioActivo = principioFinal,
            empaque = empaqueFinal,
            cantidadContenido = cantidadFinal,
            unidadMedida = unidadFinal,
            requiereReceta = recetaFinal,
            esRefrigerado = refriFinal,
            clasificacionControl = clasificacionFinal
        )
    }
}
