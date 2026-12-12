package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.FichaHeredable

/**
 * Puerta única para heredar al formulario la ficha de otra sede (R25).
 *
 * Es la misma filosofía que la ayuda ([ReglaAplicacionIa]): solo rellena lo
 * que está VACÍO, nunca borra ni pisa lo que la persona escribió, y deja el
 * formulario en un estado que el propio guardado acepta.
 *
 * - Nombre, concentración, categoría y envase se heredan solo si están vacíos.
 * - El envase y el contenido salen SIEMPRE del envase canónico de la ficha
 *   (raíz del documento), nunca de una presentación fraccionada de venta: la
 *   ficha nueva conserva la misma identidad que su sede hermana.
 * - Envase y unidad son UNA sola decisión: si la pareja heredada no combina,
 *   no se aplica ninguna de las dos y se respeta lo que ya había.
 * - Receta y refrigerado solo se encienden; jamás se apagan.
 * - Fraccionable se apaga si el envase final es indivisible, igual que al
 *   elegir el envase a mano: el guardado rechaza esa pareja y la ficha no
 *   puede nacer en un estado que su propia puerta va a rebotar.
 * - El stock no se hereda: la ficha nueva nace en 0 en esta sede.
 */
object ReglaFichaHeredada {

    /**
     * Aplica la ficha heredada al formulario de creación.
     *
     * @param estado Formulario tal como está ahora.
     * @param ficha Ficha real de la otra sede.
     * @return El formulario con lo que faltaba, y la tarjeta ya consumida.
     */
    fun aplicar(
        estado: CrearProductoUiState,
        ficha: FichaHeredable
    ): CrearProductoUiState {
        val envase = ficha.envaseCanonico

        val nombreFinal = if (estado.nombre.isBlank()) ficha.nombre.take(120) else estado.nombre

        // La categoría heredada entra por la MISMA regla que cualquier
        // categoría: si el catálogo la prohíbe, no se escribe.
        val categoriaFinal = if (estado.categoriaNombre.isBlank() &&
            ficha.categoriaNombre.isNotBlank() &&
            !ReglaCategoriaIa.esProhibida(ficha.categoriaNombre)
        ) {
            CatalogoEmpaques.limpiarCategoria(ficha.categoriaNombre)
        } else {
            estado.categoriaNombre
        }

        val principioFinal = if (estado.principioActivo.isBlank()) {
            ficha.principioActivo.take(100)
        } else {
            estado.principioActivo
        }

        var empaqueFinal = if (estado.empaque.isBlank() && envase.empaque.isNotBlank()) {
            CatalogoEmpaques.normalizarEmpaque(envase.empaque)
        } else {
            estado.empaque
        }

        var unidadFinal = if (estado.unidadMedida.isBlank() && envase.unidadMedida.isNotBlank()) {
            CatalogoEmpaques.normalizarUnidad(envase.unidadMedida)
        } else {
            estado.unidadMedida
        }

        val formaFinal = if (estado.formaFarmaceutica.isBlank() && ficha.formaFarmaceutica.isNotBlank()) {
            CatalogoFarmaceutico.normalizarForma(ficha.formaFarmaceutica)
        } else {
            estado.formaFarmaceutica
        }

        // Envase y unidad se aplican juntos o no se aplican: la app jamás deja
        // el formulario en una combinación que su propio guardado rechaza.
        val formaIncompatible = formaFinal.isNotBlank() && if (
            empaqueFinal.isNotBlank() && unidadFinal.isNotBlank()
        ) {
            CatalogoFarmaceutico.errorFormaEmpaqueYUnidad(
                formaFinal,
                empaqueFinal,
                unidadFinal
            ) != null
        } else {
            CatalogoFarmaceutico.errorFormaYEmpaque(formaFinal, empaqueFinal) != null ||
                CatalogoFarmaceutico.errorFormaYUnidad(formaFinal, unidadFinal) != null
        }
        if (!CatalogoEmpaques.combinaEnvaseYUnidad(empaqueFinal, unidadFinal) || formaIncompatible) {
            if (empaqueFinal != estado.empaque) empaqueFinal = estado.empaque
            if (unidadFinal != estado.unidadMedida) unidadFinal = estado.unidadMedida
        }

        val cantidadFinal = if (estado.cantidadContenido.isBlank()) {
            CatalogoEmpaques.normalizarCantidad(envase.cantidadTexto, unidadFinal)
        } else {
            CatalogoEmpaques.normalizarCantidad(estado.cantidadContenido, unidadFinal)
        }

        val recetaFinal = estado.requiereReceta || ficha.requiereReceta
        val refriFinal = estado.esRefrigerado || ficha.esRefrigerado
        val primera = ficha.principiosActivos.firstOrNull { it.principal }
            ?: ficha.principiosActivos.firstOrNull()
        val adicionales = ficha.principiosActivos
            .filter { it !== primera }
            .map { it.copy(principal = false) }
        val concentracionFinal = when {
            estado.concentracionFarmaceutica.isNotBlank() -> estado.concentracionFarmaceutica
            !primera?.concentracion.isNullOrBlank() -> primera.concentracion
            ficha.concentracionFarmaceutica.isNotBlank() -> ficha.concentracionFarmaceutica
            else -> ""
        }
        val registroSanitarioFinal = if (estado.registroSanitario.isBlank() && ficha.registroSanitario.isNotBlank()) {
            ficha.registroSanitario.take(CatalogoFarmaceutico.REGISTRO_SANITARIO_MAXIMO)
        } else {
            estado.registroSanitario
        }
        val condicionComercialFinal = if (estado.condicionComercial.isBlank() && ficha.condicionComercial.isNotBlank()) {
            CatalogoFarmaceutico.normalizarCondicionComercial(ficha.condicionComercial)
        } else {
            estado.condicionComercial
        }
        val esMedicamentoFinal = recetaFinal || refriFinal ||
            principioFinal.isNotBlank() ||
            formaFinal.isNotBlank() ||
            concentracionFinal.isNotBlank() ||
            registroSanitarioFinal.isNotBlank()
        val clasificacionFinal = when {
            !esMedicamentoFinal -> "VENTA_LIBRE"
            ficha.clasificacionControl.isNotBlank() -> ficha.clasificacionControl.uppercase()
            else -> estado.clasificacionControl
        }

        return estado.copy(
            nombre = nombreFinal,
            categoriaNombre = categoriaFinal,
            principioActivo = primera?.nombre ?: principioFinal,
            principioActivoId = primera?.principioId ?: "",
            concentracionFarmaceutica = concentracionFinal,
            formaFarmaceutica = formaFinal,
            registroSanitario = registroSanitarioFinal,
            condicionComercial = condicionComercialFinal,
            principiosActivosAdicionales = adicionales,
            laboratorio = if (esMedicamentoFinal && estado.laboratorio.isBlank() && ficha.laboratorio.isNotBlank()) {
                ficha.laboratorio.trim()
            } else if (esMedicamentoFinal) {
                estado.laboratorio
            } else {
                ""
            },
            empaque = empaqueFinal,
            cantidadContenido = cantidadFinal,
            unidadMedida = unidadFinal,
            requiereReceta = recetaFinal,
            esRefrigerado = refriFinal,
            clasificacionControl = clasificacionFinal,
            // Botella, tubo, ampolla, líquidos y envases de 1 unidad no se
            // venden fraccionados: la misma regla que la puerta de guardado.
            permiteFraccionar = if (!CatalogoEmpaques.permiteFraccionarPresentacion(
                    empaqueFinal,
                    unidadFinal,
                    cantidadFinal
                )
            ) {
                false
            } else {
                estado.permiteFraccionar
            },
            // La propuesta ya se usó: se cierra y no queda nada flotando.
            fichaOtraSede = null,
            // Una propuesta de la ayuda pendiente ya no corresponde a esta ficha.
            sugerenciaPendienteIa = null
        ).limpiarEstadoGuardado()
    }
}
