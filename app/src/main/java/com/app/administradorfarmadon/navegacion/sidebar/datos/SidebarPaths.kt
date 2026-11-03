package com.app.administradorfarmadon.navegacion.sidebar.datos

/**
 * ARCHIVO OBSOLETO / SELLADO.
 * Todas las rutas de base de datos fueron migradas a sus dueños canónicos oficiales:
 * - Usuarios: com.app.administradorfarmadon.autenticacion.datos.AuthPaths.usuariosFarmacia(db)
 * - Farmacia: com.app.administradorfarmadon.compartido.datos.FarmadonPaths.farmacia(db, farmaciaId)
 * - Suscripciones: com.app.administradorfarmadon.compartido.datos.FarmadonPaths.suscripciones(db, farmaciaId)
 * - Clientes: com.app.administradorfarmadon.autenticacion.datos.AuthPaths.clientes(db)
 *
 * El módulo Sidebar ya no posee rutas hacia Firestore de usuarios, farmacia ni suscripciones (R5, R5.1).
 */
@Deprecated(
    message = "Rutas migradas a AuthPaths y FarmadonPaths. El Sidebar no debe acceder directamente a estos nodos.",
    level = DeprecationLevel.ERROR
)
object SidebarPaths
