package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.EstadoGuardadoProducto

/**
 * Panel de confirmación del guardado: verificando, éxito o error con
 * reintento.
 *
 * El reposo (IDLE) NO se dibuja aquí: el formulario es la pantalla y la guía
 * de lo que falta vive en la barra inferior y en la vista previa. Este panel
 * solo aparece cuando hay un resultado que contar.
 *
 * @param state Estado único de la pantalla de crear producto.
 * @param onRegistrarOtro Aviso para crear otro producto.
 * @param onSalir Aviso para volver al inventario.
 * @param onReintentar Aviso para reintentar el guardado.
 * @param onEditar Aviso para volver a la ficha tras un error.
 * @param onPrecioChange Aviso cuando cambia el texto del precio.
 * @param onGuardarPrecio Aviso para guardar el precio inicial.
 * @param onCargarStockInicial Aviso para abrir la entrada de stock inicial sin factura.
 * @param esOrigenRecepcion true si el alta nació de una factura de recepción.
 * @param modifier Modificador del panel.
 */
@Composable
fun CrearResumenPanel(
    state: CrearProductoUiState,
    onRegistrarOtro: () -> Unit,
    onSalir: () -> Unit,
    onReintentar: () -> Unit,
    onEditar: () -> Unit,
    onCancelarGuardado: (() -> Unit)? = null,
    onPrecioChange: (String) -> Unit = {},
    onGuardarPrecio: () -> Unit = {},
    onCargarStockInicial: (String) -> Unit = {},
    esOrigenRecepcion: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            AnimatedContent(
                targetState = state.estadoGuardado,
                transitionSpec = {
                    (
                        fadeIn(animationSpec = tween(260)) +
                            slideInVertically(animationSpec = tween(300)) { alto -> alto / 14 }
                        ) togetherWith fadeOut(animationSpec = tween(160))
                },
                label = "EstadoGuardadoTransicion"
            ) { estado ->
                when (estado) {
                    // El reposo dibuja el formulario, no este panel. La rama
                    // existe solo porque el enum la contempla.
                    EstadoGuardadoProducto.IDLE -> Unit

                    EstadoGuardadoProducto.GUARDANDO -> {
                        PanelVerificacionGuardado(
                            nombre = state.nombre,
                            fasesCompletadas = state.fasesCompletadas,
                            faseActual = state.faseVerificacionActual,
                            onCancelarGuardado = onCancelarGuardado
                        )
                    }

                    EstadoGuardadoProducto.EXITO -> {
                        EstadoExitoPanel(
                            productoNombre = state.productoGuardadoNombre.ifBlank { state.nombre },
                            presentacionDetalle = state.presentacionGuardadaDetalle,
                            yaExistia = state.productoYaExistia,
                            codigoBarras = state.codigoBarras,
                            categoriaNombre = state.categoriaNombre,
                            onRegistrarOtro = onRegistrarOtro,
                            onSalir = onSalir,
                            precioTexto = state.precioVentaTexto,
                            precioGuardado = state.precioGuardado,
                            precioFijado = state.precioFijado,
                            guardandoPrecio = state.guardandoPrecio,
                            mensajeErrorPrecio = state.mensajeErrorPrecio,
                            onPrecioChange = onPrecioChange,
                            onGuardarPrecio = onGuardarPrecio,
                            onCargarStock = {
                                state.productoGuardadoId
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let(onCargarStockInicial)
                            },
                            esOrigenRecepcion = esOrigenRecepcion
                        )
                    }

                    EstadoGuardadoProducto.ERROR -> {
                        EstadoErrorPanel(
                            mensajeError = state.mensajeErrorGuardado ?: "No se pudo guardar el producto.",
                            fasesCompletadas = state.fasesCompletadas,
                            faseFallida = state.faseFallida,
                            onReintentar = onReintentar,
                            onEditar = onEditar,
                            permiteReintentar = state.errorPermiteReintentar
                        )
                    }
                }
            }
        }
    }
}
