package com.app.administradorfarmadon.ventas.nuevaventa.receta.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.DatosRecetaMedica

/**
 * Estado del formulario del Libro Oficial (DIGEMID) en la verificación de
 * receta al cobrar. Regla aprobada con BRIXO (mockup del POS):
 * - VACIO: no se escribió nada → confirmar registra "verificación a la vista".
 * - COMPLETO: número, fecha, médico y paciente completos → asiento en el Libro.
 * - A_MEDIAS: hay algo escrito pero faltan claves → aviso + segundo toque; el
 *   segundo toque descarta lo escrito y registra verificación a la vista.
 *
 * El interruptor de custodia física no cuenta como "escrito": solo tiene
 * sentido dentro de un asiento con datos; por sí solo no bloquea el camino
 * rápido de "verificación a la vista".
 */
enum class EstadoFormularioReceta {
    VACIO,
    COMPLETO,
    A_MEDIAS
}

/** Campos editables del formulario de receta en la verificación al cobro. */
data class CamposFormularioReceta(
    val numeroReceta: String = "",
    val fechaReceta: String = "",
    val medicoNombre: String = "",
    val medicoColegiatura: String = "",
    val pacienteNombre: String = "",
    val pacienteDocumento: String = "",
    val esRetenida: Boolean = false,
    val observaciones: String = ""
)

/**
 * Clasifica el formulario según la regla aprobada: vacío total (nada escrito,
 * el interruptor de custodia no cuenta), completo (número + fecha + médico +
 * paciente) o a medias (algo escrito, claves incompletas).
 *
 * [precarga] son los valores que la pantalla coloca sola (fecha de hoy,
 * paciente precargado del cliente): un campo que sigue igual a su precarga no
 * cuenta como "escrito", para que el camino rápido de un solo toque siga vivo.
 * Las claves de COMPLETO se evalúan sobre [campos] completo: la fecha de hoy y
 * el paciente precargado sí son datos legítimos del asiento del Libro.
 */
fun evaluarEstadoFormularioReceta(
    campos: CamposFormularioReceta,
    precarga: CamposFormularioReceta = CamposFormularioReceta()
): EstadoFormularioReceta {
    fun escritoPorPersona(valor: String, precargado: String): Boolean =
        valor.isNotBlank() && valor.trim() != precargado.trim()

    val hayTextoEscrito = escritoPorPersona(campos.numeroReceta, precarga.numeroReceta) ||
        escritoPorPersona(campos.fechaReceta, precarga.fechaReceta) ||
        escritoPorPersona(campos.medicoNombre, precarga.medicoNombre) ||
        escritoPorPersona(campos.medicoColegiatura, precarga.medicoColegiatura) ||
        escritoPorPersona(campos.pacienteNombre, precarga.pacienteNombre) ||
        escritoPorPersona(campos.pacienteDocumento, precarga.pacienteDocumento) ||
        escritoPorPersona(campos.observaciones, precarga.observaciones)
    if (!hayTextoEscrito) return EstadoFormularioReceta.VACIO

    val clavesCompletas = campos.numeroReceta.isNotBlank() &&
        campos.fechaReceta.isNotBlank() &&
        campos.medicoNombre.isNotBlank() &&
        campos.pacienteNombre.isNotBlank()
    return if (clavesCompletas) EstadoFormularioReceta.COMPLETO else EstadoFormularioReceta.A_MEDIAS
}

/**
 * Construye el asiento formal del Libro a partir del formulario completo.
 * Recorta espacios en todos los campos de texto; nunca inventa datos.
 */
fun construirDatosReceta(campos: CamposFormularioReceta): DatosRecetaMedica =
    DatosRecetaMedica(
        numeroReceta = campos.numeroReceta.trim(),
        fechaReceta = campos.fechaReceta.trim(),
        medicoNombre = campos.medicoNombre.trim(),
        medicoColegiatura = campos.medicoColegiatura.trim(),
        esRetenida = campos.esRetenida,
        pacienteNombre = campos.pacienteNombre.trim(),
        pacienteDocumento = campos.pacienteDocumento.trim(),
        observaciones = campos.observaciones.trim()
    )
