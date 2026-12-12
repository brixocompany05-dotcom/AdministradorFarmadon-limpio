---
name: 14-ahorro-trabajo-usuario
description: Autoridad de eficiencia operativa y cero fricción en mostrador y almacén (R33): precarga de datos confirmados mostrando origen, borradores locales automáticos, toasts efímeros de 3–4s sin «Entendido», feedback inmediato con anillo Apple, sumadores/cálculos automáticos y eliminación de clics repetitivos.
---

# 14 — Ahorro de Trabajo al Usuario y Cero Fricción (R33)

## Regla madre
El sistema trabaja para que la persona en mostrador, caja o almacén escriba menos, recuerde menos y dé menos clics. Todo dato que el sistema ya sabe de una fuente real confirmada se precarga o calcula automáticamente; nunca se le hace reescribir lo que ya escribió, ni hacer cuentas a mano, ni cerrar cartelitos innecesarios en medio de la operación.

---

## 1. Estímulos y Frenos Automáticos
Si al diseñar o programar un flujo detectas cualquiera de estas señales, DETENTE y elimina la fricción de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Un formulario vuelve a pedir proveedor, método de pago, presentación o costo que el usuario ya confirmó antes para ese contexto | **PRECARGA CON ORIGEN (R33).** Precarga el dato real confirmado indicando su origen (ej. "Último costo confirmado") y permite editarlo en 1 toque. |
| Un selector arranca pre-seleccionado en azul con una opción inventada cuando no existe historial confirmado | **DEJA EN BLANCO (04).** Precargar solo aplica a datos reales confirmados; sin historial, inicia en blanco con guía clara. |
| Un toast operativo de éxito o aviso breve ("Producto agregado", "Guardado") obliga a tocar «Entendido» para quitarlo | **AUTO-CIERRA EN 3–4s.** Los toasts operativos desaparecen solos sin bloquear controles ni pedir clic extra. |
| Al fallar la conexión o al salir accidentalmente de un formulario largo se borra todo lo que la persona escribió | **CONSERVA BORRADOR.** Protege el trabajo en curso en borrador local seguro y ofrece retomarlo sin reescribir. |
| El usuario tiene que sumar subtotales, calcular vuelto, dividir cajas en unidades o contar ítems mentalmente | **CALCULA EN VIVO.** El sistema calcula y muestra totales, diferencias y equivalencias automáticamente desde la fuente de verdad. |
| Hay un botón de guardar/cobrar sin feedback inmediato mientras espera respuesta del servidor | **FEEDBACK EN EL FRAME 1.** Bloquea el botón y muestra anillo Apple (`CargaApple`) + verbo en gerundio (Guardando…, Cobrando…, Anulando…). |
| Un flujo frecuente exige 4+ toques para una acción repetitiva (ajustar cantidad, aplicar monto exacto, escanear seguido) | **REDUCE A 1 TOQUE.** Usa botones rápidos (monto exacto, steppers −/+, foco automático en escáner, Enter para confirmar). |

---

## 2. Los 4 Pilares de Fricción Cero (R33)

### A. Precargar lo confirmado (nunca adivinar)
- **Cuándo precargar:** Existe un historial real confirmado para esa farmacia, sede, proveedor o producto (ej. última presentación comprada, último canal habitual, último costo vigente).
- **Transparencia:** Mostrar brevemente de dónde salió el valor precargado para que la persona confíe y pueda cambiarlo sin esfuerzo.
- **Estado vacío / primera vez (alineado con 04):** Si no existe historial confirmado, el selector arranca en blanco con texto guía claro; nunca se marca una opción arbitraria en azul por defecto.

### B. Proteger el trabajo escrito (Borradores locales)
- En flujos largos (recepción de mercadería, pedidos a proveedor, inventario físico, arqueo de caja), lo escrito se respalda como borrador local temporal (07).
- Si ocurre un error de internet, sesión o negocio (10 · R28), los campos escritos jamás se borran.
- El borrador nunca se confunde con verdad confirmada del servidor; solo se limpia tras confirmación real del guardado (10).

### C. Prevenir y calcular en el punto de decisión
- **Cero cuentas manuales:** Totales, vueltos, descuentos, conversión caja/blíster/unidad y stock resultante se muestran calculados en vivo antes de confirmar.
- **Prevención silenciosa (alineado con 05 y 11):** Eliminar opciones imposibles desde el selector y validar en vivo en el campo afectado antes de permitir enviar.
- **Confirmaciones solo donde duele:** Cero diálogos "¿Estás seguro?" en tareas normales; reservar confirmaciones exclusivamente para acciones destructivas o irreversibles (11).

### D. Retroalimentación inmediata y sin estorbos
- **Acción en curso:** Botón bloqueado desde el primer frame con `CargaApple` + texto en gerundio (Cobrando…, Guardando…, Recibiendo…).
- **Toast operativo efímero:** Confirmación breve visible de 3 a 4 segundos, posicionada sin tapar botones primarios, que se cierra sola o al tocar otra zona. Prohibido botón «Entendido» en toasts operativos (reservado solo a avisos de ciclo en 13).
- **Foco inteligente:** Al abrir un diálogo de búsqueda o escaneo, el foco nace listo en el campo principal y `Enter` dispara la acción natural.

---

## 3. Contraste Directo (Fricción vs. R33)
- **Mal:** Al recibir 20 productos de un proveedor, pedir seleccionar la presentación y escribir el costo desde cero cada vez, mostrar un modal con botón "Entendido" tras cada ítem y borrar la tabla entera si se cae el Wi-Fi al guardar.
- **Bien:** Al escanear cada producto, precargar su última presentación y costo confirmado con etiqueta sutil de origen, confirmar con un toast discreto de 3s que no detiene el escáner y conservar todo el borrador local si falla la conexión.

---

## 4. Fronteras entre Skills (Cero Solapamiento)
- Selectores en blanco cuando no existe historial confirmado ➔ `04-codigo-limpio-modular`.
- Bloqueo de opciones imposibles por regla de negocio ➔ `05-reglas-negocio-producto`.
- Limpieza de borrador tras confirmación real y matriz de 6 resultados ➔ `10-estado-post-mutacion`.
- Confirmación solo en acciones destructivas y errores R28 ➔ `11-prevencion-errores-guia`.
- Avisos de ciclo no invasivos con «Entendido» persistido y preferencias personales (R29) ➔ `13-cerebro-experiencia-ux`.
- Widgets táctiles (−/+, píldoras), `CargaApple` y layout horizontal ➔ `diseno-apple-m3e-tablet`.

---

## 5. Gate de Auditoría Pre-Entrega
- [ ] **Precarga honesta:** Datos con historial confirmado se precargan mostrando su origen; sin historial, los selectores inician en blanco (04).
- [ ] **Trabajo protegido:** Errores de red/negocio o interrupciones no borran lo que la persona escribió.
- [ ] **Cero cálculo manual:** Totales, vueltos, equivalencias y validaciones se calculan y muestran en vivo.
- [ ] **Feedback limpio:** Botones muestran `CargaApple` + gerundio al operar; toasts operativos se auto-cierran en 3–4s sin «Entendido».
- [ ] **Mínimos clics:** Sin pasos artificiales ni diálogos "¿Estás seguro?" en tareas cotidianas; fluido con toque, teclado y escáner.
