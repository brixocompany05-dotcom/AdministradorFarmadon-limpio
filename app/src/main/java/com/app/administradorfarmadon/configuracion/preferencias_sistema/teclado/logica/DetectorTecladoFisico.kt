package com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.logica

/**
 * Descripción pura de un dispositivo de entrada conectado al terminal.
 *
 * Desacopla la lectura física de `InputDevice` de Android para que la regla de
 * clasificación sea 100% Kotlin puro y verificable en pruebas unitarias (R5, R23).
 *
 * @property id Identificador del dispositivo asignado por el sistema.
 * @property nombre Nombre reportado por el hardware (USB / Bluetooth).
 * @property esVirtual `true` si es un teclado virtual o emulado del propio sistema.
 * @property tieneFuenteTeclado `true` si declara `InputDevice.SOURCE_KEYBOARD`.
 * @property esAlfabetico `true` si declara `InputDevice.KEYBOARD_TYPE_ALPHABETIC`.
 * @property tieneTeclasEscrituraCompleta `true` si posee teclas alfanuméricas reales (Q, W, E, A, S, D, Espacio, Borrar).
 */
data class DispositivoEntradaInfo(
    val id: Int,
    val nombre: String,
    val esVirtual: Boolean,
    val tieneFuenteTeclado: Boolean,
    val esAlfabetico: Boolean,
    val tieneTeclasEscrituraCompleta: Boolean
)

/**
 * Resultado transparente de la regla aplicada a un dispositivo de entrada conectado.
 */
enum class ClasificacionDispositivoEntrada {
    TECLADO_VIRTUAL,
    SIN_FUENTE_TECLADO,
    SIN_NOMBRE,
    BOTONERA_SISTEMA,
    LECTOR_CODIGO_BARRAS,
    TECLADO_FISICO,
    NO_CLASIFICADO
}

/**
 * Datos de un dispositivo y resultado de su clasificación para diagnóstico local.
 */
data class DispositivoEntradaDiagnostico(
    val dispositivo: DispositivoEntradaInfo,
    val clasificacion: ClasificacionDispositivoEntrada
)

/**
 * Estado inmutable de los periféricos de entrada detectados en vivo (Modelo Padre R25).
 *
 * @property tecladoFisicoConectado `true` si hay al menos un teclado físico real de escritura conectado.
 * @property nombreTecladoFisico Nombre del teclado físico principal detectado, o vacío si no hay.
 * @property escanerConectado `true` si se detectó un lector de código de barras USB/Bluetooth.
 * @property nombreEscaner Nombre del lector de código de barras detectado, o vacío si no hay.
 * @property dispositivosDiagnostico Dispositivos conectados y la regla que se aplicó a cada uno.
 */
data class EstadoHardwareTeclado(
    val tecladoFisicoConectado: Boolean = false,
    val nombreTecladoFisico: String = "",
    val escanerConectado: Boolean = false,
    val nombreEscaner: String = "",
    val dispositivosDiagnostico: List<DispositivoEntradaDiagnostico> = emptyList()
)

/**
 * Regla pura de detección y decisión para el teclado físico y periféricos de mostrador (R5, R25).
 *
 * Distingue un teclado físico real (USB o Bluetooth) de:
 * 1. Teclados virtuales internos del sistema o botones físicos de volumen/encendido.
 * 2. Pistolas lectoras de códigos de barras, que en Android suelen presentarse como
 *    teclados alfabéticos pero no permiten al cajero escribir nombres ni buscar productos.
 */
object DetectorTecladoFisico {

    /**
     * Palabras clave habituales en el nombre de hardware de lectores de código de barras
     * y dispositivos internos del sistema que no son teclados de escritura humana.
     */
    private val TOKENS_ESCANER = listOf(
        "barcode",
        "scanner",
        "reader",
        "hid pos",
        "tms hidkeyboard",
        "symbol",
        "honeywell",
        "zebra",
        "datalogic",
        "newland",
        "netum",
        "eyoyo",
        "inateck",
        "tera",
        "opticon",
        "cipherlab",
        "urovo",
        "2d ",
        "1d ",
        "ccd ",
        "laser"
    )

    private val TOKENS_SISTEMA_NO_TECLADO = listOf(
        "gpio",
        "qpnp",
        "pmic",
        "power",
        "volume",
        "headset",
        "jack",
        "avrCP",
        "mtk-kpd",
        "rk29-keypad",
        "virtual"
    )

    /**
     * Evalúa la lista de dispositivos conectados y devuelve el [EstadoHardwareTeclado] vigente.
     *
     * @param dispositivos Lista de periféricos reportados por el sistema.
     * @return Estado clasificado con el teclado físico y/o lector de barras detectados.
     */
    fun evaluar(dispositivos: List<DispositivoEntradaInfo>): EstadoHardwareTeclado {
        var nombreTeclado = ""
        var nombreEscaner = ""
        val diagnosticos = dispositivos.map { dispositivo ->
            DispositivoEntradaDiagnostico(
                dispositivo = dispositivo,
                clasificacion = clasificar(dispositivo)
            )
        }

        for ((disp, clasificacion) in diagnosticos) {
            val nombreLimpio = disp.nombre.trim()
            when (clasificacion) {
                ClasificacionDispositivoEntrada.LECTOR_CODIGO_BARRAS -> {
                if (nombreEscaner.isEmpty()) {
                    nombreEscaner = nombreLimpio
                }
                }
                ClasificacionDispositivoEntrada.TECLADO_FISICO -> {
                    if (nombreTeclado.isEmpty()) {
                        nombreTeclado = nombreLimpio
                    }
                }
                else -> Unit
            }
        }

        return EstadoHardwareTeclado(
            tecladoFisicoConectado = nombreTeclado.isNotEmpty(),
            nombreTecladoFisico = nombreTeclado,
            escanerConectado = nombreEscaner.isNotEmpty(),
            nombreEscaner = nombreEscaner,
            dispositivosDiagnostico = diagnosticos
        )
    }

    private fun clasificar(dispositivo: DispositivoEntradaInfo): ClasificacionDispositivoEntrada {
        if (dispositivo.esVirtual) return ClasificacionDispositivoEntrada.TECLADO_VIRTUAL
        if (!dispositivo.tieneFuenteTeclado) return ClasificacionDispositivoEntrada.SIN_FUENTE_TECLADO
        val nombre = dispositivo.nombre.trim()
        if (nombre.isBlank()) return ClasificacionDispositivoEntrada.SIN_NOMBRE
        if (esDispositivoBotonesSistema(nombre)) return ClasificacionDispositivoEntrada.BOTONERA_SISTEMA
        if (esLectorCodigoBarras(nombre)) return ClasificacionDispositivoEntrada.LECTOR_CODIGO_BARRAS
        if (dispositivo.esAlfabetico && dispositivo.tieneTeclasEscrituraCompleta) {
            return ClasificacionDispositivoEntrada.TECLADO_FISICO
        }
        return ClasificacionDispositivoEntrada.NO_CLASIFICADO
    }

    /**
     * Determina si un nombre de hardware corresponde a un lector de código de barras.
     */
    fun esLectorCodigoBarras(nombre: String): Boolean {
        val min = nombre.lowercase()
        return TOKENS_ESCANER.any { token -> min.contains(token) }
    }

    /**
     * Determina si el dispositivo corresponde a botoneras internas de la tablet/teléfono
     * (volumen, encendido, pines GPIO, auriculares).
     */
    fun esDispositivoBotonesSistema(nombre: String): Boolean {
        val min = nombre.lowercase()
        return TOKENS_SISTEMA_NO_TECLADO.any { token -> min.contains(token) }
    }

    /**
     * Regla (Padre canónico R25) que decide si el teclado táctil en pantalla debe
     * mantenerse oculto:
     * Por requerimiento estricto del sistema/negocio, el teclado táctil de Android está
     * permanentemente bloqueado en toda la aplicación para prevenir que se abra en pantalla.
     *
     * @param estado Estado actual del hardware de entrada detectado.
     * @return `true` siempre para bloquear el teclado en pantalla.
     */
    @Suppress("UNUSED_PARAMETER")
    fun debeOcultarTecladoEnPantalla(estado: EstadoHardwareTeclado): Boolean {
        return true
    }
}
