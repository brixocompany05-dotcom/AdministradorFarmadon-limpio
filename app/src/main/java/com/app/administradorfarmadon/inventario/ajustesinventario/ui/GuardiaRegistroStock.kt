package com.app.administradorfarmadon.inventario.ajustesinventario.ui

/**
 * Decide si se puede volver mientras hay una operación de stock en curso.
 *
 * No se vuelve durante el guardado ni con el éxito en pantalla: volver ahí
 * cortaría la operación o escondería su resultado. El panel flotante conserva
 * la respuesta y la persona ve qué quedó registrado.
 *
 * @param procesando Verdadero mientras se guarda.
 * @param exito Verdadero cuando el éxito está en pantalla.
 * @return Verdadero cuando volver es seguro.
 */
internal fun puedeVolverDuranteOperacion(procesando: Boolean, exito: Boolean): Boolean =
    !procesando && !exito

/**
 * Aviso cuando la persona intenta volver durante un guardado.
 *
 * Explica por qué no pasó nada y qué hacer, en lenguaje de persona.
 *
 * @return Mensaje listo para mostrar.
 */
internal fun mensajeVolverDuranteGuardado(): String =
    "Espera a que termine el guardado y se confirme el resultado antes de volver."
