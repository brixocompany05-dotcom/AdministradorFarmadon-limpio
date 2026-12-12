package com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Gestión de preferencias de Experiencia de Usuario (UX) y Sonidos.
 * Submódulo: UX
 *
 * Principio R12 / Verdad del usuario:
 * Al iniciar por primera vez, TODAS las preferencias nacen en FALSE (apagadas).
 * Cero suposiciones prefijadas: el usuario es quien elige conscientemente
 * encender o apagar cada opción.
 */
object UxPrefs {
    private const val PREF_NAME = "pref_sistema_ux"
    private var prefs: SharedPreferences? = null

    var sonidosOperacion: Boolean by BooleanPreference("sonidos_operacion", false)
    var modoListaCompacta: Boolean by BooleanPreference("modo_lista_compacta", false)
    var busquedaContinua: Boolean by BooleanPreference("busqueda_continua", false)

    /**
     * Minimiza el teclado propio de Crear/Editar cuando la persona escribe con
     * un teclado físico. La decisión de qué es tecleo humano y qué es una
     * ráfaga de pistola vive en el clasificador de tecleo, no en el nombre del
     * dispositivo. Apagada por defecto: el valor seguro es no esconder nada.
     */
    var minimizarTecladoProductoAlTeclear: Boolean by BooleanPreference(
        "minimizar_teclado_producto_al_teclear",
        false
    )

    /**
     * Franja discreta en Nueva Venta con el pulso del día (ventas y neto
     * acumulado). Toca la franja para ir a Ventas del Día. Apagada por
     * defecto: cada persona decide si la quiere ver (R29).
     */
    var pulsoDiaPos: Boolean by BooleanPreference(
        "pulso_dia_pos",
        false
    )

    /**
     * Vista compacta del carrito de Nueva Venta: filas más apretadas y texto
     * más chico para ver más productos sin scroll en ritmo alto de mostrador.
     * Los botones conservan su tamaño táctil (R18). Apagada por defecto.
     */
    var vistaCompactaCarrito: Boolean by BooleanPreference(
        "vista_compacta_carrito",
        false
    )

    /**
     * Muestra el número de existencias en cada fila del buscador y del carrito.
     * Encendida por defecto (comportamiento histórico). Apagarla reduce el
     * ruido visual en mostrador con mucha afluencia.
     */
    var mostrarStockBuscador: Boolean by BooleanPreference(
        "mostrar_stock_buscador",
        true
    )

    /**
     * Al entrar a Nueva Venta, el buscador queda enfocado y listo para
     * escribir o escanear, sin tener que tocar nada. Apagada por defecto.
     */
    var focoAlBuscadorPos: Boolean by BooleanPreference(
        "foco_al_buscador_pos",
        false
    )

    /**
     * Al agregar un producto desde la lista de resultados, la búsqueda se
     * mantiene abierta (texto y resultados) para seguir sumando productos.
     * Apagada por defecto: el mostrador de pistola prefiere pantalla limpia.
     */
    var mantenerResultadosTrasAgregar: Boolean by BooleanPreference(
        "mantener_resultados_tras_agregar",
        false
    )

    private val _tecladoVioraEnPantallaFlow = MutableStateFlow(true)

    /**
     * Flujo reactivo global que indica si el teclado táctil Viora debe mostrarse
     * en pantalla. Al apagarse, ningún teclado en pantalla se renderiza ni ocupa
     * espacio en la aplicación (pensado para uso con teclado físico Bluetooth/USB).
     */
    val tecladoVioraEnPantallaFlow: StateFlow<Boolean> = _tecladoVioraEnPantallaFlow.asStateFlow()

    /**
     * Preferencia de terminal para mostrar u ocultar el teclado táctil Viora
     * en toda la aplicación. Encendida por defecto para uso táctil en tablet.
     */
    var mostrarTecladoVioraEnPantalla: Boolean
        get() = prefs?.getBoolean("mostrar_teclado_apple_en_pantalla", true) ?: _tecladoVioraEnPantallaFlow.value
        set(value) {
            prefs?.edit()?.putBoolean("mostrar_teclado_apple_en_pantalla", value)?.apply()
            _tecladoVioraEnPantallaFlow.value = value
        }

    private val _tecladoVioraMinimizadoFlow = MutableStateFlow(false)

    /** Flujo reactivo del último estado elegido para el dock (recogido flotante o completo). */
    val tecladoVioraMinimizadoFlow: StateFlow<Boolean> = _tecladoVioraMinimizadoFlow.asStateFlow()

    /**
     * Preferencia de terminal: si la persona recogió el teclado a la píldora flotante,
     * la próxima vez que escriba vuelve en ese mismo estado cómodo.
     */
    var tecladoVioraMinimizado: Boolean
        get() = prefs?.getBoolean("teclado_viora_minimizado", false) ?: _tecladoVioraMinimizadoFlow.value
        set(value) {
            prefs?.edit()?.putBoolean("teclado_viora_minimizado", value)?.apply()
            _tecladoVioraMinimizadoFlow.value = value
        }

    private val _tecladoVioraFlotanteFlow = MutableStateFlow(false)

    /** Flujo reactivo del modo flotante abierto elegido por la persona. */
    val tecladoVioraFlotanteFlow: StateFlow<Boolean> = _tecladoVioraFlotanteFlow.asStateFlow()

    /** Preferencia: teclado abierto flotante (arrastrable) en vez de fijo abajo. */
    var tecladoVioraFlotante: Boolean
        get() = prefs?.getBoolean("teclado_viora_flotante", false) ?: _tecladoVioraFlotanteFlow.value
        set(value) {
            prefs?.edit()?.putBoolean("teclado_viora_flotante", value)?.apply()
            _tecladoVioraFlotanteFlow.value = value
        }

    /** Desplazamiento recordado del teclado flotante, en dp desde su sitio fijo. */
    var tecladoVioraDesplX: Float
        get() = prefs?.getFloat("teclado_viora_despl_x", 0f) ?: 0f
        set(value) {
            prefs?.edit()?.putFloat("teclado_viora_despl_x", value)?.apply()
        }

    var tecladoVioraDesplY: Float
        get() = prefs?.getFloat("teclado_viora_despl_y", 0f) ?: 0f
        set(value) {
            prefs?.edit()?.putFloat("teclado_viora_despl_y", value)?.apply()
        }

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        }
        _tecladoVioraEnPantallaFlow.value = prefs?.getBoolean("mostrar_teclado_apple_en_pantalla", true) ?: true
        _tecladoVioraMinimizadoFlow.value = prefs?.getBoolean("teclado_viora_minimizado", false) ?: false
        _tecladoVioraFlotanteFlow.value = prefs?.getBoolean("teclado_viora_flotante", false) ?: false
    }

    fun ocultarBurbujaSoporte(casoId: String, noLeidosAlOcultar: Int) {
        prefs?.edit()
            ?.putString("soporte_burbuja_oculta_caso_id", casoId)
            ?.putInt("soporte_burbuja_oculta_no_leidos", noLeidosAlOcultar)
            ?.apply()
    }

    fun esBurbujaSoporteOculta(casoId: String, noLeidosActual: Int): Boolean {
        val p = prefs ?: return false
        val ocultaId = p.getString("soporte_burbuja_oculta_caso_id", null) ?: return false
        if (ocultaId != casoId) return false
        val noLeidosPrevios = p.getInt("soporte_burbuja_oculta_no_leidos", 0)
        if (noLeidosActual > noLeidosPrevios) {
            limpiarBurbujaSoporteOculta()
            return false
        }
        return true
    }

    fun limpiarBurbujaSoporteOculta() {
        prefs?.edit()
            ?.remove("soporte_burbuja_oculta_caso_id")
            ?.remove("soporte_burbuja_oculta_no_leidos")
            ?.apply()
    }

    private class BooleanPreference(val key: String, val defaultValue: Boolean) : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean {
            return prefs?.getBoolean(key, defaultValue) ?: defaultValue
        }
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            prefs?.edit()?.putBoolean(key, value)?.apply()
        }
    }
}
