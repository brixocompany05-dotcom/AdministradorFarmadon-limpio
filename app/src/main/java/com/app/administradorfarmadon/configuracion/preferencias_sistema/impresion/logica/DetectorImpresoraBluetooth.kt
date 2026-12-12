package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica


/**
 * Información pura de un dispositivo Bluetooth vinculado o detectado por el sistema.
 *
 * Desacopla las clases de Android (`BluetoothDevice`, `BluetoothClass`) para que la
 * detección de impresoras térmicas y la evaluación del estado de conexión sean 100%
 * Kotlin puro y verificables mediante pruebas unitarias (R5, R23, R25).
 *
 * @property nombre Nombre reportado por el dispositivo Bluetooth.
 * @property mac Dirección física MAC en mayúsculas.
 * @property majorDeviceClass Clase mayor Bluetooth (`BluetoothClass.Device.Major`), o -1 si se desconoce.
 * @property vinculado `true` si el equipo está emparejado (`BOND_BONDED`) en la tablet.
 */
data class CandidatoImpresoraBt(
    val nombre: String,
    val mac: String,
    val majorDeviceClass: Int = -1,
    val vinculado: Boolean = true
)

/**
 * Estados reales y honestos de la conexión de impresora en la terminal (R3, R18, R25).
 *
 * Sin estados falsos ni parpadeos ("cero semáforo"): cada estado responde a un hecho
 * verificado del sistema Bluetooth o de la última comunicación real con la impresora.
 */
enum class EstadoConexionImpresora {
    /** Hay una impresora asignada, vinculada en Android, con Bluetooth encendido y sin fallos activos. */
    CONECTADA,

    /** La impresora asignada no respondió al imprimir/comprobar (apagada, sin batería o fuera de alcance). */
    CONEXION_PERDIDA,

    /** El Bluetooth de la tablet fue apagado; la impresora sigue guardada esperando que se encienda. */
    BLUETOOTH_APAGADO,

    /** La impresora estaba asignada pero fue eliminada/desvinculada en los ajustes Bluetooth de la tablet. */
    DESVINCULADA,

    /** Falta conceder el permiso de Bluetooth en Android para comunicarse con la impresora. */
    SIN_PERMISO_BLUETOOTH,

    /** Esta terminal aún no tiene ninguna impresora Bluetooth vinculada ni detectada. */
    SIN_IMPRESORA
}

/**
 * Estado inmutable Padre (SSOT R25) de la impresora Bluetooth de esta terminal.
 *
 * Todas las pantallas de la app (Punto de Venta, Ventas del Día, Inventario y Preferencias
 * de la Terminal) leen este único contrato en vivo desde `ImpresionPrefs.estadoFlow`.
 */
data class EstadoImpresoraTerminal(
    val nombre: String = "",
    val mac: String = "",
    val anchoPapelMm: Int = 80,
    val impresionAutomatica: Boolean = false,
    val estadoConexion: EstadoConexionImpresora = EstadoConexionImpresora.SIN_IMPRESORA,
    val detalleEstado: String = "Conecta o empareja una impresora Bluetooth para imprimir tickets y etiquetas."
) {
    /** `true` si la terminal tiene una impresora identificada (conectada o pendiente de reconexión). */
    val tieneImpresoraAsignada: Boolean
        get() = mac.isNotBlank()

    /** `true` cuando la impresora está vinculada, con Bluetooth activo y sin pérdida de conexión. */
    val estaConectada: Boolean
        get() = estadoConexion == EstadoConexionImpresora.CONECTADA

    /** `true` cuando había impresora asignada pero la conexión se interrumpió por cualquier causa. */
    val tieneProblemaConexion: Boolean
        get() = estadoConexion == EstadoConexionImpresora.CONEXION_PERDIDA ||
            estadoConexion == EstadoConexionImpresora.BLUETOOTH_APAGADO ||
            estadoConexion == EstadoConexionImpresora.DESVINCULADA ||
            estadoConexion == EstadoConexionImpresora.SIN_PERMISO_BLUETOOTH
}

/**
 * Resultado puro de evaluar el hardware Bluetooth frente a la configuración local de la caja.
 *
 * Si [impresoraAutoAdoptada] no es nulo, indica que el sistema detectó automáticamente una
 * impresora Bluetooth conectada/vinculada y debe fijarla como la impresora de la terminal.
 */
data class DecisionEstadoImpresora(
    val estado: EstadoImpresoraTerminal,
    val impresoraAutoAdoptada: CandidatoImpresoraBt? = null
)

/**
 * Regla pura de negocio y hardware (Padre canónico R25) para:
 * 1. Identificar si un dispositivo Bluetooth es una impresora térmica real (descartando
 *    audífonos, parlantes, teléfonos, teclados y pistolas lectoras de barras).
 * 2. Adoptar automáticamente la impresora Bluetooth cuando se conecta a la tablet.
 * 3. Determinar con honestidad si la conexión está activa o si se perdió, sin parpadeos.
 */
object DetectorImpresoraBluetooth {

    /** `BluetoothClass.Device.Major.IMAGING` (0x0600) — clase oficial de impresoras Bluetooth. */
    const val BT_MAJOR_IMAGING = 0x0600
    const val BT_MAJOR_COMPUTER = 0x0100
    const val BT_MAJOR_PHONE = 0x0200
    const val BT_MAJOR_AUDIO_VIDEO = 0x0400
    const val BT_MAJOR_PERIPHERAL = 0x0500
    const val BT_MAJOR_WEARABLE = 0x0700
    const val BT_MAJOR_TOY = 0x0800
    const val BT_MAJOR_HEALTH = 0x0900
    const val BT_MAJOR_UNCATEGORIZED = 0x1F00

    /**
     * Nombres que en Bluetooth suelen ser lectores de código de barras, no
     * impresoras. Se revisan antes de [TOKENS_IMPRESORA] porque algunas marcas
     * (Zebra, Honeywell) fabrican ambos tipos de equipo.
     */
    private val TOKENS_LECTOR_CODIGO_BARRAS = listOf(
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

    private val TOKENS_IMPRESORA = listOf(
        "printer",
        "impresora",
        "thermal",
        "termica",
        "pos-",
        "pos ",
        "pos58",
        "pos80",
        "mpt-",
        "mpt ",
        "rpp",
        "mtp-",
        "mtp ",
        "xp-",
        "xprinter",
        "bixolon",
        "epson",
        "tm-p",
        "tm-t",
        "tm-m",
        "star ",
        "rongta",
        "goojprt",
        "hoin",
        "milestone",
        "blueprint",
        "innerprinter",
        "58mm",
        "80mm",
        "spp-r",
        "zjiang",
        "zj-",
        "gprinter",
        "gp-",
        "munbyn",
        "phomemo",
        "niimbot",
        "bluetooth printer",
        "bt-spp",
        "pt-2",
        "hprt",
        "sewoo",
        "citizen",
        "zebra",
        "tsc ",
        "tsc-",
        "sprt",
        "custom ",
        "datecs",
        "4barcode",
        "qr380",
        "deli",
        "netum",
        "nyear"
    )

    private val TOKENS_NO_IMPRESORA = listOf(
        "keyboard",
        "teclado",
        "mouse",
        "raton",
        "headset",
        "headphone",
        "earbud",
        "airpods",
        "buds",
        "speaker",
        "parlante",
        "audio",
        "car ",
        "handsfree",
        "watch",
        "band",
        "phone",
        "galaxy",
        "iphone",
        "redmi",
        "xiaomi",
        "ipad",
        "tablet",
        "tv",
        "bravia",
        "webos",
        "chromecast",
        "firestick"
    )

    /**
     * Determina si un dispositivo Bluetooth corresponde a una impresora térmica.
     *
     * Descarta explícitamente equipos de audio, teléfonos, computadoras, teclados y
     * lectores de códigos de barras para no tomar jamás un periférico equivocado.
     */
    fun esImpresoraTermica(candidato: CandidatoImpresoraBt): Boolean {
        val nombreLimpio = candidato.nombre.trim()
        if (nombreLimpio.isBlank() || nombreLimpio.equals(candidato.mac.trim(), ignoreCase = true)) {
            return false
        }

        val min = nombreLimpio.lowercase()
        if (TOKENS_LECTOR_CODIGO_BARRAS.any { min.contains(it) }) return false
        if (TOKENS_NO_IMPRESORA.any { min.contains(it) }) return false

        when (candidato.majorDeviceClass) {
            BT_MAJOR_AUDIO_VIDEO,
            BT_MAJOR_PHONE,
            BT_MAJOR_COMPUTER,
            BT_MAJOR_WEARABLE,
            BT_MAJOR_TOY,
            BT_MAJOR_HEALTH,
            BT_MAJOR_PERIPHERAL -> return false
        }

        if (candidato.majorDeviceClass == BT_MAJOR_IMAGING) return true
        return TOKENS_IMPRESORA.any { token -> min.contains(token) }
    }

    /**
     * Filtro canónico para el buscador manual de Configuración ("Buscar impresora").
     *
     * Garantiza que en la búsqueda solo aparezcan impresoras térmicas o dispositivos SPP
     * compatibles con nombre real, descartando televisores, teléfonos, audífonos, parlantes,
     * teclados, lectores de barras y señales BLE anónimas sin nombre.
     */
    fun esCandidatoMostrableEnBusqueda(candidato: CandidatoImpresoraBt): Boolean {
        val nombreLimpio = candidato.nombre.trim()
        if (nombreLimpio.isBlank() || nombreLimpio.equals(candidato.mac.trim(), ignoreCase = true)) {
            return false
        }
        if (esImpresoraTermica(candidato)) return true

        val min = nombreLimpio.lowercase()
        if (TOKENS_LECTOR_CODIGO_BARRAS.any { min.contains(it) }) return false
        if (TOKENS_NO_IMPRESORA.any { min.contains(it) }) return false

        return when (candidato.majorDeviceClass) {
            BT_MAJOR_AUDIO_VIDEO,
            BT_MAJOR_PHONE,
            BT_MAJOR_COMPUTER,
            BT_MAJOR_WEARABLE,
            BT_MAJOR_TOY,
            BT_MAJOR_HEALTH,
            BT_MAJOR_PERIPHERAL -> false
            else -> true
        }
    }

    /**
     * Evalúa el estado real de la impresora de la terminal sin estados falsos ni parpadeos.
     *
     * Reglas de auto-detección y exclusividad:
     * 1. Si Android acaba de reportar conexión activa (`candidatoRecienConectado`) con una
     *    impresora térmica real y esta caja no tenía impresora asignada —o la anterior ya fue
     *    desvinculada de la tablet—, la adopta automáticamente como única impresora de la caja.
     * 2. Si la caja no tiene impresora asignada (o la que tenía fue desvinculada en Ajustes) y
     *    en el Bluetooth de la tablet hay exactamente 1 impresora térmica vinculada, la adopta
     *    automáticamente sin obligar al usuario a buscarla a mano.
     * 3. Si la impresora asignada falló al imprimir o comprobar (`macConFalloReciente == mac`),
     *    el estado pasa a [EstadoConexionImpresora.CONEXION_PERDIDA] con la causa clara y se
     *    mantiene así hasta que la impresora vuelva a conectarse o responder.
     */
    fun evaluarEstadoTerminal(
        macGuardada: String,
        nombreGuardado: String,
        anchoPapelMm: Int,
        impresionAutomatica: Boolean,
        bluetoothDisponible: Boolean,
        bluetoothEncendido: Boolean,
        permisoConcedido: Boolean,
        vinculados: List<CandidatoImpresoraBt>,
        candidatoRecienConectado: CandidatoImpresoraBt? = null,
        macConFalloReciente: String? = null,
        motivoFalloReciente: String = ""
    ): DecisionEstadoImpresora {
        val anchoLimpio = if (anchoPapelMm == 58) 58 else 80
        val macActual = macGuardada.trim().uppercase()
        val nombreActual = nombreGuardado.trim()

        if (!bluetoothDisponible) {
            return DecisionEstadoImpresora(
                estado = EstadoImpresoraTerminal(
                    nombre = nombreActual,
                    mac = macActual,
                    anchoPapelMm = anchoLimpio,
                    impresionAutomatica = impresionAutomatica,
                    estadoConexion = if (macActual.isNotBlank()) {
                        EstadoConexionImpresora.CONEXION_PERDIDA
                    } else {
                        EstadoConexionImpresora.SIN_IMPRESORA
                    },
                    detalleEstado = "Este dispositivo no cuenta con Bluetooth para conectar impresoras."
                )
            )
        }

        if (!permisoConcedido) {
            return DecisionEstadoImpresora(
                estado = EstadoImpresoraTerminal(
                    nombre = nombreActual,
                    mac = macActual,
                    anchoPapelMm = anchoLimpio,
                    impresionAutomatica = impresionAutomatica,
                    estadoConexion = if (macActual.isNotBlank()) {
                        EstadoConexionImpresora.SIN_PERMISO_BLUETOOTH
                    } else {
                        EstadoConexionImpresora.SIN_IMPRESORA
                    },
                    detalleEstado = if (macActual.isNotBlank()) {
                        "Falta el permiso de Bluetooth para conectar con ${nombreActual.ifBlank { "tu impresora" }}."
                    } else {
                        "Concede el permiso de Bluetooth para detectar tu impresora automáticamente."
                    }
                )
            )
        }

        if (!bluetoothEncendido) {
            return DecisionEstadoImpresora(
                estado = EstadoImpresoraTerminal(
                    nombre = nombreActual,
                    mac = macActual,
                    anchoPapelMm = anchoLimpio,
                    impresionAutomatica = impresionAutomatica,
                    estadoConexion = if (macActual.isNotBlank()) {
                        EstadoConexionImpresora.BLUETOOTH_APAGADO
                    } else {
                        EstadoConexionImpresora.SIN_IMPRESORA
                    },
                    detalleEstado = if (macActual.isNotBlank()) {
                        "Se perdió la conexión con ${nombreActual.ifBlank { "la impresora" }} porque el Bluetooth de la tablet está apagado."
                    } else {
                        "El Bluetooth está apagado. Enciéndelo para detectar tu impresora."
                    }
                )
            )
        }

        // Con Bluetooth encendido y permisos listos, verificamos auto-adopción si no hay impresora
        // asignada o si la anterior fue desvinculada del Bluetooth de la tablet.
        val sigueVinculadaLaGuardada = macActual.isNotBlank() &&
            vinculados.any { it.mac.equals(macActual, ignoreCase = true) }

        val impresorasVinculadas = vinculados.filter { esImpresoraTermica(it) }

        val autoAdoptada: CandidatoImpresoraBt? = when {
            sigueVinculadaLaGuardada -> null
            candidatoRecienConectado != null && esImpresoraTermica(candidatoRecienConectado) ->
                candidatoRecienConectado.copy(mac = candidatoRecienConectado.mac.trim().uppercase())
            impresorasVinculadas.size == 1 ->
                impresorasVinculadas.first().copy(mac = impresorasVinculadas.first().mac.trim().uppercase())
            else -> null
        }

        val macEfectiva = autoAdoptada?.mac ?: macActual
        val nombreEfectivo = (autoAdoptada?.nombre ?: nombreActual).ifBlank {
            vinculados.firstOrNull { it.mac.equals(macEfectiva, ignoreCase = true) }?.nombre.orEmpty()
        }

        if (macEfectiva.isBlank()) {
            return DecisionEstadoImpresora(
                estado = EstadoImpresoraTerminal(
                    nombre = "",
                    mac = "",
                    anchoPapelMm = anchoLimpio,
                    impresionAutomatica = impresionAutomatica,
                    estadoConexion = EstadoConexionImpresora.SIN_IMPRESORA,
                    detalleEstado = if (impresorasVinculadas.size > 1) {
                        "Hay ${impresorasVinculadas.size} impresoras Bluetooth vinculadas. Elige cuál corresponde a esta caja."
                    } else {
                        "Sin impresora conectada. Al encender y vincular tu impresora Bluetooth se detectará automáticamente."
                    }
                )
            )
        }

        val estaEnVinculados = autoAdoptada != null ||
            vinculados.any { it.mac.equals(macEfectiva, ignoreCase = true) }

        if (!estaEnVinculados) {
            val etiquetaNombre = nombreEfectivo.ifBlank { "Impresora $macEfectiva" }
            return DecisionEstadoImpresora(
                estado = EstadoImpresoraTerminal(
                    nombre = etiquetaNombre,
                    mac = macEfectiva,
                    anchoPapelMm = anchoLimpio,
                    impresionAutomatica = impresionAutomatica,
                    estadoConexion = EstadoConexionImpresora.DESVINCULADA,
                    detalleEstado = "Se perdió la conexión con $etiquetaNombre porque fue desvinculada del Bluetooth de la tablet."
                )
            )
        }

        val etiquetaNombre = nombreEfectivo.ifBlank { "Impresora $macEfectiva" }
        val tieneFalloActivo = !macConFalloReciente.isNullOrBlank() &&
            macConFalloReciente.equals(macEfectiva, ignoreCase = true)

        if (tieneFalloActivo) {
            val detalle = motivoFalloReciente.ifBlank {
                "Se perdió la conexión con $etiquetaNombre. Revisa que esté encendida, con papel y cerca de la caja."
            }
            return DecisionEstadoImpresora(
                estado = EstadoImpresoraTerminal(
                    nombre = etiquetaNombre,
                    mac = macEfectiva,
                    anchoPapelMm = anchoLimpio,
                    impresionAutomatica = impresionAutomatica,
                    estadoConexion = EstadoConexionImpresora.CONEXION_PERDIDA,
                    detalleEstado = detalle
                ),
                impresoraAutoAdoptada = autoAdoptada
            )
        }

        return DecisionEstadoImpresora(
            estado = EstadoImpresoraTerminal(
                nombre = etiquetaNombre,
                mac = macEfectiva,
                anchoPapelMm = anchoLimpio,
                impresionAutomatica = impresionAutomatica,
                estadoConexion = EstadoConexionImpresora.CONECTADA,
                detalleEstado = "Toda impresión de tickets y etiquetas sale por $etiquetaNombre."
            ),
            impresoraAutoAdoptada = autoAdoptada
        )
    }
}
