package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto

enum class CampoFichaFarmaceutica {
    PRINCIPIO_ACTIVO,
    CONCENTRACION,
    PRINCIPIOS_ADICIONALES,
    CONDICION_COMERCIAL,
    REGISTRO_SANITARIO
}

data class ErrorFichaFarmaceutica(
    val campo: CampoFichaFarmaceutica,
    val mensaje: String
)

/**
 * Validador puro de la ficha farmacéutica (R28, R3, R19).
 *
 * Kotlin puro sin dependencias de Android ni Compose.
 * Única fuente autoritativa de validación y mensajes de error para la ficha médica.
 *
 * El medicamento nace con lo esencial: nombre, categoría, presentación y su
 * principio activo del catálogo. Concentración, forma farmacéutica, laboratorio,
 * registro sanitario y condición comercial son opcionales y se completan
 * cuando la persona los tiene a mano: lo que se escribe se valida de verdad,
 * lo que queda vacío se respeta como pendiente editable, no bloquea el alta
 * (decisión del dueño: la ficha de mostrador no es un trámite de 7 campos).
 */
object ValidadorFichaFarmaceutica {

    /**
     * Valida la ficha farmacéutica con lo esencial y la honestidad de lo escrito.
     *
     * Exige el principio activo (la identidad farmacológica del medicamento) y
     * valida cualquier dato opcional que la persona haya escrito: una dosis
     * parcial o de unidad inexistente es un error real que se corrige en su
     * campo; un dato vacío es una decisión de la persona, no un rechazo.
     *
     * @param esMedicamento true si la ficha es de un medicamento.
     * @param principioActivo Nombre del principio activo elegido del catálogo.
     * @param concentracion Valor de la dosis escrita ("500"), vacío si no se escribió.
     * @param concentracionUnidad Unidad de la dosis ("mg"), vacía si no se escribió.
     * @param condicionComercial Condición elegida (COMERCIAL o GENERICO), vacía si no.
     * @param registroSanitario Registro sanitario escrito, vacío si no.
     * @param principiosAdicionales Principios extra de la ficha, cada uno con su dosis opcional.
     * @return Errores por campo con su mensaje claro; vacío cuando la ficha puede guardarse.
     */
    fun validar(
        esMedicamento: Boolean,
        principioActivo: String,
        concentracion: String,
        concentracionUnidad: String,
        condicionComercial: String,
        registroSanitario: String,
        principiosAdicionales: List<PrincipioActivoProducto> = emptyList()
    ): List<ErrorFichaFarmaceutica> {
        val errores = mutableListOf<ErrorFichaFarmaceutica>()

        if (esMedicamento && principioActivo.isBlank()) {
            errores.add(
                ErrorFichaFarmaceutica(
                    CampoFichaFarmaceutica.PRINCIPIO_ACTIVO,
                    "Ingresa el principio activo del medicamento."
                )
            )
        }

        // Opcional pero honesto: si la persona escribió una dosis, tiene que
        // ser una dosis real del catálogo, con su valor y su unidad. El valor
        // puede traer la unidad ya escrita («500 mg» en un solo campo, típico
        // de fichas legadas y de lo que se copia entre sedes): se separa
        // primero y se valida la pareja real, sin rechazar lo legible.
        if (esMedicamento && concentracion.isNotBlank()) {
            val (valorEfectivo, unidadEfectiva) = if (
                concentracionUnidad.isNotBlank() &&
                CatalogoFarmaceutico.esDosisValida(concentracion, concentracionUnidad)
            ) {
                concentracion to concentracionUnidad
            } else {
                val (valorSeparado, unidadSeparada) =
                    CatalogoFarmaceutico.separarDosis(concentracion)
                valorSeparado to concentracionUnidad.ifBlank { unidadSeparada }
            }
            if (!CatalogoFarmaceutico.esDosisValida(valorEfectivo, unidadEfectiva)) {
                errores.add(
                    ErrorFichaFarmaceutica(
                        CampoFichaFarmaceutica.CONCENTRACION,
                        "La dosis escrita no es válida (ej. 500 mg)."
                    )
                )
            }
        }

        if (esMedicamento && principiosAdicionales.isNotEmpty()) {
            validarPrincipiosAdicionales(
                principioPrincipal = principioActivo,
                principiosAdicionales = principiosAdicionales
            )?.let { mensaje ->
                errores.add(
                    ErrorFichaFarmaceutica(
                        CampoFichaFarmaceutica.PRINCIPIOS_ADICIONALES,
                        mensaje
                    )
                )
            }
        }

        if (condicionComercial.isNotBlank() &&
            CatalogoFarmaceutico.normalizarCondicionComercial(condicionComercial).isBlank()
        ) {
            errores.add(
                ErrorFichaFarmaceutica(
                    CampoFichaFarmaceutica.CONDICION_COMERCIAL,
                    "Elige si el producto es Comercial o Genérico."
                )
            )
        }

        if (registroSanitario.length > CatalogoFarmaceutico.REGISTRO_SANITARIO_MAXIMO) {
            errores.add(
                ErrorFichaFarmaceutica(
                    CampoFichaFarmaceutica.REGISTRO_SANITARIO,
                    "El registro sanitario no puede exceder los ${CatalogoFarmaceutico.REGISTRO_SANITARIO_MAXIMO} caracteres."
                )
            )
        }

        return errores
    }

    /**
     * Valida que los principios adicionales no estén vacíos, no repitan nombres
     * ni tengan una concentración escrita a medias.
     */
    private fun validarPrincipiosAdicionales(
        principioPrincipal: String,
        principiosAdicionales: List<PrincipioActivoProducto>
    ): String? {
        val vistos = mutableSetOf<String>()
        val principalNorm = principioPrincipal.trim().lowercase()
        if (principalNorm.isNotBlank()) vistos.add(principalNorm)

        for (adicional in principiosAdicionales) {
            val nombre = adicional.nombre.trim()
            if (nombre.isBlank()) {
                return "Elige el principio activo adicional del catálogo."
            }
            val clave = nombre.lowercase()
            if (!vistos.add(clave)) {
                return "No repitas el mismo principio activo en la ficha ($nombre)."
            }

            val dosisCruda = adicional.concentracion.trim()
            if (dosisCruda.isNotBlank()) {
                val (valor, unidadCruda) = CatalogoFarmaceutico.separarDosis(dosisCruda)
                val unidad = CatalogoFarmaceutico.normalizarUnidadConcentracion(unidadCruda)
                if (valor.isBlank() || unidad.isBlank() || !CatalogoFarmaceutico.esDosisValida(valor, unidad)) {
                    return "La dosis de $nombre no es válida (ej. 125 mg)."
                }
            }
        }
        return null
    }
}
