package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo

/**
 * Selector de la forma farmacéutica desde el catálogo oficial.
 *
 * El valor se muestra en el campo y el catálogo se abre desde la flecha del
 * selector: tocar el valor nunca abre la lista encima del formulario.
 *
 * @param formaFarmaceutica Forma elegida hoy.
 * @param error Mensaje de error visible.
 * @param onSeleccionar Aviso con la forma elegida del catálogo.
 * @param onActivarValor Qué pasa al tocar el valor. En Crear Producto activa
 *        la forma en el teclado del panel derecho; en Editar Producto se deja
 *        null porque la forma solo se puede elegir del catálogo.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SelectorFormaFarmaceuticaApple(
    formaFarmaceutica: String,
    error: String?,
    onSeleccionar: (String) -> Unit,
    onActivarValor: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val catalogo = remember {
        EstadoCatalogo.Disponible(CatalogoFarmaceutico.FORMAS_FARMACEUTICAS, sincronizando = false)
    }
    SelectorCatalogoDesplegableApple(
        valor = formaFarmaceutica,
        placeholder = "Selecciona forma (ej. Tableta, Jarabe)",
        titulo = "Formas farmacéuticas",
        estado = catalogo,
        mensajeVacio = "El catálogo oficial de formas farmacéuticas está vacío.",
        onActivarValor = onActivarValor,
        error = error,
        onSeleccionar = { elegida ->
            val normalizada = CatalogoFarmaceutico.normalizarForma(elegida)
            onSeleccionar(normalizada)
        },
        modifier = modifier
    )
}
