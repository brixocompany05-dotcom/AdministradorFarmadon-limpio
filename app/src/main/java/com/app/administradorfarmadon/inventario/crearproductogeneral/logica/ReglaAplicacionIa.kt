package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoIaSugerencia

/**
 * Puerta única de aplicación de la IA al formulario de Crear.
 * La IA autorellena lo que sabe. Nada inventado. Nunca borra.
 *
 * - Solo rellena campos vacíos: no pisa lo que la persona ya escribió.
 * - Nombre propuesto: si la ayuda interpretó el producto ("coca" -> "Coca
 *   Cola"), esa interpretación manda sobre la corrección de tipeo. Nunca
 *   cambia el nombre sola: la persona lo aplica con "Usar".
 * - El tipo elegido por la persona manda; si no eligió, la ayuda infiere si
 *   es medicamento por sus datos.
 * - La condición de venta elegida a mano no se pisa. Si falta, la ayuda puede
 *   proponer una clase del vocabulario; una receta suelta se deriva a
 *   CONTROLADO. La ayuda nunca deja un medicamento en VENTA_LIBRE por silencio.
 * - Refrigerado solo se enciende; nunca apaga lo marcado.
 * - Nunca toca fraccionable: es decisión de la farmacia.
 * - Devuelve qué campos rellenó (se pintan con brillo; al editarlos
 *   a mano vuelven a normal).
 * - Si la IA falla: no toca nada (el llamador muestra el aviso con la causa real).
 * - Presentaciones ofrecidas: solo se guardan cuando envase, cantidad y unidad
 *   quedan vacíos (el nombre no traía presentación y la persona aún no llenó).
 *   Son opciones para elegir con calma, nunca se aplican solas.
 */
object ReglaAplicacionIa {

    const val CAMPO_CATEGORIA = "categoriaNombre"
    const val CAMPO_PRINCIPIO = "principioActivo"
    const val CAMPO_EMPAQUE = "empaque"
    const val CAMPO_CANTIDAD = "cantidadContenido"
    const val CAMPO_UNIDAD = "unidadMedida"
    const val CAMPO_CLASIFICACION = "clasificacionControl"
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

        // Si la IA puso una dosis de masa ("500 mg", "250 mcg") en cantidadContenido + unidadMedida
        // cuando no traía envase físico (p. ej. "Amoxicilina 500mg" -> cantidad="500", unidad="mg", empaque=""),
        // y el producto es medicamento con concentración vacía, ese dato es la concentración
        // farmacológica, NO el contenido físico del envase.
        val unidadSugeridaNorm = CatalogoEmpaques.normalizarUnidad(sugerencia.unidadMedida)
        val esDosisEnNombreSinEnvase = sugerencia.empaque.isBlank() &&
            estado.empaque.isBlank() &&
            (principioFinal.isNotBlank() || estado.esMedicamento || sugerencia.requiereReceta) &&
            unidadSugeridaNorm in setOf("mg", "mcg") &&
            sugerencia.cantidadContenido.isNotBlank()

        val concentracionFinal = if (estado.concentracionFarmaceutica.isBlank() && esDosisEnNombreSinEnvase) {
            CatalogoFarmaceutico.unirDosis(sugerencia.cantidadContenido.trim(), unidadSugeridaNorm)
        } else {
            estado.concentracionFarmaceutica
        }

        var empaqueFinal = if (estado.empaque.isBlank() && sugerencia.empaque.isNotBlank()) {
            CatalogoEmpaques.normalizarEmpaque(sugerencia.empaque)
        } else {
            estado.empaque
        }

        var unidadFinal = if (esDosisEnNombreSinEnvase) {
            estado.unidadMedida
        } else if (estado.unidadMedida.isBlank() && sugerencia.unidadMedida.isNotBlank()) {
            val normalizada = CatalogoEmpaques.normalizarUnidad(sugerencia.unidadMedida)
            if (normalizada.isBlank()) "" else normalizada
        } else {
            estado.unidadMedida
        }

        // Envase y unidad son UNA sola decisión: se aplican juntos o no se
        // aplican. Si la ayuda propone una pareja que no combina o contradice
        // la forma farmacéutica, se descarta lo que ella aportó y se respeta
        // lo de la persona. Así la app jamás deja el formulario en una
        // combinación que el propio formulario rechaza.
        val formaIncompatible = estado.formaFarmaceutica.isNotBlank() && if (
            empaqueFinal.isNotBlank() && unidadFinal.isNotBlank()
        ) {
            CatalogoFarmaceutico.errorFormaEmpaqueYUnidad(
                estado.formaFarmaceutica,
                empaqueFinal,
                unidadFinal
            ) != null
        } else {
            CatalogoFarmaceutico.errorFormaYEmpaque(estado.formaFarmaceutica, empaqueFinal) != null ||
                CatalogoFarmaceutico.errorFormaYUnidad(estado.formaFarmaceutica, unidadFinal) != null
        }
        if (!CatalogoEmpaques.combinaEnvaseYUnidad(empaqueFinal, unidadFinal) || formaIncompatible) {
            if (empaqueFinal != estado.empaque) empaqueFinal = estado.empaque
            if (unidadFinal != estado.unidadMedida) unidadFinal = estado.unidadMedida
        }

        // La ayuda pasa por la MISMA limpieza que el campo: si devuelve "1.5 L"
        // o "1,5", queda "1.5" y si la unidad es contable ("Tab") queda entero.
        val cantidadFinal = if (esDosisEnNombreSinEnvase) {
            CatalogoEmpaques.normalizarCantidad(estado.cantidadContenido, unidadFinal)
        } else if (estado.cantidadContenido.isBlank()) {
            CatalogoEmpaques.normalizarCantidad(sugerencia.cantidadContenido, unidadFinal)
        } else {
            CatalogoEmpaques.normalizarCantidad(estado.cantidadContenido, unidadFinal)
        }

        // Filtro de sugerencia: si el nombre ya traía presentación o la persona
        // ya llenó algo, no se ofrece nada (la ayuda no hace ese esfuerzo).
        val presentacionesFinales =
            if (empaqueFinal.isBlank() && cantidadFinal.isBlank() && unidadFinal.isBlank()) {
                FiltroSugerenciaPresentacion.filtrar(sugerencia.presentacionesSugeridas)
            } else {
                emptyList()
            }

        val refriFinal = estado.esRefrigerado || sugerencia.esRefrigerado
        val condicionActual = CondicionVenta.desdeClave(estado.clasificacionControl)
        val condicionSugerida = CondicionVenta.desdeClave(sugerencia.clasificacionControl)
        // VENTA_LIBRE es el valor por defecto de la respuesta de la ayuda: no
        // es una señal médica ni debe pisar una receta que la ayuda sí propone.
        val sugerenciaClaseEspecifica = condicionSugerida != null &&
            condicionSugerida != CondicionVenta.VENTA_LIBRE
        val condicionElegida = condicionActual != null

        // La naturaleza del producto se deduce sola por sus datos sanitarios:
        // nunca obliga a la persona a elegir el tipo arriba.
        val esMedicamentoFinal = estado.esMedicamento || estado.requiereReceta ||
            condicionActual != null || sugerencia.requiereReceta || refriFinal ||
            principioFinal.isNotBlank() || sugerenciaClaseEspecifica

        // Una condición elegida por la persona no se pisa. Si no eligió, la
        // ayuda puede proponer una clase del vocabulario; si solo propone
        // receta, se conserva la derivación existente a CONTROLADO. Nunca se
        // rellena VENTA_LIBRE por silencio.
        val condicionFinal: CondicionVenta? = when {
            !esMedicamentoFinal -> CondicionVenta.VENTA_LIBRE
            condicionElegida -> condicionActual
            sugerenciaClaseEspecifica -> condicionSugerida
            sugerencia.requiereReceta || estado.requiereReceta -> CondicionVenta.CONTROLADO
            else -> null
        }
        val recetaFinal = condicionFinal?.requiereReceta ?: false
        val clasificacionFinal = condicionFinal?.clave.orEmpty()
        // La normalización de un producto de mostrador a VENTA_LIBRE no es un
        // aporte de la ayuda: no debe encender el badge ni el brillo.
        val clasificacionAportada = clasificacionFinal.isNotBlank() &&
            clasificacionFinal != estado.clasificacionControl &&
            !(clasificacionFinal == "VENTA_LIBRE" && !esMedicamentoFinal)

        // Nombre propuesto: manda el producto que la ayuda interpretó
        // ("coca" -> "Coca Cola"); si no interpretó nada, la corrección de tipeo.
        val nombrePropuesto = sugerencia.nombreComercialSugerido.trim()
            .ifBlank { sugerencia.nombreCorregido.trim() }
        val correccion = if (nombrePropuesto.isNotBlank() &&
            !nombrePropuesto.equals(nombreLlamada, ignoreCase = true)
        ) {
            nombrePropuesto
        } else {
            ""
        }

        // Badge honesto: solo "detectado" si la IA aportó algo real.
        // Un éxito totalmente vacío no enciende el badge (sería mentira).
        val aportoAlgo = categoriaFinal != estado.categoriaNombre ||
            principioFinal != estado.principioActivo ||
            concentracionFinal != estado.concentracionFarmaceutica ||
            empaqueFinal != estado.empaque ||
            cantidadFinal != estado.cantidadContenido ||
            unidadFinal != estado.unidadMedida ||
            clasificacionAportada ||
            recetaFinal != estado.requiereReceta ||
            (refriFinal && !estado.esRefrigerado) ||
            correccion.isNotBlank()

        // Campos que de verdad rellenó esta pasada (para el brillo IA).
        val clavesNuevas = buildSet {
            if (categoriaFinal != estado.categoriaNombre) add(CAMPO_CATEGORIA)
            if (principioFinal != estado.principioActivo) add(CAMPO_PRINCIPIO)
            if (empaqueFinal != estado.empaque) add(CAMPO_EMPAQUE)
            if (cantidadFinal != estado.cantidadContenido) add(CAMPO_CANTIDAD)
            if (unidadFinal != estado.unidadMedida) add(CAMPO_UNIDAD)
            if (clasificacionAportada) add(CAMPO_CLASIFICACION)
            if (refriFinal && !estado.esRefrigerado) add(CAMPO_REFRI)
        }

        return estado.copy(
            clasificandoIa = false,
            sugerenciaIaAplicada = aportoAlgo,
            mensajeErrorIa = null,
            camposRellenadosIa = estado.camposRellenadosIa + clavesNuevas,
            nombreSugeridoCorregido = correccion,
            categoriaNombre = categoriaFinal,
            principioActivo = if (esMedicamentoFinal) principioFinal else "",
            // La IA propone un nombre, no un id del catálogo: si el nombre
            // cambia, el id viejo se limpia para no guardar una identidad
            // mezclada. Si el nombre se conserva, el id válido se mantiene.
            principioActivoId = if (
                esMedicamentoFinal &&
                principioFinal.equals(estado.principioActivo.trim(), ignoreCase = true)
            ) {
                estado.principioActivoId
            } else {
                ""
            },
            concentracionFarmaceutica = if (esMedicamentoFinal) concentracionFinal else "",
            laboratorio = if (esMedicamentoFinal) estado.laboratorio else "",
            empaque = empaqueFinal,
            cantidadContenido = cantidadFinal,
            unidadMedida = unidadFinal,
            presentacionesSugeridasIa = presentacionesFinales,
            requiereReceta = recetaFinal,
            esRefrigerado = refriFinal,
            clasificacionControl = clasificacionFinal
        )
    }
}
