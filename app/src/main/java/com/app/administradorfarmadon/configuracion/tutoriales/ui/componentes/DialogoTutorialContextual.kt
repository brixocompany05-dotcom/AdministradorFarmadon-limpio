package com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.configuracion.tutoriales.logica.CatalogoTutorialesBase
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.EstadoVivoTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.TutorialResuelto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.HelpCircle
import compose.icons.feathericons.X

/**
 * Píldora discreta "¿Cómo funciona?" reutilizable en cabeceras clave (`APISUNAT`, `Crear producto`,
 * `Punto de venta`) para abrir una guía sin sacar a la persona ni borrar lo que está llenando (R32/R33).
 */
@Composable
fun BotonAyudaTutorialPill(
    texto: String = "Guía",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = EstiloApple.fondoPista,
        border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = FeatherIcons.HelpCircle,
                contentDescription = "Abrir guía rápida",
                tint = EstiloApple.acento,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = texto,
                color = EstiloApple.acento,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Botón discreto `? Guía` que abre al instante la guía de ayuda correspondiente a la pantalla
 * o modal vigente, sin reiniciar formularios ni duplicar estados (R32/R33).
 */
@Composable
fun BotonGuiaDirecta(
    tutorialId: String,
    modifier: Modifier = Modifier,
    texto: String = "Guía",
    onIrARuta: ((String) -> Unit)? = null
) {
    var mostrarGuia by rememberSaveable(tutorialId) { mutableStateOf(false) }

    BotonAyudaTutorialPill(
        texto = texto,
        onClick = { mostrarGuia = true },
        modifier = modifier
    )

    DialogoTutorialContextual(
        visible = mostrarGuia,
        tutorialId = tutorialId,
        onCerrar = { mostrarGuia = false },
        onIrARuta = onIrARuta
    )
}

/**
 * Modal limpio iPadOS que muestra la guía exacta de la pantalla actual encima sin destruir el formulario.
 */
@Composable
fun DialogoTutorialContextual(
    visible: Boolean,
    tutorialId: String,
    estadoVivoOpcional: EstadoVivoTutorial? = null,
    onCerrar: () -> Unit,
    onIrARuta: ((String) -> Unit)? = null
) {
    if (!visible) return
    val definicion = remember(tutorialId) { CatalogoTutorialesBase.buscarPorId(tutorialId) } ?: return
    val tutorial = remember(definicion, estadoVivoOpcional) {
        TutorialResuelto(
            definicion = definicion,
            estadoVivo = estadoVivoOpcional,
            accionDisponible = onIrARuta != null
        )
    }

    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 18.dp,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 800.dp)
                .heightIn(max = 720.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Guía rápida de ayuda",
                        color = EstiloApple.textoSecundario,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable { onCerrar() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = "Cerrar guía",
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 24.dp)
                ) {
                    PanelDetalleTutorial(
                        tutorial = tutorial,
                        onIrARuta = onIrARuta?.let { navegar ->
                            { ruta ->
                                onCerrar()
                                navegar(ruta)
                            }
                        }
                    )
                }
            }
        }
    }
}
