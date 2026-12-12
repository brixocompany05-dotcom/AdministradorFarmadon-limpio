package com.app.administradorfarmadon.sesion.logica

/**
 * REGLA ÚNICA de "a dónde entrás y con qué sedes" (R1, R18, R19, F6).
 *
 * Una sola función pura decide el destino de ingreso a partir de lo que trajo el
 * servidor. No hay defaults mudos: si el servidor no pudo confirmar el plan o la
 * lista de sedes, el ingreso NO inventa una sede; devuelve "no verificable" para
 * que la pantalla muestre la causa real y reintente (igual que el colaborador de
 * sede fija, LoginRepository.kt:266-293). El nombre del plan no decide nada.
 *
 * La fija vive en la ficha del usuario (sucursalId). El destino lo escribe el
 * dueño (fija al crear, o al reubicar/borrar sede) ANTES de que la sede muera,
 * así que al entrar solo se respeta lo que dice la ficha y la lista viva de sedes.
 */
object ResolvedorSede {

    /** Datos que el servidor entrega para decidir el ingreso. */
    data class Entrada(
        val sedeAsignadaId: String,       // ficha del usuario: sucursalId ("todas" = itinerante; vacío = sin sede)
        val esDueno: Boolean,             // sello real de dueño (no se degrada por una lectura fallida)
        val planPermiteMultiSede: Boolean,// PermisoSede.permiteMultiSede(...)
        val planLeido: Boolean,           // false = el servidor no respondió: no se decide a ciegas
        val sedesActivas: List<SedeViva>, // sedes vivas traídas del servidor
        val sedesLeidas: Boolean,         // false = el servidor no respondió: no se decide a ciegas
        val ultimaSedeNubeId: String,     // ficha del usuario: última sede operada
        val nombreUltimaSedeCerrada: String = "", // nombre de la última sede si ya no está en las activas
        val sedesInactivas: List<SedeViva> = emptyList() // existen pero están en mantenimiento
    )

    data class SedeViva(val id: String, val nombre: String, val esPrincipal: Boolean)

    /** Resultado del ingreso: un destino verificado, o la causa por la que no se entra. */
    sealed class Destino {
        /** Entrar a esta sede. `aviso` no nulo = mensaje para la persona (reubicación/última sede cerrada). */
        data class Entrar(
            val sucursalId: String,
            val sucursalNombre: String,
            val aviso: String? = null
        ) : Destino()

        /** El servidor no respondió: no se entra a ninguna sede. Se muestra la causa y se reintenta. */
        data object NoVerificable : Destino()

        /** La farmacia no tiene sedes (leído OK, lista vacía): no se configura, no se reintenta. */
        data object SinSedes : Destino()

        /**
         * La sede fija de la persona ya no existe y su ficha no fue reubicada:
         * no se la mueve a otra sede en silencio (F6/R18). El reacomodo lo
         * decide el dueño; el login se detiene con la causa real.
         *
         * El título y el mensaje viven acá (F1): el login y la sesión abierta
         * muestran este mismo texto, sin copiarlo en dos lugares.
         */
        data class SedeCerrada(val sedeId: String) : Destino() {
            val titulo: String = "Sede cerrada"
            val mensaje: String = "La sede donde operabas fue cerrada definitivamente. " +
                "Comunicate con la administración para que te asigne tu nueva sede."
        }

        /**
         * La sede fija de la persona existe pero está en mantenimiento temporal:
         * se frena con calma, sin el tono de cierre definitivo (R18). Apenas el
         * dueño la reactive, la persona vuelve a entrar con normalidad.
         *
         * El título y el mensaje viven acá (F1): el login y la sesión abierta
         * muestran este mismo texto, sin copiarlo en dos lugares.
         */
        data class SedeEnMantenimiento(val sedeId: String, val sedeNombre: String) : Destino() {
            val titulo: String = "Sede en mantenimiento temporal"
            val mensaje: String
                get() {
                    val quien = if (sedeNombre.isNotBlank()) "La sede $sedeNombre" else "Tu sede"
                    return "$quien fue puesta en mantenimiento por la administración. " +
                        "Mientras esté en pausa no se pueden realizar ventas ni movimientos aquí. " +
                        "Apenas la reactiven podrás volver a ingresar con normalidad."
                }
        }
    }

    /**
     * REGLA ÚNICA de "quién puede moverse entre sedes" (R1, F1/F5).
     *
     * La usan el login y la sesión abierta: antes cada uno la calculaba a su
     * manera (la sesión además trataba "sin código de rol" como itinerante), y
     * una cajera de sede fija sin código de rol quedaba como si pudiera elegir
     * sede. Una sola definición, sin excepciones por pantalla.
     *
     * Solo la marca explícita "todas" (o el dueño) habilita moverse entre
     * sedes. Una ficha con la sede vacía NO es itinerante: es una ficha sin
     * sede asignada y debe detenerse, nunca abrir cualquier sede (R1/F6).
     */
    fun esItinerante(sedeAsignadaId: String, esDueno: Boolean): Boolean {
        val sede = sedeAsignadaId.trim()
        return esDueno || sede == "todas"
    }

    fun resolver(entrada: Entrada): Destino {
        // Sin prueba del servidor no se decide a dónde entra la persona (F6).
        if (!entrada.planLeido || !entrada.sedesLeidas) return Destino.NoVerificable
        if (entrada.sedesActivas.isEmpty()) return Destino.SinSedes

        val sedeAsignada = entrada.sedeAsignadaId.trim()
        val esItinerante = esItinerante(sedeAsignada, entrada.esDueno)

        return if (esItinerante) resolverItinerante(entrada) else resolverSedeFija(entrada, sedeAsignada)
    }

    private fun resolverItinerante(entrada: Entrada): Destino {
        val activas = entrada.sedesActivas

        // Su última sede sigue viva: entra ahí, sin aviso (es su sitio de siempre).
        val ultima = entrada.ultimaSedeNubeId.trim()
        if (entrada.planPermiteMultiSede && ultima.isNotBlank()) {
            activas.firstOrNull { it.id == ultima }?.let { sede ->
                return Destino.Entrar(sede.id, sede.nombre)
            }
        }

        // Su última sede cerró (o nunca tuvo): entra a la principal, AVISANDO.
        val principal = activas.firstOrNull { it.esPrincipal } ?: activas.firstOrNull()
            ?: return Destino.SinSedes

        // El aviso nombra la sede cerrada con el nombre guardado en la ficha de
        // la persona; si no está, se dice "tu última sede" sin inventar un nombre.
        val nombreCerrada = entrada.nombreUltimaSedeCerrada.trim()
        val aviso = if (entrada.planPermiteMultiSede && ultima.isNotBlank()) {
            val quien = if (nombreCerrada.isNotBlank()) " $nombreCerrada " else " "
            "Tu última sede${quien}fue cerrada. Ahora estás operando en ${principal.nombre}."
        } else {
            null
        }
        return Destino.Entrar(principal.id, principal.nombre, aviso)
    }

    private fun resolverSedeFija(entrada: Entrada, sedeAsignada: String): Destino {
        // Su sede asignada sigue viva: entra ahí. Es la única sede donde opera.
        entrada.sedesActivas.firstOrNull { it.id == sedeAsignada }?.let { sede ->
            // La movieron mientras estaba desconectada: entra a su sede nueva
            // AVISANDO una sola vez (el login fija el destino como última sede,
            // así el aviso no vuelve en la próxima apertura).
            val ultima = entrada.ultimaSedeNubeId.trim()
            val aviso = if (ultima.isNotBlank() && ultima != sede.id) {
                "Tu sede asignada cambió a ${sede.nombre}: a partir de ahora operás en esa sede."
            } else {
                null
            }
            return Destino.Entrar(sede.id, sede.nombre, aviso)
        }

        // Su sede existe pero está en mantenimiento: se frena con calma, sin
        // el tono de cierre definitivo. Es una pausa, no un despido (R18).
        entrada.sedesInactivas.firstOrNull { it.id == sedeAsignada }?.let { sede ->
            return Destino.SedeEnMantenimiento(sede.id, sede.nombre)
        }

        // Su sede fue cerrada: NO se la reubica en silencio a otra sede (F6/R18).
        // Se detiene con la causa real; el reacomodo lo decide el dueño, no el login.
        return Destino.SedeCerrada(sedeAsignada)
    }
}
