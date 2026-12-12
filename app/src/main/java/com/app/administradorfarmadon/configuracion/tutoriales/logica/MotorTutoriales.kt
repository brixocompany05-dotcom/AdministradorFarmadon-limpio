package com.app.administradorfarmadon.configuracion.tutoriales.logica

import com.app.administradorfarmadon.configuracion.tutoriales.modelo.ClaveEstadoTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.EstadoOperativoFarmacia
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.EstadoVivoTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.PermisoTutorialRequerido
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.PermisosUsuarioTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.ResumenPuestaEnMarcha
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.TutorialDefinicion
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.TutorialResuelto
import com.app.administradorfarmadon.modulos.domain.ModuloResuelto
import com.app.administradorfarmadon.navegacion.sidebar.modelo.familiaDeModulo

/**
 * Motor puro del Centro de Tutoriales (R5 · R7 · R18 · R31).
 *
 * Responsabilidades:
 * 1. Mostrar SOLO los tutoriales cuyos módulos estén incluidos en el plan real de la farmacia.
 * 2. Respetar los permisos del usuario activo para no mostrarle tareas administrativas bloqueadas
 *    ni prometerle acciones que no puede ejecutar.
 * 3. Conectar cada tutorial de configuración con su estado real en vivo (sin datos falsos).
 * 4. Derivar el resumen de progreso de puesta en marcha (SSOT).
 */
object MotorTutoriales {

    /**
     * Resuelve los tutoriales visibles para el plan contratado y permisos del usuario.
     *
     * @param catalogoBase Lista canónica de tutoriales disponibles.
     * @param modulosDelPlan Herramientas ya filtradas por plan y featureOverrides (de la farmacia).
     * @param modulosVisiblesUsuario Herramientas visibles para esta persona tras aplicar sus permisos.
     * @param permisos Permisos granulares de sesión de la persona.
     * @param estadoOperativo Snapshot en vivo del estado de configuración y operación.
     */
    fun resolver(
        catalogoBase: List<TutorialDefinicion>,
        modulosDelPlan: List<ModuloResuelto>,
        modulosVisiblesUsuario: List<ModuloResuelto>,
        permisos: PermisosUsuarioTutorial,
        estadoOperativo: EstadoOperativoFarmacia
    ): List<TutorialResuelto> {
        val familiasPlan = modulosDelPlan.map { familiaDeModulo(it.modulo) }.toSet()
        val familiasUsuario = if (permisos.esDueno) {
            familiasPlan
        } else {
            modulosVisiblesUsuario.map { familiaDeModulo(it.modulo) }.toSet()
        }
        val incluyeFacturacion = "facturacion" in familiasPlan

        return catalogoBase.mapNotNull { def ->
            val cumplePlan = def.familiasPlanRequeridas.isEmpty() ||
                def.familiasPlanRequeridas.any { it in familiasPlan }
            if (!cumplePlan) return@mapNotNull null

            val cumpleModuloUsuario = def.familiasPlanRequeridas.isEmpty() ||
                def.familiasPlanRequeridas.any { it in familiasUsuario }
            if (!cumpleModuloUsuario) return@mapNotNull null

            val tienePermiso = tienePermiso(permisos, def.permisoRequerido)
            if (def.ocultarSiSinPermiso && !tienePermiso) return@mapNotNull null

            val estadoVivo = def.claveEstadoVivo?.let { clave ->
                evaluarEstadoVivo(
                    clave = clave,
                    estado = estadoOperativo,
                    incluyeFacturacion = incluyeFacturacion
                )
            }

            TutorialResuelto(
                definicion = def,
                estadoVivo = estadoVivo,
                accionDisponible = tienePermiso
            )
        }
    }

    /**
     * Evalúa si la persona tiene el permiso requerido para la acción del tutorial.
     */
    fun tienePermiso(
        permisos: PermisosUsuarioTutorial,
        requerido: PermisoTutorialRequerido
    ): Boolean {
        if (permisos.esDueno) return true
        return when (requerido) {
            PermisoTutorialRequerido.NINGUNO -> true
            PermisoTutorialRequerido.CONFIGURAR_POS -> permisos.configurarPos
            PermisoTutorialRequerido.CONFIGURAR_PAGOS -> permisos.configurarPagos
            PermisoTutorialRequerido.CONFIGURAR_FACTURACION -> permisos.configurarFacturacion
            PermisoTutorialRequerido.GESTIONAR_PERSONAL -> permisos.gestionarPersonal
            PermisoTutorialRequerido.GESTIONAR_SEDES -> permisos.gestionarSedes
            PermisoTutorialRequerido.OPERAR_DINERO -> permisos.operarDinero
        }
    }

    /**
     * Traduce la clave técnica al estado real y legible de la farmacia/sede.
     */
    fun evaluarEstadoVivo(
        clave: ClaveEstadoTutorial,
        estado: EstadoOperativoFarmacia,
        incluyeFacturacion: Boolean
    ): EstadoVivoTutorial {
        return when (clave) {
            ClaveEstadoTutorial.POS_LISTO -> {
                val faltas = buildList {
                    if (estado.metodosPagoActivosCount <= 0) add("activar al menos un método de pago")
                    if (incluyeFacturacion && !estado.emisorCompleto) add("completar Emisor APISUNAT")
                    if (estado.cajaPendienteCierreAnterior) {
                        add("cerrar el turno de caja pendiente")
                    } else if (!estado.cajaAbiertaHoy) {
                        add("abrir turno de caja")
                    }
                }
                if (faltas.isEmpty()) {
                    EstadoVivoTutorial(
                        completado = true,
                        etiquetaBadge = "Listo para cobrar",
                        detalleEstado = "Métodos de pago, caja abierta y reglas listos en ${estado.nombreSede.ifBlank { "esta sede" }}."
                    )
                } else {
                    EstadoVivoTutorial(
                        completado = false,
                        etiquetaBadge = "Falta ${faltas.size}",
                        detalleEstado = "Para cobrar te falta: ${faltas.joinToString(", ")}."
                    )
                }
            }

            ClaveEstadoTutorial.METODOS_PAGO_LISTOS -> {
                if (estado.metodosPagoActivosCount > 0) {
                    EstadoVivoTutorial(
                        completado = true,
                        etiquetaBadge = "${estado.metodosPagoActivosCount} activo(s)",
                        detalleEstado = "Tu sede ya tiene ${estado.metodosPagoActivosCount} método(s) listo(s) para mostrador."
                    )
                } else {
                    EstadoVivoTutorial(
                        completado = false,
                        etiquetaBadge = "Sin métodos",
                        detalleEstado = "Activa al menos Efectivo para empezar a cobrar."
                    )
                }
            }

            ClaveEstadoTutorial.EMISOR_APISUNAT_LISTO -> {
                if (estado.emisorCompleto) {
                    EstadoVivoTutorial(
                        completado = true,
                        etiquetaBadge = "Verificado",
                        detalleEstado = "RUC y conexión APISUNAT verificados correctamente."
                    )
                } else {
                    val faltantes = if (estado.emisorFaltantes.isNotEmpty()) {
                        estado.emisorFaltantes.take(3).joinToString(", ")
                    } else {
                        "RUC, Persona ID y Token APISUNAT"
                    }
                    EstadoVivoTutorial(
                        completado = false,
                        etiquetaBadge = "Pendiente",
                        detalleEstado = "Aún falta completar: $faltantes."
                    )
                }
            }

            ClaveEstadoTutorial.IMPRESORA_LISTA -> {
                if (estado.impresoraConfigurada) {
                    EstadoVivoTutorial(
                        completado = true,
                        etiquetaBadge = "Conectada",
                        detalleEstado = "Impresora asignada: ${estado.nombreImpresora.ifBlank { "Ticketera Bluetooth" }}."
                    )
                } else {
                    EstadoVivoTutorial(
                        completado = false,
                        etiquetaBadge = "Sin vincular",
                        detalleEstado = "Opcional: si emites tickets físicos en esta caja, vincula tu ticketera Bluetooth en Terminal."
                    )
                }
            }

            ClaveEstadoTutorial.PRIMER_PRODUCTO_LISTO -> {
                if (estado.tieneProductosEnSede) {
                    EstadoVivoTutorial(
                        completado = true,
                        etiquetaBadge = "Con catálogo",
                        detalleEstado = "Tu sede ya tiene productos registrados para vender."
                    )
                } else {
                    EstadoVivoTutorial(
                        completado = false,
                        etiquetaBadge = "Sin productos",
                        detalleEstado = "Registra tu primer producto para poder buscarlo y cobrarlo en caja."
                    )
                }
            }

            ClaveEstadoTutorial.EQUIPO_CREADO -> {
                if (estado.tieneColaboradoresAdicionales) {
                    EstadoVivoTutorial(
                        completado = true,
                        etiquetaBadge = "Equipo activo",
                        detalleEstado = "Ya tienes colaboradores creados aparte de tu cuenta."
                    )
                } else {
                    EstadoVivoTutorial(
                        completado = false,
                        etiquetaBadge = "Solo tú",
                        detalleEstado = "Cuando quieras delegar caja o almacén, crea aquí cuentas para tu equipo."
                    )
                }
            }

            ClaveEstadoTutorial.CAJA_ABIERTA -> {
                when {
                    estado.cajaPendienteCierreAnterior -> EstadoVivoTutorial(
                        completado = false,
                        etiquetaBadge = "Cierre pendiente",
                        detalleEstado = "Hay una caja abierta de un día anterior pendiente de cierre."
                    )
                    estado.cajaAbiertaHoy -> EstadoVivoTutorial(
                        completado = true,
                        etiquetaBadge = "Turno abierto",
                        detalleEstado = "Tu turno de caja hoy ya está abierto y listo."
                    )
                    else -> EstadoVivoTutorial(
                        completado = false,
                        etiquetaBadge = "Caja cerrada",
                        detalleEstado = "Al empezar a atender en POS abre el turno con tu monto inicial."
                    )
                }
            }

            ClaveEstadoTutorial.REGLAS_CAJA_REVISADAS -> {
                if (estado.posConfigPersonalizado) {
                    EstadoVivoTutorial(
                        completado = true,
                        etiquetaBadge = "Personalizadas",
                        detalleEstado = "Reglas guardadas específicamente para esta sede."
                    )
                } else {
                    EstadoVivoTutorial(
                        completado = true,
                        etiquetaBadge = "Automáticas",
                        detalleEstado = "Operando con valores seguros por defecto; ajústalos solo si los necesitas."
                    )
                }
            }
        }
    }

    /**
     * Deriva el resumen de progreso de puesta en marcha a partir de los tutoriales resueltos (SSOT).
     */
    fun calcularResumenPuestaEnMarcha(tutoriales: List<TutorialResuelto>): ResumenPuestaEnMarcha {
        val pasosIniciales = tutoriales.filter {
            it.definicion.esPasoPuestaEnMarcha && it.estadoVivo != null
        }
        val total = pasosIniciales.size
        val completados = pasosIniciales.count { it.estadoVivo?.completado == true }
        val siguiente = pasosIniciales.firstOrNull { it.estadoVivo?.completado == false }

        val mensaje = when {
            total == 0 -> "Guías disponibles según tu plan actual"
            completados >= total -> "¡Tu farmacia ya completó los pasos clave para operar!"
            else -> "Siguiente recomendado: ${siguiente?.definicion?.titulo.orEmpty()}"
        }

        return ResumenPuestaEnMarcha(
            completados = completados,
            total = total,
            siguienteTutorialId = siguiente?.definicion?.id,
            siguienteTutorialTitulo = siguiente?.definicion?.titulo,
            mensajeEstado = mensaje
        )
    }
}
