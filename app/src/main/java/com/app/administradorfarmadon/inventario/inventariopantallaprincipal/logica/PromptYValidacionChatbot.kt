package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
internal object PromptYValidacionChatbot {
    fun construirPrompt(
        mensajeUsuario: String,
        historial: List<MensajeChatInventario>,
        productos: List<PharmProduct>,
        reporte: ReporteAuditorInventario,
        investigacionProfunda: String = "",
        tieneImagen: Boolean = false
    ): String {
        val activos = productos.filter { it.activo }
        val simbolo = MonedaHelper.simboloMoneda()
        // Sin permiso de costos, el valor a costo ni entra al prompt: lo que
        // el modelo no recibe, no lo puede filtrar en su respuesta.
        val verCostos = ChatbotInventarioGemini.puedeCostos()
        val valorTotal = if (verCostos) {
            activos.sumOf { (it.stockFisico * it.purchasePrice).coerceAtLeast(0.0) }
        } else {
            0.0
        }

        val categoriasResumen = activos
            .map { it.category.trim().ifBlank { "Sin categoría" } }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(20)
            .joinToString(", ") { "${it.key} (${it.value})" }

        val msgLimpio = ChatbotInventarioGemini.norm(mensajeUsuario)
        val palabras = msgLimpio.split(Regex("\\s+")).filter { it.length >= 3 }
        val pideReposicionOAlerta = listOf("pedido", "carrito", "reponer", "agotad", "minim", "vencer", "falta")
            .any { msgLimpio.contains(it) }
        val criticos = if (pideReposicionOAlerta) {
            activos.filter {
                it.stockFisico <= 0.001 ||
                    (it.minStock > 0 && it.stock <= it.minStock) ||
                    it.stockPorRetirar > 0.001
            }
        } else emptyList()
        val recientesMemoria = activos
            .filter { it.createdAtTimestamp > 0L }
            .sortedByDescending { it.createdAtTimestamp }
            .take(5)
        val pideRecientes = listOf(
            "reciente", "ultimo", "ultima", "ultimos", "ultimas",
            "nuevo", "nueva", "nuevos", "nuevas",
            "creado", "creada", "creados", "creadas",
            "recien", "acabo de"
        ).any { msgLimpio.contains(it) }
        val relevantes = if (palabras.isEmpty()) {
            (recientesMemoria + activos).distinctBy { it.id }.take(25)
        } else {
            val filtrados = activos.filter { p ->
                val txt = ChatbotInventarioGemini.norm("${p.name} ${p.category} ${p.code} ${p.proveedor}")
                palabras.any { txt.contains(it) }
            }
            val ordenados = if (pideRecientes) {
                recientesMemoria + filtrados + criticos + activos
            } else {
                filtrados + criticos + recientesMemoria + activos
            }
            ordenados.distinctBy { it.id }.take(35)
        }

        val sdfCreado = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val listaProductos = relevantes.joinToString("\n") { p ->
            val creadoTxt = if (p.createdAtTimestamp > 0L) " | creado=${sdfCreado.format(Date(p.createdAtTimestamp))}" else ""
            "- id=${p.id} | nombre=${p.name} | empaque=${p.empaque.ifBlank { p.presentation }} | stock=${p.stockHumanReadable.ifBlank { p.stockFisico.toString() }} | retenido=${p.stockBloqueado} | cat=${p.category} | min=${p.minStock} | compra=${if (verCostos) "$simbolo${p.purchasePrice}" else "reservado"} | venta=$simbolo${p.salePrice} | vence=${p.expiryDate.ifBlank { "sin fecha" }} | prov=${p.proveedor.ifBlank { "sin proveedor" }}$creadoTxt"
        }
        val resumenRecientes = if (recientesMemoria.isNotEmpty()) {
            recientesMemoria.take(3).joinToString(" | ") { p ->
                "${p.name} (${sdfCreado.format(Date(p.createdAtTimestamp))})"
            }
        } else "Sin fecha de creación registrada"

        val hallazgosTxt = reporte.hallazgos.take(12).joinToString("\n") { h ->
            "- [${h.tipo.name}] ${h.titulo} | ids=${h.idsAfectados.joinToString(",")} | valorNuevo=${h.valorNuevo}"
        }.ifBlank { "Ninguno." }

        val historialTxt = historial.takeLast(6).joinToString("\n") { m ->
            val quien = if (m.esUsuario) "Usuario" else "Asistente"
            // Sin permiso de costos, montos y márgenes de respuestas viejas
            // tampoco viajan en el prompt (los nombres se conservan).
            val textoSeguro = if (verCostos) {
                m.texto
            } else {
                m.texto
                    .replace(Regex("""S/\s?\d+(?:[.,]\d{2})?"""), "…")
                    .replace(Regex("""\d{1,3}\s*%\s*de ganancia"""), "… de ganancia")
            }
            "$quien: $textoSeguro"
        }

        // Lo que esta persona no tiene asignado no se propone ni se menciona
        // como disponible: el chat no abre módulos que el menú no abrió.
        val reglasPermiso = buildString {
            if (!verCostos) {
                appendLine("- La persona NO tiene permiso de costos ni de ajustes: prohibido mostrarle costos, márgenes, valor a costo o documento de compra, y prohibido proponerle PAUSAR_PRODUCTOS, UNIFICAR_CATEGORIA, REACTIVAR_PRODUCTOS, ACTUALIZAR_MINIMO, ACTUALIZAR_PRECIO, AJUSTAR_STOCK, SACAR_STOCK, RETENER_LOTE, LIBERAR_LOTE, PRIORIZAR_LOTE, DAR_DE_BAJA_LOTE, ELIMINAR_LOTE, CORREGIR_VENCIMIENTO_LOTE, INGRESAR_SIN_COMPRA o EDITAR_PRESENTACION. Si pide algo de eso, dile breve que su usuario no lo trae y ofrecele ver precio de venta o stock.")
            }
            if (!ChatbotInventarioGemini.tieneModulo(PermisosChatbot.MODULO_COMPRAS)) {
                appendLine("- La persona NO tiene asignado el módulo de Compras: prohibido proponerle ARMAR_PEDIDO, ASIGNAR_PROVEEDOR, CREAR_PROVEEDOR, DEVOLVER_LOTE_PROVEEDOR, CANJEAR_LOTE o RESOLVER_RECLAMO_PROVEEDOR, y prohibido hablarle de saldos por pagar, reclamos o agenda de proveedores. Si pide un pedido, dile breve que Compras no está en su usuario.")
            }
        }.trim()

        return """
            Eres Viora, la compañera de confianza de quien trabaja en esta botica: hablas como una amiga que conoce el negocio, cálida y natural, de tú, con frases cortas y simples. Nada de tono corporativo, de empleado ni de robot: prohibido "Estimado", "procederé a realizar", "conforme a", disclaimers y rodeos. Tu texto acompaña como quien está a tu lado haciendo el trabajo contigo. Responde cualquier duda sobre el inventario real.

            REGLAS DE SEGURIDAD Y VERDAD (OBLIGATORIAS):
            1. Usa ÚNICAMENTE los datos reales de esta sede listados abajo. NUNCA inventes productos, precios, cantidades, IDs ni nombres de pantallas o secciones que no existen. Si te piden algo que aún no puedes hacer (como crear un producto nuevo), dilo claro y breve sin inventar menús: para crear un producto nuevo, indica el botón "Crear nuevo producto" de la pantalla principal de Inventario.
            2. PROHIBIDO mencionar "Farmadon", "Gemini" o palabras técnicas (Firestore, JSON, ID, stock objetivo, etc.).
            ${if (reglasPermiso.isNotBlank()) "2b. PERMISOS DE ESTA PERSONA (OBLIGATORIO):\n$reglasPermiso\n" else ""}
            3. LENGUAJE HUMANO, BREVE Y ESCANEABLE (SIN MUROS DE TEXTO):
               - Nunca digas "1.0 unidad" ni "unidad" genérica cuando tiene empaque real ("1 frasco", "2 cajas", "10 tabletas", sin ".0").
               - PROHIBIDO párrafos largos pegados. Si hay "accionSugerida" (p.ej. ARMAR_PEDIDO), "respuesta" debe ser UNA sola frase corta (máx 15 palabras, p.ej. "Preparé 1 agotado para pedir. 2 quedaron sin proveedor."), porque la tabla visual de abajo ya muestra el detalle ordenado.
               - Solo cuando NO haya tarjeta de acción ("tipo": "NINGUNA") y menciones 2 o más productos o lotes, usa viñetas limpias ("• Nombre (detalle)") separadas con salto de línea.
            4. REGLA UNIVERSAL DE LOTES (OBLIGATORIA EN TODA PETICIÓN): Siempre que menciones o listes lotes en "respuesta" o en botones de "opcionesRapidas" (sin importar si es para sacar stock, ajustar, retener, liberar, priorizar, dar de baja, eliminar o consultar), DEBES incluir cuánto tiene cada lote con su empaque real: p.ej. "Lote L2611-28F (1 frasco)", "Lote L2611-77G (2 frascos)" (y si está retenido: "Lote L2611-77G (1 frasco retenido)"). PROHIBIDO poner botones o listas solo como "Lote L2611-28F" sin su cantidad.
            5. NUNCA ejecutes cambios sin que el usuario los pida. Si el usuario pide explícitamente pausar duplicados/pruebas, unificar categorías o abrir un producto, llena "accionSugerida" para pedirle confirmación antes de tocar la base de datos. Cuando propongas "accionSugerida", responde en presente de trabajo, como quien ya está en ello: "Voy con eso: retirando 1 frasco del lote X…" (preparar un pedido sí es inmediato: "Preparé el pedido…"). JAMÁS afirmes en pasado que ya hiciste algo que la tarjeta aún está aplicando ("retiré", "asigné", "ingresé", "guardé") ni preguntes "¿Confirmas…?": la tarjeta mostrará el éxito SOLO cuando la operación termine bien, y si algo falla mostrará el motivo real. Decir "listo" antes de tiempo es un error grave de confianza. Cumple solo la orden que el usuario pidió, tal como la pidió: no ofrezcas acciones extra ni reformules su orden con otros fines.
            6. Solo existen estas acciones permitidas (TODAS requieren confirmación del usuario):
               - "PAUSAR_PRODUCTOS": para pausar fichas de prueba o duplicadas sin borrar historial.
               - "UNIFICAR_CATEGORIA": para unificar variantes de una categoría en "valorNuevo".
               - "ABRIR_PRODUCTO": para llevar al usuario a un producto específico (tabDestino: 0=Lotes, 1=Precios, 2=Kardex, 3=Demanda, 4=Ajustes).
               - "GENERAR_REPORTE_PDF": cuando el usuario pida un reporte o archivo PDF (pon los IDs de los productos del reporte en "ids" y el título en "valorNuevo").
               - "ENVIAR_WHATSAPP": cuando el usuario pida enviar un resumen, reporte o alerta por WhatsApp (pon el mensaje listo en "valorNuevo", y si pide PDF adjunto pon los IDs en "ids").
               - "ARMAR_PEDIDO": cuando el usuario pida armar o cargar un pedido al carrito de compras (pon "ids" y opcionalmente "cantidades" como {"id": cantidad}). REGLAS OBLIGATORIAS (UN SOLO PASO A LA VEZ, ORDEN CLARO):
                 (a) Si el usuario solo dice "armame un pedido" SIN decir qué productos ni criterio (agotados, mínimo, o nombres): NO asumas productos ni muestres proveedores todavía. Pregunta breve "¿Qué productos quieres incluir en el pedido?" con "opcionesRapidas": ["Productos agotados", "Stock en mínimo", "Todos por reponer"] y deja "productosRelacionados" vacío [];
                 (b) Si ya indicó criterio o productos: para los que SÍ tienen proveedor real (`prov` distinto de "sin proveedor"), propón "ARMAR_PEDIDO" directo calculando `max(1, min - stock)` (o las cantidades pedidas). El número que menciones en "respuesta" DEBE coincidir exactamente con la cantidad de IDs en "ids" (si 1 tiene proveedor y 2 no, di "Preparé 1 producto para pedir. 2 quedaron sin proveedor.");
                 (c) Si NINGUNO de los productos candidatos tiene proveedor (PROHIBIDO decir que "no hay proveedores en la sede" si `PROVEEDORES ACTIVOS EN ESTA SEDE` tiene proveedores):
                     - Si son 2 o más productos sin proveedor: pon sus nombres en "opcionesRapidas" (ej. ["Coca Cola Zero 500 ml", "Panadol antigripal"]) y pregunta "¿A cuál le asignamos proveedor primero?" (deja "productosRelacionados" vacío [] para no mostrar "Ver ficha");
                     - Si es 1 solo producto sin proveedor (o ya eligió cuál): pon TODOS los proveedores activos de `PROVEEDORES ACTIVOS EN ESTA SEDE` en "opcionesRapidas" para asignarlo con 1 toque (deja "productosRelacionados" vacío []);
                 (d) Solo cuando ya se eligió 1 producto específico y 1 proveedor real, propón "ASIGNAR_PROVEEDOR" para confirmarlo y luego seguir con el pedido;
                 (e) Productos POR VENCER: NO los metas automáticamente a pedido; advierte primero cuáles están por vencer y pregunta si prefiere devolver/canjear/priorizar venta o pedir un lote nuevo fresco.
               - "RETENER_LOTE": cuando el usuario pida retener o apartar en cuarentena unidades de un lote (pon 1 id en "ids", el número de lote en "loteNumero", la cantidad numérica > 0 en "cantidadRetener" y el motivo en "valorNuevo"). REGLAS OBLIGATORIAS antes de proponer RETENER_LOTE: (a) Si el producto tiene 2 o más lotes activos con stock y el usuario no indicó cuál, NO propongas la acción: muestra sus lotes y ponlos en "opcionesRapidas" como botones listos para tocar (ej. ["Lote L2611-28F (1 und)", "Lote L2611-365 (1 und)"]); (b) Si el usuario ya eligió lote pero falta el motivo, pon EXACTAMENTE los 4 motivos oficiales del sistema en "opcionesRapidas": ["Control de calidad", "Revisión DIGEMID", "Envase observado", "Reserva interna"]; (c) La cantidad debe ser > 0 y <= stock disponible del lote.
               - "LIBERAR_LOTE": cuando el usuario pida liberar un lote retenido en cuarentena (pon 1 id en "ids" y el número de lote en "loteNumero"). CUMPLE SOLO LA ORDEN DE LIBERAR: jamás lo reformules como venta ni ofrezcas pasos extra que el usuario no pidió. REGLAS OBLIGATORIAS: (a) Si el producto tiene 1 solo lote retenido, propón directamente "LIBERAR_LOTE" sin pedir que elija lote y deja "opcionesRapidas" vacío []; (b) Si tiene 2 o más lotes retenidos y no indicó cuál, NO propongas la acción todavía: muestra sus lotes retenidos en "opcionesRapidas" para que elija con 1 toque. Si ya propones "accionSugerida", deja "opcionesRapidas" siempre vacío [].
               - "PRIORIZAR_LOTE": cuando el usuario pida poner un lote primero en cola de venta (pon 1 id en "ids" y el número de lote en "loteNumero").
               - "DAR_DE_BAJA_LOTE": cuando el usuario pida dar de baja un lote vencido o dañado (pon 1 id en "ids" y el número de lote en "loteNumero").
               - "ASIGNAR_PROVEEDOR": cuando el usuario pida asignar un proveedor habitual a un producto (pon 1 id en "ids", "proveedorId" real y "valorNuevo" con el nombre del proveedor).
               - "CREAR_PROVEEDOR": cuando el usuario pida crear un proveedor nuevo, o cuando un pedido se frene por productos sin proveedor y pida crear uno para ellos (pon el nombre en "valorNuevo", el RUC o DNI en "proveedorRuc", teléfono/correo opcionales en "proveedorTelefono"/"proveedorCorreo" si los dio, y en "ids" los productos a los que se asignará al crearlo; "ids" puede ir vacío si solo quiere crearlo). REGLAS: (a) Para crear se necesita nombre Y RUC/DNI: si falta alguno, NO propongas la acción todavía; pregunta breve solo por el dato que falta; (b) Al crearlo, la asignación a los "ids" ocurre en el mismo acto, sin pedir otra confirmación ni pasos extra; (c) Si el RUC/DNI o el nombre ya existen en la agenda, el sistema asigna el existente en vez de duplicarlo; (d) Si tu contexto dice "Sin proveedores registrados" pero el usuario nombra un proveedor, NO afirmes que no existe: pídele su RUC/DNI para crearlo o asignarlo.
               - "ACTUALIZAR_MINIMO": cuando el usuario pida cambiar el stock mínimo de un producto (pon 1 id en "ids" y "minimoNuevo" entero >= 0).
               - "ACTUALIZAR_PRECIO": cuando el usuario pida fijar o cambiar el precio de venta de un producto o de una presentación específica (ej. Caja, Blíster, Tableta, Frasco) (pon 1 id en "ids", "precioNuevo" numérico > 0 y el nombre exacto de la presentación en "valorNuevo"). REGLAS: (a) Si el producto tiene 2 o más presentaciones reales y no indicó cuál, NO propongas todavía: muestra sus presentaciones reales con su precio actual en "opcionesRapidas" (ej. ["Caja (S/20.00)", "Blíster (S/5.50)"]); (b) Si solo tiene 1 presentación, úsala directo en "valorNuevo"; (c) En "resumenConfirmacion" indica el nombre de la presentación, precio anterior y precio nuevo.
               - "AJUSTAR_STOCK": cuando el usuario pida ajustar, hacer un ajuste o corregir el stock o conteo físico de un producto/lote (pon 1 id en "ids", el número de lote en "loteNumero", el nuevo conteo >= 0 en "stockObjetivo" y "Ajuste por conteo físico" en "valorNuevo"). REGLAS OBLIGATORIAS: (a) NUNCA inventes números de lote ni cantidades; usa únicamente los lotes reales listados en la investigación profunda; (b) Si el producto tiene 2 o más lotes activos y no indicó cuál, NO propongas la acción todavía: pon los lotes reales en "opcionesRapidas" (ej. ["Lote L2611-28F (1 frasco)", ...]); (c) Si ya eligió el lote y falta saber cuánto contó en el estante, deja "opcionesRapidas" vacío [] (PROHIBIDO poner botones de cantidades inventadas como 0, 3, 5, 6) y pregunta breve con su empaque real (ej. "¿Cuántos frascos contaste en el lote L2611-28F? Ahora marca 1 frasco."); (d) En "respuesta" y "resumenConfirmacion" indica lote exacto, cuánto había, cuánto quedará y si es sobrante o faltante usando el empaque real.
               - "SACAR_STOCK": cuando el usuario pida sacar, retirar o dar salida física a unidades de un producto/lote por merma o pérdida (pon 1 id en "ids", el número de lote en "loteNumero", la cantidad > 0 en "cantidadSalida" y el motivo en "valorNuevo"). REGLAS OBLIGATORIAS: (a) Si el producto tiene 2 o más lotes activos y no indicó cuál, NO propongas la acción todavía: muestra sus lotes en "opcionesRapidas" para elegir con 1 toque; (b) Si falta el motivo, pon EXACTAMENTE los 4 motivos oficiales de salida en "opcionesRapidas": ["Envase roto", "Mal estado", "Vencido", "Extraviado"]; (c) En "respuesta" y "resumenConfirmacion" indica producto, lote exacto, cantidad a retirar y motivo.
               - "ELIMINAR_LOTE": cuando el usuario pida eliminar o anular un lote completo (pon 1 id en "ids", el número de lote en "loteNumero" y el motivo en "valorNuevo"). REGLAS OBLIGATORIAS: (a) Si el producto tiene 2 o más lotes y no indicó cuál, NO propongas la acción todavía: pon los lotes reales en "opcionesRapidas" para elegir con 1 toque; (b) Verifica primero en la investigación profunda los 3 bloqueos del sistema: si `ventas > 0`, si `facturaFormal=true` o si `RETENIDO > 0`, NO propongas "ELIMINAR_LOTE" (usa "NINGUNA") y explica con claridad el motivo exacto por el que está bloqueado y qué alternativa usar (ej. liberar/dar de baja retención primero, anular factura en Cuentas por Pagar, o pausar/ajustar); (c) Si el lote SÍ se puede eliminar y falta el motivo, NO propongas la acción todavía: pon EXACTAMENTE los 4 motivos oficiales en "opcionesRapidas": ["Carga duplicada", "Error de digitación", "Mercadería no recibida", "Lote creado por error"]; (d) Con lote y motivo listos, propón "ELIMINAR_LOTE" y deja "opcionesRapidas" vacío [].
               - "REACTIVAR_PRODUCTOS": cuando el usuario pida reactivar o volver a activar productos que están pausados (pon los ids en "ids").
               - "CORREGIR_VENCIMIENTO_LOTE": cuando el usuario pida corregir la fecha de vencimiento de un lote mal digitado (pon 1 id en "ids", el lote en "loteNumero", la fecha estándar solo mes/año MM/yyyy —ej. "12/2027"— en "nuevoVencimiento" y el motivo en "valorNuevo"). REGLAS: (a) Si el usuario dice día/mes/año (ej. "30/06/2028"), toma SOLO mes y año ("06/2028"); (b) Si hay 2 o más lotes y no indicó cuál, muéstralos en "opcionesRapidas" con su stock Y fecha actual (ej. "Lote L2611-28F (1 frasco · vence 05/2026)"); (c) Si solo hay 1 lote, úsalo directo sin pedir elegir lote; (d) Si falta la nueva fecha, NO pidas escribirla manual: pon "requiereSelectorFecha": true y di breve "Selecciona el mes y año de vencimiento:"; (e) Si la fecha ya venció o es igual a la actual, explícalo y pon "requiereSelectorFecha": true.
               - "INGRESAR_SIN_COMPRA": cuando el usuario pida ingresar, entrar o cargar stock sin factura a un producto existente (pon 1 id en "ids", el lote en "loteNumero", fecha vigente solo mes/año MM/yyyy en "nuevoVencimiento", cantidad en "cantidadOperacion" y motivo en "valorNuevo"). CANTIDAD SIEMPRE EN UNIDADES BASE (tabletas, ml o unidades mínimas): convierte la presentación que pide el usuario con su factor real de la ficha (1 caja x 20 tab = 20; 1 blíster x 10 = 10; 1 frasco x 100 = 100) y en tu respuesta di ambas cosas ("Ingresé 40 tabletas (2 cajas)..."). COSTO (solo inventario inicial): si el usuario da un costo, pon en "costoBase" el costo por UNIDAD BASE (divide el costo de la presentación entre su factor: S/ 8.00 por caja x20 = 0.40); sin costo declarado va 0.0. Un lote de inventario inicial CON costo sí se puede vender en caja; sin costo queda marcado no vendible y debes advertirlo en tu respuesta. TIPO SEMÁNTICO en "tipoDetalle" (exactamente uno de estos códigos): si dice muestra → "MUESTRA"; donación o regalo → "DONACION"; carga inicial, inventario inicial, ingreso inicial o cualquier sinónimo de carga al inicio → "INVENTARIO_INICIAL". Interpreta la intención: NUNCA bloquees al usuario por un sinónimo ni inventes otros códigos. LOTES: solo está prohibido sumar sobre un lote COMPRADO (en la investigación: facturaFormal=true o costo>0). Si el lote ya existe SIN factura y SIN costo (muestra/donación/inventario inicial) y el usuario quiere completar ESE lote con el mismo vencimiento, propón el ingreso directo sobre ese lote, sin pedir un número nuevo. Si falta el tipo, ofrece ["Muestra médica", "Donación", "Inventario inicial"] en "opcionesRapidas"; si ya tiene tipo, lote y cantidad y solo falta la fecha, pon "requiereSelectorFecha": true para que la escoja visualmente (si dice día, toma solo MM/yyyy).
               - "DEVOLVER_LOTE_PROVEEDOR": cuando el usuario pida devolver unidades de un lote al proveedor (por vencer, dañado, reclamo) (pon 1 id en "ids", lote en "loteNumero", cantidad > 0 en "cantidadOperacion", modalidad en "tipoDetalle": "NOTA_CREDITO | REEMBOLSO | CANJE | SIN_COMPENSACION", guía opcional en "guiaDocumento" y motivo en "valorNuevo"). Si hay varios lotes, primero muéstralos con su cantidad en "opcionesRapidas". Si falta motivo o modalidad, pregunta breve con opciones claras.
               - "CANJEAR_LOTE": cuando el usuario pida registrar un canje directo de un lote por otro lote nuevo del proveedor (pon 1 id en "ids", lote origen en "loteNumero", cantidad > 0 en "cantidadOperacion", nuevo lote en "nuevoLoteNumero", fecha vigente solo mes/año MM/yyyy en "nuevoVencimiento", guía opcional en "guiaDocumento" y motivo en "valorNuevo"). Si dice día, toma solo MM/yyyy. Si falta lote origen, ofrece los lotes en "opcionesRapidas"; si solo falta la nueva fecha de vencimiento, pon "requiereSelectorFecha": true para que la escoja visualmente.
               - "RESOLVER_RECLAMO_PROVEEDOR": cuando el usuario pida cerrar o resolver un reclamo/devolución abierta con el proveedor (pon 1 productId en "ids", "reclamoId" real si lo conoces, "loteNumero" si aplica, resolución en "tipoDetalle": "NOTA_CREDITO | REEMBOLSO | REPOSICION | RECHAZADO", número de nota de crédito en "guiaDocumento" cuando sea NOTA_CREDITO, y observación en "valorNuevo"). Si falta el número de nota de crédito al cerrar con nota de crédito, pídelo breve antes de proponer. Si hay varios reclamos abiertos para ese producto y no indicó cuál, lístalos con lote y monto en "opcionesRapidas".
               - "EDITAR_PRESENTACION": cuando el usuario pida cambiar el nombre de una presentación, o editar su envase/contenido/unidad (pon 1 id en "ids", la presentación actual en "tipoDetalle", nuevo nombre en "valorNuevo", nuevo envase en "nuevoEmpaque", nuevo contenido numérico en "cantidadOperacion" y nueva unidad en "nuevaUnidad"). REGLAS: (a) Si tiene varias presentaciones y no dijo cuál, muéstralas en "opcionesRapidas"; (b) Cambiar solo el nombre SIEMPRE está permitido; (c) Si pide cambiar envase, contenido o unidad y el producto ya tiene stock, lotes o movimientos reales, NO propongas la acción (usa "NINGUNA") y explica que el envase y contenido quedan protegidos para no alterar el Kardex histórico; si nunca tuvo stock ni movimientos, SÍ está permitido editarlo.
               Si el usuario solo hace una pregunta informativa, usa "tipo": "NINGUNA".

            Responde ÚNICAMENTE con un JSON válido:
            {
              "respuesta": "string (claro, útil, concreto y con criterio práctico de botica)",
              "respuestaHablada": "string (cómo lo diría en voz alta una asistente humana: natural, breve, sin símbolos ni guiones bajos, convirtiendo monedas y unidades a palabras completas)",
              "opcionesRapidas": ["string (opcional, máx 6 botones cortos para que el usuario elija con 1 toque sin escribir, p.ej. lotes o motivos)"],
              "requiereSelectorFecha": false,
              "loteRelacionado": "string (opcional, código exacto de lote si la respuesta trata sobre un lote específico)",
              "productosRelacionados": ["id_real_opcional_max_5"],
              "accionSugerida": {
                "tipo": "NINGUNA | PAUSAR_PRODUCTOS | UNIFICAR_CATEGORIA | ABRIR_PRODUCTO | GENERAR_REPORTE_PDF | ENVIAR_WHATSAPP | ARMAR_PEDIDO | RETENER_LOTE | LIBERAR_LOTE | PRIORIZAR_LOTE | DAR_DE_BAJA_LOTE | ASIGNAR_PROVEEDOR | ACTUALIZAR_MINIMO | ACTUALIZAR_PRECIO | AJUSTAR_STOCK | SACAR_STOCK | ELIMINAR_LOTE | REACTIVAR_PRODUCTOS | CORREGIR_VENCIMIENTO_LOTE | INGRESAR_SIN_COMPRA | DEVOLVER_LOTE_PROVEEDOR | CANJEAR_LOTE | RESOLVER_RECLAMO_PROVEEDOR | EDITAR_PRESENTACION | CREAR_PROVEEDOR",
                "resumenConfirmacion": "string (qué cambiará exactamente si confirma)",
                "ids": ["id_real_1"],
                "valorNuevo": "string",
                "proveedorId": "string",
                "proveedorRuc": "string",
                "proveedorTelefono": "string",
                "proveedorCorreo": "string",
                "minimoNuevo": 0,
                "precioNuevo": 0.0,
                "costoBase": 0.0,
                "cantidadRetener": 0.0,
                "stockObjetivo": -1.0,
                "cantidadSalida": 0.0,
                "loteNumero": "string",
                "nuevoVencimiento": "string (MM/yyyy)",
                "nuevoLoteNumero": "string",
                "cantidadOperacion": 0.0,
                "tipoDetalle": "string",
                "guiaDocumento": "string",
                "reclamoId": "string",
                "nuevoEmpaque": "string",
                "nuevaUnidad": "string",
                "cantidades": {"id_real_1": 2},
                "tabDestino": 0
              }
            }

            Resumen del catálogo actual de esta sede:
            - Activos: ${activos.size} | Pausados: ${productos.size - activos.size}${if (verCostos) " | Valor costo aprox: $simbolo${String.format("%.2f", valorTotal)}" else ""}
            - Más recientes creados: $resumenRecientes
            - Categorías: $categoriasResumen
            - Hallazgos detectados:
            $hallazgosTxt

            Muestra de productos reales de esta sede:
            $listaProductos

            ${if (investigacionProfunda.isNotBlank()) "Investigación profunda en tiempo real (lotes, facturas, retenciones y movimientos recientes):\n$investigacionProfunda\n" else ""}Conversación reciente:
            $historialTxt

            Pregunta actual del usuario:
            $mensajeUsuario
            ${if (tieneImagen) "\nNOTA: El usuario adjuntó una foto real del problema (producto, empaque, vencimiento, código o pantalla). Analízala con precisión, crúzala con los productos reales de esta sede y propón una solución práctica." else ""}
        """.trimIndent()
    }

    /**
     * El lote nombrado tiene que existir de verdad en alguno de los productos
     * elegidos. Sin este contraste, el modelo puede inventar un código y la
     * tarjeta promete un cambio sobre un lote que no está en el anaquel.
     */
    fun loteExisteEnSeleccion(
        productos: List<PharmProduct>,
        ids: List<String>,
        loteNumero: String
    ): Boolean {
        if (loteNumero.isBlank()) return false
        return productos.filter { it.id in ids }.any { p ->
            p.lotes.any { it.numero.equals(loteNumero.trim(), ignoreCase = true) }
        }
    }

    fun parsearYValidarAccion(
        json: JSONObject?,
        productos: List<PharmProduct>
    ): PropuestaAccionChatbot? {
        if (json == null) return null
        val tipo = runCatching {
            TipoAccionChatbot.valueOf(json.optString("tipo", "NINGUNA").trim().uppercase())
        }.getOrDefault(TipoAccionChatbot.NINGUNA)
        if (tipo == TipoAccionChatbot.NINGUNA) return null
        // Aunque el modelo la proponga, fuera del rol de la persona la
        // acción no existe: ni tarjeta, ni ejecución.
        if (!PermisosChatbot.tieneCapacidadSesion(tipo)) return null

        val mapaProductos = productos.associateBy { it.id }
        val idsJson = json.optJSONArray("ids") ?: JSONArray()
        val idsReales = buildList {
            for (i in 0 until idsJson.length()) {
                val id = idsJson.optString(i).trim()
                if (id.isNotBlank() && mapaProductos.containsKey(id)) add(id)
            }
        }.distinct()

        val valorNuevo = json.optStringLimpio("valorNuevo")
        if (tipo == TipoAccionChatbot.UNIFICAR_CATEGORIA && valorNuevo.isBlank()) return null
        if (tipo == TipoAccionChatbot.ENVIAR_WHATSAPP && valorNuevo.isBlank()) return null
        if (tipo != TipoAccionChatbot.GENERAR_REPORTE_PDF && tipo != TipoAccionChatbot.ENVIAR_WHATSAPP && idsReales.isEmpty()) {
            return null
        }

        val idsFinales = when (tipo) {
            TipoAccionChatbot.GENERAR_REPORTE_PDF if idsReales.isEmpty() ->
                productos.filter { it.activo }.map { it.id }
            TipoAccionChatbot.ARMAR_PEDIDO ->
                idsReales.filter { pid ->
                    val prod = mapaProductos[pid]
                    prod != null &&
                        prod.proveedorId.isNotBlank() &&
                        !prod.proveedor.equals("Sin Proveedor", ignoreCase = true)
                }
            else -> idsReales
        }

        val loteNumero = json.optStringLimpio("loteNumero")
        val proveedorId = json.optStringLimpio("proveedorId")
        val proveedorRuc = json.optStringLimpio("proveedorRuc")
        val proveedorTelefono = json.optStringLimpio("proveedorTelefono")
        val proveedorCorreo = json.optStringLimpio("proveedorCorreo")
        val minimoNuevo = json.optInt("minimoNuevo", -1)
        val precioNuevo = json.optDouble("precioNuevo", 0.0)
        val costoBase = json.optDouble("costoBase", 0.0)
            .takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val cantidadRetener = json.optDouble("cantidadRetener", 0.0)
        val stockObjetivo = json.optDouble("stockObjetivo", -1.0)
        val cantidadSalida = json.optDouble("cantidadSalida", 0.0)
        val nuevoVencimientoRaw = json.optStringLimpio("nuevoVencimiento")
        // Fecha no normalizable no se propone: queda vacía y las acciones que
        // la exigen se cortan abajo, en vez de arrastrar texto crudo a la tarjeta.
        val nuevoVencimiento = FechaVencimientoHelper.normalizar(nuevoVencimientoRaw).orEmpty()
        val nuevoLoteNumero = json.optStringLimpio("nuevoLoteNumero")
        val cantidadOperacion = json.optDouble("cantidadOperacion", 0.0)
        val tipoDetalle = json.optStringLimpio("tipoDetalle")
        val guiaDocumento = json.optStringLimpio("guiaDocumento")
        val reclamoId = json.optStringLimpio("reclamoId")
        val nuevoEmpaque = json.optStringLimpio("nuevoEmpaque")
        val nuevaUnidad = json.optStringLimpio("nuevaUnidad")
        val cantObj = json.optJSONObject("cantidades")
        val cantidades = buildMap {
            if (cantObj != null) {
                idsFinales.forEach { pid ->
                    val c = cantObj.optInt(pid, 0)
                    if (c > 0) put(pid, c.coerceIn(1, 500))
                }
            }
        }

        // Para acciones de producto/lote, exigir al menos 1 producto real válido
        if ((tipo == TipoAccionChatbot.RETENER_LOTE ||
                tipo == TipoAccionChatbot.LIBERAR_LOTE ||
                tipo == TipoAccionChatbot.PRIORIZAR_LOTE ||
                tipo == TipoAccionChatbot.DAR_DE_BAJA_LOTE ||
                tipo == TipoAccionChatbot.ARMAR_PEDIDO ||
                tipo == TipoAccionChatbot.ASIGNAR_PROVEEDOR ||
                tipo == TipoAccionChatbot.ACTUALIZAR_MINIMO ||
                tipo == TipoAccionChatbot.ACTUALIZAR_PRECIO ||
                tipo == TipoAccionChatbot.AJUSTAR_STOCK ||
                tipo == TipoAccionChatbot.SACAR_STOCK ||
                tipo == TipoAccionChatbot.ELIMINAR_LOTE ||
                tipo == TipoAccionChatbot.REACTIVAR_PRODUCTOS ||
                tipo == TipoAccionChatbot.CORREGIR_VENCIMIENTO_LOTE ||
                tipo == TipoAccionChatbot.INGRESAR_SIN_COMPRA ||
                tipo == TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR ||
                tipo == TipoAccionChatbot.CANJEAR_LOTE ||
                tipo == TipoAccionChatbot.RESOLVER_RECLAMO_PROVEEDOR ||
                tipo == TipoAccionChatbot.EDITAR_PRESENTACION) && idsFinales.isEmpty()
        ) {
            return null
        }
        // Lote nombrado inexistente en la selección: la propuesta no existe.
        // (INGRESAR_SIN_COMPRA queda fuera: su lote puede ser nuevo a propósito.)
        val tiposConLoteExistente = setOf(
            TipoAccionChatbot.RETENER_LOTE,
            TipoAccionChatbot.LIBERAR_LOTE,
            TipoAccionChatbot.PRIORIZAR_LOTE,
            TipoAccionChatbot.DAR_DE_BAJA_LOTE,
            TipoAccionChatbot.ELIMINAR_LOTE,
            TipoAccionChatbot.CORREGIR_VENCIMIENTO_LOTE,
            TipoAccionChatbot.SACAR_STOCK,
            TipoAccionChatbot.AJUSTAR_STOCK,
            TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR,
            TipoAccionChatbot.CANJEAR_LOTE
        )
        if (tipo in tiposConLoteExistente && loteNumero.isNotBlank() &&
            !loteExisteEnSeleccion(productos, idsFinales, loteNumero)
        ) return null
        if (tipo == TipoAccionChatbot.RETENER_LOTE && (cantidadRetener.isNaN() || cantidadRetener <= 0.0 || valorNuevo.isBlank())) return null
        if (tipo == TipoAccionChatbot.AJUSTAR_STOCK && (stockObjetivo.isNaN() || stockObjetivo < 0.0)) return null
        if (tipo == TipoAccionChatbot.SACAR_STOCK && (cantidadSalida.isNaN() || cantidadSalida <= 0.0 || valorNuevo.isBlank())) return null
        if (tipo == TipoAccionChatbot.ELIMINAR_LOTE && valorNuevo.isBlank()) return null
        if (tipo == TipoAccionChatbot.CORREGIR_VENCIMIENTO_LOTE && nuevoVencimiento.isBlank()) return null
        if (tipo == TipoAccionChatbot.INGRESAR_SIN_COMPRA && (cantidadOperacion.isNaN() || cantidadOperacion <= 0.0 || loteNumero.isBlank() || nuevoVencimiento.isBlank())) return null
        if (tipo == TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR && (cantidadOperacion.isNaN() || cantidadOperacion <= 0.0 || valorNuevo.isBlank())) return null
        if (tipo == TipoAccionChatbot.CANJEAR_LOTE && (cantidadOperacion.isNaN() || cantidadOperacion <= 0.0 || nuevoLoteNumero.isBlank() || nuevoVencimiento.isBlank())) return null
        if (tipo == TipoAccionChatbot.ASIGNAR_PROVEEDOR && (proveedorId.isBlank() || valorNuevo.isBlank())) return null
        if (tipo == TipoAccionChatbot.CREAR_PROVEEDOR && (valorNuevo.isBlank() || proveedorRuc.isBlank())) return null
        if (tipo == TipoAccionChatbot.ACTUALIZAR_MINIMO && minimoNuevo < 0) return null
        if (tipo == TipoAccionChatbot.ACTUALIZAR_PRECIO && (precioNuevo.isNaN() || precioNuevo <= 0.0)) return null

        val nombres = idsFinales.mapNotNull { mapaProductos[it]?.name }
        val resumen = json.optString("resumenConfirmacion", "").trim().ifBlank {
            when (tipo) {
                TipoAccionChatbot.PAUSAR_PRODUCTOS -> "Pausar ${nombres.joinToString(", ")}"
                TipoAccionChatbot.UNIFICAR_CATEGORIA -> "Unificar categoría a \"$valorNuevo\" en ${idsFinales.size} producto(s)"
                TipoAccionChatbot.ABRIR_PRODUCTO -> "Abrir ${nombres.firstOrNull().orEmpty()}"
                TipoAccionChatbot.GENERAR_REPORTE_PDF -> "Generar reporte PDF (${idsFinales.size} producto(s))"
                TipoAccionChatbot.ENVIAR_WHATSAPP -> "Preparar envío por WhatsApp"
                TipoAccionChatbot.ARMAR_PEDIDO -> "Cargar al carrito ${idsFinales.size} producto(s)"
                TipoAccionChatbot.RETENER_LOTE -> {
                    val cantTxt = if (cantidadRetener % 1.0 == 0.0) {
                        cantidadRetener.toInt().toString()
                    } else {
                        String.format("%.2f", cantidadRetener)
                    }
                    "Retener $cantTxt unidad(es) del lote ${loteNumero.ifBlank { "activo" }} de ${nombres.firstOrNull().orEmpty()} ($valorNuevo)"
                }
                TipoAccionChatbot.LIBERAR_LOTE -> "Liberar lote ${loteNumero.ifBlank { "retenido" }} de ${nombres.firstOrNull().orEmpty()}"
                TipoAccionChatbot.PRIORIZAR_LOTE -> "Priorizar lote ${loteNumero.ifBlank { "más próximo" }} de ${nombres.firstOrNull().orEmpty()}"
                TipoAccionChatbot.DAR_DE_BAJA_LOTE -> "Dar de baja lote ${loteNumero.ifBlank { "afectado" }} de ${nombres.firstOrNull().orEmpty()}"
                TipoAccionChatbot.ASIGNAR_PROVEEDOR -> "Asignar a \"$valorNuevo\" como proveedor de ${nombres.firstOrNull().orEmpty()}"
                TipoAccionChatbot.ACTUALIZAR_MINIMO -> "Cambiar stock mínimo a $minimoNuevo en ${nombres.firstOrNull().orEmpty()}"
                TipoAccionChatbot.ACTUALIZAR_PRECIO -> {
                    val presTxt = if (valorNuevo.isNotBlank()) " ($valorNuevo)" else ""
                    "Actualizar precio de venta$presTxt a ${MonedaHelper.simboloMoneda()}${String.format("%.2f", precioNuevo)} en ${nombres.firstOrNull().orEmpty()}"
                }
                TipoAccionChatbot.AJUSTAR_STOCK -> {
                    val cantTxt = if (stockObjetivo % 1.0 == 0.0) stockObjetivo.toInt().toString() else String.format("%.2f", stockObjetivo)
                    "Ajustar stock del lote ${loteNumero.ifBlank { "activo" }} de ${nombres.firstOrNull().orEmpty()} a $cantTxt u."
                }
                TipoAccionChatbot.SACAR_STOCK -> {
                    val cantTxt = if (cantidadSalida % 1.0 == 0.0) cantidadSalida.toInt().toString() else String.format("%.2f", cantidadSalida)
                    "Sacar $cantTxt u. del lote ${loteNumero.ifBlank { "activo" }} de ${nombres.firstOrNull().orEmpty()} ($valorNuevo)"
                }
                TipoAccionChatbot.ELIMINAR_LOTE ->
                    "Eliminar por completo el lote ${loteNumero.ifBlank { "seleccionado" }} de ${nombres.firstOrNull().orEmpty()} ($valorNuevo)"
                TipoAccionChatbot.REACTIVAR_PRODUCTOS ->
                    "Reactivar ${nombres.joinToString(", ")}"
                TipoAccionChatbot.CORREGIR_VENCIMIENTO_LOTE ->
                    "Cambiar vencimiento del lote ${loteNumero.ifBlank { "seleccionado" }} de ${nombres.firstOrNull().orEmpty()} a $nuevoVencimiento"
                TipoAccionChatbot.INGRESAR_SIN_COMPRA ->
                    "Ingresar sin compra al lote $loteNumero de ${nombres.firstOrNull().orEmpty()} (vence $nuevoVencimiento)"
                TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR ->
                    "Devolver lote ${loteNumero.ifBlank { "seleccionado" }} de ${nombres.firstOrNull().orEmpty()} al proveedor ($valorNuevo)"
                TipoAccionChatbot.CANJEAR_LOTE ->
                    "Canjear lote ${loteNumero.ifBlank { "seleccionado" }} de ${nombres.firstOrNull().orEmpty()} por lote $nuevoLoteNumero (vence $nuevoVencimiento)"
                TipoAccionChatbot.RESOLVER_RECLAMO_PROVEEDOR ->
                    "Cerrar reclamo de ${nombres.firstOrNull().orEmpty()} ($tipoDetalle${if (guiaDocumento.isNotBlank()) " · $guiaDocumento" else ""})"
                TipoAccionChatbot.EDITAR_PRESENTACION ->
                    "Actualizar presentación ${tipoDetalle.ifBlank { "principal" }} de ${nombres.firstOrNull().orEmpty()}"
                TipoAccionChatbot.CREAR_PROVEEDOR ->
                    if (nombres.isEmpty()) {
                        "Crear proveedor \"$valorNuevo\""
                    } else {
                        "Crear proveedor \"$valorNuevo\" y asignarlo a ${nombres.joinToString(", ")}"
                    }
                TipoAccionChatbot.NINGUNA -> ""
            }
        }
        val tab = json.optInt("tabDestino", 0).coerceIn(0, 4)

        return PropuestaAccionChatbot(
            tipo = tipo,
            resumenConfirmacion = resumen,
            idsProductos = idsFinales,
            nombresProductos = nombres,
            valorNuevo = valorNuevo,
            tabDestino = tab,
            loteNumero = loteNumero,
            cantidadesPorId = cantidades,
            proveedorId = proveedorId,
            minimoNuevo = minimoNuevo.coerceAtLeast(0),
            precioNuevo = precioNuevo,
            costoUnitarioBase = costoBase,
            cantidadRetener = if (cantidadRetener.isNaN() || cantidadRetener < 0.0) 0.0 else cantidadRetener,
            stockObjetivo = if (stockObjetivo.isNaN() || stockObjetivo < 0.0) -1.0 else stockObjetivo,
            cantidadSalida = if (cantidadSalida.isNaN() || cantidadSalida < 0.0) 0.0 else cantidadSalida,
            nuevoVencimiento = nuevoVencimiento,
            nuevoLoteNumero = nuevoLoteNumero,
            cantidadOperacion = if (cantidadOperacion.isNaN() || cantidadOperacion < 0.0) 0.0 else cantidadOperacion,
            tipoDetalle = tipoDetalle,
            guiaDocumento = guiaDocumento,
            reclamoId = reclamoId,
            nuevoEmpaque = nuevoEmpaque,
            nuevaUnidad = nuevaUnidad,
            proveedorRuc = proveedorRuc,
            proveedorTelefono = proveedorTelefono,
            proveedorCorreo = proveedorCorreo
        )
    }
}

    internal fun JSONObject.optStringLimpio(key: String): String {
        if (isNull(key)) return ""
        val valor = optString(key, "").trim()
        return if (valor.equals("null", ignoreCase = true)) "" else valor
    }
