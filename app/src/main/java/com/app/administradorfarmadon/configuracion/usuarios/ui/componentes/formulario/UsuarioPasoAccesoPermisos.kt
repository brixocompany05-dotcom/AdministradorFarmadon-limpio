package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.Award
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.Lock
import compose.icons.feathericons.MapPin
import com.app.administradorfarmadon.compartido.logica.PermisosEspeciales
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosUiState
import com.app.administradorfarmadon.configuracion.usuarios.logica.PresetPermisosRol
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpcionesConClave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl

/**
 * Pestaña 2 del Formulario: ACCESO (rol en la farmacia, matriz de
 * herramientas y sede asignada), con el aspecto de iOS.
 *
 * El interruptor On/Off en fichas existentes NO cambia directo: tocarlo pide
 * confirmación con el diálogo de suspensión ([onSolicitarSuspender]) y la
 * puerta dedicada aplica el cambio. Solo al crear se marca directo, porque
 * ahí es el valor inicial y no una suspensión en vivo. En recontratación
 * el interruptor se muestra quieto en On: la reactivación ocurre al guardar.
 *
 * @param state Estado canónico del módulo.
 * @param esPropioFormulario true si es la cuenta con la que se entró.
 * @param onRolSelected Aviso con el rol elegido.
 * @param onSucursalSelected Aviso con la sede elegida.
 * @param onAccesoChanged Aviso al cambiar el acceso en alta.
 * @param onSolicitarSuspender Aviso al pedir la suspensión (pide confirmación).
 * @param onPermisoModuloChanged Aviso al activar o desactivar una herramienta.
 * @param onToggleTodosPermisos Aviso para activar o desactivar todas.
 * @param s Medidas adaptativas del tema.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun UsuarioPasoAccesoPermisos(
    state: UsuariosUiState,
    esPropioFormulario: Boolean,
    onRolSelected: (String, String) -> Unit,
    onSucursalSelected: (String, String) -> Unit,
    onAccesoChanged: (Boolean) -> Unit,
    onSolicitarSuspender: () -> Unit,
    onPermisoModuloChanged: (String, Boolean) -> Unit,
    onPermisoEspecialChanged: (String, Boolean) -> Unit,
    onAplicarRecomendados: () -> Unit,
    onToggleTodosPermisos: (Boolean) -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    var menuSedesExpandido by remember { mutableStateOf(false) }
    var menuRolExpandido by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!state.esModoCreacion) {
            // Plan contratado
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconoAjusteApple(
                    icono = FeatherIcons.Award,
                    color = EstiloApple.purpura
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Plan contratado",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp)
                    )
                    Text(
                        text = if (state.cargandoHerramientas) "Sincronizando…" else state.planNombre.ifBlank { "Plan de la farmacia" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.cargandoHerramientas) "—" else "${state.totalHerramientasPlan} herramientas incluidas",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }

            // Rol en la farmacia
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Rol en la farmacia",
                    style = EstiloApple.tituloGrupo
                )
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(EstiloApple.fondoCampo)
                            .clickable(enabled = !esPropioFormulario) { menuRolExpandido = true }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.formRolNombre.ifBlank { "Elegir rol" },
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Cambiar",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.acento
                        )
                    }
                    MenuOpcionesConClave(
                        expanded = menuRolExpandido,
                        onDismissRequest = { menuRolExpandido = false },
                        opciones = state.roles.map { it.id to it.nombre },
                        seleccionado = state.formRolId,
                        onSeleccion = { id ->
                            state.roles.firstOrNull { it.id == id }?.let { onRolSelected(it.id, it.nombre) }
                            menuRolExpandido = false
                        }
                    )
                }
                if (state.formErrores["rol"] != null) {
                    Text(
                        text = state.formErrores["rol"]!!,
                        color = EstiloApple.rojo,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp)
                    )
                }
                if (PresetPermisosRol.recomendadosPara(state.formRolNombre) != null) {
                    val modulosRecomendados = PresetPermisosRol
                        .permisosPara(state.formRolNombre, state.herramientasPlan)
                        .count { it.value }
                    val especialesRecomendados = PresetPermisosRol
                        .permisosEspecialesPara(state.formRolNombre)
                        .count { it.value }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Recomendado para ${state.formRolNombre}",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextSecondary
                            )
                            Text(
                                text = "$modulosRecomendados módulos · $especialesRecomendados permisos especiales",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                        BotonTexto(
                            texto = "Aplicar",
                            onClick = onAplicarRecomendados,
                            color = EstiloApple.acento
                        )
                    }
                }
                if (esPropioFormulario) {
                    Text(
                        text = "Tu propio rol, sede y herramientas solo los cambia otro administrador o el dueño.",
                        color = FDColors.TextTertiary,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp)
                    )
                }
            }
        }

        // Herramientas que podrá operar
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Qué podrá operar este usuario",
                        style = EstiloApple.tituloGrupo
                    )
                    Text(
                        text = "${state.totalHerramientasHabilitadas} de ${state.totalHerramientasPlan} activas",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
                if (state.herramientasPlan.isNotEmpty()) {
                    Row {
                        BotonTexto(
                            texto = "Todas",
                            onClick = { onToggleTodosPermisos(true) },
                            color = if (esPropioFormulario) FDColors.TextTertiary else EstiloApple.acento
                        )
                        BotonTexto(
                            texto = "Ninguna",
                            onClick = { onToggleTodosPermisos(false) },
                            color = if (esPropioFormulario) FDColors.TextTertiary else FDColors.TextSecondary
                        )
                    }
                }
            }

            if (state.cargandoHerramientas) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                        size = 18.dp,
                        color = EstiloApple.acento,
                        strokeWidth = 2.dp
                    )
                }
            } else if (state.herramientasPlan.isEmpty()) {
                Text(
                    text = "Tu plan no tiene herramientas activas. Contacta a BRIXO.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextTertiary
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                ) {
                    state.herramientasPlan.sortedBy { it.nombre.lowercase() }.forEachIndexed { idx, modulo ->
                        val on = state.formPermisosModulos[modulo.modulo] ?: true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !esPropioFormulario) {
                                    onPermisoModuloChanged(modulo.modulo, !on)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = modulo.nombre,
                                    style = EstiloApple.cuerpo.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp
                                    ),
                                    color = if (on) FDColors.TextPrimary else FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${modulo.categoria} · ${modulo.modulo}",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                    color = FDColors.TextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            InterruptorApple(
                                activo = on,
                                enabled = !esPropioFormulario
                            ) {
                                onPermisoModuloChanged(modulo.modulo, !on)
                            }
                        }
                        if (idx < state.herramientasPlan.lastIndex) {
                            LineaFina()
                        }
                    }
                }
            }
        }

        // Permisos especiales: Configuración y operaciones de dinero.
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Permisos especiales",
                    style = EstiloApple.tituloGrupo
                )
                Text(
                    text = "Solo lo que marques aquí se abre en Configuración y en las operaciones de dinero.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }

            val cantidadSedesActivas = state.sucursales.count { it.activa }
            val multisedeOperativa = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                .hayOtrasSedesOperativas(state.planPermiteMultiSede, cantidadSedesActivas)
            val tarjetas = buildList {
                add(
                    PermisoEspecialUi(
                        clave = PermisosEspeciales.GESTIONAR_PERSONAL,
                        titulo = "Personal y permisos",
                        descripcion = "Crear, editar y suspender colaboradores.",
                    )
                )
                if (state.planPermiteMultiSede) {
                    add(
                        PermisoEspecialUi(
                            clave = PermisosEspeciales.GESTIONAR_SEDES,
                            titulo = "Sedes y sucursales",
                            descripcion = "Crear y administrar las sedes.",
                        )
                    )
                }
                add(
                    PermisoEspecialUi(
                        clave = PermisosEspeciales.CONFIGURAR_POS,
                        titulo = "Reglas de venta y caja",
                        descripcion = "Descuentos, comprobantes y cierre.",
                    )
                )
                add(
                    PermisoEspecialUi(
                        clave = PermisosEspeciales.CONFIGURAR_PAGOS,
                        titulo = "Métodos de cobro",
                        descripcion = "Efectivo, Yape, Plin, tarjeta y más.",
                    )
                )
                add(
                    PermisoEspecialUi(
                        clave = PermisosEspeciales.CONFIGURAR_FACTURACION,
                        titulo = "Facturación electrónica",
                        descripcion = "Emisor, series y datos fiscales.",
                    )
                )
                add(
                    PermisoEspecialUi(
                        clave = PermisosEspeciales.OPERAR_DINERO,
                        titulo = "Operar dinero",
                        descripcion = "Anular, devolver, ver costos y ajustar stock.",
                    )
                )
                if (multisedeOperativa) {
                    add(
                        PermisoEspecialUi(
                            clave = PermisosEspeciales.TRASLADAR_STOCK,
                            titulo = "Trasladar mercadería",
                            descripcion = "Enviar y confirmar traslados entre sedes (requiere Inventario).",
                        )
                    )
                }
            }.sortedBy { it.titulo.lowercase() }

            val tieneAccesoInventario = state.formPermisosModulos["inventario"] ?: true
            tarjetas.forEach { permiso ->
                val requiereInventario = permiso.clave == PermisosEspeciales.TRASLADAR_STOCK
                val activo = (state.formPermisosEspeciales[permiso.clave] ?: false) &&
                    (!requiereInventario || tieneAccesoInventario)
                TarjetaPermisoEspecial(
                    permiso = permiso,
                    activo = activo,
                    habilitado = !esPropioFormulario && (!requiereInventario || tieneAccesoInventario),
                    onCambio = { onPermisoEspecialChanged(permiso.clave, it) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // El plan y la suscripción son el contrato con BRIXO: no se delegan.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconoAjusteApple(
                    icono = FeatherIcons.Award,
                    color = EstiloApple.grafito,
                    atenuado = true
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Plan y suscripción",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = "Solo el dueño. Aquí no se delega.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                        color = FDColors.TextTertiary
                    )
                }
                Icon(
                    imageVector = FeatherIcons.Lock,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (!state.esModoCreacion) {
            val multisedeSedeActiva = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                .hayOtrasSedesOperativas(state.planPermiteMultiSede, state.sucursales.count { it.activa })
            val opcionesSede = buildList {
                state.sucursales.forEach { sede ->
                    add(sede.id to sede.nombre)
                }
                if (multisedeSedeActiva) {
                    add("todas" to "Todas las Sedes (Itinerante)")
                }
            }
            val puedeElegirOtraSede = opcionesSede.size > 1
            val mostrarCampoSede = puedeElegirOtraSede ||
                state.formSucursalId == "todas" ||
                state.formErrores["sucursal"] != null

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (mostrarCampoSede) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Sede",
                            style = EstiloApple.tituloGrupo
                        )
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(EstiloApple.fondoCampo)
                                    .clickable(enabled = !esPropioFormulario && puedeElegirOtraSede) {
                                        menuSedesExpandido = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.MapPin,
                                    contentDescription = null,
                                    tint = EstiloApple.grisIcono,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = state.formSucursalNombre,
                                    style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (puedeElegirOtraSede) {
                                    Icon(
                                        imageVector = FeatherIcons.ChevronDown,
                                        contentDescription = null,
                                        tint = EstiloApple.grisIcono,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            if (puedeElegirOtraSede) {
                                MenuOpcionesConClave(
                                    expanded = menuSedesExpandido,
                                    onDismissRequest = { menuSedesExpandido = false },
                                    opciones = opcionesSede,
                                    seleccionado = state.formSucursalId,
                                    onSeleccion = { id ->
                                        val nombre = state.sucursales.firstOrNull { it.id == id }?.nombre ?: "Todas las Sedes"
                                        onSucursalSelected(id, nombre)
                                        menuSedesExpandido = false
                                    }
                                )
                            }
                        }
                        if (state.formErrores["sucursal"] != null) {
                            Text(
                                text = state.formErrores["sucursal"]!!,
                                color = EstiloApple.rojo,
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp)
                            )
                        } else if (state.formSucursalId == "todas" && !state.planPermiteMultiSede) {
                            Text(
                                text = "Figura como itinerante pero tu plan es de 1 sede. Asigna una sede fija para guardar.",
                                color = EstiloApple.rojo,
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Acceso",
                        style = EstiloApple.tituloGrupo
                    )
                    val esRecontratacion = state.usuarioSeleccionado?.dadoDeBaja == true
                    Text(
                        text = if (esRecontratacion) "Se reactiva al tocar Recontratar" else "Tocar pide confirmación",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextTertiary
                    )
                    val esPropio = esPropioFormulario
                    SegmentoAppleControl(
                        segmentos = listOf(
                            SegmentoApple(clave = "true", etiqueta = "Activo"),
                            SegmentoApple(clave = "false", etiqueta = "Inactivo")
                        ),
                        seleccionado = state.formAcceso.toString(),
                        onSeleccion = { valor ->
                            val v = valor == "true"
                            if (!esRecontratacion && (v || !esPropio) && v != state.formAcceso) {
                                onSolicitarSuspender()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Definición visual de un permiso especial dentro del formulario.
 *
 * @param clave Clave canónica que se guarda en la ficha.
 * @param titulo Nombre corto que ve el dueño.
 * @param descripcion Explicación en una línea de qué abre el permiso.
 * @param icono Ícono de trazo fino que acompaña la tarjeta.
 */
private data class PermisoEspecialUi(
    val clave: String,
    val titulo: String,
    val descripcion: String
)

/**
 * Tarjeta compacta de un permiso especial.
 *
 * Se apoya en el mismo interruptor del sistema y ocupa una celda de la grilla
 * de dos columnas. El fondo cambia cuando está activo para que la persona vea
 * de un vistazo qué abrió, sin leer párrafos.
 *
 * @param permiso Definición visual del permiso.
 * @param activo Estado actual.
 * @param habilitado Si el dueño puede cambiarlo en este formulario.
 * @param onCambio Aviso con el nuevo estado.
 * @param modifier Modificador externo.
 */
@Composable
private fun TarjetaPermisoEspecial(
    permiso: PermisoEspecialUi,
    activo: Boolean,
    habilitado: Boolean,
    onCambio: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val fondo = if (activo) EstiloApple.acento.copy(alpha = 0.07f) else EstiloApple.fondoPista
    val borde = if (activo) EstiloApple.acento.copy(alpha = 0.30f) else Color.Transparent
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(fondo)
            .border(0.8.dp, borde, RoundedCornerShape(12.dp))
            .clickable(enabled = habilitado) { onCambio(!activo) }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = permiso.titulo,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (activo) FDColors.TextPrimary else FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = permiso.descripcion,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                color = FDColors.TextTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        InterruptorApple(
            activo = activo,
            enabled = habilitado
        ) { onCambio(!activo) }
    }
}

