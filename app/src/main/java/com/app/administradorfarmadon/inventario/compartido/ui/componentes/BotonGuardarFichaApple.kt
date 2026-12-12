package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla

/**
 * Botón principal de guardar la ficha (crear y editar), con una sola regla:
 *
 * - NUNCA se apaga porque falten datos: al tocarlo, quien llama conduce a la
 *   persona al campo pendiente (el aviso por campo explica qué falta).
 * - Se bloquea únicamente mientras se está guardando, durante la espera
 *   anti-prisa de crear (revisión de la ayuda) o cuando no hay cambios que
 *   guardar ("Sin cambios pendientes"); quien llama fija [habilitado].
 * - El visto bueno solo aparece con la ficha completa ([listoParaGuardar]);
 *   en cualquier otro caso el botón no promete un éxito que no existe.
 *
 * Lo usan crear (texto "Guardar producto") y editar (texto "Guardar
 * cambios" / su aviso de faltantes), por lo que el texto llega ya resuelto.
 *
 * @param texto Texto del botón ya evaluado por la pantalla.
 * @param listoParaGuardar true cuando la ficha está completa y sin duplicados.
 * @param habilitado false durante la espera anti-prisa, el guardado en curso
 *                   o cuando no hay cambios.
 * @param onSave Aviso al guardar (o al explicar el faltante).
 * @param modifier Modificador del contenedor.
 */
@Composable
fun BotonGuardarFichaApple(
    texto: String,
    listoParaGuardar: Boolean,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true
) {
    Column(modifier = modifier) {
        BotonPastilla(
            texto = texto,
            onClick = onSave,
            // El visto bueno solo aparece cuando la ficha está lista: en un
            // botón apagado un check verde-engañoso. El botón sigue activo
            // (salvo espera/guardado/sin cambios) para que un toque siempre
            // explique lo que falta.
            icono = if (listoParaGuardar) Icons.Default.Check else null,
            principal = true,
            habilitado = habilitado,
            modifier = Modifier
                .fillMaxWidth()
                .bounceClick()
        )
    }
}
