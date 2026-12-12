package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compartido.logica.ConfigNacional
import com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig

/**
 * Resultado de validar en vivo o al guardar el documento fiscal (RUC / DNI) de un proveedor.
 *
 * @property esValido Verdadero si el documento cumple longitud y validación oficial (incluyendo módulo 11 para RUC PE).
 * @property listoParaConsultar Verdadero cuando el documento tiene longitud y formato válidos para consultar el padrón oficial.
 * @property mensajeEnVivo Aviso claro mientras la persona escribe (por ejemplo cuántos dígitos faltan o dígito verificador incorrecto); null si aún está vacío o es válido.
 * @property mensajeAlGuardar Aviso accionable si la persona intenta guardar con el documento vacío o inválido.
 */
data class ResultadoValidacionDocProveedor(
    val esValido: Boolean,
    val listoParaConsultar: Boolean,
    val mensajeEnVivo: String?,
    val mensajeAlGuardar: String?
)

/**
 * Única puerta de validación de documentos fiscales de proveedores (R3, R25, R28).
 *
 * Evita que el usuario quede frente a un botón deshabilitado o un error genérico:
 * indica con claridad cuántos dígitos faltan para completar el RUC (p. ej. "Te falta 1 dígito (10/11)")
 * y detecta en vivo cuando un RUC de 11 dígitos en Perú no pasa el dígito verificador SUNAT.
 */
object ProveedorDocumentoValidator {

    private val PREFIJOS_RUC_EMPRESA_PE = setOf("20", "15", "16", "17")

    /**
     * Evalúa el documento ingresado según las reglas fiscales del país activo.
     *
     * @param documentoBruto Texto ingresado por la persona (puede contener espacios).
     * @param paisIso Código ISO del país activo (vacío o `"PE"` aplica reglas de Perú).
     * @param permiteDni En el formulario manual de proveedor se admite DNI de 8 dígitos para personas naturales sin RUC; en el buscador SUNAT por RUC (`false`) se exigen siempre 11 dígitos.
     */
    fun evaluar(
        documentoBruto: String,
        paisIso: String,
        permiteDni: Boolean = true
    ): ResultadoValidacionDocProveedor {
        val limpio = documentoBruto.trim()
        val esPeru = PosDocumentoConfig.esPeru(paisIso)

        if (limpio.isBlank()) {
            val etiqueta = if (esPeru && !permiteDni) "el RUC (11 dígitos)" else "el documento fiscal"
            return ResultadoValidacionDocProveedor(
                esValido = false,
                listoParaConsultar = false,
                mensajeEnVivo = null,
                mensajeAlGuardar = "Ingresa $etiqueta del proveedor."
            )
        }

        if (!limpio.all { it.isDigit() }) {
            val msg = "El documento fiscal solo debe contener números."
            return ResultadoValidacionDocProveedor(
                esValido = false,
                listoParaConsultar = false,
                mensajeEnVivo = msg,
                mensajeAlGuardar = msg
            )
        }

        if (!esPeru) {
            val cumple = ConfigNacional.longitudDocumentoValida(limpio, paisIso)
            val msg = if (cumple) null else "Número inválido para este país (${ConfigNacional.descripcionDocs(paisIso)})."
            return ResultadoValidacionDocProveedor(
                esValido = cumple,
                listoParaConsultar = cumple,
                mensajeEnVivo = if (cumple) null else msg,
                mensajeAlGuardar = msg
            )
        }

        val len = limpio.length
        if (permiteDni && len == 8 && limpio.take(2) !in PREFIJOS_RUC_EMPRESA_PE) {
            return ResultadoValidacionDocProveedor(
                esValido = true,
                listoParaConsultar = true,
                mensajeEnVivo = null,
                mensajeAlGuardar = null
            )
        }

        if (len < 11) {
            val faltan = 11 - len
            val plural = if (faltan == 1) "" else "s"
            val msg = "Te falta${if (faltan == 1) "" else "n"} $faltan dígito$plural para completar el RUC ($len/11)."
            return ResultadoValidacionDocProveedor(
                esValido = false,
                listoParaConsultar = false,
                mensajeEnVivo = msg,
                mensajeAlGuardar = msg
            )
        }

        if (len > 11) {
            val msg = "El RUC en Perú debe tener exactamente 11 dígitos ($len ingresados)."
            return ResultadoValidacionDocProveedor(
                esValido = false,
                listoParaConsultar = false,
                mensajeEnVivo = msg,
                mensajeAlGuardar = msg
            )
        }

        if (!PosDocumentoConfig.esRucValido(limpio)) {
            val msg = "El número $limpio no corresponde a un RUC válido en SUNAT (revisa los dígitos)."
            return ResultadoValidacionDocProveedor(
                esValido = false,
                listoParaConsultar = false,
                mensajeEnVivo = msg,
                mensajeAlGuardar = msg
            )
        }

        return ResultadoValidacionDocProveedor(
            esValido = true,
            listoParaConsultar = true,
            mensajeEnVivo = null,
            mensajeAlGuardar = null
        )
    }
}
