package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.sucursales.logica.ColaboradorItem
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.dialogos_eliminar.*
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Aviso cuando el plan ya no tiene cupo para otra sede, con el aspecto de
 * iOS. Dice cuántas sedes permite el plan y cuál es la salida: hablar con
 * soporte para ampliarlo.
 *
 * @param planNombre Nombre del plan contratado.
 * @param maxSucursales Cupo del plan.
 * @param onDismiss Aviso al cerrar el aviso.
 */
@Composable
fun DialogoLimitePlan(
    planNombre: String,
    maxSucursales: Int,
    onDismiss: () -> Unit
) {
    AlertaApple(
        titulo = "Límite de sedes del plan",
        mensaje = "Tu plan actual ($planNombre) permite hasta $maxSucursales ${if (maxSucursales == 1) "sede" else "sedes"}.",
        detalle = "Para conectar más locales, solicita una ampliación de plan a soporte.",
        icono = Icons.Default.Diamond,
        colorIcono = EstiloApple.grafito,
        textoPrimario = "Entendido",
        onPrimario = onDismiss
    )
}

/**
 * Confirmación para descartar los cambios escritos en el formulario, con el
 * aspecto de iOS. "Seguir editando" es la acción principal: nada de lo que
 * la persona escribió se pierde por un toque fuera de lugar.
 *
 * @param onConfirmDescartar Aviso al descartar los cambios.
 * @param onDismiss Aviso al seguir editando.
 */
@Composable
fun DialogoDescartarCambios(
    onConfirmDescartar: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertaApple(
        titulo = "¿Descartar cambios no guardados?",
        mensaje = "Tienes datos sin guardar en el formulario. Si sales ahora, las modificaciones se perderán.",
        icono = Icons.Default.DeleteOutline,
        colorIcono = EstiloApple.rojo,
        textoPrimario = "Seguir editando",
        onPrimario = onDismiss,
        textoSecundario = "Descartar",
        onSecundario = onConfirmDescartar
    )
}

/**
 * Aviso de que la sede nueva necesita el emisor fiscal configurado, con el
 * aspecto de iOS.
 *
 * @param onIrAConfiguracionFiscal Aviso al ir a la configuración fiscal.
 * @param onDismiss Aviso al cerrar el aviso.
 */
@Composable
fun DialogoEmisorFiscalIncompleto(
    onIrAConfiguracionFiscal: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertaApple(
        titulo = "Facturación electrónica requerida",
        mensaje = "Antes de abrir una nueva sucursal, la farmacia debe tener su Emisor Fiscal (RUC, datos y credenciales) configurado y verificado desde la Sede Principal.",
        detalle = "Esto garantiza que la nueva sede nazca con sus series fiscales oficiales (B00n, F00n) y pueda emitir comprobantes legalmente ante SUNAT.",
        icono = Icons.Default.Info,
        colorIcono = EstiloApple.ambar,
        textoPrimario = "Configurar facturación",
        onPrimario = onIrAConfiguracionFiscal,
        textoSecundario = "Ahora no",
        onSecundario = onDismiss
    )
}

/**
 * Diálogo de eliminación de una sede en pasos: primero se decide qué pasa
 * con el personal, después se confirma.
 *
 * @param nombreSucursal Nombre de la sede a eliminar.
 * @param colaboradores Personal fijo asignado a la sede.
 * @param sedesDisponibles Sedes donde el personal puede reubicarse.
 * @param pasoActual Paso visible del diálogo.
 * @param opcionMacro Opción macro elegida ("REUBICAR" / "ELIMINAR_TODOS").
 * @param subOpcionReubicar Sub-opción de reubicación elegida.
 * @param sedeDestinoTodosId Sede destino cuando se reubica todo el personal.
 * @param mapaDestinoIndividual Destino de cada persona cuando se reubican por separado.
 * @param planPermiteMultiSede true si el plan permite trabajar en varias sedes.
 * @param onSeleccionarOpcionMacro Aviso al elegir la opción macro.
 * @param onSetSubOpcionReubicar Aviso al cambiar la sub-opción.
 * @param onSetSedeDestinoTodos Aviso al elegir la sede destino de todo el personal.
 * @param onSetSedeDestinoIndividual Aviso al elegir la sede destino de una persona.
 * @param onVolverPaso Aviso al volver al paso anterior.
 * @param onConfirmarEliminar Aviso al confirmar la eliminación.
 * @param onDismiss Aviso al cerrar el diálogo.
 */
@Composable
fun DialogoEliminarSedePasos(
    nombreSucursal: String,
    colaboradores: List<ColaboradorItem>,
    sedesDisponibles: List<Sucursal>,
    pasoActual: Int,
    opcionMacro: String,
    subOpcionReubicar: String,
    sedeDestinoTodosId: String,
    mapaDestinoIndividual: Map<String, String>,
    planPermiteMultiSede: Boolean = false,
    onSeleccionarOpcionMacro: (String) -> Unit,
    onSetSubOpcionReubicar: (String) -> Unit,
    onSetSedeDestinoTodos: (String) -> Unit,
    onSetSedeDestinoIndividual: (String, String) -> Unit,
    onVolverPaso: () -> Unit,
    onConfirmarEliminar: () -> Unit,
    onDismiss: () -> Unit
) {
    if (colaboradores.isEmpty() || opcionMacro == "SIN_PERSONAL") {
        DialogoEliminarSedeSinPersonal(
            nombreSucursal = nombreSucursal,
            onConfirmarEliminar = onConfirmarEliminar,
            onDismiss = onDismiss
        )
    } else if (pasoActual == 1) {
        DialogoEliminarPaso1Macro(
            nombreSucursal = nombreSucursal,
            colaboradores = colaboradores,
            onSeleccionarOpcionMacro = onSeleccionarOpcionMacro,
            onDismiss = onDismiss
        )
    } else if (pasoActual == 2 && opcionMacro == "REUBICAR") {
        DialogoEliminarReubicarPersonal(
            nombreSucursal = nombreSucursal,
            colaboradores = colaboradores,
            sedesDisponibles = sedesDisponibles,
            subOpcionReubicar = subOpcionReubicar,
            sedeDestinoTodosId = sedeDestinoTodosId,
            mapaDestinoIndividual = mapaDestinoIndividual,
            planPermiteMultiSede = planPermiteMultiSede,
            onSetSubOpcionReubicar = onSetSubOpcionReubicar,
            onSetSedeDestinoTodos = onSetSedeDestinoTodos,
            onSetSedeDestinoIndividual = onSetSedeDestinoIndividual,
            onVolverPaso = onVolverPaso,
            onConfirmarEliminar = onConfirmarEliminar,
            onDismiss = onDismiss
        )
    } else if (pasoActual == 2 && opcionMacro == "ELIMINAR_TODOS") {
        DialogoEliminarAdvertenciaBaja(
            nombreSucursal = nombreSucursal,
            colaboradores = colaboradores,
            onVolverPaso = onVolverPaso,
            onConfirmarEliminar = onConfirmarEliminar
        )
    }
}
