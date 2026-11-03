package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.logica

/**
 * Qué campo se puede tocar durante una corrección y cuál lleva advertencia.
 *
 * Regla de producto pura (sin pantalla): el correo y el documento nunca se
 * editan en corrección; el resto solo si la central lo pidió (o si no indicó
 * campos, todo). Testeable en JVM.
 */
object ReglasEdicionCorreccion {

    fun esEditable(campo: String, esCorreccion: Boolean, camposACorregir: List<String>): Boolean {
        if (!esCorreccion) return true
        return when (campo) {
            "email" -> false
            "ruc" -> false
            "nombreFarmacia" -> camposACorregir.isEmpty() || camposACorregir.any {
                it.equals("nombreFarmacia", ignoreCase = true) || it.equals("nombre", ignoreCase = true)
            }

            "dueno" -> camposACorregir.isEmpty() || camposACorregir.any {
                it.equals("dueno", ignoreCase = true) || it.equals("titular", ignoreCase = true)
            }

            "telefono" -> camposACorregir.isEmpty() || camposACorregir.any {
                it.equals("telefono", ignoreCase = true) || it.equals("celular", ignoreCase = true)
            }

            "direccion" -> camposACorregir.isEmpty() || camposACorregir.any {
                it.equals("direccion", ignoreCase = true) || it.equals("ubicacion", ignoreCase = true) ||
                    it.equals("ubicacionGeo", ignoreCase = true)
            }

            else -> camposACorregir.isEmpty() || camposACorregir.any {
                it.equals(campo, ignoreCase = true)
            }
        }
    }

    fun tieneAdvertencia(campo: String, camposACorregir: List<String>): Boolean {
        if (camposACorregir.isEmpty()) return false
        return when (campo) {
            "nombreFarmacia" -> camposACorregir.any {
                it.equals("nombreFarmacia", ignoreCase = true) || it.equals("nombre", ignoreCase = true)
            }

            "dueno" -> camposACorregir.any {
                it.equals("dueno", ignoreCase = true) || it.equals("titular", ignoreCase = true)
            }

            "email" -> camposACorregir.any {
                it.equals("email", ignoreCase = true) || it.equals("correo", ignoreCase = true)
            }

            "telefono" -> camposACorregir.any {
                it.equals("telefono", ignoreCase = true) || it.equals("celular", ignoreCase = true)
            }

            "ruc" -> camposACorregir.any {
                it.equals("ruc", ignoreCase = true) || it.equals("dni", ignoreCase = true) ||
                    it.equals("documento", ignoreCase = true)
            }

            "direccion" -> camposACorregir.any {
                it.equals("direccion", ignoreCase = true) || it.equals("ubicacion", ignoreCase = true) ||
                    it.equals("ubicacionGeo", ignoreCase = true)
            }

            else -> camposACorregir.any { it.equals(campo, ignoreCase = true) }
        }
    }
}
