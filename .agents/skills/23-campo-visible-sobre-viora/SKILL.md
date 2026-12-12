---
name: 23-campo-visible-sobre-viora
description: Regla obligatoria para garantizar que todo campo de texto se mantenga siempre visible arriba del teclado propio Viora (nunca teclado del sistema Android), con despeje real del contenedor, scroll automático al enfocar y descenso automático del teclado flotante si solapa lo escrito. Úsala en cualquier pantalla, panel, diálogo o campo nuevo o modificado.
---

# Campo Siempre Visible Arriba del Teclado Viora (Cero Teclado Android)

Esta skill es **obligatoria** junto con `diseno-apple-m3e-tablet` y `14-ahorro-trabajo-usuario` siempre que se cree, edite o audite cualquier pantalla, modal, hoja o componente que contenga campos de texto en Farmadon y BrixoPanel.

## 1. Regla Madre

- **Solo Viora, nunca teclado nativo de Android:** La app opera con `VioraKeyboardHost` / `ContenedorVentanaConTecladoViora` y `AplicarBloqueoTecladoVentana()`. Prohibido depender únicamente de `WindowInsets.ime` o `.imePadding()` para detectar si el teclado está abierto o despejar pantalla.
- **Todo campo enfocado debe verse completo arriba del teclado:** Al enfocar cualquier campo (toque directo, botón Siguiente, escáner o píldora de acceso rápido), la etiqueta superior, el valor digitado, el cursor y cualquier nota/error debajo deben quedar **100 % visibles encima del borde superior real de Viora**, subiendo el contenido con scroll automático o ajustando el contenedor, y bajando el dock flotante si solapa el área de escritura.

---

## 2. Estímulos y Frenos Automáticos

Si al revisar o escribir `@Composable` detectas cualquiera de estas fallas, DETENTE y corrígela de raíz:

| Señal detectada | Acción obligatoria |
| :--- | :--- |
| La pantalla detecta teclado abierto con `WindowInsets.ime.getBottom(...) > 0` solamente | **CONECTA VIORA.** Evalúa `(controller?.visible == true && tecladoVioraHabilitado) || WindowInsets.ime... > 0`. |
| Una pantalla o overlay fuera del árbol con padding (ej. pantalla completa o modal superpuesto) solo tiene `.imePadding()` | **USA `Modifier.despejarTecladoViora()`.** Aplícalo en el contenedor raíz para encoger la ventana desplazable arriba del dock Viora. |
| Un `Dialog(...)` con campos usa `AplicarBloqueoTecladoVentana()` pero no `ContenedorVentanaConTecladoViora` | **ENVUELVE CON `ContenedorVentanaConTecladoViora`.** Garantiza dock único en esa ventana, bloqueo IME y despeje inferior automático. |
| Un modal o formulario tiene altura fija sin scroll (`Column` sin `verticalScroll`) | **HAZLO DESPLAZABLE.** Añade `.verticalScroll(rememberScrollState())` y margen inferior suficiente (`48.dp`–`72.dp`) para que hasta el último campo pueda subir arriba de Viora. |
| `Modifier.visibleSobreTeclado(...)` está solo en el `BasicTextField` interior y corta la etiqueta o mensaje de error | **COLÓCALO EN EL CONTENEDOR DEL CAMPO.** Pon `.visibleSobreTeclado(altoTotalCampo)` en la `Column`/`Surface` que agrupa etiqueta + caja + nota, y `.vioraKeyboard(...)` en el editor. |
| Una tabla `LazyColumn` fuerza `animateScrollToItem(idx)` aun cuando el ítem ya está visible al enfocar una celda baja | **NO PELEES CON `BringIntoView`.** Solo usa `animateScrollToItem` si la fila está fuera de `visibleItemsInfo`; deja que `vioraKeyboard` / `visibleSobreTeclado` enfoque la celda exacta en dos pasadas (inmediata + post-animación). |
| Un campo nuevo usa `BasicTextFieldAutoAjustable` sin `.vioraKeyboard(...)` | **CONÉCTALO A VIORA.** Todo campo editable debe declarar su `.vioraKeyboard(idCampo, etiqueta, valorActual, modo, ...)` para abrir la capa correcta y participar en el cálculo automático de visibilidad. |

---

## 3. Estándar Técnico Obligatorio (Piezas Canónicas)

1. **Contenedores y pantallas completas:**
   - En pantallas de módulo o paneles superpuestos propios: aplicar `.despejarTecladoViora()` (de `VioraKeyboardHost.kt`) sobre el `Column`/`Box` principal que aloja el contenido desplazable.
   - En ventanas `Dialog`: envolver su contenido raíz con `ContenedorVentanaConTecladoViora { ... }` y permitir `.verticalScroll(...)` en la tarjeta del diálogo.
2. **Listas y formularios:**
   - Cuando el teclado Viora esté visible, ocultar barras de acción inferiores no esenciales (`Asentar`, `Guardar` si son fijas flotantes) o usar `padding(bottom)` en `contentPadding` del `LazyColumn`/`Column(verticalScroll)` para no estrangular la altura útil en tablets horizontales de `600.dp`–`800.dp`.
   - En paneles de 2 columnas con barra de búsqueda secundaria no activa, compactar o replegar elementos redundantes mientras se edita una fila para priorizar que quepa completa la fila activa y su campo enfocado.
3. **Motor único de visibilidad (`VisibilidadCampoViora.kt` + `VioraKeyboard.kt` + `TecladoApple.kt`):**
   - `Modifier.vioraKeyboard(...)` y `Modifier.visibleSobreTeclado(...)` publican las coordenadas reales del campo en ventana y ejecutan **dos pasadas** de `bringIntoView` (inmediata al enfocar/cambiar de píldora y de ajuste fino tras finalizar la animación de altura del contenedor y del dock Viora).
   - `VioraKeyboardOverlay` publica sus coordenadas base reales y, en modo flotante, aplica desplazamiento de evitación automático hacia abajo si aun tras hacer scroll queda tapando la zona del campo enfocado.

---

## 4. Gate de Verificación Pre-Entrega

Antes de cerrar cualquier cambio en pantallas con captura de texto:

- [ ] Al tocar cualquier campo (incluso el último de la lista o del panel derecho, o dentro de un modal), el teclado que abre es **Viora** (nunca teclado Android) y el contenido hace scroll automático para dejarlo arriba del teclado.
- [ ] Quedan visibles a la vez: la etiqueta del campo, el borde/valor escrito, el cursor y cualquier advertencia o nota inmediata debajo.
- [ ] En listas largas (`LazyColumn`) con Viora abierto, la fila enfocada no salta ni queda tapada abajo.
- [ ] Si Viora está en modo flotante sobre el campo, desciende lo necesario para no tapar lo que se escribe.
- [ ] Ningún archivo nuevo duplica lógicas de medición ni de animación ya resueltas en `despejarTecladoViora()` y `VisibilidadCampoViora.kt`.
