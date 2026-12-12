package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compras.datos.CarritoReposicionDatos
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalisisGeminiDemanda
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnalizadorGeminiDemanda
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.DiagnosticoDemandaReal
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.OrigenProductoDemanda
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.VeredictoDemanda
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.sin

private sealed interface EstadoAccionDemanda {
    data object Propuesta : EstadoAccionDemanda
    data class Ejecutando(val paso: String) : EstadoAccionDemanda
    data class Completado(val resumen: String) : EstadoAccionDemanda
}

/**
 * Asistente en vivo de Demanda y Compras (2026 · Apple HIG + M3E):
 * detecta el origen real del producto, pregunta qué acción automática ejecutar
 * y la completa en 1 toque con animaciones GPU nativas.
 */
@Composable
internal fun AgenteDemandaVivoApple(
    producto: MoldeProductos,
    diagnostico: DiagnosticoDemandaReal,
    analisisGemini: AnalisisGeminiDemanda?,
    analizando: Boolean,
    proveedores: List<Proveedor>,
    cargandoProveedores: Boolean,
    asignandoProveedor: Boolean,
    onNecesitaProveedores: () -> Unit,
    onAsignarProveedor: (Proveedor) -> Unit,
    onAjustarPrecio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val carritoDatos = remember {
        CarritoReposicionDatos(com.app.administradorfarmadon.compartido.datos.FarmadonFirestore.db)
    }

    val veredictoActual = analisisGemini?.veredicto ?: diagnostico.veredicto
    val cantidadInicial = (analisisGemini?.cantidadSugerida ?: diagnostico.cantidadSugerida).coerceAtLeast(1)
    var cantidadPedido by remember(producto.indice, cantidadInicial) { mutableIntStateOf(cantidadInicial) }
    var forzarPedidoManual by remember(producto.indice) { mutableStateOf(false) }
    var estadoAccion by remember(producto.indice) {
        val armadoPrevio = AnalizadorGeminiDemanda.obtenerPedidoArmado(producto.indice, diagnostico)
        mutableStateOf<EstadoAccionDemanda>(
            if (armadoPrevio != null) EstadoAccionDemanda.Completado(armadoPrevio)
            else EstadoAccionDemanda.Propuesta
        )
    }
    var errorCarrito by remember(producto.indice) { mutableStateOf<String?>(null) }

    LaunchedEffect(producto.indice, diagnostico.proveedorDetectadoId) {
        if (diagnostico.proveedorId.isBlank() &&
            diagnostico.proveedorDetectadoNombre.isNotBlank() &&
            proveedores.isEmpty()
        ) {
            onNecesitaProveedores()
        }
    }

    val ejecutando = estadoAccion is EstadoAccionDemanda.Ejecutando
    val activoEnVivo = analizando || ejecutando

    val transicion = rememberInfiniteTransition(label = "agente_demanda")
    val pulso by transicion.animateFloat(
        initialValue = if (activoEnVivo) 0.90f else 0.96f,
        targetValue = if (activoEnVivo) 1.13f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (activoEnVivo) 680 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "demanda_pulso"
    )
    val faseOnda by transicion.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (activoEnVivo) 950 else 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "demanda_onda"
    )

    val cAzul = EstiloApple.acento
    val cVioleta = Color(0xFF8B5CF6)
    val (etiquetaEstado, colorEstado) = when {
        analizando -> "Analizando demanda" to cAzul
        veredictoActual == VeredictoDemanda.CONVIENE_PEDIR -> "Conviene pedir hoy" to cAzul
        veredictoActual == VeredictoDemanda.MARGEN_BAJO -> "Margen bajo" to EstiloApple.rojo
        veredictoActual == VeredictoDemanda.LENTO_O_RIESGO_VENCIMIENTO -> "No conviene pedir" to EstiloApple.ambar
        else -> "Stock suficiente" to EstiloApple.verde
    }

    val unidadSing = producto.inventarioPerfilUnidadSingular
        .ifBlank { producto.empaque }
        .ifBlank { producto.unidadBase }
        .ifBlank { "unidad" }
        .trim()
        .lowercase()
    val unidadPlur = FormatoCantidadInventario.pluralizarUnidad(unidadSing).lowercase()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cabecera viva del agente
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(modifier = Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .graphicsLayer { scaleX = pulso; scaleY = pulso }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(colorEstado.copy(alpha = 0.34f), cVioleta.copy(alpha = 0.14f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(cAzul, cVioleta))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colorEstado)
                    )
                    Text(
                        text = "Análisis de demanda",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = "· $etiquetaEstado",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = colorEstado,
                        maxLines = 1
                    )
                }

                AnimatedContent(
                    targetState = Triple(analizando, analisisGemini, diagnostico),
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
                    label = "demanda_texto"
                ) { (cargando, ia, local) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val titular = when {
                            cargando -> "Revisando ventas, ganancia real y vencimientos…"
                            ia != null -> ia.titularHumano
                            else -> local.titularLocal
                        }
                        val subtitulo = when {
                            cargando -> "Evaluando si conviene pedir o esperar."
                            ia != null -> ia.explicacionSimple
                            else -> local.detalleLocal
                        }
                        Text(
                            text = titular,
                            style = EstiloApple.tituloSeccion.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitulo,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .width(78.dp)
                    .height(20.dp)
            ) {
                val path = Path()
                val midY = size.height / 2f
                val pasos = 26
                for (i in 0..pasos) {
                    val t = i.toFloat() / pasos
                    val x = t * size.width
                    val env = sin(t * Math.PI).toFloat()
                    val amp = if (analizando) 8.dp.toPx() else 4.5.dp.toPx()
                    val y = midY + sin((t * 10f) - faseOnda) * amp * env
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(listOf(cAzul.copy(alpha = 0.35f), cVioleta, colorEstado)),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        // Bloque autónomo con pregunta directa, transparencia de acción y animación GPU 120fps
        if (!analizando && (veredictoActual == VeredictoDemanda.CONVIENE_PEDIR || forzarPedidoManual)) {
            val proveedorObjetivoId = diagnostico.proveedorId.ifBlank { diagnostico.proveedorDetectadoId }
            val proveedorObjetivoNombre = diagnostico.proveedorNombre.ifBlank { diagnostico.proveedorDetectadoNombre }
            val necesitaAsignarFicha = diagnostico.proveedorId.isBlank() && diagnostico.proveedorNombre.isBlank()
            val unidadTxt = if (cantidadPedido == 1) unidadSing else unidadPlur
            val costoEstimado = diagnostico.ultimoCostoReal?.let { it * cantidadPedido }

            fun ejecutarArmado(
                provId: String,
                provNombre: String,
                asignarProveedorPrimero: Proveedor? = null
            ) {
                if (estadoAccion !is EstadoAccionDemanda.Propuesta) return
                errorCarrito = null
                scope.launch {
                    if (asignarProveedorPrimero != null) {
                        estadoAccion = EstadoAccionDemanda.Ejecutando("Asignando a $provNombre como proveedor…")
                        onAsignarProveedor(asignarProveedorPrimero)
                        delay(280)
                    } else if (necesitaAsignarFicha && provNombre.isNotBlank()) {
                        val coincidente = proveedores.firstOrNull {
                            (provId.isNotBlank() && it.id == provId) ||
                                it.nombre.equals(provNombre, ignoreCase = true)
                        }
                        if (coincidente != null) {
                            estadoAccion = EstadoAccionDemanda.Ejecutando("Asignando a ${coincidente.nombre}…")
                            onAsignarProveedor(coincidente)
                            delay(280)
                        }
                    }

                    estadoAccion = EstadoAccionDemanda.Ejecutando("Armando pedido de $cantidadPedido $unidadTxt…")
                    val res = carritoDatos.guardarProductosCarrito(
                        proveedorNombre = provNombre.ifBlank { "Proveedor" },
                        cambios = mapOf(producto.indice to cantidadPedido),
                        usuarioId = SessionManager.idCajera,
                        usuarioNombre = SessionManager.nombreUsuario,
                        intentId = "dem_${producto.indice}_${UUID.randomUUID()}",
                        proveedorId = provId.takeIf { it.isNotBlank() }
                    )
                    if (res.isSuccess) {
                        val resumen = "$cantidadPedido $unidadTxt en el pedido de ${provNombre.ifBlank { "tu proveedor" }}"
                        AnalizadorGeminiDemanda.registrarPedidoArmado(producto.indice, diagnostico, resumen)
                        estadoAccion = EstadoAccionDemanda.Completado(resumen)
                    } else {
                        estadoAccion = EstadoAccionDemanda.Propuesta
                        errorCarrito = res.exceptionOrNull()?.localizedMessage ?: "No se pudo armar el pedido"
                    }
                }
            }

            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = estadoAccion,
                    transitionSpec = {
                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.97f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))) togetherWith
                            (fadeOut(tween(180)) + scaleOut(targetScale = 0.98f))
                    },
                    label = "estado_accion_demanda"
                ) { estado ->
                    when (estado) {
                        is EstadoAccionDemanda.Propuesta -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        val pregunta = analisisGemini?.preguntaAccion
                                            ?.takeIf { it.isNotBlank() }
                                            ?: diagnostico.preguntaAccionLocal
                                        Text(
                                            text = pregunta,
                                            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                                            color = FDColors.TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val transparencia = buildString {
                                            if (proveedorObjetivoNombre.isNotBlank()) {
                                                if (necesitaAsignarFicha) {
                                                    append("Al confirmar: asignaré a $proveedorObjetivoNombre y cargaré $cantidadPedido $unidadTxt")
                                                } else {
                                                    append("Al confirmar: cargaré $cantidadPedido $unidadTxt al pedido de $proveedorObjetivoNombre")
                                                }
                                            } else {
                                                append("Elige un proveedor: lo asignaré al producto y armaré el pedido de $cantidadPedido $unidadTxt")
                                            }
                                            if (costoEstimado != null && costoEstimado > 0.0) {
                                                append(" · est. ${MonedaHelper.formatearSimple(costoEstimado)}")
                                            }
                                        }
                                        Text(
                                            text = errorCarrito ?: transparencia,
                                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                            color = if (errorCarrito != null) EstiloApple.rojo else FDColors.TextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Stepper de cantidad editable
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(EstiloApple.fondoPista)
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = cantidadPedido > 1) {
                                                    cantidadPedido -= 1
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Remove,
                                                contentDescription = "Restar",
                                                tint = if (cantidadPedido > 1) FDColors.TextPrimary else FDColors.TextTertiary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = "$cantidadPedido",
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = cantidadPedido < 999) {
                                                    cantidadPedido += 1
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Sumar",
                                                tint = FDColors.TextPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    if (proveedorObjetivoId.isBlank() && proveedorObjetivoNombre.isBlank()) {
                                        AsignarProveedorRapido(
                                            proveedores = proveedores,
                                            cargando = cargandoProveedores,
                                            asignando = asignandoProveedor,
                                            onAbrir = onNecesitaProveedores,
                                            onElegir = { elegido ->
                                                ejecutarArmado(
                                                    provId = elegido.id,
                                                    provNombre = elegido.nombre,
                                                    asignarProveedorPrimero = elegido
                                                )
                                            },
                                            textoBoton = "Elegir proveedor y armar"
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .height(40.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(cAzul)
                                                .clickable {
                                                    ejecutarArmado(
                                                        provId = proveedorObjetivoId,
                                                        provNombre = proveedorObjetivoNombre
                                                    )
                                                }
                                                .padding(horizontal = 16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ShoppingCart,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "Confirmar y armar",
                                                    style = EstiloApple.cuerpoPequeno.copy(
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = Color.White,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        is EstadoAccionDemanda.Ejecutando -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CargaApple(size = 22.dp, strokeWidth = 2.4.dp, color = cAzul)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = estado.paso,
                                        style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                        color = FDColors.TextPrimary
                                    )
                                    Text(
                                        text = "Actualizando tu pedido en vivo…",
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                        }

                        is EstadoAccionDemanda.Completado -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CheckmarkAnimadoCanvas(color = EstiloApple.verde, size = 30.dp)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Listo · Pedido armado",
                                        style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                                        color = FDColors.TextPrimary
                                    )
                                    Text(
                                        text = estado.resumen,
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                        color = FDColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Edita en Pedidos",
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                    color = FDColors.TextTertiary
                                )
                            }
                        }
                    }
                }
            }
        } else if (!analizando && (veredictoActual == VeredictoDemanda.MARGEN_BAJO ||
            veredictoActual == VeredictoDemanda.LENTO_O_RIESGO_VENCIMIENTO)
        ) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val pregunta = analisisGemini?.preguntaAccion
                            ?.takeIf { it.isNotBlank() }
                            ?: diagnostico.preguntaAccionLocal
                        Text(
                            text = pregunta,
                            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Puedes ajustar el precio ahora o pedir de todas formas si lo necesitas.",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Pedir igual",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { forzarPedidoManual = true }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(50))
                            .background(cAzul)
                            .clickable { onAjustarPrecio() }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Ajustar precio",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, cAzul.copy(alpha = 0.30f), cVioleta.copy(alpha = 0.25f), Color.Transparent)
                    )
                )
        )
    }
}

@Composable
private fun CheckmarkAnimadoCanvas(
    color: Color,
    size: androidx.compose.ui.unit.Dp
) {
    var iniciado by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { iniciado = true }

    val escala by animateFloatAsState(
        targetValue = if (iniciado) 1f else 0.5f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "check_escala"
    )
    val progreso by animateFloatAsState(
        targetValue = if (iniciado) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "check_trazo"
    )

    Canvas(
        modifier = Modifier
            .size(size)
            .graphicsLayer { scaleX = escala; scaleY = escala }
    ) {
        drawCircle(color = color.copy(alpha = 0.14f))
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * progreso,
            useCenter = false,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )

        val w = this.size.width
        val h = this.size.height
        val p1 = Offset(w * 0.28f, h * 0.52f)
        val p2 = Offset(w * 0.44f, h * 0.67f)
        val p3 = Offset(w * 0.73f, h * 0.36f)

        val t = progreso
        val path = Path().apply {
            moveTo(p1.x, p1.y)
            if (t <= 0.45f) {
                val seg = (t / 0.45f).coerceIn(0f, 1f)
                lineTo(p1.x + (p2.x - p1.x) * seg, p1.y + (p2.y - p1.y) * seg)
            } else {
                lineTo(p2.x, p2.y)
                val seg = ((t - 0.45f) / 0.55f).coerceIn(0f, 1f)
                lineTo(p2.x + (p3.x - p2.x) * seg, p2.y + (p3.y - p2.y) * seg)
            }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
