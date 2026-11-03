package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CondicionVenta

enum class CampoFichaFarmaceutica {
    PRINCIPIO_ACTIVO,
    CONCENTRACION,
    FORMA_FARMACEUTICA,
    LABORATORIO,
    CONDICION_COMERCIAL,
    CLASIFICACION_CONTROL,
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
 */
object ValidadorFichaFarmaceutica {

    fun validar(
        esMedicamento: Boolean,
        principioActivo: String,
        concentracion: String,
        concentracionUnidad: String,
        formaFarmaceutica: String,
        condicionComercial: String,
        clasificacionControl: String,
        registroSanitario: String,
        laboratorio: String
    ): List<ErrorFichaFarmaceutica> {
        val errores = mutableListOf<ErrorFichaFarmaceutica>()

        if (esMedicamento) {
            if (principioActivo.isBlank()) {
                errores.add(
                    ErrorFichaFarmaceutica(
                        CampoFichaFarmaceutica.PRINCIPIO_ACTIVO,
                        "Ingresa el principio activo del medicamento."
                    )
                )
            }

            if (concentracion.isBlank() || concentracionUnidad.isBlank() || !CatalogoFarmaceutico.esDosisValida(concentracion, concentracionUnidad)) {
                errores.add(
                    ErrorFichaFarmaceutica(
                        CampoFichaFarmaceutica.CONCENTRACION,
                        "Ingresa una dosis o concentración válida del medicamento (ej. 500 mg)."
                    )
                )
            }

            if (registroSanitario.isBlank()) {
                errores.add(
                    ErrorFichaFarmaceutica(
                        CampoFichaFarmaceutica.REGISTRO_SANITARIO,
                        "Escribe el registro sanitario del medicamento."
                    )
                )
            }

            if (laboratorio.isBlank()) {
                errores.add(
                    ErrorFichaFarmaceutica(
                        CampoFichaFarmaceutica.LABORATORIO,
                        "Elige el laboratorio del medicamento."
                    )
                )
            }

            if (formaFarmaceutica.isBlank()) {
                errores.add(
                    ErrorFichaFarmaceutica(
                        CampoFichaFarmaceutica.FORMA_FARMACEUTICA,
                        "Elige la forma farmacéutica del medicamento."
                    )
                )
            }

            if (condicionComercial.isBlank() || CatalogoFarmaceutico.normalizarCondicionComercial(condicionComercial).isBlank()) {
                errores.add(
                    ErrorFichaFarmaceutica(
                        CampoFichaFarmaceutica.CONDICION_COMERCIAL,
                        "Elige si el producto es Comercial o Genérico."
                    )
                )
            }

            if (clasificacionControl.isBlank() || CondicionVenta.desdeClave(clasificacionControl) == null) {
                errores.add(
                    ErrorFichaFarmaceutica(
                        CampoFichaFarmaceutica.CLASIFICACION_CONTROL,
                        "Elige la condición de venta válida del producto."
                    )
                )
            }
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
}
