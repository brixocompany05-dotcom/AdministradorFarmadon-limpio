package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Ventana de aviso de vencimiento (F1): único dueño del plazo por defecto y
 * sus topes. El dueño puede afinar el plazo por producto en su ficha
 * (Configuración); este objeto solo fija el valor cuando la ficha no trae
 * ninguno y los topes que la pantalla acepta. Si el plazo cambia, se cambia
 * aquí y todos (crear, ficha, alertas, modelos) lo honran.
 */
object AlertaVencimiento {

    /** Días de anticipación con que se avisa si la ficha no trae plazo. */
    const val DIAS_AVISO_DEFECTO = 90

    /** Mínimo que la pantalla acepta para el plazo. */
    const val DIAS_AVISO_MINIMO = 15

    /** Máximo que la pantalla acepta para el plazo. */
    const val DIAS_AVISO_MAXIMO = 365
}
