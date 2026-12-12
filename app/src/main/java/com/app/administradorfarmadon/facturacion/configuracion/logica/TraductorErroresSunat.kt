package com.app.administradorfarmadon.facturacion.configuracion.logica

/**
 * Diagnóstico humano de errores fiscales APISUNAT / SUNAT (R3, R19, R22).
 *
 * Convierte respuestas técnicas de pasarela en causa clara, solución en un paso
 * y sugerencia de contacto con Soporte cuando requiere intervención externa.
 */
data class DiagnosticoErrorFiscal(
    val titulo: String,
    val causa: String,
    val solucion: String,
    val sugiereSoporte: Boolean
)

/**
 * Lógica pura para diagnosticar errores de SUNAT/APISUNAT y extraer correlativos
 * desde el endpoint `/personas/lastDocument`.
 */
object TraductorErroresSunat {

    fun diagnosticar(errorCrudo: String): DiagnosticoErrorFiscal {
        val raw = errorCrudo.trim()
        val msg = raw.lowercase()

        return when {
            msg.contains("401") ||
                msg.contains("403") ||
                msg.contains("token") ||
                msg.contains("personaid") ||
                msg.contains("no autoriz") ||
                msg.contains("credencial") ||
                msg.contains("unauthorized") -> DiagnosticoErrorFiscal(
                titulo = "Revisa tus claves de facturación",
                causa = "El ID o Token de APISUNAT no coinciden con tu cuenta.",
                solucion = "1. Entra a Configuración (arriba a la derecha).  2. Verifica tus claves y vuelve a enviar.",
                sugiereSoporte = true
            )

            msg.contains("certificado") ||
                msg.contains("cdt") ||
                msg.contains("firma") ||
                msg.contains("vencid") ||
                msg.contains("1032") ||
                msg.contains("2017") ||
                msg.contains("certificate") -> DiagnosticoErrorFiscal(
                titulo = "Certificado digital vencido o faltante",
                causa = "Tu firma digital en APISUNAT venció o no está cargada.",
                solucion = "1. Sube o renueva tu certificado en apisunat.com.  2. Vuelve aquí y toca «Enviar a SUNAT».",
                sugiereSoporte = true
            )

            msg.contains("sol") ||
                msg.contains("usuario secundario") ||
                msg.contains("clave") ||
                msg.contains("0100") ||
                msg.contains("2324") -> DiagnosticoErrorFiscal(
                titulo = "Falta permiso en tu Clave SOL",
                causa = "El usuario secundario de SUNAT no tiene permiso para emitir.",
                solucion = "1. Activa el permiso en SUNAT (SOL).  2. Vuelve aquí y toca «Enviar a SUNAT».",
                sugiereSoporte = true
            )

            msg.contains("numeraci") ||
                msg.contains("1033") ||
                msg.contains("ya fue emitid") ||
                msg.contains("duplicad") -> DiagnosticoErrorFiscal(
                titulo = "Este número ya existía en SUNAT",
                causa = "SUNAT ya había recibido antes este mismo número.",
                solucion = "1. Ve a Configuración y toca «Sincronizar correlativos».  2. Si el cliente necesita comprobante, emite uno nuevo en Ventas.",
                sugiereSoporte = false
            )

            msg.contains("ruc") ||
                msg.contains("contribuyente") ||
                msg.contains("inhabilit") ||
                msg.contains("baja definitiva") ||
                msg.contains("2010") -> DiagnosticoErrorFiscal(
                titulo = "El RUC tiene una observación en SUNAT",
                causa = "El RUC no coincide con la cuenta o está restringido en SUNAT.",
                solucion = "1. Revisa el RUC en Configuración.  2. Si persiste, compártelo con Soporte Brixo.",
                sugiereSoporte = true
            )

            msg.contains("3462") ||
                msg.contains("tasa del igv") ||
                msg.contains("tasa vigente") -> DiagnosticoErrorFiscal(
                titulo = "El porcentaje de IGV salió distinto al 18%",
                causa = "Se intentó enviar con un porcentaje de impuesto incorrecto.",
                solucion = "1. Toca «Enviar a SUNAT» arriba para enviarlo corregido.  2. Si SUNAT ya lo cerró, emite uno nuevo en Ventas.",
                sugiereSoporte = false
            )

            msg.contains("4269") ||
                msg.contains("codigo de producto") ||
                msg.contains("sellersitemidentification") -> DiagnosticoErrorFiscal(
                titulo = "Código de producto muy largo",
                causa = "Un producto tenía un código interno más largo de lo que acepta SUNAT.",
                solucion = "Toca «Enviar a SUNAT» arriba para enviarlo con el código ajustado.",
                sugiereSoporte = false
            )

            msg.contains("2116") ||
                msg.contains("2325") ||
                msg.contains("comprobante origen") ||
                msg.contains("no existe") && msg.contains("referencia") -> DiagnosticoErrorFiscal(
                titulo = "Primero falta enviar la boleta original",
                causa = "SUNAT no acepta una Nota de Crédito si la boleta original aún no fue aceptada.",
                solucion = "1. Envía primero la boleta original.  2. Luego vuelve aquí y toca «Enviar a SUNAT».",
                sugiereSoporte = false
            )

            msg.contains("excepción técnica antes de validación sunat") -> DiagnosticoErrorFiscal(
                titulo = "SUNAT devolvió una observación al validar",
                causa = "Este envío anterior no guardó el detalle exacto de SUNAT.",
                solucion = "Toca «Enviar a SUNAT» arriba para consultar la causa exacta o reemplazarlo automáticamente.",
                sugiereSoporte = false
            )

            msg.contains("timeout") ||
                msg.contains("failed to connect") ||
                msg.contains("unable to resolve") ||
                msg.contains("conexión") ||
                msg.contains("red") ||
                msg.contains("502") ||
                msg.contains("503") ||
                msg.contains("504") -> DiagnosticoErrorFiscal(
                titulo = "No hubo internet al intentar enviar",
                causa = "Tu comprobante está guardado; solo faltó conexión con SUNAT.",
                solucion = "Cuando tengas internet, toca «Enviar a SUNAT» arriba.",
                sugiereSoporte = false
            )

            else -> {
                val causaLimpia = raw
                    .replace(Regex("^(SUNAT EXCEPCIÓN:|SUNAT RECHAZÓ:|Error HTTP \\d+:|Falla de red:)\\s*", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\s*-?\\s*Detalle:.*$", RegexOption.IGNORE_CASE), "")
                    .trim()
                    .ifBlank { "SUNAT encontró un dato por revisar en este comprobante." }
                DiagnosticoErrorFiscal(
                    titulo = "No se pudo completar el envío",
                    causa = causaLimpia,
                    solucion = "Revisa los datos del cliente y productos. Si vuelve a fallar, avisa a Soporte Brixo.",
                    sugiereSoporte = true
                )
            }
        }
    }

    /**
     * Extrae el correlativo entero desde la respuesta JSON de APISUNAT `/personas/lastDocument`.
     * Implementado con análisis puro (sin `org.json.JSONObject`) para ser 100% determinista
     * tanto en Android como en pruebas unitarias JVM.
     * Devuelve `null` si la respuesta no contiene un número válido o representa sin emisiones.
     */
    fun extraerCorrelativoDeRespuesta(responseBody: String): Long? {
        val raw = responseBody.trim()
        if (raw.isBlank()) return null

        val clavesDirectas = listOf("correlativo", "lastNumber", "number", "numero")
        for (clave in clavesDirectas) {
            val matchNum = Regex(""""$clave"\s*:\s*(\d+)""").find(raw)
            if (matchNum != null) {
                matchNum.groupValues[1].toLongOrNull()?.takeIf { it > 0L }?.let { return it }
            }
            val matchStr = Regex(""""$clave"\s*:\s*"([^"]+)"""").find(raw)
            if (matchStr != null) {
                extraerDigitosFinales(matchStr.groupValues[1])?.let { return it }
            }
        }

        val clavesDoc = listOf("suggestedNumber", "lastDocument", "document", "numeroCompleto", "fileName")
        for (clave in clavesDoc) {
            val matchStr = Regex(""""$clave"\s*:\s*"([^"]+)"""").find(raw)
            if (matchStr != null) {
                extraerDigitosFinales(matchStr.groupValues[1])?.let { return it }
            }
        }
        return null
    }

    private fun extraerDigitosFinales(valor: String): Long? {
        val limpio = valor.trim()
        if (limpio.isBlank()) return null
        val parteNumerica = limpio.substringAfterLast('-', limpio)
            .filter { it.isDigit() }
        return parteNumerica.toLongOrNull()?.takeIf { it > 0L }
    }
}
