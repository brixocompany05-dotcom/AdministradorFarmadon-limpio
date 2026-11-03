package com.app.administradorfarmadon.suscripcion.vigencia.datos

import com.app.administradorfarmadon.compartido.logica.PermisoSede
import com.app.administradorfarmadon.suscripcion.vigencia.modelo.SuscripcionContrato

/**
 * Traductor puro del documento de suscripción al contrato que usa la app.
 *
 * Única fuente del MAPEO (F1): qué llave del documento alimenta cada campo.
 * Las llaves las escribe BrixoPanel al dar el alta (contrato congelado):
 * `planHerramientasContratadas` trae las herramientas, `maxSucursalesAlContratar`
 * el tope de sedes, `fechaFin` la vigencia. La vieja `features` NO la escribe
 * nadie: leerla dejaba el menú lateral vacío (incidencia grave post-aprobación).
 * Si el panel renombra una llave, se cambia AQUÍ y la prueba de contrato avisa.
 */
object SuscripcionContratoMapper {

    /**
     * Convierte los datos crudos del documento elegido al contrato de uso.
     *
     * Réplica exacta de lo que el documento trae: sin documento no hay nada
     * vigente (eso lo decide quien llama con `tieneDocumento`). Fail-closed:
     * sin herramientas legibles, el menú sale vacío y visible, jamás inventado.
     *
     * @param datos Mapa crudo del documento de suscripción vigente.
     * @return Contrato listo para el gate de vigencia y el menú lateral.
     */
    @Suppress("UNCHECKED_CAST")
    fun mapear(datos: Map<String, Any?>): SuscripcionContrato {
        val fechaFinObj = datos["fechaFin"]
            ?: datos["fechaVencimiento"]
            ?: datos["venceEn"]
            ?: datos["finVigencia"]

        val etiquetaEstado = (datos["estado"] as? String)?.lowercase() ?: ""

        // REGLA ÚNICA (F1): el tope contratado decide, no el nombre del plan.
        val permiteMultiSede = PermisoSede.permiteMultiSede(datos)

        val feats = datos["planHerramientasContratadas"] as? List<String>
        val features = feats?.toSet() ?: emptySet()

        return SuscripcionContrato(
            planPermiteMultiSede = permiteMultiSede,
            fechaFinObj = fechaFinObj,
            etiquetaEstado = etiquetaEstado,
            features = features,
            tieneDocumento = true
        )
    }
}
