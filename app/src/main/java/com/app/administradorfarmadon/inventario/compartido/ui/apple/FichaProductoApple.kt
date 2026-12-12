package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ALTURA_DOCK_VIORA_DP
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Piezas visuales de iOS de la ficha de producto (crear y editar).
 *
 * Dueño único del armazón de la ficha: barra superior con título grande,
 * grupos de tarjeta con filas etiquetadas, medidor de avance, barra de acción
 * inferior, avisos flotantes y alertas. Crear y Editar usan estas mismas
 * piezas, así que las dos pantallas se ven y se sienten como una sola
 * (R13: simetría exacta entre crear y editar).
 *
 * Todas las piezas usan los tokens de [EstiloApple]: ninguna lleva colores ni
 * medidas propias.
 */

/**
 * Barra superior de iOS para la ficha de producto.
 *
 * Como en iOS con título grande: la fila de arriba lleva "volver" (con a dónde
 * regresa) y la acción de la derecha; debajo va el título grande y su
 * subtítulo. Nada de recuadros ni barras escuras.
 *
 * @param titulo Título grande de la pantalla.
 * @param subtitulo Explicación corta bajo el título.
 * @param onVolver Aviso al tocar "volver".
 * @param modifier Modificador del contenedor.
 * @param textoVolver Nombre de la pantalla a la que se vuelve.
 * @param bloqueado true si la acción está en curso (el "volver" se apaga).
 * @param mostrarVolver false si la pantalla no tiene a dónde volver.
 * @param accionSuperior Acción de la derecha de la fila del título (píldora).
 * @param estado Estado o etiqueta de la derecha de la fila del subtítulo.
 */
@Composable
fun BarraFichaApple(
    titulo: String,
    subtitulo: String = "",
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    textoVolver: String = "Inventario",
    iconoVolver: ImageVector? = null,
    bloqueado: Boolean = false,
    mostrarVolver: Boolean = true,
    accionSuperior: (@Composable () -> Unit)? = null,
    estado: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EstiloApple.fondoAgrupado
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = if (subtitulo.isBlank()) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Fila 1: volver/cerrar + título grande + estado + acción.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = if (subtitulo.isBlank()) Alignment.CenterVertically else Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Volver de iOS: chevron o botón circular 'X' estilo tablet/móvil
                // Inmune al foco por hardware (pistola / teclado) para no disparar salida accidental (R26).
                if (mostrarVolver) {
                    if (iconoVolver != null && textoVolver.isBlank()) {
                        // Botón circular estilo modal iPad/tablet con icono 'X'
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .focusProperties { canFocus = false }
                                .clickable(enabled = !bloqueado) { onVolver() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconoVolver,
                                contentDescription = "Cerrar",
                                tint = if (bloqueado) FDColors.TextTertiary else FDColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .focusProperties { canFocus = false }
                                .clickable(enabled = !bloqueado) { onVolver() }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = iconoVolver ?: Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = if (bloqueado) FDColors.TextTertiary else EstiloApple.acento,
                                modifier = Modifier.size(17.dp)
                            )
                            if (textoVolver.isNotBlank()) {
                                Text(
                                    text = textoVolver,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 15.sp,
                                        color = if (bloqueado) FDColors.TextTertiary else EstiloApple.acento
                                    )
                                )
                            }
                        }
                    }
                }

                Text(
                    text = titulo,
                    style = EstiloApple.tituloGrande,
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (estado != null) {
                    estado()
                }

                if (accionSuperior != null) {
                    accionSuperior()
                }
            }

            // Fila 2: el subtítulo, solo su descripción.
            if (subtitulo.isNotBlank()) {
                Text(
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Grupo de iOS: título gris en mayúsculas arriba y tarjeta blanca con las
 * filas del grupo debajo.
 *
 * La tarjeta respira: su contenido lleva 16 dp de aire interior (como las
 * listas agrupadas de iOS), para que ningún rótulo ni campo quede pegado al
 * borde. El título del grupo vive fuera de la tarjeta, alineado con su borde.
 *
 * @param titulo Nombre del grupo.
 * @param modifier Modificador del contenedor.
 * @param descripcion Explicación corta bajo el título (opcional).
 * @param contenido Filas del grupo.
 */
@Composable
fun GrupoFichaApple(
    titulo: String,
    modifier: Modifier = Modifier,
    descripcion: String? = null,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = titulo.uppercase(),
            style = EstiloApple.tituloGrupo
        )
        if (!descripcion.isNullOrBlank()) {
            Text(
                text = descripcion,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextTertiary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        TarjetaGrupo {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                content = contenido
            )
        }
    }
}

/**
 * Fila de campo con el patrón de iOS: el nombre del campo arriba y el control
 * debajo, con el campo a todo el ancho.
 *
 * Nunca se ponen el título y el campo en la misma línea: competirían por el
 * ancho y el campo quedaría encerrado. Aquí el nombre va arriba (gris, corto)
 * y debajo el campo ocupa todo el ancho, cómodo de tocar y de escribir.
 *
 * Los campos que la persona ya cambió se marcan con la cápsula "Editado" a la
 * derecha del nombre, para que sepa qué tocará el guardado.
 *
 * @param etiqueta Nombre del campo.
 * @param modifier Modificador del contenedor.
 * @param requerido true si el campo es obligatorio (se marca con *).
 * @param modificado true si el valor de este campo cambió.
 * @param bloqueado true si el campo está fijo (no se puede tocar).
 * @param contenido Control del campo; recibe el modificador que debe usar.
 */
@Composable
fun FilaCampoApple(
    etiqueta: String,
    modifier: Modifier = Modifier,
    requerido: Boolean = false,
    modificado: Boolean = false,
    bloqueado: Boolean = false,
    contenido: @Composable (Modifier) -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (requerido) "$etiqueta *" else etiqueta,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (bloqueado) FDColors.TextTertiary else FDColors.TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (modificado) {
                Spacer(modifier = Modifier.width(8.dp))
                InsigniaCapsula(
                    texto = "Editado",
                    color = EstiloApple.ambar
                )
            }
        }

        contenido(Modifier.fillMaxWidth())
    }
}

/**
 * Fila de solo lectura con el patrón de iOS: etiqueta a la izquierda y valor a
 * la derecha. Se usa en el resumen de la ficha.
 *
 * @param etiqueta Nombre del dato.
 * @param valor Valor del dato.
 * @param modifier Modificador del contenedor.
 * @param icono Icono opcional a la izquierda de la etiqueta.
 * @param colorValor Color del valor (por ejemplo, rojo si es un problema).
 */
@Composable
fun FilaValorApple(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    colorValor: Color = FDColors.TextPrimary
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icono != null) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, color = FDColors.TextSecondary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colorValor
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Fila de dos campos lado a lado, como las formas de formulario de iPadOS.
 *
 * En una pantalla ancha los campos cortos (categoría, proveedor, envase…)
 * van en pareja en vez de uno por fila: así no quedan campos estirados y la
 * ficha se recorre menos.
 *
 * @param modifier Modificador del contenedor.
 * @param primero Contenido de la primera columna.
 * @param segundo Contenido de la segunda columna.
 */
@Composable
fun FilaDosCamposApple(
    modifier: Modifier = Modifier,
    primero: @Composable (Modifier) -> Unit,
    segundo: @Composable (Modifier) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        primero(Modifier.weight(1f))
        segundo(Modifier.weight(1f))
    }
}

/**
 * Fila de tres campos lado a lado (envase, contenido y unidad).
 *
 * @param modifier Modificador del contenedor.
 * @param primero Contenido de la primera columna.
 * @param segundo Contenido de la segunda columna.
 * @param tercero Contenido de la tercera columna.
 */
@Composable
fun FilaTresCamposApple(
    modifier: Modifier = Modifier,
    primero: @Composable (Modifier) -> Unit,
    segundo: @Composable (Modifier) -> Unit,
    tercero: @Composable (Modifier) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        primero(Modifier.weight(1f))
        segundo(Modifier.weight(1f))
        tercero(Modifier.weight(1f))
    }
}

/**
 * Separador de pelo entre dos filas de la ficha, con aire arriba y abajo.
 *
 * La línea sola, pegada al campo de arriba, se leía como parte del campo.
 * Con unos pocos píxeles de aire a cada lado, las filas respiran como en iOS.
 * No lleva sangría propia: la tarjeta ya deja 16 dp de aire interior, así que
 * la línea queda alineada con los rótulos.
 */
@Composable
fun SeparadorFichaApple() {
    LineaFina(
        modifier = Modifier.padding(
            top = 8.dp,
            bottom = 8.dp
        )
    )
}

/**
 * Medidor de avance de la ficha: una barra fina y una frase corta con lo que
 * falta. Sirve para que la persona sepa cuánto falta, sin regañar.
 *
 * @param completados Cuántos campos obligatorios ya están llenos.
 * @param total Cuántos campos obligatorios tiene la ficha.
 * @param modifier Modificador del contenedor.
 * @param detalle Frase que explica el siguiente paso (opcional).
 */
@Composable
fun ProgresoFichaApple(
    completados: Int,
    total: Int,
    modifier: Modifier = Modifier,
    detalle: String? = null
) {
    val totalSeguro = total.coerceAtLeast(1)
    val avance = (completados.toFloat() / totalSeguro).coerceIn(0f, 1f)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (completados >= totalSeguro) {
                    "Ficha completa"
                } else {
                    "$completados de $totalSeguro campos listos"
                },
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    color = if (completados >= totalSeguro) EstiloApple.verde else FDColors.TextSecondary,
                    fontWeight = FontWeight.Medium
                )
            )
        }
        // Lo que falta va en su propia línea: pegado al contador se leía como
        // un solo texto sin sentido ("...listosFalta: ...").
        if (detalle != null && completados < totalSeguro) {
            Text(
                text = detalle,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, color = FDColors.TextTertiary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(EstiloApple.fondoPista)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(avance)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (completados >= totalSeguro) EstiloApple.verde else EstiloApple.acento)
            )
        }
    }
}

/**
 * Medidor de avance de los campos obligatorios de la ficha (compartido por
 * Crear y Editar).
 *
 * @param pendientes Nombres de los campos que todavía faltan.
 * @param modifier Modificador del contenedor.
 * @param total Cuántos campos obligatorios tiene la ficha.
 */
@Composable
fun ProgresoCamposObligatoriosApple(
    pendientes: List<String>,
    modifier: Modifier = Modifier,
    total: Int = 5
) {
    ProgresoFichaApple(
        completados = (total - pendientes.size).coerceAtLeast(0),
        total = total,
        detalle = if (pendientes.isEmpty()) null else "Falta: ${pendientes.joinToString(", ")}",
        modifier = modifier
    )
}

/**
 * Barra inferior de acción de iOS: tarjeta blanca pegada abajo con el avance
 * de la ficha y la acción principal.
 *
 * Se usa cuando la tablet es pequeña y no hay sitio para la columna del
 * resumen: la acción principal nunca queda lejos ni tapada por el teclado.
 *
 * @param modifier Modificador del contenedor.
 * @param contenido Contenido de la barra (avance, botones).
 */
@Composable
fun BarraAccionFichaApple(
    modifier: Modifier = Modifier,
    contenido: @Composable () -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LineaFina()
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = EstiloApple.fondoTarjeta
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                contenido()
            }
        }
    }
}

/**
 * Alerta de iOS para la ficha: icono, titular, explicación y una o dos
 * acciones. Reemplaza los diálogos de Material para que toda la pantalla
 * hable el mismo idioma.
 *
 * @param icono Icono del aviso.
 * @param colorIcono Color del icono.
 * @param titulo Titular del aviso.
 * @param mensaje Explicación en palabras simples.
 * @param onCerrar Aviso al cerrar el aviso sin actuar.
 * @param textoPrincipal Texto de la acción principal.
 * @param onPrincipal Aviso al tocar la acción principal.
 * @param textoSecundario Texto de la acción secundaria (opcional).
 * @param onSecundario Aviso al tocar la acción secundaria (opcional).
 * @param destructiva true si la acción principal destruye datos.
 * @param colorSecundario Color de la acción secundaria (rojo para lo que borra).
 * @param modifier Modificador del contenedor.
 */
/**
 * Diálogo minimalista para confirmar salida sin guardar: sin ícono ni doble botón,
 * solo un mensaje limpio y una única acción directa. Tocar fuera o Atrás cancela.
 */
@Composable
fun DialogoDescartarLimpioApple(
    titulo: String,
    mensaje: String,
    textoAccion: String = "Descartar y salir",
    onCerrar: () -> Unit,
    onDescartar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 14.dp,
            modifier = modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = mensaje,
                    style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(2.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EstiloApple.rojo.copy(alpha = 0.12f))
                        .toqueApple(onClick = onDescartar),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = textoAccion,
                        color = EstiloApple.rojo,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun DialogoAccionApple(
    icono: ImageVector,
    colorIcono: Color,
    titulo: String,
    mensaje: String,
    onCerrar: () -> Unit,
    textoPrincipal: String,
    onPrincipal: () -> Unit,
    modifier: Modifier = Modifier,
    textoSecundario: String? = null,
    onSecundario: (() -> Unit)? = null,
    destructiva: Boolean = false,
    colorSecundario: Color? = null
) {
    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 16.dp,
            modifier = modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(colorIcono.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icono,
                        contentDescription = null,
                        tint = colorIcono,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Text(
                    text = titulo,
                    style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = mensaje,
                    style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BotonPastilla(
                        texto = textoPrincipal,
                        onClick = onPrincipal,
                        principal = !destructiva,
                        colorFondo = if (destructiva) EstiloApple.rojo else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (textoSecundario != null && onSecundario != null) {
                        BotonPastilla(
                            texto = textoSecundario,
                            onClick = onSecundario,
                            colorTexto = colorSecundario,
                            colorFondo = colorSecundario?.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Menú flotante de iOS: tarjeta con borde de pelo que aparece pegada al
 * control que la abrió. Reemplaza el menú cuadrado de Material.
 *
 * @param abierto true si el menú se está mostrando.
 * @param onCerrar Aviso al cerrarlo.
 * @param modifier Modificador del contenedor.
 * @param ancho Ancho del menú.
 * @param desplazamientoY Cuánto baja el menú respecto al control que lo abrió.
 * @param alineacion A qué esquina del control se ancla el menú.
 * @param dismissOnClickOutside Si tocar fuera del menú debe cerrarlo.
 * @param contenido Filas del menú.
 */
@Composable
fun PopoverApple(
    abierto: Boolean,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier,
    ancho: Dp = 300.dp,
    desplazamientoY: Dp = 0.dp,
    alineacion: Alignment = Alignment.TopStart,
    dismissOnClickOutside: Boolean = false,
    focusable: Boolean = false,
    contenido: @Composable ColumnScope.() -> Unit
) {
    if (!abierto) return
    val density = LocalDensity.current
    val usarTecladoViora by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val usaTecladoIpadReal = usarTecladoViora && LocalVioraKeyboardController.current != null
    val tecladoVioraAbierto = LocalVioraKeyboardController.current?.visible == true && usaTecladoIpadReal
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val tecladoIpadPx = if (tecladoVioraAbierto) with(density) {
        if (LocalVioraKeyboardController.current?.flotante == true) {
            (ALTURA_DOCK_VIORA_DP * 0.75f).roundToPx()
        } else {
            ALTURA_DOCK_VIORA_DP.roundToPx()
        }
    } else 0
    val tecladoBottomPx = maxOf(imeBottomPx, tecladoIpadPx)
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val tecladoBottomDp = with(density) { tecladoBottomPx.toDp() }
    val maxAlturaDisponible = (screenHeightDp - tecladoBottomDp - 48.dp).coerceIn(160.dp, 320.dp)
    val desplazamientoYPx = with(density) { desplazamientoY.roundToPx() }
    val margenPx = with(density) { 12.dp.roundToPx() }

    val positionProvider = remember(alineacion, desplazamientoYPx, tecladoBottomPx, margenPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val baseX = when (alineacion) {
                    Alignment.TopEnd, Alignment.BottomEnd, Alignment.CenterEnd ->
                        anchorBounds.right - popupContentSize.width
                    Alignment.TopCenter, Alignment.BottomCenter, Alignment.Center ->
                        anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
                    else -> anchorBounds.left
                }
                val x = baseX.coerceIn(
                    margenPx,
                    (windowSize.width - popupContentSize.width - margenPx).coerceAtLeast(margenPx)
                )

                val limiteInferior = (windowSize.height - tecladoBottomPx - margenPx)
                    .coerceAtLeast(margenPx + popupContentSize.height)
                val yDebajo = anchorBounds.top + desplazamientoYPx
                val yEncima = anchorBounds.top - popupContentSize.height - margenPx
                val y = when {
                    yDebajo + popupContentSize.height <= limiteInferior -> yDebajo
                    yEncima >= margenPx -> yEncima
                    else -> (limiteInferior - popupContentSize.height).coerceAtLeast(margenPx)
                }
                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onCerrar,
        properties = PopupProperties(
            focusable = focusable && !usaTecladoIpadReal,
            dismissOnBackPress = true,
            dismissOnClickOutside = dismissOnClickOutside && (!focusable || !tecladoVioraAbierto)
        )
    ) {
        Surface(
            modifier = modifier
                .width(ancho)
                .heightIn(max = maxAlturaDisponible),
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 12.dp
        ) {
            Column(content = contenido)
        }
    }
}

/**
 * Fila de un menú flotante de iOS: texto a la izquierda y visto bueno azul a
 * la derecha cuando está elegida.
 *
 * @param texto Lo que dice la fila.
 * @param seleccionado true si esta opción está elegida.
 * @param onClick Aviso al tocarla.
 * @param modifier Modificador del contenedor.
 * @param icono Icono opcional a la izquierda.
 */
@Composable
fun FilaPopoverApple(
    texto: String,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icono != null) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = if (seleccionado) EstiloApple.acento else FDColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = texto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                color = if (seleccionado) EstiloApple.acento else FDColors.TextPrimary,
                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (seleccionado) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Seleccionado",
                tint = EstiloApple.acento,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Encabezado dentro de un menú flotante de iOS: título gris en mayúsculas y
 * una explicación breve.
 *
 * @param titulo Nombre del grupo de opciones.
 * @param descripcion Explicación corta (opcional).
 * @param modifier Modificador del contenedor.
 */
@Composable
fun EncabezadoPopoverApple(
    titulo: String,
    modifier: Modifier = Modifier,
    descripcion: String? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPista)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = titulo.uppercase(),
            style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!descripcion.isNullOrBlank()) {
            Text(
                text = descripcion,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, color = FDColors.TextSecondary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Línea de pelo que separa dos filas de un menú flotante.
 */
@Composable
fun SeparadorPopoverApple() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(EstiloApple.separador)
    )
}
