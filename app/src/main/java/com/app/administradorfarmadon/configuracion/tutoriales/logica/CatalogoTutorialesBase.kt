package com.app.administradorfarmadon.configuracion.tutoriales.logica

import com.app.administradorfarmadon.configuracion.tutoriales.modelo.CategoriaTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.ClaveEstadoTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.ColorInsigniaTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.EscenaVisualTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.IconoTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.PasoTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.PermisoTutorialRequerido
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.TutorialDefinicion

/**
 * Catálogo completo de tutoriales visuales separados por acción real (R25 · R31 · R33).
 *
 * Cada proceso operativo tiene su propio tutorial dedicado e independiente, sin mezclar
 * acciones distintas en un mismo video ni texto distractor debajo del reproductor.
 */
object CatalogoTutorialesBase {

    val todos: List<TutorialDefinicion> = listOf(
        // ──────────────── 1. CONFIGURACIÓN ────────────────
        TutorialDefinicion(
            id = "metodos_pago",
            titulo = "Métodos de cobro",
            subtitulo = "Activa Efectivo, Yape, Plin y Tarjeta POS por sede",
            categoria = CategoriaTutorial.CONFIGURACION,
            icono = IconoTutorial.CREDIT_CARD,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.METODOS_PAGO,
            familiasPlanRequeridas = setOf("ventas", "punto_venta"),
            ocultarSiSinPermiso = true,
            permisoRequerido = PermisoTutorialRequerido.CONFIGURAR_PAGOS,
            esPasoPuestaEnMarcha = true,
            rutaAccionDirecta = "config_metodos_pago",
            textoBotonAccion = "Abrir Métodos",
            claveEstadoVivo = ClaveEstadoTutorial.METODOS_PAGO_LISTOS,
            pasos = listOf(
                PasoTutorial("Elegir sede", "Elige la sede arriba.", null),
                PasoTutorial("Activar Efectivo", "Enciende Efectivo en el panel derecho.", null),
                PasoTutorial("Configurar Yape/POS", "Agrega cuenta o número y guarda.", null)
            )
        ),
        TutorialDefinicion(
            id = "impresora_termica",
            titulo = "Impresora térmica",
            subtitulo = "Vincula tu ticketera Bluetooth de 80 mm o 58 mm",
            categoria = CategoriaTutorial.CONFIGURACION,
            icono = IconoTutorial.SLIDERS,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.IMPRESORA,
            familiasPlanRequeridas = emptySet(),
            esPasoPuestaEnMarcha = true,
            rutaAccionDirecta = "configuracion",
            textoBotonAccion = "Ir a Terminal",
            claveEstadoVivo = ClaveEstadoTutorial.IMPRESORA_LISTA,
            pasos = listOf(
                PasoTutorial("Vincular BT", "Elige la impresora Bluetooth.", null),
                PasoTutorial("Ancho de rollo", "Elige 80 mm o 58 mm.", null),
                PasoTutorial("Ticket automático", "Activa impresión al cobrar.", null)
            )
        ),
        TutorialDefinicion(
            id = "personal_permisos",
            titulo = "Personal y roles",
            subtitulo = "Crea cuentas de cajeros y supervisores con permisos de tu plan",
            categoria = CategoriaTutorial.CONFIGURACION,
            icono = IconoTutorial.USERS,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.PERSONAL_ROLES,
            familiasPlanRequeridas = emptySet(),
            ocultarSiSinPermiso = true,
            permisoRequerido = PermisoTutorialRequerido.GESTIONAR_PERSONAL,
            rutaAccionDirecta = "config_usuarios",
            textoBotonAccion = "Ir a Personal",
            claveEstadoVivo = ClaveEstadoTutorial.EQUIPO_CREADO,
            pasos = listOf(
                PasoTutorial("Elegir rol", "Marca Cajero, Vendedor o Admin.", null),
                PasoTutorial("Sugerir acceso", "Genera correo y contraseña.", null),
                PasoTutorial("Crear cuenta", "Guarda colaborador en su sede.", null)
            )
        ),
        TutorialDefinicion(
            id = "reglas_caja_admin",
            titulo = "Reglas y topes de caja",
            subtitulo = "Define topes de descuento y reglas de comprobantes",
            categoria = CategoriaTutorial.CONFIGURACION,
            icono = IconoTutorial.SHIELD,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.REGLAS_CAJA,
            familiasPlanRequeridas = setOf("ventas", "punto_venta"),
            ocultarSiSinPermiso = true,
            permisoRequerido = PermisoTutorialRequerido.CONFIGURAR_POS,
            rutaAccionDirecta = "config_pos",
            textoBotonAccion = "Ajustar reglas",
            claveEstadoVivo = ClaveEstadoTutorial.REGLAS_CAJA_REVISADAS,
            pasos = listOf(
                PasoTutorial("Tope descuento", "Elige tope de descuento sin clave.", null),
                PasoTutorial("Reglas activas", "Verifica DNI obligatorio desde S/ 700.", null)
            )
        ),

        // ──────────────── 2. PUNTO DE VENTA (POS) ────────────────
        TutorialDefinicion(
            id = "caja_abrir_turno",
            titulo = "Abrir turno de caja",
            subtitulo = "Entra a Cierre de Caja, marca tu sencillo inicial y abre turno",
            categoria = CategoriaTutorial.PUNTO_VENTA,
            icono = IconoTutorial.SHIELD,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.CAJA_ABRIR_TURNO,
            familiasPlanRequeridas = setOf("ventas", "punto_venta"),
            rutaAccionDirecta = "caja",
            textoBotonAccion = "Ir a Caja",
            claveEstadoVivo = ClaveEstadoTutorial.CAJA_ABIERTA,
            pasos = listOf(
                PasoTutorial("Cierre de Caja", "Toca Cierre de Caja arriba.", null),
                PasoTutorial("Teclado Apple", "Digita tu fondo inicial.", null),
                PasoTutorial("Abrir Turno", "Pulsa Abrir Turno.", null)
            )
        ),
        TutorialDefinicion(
            id = "caja_movimientos_cierre",
            titulo = "Movimientos y cierre de caja",
            subtitulo = "Cuenta billetes y monedas, anota retiros y cierra el turno",
            categoria = CategoriaTutorial.PUNTO_VENTA,
            icono = IconoTutorial.SLIDERS,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.CAJA_MOVIMIENTOS_CIERRE,
            familiasPlanRequeridas = setOf("ventas", "punto_venta"),
            rutaAccionDirecta = "caja",
            textoBotonAccion = "Ir a Cierre de Caja",
            pasos = listOf(
                PasoTutorial("Conteo gaveta", "Cuenta billetes y monedas.", null),
                PasoTutorial("Ingreso o retiro", "Registra salidas con motivo.", null),
                PasoTutorial("Cerrar turno", "Verifica descuadre S/ 0.00 y cierra.", null)
            )
        ),
        TutorialDefinicion(
            id = "cobrar_venta",
            titulo = "Cobrar en mostrador",
            subtitulo = "Busca o escanea, elige caja o blíster, comprobante y cobra",
            categoria = CategoriaTutorial.PUNTO_VENTA,
            icono = IconoTutorial.SHOPPING_CART,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COBRAR_POS,
            familiasPlanRequeridas = setOf("ventas", "punto_venta"),
            rutaAccionDirecta = "pos",
            textoBotonAccion = "Abrir POS",
            pasos = listOf(
                PasoTutorial("Buscar producto", "Escanea o busca el medicamento.", null),
                PasoTutorial("Cantidad y formato", "Ajusta − / + y presentación.", null),
                PasoTutorial("Comprobante", "Elige Boleta, Factura o Ticket.", null),
                PasoTutorial("Cobrar", "Elige pago y confirma Cobrar.", null)
            )
        ),
        TutorialDefinicion(
            id = "ventas_ver_y_reimprimir",
            titulo = "Ver ventas y reimprimir ticket",
            subtitulo = "Consulta ventas del día, revisa su desglose e imprime otra copia",
            categoria = CategoriaTutorial.PUNTO_VENTA,
            icono = IconoTutorial.FILE_TEXT,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.VENTAS_VER_REIMPRIMIR,
            familiasPlanRequeridas = setOf("ventas", "punto_venta"),
            rutaAccionDirecta = "ventas_dia",
            textoBotonAccion = "Ir a Ventas del Día",
            pasos = listOf(
                PasoTutorial("Ventas del Día", "Abre Ventas del Día en la barra superior.", null),
                PasoTutorial("Elegir boleta", "Selecciona la venta en la lista.", null),
                PasoTutorial("Imprimir ticket", "Toca Imprimir ticket para sacar copia.", null)
            )
        ),
        TutorialDefinicion(
            id = "ventas_anular",
            titulo = "Anular una venta del día",
            subtitulo = "Elige el motivo real de anulación y revierte la venta en línea",
            categoria = CategoriaTutorial.PUNTO_VENTA,
            icono = IconoTutorial.HELP,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.VENTAS_ANULAR,
            familiasPlanRequeridas = setOf("ventas", "punto_venta"),
            rutaAccionDirecta = "ventas_dia",
            textoBotonAccion = "Ir a Ventas del Día",
            pasos = listOf(
                PasoTutorial("Elegir venta", "Elige la boleta en Ventas del Día.", null),
                PasoTutorial("Pulsa Anular", "Despliega el panel de motivo.", null),
                PasoTutorial("Confirmar", "Selecciona motivo y confirma.", null)
            )
        ),
        TutorialDefinicion(
            id = "devoluciones_reembolso",
            titulo = "Devolución con reembolso",
            subtitulo = "Devuelve dinero al cliente y decide si regresa a stock o merma",
            categoria = CategoriaTutorial.PUNTO_VENTA,
            icono = IconoTutorial.REFRESH_CW,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.DEVOLUCIONES_REEMBOLSO,
            familiasPlanRequeridas = setOf("ventas", "punto_venta"),
            rutaAccionDirecta = "ventas_devoluciones",
            textoBotonAccion = "Ir a Devoluciones",
            pasos = listOf(
                PasoTutorial("Buscar venta", "Abre Devoluciones y elige la boleta.", null),
                PasoTutorial("Marcar ítems", "Elige cantidad y Buen estado o Merma.", null),
                PasoTutorial("Reembolso", "Elige Efectivo/Yape y confirma.", null),
                PasoTutorial("Constancia", "Imprime la constancia final.", null)
            )
        ),
        TutorialDefinicion(
            id = "devoluciones_cambio",
            titulo = "Cambio por otro producto",
            subtitulo = "Recibe un producto devuelto y entrégale otro ajustando diferencia",
            categoria = CategoriaTutorial.PUNTO_VENTA,
            icono = IconoTutorial.REFRESH_CW,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.DEVOLUCIONES_CAMBIO,
            familiasPlanRequeridas = setOf("ventas", "punto_venta"),
            rutaAccionDirecta = "ventas_devoluciones",
            textoBotonAccion = "Ir a Devoluciones",
            pasos = listOf(
                PasoTutorial("Pestaña Cambio", "Elige la boleta y cambia a Cambio.", null),
                PasoTutorial("Nuevo producto", "Elige el nuevo producto a llevar.", null),
                PasoTutorial("Confirmar cambio", "Verifica diferencia y confirma.", null)
            )
        ),

        // ──────────────── 3. INVENTARIO ────────────────
        TutorialDefinicion(
            id = "crear_producto_normal",
            titulo = "Crear un producto normal",
            subtitulo = "Registra artículos no clínicos con nombre, categoría, código y precio",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.PACKAGE,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.CREAR_PRODUCTO_NORMAL,
            familiasPlanRequeridas = setOf("inventario"),
            esPasoPuestaEnMarcha = true,
            rutaAccionDirecta = "nuevo_producto",
            textoBotonAccion = "Crear producto",
            claveEstadoVivo = ClaveEstadoTutorial.PRIMER_PRODUCTO_LISTO,
            pasos = listOf(
                PasoTutorial("Datos base", "Nombre, Categoría y Código Auto.", null),
                PasoTutorial("Presentación", "Envase, Cantidad y si se vende suelto.", null),
                PasoTutorial("Precio y Guardar", "Ingresa el precio y toca Guardar.", null)
            )
        ),
        TutorialDefinicion(
            id = "crear_medicamento",
            titulo = "Crear un medicamento",
            subtitulo = "Completa principios activos, laboratorio, receta y venta por blíster",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.PACKAGE,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.CREAR_MEDICAMENTO,
            familiasPlanRequeridas = setOf("inventario"),
            rutaAccionDirecta = "nuevo_producto",
            textoBotonAccion = "Crear medicamento",
            pasos = listOf(
                PasoTutorial("Cambiar selector", "Toca Medicamento en el selector.", null),
                PasoTutorial("Datos clínicos", "Principio, Concentración, Forma, Lab y Registro.", null),
                PasoTutorial("Caja, blíster y Guardar", "Activa fraccionado, precio y guarda.", null)
            )
        ),
        TutorialDefinicion(
            id = "lotes_vencimientos",
            titulo = "Lotes y vencimientos (FEFO)",
            subtitulo = "Revisa lotes activos, ingresa nuevas fechas y controla salidas",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.LAYERS,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.LOTES_FEFO,
            familiasPlanRequeridas = setOf("inventario"),
            rutaAccionDirecta = "inventario",
            textoBotonAccion = "Ir a Inventario",
            pasos = listOf(
                PasoTutorial("Pestaña Lotes", "Consulta lotes activos en orden FEFO.", null),
                PasoTutorial("Nuevo lote", "Usa + Ingresar nuevo lote.", null),
                PasoTutorial("Lote en uso", "Verifica vencimiento, margen y proveedor.", null),
                PasoTutorial("Configurar o ajustar", "Ajusta o registra salida manual.", null)
            )
        ),
        TutorialDefinicion(
            id = "lote_ajustar_conteo",
            titulo = "Ajuste de conteo en lote",
            subtitulo = "Cuadra lo contado en el estante contra el sistema sin restar ventas",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.SLIDERS,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.LOTE_AJUSTAR_CONTEO,
            familiasPlanRequeridas = setOf("inventario"),
            rutaAccionDirecta = "inventario",
            textoBotonAccion = "Ir a Inventario",
            pasos = listOf(
                PasoTutorial("Conteo físico", "Ingresa lo contado real por caja o unidad.", null),
                PasoTutorial("Diferencia en vivo", "Revisa si sobra o falta frente al sistema.", null),
                PasoTutorial("Motivo y confirmación", "Elige el motivo honesto y aplica el ajuste.", null)
            )
        ),
        TutorialDefinicion(
            id = "lote_sacar_stock",
            titulo = "Sacar stock de un lote",
            subtitulo = "Registra mermas, roturas o consumo interno con descuento real",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.PACKAGE,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.LOTE_SACAR_STOCK,
            familiasPlanRequeridas = setOf("inventario"),
            rutaAccionDirecta = "inventario",
            textoBotonAccion = "Ir a Inventario",
            pasos = listOf(
                PasoTutorial("Motivo de salida", "Elige Merma, Vencido o Consumo interno.", null),
                PasoTutorial("Cantidad exacta", "Usa − / + por envase o fracción.", null),
                PasoTutorial("Registrar salida", "Verifica el saldo final y confirma.", null)
            )
        ),
        TutorialDefinicion(
            id = "lote_retener_unidades",
            titulo = "Retener unidades en cuarentena",
            subtitulo = "Aparta unidades observadas sin borrar el lote ni venderlas en POS",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.SHIELD,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.LOTE_RETENER_UNIDADES,
            familiasPlanRequeridas = setOf("inventario"),
            rutaAccionDirecta = "inventario",
            textoBotonAccion = "Ir a Inventario",
            pasos = listOf(
                PasoTutorial("Motivo de retención", "Marca Control, DIGEMID o Envase observado.", null),
                PasoTutorial("Unidades a apartar", "El stock vendible en caja baja al instante.", null),
                PasoTutorial("Confirmar retención", "Quedan separadas hasta liberarlas o dar baja.", null)
            )
        ),
        TutorialDefinicion(
            id = "lote_retirar_lote",
            titulo = "Retirar un lote completo",
            subtitulo = "Bloquea en toda la farmacia un lote defectuoso o con alerta sanitaria",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.SHIELD,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.LOTE_RETIRAR_LOTE,
            familiasPlanRequeridas = setOf("inventario"),
            rutaAccionDirecta = "inventario",
            textoBotonAccion = "Ir a Inventario",
            pasos = listOf(
                PasoTutorial("Lote y alcance", "Confirma el lote y sedes donde se bloqueará.", null),
                PasoTutorial("Fuente de la orden", "Elige Laboratorio, DIGEMID o Proveedor.", null),
                PasoTutorial("Motivo y bloqueo", "Elige el motivo y confirma Retirar lote.", null)
            )
        ),
        TutorialDefinicion(
            id = "producto_precios_presentaciones",
            titulo = "Precios y presentaciones válidas",
            subtitulo = "Guía completa: cómo fraccionar bien y qué combinaciones están prohibidas",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.CREDIT_CARD,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.PRODUCTO_PRECIOS_PRESENTACIONES,
            familiasPlanRequeridas = setOf("inventario"),
            rutaAccionDirecta = "inventario",
            textoBotonAccion = "Ir a Inventario",
            pasos = listOf(
                PasoTutorial("Envase maestro", "Revisa el envase base y su costo unitario.", null),
                PasoTutorial("Fracción válida", "Crea Blíster o Unidad con divisor exacto.", null),
                PasoTutorial("Divisor inválido", "Evita cantidades que no dividen al envase.", null),
                PasoTutorial("No mezclar productos", "Nunca mezcles otra dosis o fármaco aquí.", null),
                PasoTutorial("Precio y margen", "Fija el precio cuidando no vender a pérdida.", null),
                PasoTutorial("Uso y guardado", "Define POS o Solo conteo y guarda.", null)
            )
        ),
        TutorialDefinicion(
            id = "producto_kardex",
            titulo = "Kardex y control de movimientos",
            subtitulo = "Audita cada entrada, venta, devolución, merma o ajuste del producto",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.FILE_TEXT,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.PRODUCTO_KARDEX,
            familiasPlanRequeridas = setOf("inventario"),
            rutaAccionDirecta = "inventario",
            textoBotonAccion = "Ir a Inventario",
            pasos = listOf(
                PasoTutorial("Resumen de saldo", "Ve entradas, salidas y balance total.", null),
                PasoTutorial("Filtros por tipo", "Filtra por Ventas, Entradas, Mermas o Ajustes.", null),
                PasoTutorial("Auditoría del registro", "Toca cualquier fila para ver trazabilidad.", null)
            )
        ),
        TutorialDefinicion(
            id = "producto_demanda",
            titulo = "Demanda y cuándo reponer",
            subtitulo = "Calcula cuántos días te dura el stock y cuándo pedir al proveedor",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.BAR_CHART,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.PRODUCTO_DEMANDA,
            familiasPlanRequeridas = setOf("inventario"),
            rutaAccionDirecta = "inventario",
            textoBotonAccion = "Ir a Inventario",
            pasos = listOf(
                PasoTutorial("Recomendación viva", "Lee cuántos días de stock te quedan hoy.", null),
                PasoTutorial("Ritmo de ventas", "Analiza el consumo semanal y proveedor.", null),
                PasoTutorial("Decisión rápida", "Detecta cuándo reponer antes de quedarte en cero.", null)
            )
        ),
        TutorialDefinicion(
            id = "producto_ajustes",
            titulo = "Ajustes y alertas del producto",
            subtitulo = "Configura stock mínimo, días de alerta por vencer, ubicación y estado",
            categoria = CategoriaTutorial.INVENTARIO,
            icono = IconoTutorial.SLIDERS,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.PRODUCTO_AJUSTES,
            familiasPlanRequeridas = setOf("inventario"),
            rutaAccionDirecta = "inventario",
            textoBotonAccion = "Ir a Inventario",
            pasos = listOf(
                PasoTutorial("Stock mínimo y alerta", "Define cuándo avisar antes de agotar o vencer.", null),
                PasoTutorial("Ubicación física", "Anota pasillo o estante para ubicarlo rápido.", null),
                PasoTutorial("Estado y guardado", "Activa o pausa el producto y guarda.", null)
            )
        ),

        // ──────────────── 4. FACTURACIÓN SUNAT ────────────────
        TutorialDefinicion(
            id = "config_apisunat",
            titulo = "Conectar APISUNAT",
            subtitulo = "Configura tu RUC, credenciales, series B001/F001 y verifica conexión",
            categoria = CategoriaTutorial.FACTURACION,
            icono = IconoTutorial.KEY,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.APISUNAT,
            familiasPlanRequeridas = setOf("facturacion"),
            ocultarSiSinPermiso = true,
            permisoRequerido = PermisoTutorialRequerido.CONFIGURAR_FACTURACION,
            esPasoPuestaEnMarcha = true,
            rutaAccionDirecta = "facturacion_emisor",
            textoBotonAccion = "Configurar Emisor",
            claveEstadoVivo = ClaveEstadoTutorial.EMISOR_APISUNAT_LISTO,
            pasos = listOf(
                PasoTutorial("Identidad", "RUC, Razón social y Dirección.", null),
                PasoTutorial("Credenciales", "Persona ID y Token APISUNAT.", null),
                PasoTutorial("Ambiente", "Pruebas/Producción y series.", null),
                PasoTutorial("Verificar", "Guardar y verificar conexión.", null)
            )
        ),

        // ──────────────── 5. COMPRAS Y PROVEEDORES ────────────────
        TutorialDefinicion(
            id = "compras_crear_proveedor",
            titulo = "Crear un proveedor",
            subtitulo = "Consulta RUC en SUNAT, completa asesor, despacho y guarda",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.TRUCK,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_CREAR_PROVEEDOR,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_proveedores",
            textoBotonAccion = "Ir a Proveedores",
            pasos = listOf(
                PasoTutorial("Proveedores", "Pulsa + Nuevo proveedor.", null),
                PasoTutorial("Consultar SUNAT", "Ingresa RUC 11 dígitos.", null),
                PasoTutorial("Contacto y despacho", "Asesor, teléfono, correo y mínimo.", null),
                PasoTutorial("Guardar", "Pulsa Guardar arriba a la derecha.", null)
            )
        ),
        TutorialDefinicion(
            id = "compras_hacer_pedido",
            titulo = "Pedir mercadería a un proveedor",
            subtitulo = "Elige proveedor, revisa stock bajo, ajusta cantidades y envía orden",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.SHOPPING_CART,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_HACER_PEDIDO,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_reposicion",
            textoBotonAccion = "Ir a Pedidos",
            pasos = listOf(
                PasoTutorial("Directorio", "Elige proveedor con alertas de stock.", null),
                PasoTutorial("Sugeridos y catálogo", "Añade cajas/blísters con − / +.", null),
                PasoTutorial("Mínimo despacho", "Verifica que cumpla monto mínimo.", null),
                PasoTutorial("Enviar pedido", "Pasa directo a bandeja Por recibir.", null)
            )
        ),
        TutorialDefinicion(
            id = "compras_recibir_con_factura",
            titulo = "Recibir mercadería con factura",
            subtitulo = "Registra lotes, vencimiento, N° de factura y eliges Contado o Crédito",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.PACKAGE,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_RECIBIR_CON_FACTURA,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_reposicion",
            textoBotonAccion = "Ir a Pedidos",
            pasos = listOf(
                PasoTutorial("Ingresar mercadería", "Abre orden en Por recibir.", null),
                PasoTutorial("Lote y vencimiento", "Anota recibido, lote y costo.", null),
                PasoTutorial("Con factura", "Llena N° comprobante y emisión.", null),
                PasoTutorial("Contado o Crédito", "Define vencimiento/pago y asienta.", null)
            )
        ),
        TutorialDefinicion(
            id = "compras_recibir_sin_factura",
            titulo = "Recibir mercadería sin factura",
            subtitulo = "Ingresa el stock físico con sus lotes sin generar cuenta por pagar",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.PACKAGE,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_RECIBIR_SIN_FACTURA,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_reposicion",
            textoBotonAccion = "Ir a Pedidos",
            pasos = listOf(
                PasoTutorial("Ingresar mercadería", "Abre la orden en Por recibir.", null),
                PasoTutorial("Lotes y costos", "Verifica cantidades y fechas.", null),
                PasoTutorial("Sin factura", "Marca Sin factura (sin deuda) y asienta.", null)
            )
        ),
        TutorialDefinicion(
            id = "compras_recibir_pendiente",
            titulo = "Recibir mercadería pendiente (parcial)",
            subtitulo = "Completa una entrega que llegó incompleta con la misma u otra factura",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.LAYERS,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_RECIBIR_PENDIENTE,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_reposicion",
            textoBotonAccion = "Ir a Por recibir",
            pasos = listOf(
                PasoTutorial("Orden parcial", "Abre orden con etiqueta Entrega parcial.", null),
                PasoTutorial("Faltantes recibidos", "Ingresa unidades restantes y su lote.", null),
                PasoTutorial("Misma u otra factura", "Vincula comprobante o descarta resto.", null)
            )
        ),
        TutorialDefinicion(
            id = "compras_aplicar_saldo_recepcion",
            titulo = "Aplicar saldo a favor en recepción",
            subtitulo = "Descuenta el dinero que nos debe el proveedor al registrar la compra",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.CREDIT_CARD,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_APLICAR_SALDO_RECEPCION,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_reposicion",
            textoBotonAccion = "Ir a Pedidos",
            pasos = listOf(
                PasoTutorial("Saldo disponible", "En recepción aparece el bloque Saldo a favor.", null),
                PasoTutorial("Marcar nota", "Elige qué nota de crédito descontar.", null),
                PasoTutorial("Nuevo neto", "Asienta pagando solo la diferencia.", null)
            )
        ),
        TutorialDefinicion(
            id = "compras_historial_ordenes",
            titulo = "Historial de compras y entregas",
            subtitulo = "Filtra órdenes pasadas por mes y revisa qué se recibió en cada una",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.FILE_TEXT,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_HISTORIAL,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_reposicion",
            textoBotonAccion = "Abrir Historial",
            pasos = listOf(
                PasoTutorial("Pestaña Historial", "Toca Historial en Compras.", null),
                PasoTutorial("Filtro Mes/Año", "Filtra el periodo y busca la orden.", null),
                PasoTutorial("Ver detalle", "Inspecciona lotes y factura vinculada.", null)
            )
        ),
        TutorialDefinicion(
            id = "compras_facturas_pagar",
            titulo = "Pagar facturas, alertas y prórroga",
            subtitulo = "Controla deudas vencidas o por vencer, abona todo/parcial o prorroga",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.CREDIT_CARD,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_FACTURAS_PAGAR,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_facturas",
            textoBotonAccion = "Ir a Facturas",
            pasos = listOf(
                PasoTutorial("Alertas de pago", "Filtra Vencidas y Por vencer.", null),
                PasoTutorial("Prorrogar plazo", "Extiende fecha si el proveedor aceptó.", null),
                PasoTutorial("Registrar pago", "Elige método/operación y confirma abono.", null)
            )
        ),
        TutorialDefinicion(
            id = "compras_facturas_nota_credito",
            titulo = "Aplicar nota de crédito a factura",
            subtitulo = "Descuenta devoluciones o diferencias por producto en el saldo real",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.FILE_TEXT,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_FACTURAS_NOTA_CREDITO,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_facturas",
            textoBotonAccion = "Ir a Facturas",
            pasos = listOf(
                PasoTutorial("Abrir factura", "Pulsa Nota de crédito al pie.", null),
                PasoTutorial("Por producto o monto", "Elige ítems − / + y N° NC.", null),
                PasoTutorial("Aplicar nota", "Confirma rebaja del saldo o saldo a favor.", null)
            )
        ),
        TutorialDefinicion(
            id = "compras_facturas_anular",
            titulo = "Anular una factura de compra",
            subtitulo = "Elige el motivo, define qué pasa con inventario y dinero y anula",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.SHIELD,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_FACTURAS_ANULAR,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_facturas",
            textoBotonAccion = "Ir a Facturas",
            pasos = listOf(
                PasoTutorial("Pulsa Anular", "Abre Anular en el pie de factura.", null),
                PasoTutorial("Motivo e inventario", "Elige motivo real y manejo de stock.", null),
                PasoTutorial("Destino del dinero", "Define Saldo a favor/Devolución y anula.", null)
            )
        ),
        TutorialDefinicion(
            id = "compras_saldo_favor_proveedor",
            titulo = "Saldo a favor (dinero que nos debe)",
            subtitulo = "Consulta notas vigentes por proveedor y aplícalas o registra reembolso",
            categoria = CategoriaTutorial.COMPRAS,
            icono = IconoTutorial.SHIELD,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.COMPRAS_SALDO_FAVOR,
            familiasPlanRequeridas = setOf("compras"),
            rutaAccionDirecta = "compras_proveedores",
            textoBotonAccion = "Ver Proveedores",
            pasos = listOf(
                PasoTutorial("Proveedor con saldo", "Abre ficha con insignia verde.", null),
                PasoTutorial("Notas vigentes", "Revisa cada crédito disponible.", null),
                PasoTutorial("Cobrar o aplicar", "Aplica a factura o registra reembolso.", null)
            )
        ),

        // ──────────────── 6. CLIENTES Y REPORTES ────────────────
        TutorialDefinicion(
            id = "clientes_crm",
            titulo = "Clientes frecuentes",
            subtitulo = "Guarda DNI o RUC una vez y cobra en un toque",
            categoria = CategoriaTutorial.CLIENTES_ANALITICA,
            icono = IconoTutorial.USER_CHECK,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.CLIENTES_DIRECTORIO,
            familiasPlanRequeridas = setOf("clientes"),
            rutaAccionDirecta = "clientes",
            textoBotonAccion = "Abrir Clientes",
            pasos = listOf(
                PasoTutorial("Registrar cliente", "Guarda DNI o RUC.", null),
                PasoTutorial("Usar en POS", "Aparece al cobrar en caja.", null)
            )
        ),
        TutorialDefinicion(
            id = "analitica_reportes",
            titulo = "Reportes y ganancias",
            subtitulo = "Controla ventas netas, margen y quiebres de stock en vivo",
            categoria = CategoriaTutorial.CLIENTES_ANALITICA,
            icono = IconoTutorial.BAR_CHART,
            colorInsignia = ColorInsigniaTutorial.ACENTO,
            escenaVisual = EscenaVisualTutorial.ANALITICA_PANEL,
            familiasPlanRequeridas = setOf("analitica"),
            rutaAccionDirecta = "analitica_reportes",
            textoBotonAccion = "Abrir Analítica",
            pasos = listOf(
                PasoTutorial("Filtrar periodo", "Cambia entre Hoy, Semana o Mes.", null),
                PasoTutorial("Margen y reposición", "Revisa utilidad y stock bajo.", null)
            )
        )
    )

    /** Busca una guía exacta por ID para abrirla desde el botón contextual `?`. */
    fun buscarPorId(id: String): TutorialDefinicion? =
        todos.firstOrNull { it.id == id }
}
