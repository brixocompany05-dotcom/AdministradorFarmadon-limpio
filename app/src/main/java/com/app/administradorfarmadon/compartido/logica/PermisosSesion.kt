package com.app.administradorfarmadon.compartido.logica

import java.text.Normalizer
import java.util.Locale

/**
 * Permisos de la persona que tiene la sesión abierta.
 *
 * Es el puente entre la ficha del colaborador y las pantallas. Se llena una
 * sola vez al cargar la sesión y se limpia al cerrar sesión. Mientras no esté
 * inicializado, las puertas conservan el respaldo por rol para no bloquear el
 * login ni las pruebas de lógica pura.
 *
 * Regla de oro: el dueño siempre puede todo. Un colaborador solo puede lo que
 * su ficha trae marcado; si la ficha es vieja y no tiene el mapa, se aplica el
 * preset de su rol para no quitarle una capacidad que ya usaba.
 */
object PermisosSesion {

    private var inicializado = false
    private var rolSesion = ""

    var esDueno: Boolean = false
        private set

    /**
     * Herramientas asignadas a esta persona (código de módulo → habilitado),
     * tal como las trae su ficha y las obedece el menú lateral. Vacío en
     * fichas migradas sin asignación: ven todo su plan (misma regla que
     * `ModulosResueltos.filtrarPorPermisos`).
     */
    var permisosModulos: Map<String, Boolean> = emptyMap()
        private set

    /**
     * Herramientas del plan contratado (features) y apagados del cliente
     * (overrides), publicados por el contenedor igual que alimenta el menú
     * lateral. Sin publicarlos, la puerta solo conoce la asignación; en
     * cuanto se publican, rige la misma resolución que el menú: lo que el
     * plan no trae (o el cliente apagó) no lo abre nadie, ni el dueño.
     */
    var featuresPlan: Set<String> = emptySet()
        private set

    var featureOverrides: Map<String, Boolean> = emptyMap()
        private set

    var planPublicado: Boolean = false
        private set

    var operarDinero: Boolean = false
        private set

    var gestionarPersonal: Boolean = false
        private set

    var gestionarSedes: Boolean = false
        private set

    var configurarPos: Boolean = false
        private set

    var configurarPagos: Boolean = false
        private set

    var configurarFacturacion: Boolean = false
        private set

    var trasladarStock: Boolean = false
        private set

    /**
     * Publica los permisos de la sesión recién cargada.
     *
     * @param esDueno Sello real de dueño de la ficha.
     * @param rolNombre Nombre del rol de la persona.
     * @param permisos Mapa guardado en la ficha; vacío en fichas antiguas.
     */
    fun aplicar(
        esDueno: Boolean,
        rolNombre: String,
        permisos: Map<String, Boolean>,
        permisosModulos: Map<String, Boolean> = emptyMap()
    ) {
        this.esDueno = esDueno
        this.permisosModulos = permisosModulos
        rolSesion = rolNombre.trim()
        val rol = normalizar(rolNombre)

        fun concedido(clave: String, porRol: Boolean): Boolean =
            esDueno || (permisos[clave] ?: porRol)

        val esAdministrador = rol == "administrador" || rol == "admin" || rol == "gerente"
        val esSupervisor = rol == "supervisor" || rol == "supervisora" ||
            rol == "encargado" || rol == "encargada"

        operarDinero = concedido(
            PermisosEspeciales.OPERAR_DINERO,
            esAdministrador || esSupervisor
        )
        gestionarPersonal = concedido(PermisosEspeciales.GESTIONAR_PERSONAL, esAdministrador)
        gestionarSedes = concedido(PermisosEspeciales.GESTIONAR_SEDES, esAdministrador)
        configurarPos = concedido(PermisosEspeciales.CONFIGURAR_POS, esAdministrador)
        configurarPagos = concedido(PermisosEspeciales.CONFIGURAR_PAGOS, esAdministrador)
        configurarFacturacion = concedido(
            PermisosEspeciales.CONFIGURAR_FACTURACION,
            esAdministrador
        )
        trasladarStock = concedido(
            PermisosEspeciales.TRASLADAR_STOCK,
            esAdministrador || esSupervisor
        )
        inicializado = true
    }

    /** Vuelve al estado neutro al cerrar sesión o cambiar de persona. */
    fun limpiar() {
        inicializado = false
        rolSesion = ""
        esDueno = false
        permisosModulos = emptyMap()
        featuresPlan = emptySet()
        featureOverrides = emptyMap()
        planPublicado = false
        operarDinero = false
        gestionarPersonal = false
        gestionarSedes = false
        configurarPos = false
        trasladarStock = false
        configurarPagos = false
        configurarFacturacion = false
    }

    /** ¿La sesión ya publicó sus permisos? */
    fun estaInicializado(): Boolean = inicializado

    /**
     * Publica el plan contratado tal como lo recibe el menú lateral.
     * Mientras la suscripción sigue cargando se conserva lo último
     * publicado (nunca se abre ni se cierra por un vacío transitorio).
     *
     * @param cargado true solo con el contrato ya leído (no en carga).
     */
    fun publicarPlan(
        features: Set<String>,
        overrides: Map<String, Boolean>,
        cargado: Boolean
    ) {
        if (!cargado) return
        featuresPlan = features
        featureOverrides = overrides
        planPublicado = true
    }

    /**
     * ¿Esta persona puede ver la herramienta [codigo] (p. ej. "compras")?
     *
     * Misma resolución que el menú lateral (`ModulosResueltos.resolver` +
     * `filtrarPorPermisos`): primero el plan (sin plan publicado manda solo
     * la asignación), después la asignación de la persona — el dueño ve
     * todo su plan; con mapa vacío (ficha migrada sin asignación) ve todo
     * su plan; con asignación, solo lo marcado `true`. Sin sesión publicada
     * no hay asignación conocida: cerrado (nunca se regala una herramienta).
     *
     * @param codigo Código canónico del módulo (`modulo` del catálogo).
     */
    fun puedeVerModulo(codigo: String): Boolean = puedeVerModuloCon(
        permisos = permisosModulos,
        esDueno = esDueno,
        inicializado = inicializado,
        codigo = codigo,
        featuresPlan = featuresPlan.takeIf { planPublicado },
        overrides = featureOverrides
    )

    /**
     * Lógica pura de [puedeVerModulo], testeable en JVM.
     *
     * @param featuresPlan Herramientas del plan, o null si aún no se
     *   publicó ninguna (en ese caso no hay pierna de plan que aplicar).
     */
    fun puedeVerModuloCon(
        permisos: Map<String, Boolean>,
        esDueno: Boolean,
        inicializado: Boolean,
        codigo: String,
        featuresPlan: Set<String>?,
        overrides: Map<String, Boolean>
    ): Boolean {
        if (!inicializado) return false
        if (featuresPlan != null) {
            val claves = clavesModulo(codigo)
            val planNorm = featuresPlan.map { normalizarPlan(it) }.toSet()
            if (claves.none { it in planNorm }) return false
            val overNorm = overrides.entries.associate { normalizarPlan(it.key) to it.value }
            if (claves.any { overNorm[it] == false }) return false
        }
        if (esDueno) return true
        if (permisos.isEmpty()) return true
        return permisos[codigo] == true
    }

    /**
     * Claves con las que un plan puede nombrar esta herramienta: su código
     * canónico y los nombres visibles históricos (misma tabla que usa la
     * matriz de roles para reconocer herramientas).
     */
    private fun clavesModulo(codigo: String): Set<String> {
        val alias = ALIAS_PLAN[codigo.trim().lowercase(Locale.ROOT)].orEmpty()
        return (alias + codigo).map { normalizarPlan(it) }.toSet()
    }

    private fun normalizarPlan(texto: String): String =
        normalizar(texto)
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private val ALIAS_PLAN: Map<String, Set<String>> = mapOf(
        "ventas" to setOf("punto de venta", "punto de venta pos", "pos"),
        "inventario" to setOf("inventario y stock"),
        "compras" to setOf("compras y proveedores"),
        "facturacion" to setOf("facturacion electronica"),
        "clientes_crm" to setOf("crm", "crm y fidelizacion", "clientes", "clientes y fidelizacion"),
        "reportes" to setOf("analitica", "analitica y reportes"),
        "soporte" to setOf("soporte al cliente"),
        "sucursales" to setOf("sucursales y sedes", "sedes y sucursales")
    )

    /**
     * ¿El rol consultado es el de la sesión actual?
     *
     * Las puertas reciben el rol por parámetro. Si coincide con la sesión, manda
     * el permiso granular de la ficha; si es otro rol (por ejemplo, al revisar
     * la ficha de otra persona), se usa el respaldo por rol.
     *
     * @param rolNombre Rol consultado.
     * @return true si corresponde a la persona de la sesión.
     */
    fun rolCoincide(rolNombre: String): Boolean =
        normalizar(rolNombre) == normalizar(rolSesion)

    /**
     * Normaliza un rol para comparar mayúsculas, acentos y espacios.
     *
     * @param texto Rol original.
     * @return Rol en minúsculas, sin acentos y con espacios simples.
     */
    private fun normalizar(texto: String): String =
        Normalizer.normalize(texto.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("\\s+"), " ")
}
