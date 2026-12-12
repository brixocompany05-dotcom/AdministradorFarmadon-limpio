package com.app.administradorfarmadon.compartido.ui.teclado.viora

import android.os.SystemClock
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import java.util.Locale

/** Modo de captura de un campo conectado al teclado Viora 2026. */
enum class ModoTecladoViora {
    ALFANUMERICO,
    CODIGO_DOCUMENTO,
    CREDENCIALES,
    NUMERICO_ENTERO,
    NUMERICO_DECIMAL;

    val esNumerico: Boolean
        get() = this == NUMERICO_ENTERO || this == NUMERICO_DECIMAL
}

/** Convierte el tipo de teclado pedido por un campo al modo de captura Viora. */
fun KeyboardType.aModoTecladoViora(): ModoTecladoViora = when (this) {
    KeyboardType.Number, KeyboardType.NumberPassword, KeyboardType.Phone -> ModoTecladoViora.NUMERICO_ENTERO
    KeyboardType.Decimal -> ModoTecladoViora.NUMERICO_DECIMAL
    KeyboardType.Email -> ModoTecladoViora.CREDENCIALES
    else -> ModoTecladoViora.ALFANUMERICO
}

/** Deduce el modo de captura desde el `EditorInfo` que entrega el campo. */
fun Int.aModoTecladoViora(): ModoTecladoViora = when (this and InputType.TYPE_MASK_CLASS) {
    InputType.TYPE_CLASS_NUMBER -> {
        val banderas = this and InputType.TYPE_MASK_FLAGS
        if (banderas and InputType.TYPE_NUMBER_FLAG_DECIMAL != 0) {
            ModoTecladoViora.NUMERICO_DECIMAL
        } else {
            ModoTecladoViora.NUMERICO_ENTERO
        }
    }
    InputType.TYPE_CLASS_PHONE -> ModoTecladoViora.NUMERICO_ENTERO
    InputType.TYPE_CLASS_TEXT -> {
        val variacion = this and InputType.TYPE_MASK_VARIATION
        if (variacion == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
            variacion == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variacion == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        ) {
            ModoTecladoViora.CREDENCIALES
        } else {
            ModoTecladoViora.ALFANUMERICO
        }
    }
    else -> ModoTecladoViora.ALFANUMERICO
}

/** Capa visible: letras o números/unidades farmacéuticas. */
enum class CapaViora {
    ALFABETICA,
    NUMERICA
}

/** Estado de mayúsculas: apagado, una letra o bloqueo. */
enum class MayusculasViora {
    APAGADO,
    UNA,
    BLOQUEADO
}

/** Variantes que ofrece una tecla mantenida. */
data class OpcionesViora(
    val tecla: String,
    val variantes: List<String>
)

/** Datos vivos del campo que está siendo editado con el teclado Viora. */
data class SesionViora(
    val idCampo: String,
    val etiqueta: String,
    val valorActual: String,
    val cursorPos: Int,
    val modo: ModoTecladoViora,
    val placeholder: String,
    val longitudMaxima: Int,
    val alCambiarValor: ((String) -> Unit)? = null,
    val alListo: (() -> Unit)? = null,
    val alSiguiente: (() -> Unit)? = null,
    val cerrarAlListo: Boolean = true,
    val esGenerica: Boolean = false
)

/**
 * Controlador único (SSOT) del teclado Viora 2026.
 *
 * Guarda la sesión del campo activo, la capa, las mayúsculas y la conexión de
 * texto que entrega el sistema. La interfaz solo lee este estado; ninguna tecla
 * guarda copias paralelas del texto.
 */
@Stable
class VioraKeyboardController(
    private val tecladoHabilitado: () -> Boolean = { UxPrefs.mostrarTecladoVioraEnPantalla }
) {

    var sesionActiva by mutableStateOf<SesionViora?>(null)
        private set

    var mayusculas by mutableStateOf(MayusculasViora.APAGADO)
        private set

    /**
     * Si el dock está dibujado. Es estado propio (no derivado de la sesión)
     * para que escribir una letra no recomponga el teclado completo.
     */
    var visible by mutableStateOf(false)
        private set

    private var capaManual by mutableStateOf<CapaViora?>(null)

    /** Conexión viva del campo con el teclado; la entrega el interceptor de IME. */
    var conexion by mutableStateOf<InputConnection?>(null)
        private set

    /** Posición base (antes de evitación) del dock Viora en la ventana actual. */
    var boundsDockBaseEnVentana by mutableStateOf(RectVentana.CERO)
        private set

    /** Posición en ventana del campo enfocado/activo actualmente. */
    var boundsCampoEnfocado by mutableStateOf(RectVentana.CERO)
        private set

    private var idCampoEnfocadoBounds: String? = null

    /** Alto del área de ventana donde vive el overlay Viora, en píxeles. */
    var alturaVentanaPx by mutableStateOf(0f)
        private set

    private var ultimoToqueShiftMs = 0L

    /**
     * Capa efectiva: la pedida a mano o la que exige el modo del campo.
     *
     * Se deriva para que escribir una letra (que actualiza la sesión) no
     * recomponga el teclado completo: solo avisa cuando la capa cambia de verdad.
     */
    private val capaDerivada = derivedStateOf {
        capaManual ?: if (sesionActiva?.modo?.esNumerico == true) CapaViora.NUMERICA else CapaViora.ALFABETICA
    }
    val capa: CapaViora
        get() = capaDerivada.value

    /** Opciones de una tecla mantenida (tildes y variantes), o null si no hay. */
    var opcionesTecla by mutableStateOf<OpcionesViora?>(null)
        private set

    /** Muestra la tira de variantes de la tecla que se está manteniendo. */
    fun mostrarOpciones(tecla: String) {
        val variantes = variantesDeTecla(tecla)
        opcionesTecla = if (variantes.isEmpty()) null else OpcionesViora(tecla, variantes)
    }

    /** Cierra la tira de variantes sin escribir nada. */
    fun cerrarOpciones() {
        opcionesTecla = null
    }

    /**
     * Sustituye el último carácter escrito (la tecla base) por la variante elegida.
     */
    fun reemplazarUltimoCon(variante: String) {
        opcionesTecla = null
        val conexionViva = conexion
        if (conexionViva != null) {
            conexionViva.deleteSurroundingText(1, 0)
            conexionViva.commitText(variante, 1)
        } else {
            val sesion = sesionActiva ?: return
            val nuevo = if (sesion.valorActual.isNotEmpty()) {
                sesion.valorActual.dropLast(1) + variante
            } else {
                variante
            }
            sesion.alCambiarValor?.invoke(nuevo)
        }
        val sesion = sesionActiva ?: return
        if (sesion.valorActual.isNotEmpty()) {
            val nuevo = sesion.valorActual.dropLast(1) + variante
            sesionActiva = sesion.copy(valorActual = nuevo, cursorPos = nuevo.length)
        }
    }

    /**
     * Abre (o refresca) la sesión del campo indicado.
     */
    fun abrirCampo(
        idCampo: String,
        etiqueta: String,
        valorActual: String,
        modo: ModoTecladoViora,
        placeholder: String = "",
        longitudMaxima: Int = 120,
        alCambiarValor: (String) -> Unit,
        alListo: (() -> Unit)? = null,
        alSiguiente: (() -> Unit)? = null,
        cerrarAlListo: Boolean = true,
        cursorInicial: Int = valorActual.length
    ) {
        if (!tecladoHabilitado()) {
            cerrar()
            return
        }
        val actual = sesionActiva
        if (actual != null && actual.idCampo == idCampo) {
            // Si el campo cambia de naturaleza (texto ↔ número), la elección
            // manual de capa deja de aplicar: manda el modo real del campo.
            if (actual.modo != modo) capaManual = null
            sesionActiva = actual.copy(
                etiqueta = etiqueta,
                valorActual = valorActual,
                cursorPos = cursorInicial.coerceIn(0, valorActual.length),
                modo = modo,
                placeholder = placeholder,
                longitudMaxima = longitudMaxima,
                alCambiarValor = alCambiarValor,
                alListo = alListo,
                alSiguiente = alSiguiente,
                cerrarAlListo = cerrarAlListo
            )
            visible = true
            return
        }
        capaManual = null
        mayusculas = MayusculasViora.APAGADO
        visible = true
        sesionActiva = SesionViora(
            idCampo = idCampo,
            etiqueta = etiqueta,
            valorActual = valorActual,
            cursorPos = cursorInicial.coerceIn(0, valorActual.length),
            modo = modo,
            placeholder = placeholder,
            longitudMaxima = longitudMaxima,
            alCambiarValor = alCambiarValor,
            alListo = alListo,
            alSiguiente = alSiguiente,
            cerrarAlListo = cerrarAlListo
        )
    }

    /**
     * Conecta una nueva sesión de IME interceptada: vincula su conexión de texto
     * y ajusta el modo del dock al campo que acaba de enfocarse.
     */
    fun conectarSesionSistema(editorInfo: EditorInfo, conexion: InputConnection) {
        vincularConexion(conexion)
        if (!tecladoHabilitado()) {
            sesionActiva = null
            capaManual = null
            mayusculas = MayusculasViora.APAGADO
            opcionesTecla = null
            boundsDockBaseEnVentana = RectVentana.CERO
            boundsCampoEnfocado = RectVentana.CERO
            idCampoEnfocadoBounds = null
            visible = false
            return
        }
        val actual = sesionActiva
        val modo = editorInfo.inputType.aModoTecladoViora()
        if (actual == null || actual.esGenerica) {
            sesionActiva = SesionViora(
                idCampo = "campo_sistema",
                etiqueta = "",
                valorActual = "",
                cursorPos = 0,
                modo = modo,
                placeholder = "",
                longitudMaxima = 512,
                esGenerica = true
            )
            capaManual = null
        } else if (actual.modo != modo) {
            capaManual = null
            sesionActiva = actual.copy(modo = modo)
        }
        visible = true
    }

    /** Sincroniza el texto autoritativo cuando cambia desde el campo o un escáner. */
    fun sincronizarSiActivo(idCampo: String, valorActual: String) {
        val actual = sesionActiva ?: return
        if (actual.esGenerica || actual.idCampo != idCampo || actual.valorActual == valorActual) return
        sesionActiva = actual.copy(
            valorActual = valorActual,
            cursorPos = valorActual.length
        )
    }

    /** Actualiza la posición del cursor que reporta el editor de texto. */
    fun actualizarCursor(idCampo: String, posicion: Int, nuevoTexto: String? = null) {
        val actual = sesionActiva ?: return
        if (actual.esGenerica || actual.idCampo != idCampo) return
        val texto = nuevoTexto ?: actual.valorActual
        val clamped = posicion.coerceIn(0, texto.length)
        if (actual.cursorPos != clamped || actual.valorActual != texto) {
            sesionActiva = actual.copy(valorActual = texto, cursorPos = clamped)
        }
    }

    /** Vincula la conexión de texto que el interceptor obtuvo del campo. */
    fun vincularConexion(nueva: InputConnection?) {
        conexion = nueva
    }

    /** Suelta la conexión cuando el campo termina su sesión de texto. */
    fun desvincularConexion(vieja: InputConnection) {
        if (conexion === vieja) conexion = null
    }

    /** Cierra la sesión (al perder el foco o al navegar a otra pantalla). */
    fun cerrar() {
        sesionActiva = null
        conexion = null
        capaManual = null
        mayusculas = MayusculasViora.APAGADO
        opcionesTecla = null
        boundsDockBaseEnVentana = RectVentana.CERO
        boundsCampoEnfocado = RectVentana.CERO
        idCampoEnfocadoBounds = null
        visible = false
    }

    /** Limpia la sesión solo si el campo que perdió el foco es el activo. */
    fun alPerderFoco(idCampo: String) {
        if (idCampoEnfocadoBounds == idCampo) {
            boundsCampoEnfocado = RectVentana.CERO
            idCampoEnfocadoBounds = null
        }
        val actual = sesionActiva ?: return
        if (!actual.esGenerica && actual.idCampo == idCampo) cerrar()
    }

    /** Oculta el panel sin perder la conexión: el cursor del campo sigue vivo. */
    fun ocultar() {
        boundsDockBaseEnVentana = RectVentana.CERO
        visible = false
    }

    internal fun actualizarBoundsDockBase(bounds: RectVentana, altoVentanaPx: Float) {
        boundsDockBaseEnVentana = bounds
        if (altoVentanaPx > 0f) alturaVentanaPx = altoVentanaPx
    }

    internal fun limpiarBoundsDockBase() {
        if (boundsDockBaseEnVentana != RectVentana.CERO) {
            boundsDockBaseEnVentana = RectVentana.CERO
        }
    }

    internal fun actualizarBoundsCampoEnfocado(idCampo: String, bounds: RectVentana) {
        idCampoEnfocadoBounds = idCampo
        boundsCampoEnfocado = bounds
    }

    /** Vuelve a mostrar el panel de la sesión activa si el teclado en pantalla está habilitado. */
    fun mostrar() {
        if (sesionActiva != null && tecladoHabilitado()) {
            visible = true
        } else {
            visible = false
        }
    }

    /**
     * Dock recogido a píldora flotante por elección de la persona.
     * Se persiste como preferencia: la próxima escritura vuelve en el mismo estado.
     */
    var minimizado by mutableStateOf(false)
        private set

    fun minimizar() {
        minimizado = true
        UxPrefs.tecladoVioraMinimizado = true
    }

    fun expandir() {
        minimizado = false
        UxPrefs.tecladoVioraMinimizado = false
    }

    internal fun sincronizarMinimizadoDesdePreferencia(valor: Boolean) {
        minimizado = valor
    }

    /**
     * Alto que las pantallas deben reservar al teclado: completo en fijo;
     * solo su altura visual real (75%) en flotante, más un aire de 16dp
     * para que el campo nunca quede pegado al borde del teclado.
     */
    val reservaAlturaDp: Dp
        get() = (if (flotante) ALTURA_DOCK_VIORA_DP * ESCALA_TECLADO_FLOTANTE else ALTURA_DOCK_VIORA_DP) + 16.dp

    /**
     * Modo flotante abierto: el teclado completo puede arrastrarse a gusto
     * (izquierda, derecha o más arriba). La posición se recuerda como preferencia.
     */
    var flotante by mutableStateOf(false)
        private set

    var desplazamientoXDp by mutableStateOf(0f)
        private set

    var desplazamientoYDp by mutableStateOf(0f)
        private set

    fun alternarFlotante() {
        flotante = !flotante
        UxPrefs.tecladoVioraFlotante = flotante
    }

    fun desplazarFlotante(ejeXDp: Float, ejeYDp: Float) {
        desplazamientoXDp = ejeXDp
        desplazamientoYDp = ejeYDp
    }

    fun guardarDesplazamiento() {
        UxPrefs.tecladoVioraDesplX = desplazamientoXDp
        UxPrefs.tecladoVioraDesplY = desplazamientoYDp
    }

    internal fun sincronizarFlotanteDesdePreferencia(esFlotante: Boolean, ejeXDp: Float, ejeYDp: Float) {
        flotante = esFlotante
        desplazamientoXDp = ejeXDp
        desplazamientoYDp = ejeYDp
    }

    /** Alterna letras/números a mano para esta sesión. */
    fun alternarCapa() {
        capaManual = if (capa == CapaViora.NUMERICA) CapaViora.ALFABETICA else CapaViora.NUMERICA
    }

    /** Ciclo Shift: apagado → una letra → bloqueo → apagado (doble toque = bloqueo). */
    fun alternarMayusculas() {
        val ahora = SystemClock.elapsedRealtime()
        val dobleToque = ahora - ultimoToqueShiftMs <= 380L
        mayusculas = when {
            dobleToque && mayusculas == MayusculasViora.UNA -> MayusculasViora.BLOQUEADO
            mayusculas == MayusculasViora.APAGADO -> MayusculasViora.UNA
            mayusculas == MayusculasViora.UNA -> MayusculasViora.APAGADO
            else -> MayusculasViora.APAGADO
        }
        ultimoToqueShiftMs = ahora
    }

    /** Devuelve la etiqueta de una letra según Shift/Caps. */
    fun etiquetaLetra(letra: String): String =
        if (mayusculas == MayusculasViora.APAGADO) letra.lowercase(Locale.US) else letra.uppercase(Locale.US)

    /** Escribe texto respetando el modo del campo y actualiza el cursor local. */
    fun escribir(texto: String) {
        val sesion = sesionActiva ?: return
        if (texto.isEmpty()) return
        if (opcionesTecla != null) opcionesTecla = null
        val limpio = filtrarEntrada(sesion, texto)
        if (limpio.isEmpty()) return

        val conexionViva = conexion
        if (conexionViva != null && conexionViva.commitText(limpio, 1)) {
            actualizarValorLocal(limpio)
        } else {
            // La conexión se cayó o rechazó el texto: se suelta y se escribe por
            // el camino del campo para no perder la tecla en silencio.
            conexion = null
            val pos = sesion.cursorPos.coerceIn(0, sesion.valorActual.length)
            val nuevo = (sesion.valorActual.substring(0, pos) + limpio + sesion.valorActual.substring(pos))
                .take(sesion.longitudMaxima)
            sesion.alCambiarValor?.invoke(nuevo)
            sesionActiva = sesion.copy(
                valorActual = nuevo,
                cursorPos = (pos + limpio.length).coerceIn(0, nuevo.length)
            )
        }
        if (mayusculas == MayusculasViora.UNA && limpio.any { it.isLetter() }) {
            mayusculas = MayusculasViora.APAGADO
        }
    }

    /** Borra el carácter anterior al cursor del campo activo. */
    fun borrar() {
        val sesion = sesionActiva ?: return
        if (opcionesTecla != null) opcionesTecla = null
        val pos = sesion.cursorPos.coerceIn(0, sesion.valorActual.length)

        val conexionViva = conexion
        val borradoPorConexion = conexionViva?.deleteSurroundingText(1, 0) == true
        if (!borradoPorConexion) {
            conexion = null
            if (pos > 0) {
                sesion.alCambiarValor?.invoke(sesion.valorActual.removeRange(pos - 1, pos))
            }
        }
        if (pos > 0) {
            sesionActiva = sesion.copy(
                valorActual = sesion.valorActual.removeRange(pos - 1, pos),
                cursorPos = pos - 1
            )
        }
    }

    /** Inserta una unidad farmacéutica con espaciado inteligente. */
    fun insertarUnidad(texto: String, conEspacioFinal: Boolean = true) {
        val sesion = sesionActiva ?: return
        val actual = sesion.valorActual
        val necesitaEspacio = actual.isNotEmpty() && !actual.endsWith(" ") &&
            !actual.endsWith("-") && !actual.endsWith("/")
        val prefijo = if (necesitaEspacio) " " else ""
        val sufijo = if (conEspacioFinal && !texto.endsWith(".") && !texto.endsWith("%")) " " else ""
        escribir(prefijo + texto + sufijo)
    }

    /** Ejecuta Listo/Siguiente del campo y oculta el panel si corresponde. */
    fun avanzarOCerrar() {
        val sesion = sesionActiva ?: return
        when {
            sesion.alSiguiente != null -> sesion.alSiguiente.invoke()
            sesion.alListo != null -> {
                sesion.alListo.invoke()
                if (sesion.cerrarAlListo) ocultar()
            }
            else -> ocultar()
        }
    }

    private fun filtrarEntrada(sesion: SesionViora, texto: String): String = when (sesion.modo) {
        ModoTecladoViora.NUMERICO_ENTERO -> texto.filter { it.isDigit() }
        ModoTecladoViora.NUMERICO_DECIMAL -> {
            val limpio = texto.replace(',', '.').filter { it.isDigit() || it == '.' }
            val puntosActuales = sesion.valorActual.count { it == '.' }
            if (limpio == "." && puntosActuales >= 1) "" else limpio
        }
        ModoTecladoViora.CREDENCIALES -> texto.filter { it != ' ' }
        ModoTecladoViora.CODIGO_DOCUMENTO -> texto.uppercase(Locale.US)
        ModoTecladoViora.ALFANUMERICO -> texto
    }

    /** Variantes de una tecla: tildes y letras hermanas del español. */
    fun variantesDeTecla(tecla: String): List<String> {
        if (tecla.length != 1) return emptyList()
        val base = tecla.lowercase(Locale.US)
        val variantes = when (base) {
            "a" -> listOf("á", "à", "ä", "â", "ã")
            "e" -> listOf("é", "è", "ë", "ê")
            "i" -> listOf("í", "ì", "ï", "î")
            "o" -> listOf("ó", "ò", "ö", "ô", "õ")
            "u" -> listOf("ú", "ù", "ü", "û")
            "n" -> listOf("ñ")
            "c" -> listOf("ç")
            "y" -> listOf("ý", "ÿ")
            else -> emptyList()
        }
        return if (tecla.first().isUpperCase()) variantes.map { it.uppercase(Locale.US) } else variantes
    }

    private fun actualizarValorLocal(insertado: String) {
        val sesion = sesionActiva ?: return
        val pos = sesion.cursorPos.coerceIn(0, sesion.valorActual.length)
        val nuevo = (sesion.valorActual.substring(0, pos) + insertado + sesion.valorActual.substring(pos))
            .take(sesion.longitudMaxima)
        sesionActiva = sesion.copy(
            valorActual = nuevo,
            cursorPos = (pos + insertado.length).coerceIn(0, nuevo.length)
        )
    }
}
