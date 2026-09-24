package com.app.administradorfarmadon.compartido.logica

import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.organizacion.modelo.PaisNacional

/**
 * Puerta única de reglas nacionales publicadas por BrixoPanel.
 *
 * La ficha PUBLICADA se cachea en memoria al entrar (login/sidebar la refrescan);
 * cada venta congela su snapshot. Sin ficha cacheada rige legado explícito
 * pre-ficha (Perú), jamás un valor inventado en silencio.
 */
object ConfigNacional {

    /** PUBLICADA: rige. NO_PUBLICADA: ausencia confirmada (doc falta o borrador). DESCONOCIDO: sin lectura aún o sin red (no bloquea offline). */
    enum class EstadoFicha { DESCONOCIDO, PUBLICADA, NO_PUBLICADA }

    @Volatile
    var pais: PaisNacional? = null
        private set

    @Volatile
    var estado: EstadoFicha = EstadoFicha.DESCONOCIDO
        private set

    /**
     * @param confirmadaAusencia true solo cuando el servidor respondió y NO hay
     * doc PUBLICADO (borrador, revisión o inexistente). Un fallo de red NO toca
     * el estado: la última verdad conocida sigue rigiendo offline.
     */
    fun actualizar(publicado: PaisNacional?, confirmadaAusencia: Boolean = false) {
        val ok = publicado?.takeIf { it.publicado() }
        pais = ok
        estado = when {
            ok != null -> EstadoFicha.PUBLICADA
            confirmadaAusencia -> EstadoFicha.NO_PUBLICADA
            else -> estado
        }
    }

    private fun vigentePara(paisIso: String): PaisNacional? {
        val p = pais ?: return null
        return if (p.iso.equals(paisIso.trim(), ignoreCase = true)) p else null
    }

    /** ¿El documento cumple el formato de SU país? (número ya normalizado). */
    fun validaDocumento(tipo: String, numeroLimpio: String, paisIso: String): Boolean {
        val v = vigentePara(paisIso)
        if (v != null) {
            return v.documentos.any {
                it.codigo.equals(tipo.trim(), ignoreCase = true) &&
                    numeroLimpio.length in it.min..it.max && it.min > 0
            }
        }
        // Legado explícito pre-ficha (PE). Resto: catálogo local, sin verificadores inventados.
        val p = paisIso.trim().uppercase()
        if (p.isBlank() || p == "PE") {
            val t = tipo.trim().uppercase()
            return (t == "DNI" && numeroLimpio.length == 8) || (t == "RUC" && numeroLimpio.length == 11)
        }
        return CatalogoPaises.documentoValido(paisIso, numeroLimpio)
    }

    /** Código del ente fiscal para el documento (PE-SUNAT: DNI=1, RUC=6). Null = no mapeado. */
    fun codigoFiscalDoc(tipo: String, numeroLimpio: String, paisIso: String): String? {
        val v = vigentePara(paisIso) ?: return null
        val doc = v.documentos.find {
            it.codigo.equals(tipo.trim(), ignoreCase = true) && numeroLimpio.length in it.min..it.max
        } ?: v.documentos.find { numeroLimpio.length in it.min..it.max && it.min > 0 }
        return doc?.codigoSunat?.ifBlank { null }
    }

    /** Umbral desde el que se exige documento al cliente (PE-SUNAT: 700 en boleta). */
    fun exigeDocDesde(paisIso: String): Double {
        val v = vigentePara(paisIso)
        if (v != null) return v.exigeDocDesde
        val p = paisIso.trim().uppercase()
        return if (p.isBlank() || p == "PE") 700.0 else 0.0
    }

    /** ¿El comprobante puede emitirse hoy en POS según su capacidad publicada? */
    fun puedeEmitirEnPos(tipoComprobante: String, paisIso: String): Boolean {
        val v = vigentePara(paisIso) ?: return true // Legado: BOLETA/FACTURA como hoy.
        val c = v.comprobantes.find {
            it.codigo.equals(tipoComprobante.trim(), ignoreCase = true) ||
                it.nombre.equals(tipoComprobante.trim(), ignoreCase = true)
        } ?: return false
        return c.emiteEnPos()
    }

    /**
     * Comprobante de la venta según el documento del cliente.
     * Regla nacional: documento de EMPRESA → factura (si puede emitirse);
     * resto → boleta. Legado explícito pre-ficha: RUC 11 → FACTURA.
     */
    fun tipoComprobanteVenta(tipoDoc: String, numeroDoc: String, paisIso: String): String {
        val v = vigentePara(paisIso)
        if (v != null) {
            val doc = v.documentos.find {
                it.codigo.equals(tipoDoc.trim(), ignoreCase = true) &&
                    numeroDoc.trim().length in it.min..it.max && it.min > 0
            }
            val esEmpresa = doc?.uso == PaisNacional.USO_EMPRESA
            if (esEmpresa && puedeEmitirEnPos("FACTURA", paisIso)) return "FACTURA"
            return "BOLETA"
        }
        return if (tipoDoc.trim().uppercase() == "RUC" && numeroDoc.trim().length == 11) "FACTURA" else "BOLETA"
    }

    /** ¿Algún documento del país acepta esta longitud? (proveedores: solo se conoce el número). */
    fun longitudDocumentoValida(numeroLimpio: String, paisIso: String): Boolean {
        if (!numeroLimpio.all { it.isDigit() } || numeroLimpio.isBlank()) return false
        val v = vigentePara(paisIso)
        if (v != null) {
            return v.documentos.any { numeroLimpio.length in it.min..it.max && it.min > 0 }
        }
        val p = paisIso.trim().uppercase()
        if (p.isBlank() || p == "PE") return numeroLimpio.length == 11 || numeroLimpio.length == 8
        return CatalogoPaises.documentoValido(paisIso, numeroLimpio)
    }

    /** Tipo de documento por longitud (proveedores, facturas formales). Null = ninguno coincide. */
    fun tipoPorLongitud(numeroLimpio: String, paisIso: String): String? {
        val v = vigentePara(paisIso)
        if (v != null) {
            return v.documentos.find { numeroLimpio.length in it.min..it.max && it.min > 0 }?.codigo
        }
        val p = paisIso.trim().uppercase()
        if (p.isBlank() || p == "PE") {
            return when (numeroLimpio.length) {
                11 -> "RUC"
                8 -> "DNI"
                else -> null
            }
        }
        return null
    }

    /** ¿El número corresponde a un documento de EMPRESA? (factura formal de proveedor). */
    fun esDocumentoEmpresa(numeroLimpio: String, paisIso: String): Boolean {
        val v = vigentePara(paisIso)
        if (v != null) {
            return v.documentos.any {
                it.uso == PaisNacional.USO_EMPRESA && numeroLimpio.length in it.min..it.max && it.min > 0
            }
        }
        val p = paisIso.trim().uppercase()
        return (p.isBlank() || p == "PE") && numeroLimpio.length == 11 && numeroLimpio.all { it.isDigit() }
    }
    /** Códigos de documento del país para etiquetas (ficha o legado explícito). */
    fun codigosDocs(paisIso: String): List<String> {
        val v = vigentePara(paisIso)
        if (v != null && v.documentos.isNotEmpty()) return v.documentos.map { it.codigo }
        val p = paisIso.trim().uppercase()
        return if (p.isBlank() || p == "PE") listOf("DNI", "RUC") else emptyList()
    }

    /** Descripción humana de documentos del país para mensajes al usuario. */
    fun descripcionDocs(paisIso: String): String {
        val v = vigentePara(paisIso)
        if (v != null && v.documentos.isNotEmpty()) {
            return v.documentos.joinToString(" o ") { "${it.codigo} de ${it.min}${if (it.max != it.min) "-${it.max}" else ""} dígitos" }
        }
        val p = paisIso.trim().uppercase()
        return if (p.isBlank() || p == "PE") "DNI de 8 dígitos o RUC de 11 dígitos"
        else "${CatalogoPaises.nombreDoc(p)} con formato válido de tu país"
    }
}
