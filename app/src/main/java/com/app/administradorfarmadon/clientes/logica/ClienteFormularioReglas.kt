package com.app.administradorfarmadon.clientes.logica

import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.compartido.logica.ConfigNacional
import com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises

/** Resultado determinístico de validación del formulario de cliente en CRM. */
data class ValidacionClienteForm(
    val tipoDocumentoNormalizado: String = "DNI",
    val numeroDocumentoLimpio: String = "",
    val nombreLimpio: String = "",
    val telefonoLimpio: String = "",
    val esValido: Boolean = false,
    val mensajePendiente: String? = null
)

/**
 * Reglas puras JVM para registro, edición y selectores de documento de clientes.
 *
 * Pide únicamente lo indispensable (tipo/número de documento válido + nombre) sin
 * obligar campos opcionales (WhatsApp, dirección, notas) ni permitir guardar estados inválidos.
 */
object ClienteFormularioReglas {

    /** Tipos de documento disponibles para el selector según el país operativo. */
    fun opcionesTipoDocumento(paisIso: String, tipoActual: String = ""): List<String> {
        val base = ConfigNacional.codigosDocs(paisIso)
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf("DNI", "RUC") }
            .toMutableList()

        val actualNorm = tipoActual.trim().uppercase()
        if (actualNorm.isNotBlank() &&
            actualNorm != "NINGUNO" &&
            actualNorm !in base
        ) {
            base.add(actualNorm)
        }
        return base.distinct()
    }

    /** Limpia el número según las reglas de caracteres del país y tipo seleccionado. */
    fun limpiarNumeroDocumento(numero: String, tipoDocumento: String, paisIso: String): String {
        val tipoNorm = tipoDocumento.trim().uppercase()
        val normalizado = CatalogoPaises.normalizarDocumento(paisIso, numero)
        val p = paisIso.trim().uppercase()
        if (p.isBlank() || p == "PE") {
            return when (tipoNorm) {
                "DNI" -> normalizado.filter { it.isDigit() }.take(8)
                "RUC" -> normalizado.filter { it.isDigit() }.take(11)
                else -> normalizado.take(15)
            }
        }
        return normalizado
    }

    /** Deduce tipo y número limpio iniciales al abrir creación o edición desde datos existentes. */
    fun resolverEstadoInicial(
        cliente: ClienteFarmacia?,
        paisIso: String
    ): Pair<String, String> {
        val numeroRaw = cliente?.numeroDocumento?.takeIf { it.isNotBlank() }
            ?: cliente?.id?.takeIf { it.isNotBlank() }
            ?: ""
        val numLimpio = CatalogoPaises.normalizarDocumento(paisIso, numeroRaw)
        val tipoRaw = cliente?.tipoDocumento?.trim()?.uppercase().orEmpty()
        val opciones = opcionesTipoDocumento(paisIso, tipoRaw)

        val tipoFinal = when {
            tipoRaw.isNotBlank() && tipoRaw != "NINGUNO" && tipoRaw in opciones -> tipoRaw
            numLimpio.isNotBlank() -> ConfigNacional.tipoPorLongitud(numLimpio, paisIso)
                ?: CatalogoPaises.tipoSugerido(paisIso, numLimpio)
            else -> opciones.firstOrNull() ?: "DNI"
        }
        return tipoFinal to numLimpio
    }

    /** Valida el formulario completo sin forzar los campos opcionales. */
    fun validar(
        tipoDocumento: String,
        numeroDocumento: String,
        nombre: String,
        telefono: String,
        paisIso: String
    ): ValidacionClienteForm {
        val tipo = tipoDocumento.trim().uppercase().ifBlank { "DNI" }
        val num = CatalogoPaises.normalizarDocumento(paisIso, numeroDocumento).trim()
        val nom = nombre.trim()
        val tel = CatalogoPaises.telefonoSinPrefijo(paisIso, telefono).filter { it.isDigit() }
        val esPe = paisIso.isBlank() || paisIso.trim().uppercase() == "PE"

        val mensaje: String? = when {
            num.isBlank() -> "Ingresa el número de $tipo."
            !ConfigNacional.validaDocumento(tipo, num, paisIso) -> {
                if (esPe) {
                    when (tipo) {
                        "DNI" -> "El DNI debe tener 8 dígitos (llevas ${num.length})."
                        "RUC" -> "El RUC debe tener 11 dígitos (llevas ${num.length})."
                        else -> "Documento inválido (${ConfigNacional.descripcionDocs(paisIso)})."
                    }
                } else {
                    "Documento inválido (${ConfigNacional.descripcionDocs(paisIso)})."
                }
            }
            esPe && tipo == "RUC" && !PosDocumentoConfig.esRucValido(num) ->
                "El RUC de 11 dígitos no es válido (dígito verificador incorrecto)."
            nom.isBlank() || nom.equals("Consumidor Final", ignoreCase = true) ->
                "Ingresa el nombre completo o razón social."
            telefono.isNotBlank() && tel.length !in 7..15 ->
                "El celular debe tener entre 7 y 15 dígitos, o déjalo vacío."
            else -> null
        }

        return ValidacionClienteForm(
            tipoDocumentoNormalizado = tipo,
            numeroDocumentoLimpio = num,
            nombreLimpio = nom,
            telefonoLimpio = tel,
            esValido = mensaje == null,
            mensajePendiente = mensaje
        )
    }
}
