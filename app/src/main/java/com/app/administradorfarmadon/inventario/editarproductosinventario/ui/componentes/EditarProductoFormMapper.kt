package com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes

import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.FarmacologicoProductoUi
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.IdentificacionProductoUi
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.PresentacionProductoUi
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState

/**
 * Adapta el estado de Editar Producto al contrato visual compartido.
 *
 * Son funciones puras: no tocan Firebase ni Compose. Editar no ofrece la ayuda
 * inteligente del nombre, por eso [IdentificacionProductoUi.ayudaIa] queda null.
 * El candado por existencias viaja como capacidad de la presentación, no como
 * una sección distinta.
 */

/**
 * @return Datos de la sección 01 listos para dibujar.
 */
fun EditarProductoUiState.toIdentificacionProductoUi(): IdentificacionProductoUi =
    IdentificacionProductoUi(
        nombre = nombre,
        categoriaNombre = categoriaNombre,
        categoriasDisponibles = categoriasParaResolver.map { it.nombre },
        esMedicamento = esMedicamento,
        errorNombre = fieldErrors["nombre"],
        errorCategoria = fieldErrors["categoria"]
    )

/**
 * @return Datos de la presentación física listos para dibujar.
 */
fun EditarProductoUiState.toPresentacionProductoUi(): PresentacionProductoUi =
    PresentacionProductoUi(
        empaque = empaque,
        cantidadContenido = cantidadContenido,
        unidadMedida = unidadMedida,
        empaquesDisponibles = empaquesDisponibles,
        unidadesDisponibles = unidadesDisponibles,
        codigoBarras = codigoBarras,
        permiteFraccionar = permiteFraccionar,
        puedeFraccionar = permiteFraccionarFicha,
        bloqueada = hasStockOrHistory,
        motivoBloqueo = motivoBloqueoPresentacion,
        errorPresentacion = fieldErrors["empaque"]
            ?: fieldErrors["cantidadContenido"]
            ?: fieldErrors["unidadMedida"],
        errorCodigoBarras = fieldErrors["codigoBarras"]
    )

/**
 * @return Datos de la ficha clínica y farmacológica listos para dibujar.
 */
fun EditarProductoUiState.toFarmacologicoProductoUi(): FarmacologicoProductoUi =
    FarmacologicoProductoUi(
        principioActivo = principioActivo,
        principiosAdicionales = principiosActivosAdicionales,
        concentracionFarmaceutica = concentracionFarmaceutica,
        unidadesConcentracionDisponibles = unidadesConcentracionDisponibles,
        estadoPrincipiosActivosGlobales = estadoPrincipiosActivosGlobales,
        creandoPrincipioActivoGlobal = creandoPrincipioActivoGlobal,
        errorPrincipioActivoGlobal = errorPrincipioActivoGlobal,
        errorPrincipioActivo = fieldErrors["principioActivo"],
        errorConcentracion = fieldErrors["concentracionFarmaceutica"],
        errorPrincipiosAdicionales = fieldErrors["principiosAdicionales"],
        formaFarmaceutica = formaFarmaceutica,
        formasDisponibles = CatalogoFarmaceutico.FORMAS_FARMACEUTICAS,
        errorFormaFarmaceutica = fieldErrors["formaFarmaceutica"],
        laboratorio = laboratorio,
        laboratoriosDisponibles = (estadoLaboratoriosGlobales as? EstadoCatalogo.Disponible)
            ?.items
            ?.map { it.nombre }
            ?: emptyList(),
        errorLaboratorio = fieldErrors["laboratorio"],
        registroSanitario = registroSanitario,
        errorRegistroSanitario = fieldErrors["registroSanitario"],
        registroRequerido = false,
        condicionVenta = CondicionVenta.desdeClave(clasificacionControl),
        resaltadoCondicionVenta = false,
        errorCondicionVenta = fieldErrors["condicionVenta"],
        condicionComercial = condicionComercial,
        errorCondicionComercial = fieldErrors["condicionComercial"],
        esRefrigerado = esRefrigerado
    )

/**
 * Adapta el estado inmutable de Editar Producto al contrato [CrearProductoUiState]
 * que alimenta el [com.app.administradorfarmadon.inventario.compartido.ui.componentes.DockDerechoStudioApple]
 * en el modo Workstation Studio Pro (R25 SSOT).
 */
fun EditarProductoUiState.toCrearProductoUiState(): CrearProductoUiState =
    CrearProductoUiState(
        nombre = nombre,
        codigoBarras = codigoBarras,
        concentracionFarmaceutica = concentracionFarmaceutica,
        registroSanitario = registroSanitario,
        cantidadContenido = cantidadContenido,
        categoriaNombre = categoriaNombre,
        principioActivo = principioActivo,
        formaFarmaceutica = formaFarmaceutica,
        laboratorio = laboratorio,
        empaque = empaque,
        unidadMedida = unidadMedida,
        estadoCategorias = estadoCategoriasParaSelector,
        estadoCategoriasGlobales = estadoCategoriasGlobales,
        estadoPrincipiosActivosGlobales = estadoPrincipiosActivosGlobales,
        estadoLaboratoriosGlobales = estadoLaboratoriosGlobales
    )

