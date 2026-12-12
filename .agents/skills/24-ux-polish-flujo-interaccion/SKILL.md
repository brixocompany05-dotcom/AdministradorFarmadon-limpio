---
name: 24-ux-polish-flujo-interaccion
description: Regla integral de UI, UX Polish, Diseño Adaptativo, Arquitectura de Información, Microinteracciones y UI State/UDF en Farmadon y BrixoPanel: Design System/Tokens unificados, layouts 2-columnas/estrechos simétricos, separación de flujos, Focus Traversal (Siguiente/Listo), Viewport/Insets sin doble imePadding, Affordances (× y botones siempre visibles), BackHandler jerárquico sobre Viora, Motion suave y estado honesto UDF.
---

# UI · UX Polish, Diseño de Producto y Ergonomía de Interfaz

Esta skill gobierna la **ingeniería completa de UI y UX** en Jetpack Compose junto con `07-ssot-derived-state-udf`, `10-estado-post-mutacion`, `14-ahorro-trabajo-usuario` (R33), `22-diseno-moderno-2026`, `23-campo-visible-sobre-viora` y `diseno-apple-m3e-tablet` (R31 · R32 · R34).

---

## 1. Pilares Fundamentales (Product Design & UI Architecture)

1. **Design System & Design Tokens (Sistema y Tokens de Diseño)**
   - Toda pantalla reutiliza piezas y tokens únicos (`EstiloApple`, `TokensFarmadon`, `FDColors`, `BotonPastilla`, `CampoEtiquetaApple`, `CampoInsetApple`, `FDTextField`, `ExecutiveInput`) para que Sedes, Ventas, CRM, Facturación, Inventario y Compras se sientan como una sola aplicación moderna y no parches aislados.
   - Prohibido crear campos, diálogos o botones ad-hoc (`AlertDialog` viejo, cajas cuadradas) cuando ya existe un componente canónico en el sistema.

2. **Responsive / Adaptive Layout (Diseño Adaptativo)**
   - En tablet horizontal (`>= 820.dp`), repartir en vistas de 2 paneles maestro-detalle simétricos; en pantallas estrechas, apilar en 1 columna limpia.
   - **Paridad total de callbacks y Viora:** Cualquier ajuste de foco, cierre de teclado (`abrirSelectorMapa`), botón `×` o scroll debe conectarse idénticamente tanto en la rama `isWide` como en la estrecha.
   - **Alivio de altura (`R32`):** En tablets horizontales de `600–800.dp` de alto, ocultar suavemente barras de acción fijas inferiores mientras Viora está abierto si compiten con el formulario, dejando `padding(bottom = 16–24.dp)` al final del área desplazable.

3. **Information Architecture & User Flows (Arquitectura de Información y Flujos)**
   - Separar en submódulos o vistas dedicadas las capacidades opcionales, configuraciones secundarias o dominios con reglas propias (ej. *Cuentas por cobrar / Fiado* separado de *CRM*, *Configurar puntos* fuera de la lista operativa de clientes).
   - Un flujo operativo debe entenderse en segundos sin leer instrucciones: las configuraciones ocasionales nunca deben robar foco ni mezclarse con las tareas frecuentes del mostrador.

4. **Microinteractions & Motion (Microinteracciones y Animación)**
   - Usar transiciones fluidas (`AnimatedVisibility` con `fadeIn`/`expandVertically` y `fadeOut`/`shrinkVertically`) al mostrar avisos, alternar paneles o ocultar pies de acciones mientras Viora está visible.
   - Todo control táctil usa feedback claro (`toqueApple`, cambios suaves de borde/foco y respuesta háptica cuando aplique), y los avisos informativos/toasts operan sin bloquear la pantalla ni interrumpir el trabajo.

5. **UI State / UDF — Unidirectional Data Flow (Estado Honesto del Sistema)**
   - La interfaz refleja en todo momento la verdad real del sistema (`cargando`, `vacío`, `sin cambios pendientes`, `error real` de campo o servidor, `guardando` con bloqueo inmediato `< 50 ms` y spinner en `BotonPastilla`).
   - Prohibido inventar copias locales divergentes de negocio o esconder estados reales detrás de mensajes genéricos (`07-ssot-derived-state-udf`, `10-estado-post-mutacion`).

---

## 2. Estímulos y Frenos Automáticos (UX Polish)

Si al crear o revisar cualquier pantalla, formulario, chat o diálogo detectas cualquiera de estas fallas, **detente y corrígela de raíz**:

| Disciplina | Señal detectada | Acción obligatoria |
| :--- | :--- | :--- |
| **Affordances & Validation Feedback** | Un botón principal (`Siguiente`, `Crear`, `Guardar`) desaparece con `if (valido)` cuando falta un dato | **MANTÉN EL BOTÓN VISIBLE.** Déjalo deshabilitado (`habilitado = false`) conectado al mismo `Validador` real de guardado, acompañado de un aviso breve y sereno de qué falta (sin gritar en rojo si el formulario aún está en blanco). |
| **Affordances & Validation Feedback** | La UI valida solo `isNotBlank()` mientras el `Validador` exige longitud mínima, dígitos o duplicados | **ÚNICA FUENTE DE VALIDACIÓN.** Llama al mismo método (`validarPaso` / `validarFormulario`) para habilitar el botón y para confirmar el envío. |
| **Affordances & Input Hygiene** | Un campo editable de búsqueda, monto, teléfono o texto corto obliga a borrar carácter por carácter | **AGREGA LIMPIEZA EN 1 TOQUE (`×`).** Habilita `mostrarLimpiar = true` / `onClear` (cuando no compita con ojo de contraseña o acción final) y filtra caracteres inválidos sin romper el cursor. |
| **Focus Management / Traversal** | Un formulario tiene 2 o más campos sin `FocusRequester`, `alSiguiente` ni `alListo` | **ENCADENA TODO EL RECORRIDO.** Conecta `Campo 1 → Siguiente → … → Listo` tanto en Viora (`alSiguiente`, `alListo`, `cerrarAlListo`) como en teclado físico (`ImeAction`, `KeyboardActions`). |
| **Focus Management / Traversal** | En modo edición un campo pasa a `readOnly = true` (ej. correo fijo) y el campo anterior sigue con `ImeAction.Next` | **REASIGNA EL CIERRE.** Cuando el siguiente campo no sea editable, el último campo editable toma `ImeAction.Done` y `alListo` para cerrar Viora limpiamente. |
| **Focus Management** | Al cambiar de registro seleccionado, avanzar de paso o abrir un diálogo secundario, el teclado previo sigue abierto | **SUELTA EL TECLADO ANTERIOR.** Cierra Viora (`cerrar()`) y limpia foco (`clearFocus(force = true)`) en la transición para no heredar foco del expediente anterior. |
| **Back Navigation Handling** | Un `BackHandler` sale de la pantalla, cambia de pestaña o cierra un diálogo estando Viora abierto | **PRIORIZA BAJAR EL TECLADO.** Intercepta primero `controllerViora?.visible == true` para cerrar Viora y limpiar foco, salvo bloqueo estricto de guardado/transmisión en curso. Garantiza también fallback global en `ContenedorAplicacion`. |
| **Keyboard / Viewport & Insets** | Aparece `.imePadding()` junto a `.despejarTecladoViora()` o dentro de `ContenedorVentanaConTecladoViora` | **CERO DOBLE RELLENO.** Retira `.imePadding()` y cualquier padding manual por `reservaAlturaDp` en contenedores que ya despejan con Viora; tampoco uses `.imePadding()` en sidebars ni teclados propios. |
| **Keyboard / Viewport & Chat Scroll** | Un chat o asistente queda a mitad de historial al abrir Viora o al enviar/recibir un mensaje | **DESPLAZA AL ÚLTIMO MENSAJE.** Lleva el scroll al final al abrir el teclado y tras enviar/recibir, manteniendo la respuesta y el campo de texto visibles encima de Viora. |
| **Non-blocking Context Panels** | Un panel contextual lateral (ej. asistente) usa `Dialog` con velo bloqueando clics en sidebar o área contigua | **NO BLOQUEES EL ENTORNO.** Usa panel superpuesto no bloqueante fuera de su tarjeta cuando el usuario deba interactuar en 1 toque con el menú o la lista vecina. |

---

## 3. Reglas Finas de Interacción y No Duplicación

1. **Coherencia de `Listo` en Viora:** En buscadores, filtros o capturas rápidas de un solo dato donde confirmar es inequívoco (ej. cantidad válida en carrito o línea de pago mixto válida), `alListo` puede confirmar la acción y cerrar Viora; si el dato es inválido, muestra el error o deja el foco sin fallar en silencio.
2. **Una sola lógica compartida:** Si un botón en pantalla (`+ Añadir`, `Siguiente`) y `alListo` de Viora ejecutan la misma acción, extraer una sola función local y compartirla.
3. **Cero atajos que salten seguridad:** Las ayudas de foco, limpieza (`×`) y `Listo` jamás omiten validaciones de negocio, límites de stock, saldos ni bloqueos de concurrencia.

---

## 4. Gate de Verificación Pre-Entrega

Antes de dar por cerrada cualquier pantalla, flujo o mejora UI/UX:

- [ ] **Design System & Adaptive Layout:** Usa exclusivamente componentes/tokens canónicos y mantiene simetría en layout ancho (`isWide`) y estrecho (`!isWide`).
- [ ] **Information Architecture:** Cada vista tiene un propósito claro sin mezclar submódulos ni configuraciones secundarias en listas operativas.
- [ ] **UI State / UDF & Affordances:** Botones principales siempre visibles (deshabilitados con aviso claro si falta algo), conectados al `Validador` real, y mostrando estados honestos de carga, sin cambios, error y bloqueo.
- [ ] **Focus Traversal & Clean (`×`):** Recorrido completo **Siguiente → … → Listo** en creación y edición, con `×` para limpiar en 1 toque en campos clave.
- [ ] **Keyboard, Viewport & Back Handling:** Cero `.imePadding()` redundante, scroll al último mensaje en chats, paneles contextuales no bloqueantes y botón **Atrás** cerrando Viora primero.
- [ ] **Microinteractions & Motion:** Transiciones suaves al mostrar/ocultar pies o avisos, sin saltos bruscos ni cierres bloqueantes para notificaciones breves.
