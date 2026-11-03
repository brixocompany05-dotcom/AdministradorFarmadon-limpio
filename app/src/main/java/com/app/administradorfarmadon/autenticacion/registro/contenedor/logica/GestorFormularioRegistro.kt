package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import android.content.Context
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.logica.UbicacionHelper
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import com.app.administradorfarmadon.compartido.normalizarDocumento

/**
 * Formulario del registro (paso 1 + elección de plan): cada toque escribe el
 * estado y nada más. La validación vive en Paso1Validator; el envío decide.
 */
class GestorFormularioRegistro(
    private val actualizar: ((RegistroFarmaciaUiState) -> RegistroFarmaciaUiState) -> Unit,
    private val context: Context,
    private val recalcularCatalogo: (RegistroFarmaciaUiState) -> RegistroFarmaciaUiState,
    private val alElegirPlan: (PlanSuscripcion) -> Unit
) {

    /** País → moneda/prefijo derivan del catálogo (jamás se editan a mano). */
    fun setPais(iso: String, monedaIso: String, simboloMoneda: String) {
        actualizar { currentState ->
            val isoNormalizado = iso.uppercase()
            val cambioDePais = currentState.paso1.paisIso != isoNormalizado
            // Cambiar de país invalida documento y teléfono tipados con la regla anterior.
            val p1 = currentState.paso1.copy(
                paisIso = isoNormalizado,
                monedaIso = monedaIso,
                monedaSimbolo = simboloMoneda,
                ruc = if (cambioDePais) "" else currentState.paso1.ruc,
                telefono = if (cambioDePais) "" else currentState.paso1.telefono,
                erroresCampos = currentState.paso1.erroresCampos.toMutableMap().apply {
                    remove("pais"); remove("ruc"); remove("telefono")
                }
            )
            // El catálogo depende del país: si el plan elegido pertenece a otro
            // país, se suelta la selección para forzar una elección real y visible.
            recalcularCatalogo(currentState.copy(paso1 = p1))
        }
    }

    fun onFieldChanged(field: String, value: String) {
        actualizar { currentState ->
            val nextErrors = currentState.paso1.erroresCampos.toMutableMap().apply {
                remove(field)
            }

            var nextPaso1 = currentState.paso1.copy(erroresCampos = nextErrors)

            nextPaso1 = when (field) {
                "nombreFarmacia" -> nextPaso1.copy(nombreFarmacia = value)
                "dueno" -> nextPaso1.copy(dueno = value)
                "email" -> nextPaso1.copy(email = value.filterNot { it.isWhitespace() })
                "contrasena" -> {
                    val clean = value.filterNot { it.isWhitespace() }
                    val errors = nextErrors.toMutableMap()
                    if (currentState.paso1.confirmarContrasena.isNotEmpty() && clean != currentState.paso1.confirmarContrasena) {
                        errors["confirmarContrasena"] = "Las contraseñas no coinciden"
                    } else if (clean == currentState.paso1.confirmarContrasena) {
                        errors.remove("confirmarContrasena")
                    }
                    nextPaso1.copy(contrasena = clean, erroresCampos = errors)
                }

                "confirmarContrasena" -> {
                    val clean = value.filterNot { it.isWhitespace() }
                    val errors = nextErrors.toMutableMap()
                    if (clean.isNotEmpty() && clean != currentState.paso1.contrasena) {
                        errors["confirmarContrasena"] = "Las contraseñas no coinciden"
                    } else {
                        errors.remove("confirmarContrasena")
                    }
                    nextPaso1.copy(confirmarContrasena = clean, erroresCampos = errors)
                }

                "telefono" -> nextPaso1.copy(telefono = value.filter { it.isDigit() || it == '+' })
                "ruc" -> nextPaso1.copy(ruc = value.normalizarDocumento())
                "direccion" -> nextPaso1.copy(direccion = value, latitud = null, longitud = null)
                "notaAclaratoria" -> nextPaso1.copy(notaAclaratoria = value)
                else -> nextPaso1
            }


            currentState.copy(paso1 = nextPaso1)
        }
    }

    fun onAddressSelected(direccion: String, latitud: Double?, longitud: Double?) {
        actualizar { currentState ->
            val nextPaso1 = currentState.paso1.copy(
                direccion = direccion,
                latitud = latitud,
                longitud = longitud,
                erroresCampos = currentState.paso1.erroresCampos.toMutableMap().apply { remove("direccion") }
            )
            currentState.copy(paso1 = nextPaso1)
        }
    }

    fun onLocationManual(latitud: Double, longitud: Double) {
        actualizar { currentState ->
            val nextPaso1 = currentState.paso1.copy(latitud = latitud, longitud = longitud)
            currentState.copy(paso1 = nextPaso1)
        }

        UbicacionHelper.obtenerDireccion(context, latitud, longitud) { address ->
            actualizar { currentState ->
                val actual = currentState.paso1.direccion
                val lower = actual.lowercase()
                val esMzLt = lower.contains("mz") || lower.contains("lt") || lower.contains("manzana") || lower.contains("lote")
                if (esMzLt) return@actualizar currentState
                val p1 = currentState.paso1.copy(direccion = address)
                currentState.copy(paso1 = p1)
            }
        }
    }

    fun elegirPlan(plan: PlanSuscripcion) {
        actualizar { currentState ->
            val nextPaso2 = currentState.paso2.copy(planSeleccionado = plan, aviso = null)
            currentState.copy(paso2 = nextPaso2)
        }
        alElegirPlan(plan)
    }
}
