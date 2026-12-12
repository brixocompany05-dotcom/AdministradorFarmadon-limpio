package com.app.administradorfarmadon.suscripcion.alertas.logica

import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.suscripcion.alertas.datos.AlertaSuscripcionItem
import com.app.administradorfarmadon.suscripcion.alertas.datos.TipoAlertaSuscripcion
import com.app.administradorfarmadon.suscripcion.nucleo.CalculadorSuscripcion
import com.app.administradorfarmadon.suscripcion.nucleo.ValidadorPropiedadComprobante
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * SUPERVISOR PURO DE ALERTAS DE SUSCRIPCIÓN (R5, R5.1).
 *
 * Único lugar que decide QUÉ alerta toca, EN QUÉ orden y con QUÉ texto. No toca Firebase ni
 * Android: recibe los datos ya extraídos por el repositorio (el "cartero") y devuelve la
 * alerta seleccionada. 100% JVM, desacoplado y testeable.
 *
 * Antes esta responsabilidad vivía dentro del repositorio de datos, mezclando "traer la
 * información" con "decidir qué mostrar". Aquí queda la decisión; el repositorio solo trae.
 */
object SelectorAlertas {

    /** Datos del comprobante de pago observado por BRIXO, ya extraídos del documento. */
    data class PagoObservadoEntrada(
        val documentoId: String,
        val estado: String,
        val mensajeBrixo: String?,
        val motivoObservacion: String?,
        val marcaTiempoMs: Long
    )

    /** Datos del contrato de suscripción, ya extraídos del documento. */
    data class SuscripcionEntrada(
        val existe: Boolean,
        val estado: String,
        val fechaInicio: Date?,
        val fechaFin: Date?,
        val fechaFinOriginal: Date?,
        val esPrueba: Boolean,
        val diasPruebaContratados: Int,
        val periodo: String,
        val beneficioTipo: String,
        val beneficioValor: Int
    )

    /** Datos del comprobante de pago aprobado por BRIXO, ya extraídos del documento. */
    data class PagoAprobadoEntrada(
        val reportadoPorEmail: String = "",
        val documentoId: String,
        val marcaTiempoMs: Long,
        /** Alta manual del panel: no es un pago subido por la farmacia. */
        val esAltaInicial: Boolean = false
    )

    /** Todo lo que el supervisor necesita para decidir, ya libre de Firebase. */
    data class Entrada(
        val pagoObservado: PagoObservadoEntrada? = null,
        val pagoAprobado: PagoAprobadoEntrada? = null,
        val emailActual: String = "",
        val suscripcion: SuscripcionEntrada? = null,
        val leidasIds: Set<String> = emptySet(),
        val leidasEnMemoria: Set<String> = emptySet(),
        val esAdminODueno: Boolean = false,
        val ahoraMs: Long
    )

    private val TIMEZONE_LIMA = ZonaComercial.horaria()

    /** Orden estable para describir qué escucha falló, de la más grave a la menos. */
    private val ORDEN_FALLOS = listOf("suscripciones", "pagos", "leidas")

    /**
     * Describe en lenguaje claro qué no se pudo verificar (causa real, no siempre "suscripción").
     * Una clave desconocida (o ninguna) cae en "tu cuenta": nunca deja el texto a medias.
     */
    fun describirFalla(claves: Collection<String>): String {
        val partes = ORDEN_FALLOS.filter { it in claves }.map { clave ->
            when (clave) {
                "suscripciones" -> "tu suscripción"
                "pagos" -> "tus pagos"
                "leidas" -> "tus avisos"
                else -> "tu cuenta"
            }
        }
        return when (partes.size) {
            0 -> "tu cuenta"
            1 -> partes[0]
            2 -> "${partes[0]} y ${partes[1]}"
            else -> partes.dropLast(1).joinToString(", ") + " y " + partes.last()
        }
    }

    /** Alerta de falla de verificación: la causa real y el siguiente paso a la vista. */
    fun itemFallaVerificacion(claves: Collection<String>): AlertaSuscripcionItem {
        val mensaje = "No pudimos verificar ${describirFalla(claves)}."
        return AlertaSuscripcionItem(
            id = "ERROR_VERIFICACION",
            tipo = TipoAlertaSuscripcion.ERROR_VERIFICACION,
            titulo = "No pudimos verificar tu cuenta",
            mensaje = mensaje,
            fechaReferencia = "",
            esPersistente = true,
            autoHideSegundos = 0,
            esSoloAdminODueno = false
        )
    }

    /**
     * Decide la alerta a mostrar con los datos en la mano, o null si no toca ninguna.
     * Prioridad: comprobante observado > aviso preventivo de vencimiento > pago
     * aprobado. Si ya toca renovar, el aviso va antes que la celebración de un
     * pago viejo: lo urgente no queda tapado por lo ya visto.
     */
    fun seleccionar(entrada: Entrada): AlertaSuscripcionItem? {
        val candidatas = mutableListOf<AlertaSuscripcionItem>()

        // 1. COMPROBANTE DE PAGO OBSERVADO POR BRIXO (máxima prioridad, solo admin/dueño).
        val pago = entrada.pagoObservado
        if (pago != null) {
            val est = pago.estado
            val esObservado = est.equals("OBSERVADO", ignoreCase = true) ||
                est.equals("OBSERVADA", ignoreCase = true) ||
                est.equals("RECHAZADO", ignoreCase = true) ||
                est.equals("RECHAZADA", ignoreCase = true)
            if (esObservado) {
                candidatas.add(
                    AlertaSuscripcionItem(
                        id = "PAGO_OBS_${pago.documentoId}_${pago.marcaTiempoMs}",
                        tipo = TipoAlertaSuscripcion.COMPROBANTE_OBSERVADO,
                        titulo = "⚠  Comprobante Observado por BRIXO",
                        mensaje = pago.mensajeBrixo ?: pago.motivoObservacion
                            ?: "BRIXO observó tu comprobante de pago.",
                        fechaReferencia = "",
                        esPersistente = true,
                        autoHideSegundos = 0,
                        esSoloAdminODueno = true
                    )
                )
            }
        }

        // 2. Sin contrato registrado: no es un modo de operación ni un aviso. La puerta de
        //    acceso se encarga; aquí no se emite nada desde un documento que no existe.
        // 1b. PAGO APROBADO POR BRIXO (celebración única, solo quien lo subió).
        // El id lleva documento y momento: se muestra una vez por aprobación y no
        // persigue. Solo lo ve quien lo subió: se compara el correo registrado con
        // el de la sesión (si alguno falta, no se celebra).
        val aprobado = entrada.pagoAprobado
        if (aprobado != null &&
            ValidadorPropiedadComprobante.esMio(
                aprobado.reportadoPorEmail,
                entrada.emailActual)
        ) {
            // El alta manual del panel no es un pago: no se felicita por una
            // constancia que nadie subió. Se da la bienvenida a la farmacia.
            val esAlta = aprobado.esAltaInicial
            candidatas.add(
                AlertaSuscripcionItem(
                    id = if (esAlta) {
                        "ALTA_OK_${aprobado.documentoId}_${aprobado.marcaTiempoMs}"
                    } else {
                        "PAGO_OK_${aprobado.documentoId}_${aprobado.marcaTiempoMs}"
                    },
                    referenciaId = aprobado.documentoId,
                    tipo = TipoAlertaSuscripcion.PAGO_EXITOSO,
                    titulo = if (esAlta) "¡Tu farmacia fue aprobada!" else "¡Tu pago fue aprobado!",
                    mensaje = if (esAlta) {
                        "BRIXO activó tu farmacia con el plan contratado. Ya puedes operar."
                    } else {
                        "BRIXO validó tu constancia. Tu suscripción sigue vigente. ¡Gracias!"
                    },
                    fechaReferencia = "",
                    // La bienvenida al alta se va sola: informa, no persigue.
                    // Un pago real sí espera confirmación.
                    esPersistente = !esAlta,
                    autoHideSegundos = if (esAlta) 7 else 0,
                    esSoloAdminODueno = false
                )
            )
        }

        val sub = entrada.suscripcion
        if (sub == null || !sub.existe) return null

        // 3. Suspendida o pausada: el bloqueo de pantalla completa se encarga; sin banner.
        val estadoDoc = sub.estado
        if (estadoDoc.equals("suspendido", ignoreCase = true) ||
            estadoDoc.equals("suspendida", ignoreCase = true) ||
            estadoDoc.equals("pausado", ignoreCase = true) ||
            estadoDoc.equals("pausada", ignoreCase = true)
        ) {
            return null
        }

        val ahoraMs = entrada.ahoraMs
        val fFinDate = sub.fechaFin

        val calculo = CalculadorSuscripcion.calcular(
            fechaInicio = sub.fechaInicio,
            fechaFin = sub.fechaFin,
            fechaFinOriginal = sub.fechaFinOriginal,
            esPrueba = sub.esPrueba,
            diasPruebaContratados = sub.diasPruebaContratados,
            periodo = sub.periodo,
            beneficioTipo = sub.beneficioTipo,
            beneficioValor = sub.beneficioValor,
            ahoraMs = ahoraMs
        )

        // 4. Vencida: el bloqueo de pantalla completa se encarga; no se muestra banner.
        if (calculo.estado == "vencida" || estadoDoc.equals("vencida", ignoreCase = true)) {
            return null
        }

        // 5. AVISO PREVENTIVO de vencimiento (regla de días en el calculador).
        if (fFinDate != null) {
            val sdfId = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TIMEZONE_LIMA }
            val fFinIdStr = sdfId.format(fFinDate)
            if (fFinIdStr.isNotBlank() && CalculadorSuscripcion.enVentanaAvisoPreventivo(fFinDate.time, ahoraMs)) {
                val fFinHumana = CalculadorSuscripcion.formatearFecha(fFinDate)
                candidatas.add(
                    AlertaSuscripcionItem(
                        id = "AVISO_7D_$fFinIdStr",
                        tipo = TipoAlertaSuscripcion.AVISO_PREVENTIVO_7D,
                        titulo = "Tu plan vence el $fFinHumana",
                        mensaje = "Recuerda coordinar tu renovación con anticipación. La ventana para subir tu voucher abre los últimos ${CalculadorSuscripcion.DIAS_VENTANA_PAGO} días o al vencer.",
                        fechaReferencia = fFinHumana,
                        // Flotante y con cierre automático: informa el vencimiento
                        // sin quedarse tapando el trabajo. También se puede cerrar
                        // a mano o deslizando; al renovar, el id cambia y vuelve.
                        esPersistente = false,
                        autoHideSegundos = 8,
                        // Lo ve CUALQUIERA (regla de experiencia del dueño): no se limita al dueño,
                        // porque el personal en caja también debe estar al tanto del vencimiento.
                        esSoloAdminODueno = false
                    )
                )
            }
        }

        // 6. Elegir la primera candidata no leída (ni en Firestore ni en la sesión) y visible por rol.
        val ordenadas = if (candidatas.any { it.tipo == TipoAlertaSuscripcion.AVISO_PREVENTIVO_7D }) {
            candidatas.sortedBy { when (it.tipo) {
                TipoAlertaSuscripcion.COMPROBANTE_OBSERVADO -> 0
                TipoAlertaSuscripcion.AVISO_PREVENTIVO_7D -> 1
                else -> 2
            } }
        } else candidatas
        return ordenadas.firstOrNull { candidata ->
            candidata.id !in entrada.leidasIds &&
                candidata.id !in entrada.leidasEnMemoria &&
                (!candidata.esSoloAdminODueno || entrada.esAdminODueno)
        }
    }
}
