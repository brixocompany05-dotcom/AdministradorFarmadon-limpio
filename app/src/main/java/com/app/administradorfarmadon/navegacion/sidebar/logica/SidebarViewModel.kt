package com.app.administradorfarmadon.navegacion.sidebar.logica

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.modulos.domain.CatalogoHerramienta
import com.app.administradorfarmadon.modulos.domain.ModulosResueltos
import com.app.administradorfarmadon.navegacion.sidebar.datos.SidebarRepository
import com.app.administradorfarmadon.navegacion.sidebar.modelo.SidebarItemData
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Ley anti-silencio del menú (R19/F6): si el catálogo existe pero no se resolvió
 * nada, el menú debe mostrar un aviso visible, jamás un vacío mudo. Un menú vacío
 * sin aviso es indistinguible de un error y deja a la persona sin salida ni
 * siguiente paso (incidencia grave post-aprobación).
 *
 * @param catalogoTotal Herramientas que trae el catálogo global.
 * @param itemsResueltos Herramientas que quedaron visibles para esta farmacia.
 * @return true si hay que mostrar el aviso en el menú.
 */
internal fun debeAvisarMenuSinHerramientas(catalogoTotal: Int, itemsResueltos: Int): Boolean =
    catalogoTotal > 0 && itemsResueltos == 0

/**
 * Segunda ley anti-silencio (R19/F6): el plan trae herramientas pero la
 * asignación de la persona las oculta todas. La causa NO es el plan (que
 * está bien) sino la falta de asignación: el aviso debe decirlo así, jamás
 * mandar a BRIXO por algo que resuelve el administrador de la farmacia.
 *
 * @param resueltosPlan Herramientas que el plan deja usar.
 * @param visiblesFinal Herramientas que quedaron tras el filtro de permisos.
 * @return true si hay que mostrar el aviso de "sin asignación".
 */
internal fun debeAvisarMenuSinPermisos(resueltosPlan: Int, visiblesFinal: Int): Boolean =
    resueltosPlan > 0 && visiblesFinal == 0

/**
 * Sidebar dinámico en tiempo real = f(catálogo + plan + overrides + permisos).
 * Misión única: Decidir qué herramientas mostrar y qué no en el menú lateral (R5).
 *
 * Regla BRIXO (14/10): cada usuario ve solo sus herramientas asignadas; solo
 * el dueño ve todo. El filtro de asignación corre DESPUÉS del plan: lo que
 * el plan no trae no aparece para nadie, ni para el dueño (R18).
 *
 * CONTRATO DE AISLAMIENTO ESTRICTO:
 * - NO lee usuarios, sesiones, sedes ni contratos de suscripción.
 * - Recibe el contexto de plan, switches y asignación exclusivamente por parámetro (actualizarContexto).
 * - La única fuente de datos es SidebarRepository (catálogo compartido en herramientas_plan).
 */
class SidebarViewModel @JvmOverloads constructor(
    private val repository: SidebarRepository = SidebarRepository()
) : ViewModel() {

    private val TAG = "SidebarViewModel"

    /** Espera máxima al catálogo antes de mostrar error con reintento. */
    private val timeoutCargaMs = 15_000L

    private val _items = MutableStateFlow<List<SidebarItemData>>(emptyList())
    val items: StateFlow<List<SidebarItemData>> = _items.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorCarga = MutableStateFlow<String?>(null)
    val errorCarga: StateFlow<String?> = _errorCarga.asStateFlow()

    private val _avisoMenuSinHerramientas = MutableStateFlow(false)
    val avisoMenuSinHerramientas: StateFlow<Boolean> = _avisoMenuSinHerramientas.asStateFlow()

    private val _avisoMenuSinPermisos = MutableStateFlow(false)
    val avisoMenuSinPermisos: StateFlow<Boolean> = _avisoMenuSinPermisos.asStateFlow()

    private var catalogo: List<CatalogoHerramienta> = emptyList()
    private var featuresPlan: Set<String> = emptySet()
    private var overridesCliente: Map<String, Boolean> = emptyMap()
    private var permisosUsuario: Map<String, Boolean> = emptyMap()
    private var esDueno: Boolean = false

    private var timeoutJob: Job? = null
    private var escuchaCatalogoJob: Job? = null

    init {
        iniciarEscuchaCatalogo()
    }

    fun iniciarEscuchaCatalogo() {
        _isLoading.value = true
        _errorCarga.value = null

        timeoutJob?.cancel()
        timeoutJob = viewModelScope.launch {
            delay(timeoutCargaMs)
            if (_isLoading.value) {
                _isLoading.value = false
                _errorCarga.value = "No se pudo cargar el menú. Verifica tu conexión e intenta de nuevo."
            }
        }

        escuchaCatalogoJob?.cancel()
        escuchaCatalogoJob = viewModelScope.launch {
            repository.observarCatalogoHerramientas()
                .catch { error ->
                    Log.e(TAG, "Error escuchando catálogo de herramientas: ${error.message}", error)
                    _isLoading.value = false
                    _errorCarga.value = "Error al obtener herramientas."
                    timeoutJob?.cancel()
                }
                .collect { herramientas ->
                    catalogo = herramientas
                    actualizarSidebar()
                }
        }
    }

    /**
     * Actualiza el contexto de plan, switches y asignación de la persona.
     *
     * @param features Herramientas congeladas del plan vigente.
     * @param overrides Apagados por cliente (tenant).
     * @param permisos Herramientas asignadas a la persona (código → habilitado).
     * @param esDueno Si es la cuenta dueña (ve todo lo del plan).
     */
    fun actualizarContexto(
        features: Set<String>,
        overrides: Map<String, Boolean>,
        permisos: Map<String, Boolean>,
        esDueno: Boolean
    ) {
        featuresPlan = features
        overridesCliente = overrides
        permisosUsuario = permisos
        this.esDueno = esDueno
        actualizarSidebar()
    }

    /**
     * Desmontaje total al cerrar sesión: cancela el timeout y la escucha del
     * catálogo, vacía el menú y limpia plan/asignación de la cuenta que se
     * fue. El ViewModel vive a nivel de Activity: sin esto el menú ajeno
     * sobrevivía hasta el siguiente ingreso.
     */
    fun alCerrarSesion() {
        timeoutJob?.cancel()
        timeoutJob = null
        escuchaCatalogoJob?.cancel()
        escuchaCatalogoJob = null
        catalogo = emptyList()
        featuresPlan = emptySet()
        overridesCliente = emptyMap()
        permisosUsuario = emptyMap()
        esDueno = false
        _items.value = emptyList()
        _isLoading.value = true
        _errorCarga.value = null
        _avisoMenuSinHerramientas.value = false
        _avisoMenuSinPermisos.value = false
    }

    fun recargar() {
        timeoutJob?.cancel()
        timeoutJob = null
        escuchaCatalogoJob?.cancel()
        _items.value = emptyList()
        iniciarEscuchaCatalogo()
    }

    /**
     * Recombina catálogo × plan × asignación y publica items + avisos.
     *
     * Sin catálogo aún, conserva el esqueleto de carga (la vía de carga con su
     * timeout es dueña de ese caso). Con catálogo pero cero resueltos, levanta
     * el aviso de plan; con plan pero cero visibles tras la asignación, el
     * aviso de "sin asignación" (cada causa con su mensaje, R19/F6).
     */
    private fun actualizarSidebar() {
        if (catalogo.isEmpty()) {
            _items.value = emptyList()
            // Sin catálogo manda la vía de carga (timeout+snackbar), no estos avisos.
            _avisoMenuSinHerramientas.value = false
            _avisoMenuSinPermisos.value = false
            return
        }

        val resueltos = ModulosResueltos.resolver(
            catalogo = catalogo,
            featuresPlan = featuresPlan,
            overridesCliente = overridesCliente
        )
        val visibles = ModulosResueltos.filtrarPorPermisos(
            resueltos = resueltos,
            permisos = permisosUsuario,
            esDueno = esDueno
        )

        val listaMapped = visibles
            .filterNot { m ->
                com.app.administradorfarmadon.navegacion.sidebar.modelo.MODULOS_INTERNOS_CONFIGURACION.contains(m.modulo) ||
                m.nombre.equals("sucursales", ignoreCase = true) ||
                m.nombre.equals("sedes y sucursales", ignoreCase = true)
            }
            .map { m ->
                SidebarItemData(
                    nombre = m.nombre,
                    modulo = m.modulo,
                    icono = m.icono,
                    categoria = m.categoria,
                    orden = m.orden
                )
            }

        _items.value = listaMapped
        _avisoMenuSinHerramientas.value =
            debeAvisarMenuSinHerramientas(catalogo.size, resueltos.size)
        _avisoMenuSinPermisos.value =
            debeAvisarMenuSinPermisos(resueltos.size, visibles.size)
        // El menú cargó: cualquier error anterior (ej. timeout que llegó
        // tarde) deja de existir para no mostrar un error falso (F6).
        _errorCarga.value = null
        _isLoading.value = false
        timeoutJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        timeoutJob?.cancel()
        escuchaCatalogoJob?.cancel()
    }
}
