package com.app.administradorfarmadon.configuracion.sucursales.logica

import com.app.administradorfarmadon.configuracion.sucursales.datos.ManejoPersonalEliminacion
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.sucursales.datos.siguienteCodigoSede

object SucursalValidador {

    /**
     * Sugiere el código de la sede nueva desde la lista en pantalla.
     *
     * Delega en la regla única [siguienteCodigoSede] (la misma que usa el
     * servidor), para que cliente y servidor nunca sugieran códigos distintos.
     */
    fun sugerirSiguienteCodigo(sucursales: List<Sucursal>): String {
        return siguienteCodigoSede(sucursales.map { it.codigoInterno })
    }

    fun validarFormulario(state: SucursalesUiState): Map<String, String> {
        val errores = mutableMapOf<String, String>()

        val nombreTrim = state.formNombre.trim()
        val direccionTrim = state.formDireccion.trim()
        val telefonoTrim = state.formTelefono.trim()
        val responsableTrim = state.formResponsable.trim()
        val idAguardar = if (state.esModoCreacion) "" else (state.sucursalSeleccionada?.id ?: "")

        if (nombreTrim.isBlank()) {
            errores["nombre"] = "El nombre de la sucursal es obligatorio"
        } else if (nombreTrim.length < 3) {
            errores["nombre"] = "El nombre debe tener al menos 3 caracteres"
        } else if (state.sucursales.any { it.nombre.trim().equals(nombreTrim, ignoreCase = true) && it.id != idAguardar }) {
            errores["nombre"] = "Ya tienes una sede registrada con este nombre"
        }

        if (direccionTrim.isBlank()) {
            errores["direccion"] = "La ubicación del local es obligatoria. Ubica la sede en el mapa."
        } else if (direccionTrim.length < 5) {
            errores["direccion"] = "La ubicación del local debe ser una dirección o referencia válida."
        } else if (state.sucursales.any { it.direccion.trim().equals(direccionTrim, ignoreCase = true) && it.id != idAguardar }) {
            errores["direccion"] = "Ya tienes una sede registrada en esta misma dirección"
        }

        if (state.formLatitud == null || state.formLongitud == null) {
            errores["direccion"] = "La ubicación del local en el mapa es obligatoria para guardar la sucursal."
        }

        val digitosTelefono = telefonoTrim.filter { it.isDigit() }
        if (telefonoTrim.isBlank()) {
            errores["telefono"] = "El teléfono de contacto de la sede es obligatorio"
        } else if (digitosTelefono.length < 7) {
            errores["telefono"] = "Ingresa un número de contacto válido (mínimo 7 dígitos)"
        }

        if (responsableTrim.isBlank()) {
            errores["responsable"] = "El nombre del responsable o encargado es obligatorio"
        }

        if (state.esModoCreacion && state.formPagosSeleccionados.isEmpty()) {
            errores["pagos"] = "Elige al menos un método de pago para esta sede"
        }

        return errores
    }

    /**
     * Claves de error que pertenecen a cada paso del asistente de creación.
     *
     * Único mapa paso→campos: el avance y el regreso automático lo usan para
     * saber qué validar y dónde llevar a la persona cuando algo falla.
     *
     * @param paso Número de paso (1 = Datos, 2 = Mapa, 3 = Pagos).
     */
    fun clavesDelPaso(paso: Int): Set<String> = when (paso) {
        1 -> setOf("nombre", "telefono", "responsable")
        2 -> setOf("direccion")
        else -> setOf("pagos")
    }

    /**
     * Valida solo el paso indicado del asistente, reutilizando [validarFormulario]
     * (única fuente de reglas) y quedándose con los errores de ese paso.
     *
     * @return Errores del paso, vacío si el paso está listo para avanzar.
     */
    fun validarPaso(state: SucursalesUiState, paso: Int): Map<String, String> {
        val claves = clavesDelPaso(paso)
        return validarFormulario(state).filterKeys { it in claves }
    }

    /**
     * Paso al que pertenece el primer error en el orden del asistente (1→2→3).
     *
     * Si al guardar falla un dato de un paso anterior, la persona regresa
     * automáticamente a este paso para ver el aviso justo en el campo.
     */
    fun pasoDelPrimerError(errores: Map<String, String>): Int {
        return when {
            errores.keys.any { it in clavesDelPaso(1) } -> 1
            errores.keys.any { it in clavesDelPaso(2) } -> 2
            else -> 3
        }
    }

    /**
     * Traduce un fallo técnico al mensaje que ve la persona y lo clasifica
     * (R28). Una sola puerta: todo el módulo razona sobre el mismo [ErrorGuardado].
     *
     * Solo internet caída, sesión cerrada o vencida y permiso denegado llegan
     * como error operativo, cada uno con su salida real. Las reglas del
     * negocio (nombre repetido, límite del plan) no son fallos: son avisos
     * con su propia salida. Cualquier otra causa se declara como defecto del
     * sistema: se registra en el log y no se esconde detrás de un reintento.
     *
     * @param e Excepción real del guardado.
     * @return Causa ya traducida para la pantalla.
     */
    fun traducirErrorGuardado(e: Exception): ErrorGuardado {
        val crudo = e.message.orEmpty()
        val normal = crudo.lowercase()

        if (MARCAS_SIN_CONEXION.any { normal.contains(it) }) {
            return ErrorGuardado(
                mensaje = "No hay conexión con la nube. Revisa la internet de la tablet y guarda de nuevo: lo que escribiste sigue aquí.",
                tipo = TipoErrorGuardado.SIN_CONEXION
            )
        }
        if (MARCAS_SESION.any { normal.contains(it) }) {
            return ErrorGuardado(
                mensaje = "Tu sesión se cerró o venció. Vuelve a iniciar sesión y guarda de nuevo: lo que escribiste sigue aquí.",
                tipo = TipoErrorGuardado.SESION
            )
        }
        if (MARCAS_PERMISO.any { normal.contains(it) }) {
            return ErrorGuardado(
                mensaje = "Tu usuario no tiene permiso para guardar esta sede. Pídele al dueño de la farmacia que te habilite el acceso.",
                tipo = TipoErrorGuardado.PERMISO
            )
        }

        return when {
            crudo.contains("LIMITE_ALCANZADO") -> ErrorGuardado(
                mensaje = "Has alcanzado el límite de sedes permitido por tu plan.",
                tipo = TipoErrorGuardado.REGLA_NEGOCIO
            )
            crudo.contains("NOMBRE_DUPLICADO") -> ErrorGuardado(
                mensaje = "Ya tienes una sede registrada con este nombre.",
                tipo = TipoErrorGuardado.REGLA_NEGOCIO
            )
            crudo.contains("DIRECCION_DUPLICADA") -> ErrorGuardado(
                mensaje = "Ya tienes una sede registrada en esta misma dirección.",
                tipo = TipoErrorGuardado.REGLA_NEGOCIO
            )
            crudo.contains("No se encontró") -> ErrorGuardado(
                mensaje = "No se encontró el registro de la farmacia.",
                tipo = TipoErrorGuardado.DEFECTO
            )
            else -> ErrorGuardado(
                mensaje = "No se pudo guardar la sede. Lo que escribiste sigue aquí y quedó registrado el detalle técnico para corregirlo.",
                tipo = TipoErrorGuardado.DEFECTO
            )
        }
    }

    /** Marcas de red caída o sin respuesta. */
    private val MARCAS_SIN_CONEXION = listOf(
        "unavailable", "deadline exceeded", "timeout", "timed out",
        "failed to connect", "connection", "network", "econnreset", "getaddrinfo", "host lookup"
    )

    /** Marcas de sesión cerrada, vencida o revocada. */
    private val MARCAS_SESION = listOf(
        "unauthenticated", "credential", "expired", "revoked",
        "invalid token", "token has expired", "session"
    )

    /** Marcas de permiso denegado. */
    private val MARCAS_PERMISO = listOf(
        "permission_denied", "permission denied", "not authorized", "forbidden"
    )

    fun construirManejoPersonal(state: SucursalesUiState): ManejoPersonalEliminacion {
        return when {
            state.colaboradoresAsignados.isEmpty() || state.opcionMacroEliminarPersonal == "SIN_PERSONAL" -> {
                ManejoPersonalEliminacion.ReubicarTodos("todas", "Todas las Sedes (Itinerante)")
            }
            state.opcionMacroEliminarPersonal == "ELIMINAR_TODOS" -> {
                ManejoPersonalEliminacion.EliminarTodos
            }
            state.subOpcionReubicar == "INDIVIDUAL" -> {
                val mapaNombres = state.mapaDestinoIndividual.mapValues { entry ->
                    val sucId = entry.value
                    val sucNombre = state.sucursales.find { it.id == sucId }?.nombre ?: "Sede Principal"
                    Pair(sucId, sucNombre)
                }
                ManejoPersonalEliminacion.ReubicarIndividual(mapaNombres)
            }
            else -> {
                val destId = state.sedeDestinoTodosId.ifBlank { "principal" }
                val destNombre = state.sucursales.find { it.id == destId }?.nombre ?: "Sede Principal"
                ManejoPersonalEliminacion.ReubicarTodos(destId, destNombre)
            }
        }
    }

    /**
     * Sedes destino que la transacción de borrado debe verificar frescas.
     *
     * Regla para decidir QUÉ validar (el CÓMO vive en la transacción, que
     * re-lee cada sede y exige que exista y siga operativa):
     * - Baja total: no hay destinos.
     * - "todas" (itinerante) y blancos: no son documentos, se excluyen.
     * - Individual sin destino para alguien: cae a "principal", igual que
     *   el respaldo que aplica el borrado al escribir.
     *
     * @param manejo decisión del dueño sobre el personal.
     * @param idsPersonalAfectado fichas que se van a mover.
     */
    /**
     * Confirmación final del borrado para el dueño (R14, R18).
     *
     * Cuando el diálogo termina, no alcanza con cerrar en silencio: la persona
     * debe leer qué se hizo (sede eliminada + qué pasó con el personal). El
     * texto nace acá (F1): un solo lugar, puro y con prueba.
     *
     * @param nombreSede nombre de la sede eliminada.
     * @param manejo decisión aplicada sobre el personal.
     * @param cantidadPersonal cuántos colaboradores estaban asignados.
     */
    fun mensajeExitoEliminacion(
        nombreSede: String,
        manejo: ManejoPersonalEliminacion,
        cantidadPersonal: Int
    ): String {
        val sede = "«${nombreSede.ifBlank { "Sede" }}» eliminada."
        if (cantidadPersonal <= 0) return sede
        val quienes = if (cantidadPersonal == 1) "1 colaborador" else "$cantidadPersonal colaboradores"
        return when (manejo) {
            is ManejoPersonalEliminacion.EliminarTodos ->
                if (cantidadPersonal == 1) "$sede $quienes dado de baja."
                else "$sede $quienes dados de baja."
            is ManejoPersonalEliminacion.ReubicarTodos -> {
                val destino = manejo.nuevaSucursalNombre.ifBlank { "su nueva sede" }
                if (manejo.nuevaSucursalId.trim() == "todas") "$sede $quienes pasaron a itinerantes."
                else "$sede $quienes reubicados en $destino."
            }
            is ManejoPersonalEliminacion.ReubicarIndividual ->
                "$sede $quienes reubicados en sus nuevas sedes."
        }
    }

    fun idsSedeDestino(
        manejo: ManejoPersonalEliminacion,
        idsPersonalAfectado: List<String>
    ): Set<String> = when (manejo) {
        is ManejoPersonalEliminacion.EliminarTodos -> emptySet()
        is ManejoPersonalEliminacion.ReubicarTodos -> {
            val id = manejo.nuevaSucursalId.trim()
            if (id.isBlank() || id == "todas") emptySet() else setOf(id)
        }
        is ManejoPersonalEliminacion.ReubicarIndividual -> {
            idsPersonalAfectado.map { id -> manejo.destinos[id]?.first?.trim() ?: "principal" }
                .filter { it.isNotBlank() && it != "todas" }
                .toSet()
        }
    }
}
