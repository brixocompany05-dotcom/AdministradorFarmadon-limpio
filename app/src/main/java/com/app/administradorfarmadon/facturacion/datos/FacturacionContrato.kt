package com.app.administradorfarmadon.facturacion.datos

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.google.firebase.firestore.FieldValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Contrato Padre Canónico y Fuente Única de Verdad (SSOT - Regla R25) para la Capa de
 * Persistencia del Módulo de Facturación Electrónica SUNAT en Farmadon.
 *
 * Propósito y Arquitectura:
 * Erradica la proliferación de mapas manuales, estados fragmentados y ramas huérfanas
 * entre Firebase y la interfaz de usuario. Cualquier escritura o actualización en
 * `facturacion_documentos`, `facturacion_config/estado_actual`, `facturacion_emisor_historial`
 * o sincronización de estados fiscales con `ventas` DEBE originarse estrictamente a través
 * de los constructores inmutables de este contrato.
 *
 * Cumplimiento de Reglas Maestras:
 * - R1: Aislamiento estricto por negocio (`farmaciaId`) y sucursal (`sucursalId`).
 * - R9: Escrituras atómicas todo-o-nada (`WriteBatch` / `Transaction`), cero estados desfasados.
 * - R19: Sin fallos mudos ni ocultamiento de errores técnicos o de SUNAT.
 * - R23: Funciones dedicadas y documentación KDoc obligatoria y completa.
 * - R25: Modelo Padre-Hijos inmutable y centralizado.
 * - F2: Reloj canónico unificado del servidor vía [HoraServidor.ahoraMs].
 */
object FacturacionContrato {

    // ─────────────────────────────────────────────────────────────────────────────
    // 1. CONSTANTES CANÓNICAS DE ESTADOS FISCALES (SUNAT / APISUNAT)
    // ─────────────────────────────────────────────────────────────────────────────

    /** Comprobante generado localmente en POS, pendiente de envío o contingencia. */
    const val ESTADO_PENDIENTE = "PENDIENTE"

    /** Comprobante enviado al proveedor o SUNAT, con ticket o en trámite de validación. */
    const val ESTADO_ENVIADO = "ENVIADO"

    /** Comprobante validado y aceptado oficialmente por SUNAT (con CDR o constancia física). */
    const val ESTADO_ACEPTADO = "ACEPTADO"

    /** Comprobante rechazado irrevocablemente por SUNAT (quema correlativo). */
    const val ESTADO_RECHAZADO = "RECHAZADO"

    /** Comprobante dado de baja o anulado oficialmente (vía Comunicación de Baja o anulación local). */
    const val ESTADO_ANULADO = "ANULADO"

    // ─────────────────────────────────────────────────────────────────────────────
    // 2. CONSTANTES CANÓNICAS DE TIPOS DE COMPROBANTES FISCALES
    // ─────────────────────────────────────────────────────────────────────────────

    /** Boleta de Venta Electrónica (SUNAT Tipo 03). */
    const val TIPO_BOLETA = "BOLETA"

    /** Factura Electrónica (SUNAT Tipo 01). */
    const val TIPO_FACTURA = "FACTURA"

    /** Nota de Crédito Electrónica (SUNAT Tipo 07). */
    const val TIPO_NOTA_CREDITO = "NOTA_CREDITO"

    /** Comunicación de Baja Electrónica (SUNAT RA). */
    const val TIPO_COMUNICACION_BAJA = "COMUNICACION_BAJA"

    // ─────────────────────────────────────────────────────────────────────────────
    // 3. CONSTANTES DE TELEMETRÍA Y ESTADO DE CONEXIÓN FISCAL
    // ─────────────────────────────────────────────────────────────────────────────

    /** Conexión estable y verificada con el servidor de SUNAT / APISUNAT. */
    const val ESTADO_FISCAL_ESTABLE = "ESTABLE"

    /** Error reportado por el proveedor o rechazo de credenciales. */
    const val ESTADO_FISCAL_ERROR = "ERROR"

    /** Error de conectividad de red o indisponibilidad temporal del servidor. */
    const val ESTADO_FISCAL_ERROR_RED = "ERROR_RED"

    /** Emisor fiscal sin configurar o credenciales incompletas. */
    const val ESTADO_FISCAL_SIN_CONFIGURAR = "SIN_CONFIGURAR"

    /** Conexión verificada pero aún no se han transmitido documentos fiscales. */
    const val ESTADO_FISCAL_SIN_DOCUMENTOS = "SIN_DOCUMENTOS"

    // ─────────────────────────────────────────────────────────────────────────────
    // 4. CONSTANTES DE AUDITORÍA Y AMBIENTES
    // ─────────────────────────────────────────────────────────────────────────────

    /** Verificación de credenciales exitosa ante el endpoint lastDocument de SUNAT. */
    const val AUDITORIA_VERIFICADO = "VERIFICADO"

    /** Fallo en la verificación de credenciales fiscales. */
    const val AUDITORIA_FALLO_VERIFICACION = "FALLO_VERIFICACION"

    /** Modo pruebas / desarrollo ante SUNAT (Beta). */
    const val MODO_DESARROLLO = "DESARROLLO"

    /** Modo producción oficial ante SUNAT. */
    const val MODO_PRODUCCION = "PRODUCCION"

    // ─────────────────────────────────────────────────────────────────────────────
    // 5. LLAVES DE COLECCIONES Y RUTAS CANÓNICAS
    // ─────────────────────────────────────────────────────────────────────────────

    const val COLECCION_DOCUMENTOS = "facturacion_documentos"
    const val COLECCION_CONFIG = "facturacion_config"
    const val DOC_ESTADO_ACTUAL = "estado_actual"
    const val DOC_EMISOR = "emisor"
    const val COLECCION_EMISOR_HISTORIAL = "facturacion_emisor_historial"

    // ─────────────────────────────────────────────────────────────────────────────
    // 6. DICCIONARIOS DE INTEGRIDAD (LLAVES CONOCIDAS INMUTABLES)
    // ─────────────────────────────────────────────────────────────────────────────

    val LLAVES_DOCUMENTO_FISCAL: Set<String> = setOf(
        "id",
        "tipoDocumento",
        "tipo",
        "serie",
        "correlativo",
        "numeroCompleto",
        "clienteNombre",
        "clienteDocumento",
        "clienteNumeroDoc",
        "clienteTipoDoc",
        "ventaId",
        "devolucionId",
        "sucursalId",
        "total",
        "monedaSimbolo",
        "monedaCodigo",
        "estadoEnvio",
        "fechaEmisionLegible",
        "fechaMs",
        "reintentos",
        "numeroQuemado",
        "motivo",
        "moduloOrigen",
        "documentIdProveedor",
        "xmlUrl",
        "cdrUrl",
        "pdfUrl",
        "ultimoError",
        "responseTimeMs",
        "historialIntentos",
        "reemplazaADocId",
        "reemplazaANumero",
        "reemplazadoPorDocId",
        "reemplazadoPorNumero",
        "creadoEl",
        "actualizadoEl"
    )

    val LLAVES_ESTADO_FISCAL: Set<String> = setOf(
        "conectado",
        "estadoTexto",
        "modo",
        "ultimoError",
        "ultimoDocumento",
        "actualizadoAt"
    )

    val LLAVES_ACTA_AUDITORIA: Set<String> = setOf(
        "id",
        "usuarioEmail",
        "usuarioNombre",
        "sedeId",
        "sedeLegible",
        "resultado",
        "verificadoOk",
        "ultimoError",
        "cambios",
        "fecha",
        "fechaMs",
        "fechaLegible"
    )

    val LLAVES_EMISOR_FISCAL: Set<String> = setOf(
        "ruc",
        "razonSocial",
        "direccionFiscal",
        "personaId",
        "personaToken",
        "apisNetPeToken",
        "modo",
        "verificadoOk",
        "ultimoError",
        "actualizadoPor",
        "actualizadoEl"
    )

    // ─────────────────────────────────────────────────────────────────────────────
    // 7. BUILDERS CANÓNICOS DE MAPAS INMUTABLES (PADRE-HIJOS)
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Construye el mapa inmutable canónico para un nuevo comprobante en `facturacion_documentos`.
     *
     * Garantiza paridad de tipos, claves canónicas exigidas por SUNAT y compatibilidad
     * absoluta con las consultas indexadas existentes (v. gr. `tipo`, `clienteNumeroDoc`).
     *
     * @param id Identificador único del documento (generalmente igual al ventaId o id propio).
     * @param tipoDocumento Tipo canónico ("BOLETA", "FACTURA", "NOTA_CREDITO", "COMUNICACION_BAJA").
     * @param serie Serie alfanumérica fiscal (ej. "B001", "F001", "FC01").
     * @param correlativo Número secuencial correlativo.
     * @param ventaId Identificador de la venta asociada en la sucursal.
     * @param clienteNombre Razón social o nombre completo del cliente.
     * @param clienteDocumento Número de RUC, DNI o documento del cliente.
     * @param total Monto total liquidado del comprobante.
     * @param monedaSimbolo Símbolo monetario congelado (ej. "S/").
     * @param monedaCodigo Código ISO monetario congelado (ej. "PEN").
     * @param estadoEnvio Estado inicial (por defecto [ESTADO_PENDIENTE]).
     * @param fechaEmisionLegible Representación textual en zona horaria oficial. Si está vacía se autogenera.
     * @param fechaMs Marca de tiempo en milisegundos calibrada con [HoraServidor.ahoraMs].
     * @param reintentos Cantidad inicial de intentos de transmisión.
     * @param numeroQuemado Indica si el correlativo fue anulado o rechazado irrevocablemente.
     * @param sucursalId Identificador de la sucursal de emisión.
     * @param devolucionId Identificador de devolución vinculada (en Notas de Crédito).
     * @param motivo Motivo de emisión o anulación.
     * @param moduloOrigen Módulo donde se originó ("POS", "WEB", etc.).
     * @param numeroCompleto Formato visible completo (ej. "B001-00000123").
     * @param clienteTipoDoc Tipo de documento del cliente ("DNI", "RUC", "NINGUNO").
     */
    fun documentoFiscal(
        id: String,
        tipoDocumento: String,
        serie: String,
        correlativo: Long,
        ventaId: String = "",
        clienteNombre: String = "Consumidor Final",
        clienteDocumento: String = "",
        total: Double,
        monedaSimbolo: String = "S/",
        monedaCodigo: String = "PEN",
        estadoEnvio: String = ESTADO_PENDIENTE,
        fechaEmisionLegible: String = "",
        fechaMs: Long = HoraServidor.ahoraMs(),
        reintentos: Int = 0,
        numeroQuemado: Boolean = false,
        sucursalId: String = "",
        devolucionId: String = "",
        motivo: String = "",
        moduloOrigen: String = "POS",
        numeroCompleto: String = "",
        clienteTipoDoc: String = "NINGUNO",
        reemplazaADocId: String = "",
        reemplazaANumero: String = ""
    ): Map<String, Any?> {
        val numComp = if (numeroCompleto.isNotBlank()) {
            numeroCompleto
        } else {
            val correlativoPadded = correlativo.toString().padStart(8, '0')
            "$serie-$correlativoPadded"
        }
        val fechaLegible = if (fechaEmisionLegible.isNotBlank()) {
            fechaEmisionLegible
        } else {
            formatearFechaLegible(fechaMs)
        }

        val mapa = mutableMapOf<String, Any?>(
            "id" to id,
            "tipoDocumento" to tipoDocumento,
            "tipo" to tipoDocumento, // Compatibilidad con consultas históricas
            "serie" to serie,
            "correlativo" to correlativo,
            "numeroCompleto" to numComp,
            "clienteNombre" to clienteNombre,
            "clienteDocumento" to clienteDocumento,
            "clienteNumeroDoc" to clienteDocumento, // Compatibilidad histórica
            "clienteTipoDoc" to clienteTipoDoc,
            "ventaId" to ventaId,
            "devolucionId" to devolucionId,
            "sucursalId" to sucursalId,
            "total" to total,
            "monedaSimbolo" to monedaSimbolo,
            "monedaCodigo" to monedaCodigo,
            "estadoEnvio" to estadoEnvio,
            "fechaEmisionLegible" to fechaLegible,
            "fechaMs" to fechaMs,
            "reintentos" to reintentos,
            "numeroQuemado" to numeroQuemado,
            "motivo" to motivo,
            "moduloOrigen" to moduloOrigen,
            "creadoEl" to FieldValue.serverTimestamp()
        )
        if (reemplazaADocId.isNotBlank()) mapa["reemplazaADocId"] = reemplazaADocId
        if (reemplazaANumero.isNotBlank()) mapa["reemplazaANumero"] = reemplazaANumero
        return mapa.toMap()
    }

    /**
     * Construye un registro individual inmutable para el array `historialIntentos`.
     *
     * @param estado Estado resultante del intento.
     * @param error Detalle del error si ocurrió falla.
     * @param motivo Observación o mensaje descriptivo de SUNAT / APISUNAT.
     * @param duracionMs Tiempo en milisegundos que tomó la llamada de red.
     * @param fechaMs Marca de tiempo calibrada por servidor.
     */
    fun intentoEnvio(
        estado: String,
        error: String = "",
        motivo: String = "",
        duracionMs: Long = 0L,
        fechaMs: Long = HoraServidor.ahoraMs()
    ): Map<String, Any?> = mapOf(
        "fechaMs" to fechaMs,
        "estado" to estado,
        "error" to error,
        "motivo" to motivo,
        "duracionMs" to duracionMs
    )

    /**
     * Construye el mapa inmutable para actualizar el resultado de un envío en `facturacion_documentos`.
     *
     * @param nuevoEstado Nuevo estado fiscal del comprobante.
     * @param numeroQuemado true si el número fue quemado por rechazo definitivo de SUNAT.
     * @param motivo Motivo o glosa devuelta por SUNAT.
     * @param ultimoError Error técnico o de validación si aplicase.
     * @param documentIdProveedor Identificador único asignado por APISUNAT.
     * @param xmlUrl Enlace de descarga del XML firmado.
     * @param cdrUrl Enlace de descarga de la Constancia de Recepción (CDR).
     * @param pdfUrl Enlace de descarga de la representación impresa PDF.
     * @param responseTimeMs Latencia reportada en la llamada HTTP.
     * @param intento Entrada estructurada del historial. Si es nula se genera automáticamente.
     */
    fun actualizacionEnvio(
        nuevoEstado: String,
        numeroQuemado: Boolean,
        motivo: String = "",
        ultimoError: String = "",
        documentIdProveedor: String = "",
        xmlUrl: String = "",
        cdrUrl: String = "",
        pdfUrl: String = "",
        responseTimeMs: Long = 0L,
        intento: Map<String, Any?>? = null
    ): Map<String, Any?> {
        val mapa = mutableMapOf<String, Any?>(
            "estadoEnvio" to nuevoEstado,
            "numeroQuemado" to numeroQuemado,
            "responseTimeMs" to responseTimeMs,
            "actualizadoEl" to FieldValue.serverTimestamp(),
            "reintentos" to FieldValue.increment(1),
            "ultimoError" to ultimoError
        )
        if (documentIdProveedor.isNotBlank()) mapa["documentIdProveedor"] = documentIdProveedor
        if (xmlUrl.isNotBlank()) mapa["xmlUrl"] = xmlUrl
        if (cdrUrl.isNotBlank()) mapa["cdrUrl"] = cdrUrl
        if (pdfUrl.isNotBlank()) mapa["pdfUrl"] = pdfUrl
        if (motivo.isNotBlank()) mapa["motivo"] = motivo

        val entradaIntento = intento ?: intentoEnvio(
            estado = nuevoEstado,
            error = ultimoError,
            motivo = motivo,
            duracionMs = responseTimeMs
        )
        mapa["historialIntentos"] = FieldValue.arrayUnion(entradaIntento)
        return mapa.toMap()
    }

    /**
     * Marca un comprobante rechazado/quemado como reemplazado automáticamente por otro correlativo.
     */
    fun actualizacionDocumentoReemplazado(
        reemplazadoPorDocId: String,
        reemplazadoPorNumero: String
    ): Map<String, Any?> = mapOf(
        "estadoEnvio" to ESTADO_RECHAZADO,
        "numeroQuemado" to true,
        "reemplazadoPorDocId" to reemplazadoPorDocId,
        "reemplazadoPorNumero" to reemplazadoPorNumero,
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Construye el mapa inmutable para actualizar una Comunicación de Baja o anulación fiscal
     * garantizando absoluta paridad de esquema con los comprobantes estándar.
     *
     * @param nuevoEstado Estado de la baja (ej. [ESTADO_ACEPTADO], [ESTADO_ANULADO], [ESTADO_RECHAZADO]).
     * @param numeroQuemado true si se quemó la serie.
     * @param motivo Motivo legal de la anulación.
     * @param ultimoError Detalle de error técnico si la baja falló.
     * @param documentIdProveedor Identificador del ticket de anulación en APISUNAT.
     * @param xmlUrl URL del XML de la baja.
     * @param cdrUrl URL de la constancia CDR de la anulación.
     * @param pdfUrl URL del PDF de la anulación.
     * @param responseTimeMs Latencia del servicio.
     * @param incrementarReintentos Si se debe registrar intento e incrementar contador.
     */
    fun actualizacionBaja(
        nuevoEstado: String,
        numeroQuemado: Boolean = false,
        motivo: String = "",
        ultimoError: String = "",
        documentIdProveedor: String = "",
        xmlUrl: String = "",
        cdrUrl: String = "",
        pdfUrl: String = "",
        responseTimeMs: Long = 0L,
        incrementarReintentos: Boolean = true
    ): Map<String, Any?> {
        val mapa = mutableMapOf<String, Any?>(
            "estadoEnvio" to nuevoEstado,
            "numeroQuemado" to numeroQuemado,
            "responseTimeMs" to responseTimeMs,
            "actualizadoEl" to FieldValue.serverTimestamp(),
            "ultimoError" to ultimoError
        )
        if (documentIdProveedor.isNotBlank()) mapa["documentIdProveedor"] = documentIdProveedor
        if (xmlUrl.isNotBlank()) mapa["xmlUrl"] = xmlUrl
        if (cdrUrl.isNotBlank()) mapa["cdrUrl"] = cdrUrl
        if (pdfUrl.isNotBlank()) mapa["pdfUrl"] = pdfUrl
        if (motivo.isNotBlank()) mapa["motivo"] = motivo

        if (incrementarReintentos) {
            mapa["reintentos"] = FieldValue.increment(1)
            val intento = intentoEnvio(
                estado = nuevoEstado,
                error = ultimoError,
                motivo = motivo,
                duracionMs = responseTimeMs
            )
            mapa["historialIntentos"] = FieldValue.arrayUnion(intento)
        }
        return mapa.toMap()
    }

    /**
     * Construye el mapa inmutable para anular el comprobante original vinculado tras una baja aceptada o local.
     *
     * @param motivo Justificación legal del cambio de estado.
     */
    fun actualizacionDocumentoOriginalAnulado(motivo: String): Map<String, Any?> = mapOf(
        "estadoEnvio" to ESTADO_ANULADO,
        "motivo" to motivo,
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Construye el mapa inmutable para sincronizar el `estadoFiscal` en la colección de `ventas`.
     *
     * @param nuevoEstado Estado canónico fiscal a reflejar en la venta.
     */
    fun actualizacionVentaEstadoFiscal(nuevoEstado: String): Map<String, Any?> = mapOf(
        "estadoFiscal" to nuevoEstado
    )

    /**
     * Construye el mapa inmutable para `facturacion_config/estado_actual`.
     *
     * @param conectado Estado de conexión activa con SUNAT/APISUNAT.
     * @param estadoTexto Etiqueta de estado ("ESTABLE", "ERROR", "SIN_CONFIGURAR", etc.).
     * @param modo Entorno ("PRODUCCION" o "DESARROLLO").
     * @param ultimoError Mensaje del último error ocurrido, si aplica.
     * @param ultimoDocumento Identificador del último comprobante procesado.
     * @param actualizadoAt Marca de tiempo en ms obtenida de [HoraServidor.ahoraMs].
     */
    fun estadoFiscal(
        conectado: Boolean,
        estadoTexto: String,
        modo: String = MODO_PRODUCCION,
        ultimoError: String? = null,
        ultimoDocumento: String? = null,
        actualizadoAt: Long = HoraServidor.ahoraMs()
    ): Map<String, Any?> {
        val mapa = mutableMapOf<String, Any?>(
            "conectado" to conectado,
            "estadoTexto" to estadoTexto,
            "modo" to modo,
            "ultimoError" to ultimoError,
            "actualizadoAt" to actualizadoAt
        )
        if (!ultimoDocumento.isNullOrBlank()) {
            mapa["ultimoDocumento"] = ultimoDocumento
        }
        return mapa.toMap()
    }

    /**
     * Construye el mapa inmutable para registrar un acta en `facturacion_emisor_historial`.
     *
     * @param id Identificador del acta de auditoría.
     * @param usuarioEmail Correo del usuario que realizó la acción.
     * @param usuarioNombre Nombre visible del usuario.
     * @param sedeId Identificador de la sede donde se aplicó el cambio.
     * @param resultado Resultado de la verificación ("VERIFICADO" o "FALLO_VERIFICACION").
     * @param verificadoOk Indicador booleano de éxito.
     * @param ultimoError Detalle de la falla de verificación si ocurrió.
     * @param cambios Lista estructurada de diferencias aplicadas.
     * @param fechaMs Marca de tiempo calibrada de servidor.
     * @param fechaLegible Representación legible en zona de Perú.
     */
    fun actaAuditoria(
        id: String,
        usuarioEmail: String,
        usuarioNombre: String,
        sedeId: String,
        resultado: String,
        verificadoOk: Boolean,
        ultimoError: String,
        cambios: List<Map<String, Any?>>,
        fechaMs: Long = HoraServidor.ahoraMs(),
        fechaLegible: String = formatearFechaLegible(fechaMs)
    ): Map<String, Any?> = mapOf(
        "id" to id,
        "usuarioEmail" to usuarioEmail.trim(),
        "usuarioNombre" to usuarioNombre.ifBlank { "Administrador" },
        "sedeId" to sedeId,
        "sedeLegible" to if (sedeId.equals("principal", ignoreCase = true)) "Sede Principal" else sedeId,
        "resultado" to resultado,
        "verificadoOk" to verificadoOk,
        "ultimoError" to ultimoError,
        "cambios" to cambios,
        "fecha" to FieldValue.serverTimestamp(),
        "fechaMs" to fechaMs,
        "fechaLegible" to fechaLegible
    )

    /**
     * Construye el mapa de actualización para sincronizar la fecha real confirmada por el servidor
     * en el documento de auditoría.
     *
     * @param fechaMsServidor Timestamp en milisegundos devuelto por Firestore.
     * @param fechaLegible Fecha en formato legible correspondiente.
     */
    fun actualizacionFechaServidorActa(
        fechaMsServidor: Long,
        fechaLegible: String = formatearFechaLegible(fechaMsServidor)
    ): Map<String, Any?> = mapOf(
        "fechaMs" to fechaMsServidor,
        "fechaLegible" to fechaLegible
    )

    /**
     * Construye el mapa inmutable canónico para guardar los datos del emisor en `facturacion_config/emisor`.
     *
     * @param ruc RUC de 11 dígitos de la empresa.
     * @param razonSocial Razón social inscrita ante SUNAT.
     * @param direccionFiscal Domicilio fiscal declarado.
     * @param personaId Identificador de cuenta en APISUNAT.
     * @param personaToken Token de autenticación del emisor.
     * @param modo Entorno ("PRODUCCION" o "DESARROLLO").
     * @param verificadoOk Indicador de verificación previa con el endpoint de prueba.
     * @param ultimoError Error registrado durante la última prueba de conexión.
     * @param actualizadoPor Correo o identificador de quien guardó los datos.
     */
    fun emisorFiscal(
        ruc: String,
        razonSocial: String,
        direccionFiscal: String,
        personaId: String,
        personaToken: String,
        modo: String,
        verificadoOk: Boolean,
        ultimoError: String,
        actualizadoPor: String
    ): Map<String, Any?> = mapOf(
        "ruc" to ruc,
        "razonSocial" to razonSocial,
        "direccionFiscal" to direccionFiscal,
        "personaId" to personaId,
        "personaToken" to personaToken,
        "apisNetPeToken" to personaToken, // Clave estándar canónica
        "modo" to modo,
        "verificadoOk" to verificadoOk,
        "ultimoError" to ultimoError,
        "actualizadoPor" to actualizadoPor,
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Construye el mapa inmutable para reflejar el token canónico en la raíz de la farmacia.
     * Erradica la proliferación artificial de llaves (`token`, `apiToken`, `tokenApisNetPe`).
     *
     * @param token Token de APISUNAT / apis.net.pe.
     */
    fun espejoTokenFarmacia(token: String): Map<String, Any?> = mapOf(
        "apisNetPeToken" to token
    )

    /**
     * Formatea una marca de tiempo en milisegundos a fecha legible según la hora legal peruana (America/Lima).
     *
     * @param fechaMs Marca de tiempo en milisegundos.
     * @return Cadena formateada "dd/MM/yyyy HH:mm:ss".
     */
    fun formatearFechaLegible(fechaMs: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("America/Lima")
        }
        return sdf.format(Date(fechaMs))
    }
}
