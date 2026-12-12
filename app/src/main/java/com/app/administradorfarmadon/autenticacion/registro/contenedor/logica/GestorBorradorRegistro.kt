package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import android.content.Context
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.RegistroDraft
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.RegistroDraftManager
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.datos.Paso1UiState
import com.app.administradorfarmadon.autenticacion.registro.paso2_plan.datos.Paso2UiState
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import com.app.administradorfarmadon.compartido.normalizarDocumento
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Borrador del registro: guarda lo escrito, lo reabre y lo limpia.
 *
 * Solo persiste con datos significativos y después de una pausa al escribir,
 * para no frenar el teclado. La pantalla ofrece seguir o empezar de cero.
 */
class GestorBorradorRegistro(
    private val scope: CoroutineScope,
    private val context: Context,
    private val estados: StateFlow<RegistroFarmaciaUiState>,
    private val actualizar: ((RegistroFarmaciaUiState) -> RegistroFarmaciaUiState) -> Unit,
    private val recalcularCatalogo: (RegistroFarmaciaUiState) -> RegistroFarmaciaUiState
) {

    @OptIn(FlowPreview::class)
    fun observarAutoguardado() {
        // Solo persistir el borrador después de 2 segundos de inactividad.
        // Esto evita el lag al escribir (I/O excesivo).
        scope.launch {
            estados
                .map { it.paso1 to it.paso2.planSeleccionado?.id }
                .distinctUntilChanged()
                .debounce(2000)
                .collect {
                    val s = estados.value
                    if (!s.cargando && !s.exitoso && !s.paso2.cargandoPlanes) {
                        persistir(s)
                    }
                }
        }
    }

    fun hayBorrador(): Boolean {
        return RegistroDraftManager.hasDraft(context)
    }

    fun limpiarYReiniciar() {
        RegistroDraftManager.clearDraft(context)
        actualizar {
            RegistroFarmaciaUiState(
                pasoActual = 1,
                paso1 = Paso1UiState(),
                paso2 = Paso2UiState()
            )
        }
    }

    fun restaurar() {
        scope.launch {
            val draft = withContext(Dispatchers.IO) {
                RegistroDraftManager.loadDraft(context)
            } ?: return@launch

            actualizar { currentState ->
                // País + moneda del borrador: el aspirante reabre en el país que
                // eligió y el catálogo se filtra para ese país desde este render.
                // Borrador legado sin país → vacío honesto: vuelve a elegir.
                val paisRestaurado = draft.paisIso.uppercase()
                val monedaRestaurada = CatalogoPaises.monedaDe(paisRestaurado)
                val p1 = Paso1UiState(
                    nombreFarmacia = draft.nombreFarmacia,
                    dueno = draft.dueno,
                    email = draft.email,
                    telefono = CatalogoPaises.telefonoSinPrefijo(paisRestaurado, draft.telefono),
                    ruc = draft.ruc.normalizarDocumento(),
                    direccion = draft.direccion,
                    latitud = draft.latitud,
                    longitud = draft.longitud,
                    paisIso = paisRestaurado,
                    monedaIso = monedaRestaurada.first,
                    monedaSimbolo = monedaRestaurada.second,
                    contrasena = draft.contrasena,
                    confirmarContrasena = draft.confirmarContrasena
                )
                val p2 = currentState.paso2.copy(
                    // Conserva la verdad del catálogo: reabrir el borrador no puede
                    // borrar un error de lectura real ni disfrazarlo de "no hay planes".
                    // Solo se suelta el aviso viejo, que pertenecía a otra sesión.
                    planSeleccionado = if (draft.planSeleccionado.isNotEmpty()) PlanSuscripcion(id = draft.planSeleccionado) else null,
                    aviso = null
                )

                val updatedState = currentState.copy(
                    pasoActual = 1,
                    paso1 = p1,
                    paso2 = p2
                )
                // Recalcular YA el catálogo con el país restaurado: sin esto,
                // la pantalla esperaba una emisión futura de Firestore para
                // mostrar planes (esqueletos eternos tras reabrir el borrador).
                recalcularCatalogo(updatedState)
            }
        }
    }

    private fun persistir(s: RegistroFarmaciaUiState) {
        // Bloqueo estricto: No guardar si ya se tuvo éxito o si es una corrección
        if (s.exitoso || s.esCorreccion) return

        // Solo guardar si hay datos significativos para evitar archivos vacíos
        val tieneDatos = s.paso1.nombreFarmacia.isNotBlank() ||
            s.paso1.dueno.isNotBlank() ||
            s.paso1.email.isNotBlank() ||
            s.paso1.ruc.isNotBlank() ||
            s.paso1.contrasena.isNotBlank()

        if (tieneDatos) {
            val draft = RegistroDraft(
                pasoActual = s.pasoActual,
                planSeleccionado = s.paso2.planSeleccionado?.id ?: "",
                nombreFarmacia = s.paso1.nombreFarmacia,
                dueno = s.paso1.dueno,
                email = s.paso1.email,
                telefono = s.paso1.telefono,
                ruc = s.paso1.ruc,
                direccion = s.paso1.direccion,
                latitud = s.paso1.latitud,
                longitud = s.paso1.longitud,
                paisIso = s.paso1.paisIso,
                contrasena = s.paso1.contrasena,
                confirmarContrasena = s.paso1.confirmarContrasena
            )
            RegistroDraftManager.saveDraft(context, draft)
        }
    }
}
