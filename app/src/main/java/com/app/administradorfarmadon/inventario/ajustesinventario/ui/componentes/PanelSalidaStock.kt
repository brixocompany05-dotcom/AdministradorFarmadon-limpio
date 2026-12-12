package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.logica.CapturaPresentaciones
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.logica.OrdenLotesFefo
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BannerAlertaAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CajaComparacionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EscenarioAccionLote6436
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaResumenAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.GridMotivosAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MotivoAccionCardItem
import com.app.administradorfarmadon.inventario.compartido.ui.apple.OverlayExitoAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PillRapidaAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.StepperCantidadLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.formatearCantidadCompactaLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.AlertOctagon
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.ArrowUpRight
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Clock
import compose.icons.feathericons.Package

/**
 * Tarjeta de un motivo de salida. Se elige con un toque y queda marcada.
 *
 * @param motivo Motivo a mostrar.
 * @param seleccionado Verdadero si es el elegido.
 * @param habilitado Verdadero si se puede tocar.
 * @param onClick Aviso al elegirlo.
 */
@Composable
private fun TileMotivoSalida(
    motivo: MotivoSalidaItem,
    seleccionado: Boolean,
    habilitado: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (seleccionado) {
            EstiloApple.acento.copy(alpha = 0.10f)
        } else {
            EstiloApple.fondoPista
        },
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (seleccionado) 1.4.dp else 0.5.dp,
            color = if (seleccionado) {
                EstiloApple.acento.copy(alpha = 0.55f)
            } else {
                EstiloApple.separador
            }
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = habilitado, onClick = onClick)
    ) {
        // Solo título: ningún ícono repetido que no diferencia.
        Text(
            text = motivo.titulo,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.5.sp,
                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        )
    }
}

/**
 * Motivo de una salida física por merma o pérdida.
 *
 * @param tipo Código canónico que entiende la puerta de guardado.
 * @param titulo Nombre visible.
 * @param descripcion Explicación breve.
 */
data class MotivoSalidaItem(
    val tipo: String,
    val titulo: String,
    val descripcion: String
)

/**
 * Motivos de una salida física.
 *
 * El "error de conteo" no es una merma: cuadrar el estante tiene su propia
 * tarea (Ajustar stock), que decide sola si resta o suma (R25).
 */
private val MOTIVOS_SALIDA = listOf(
    MotivoSalidaItem(
        tipo = "MERMA",
        titulo = "Envase roto",
        descripcion = "Se quebró o derramó"
    ),
    MotivoSalidaItem(
        tipo = "MERMA",
        titulo = "Mal estado",
        descripcion = "Dañado o maltratado"
    ),
    MotivoSalidaItem(
        tipo = "MERMA",
        titulo = "Vencido",
        descripcion = "Pasó su fecha límite"
    ),
    MotivoSalidaItem(
        tipo = "PERDIDA",
        titulo = "Extraviado",
        descripcion = "Falta física en tienda"
    )
)

/**
 * Salida física de stock como panel flotante de iPadOS.
 *
 * La persona elige el motivo con un toque, ve el lote real del que sale y
 * escribe la cantidad en las presentaciones de su producto (caja, blíster,
 * tableta; botella o ml). El panel nunca deja restar más de lo disponible y
 * muestra en todo momento cuánto quedará.
 *
 * @param producto Ficha viva del producto.
 * @param loteInicial Lote señalado por la ficha o por una alerta.
 * @param procesando Verdadero mientras hay un guardado en vuelo.
 * @param mensajeError Causa real del último fallo.
 * @param reintentoDisponible Verdadero si reintentar es seguro.
 * @param errorRequiereReabrir Verdadero si el fallo exige cerrar.
 * @param onRegistrarSalida Guardado canónico de la salida.
 * @param onReintentar Repite el último intento con su misma identidad.
 * @param onCorregir Limpia el error para cambiar los datos.
 * @param onCerrarRegistro Vuelve a la ficha.
 * @param exito Verdadero cuando la nube ya confirmó la salida.
 * @param modifier Modificador del panel.
 */
@Composable
fun PanelSalidaStock(
    producto: MoldeProductos,
    loteInicial: LoteProducto? = null,
    procesando: Boolean,
    mensajeError: String?,
    reintentoDisponible: Boolean,
    errorRequiereReabrir: Boolean,
    onRegistrarSalida: (loteNumero: String, cantidad: Double, tipo: String, motivo: String) -> Unit,
    onReintentar: () -> Unit,
    onCorregir: () -> Unit,
    onCerrarRegistro: () -> Unit,
    exito: Boolean = false,
    embebido: Boolean = false,
    modifier: Modifier = Modifier
) {
    // Salida por cada lote en contexto (BRIXO): el lote llega del inspector;
    // no hay selector global que cambiar de lote dentro del registro.
    val loteSeleccionado = remember(producto.lotes, loteInicial) {
        val clave = loteInicial?.claveIdentidad
        if (clave != null) {
            producto.lotes.values.firstOrNull { it.claveIdentidad == clave } ?: loteInicial
        } else {
            null
        }
    }
    var avisoLote by remember { mutableStateOf<String?>(null) }
    val disponibleLote = loteSeleccionado?.let { it.cantidad + it.cantidadBloqueada } ?: 0.0
    val lenguaje = remember(producto) { LenguajeProducto(producto) }
    val fichaIncompleta = remember(producto) {
        val contenido = producto.contenido.trim().replace(',', '.').toDoubleOrNull()
        producto.empaque.isBlank() ||
            ((contenido == null || contenido <= 0.0) &&
                producto.presentaciones.none { it.cantidad > 0.0 })
    }

    var captura by remember(producto.indice, loteInicial?.claveIdentidad) {
        mutableStateOf(CapturaPresentaciones.de(lenguaje, disponibleLote, incluirSoloConteo = false))
    }
    var motivoSeleccionado by remember(producto.indice) { mutableStateOf<MotivoSalidaItem?>(null) }
    var nota by remember(producto.indice) { mutableStateOf("") }

    // El lote en contexto es derivado (inspector + ficha viva, UDF): no hay
    // copia local ni sincronización manual. Si desapareció, se avisa sin
    // cambiar de lote en silencio (R14/R26).
    LaunchedEffect(loteInicial?.claveIdentidad, loteSeleccionado == null) {
        if (loteSeleccionado == null) {
            avisoLote = if (loteInicial == null) {
                "Abrí este registro desde un lote para salir stock."
            } else {
                "El lote de este registro ya no está disponible. Cerrá y volvé a abrirlo."
            }
        } else if (avisoLote?.contains("ya no está disponible") == true) {
            avisoLote = null
        }
    }

    // La cantidad nunca queda por encima del stock real del lote.
    LaunchedEffect(loteInicial?.claveIdentidad, disponibleLote) {
        val limitada = captura.limitarA(disponibleLote)
        if (limitada.totalCajas < captura.totalCajas - 0.0001) {
            avisoLote = "El lote cambió: ahora hay " +
                "${FormatoCantidadInventario.formatear(disponibleLote, producto)}. " +
                "Ajustamos la cantidad a lo disponible."
        }
        captura = limitada
    }

    val puedeGuardar = loteSeleccionado != null &&
        motivoSeleccionado != null &&
        captura.hayCaptura &&
        !captura.excedeMaximo &&
        !procesando

    val cuarentenaLote = loteSeleccionado?.cantidadBloqueada ?: 0.0
    // El handler canónico descuenta primero la cuarentena en una merma. La
    // pantalla debe decirlo para que la persona sepa de dónde sale el stock.
    val descuentaCuarentena = cuarentenaLote > 0.001 &&
        motivoSeleccionado?.tipo.equals("MERMA", ignoreCase = true)

    val hayCambiosPendientes = motivoSeleccionado != null ||
        captura.hayCaptura ||
        nota.isNotBlank()

    val saldoRestante = (disponibleLote - captura.totalCajas).coerceAtLeast(0.0)

    val ejecutarSalida: () -> Unit = {
        val lote = loteSeleccionado
        val motivo = motivoSeleccionado
        if (lote != null && motivo != null && puedeGuardar) {
            val justificacion = if (nota.trim().isNotBlank()) {
                "${motivo.titulo}: ${nota.trim()}"
            } else {
                "${motivo.titulo} (${motivo.descripcion})"
            }
            onRegistrarSalida(
                lote.numero.trim().uppercase(),
                captura.totalCajas,
                motivo.tipo,
                justificacion
            )
        }
    }

    val etiquetaAccion = if (captura.hayCaptura) {
        "Sacar ${captura.textoCaptura()}"
    } else {
        "Sacar stock"
    }

    val subtitulo = if (embebido) {
        buildString {
            append("Lote ")
            append(loteSeleccionado?.numero?.ifBlank { "sin número" } ?: "sin número")
            append(" · ")
            append(FormatoCantidadInventario.formatear(disponibleLote, producto))
            append(" en el lote")
        }
    } else {
        buildString {
            append(producto.nombre)
            loteSeleccionado?.let { lote ->
                append(" · lote ${lote.numero}")
                if (lote.vencimiento.isNotBlank()) append(" · vence ${lote.vencimiento}")
            }
        }
    }

    val resumenSalida: @Composable () -> Unit = {
        if (embebido) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quedará en el lote",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = FormatoCantidadInventario.formatear(saldoRestante, producto),
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary
                    )
                }
                if (descuentaCuarentena) {
                    Text(
                        text = "Se descuenta primero de la cuarentena.",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = EstiloApple.ambar
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total en el lote",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = FormatoCantidadInventario.formatear(disponibleLote, producto),
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                }
                if (cuarentenaLote > 0.001) {
                    Text(
                        text = "Incluye ${FormatoCantidadInventario.formatear(cuarentenaLote, producto)} en cuarentena.",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary
                    )
                    if (descuentaCuarentena) {
                        Text(
                            text = "Con este motivo, se descuenta primero de la cuarentena.",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = EstiloApple.ambar
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quedará",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = FormatoCantidadInventario.formatear(saldoRestante, producto),
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary
                    )
                }
                if (captura.hayCaptura && loteSeleccionado != null) {
                    AvisoBajaSalida(
                        texto = "Se dará de baja ${captura.textoCaptura()} del lote " +
                            "${loteSeleccionado.numero.ifBlank { "sin número" }}."
                    )
                }
            }
        }
    }

    if (embebido && loteSeleccionado != null) {
        var indicePresentacion by remember(loteSeleccionado.claveIdentidad) { mutableStateOf(0) }
        val indice = indicePresentacion.coerceIn(0, (captura.filas.size - 1).coerceAtLeast(0))
        val filaActual = captura.filas.getOrNull(indice)
        val cantActual = filaActual?.let { captura.textoValor(indice).toDoubleOrNull() } ?: 0.0
        val etiquetaSingular = filaActual?.etiqueta ?: lenguaje.empaqueMaster.ifBlank { "unidad" }
        val etiquetaPlural = FormatoCantidadInventario.pluralizarUnidad(etiquetaSingular)
        val puedeSumar = filaActual != null && captura.ajustar(indice, 1.0).let { siguiente ->
            siguiente.totalCajas <= disponibleLote + 0.0001 &&
                siguiente.totalCajas > captura.totalCajas
        }
        val motivosSalidaCards = remember {
            listOf(
                MotivoAccionCardItem("Envase roto", "Envase roto", FeatherIcons.AlertOctagon, "Se quebró o derramó"),
                MotivoAccionCardItem("Mal estado", "Mal estado", FeatherIcons.AlertTriangle, "Dañado o maltratado"),
                MotivoAccionCardItem("Vencido", "Vencido", FeatherIcons.Clock, "Pasó su fecha límite"),
                MotivoAccionCardItem("Extraviado", "Extraviado", FeatherIcons.Package, "Falta física en tienda")
            )
        }
        val subtituloLote = buildString {
            append(producto.nombre)
            append(" · Lote ")
            append(loteSeleccionado.numero.ifBlank { "sin número" })
        }

        Box(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                CabeceraAccionLoteApple(
                    titulo = "Sacar stock",
                    subtitulo = subtituloLote,
                    procesando = procesando,
                    tutorialId = "lote_sacar_stock",
                    onVolver = onCerrarRegistro
                )

                EscenarioAccionLote6436(
                    modifier = Modifier.weight(1f),
                    panelIzquierdo = { modCol ->
                        Column(
                            modifier = modCol,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            TarjetaAccionLoteApple {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Elige el motivo",
                                        style = EstiloApple.tituloSeccion.copy(
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = EstiloApple.textoTitulo
                                    )
                                    Text(
                                        text = "Elige una opción en un toque",
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                        color = EstiloApple.textoSecundario
                                    )
                                }

                                GridMotivosAccionLote(
                                    motivos = motivosSalidaCards,
                                    seleccionadoId = motivoSeleccionado?.titulo.orEmpty(),
                                    colorAcento = EstiloApple.acento,
                                    habilitado = !procesando && !exito,
                                    onSeleccionar = { card ->
                                        motivoSeleccionado = MOTIVOS_SALIDA.firstOrNull { it.titulo == card.id }
                                    }
                                )
                            }

                            AnimatedVisibility(
                                visible = motivoSeleccionado != null && disponibleLote > 0.0001,
                                enter = fadeIn(tween(220)) + expandVertically(tween(260, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
                            ) {
                                TarjetaAccionLoteApple(modifier = Modifier.fillMaxWidth()) {
                                    StepperCantidadLoteApple(
                                        titulo = "2 · ¿Cuántas unidades sacas?",
                                        subtitulo = "Máximo disponible en este lote: ${FormatoCantidadInventario.formatear(disponibleLote, producto)}",
                                        etiquetaBadge = etiquetaSingular,
                                        captura = captura,
                                        indiceSeleccionado = indice,
                                        onSeleccionarPresentacion = { indicePresentacion = it },
                                        habilitado = !procesando && !exito,
                                        puedeRestar = cantActual > 0.0001,
                                        puedeSumar = puedeSumar,
                                        onMenos = { captura = captura.ajustar(indice, -1.0) },
                                        onMas = { captura = captura.ajustar(indice, 1.0) },
                                        onValorTexto = { texto ->
                                            captura = captura.conCantidad(indice, texto.toDoubleOrNull() ?: 0.0).limitarA(disponibleLote)
                                        },
                                        etiquetaUnidad = "$etiquetaPlural a retirar",
                                        colorAcento = EstiloApple.acento,
                                        botonesRapidos = {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                if (disponibleLote >= 2.0) {
                                                    val mitad = kotlin.math.floor(disponibleLote / 2.0)
                                                    PillRapidaAccionLote(
                                                        texto = "Mitad (${formatearCantidadCompactaLote(mitad)})",
                                                        habilitado = !procesando && !exito,
                                                        onClick = {
                                                            captura = CapturaPresentaciones.de(lenguaje, disponibleLote, incluirSoloConteo = false)
                                                                .conCantidad(indice, mitad)
                                                                .limitarA(disponibleLote)
                                                        }
                                                    )
                                                }
                                                PillRapidaAccionLote(
                                                    texto = "Sacar todo",
                                                    icono = FeatherIcons.ArrowUpRight,
                                                    habilitado = !procesando && !exito && disponibleLote > 0.0001,
                                                    onClick = {
                                                        captura = CapturaPresentaciones.de(lenguaje, disponibleLote, incluirSoloConteo = false)
                                                            .capturarTodo()
                                                    }
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    },
                    panelDerecho = { modCol ->
                        TarjetaAccionLoteApple(modifier = modCol) {
                            Text(
                                text = "Impacto en el lote",
                                style = EstiloApple.tituloSeccion.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.textoTitulo
                            )

                            val (enLoteValor, enLoteUnidad) = FormatoCantidadInventario.formatearResumenVisual(disponibleLote, producto)
                            val (quedaraValor, quedaraUnidad) = FormatoCantidadInventario.formatearResumenVisual(saldoRestante, producto)
                            CajaComparacionLoteApple(
                                izqEtiqueta = "En lote",
                                izqValor = enLoteValor,
                                izqUnidad = enLoteUnidad,
                                derEtiqueta = "Quedará",
                                derValor = quedaraValor,
                                derUnidad = quedaraUnidad,
                                colorDerecho = if (saldoRestante <= 0.001 && captura.hayCaptura) EstiloApple.ambar else EstiloApple.textoTitulo
                            )

                            Surface(
                                color = EstiloApple.fondoPista.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    FilaResumenAccionLote(
                                        etiqueta = "Motivo elegido",
                                        valor = motivoSeleccionado?.titulo ?: "Sin elegir",
                                        colorValor = if (motivoSeleccionado == null) EstiloApple.textoMuted else EstiloApple.textoTitulo
                                    )
                                    androidx.compose.material3.HorizontalDivider(
                                        color = EstiloApple.bordeTarjeta,
                                        thickness = 0.5.dp
                                    )
                                    FilaResumenAccionLote(
                                        etiqueta = "Cantidad a sacar",
                                        valor = if (captura.hayCaptura) captura.textoCaptura() else "0 ${FormatoCantidadInventario.pluralizarUnidad(lenguaje.empaqueMaster)}"
                                    )
                                }
                            }

                            if (saldoRestante <= 0.001 && captura.hayCaptura) {
                                BannerAlertaAccionLote(
                                    icono = FeatherIcons.AlertCircle,
                                    texto = "Este lote quedará en 0 tras confirmar la salida.",
                                    color = EstiloApple.ambar
                                )
                            }

                            if (descuentaCuarentena) {
                                BannerAlertaAccionLote(
                                    icono = FeatherIcons.AlertCircle,
                                    texto = "Se descuenta primero de las unidades en cuarentena.",
                                    color = EstiloApple.ambar
                                )
                            }

                            mensajeError?.let { err ->
                                AvisoErrorAjuste(
                                    mensaje = err,
                                    reintentoDisponible = reintentoDisponible,
                                    errorRequiereReabrir = errorRequiereReabrir,
                                    puedeElegirOtroLote = false,
                                    procesando = procesando,
                                    onReintentar = onReintentar,
                                    onCorregir = onCorregir,
                                    onElegirOtroLote = { onCorregir() },
                                    onCerrar = onCerrarRegistro
                                )
                            }

                            Spacer(modifier = Modifier.weight(1f, fill = true))

                            BotonPastilla(
                                texto = if (procesando) "Registrando…" else etiquetaAccion,
                                icono = FeatherIcons.ArrowUpRight,
                                principal = true,
                                habilitado = puedeGuardar,
                                cargando = procesando,
                                onClick = ejecutarSalida,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bounceClick()
                            )
                        }
                    }
                )
            }

            OverlayExitoAccionLote(
                visible = exito,
                tipo = TipoAnimacionAccionLote.SACAR_STOCK,
                detalle = if (captura.hayCaptura) {
                    "${captura.textoCaptura()} retiradas (${motivoSeleccionado?.titulo ?: "Salida"})"
                } else {
                    TipoAnimacionAccionLote.SACAR_STOCK.subtituloDefault
                },
                modifier = Modifier.matchParentSize(),
                onAnimacionTerminada = onCerrarRegistro
            )
        }
        return
    }

    MarcoPanelStock(
        titulo = "Sacar stock",
        subtitulo = subtitulo,
        icono = Icons.Default.Inventory2,
        colorIcono = EstiloApple.acento,
        procesando = procesando,
        exito = exito,
        tituloExito = "Salida registrada",
        detalleExito = "El stock y el Kardex ya están actualizados.",
        hayCambiosPendientes = hayCambiosPendientes,
        tituloDescarte = "¿Descartar esta salida?",
        mensajeDescarte = "Elegiste un motivo o escribiste una cantidad. Si sales ahora, " +
            "la salida no se registrará y esos datos se perderán.",
        etiquetaAccion = etiquetaAccion,
        habilitadoAccion = puedeGuardar,
        accion = ejecutarSalida,
        onCerrar = onCerrarRegistro,
        modifier = modifier,
        embebido = embebido,
        resumen = resumenSalida
    ) {
        mensajeError?.let { err ->
            AvisoErrorAjuste(
                mensaje = err,
                reintentoDisponible = reintentoDisponible,
                errorRequiereReabrir = errorRequiereReabrir,
                puedeElegirOtroLote = false,
                procesando = procesando,
                onReintentar = onReintentar,
                onCorregir = onCorregir,
                onElegirOtroLote = { onCorregir() },
                onCerrar = onCerrarRegistro
            )
        }

        if (loteSeleccionado == null) {
            EstadoSinLotesSalida()
            return@MarcoPanelStock
        }

        if (embebido) {
            SalidaStockCompacta(
                producto = producto,
                lote = loteSeleccionado,
                captura = captura,
                motivoSeleccionado = motivoSeleccionado,
                disponible = disponibleLote,
                fichaIncompleta = fichaIncompleta,
                habilitado = !procesando,
                onMotivo = { motivoSeleccionado = it },
                onMenos = { indice -> captura = captura.ajustar(indice, -1.0) },
                onMas = { indice -> captura = captura.ajustar(indice, 1.0) }
            )
        } else {
        val contenidoIzquierdo: @Composable ColumnScope.() -> Unit = {
            TarjetaGrupo {
                // Motivos visibles de una vez: se elige con un toque, sin
                // desplegables que puedan quedar sin responder.
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MOTIVOS_SALIDA.chunked(2).forEach { fila ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            fila.forEach { motivo ->
                                TileMotivoSalida(
                                    motivo = motivo,
                                    seleccionado = motivo.titulo == motivoSeleccionado?.titulo,
                                    habilitado = !procesando,
                                    modifier = Modifier.weight(1f),
                                    onClick = { motivoSeleccionado = motivo }
                                )
                            }
                            if (fila.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                SeparadorFino()

                FilaNotaStock(
                    nota = nota,
                    habilitado = !procesando,
                    placeholder = "Opcional: detalle de lo ocurrido…",
                    onNotaChange = { nota = it }
                )
            }

            avisoLote?.let { aviso ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = EstiloApple.ambar,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = aviso,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        val contenidoDerecho: @Composable ColumnScope.() -> Unit = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EtiquetaSeccionPanel("¿Cuánto sale?")
                if (disponibleLote > 0.0001) {
                    Text(
                        text = "Todo lo que cabe",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.acento,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .toqueApple(enabled = !procesando) {
                                captura = captura.capturarTodo()
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }

            TarjetaGrupo {
                captura.filas.forEachIndexed { indice, fila ->
                    if (indice > 0) SeparadorFino()
                    FilaCantidadCompacta(
                        fila = fila,
                        valorTexto = captura.textoValor(indice),
                        habilitado = !procesando,
                        onValor = { captura = captura.conCantidad(indice, it) },
                        onMenos = { captura = captura.ajustar(indice, -1.0) },
                        onMas = { captura = captura.ajustar(indice, 1.0) }
                    )
                }
            }

            if (fichaIncompleta) {
                AvisoNotaStock(
                    texto = "Esta ficha no tiene envase o contenido configurado. " +
                        "Cuenta envases completos; completa la ficha para usar su presentación real.",
                    icono = Icons.Outlined.Info,
                    colorIcono = EstiloApple.ambar
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 760.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1.05f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = contenidoIzquierdo
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = contenidoDerecho
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    contenidoIzquierdo()
                    contenidoDerecho()
                }
            }
        }
        }
    }
}

/**
 * Salida compacta dentro del inspector del lote.
 *
 * Presentaciones elegidas con pastillas y un contador grande para la activa:
 * cambiar de pastilla conserva lo ya capturado en las demás, así se puede
 * sacar, por ejemplo, una caja y dos blísteres en la misma salida. Debajo del
 * contador, una línea corta muestra la mezcla cuando hay más de una
 * presentación. Sin selector de otro lote, sin notas, sin campos de texto y
 * sin párrafos.
 *
 * @param producto Ficha del producto para formatear el saldo.
 * @param lote Lote abierto; reinicia la presentación activa al cambiar de lote.
 * @param captura Cantidades por presentación real.
 * @param motivoSeleccionado Motivo actual o nulo.
 * @param disponible Total físico del lote.
 * @param fichaIncompleta Verdadero si falta envase o contenido.
 * @param habilitado Permite editar.
 * @param onMotivo Elige el motivo.
 * @param onMenos Resta una unidad.
 * @param onMas Suma una unidad.
 */
@Composable
private fun SalidaStockCompacta(
    producto: MoldeProductos,
    lote: LoteProducto?,
    captura: CapturaPresentaciones,
    motivoSeleccionado: MotivoSalidaItem?,
    disponible: Double,
    fichaIncompleta: Boolean,
    habilitado: Boolean,
    onMotivo: (MotivoSalidaItem) -> Unit,
    onMenos: (Int) -> Unit,
    onMas: (Int) -> Unit
) {
    var indiceSeleccionado by remember(producto.indice, lote?.claveIdentidad) {
        mutableStateOf(0)
    }
    val indice = indiceSeleccionado.coerceIn(0, (captura.filas.size - 1).coerceAtLeast(0))
    val fila = captura.filas.getOrNull(indice)
    val textoCantidad = fila?.let { captura.textoValor(indice) } ?: "0"
    val cantidad = textoCantidad.toDoubleOrNull() ?: 0.0
    val puedeRestar = cantidad > 0.0001
    val puedeSumar = fila != null && captura.ajustar(indice, 1.0).let { siguiente ->
        siguiente.totalCajas <= disponible + 0.0001 &&
            siguiente.totalCajas > captura.totalCajas
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        EtiquetaSeccionPanel("Motivo")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MOTIVOS_SALIDA.forEach { motivo ->
                val seleccionado = motivo.titulo == motivoSeleccionado?.titulo
                Surface(
                    color = if (seleccionado) {
                        EstiloApple.acento.copy(alpha = 0.12f)
                    } else {
                        EstiloApple.fondoPista
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        0.5.dp,
                        if (seleccionado) {
                            EstiloApple.acento.copy(alpha = 0.45f)
                        } else {
                            EstiloApple.separador
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = habilitado) { onMotivo(motivo) }
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = motivo.titulo,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (seleccionado) EstiloApple.acento else FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        EtiquetaSeccionPanel("Qué se saca")

        SelectorPresentacionCompacta(
            captura = captura,
            indiceSeleccionado = indice,
            habilitado = habilitado,
            onSeleccionar = { indiceSeleccionado = it }
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ContadorCantidadCompacto(
                fila = fila,
                valorTexto = textoCantidad,
                habilitado = habilitado,
                puedeRestar = puedeRestar,
                puedeSumar = puedeSumar,
                onMenos = { onMenos(indice) },
                onMas = { onMas(indice) }
            )

            DesgloseCapturaCompacto(captura = captura)
        }

        if (fichaIncompleta) {
            AvisoNotaStock(
                texto = "Ficha incompleta: cuenta envases completos.",
                icono = Icons.Outlined.Info,
                colorIcono = EstiloApple.ambar
            )
        }
    }
}

/**
 * Estado vacío honesto: no hay unidades físicas para dar de baja.
 */
@Composable
private fun EstadoSinLotesSalida() {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Inventory2,
                contentDescription = null,
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "Este producto no tiene existencias físicas activas en ningún lote para dar de baja.",
                style = FDType.BodySmall,
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Aviso de la baja exacta que quedará registrada.
 */
@Composable
private fun AvisoBajaSalida(texto: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = EstiloApple.ambar,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(15.dp)
        )
        Text(
            text = texto,
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Aviso de error de guardado con salidas REALES (R3, R19).
 *
 * Un rechazo definitivo no ofrece Reintentar, porque repetiría el mismo
 * rechazo: ofrece corregir los datos, elegir otro lote o cerrar el registro.
 * Reintentar queda reservado para fallos de red o respuestas sin confirmar.
 *
 * @param mensaje Causa real en palabras simples.
 * @param reintentoDisponible Verdadero si reintentar con la misma identidad es seguro.
 * @param errorRequiereReabrir Verdadero si el fallo exige cerrar y volver a empezar.
 * @param puedeElegirOtroLote Verdadero si hay más de un lote con stock.
 * @param procesando Verdadero mientras hay un guardado en vuelo.
 * @param onReintentar Repite el intento con la misma identidad.
 * @param onCorregir Limpia el error para cambiar los datos.
 * @param onElegirOtroLote Limpia el error y permite elegir otro lote.
 * @param onCerrar Vuelve a la ficha.
 * @param modifier Modificador del contenedor.
 */
@Composable
internal fun AvisoErrorAjuste(
    mensaje: String,
    reintentoDisponible: Boolean,
    errorRequiereReabrir: Boolean,
    puedeElegirOtroLote: Boolean,
    procesando: Boolean,
    onReintentar: () -> Unit,
    onCorregir: () -> Unit,
    onElegirOtroLote: () -> Unit,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = FDColors.Error.copy(alpha = 0.1f),
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = FDColors.Error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = mensaje,
                    style = FDType.BodySmall.copy(color = FDColors.TextPrimary),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    reintentoDisponible -> BotonPastilla(
                        texto = "Reintentar",
                        onClick = onReintentar,
                        habilitado = !procesando,
                        destacado = true
                    )
                    errorRequiereReabrir -> BotonPastilla(
                        texto = "Cerrar",
                        onClick = onCerrar,
                        destacado = true
                    )
                    else -> {
                        BotonPastilla(
                            texto = "Corregir",
                            onClick = onCorregir,
                            destacado = true
                        )
                        if (puedeElegirOtroLote) {
                            BotonPastilla(
                                texto = "Elegir otro lote",
                                onClick = onElegirOtroLote
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Cantidad inicial de una salida: una unidad si alcanza, o todo lo disponible
 * cuando el lote tiene menos de una unidad física.
 *
 * @param disponible Total físico del lote (disponible + cuarentena).
 * @return Cantidad inicial válida y nunca mayor al stock real.
 */
internal fun cantidadInicialSalida(disponible: Double): Double =
    if (disponible >= 1.0) 1.0 else if (disponible > 0.0) disponible else 0.0

/**
 * Nombre del empaque para los textos de la salida, nunca vacío.
 *
 * @param producto Ficha del producto.
 * @param porDefecto Texto cuando el producto no trae empaque ni unidad base.
 * @return Empaque, unidad base o el texto por defecto.
 */
internal fun nombreEmpaqueSalida(producto: MoldeProductos, porDefecto: String = "unidades"): String =
    producto.empaque.ifBlank { producto.unidadBase }.ifBlank { porDefecto }
