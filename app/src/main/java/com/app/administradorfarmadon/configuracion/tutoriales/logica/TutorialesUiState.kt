package com.app.administradorfarmadon.configuracion.tutoriales.logica

import com.app.administradorfarmadon.configuracion.tutoriales.modelo.EstadoOperativoFarmacia
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.ResumenPuestaEnMarcha
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.TutorialResuelto
import java.text.Normalizer
import java.util.Locale

/**
 * Estado inmutable de la pantalla del Centro de Tutoriales (UDF estricto, R7).
 */
data class TutorialesUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val planNombre: String = "",
    val tutoriales: List<TutorialResuelto> = emptyList(),
    val selectedTutorialId: String? = null,
    val filtroSoloPendientes: Boolean = false,
    val busqueda: String = "",
    val estadoOperativo: EstadoOperativoFarmacia = EstadoOperativoFarmacia()
) {
    val totalPendientes: Int
        get() = tutoriales.count { it.estaPendiente }

    val tutorialesFiltrados: List<TutorialResuelto>
        get() {
            val termino = normalizarTexto(busqueda)
            return tutoriales.filter { item ->
                val pasaPendientes = !filtroSoloPendientes || item.estaPendiente
                val pasaBusqueda = if (termino.isBlank()) {
                    true
                } else {
                    val haystack = normalizarTexto(
                        "${item.definicion.titulo} ${item.definicion.subtitulo} ${item.definicion.categoria.titulo} " +
                            item.definicion.pasos.joinToString(" ") { "${it.titulo} ${it.accionCorta}" }
                    )
                    haystack.contains(termino)
                }
                pasaPendientes && pasaBusqueda
            }
        }

    val tutorialSeleccionado: TutorialResuelto?
        get() = tutorialesFiltrados.firstOrNull { it.definicion.id == selectedTutorialId }
            ?: tutoriales.firstOrNull { it.definicion.id == selectedTutorialId }
            ?: tutorialesFiltrados.firstOrNull()
            ?: tutoriales.firstOrNull()

    val resumenPuestaEnMarcha: ResumenPuestaEnMarcha
        get() = MotorTutoriales.calcularResumenPuestaEnMarcha(tutoriales)

    private fun normalizarTexto(texto: String): String =
        Normalizer.normalize(texto.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
}
