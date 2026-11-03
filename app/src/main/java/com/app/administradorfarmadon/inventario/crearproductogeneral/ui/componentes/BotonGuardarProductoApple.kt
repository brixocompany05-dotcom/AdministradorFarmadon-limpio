package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState

/**
 * Botón principal de "Guardar en inventario" con su regla anti-prisa.
 *
 * La barra inferior lo usa; la cabecera dibuja su propia pastilla compacta y
 * comparte con ella la espera y el texto (un solo conteo en la pantalla).
 *
 * El botón NO se apaga por datos faltantes: si la ficha está incompleta, la
 * persona puede tocarlo y la pantalla le explica qué falta y la lleva al
 * campo. Apagarlo dejaba un toque mudo y sin pista. Solo se frena mientras la
 * app guarda (el botón ni se dibuja) o mientras la pared anti-prisa de la IA
 * cuenta los 3 segundos de revisión.
 *
 * Pared anti-prisa: si "Con receta" o el principio activo los puso la IA,
 * GUARDAR espera 3 segundos mostrando qué revisar. No es un botón extra: es el
 * mismo botón esperando. Si la persona toca el campo, el brillo se va y la
 * pared se levanta sola. La categoría queda fuera a propósito: un error ahí
 * se arregla con renombrar, sin multa.
 *
 * @param state Estado único de la pantalla de crear producto.
 * @param pared Espera anti-prisa ya resuelta por la pantalla. La comparten la
 *              cabecera y esta barra inferior para que haya un solo conteo.
 * @param onSave Aviso al guardar.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun BotonGuardarProductoApple(
    state: CrearProductoUiState,
    pared: EsperaParedAntiPrisa,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listoParaGuardar = state.listoParaGuardar
    val botonTexto = if (pared.activa) pared.texto else "Guardar producto"

    Column(modifier = modifier) {
        BotonPastilla(
            texto = botonTexto,
            onClick = onSave,
            // El visto bueno solo aparece cuando la ficha está lista: en un
            // botón apagado un check verde-engañoso. El botón sigue activo
            // para que un toque siempre explique lo que falta.
            icono = if (listoParaGuardar) Icons.Default.Check else null,
            principal = true,
            habilitado = !pared.activa,
            modifier = Modifier
                .fillMaxWidth()
                .bounceClick()
        )
    }
}
