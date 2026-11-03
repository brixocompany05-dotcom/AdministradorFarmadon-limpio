@file:Suppress("DEPRECATION")

package com.app.administradorfarmadon.inventario.ajustesinventario.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDLottieFeedback
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AjusteInventarioViewModel
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.ModoRegistroStock
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.EmptyStatePanel
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.PanelAjustarStock
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.PanelEntradaStock
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.PanelSalidaStock
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import androidx.compose.material.icons.filled.Check

/**
 * Registro de stock de UNA sola tarea: entrada, salida o ajuste por conteo.
 *
 * La persona llega aquí con la decisión tomada (tocó "Ingresar stock",
 * "Registrar salida" o "Ajustar stock" en la ficha), así que la pantalla
 * muestra directo el formulario de esa tarea. El estado del lote vive en
 * [WorkspaceEstadoDelLote] y el reporte de mermas en la pestaña "Mermas".
 *
 * @param producto Ficha del producto que se registra.
 * @param ajusteInventarioViewModel Dueño del guardado (puerta canónica).
 * @param modo Tarea física que se está registrando.
 * @param loteInicial Lote preseleccionado (nulo = FEFO decide).
 * @param onVolver Vuelve a la ficha.
 */
@Composable
fun WorkspaceRegistroStock(
    producto: MoldeProductos,
    ajusteInventarioViewModel: AjusteInventarioViewModel,
    modo: ModoRegistroStock,
    loteInicial: LoteProducto? = null,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    val estado by ajusteInventarioViewModel.state.collectAsState()
    // Ajustar mueve stock sin factura: exige el mismo permiso que una entrada
    // no comercial. Se resuelve una vez, antes de ofrecer la acción (R3/R18).
    val puedeAjustar = remember {
        PuertaDueno.puedeOperarDinero(SessionManager.rol)
    }

    LaunchedEffect(estado.mostrandoDialogo) {
        if (!estado.mostrandoDialogo && estado.producto != null) {
            ajusteInventarioViewModel.reiniciar()
        }
    }

    LaunchedEffect(estado.exito) {
        if (estado.exito) {
            kotlinx.coroutines.delay(1600)
            onVolver()
        }
    }

    // R26: si este producto y sede dejaron un intento sin confirmar, al volver
    // a esta pantalla se reanuda su reintento con la misma identidad para que
    // la nube reconozca el ajuste y jamás lo duplique.
    LaunchedEffect(producto.indice, modo) {
        when (modo) {
            ModoRegistroStock.ENTRADA -> ajusteInventarioViewModel.reanudarDuda(producto, esSalida = false)
            ModoRegistroStock.SALIDA -> ajusteInventarioViewModel.reanudarDuda(producto, esSalida = true)
            ModoRegistroStock.AJUSTE -> {
                // Un ajuste pudo quedar en duda como entrada o como salida.
                ajusteInventarioViewModel.reanudarDuda(producto, esSalida = true)
                ajusteInventarioViewModel.reanudarDuda(producto, esSalida = false)
            }
        }
    }

    /**
     * Vuelve a la ficha desde el registro de stock.
     *
     * Si hay un guardado en curso, no vuelve en silencio: avisa que hay que
     * esperar a que termine, para que la persona entienda por qué no pasó nada.
     */
    fun volverUnNivel() {
        if (!puedeVolverDuranteOperacion(estado.procesando, estado.exito)) {
            ajusteInventarioViewModel.avisar(mensajeVolverDuranteGuardado())
            return
        }
        if (estado.mostrandoDialogo) ajusteInventarioViewModel.cerrar() else onVolver()
    }

    val lotesConStock = remember(producto.lotes) {
        producto.lotes.values.filter { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }.sortedByDescending { it.cantidad }
    }
    val tieneStockActivo = lotesConStock.isNotEmpty()

    val pasoActual = modo.etiqueta

    var puedeGuardarAccion by remember { mutableStateOf(false) }
    var accionGuardar by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(modo) {
        puedeGuardarAccion = false
        accionGuardar = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
    ) {
        // CABECERA: BARRA DE NAVEGACIÓN APPLE IPADOS FORM SHEET
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Acción izquierda: Cancelar
            Text(
                text = "Cancelar",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 16.sp,
                    color = if (estado.procesando) FDColors.TextTertiary else EstiloApple.acento,
                    fontWeight = FontWeight.Normal
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !estado.procesando) { volverUnNivel() }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            )

            // Título central y subtítulo del producto
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = when (modo) {
                        ModoRegistroStock.ENTRADA -> "Ingreso de Stock"
                        ModoRegistroStock.SALIDA -> "Salida de Stock"
                        ModoRegistroStock.AJUSTE -> "Ajuste de Stock"
                    },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    ),
                    maxLines = 1
                )
                val subtitulo = listOfNotNull(
                    producto.nombre.ifBlank { null },
                    producto.codigo.ifBlank { null }
                ).joinToString(" · ")
                Text(
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Acción derecha: Guardar en Top Bar (Estándar Apple iPadOS UINavigationBar / Toolbar)
            val etiquetaTopBar = when (modo) {
                ModoRegistroStock.ENTRADA -> "Guardar"
                ModoRegistroStock.SALIDA -> "Dar de baja"
                ModoRegistroStock.AJUSTE -> "Ajustar"
            }
            val colorBotonTopBar = if (modo == ModoRegistroStock.SALIDA) EstiloApple.rojo else EstiloApple.acento
            val habilitado = puedeGuardarAccion && !estado.procesando

            if (accionGuardar != null) {
                Text(
                    text = if (estado.procesando) "Guardando…" else etiquetaTopBar,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (habilitado) colorBotonTopBar else FDColors.TextTertiary
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = habilitado) {
                            accionGuardar?.invoke()
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            } else {
                Text(
                    text = "Listo",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.acento
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !estado.procesando) { volverUnNivel() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

        HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)

        AnimatedVisibility(
            visible = estado.mensajeAviso != null,
            enter = expandVertically(tween(180)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(160))
        ) {
            estado.mensajeAviso?.let { aviso ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    color = FDColors.WarningSubtle,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = FDColors.Warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = aviso,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = FDColors.TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar aviso",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { ajusteInventarioViewModel.limpiarAviso() }
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)

        // ESPACIO DE TRABAJO A ANCHO COMPLETO (Sin recorte inferior contra el teclado)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 0.dp),
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(
                topStart = EstiloApple.radioTarjeta,
                topEnd = EstiloApple.radioTarjeta,
                bottomStart = 0.dp,
                bottomEnd = 0.dp
            ),
            border = BorderStroke(0.5.dp, FDColors.Border)
        ) {
            Box(Modifier.fillMaxSize()) {
                when (modo) {
                    ModoRegistroStock.ENTRADA -> PanelEntradaStock(
                        producto = producto,
                        procesando = estado.procesando,
                        mensajeError = estado.mensajeError,
                        reintentoDisponible = estado.reintentoDisponible,
                        errorRequiereReabrir = estado.errorRequiereReabrir,
                        onReintentar = { ajusteInventarioViewModel.reintentar() },
                        onCorregir = { ajusteInventarioViewModel.limpiarError() },
                        onCerrarRegistro = { volverUnNivel() },
                        onConfigurarAccionGuardar = { puede, accion ->
                            puedeGuardarAccion = puede
                            accionGuardar = accion
                        },
                        onRegistrarEntrada = { lote, venc, cant, tipo, motivo, costo ->
                            ajusteInventarioViewModel.registrarEntrada(producto, lote, venc, cant, tipo, motivo, costo)
                        }
                    )

                    ModoRegistroStock.SALIDA -> if (!tieneStockActivo) {
                        EmptyStatePanel(
                            mensaje = "Este producto aún no tiene existencias físicas para registrar salidas o mermas.",
                            s = s
                        )
                    } else {
                        PanelSalidaStock(
                            producto = producto,
                            loteInicial = loteInicial,
                            procesando = estado.procesando,
                            mensajeError = estado.mensajeError,
                            reintentoDisponible = estado.reintentoDisponible,
                            errorRequiereReabrir = estado.errorRequiereReabrir,
                            onReintentar = { ajusteInventarioViewModel.reintentar() },
                            onCorregir = { ajusteInventarioViewModel.limpiarError() },
                            onCerrarRegistro = { volverUnNivel() },
                            onAvisar = { ajusteInventarioViewModel.avisar(it) },
                            onConfigurarAccionGuardar = { puede, accion ->
                                puedeGuardarAccion = puede
                                accionGuardar = accion
                            },
                            onRegistrarSalida = { lote, cant, tipo, motivo ->
                                ajusteInventarioViewModel.registrarSalida(producto, lote, cant, tipo, motivo)
                            }
                        )
                    }

                    ModoRegistroStock.AJUSTE -> if (!tieneStockActivo) {
                        EmptyStatePanel(
                            mensaje = "Este producto aún no tiene existencias físicas para cuadrar el conteo.",
                            s = s
                        )
                    } else {
                        PanelAjustarStock(
                            producto = producto,
                            loteInicial = loteInicial,
                            procesando = estado.procesando,
                            mensajeError = estado.mensajeError,
                            reintentoDisponible = estado.reintentoDisponible,
                            errorRequiereReabrir = estado.errorRequiereReabrir,
                            puedeAjustar = puedeAjustar,
                            onRegistrarEntrada = { lote, venc, cant, tipo, motivo, costo ->
                                ajusteInventarioViewModel.registrarEntrada(producto, lote, venc, cant, tipo, motivo, costo)
                            },
                            onRegistrarSalida = { lote, cant, tipo, motivo ->
                                ajusteInventarioViewModel.registrarSalida(producto, lote, cant, tipo, motivo)
                            },
                            onReintentar = { ajusteInventarioViewModel.reintentar() },
                            onCorregir = { ajusteInventarioViewModel.limpiarError() },
                            onCerrarRegistro = { volverUnNivel() },
                            onConfigurarAccionGuardar = { puede, accion ->
                                puedeGuardarAccion = puede
                                accionGuardar = accion
                            }
                        )
                    }
                }

                // Banner de Confirmación Exitosa Transitoria con Animación Fluida (R18, F7)
                androidx.compose.animation.AnimatedVisibility(
                    visible = estado.exito,
                    enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.92f),
                    exit = fadeOut(tween(160)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = FDColors.Background.copy(alpha = 0.96f)
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FDLottieFeedback(
                                    resId = com.app.administradorfarmadon.R.raw.anim_exito,
                                    isLoop = false,
                                    size = 100.dp
                                )
                                Text(
                                    text = modo.etiquetaExito,
                                    style = FDType.Heading3.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    text = "El balance de lotes y el Kardex han sido actualizados con éxito en tiempo real.",
                                    style = FDType.BodySmall.copy(fontSize = 12.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Decide si se puede volver mientras hay una operación en curso.
 *
 * No se vuelve durante el guardado ni con el éxito en pantalla: volver ahí
 * cortaría la operación o escondería su resultado.
 *
 * @param procesando Verdadero mientras se guarda.
 * @param exito Verdadero cuando el éxito está en pantalla.
 * @return Verdadero cuando volver es seguro.
 */
internal fun puedeVolverDuranteOperacion(procesando: Boolean, exito: Boolean): Boolean =
    !procesando && !exito

/**
 * Aviso cuando la persona toca volver durante un guardado.
 *
 * Explica por qué no pasó nada y qué hacer (esperar a que se confirme),
 * en lenguaje de persona.
 *
 * @return Mensaje listo para mostrar en el aviso.
 */
internal fun mensajeVolverDuranteGuardado(): String =
    "Espera a que termine el guardado y se confirme el resultado antes de volver."

