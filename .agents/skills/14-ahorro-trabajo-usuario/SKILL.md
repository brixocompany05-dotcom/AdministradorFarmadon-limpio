---
name: 14-ahorro-trabajo-usuario
description: Regla obligatoria de ahorro real de trabajo (R33) en cualquier pantalla, flujo o capa (BD, UI, UX): predecir lo que la persona necesita, prevenir errores y doble trabajo, no confundir visualmente y eliminar tareas tediosas o fastidiosas en tablet de 11" sin perder control ni seguridad.
---

# 14 — Ahorro real de trabajo: predecir, prevenir, no confundir y cero doble trabajo (R33)

## Principio rector
Ahorrar trabajo no es solo precargar campos: es **predecir** lo siguiente, **prevenir** errores antes de que pasen, **no confundir** lo que la persona ve y **eliminar todo paso tedioso, repetitivo o doble** en cualquier pantalla.
Todo dato recordado sale de una operación real confirmada y muestra su origen; todo estimado lleva «≈» y nunca se asienta sin confirmación humana.

---

## 1. Predecir (Base de Datos y Memoria)
El sistema recuerda lo confirmado para no preguntar dos veces.

- **Una sola fuente de verdad (R25):** La memoria se lee y escribe en el mismo campo canónico; nunca se duplica a mano entre pantallas.
- **Clave compuesta estricta (R1):** Indexar por `negocio_id + sede_id + proveedor_id + producto_id + presentacion_id`. Prohibido usar un "último valor global".
- **Dato del negocio vs. preferencia personal (R29):** Costos, proveedores y presentaciones son compartidos por sede; orden, filtros o atajos son preferencia de cada persona.
- **Refresco al abrir (R8/F2):** Leer la memoria al abrir la pantalla (sin escuchas eternas). Si el servidor tiene un dato más reciente, usar ese.
- **Caducidad (TTL):** Si el dato confirmado tiene más de **90 días**, precargarlo con aviso visible de antigüedad (`últ. hace 4 meses — verificar`).
- **Concurrencia y escritura:** La memoria solo se guarda al **confirmar** la operación real, en la misma transacción. Si dos personas confirman a la vez, gana el último `confirmed_at` del servidor. Si el valor cambió, mostrar la diferencia brevemente.
- **Fallo de red al cargar:** Nunca bloquear ni inventar; dejar vacío con aviso discreto `Sin conexión para cargar historial`.
- **Qué SÍ se recuerda:** Último costo real de factura, última presentación usada, proveedor/cliente/sede/método de pago/moneda previos, datos de catálogo, responsable de sesión, fecha actual y secuencias del servidor.
- **Qué NO se recuerda ni inventa:** Datos no confirmados, documentos anulados/eliminados, datos de otra sede/proveedor, ni deducciones matemáticas (ej. blíster × 10) presentadas como costo real.

---

## 2. Prevenir (Evitar errores, pérdidas y doble trabajo)
El sistema se adelanta al fallo para que la persona no tenga que repetir nada.

- **Borrador local automático:** Todo formulario largo, pedido o recepción guarda borrador local automáticamente al editar, para no perder trabajo por cierre de app o corte de red. **Un borrador nunca cuenta como dato confirmado.**
- **Validar en el momento, no al final:** Avisar de un error (stock insuficiente, RUC inválido, fecha vencida, costo faltante) justo en el campo donde ocurre, no después de llenar toda la pantalla y presionar «Guardar».
- **Prevenir duplicados:** Si se escanea o agrega un producto que ya está en la lista, **sumar `+1` a la fila existente** en vez de crear una fila repetida.
- **Cálculos automáticos en vivo:** Subtotales, totales, IGV, vuelto, diferencias de recepción y unidades totales se calculan solos en tiempo real. La persona nunca saca calculadora.
- **Bloqueo de doble envío:** Al tocar una acción que tarda, el botón se deshabilita al instante con el anillo Apple y texto en gerundio (`Guardando…`, `Cobrando…`, `Enviando…`) para evitar cobros o pedidos duplicados.

---

## 3. No confundir (UI limpia y legible en tablet 11")
Si la pantalla confunde o repite controles, hace pensar de más y genera errores.

### Los 4 estados obligatorios de un campo
1. **Vacío (primera vez):** Sin historial. Campo limpio con placeholder claro; nunca un `0` o dato inventado.
2. **Recordado:** Precargado con valor real + etiqueta discreta de origen (`F001-4444 · 09/11/2026`). Sin símbolo `≈`.
3. **Estimado:** Solo pista visual con prefijo `≈` y estilo secundario. El campo real queda vacío y obligatorio antes de confirmar.
4. **Editado manualmente:** Si la persona toca o escribe, su valor manda siempre; ninguna recarga puede sobrescribirlo.

### Reglas de claridad, cero duplicación y umbrales exactos
- **Cero duplicación visual:** Prohibido repetir la misma acción en la misma tarjeta, fila o vista. Si un control (como un stepper de cantidad) ya integra una acción rápida (`Todo`), está terminantemente prohibido colocar otro botón equivalente al lado (`Todo (X)`).
- **Una sola acción en el lugar más ergonómico:** Cada acción debe existir una única vez, ubicada donde el dedo o el puntero ya están trabajando, de forma limpia y predecible.
- **Sin ruido visual:** Mostrar solo lo necesario para la decisión actual; lo secundario aparece solo cuando aplica (revelación progresiva).
- **Buscador solo si hace falta:** Mostrar buscador únicamente cuando la lista tiene **más de 7 elementos** o ya hay texto escrito. Si cabe a la vista (≤ 7), sin buscador.
- **Avisos informativos (toasts):** Desaparecen solos en **3 a 4 segundos** o al tocar otra zona. Prohibido botón «Entendido» para avisos que solo informan.
- **Siguiente paso obvio:** La acción principal siempre visible y fija en el mismo lugar; la persona nunca tiene que adivinar dónde continuar.
- **Áreas táctiles cómodas:** Botones, `− / +` y limpiar (`×`) con área mínima cómoda para dedo y mouse (≥ 48 dp), sin controles pegados ni amontonados.

---

## 4. Quitar lo tedioso y fastidioso (UX de mínima fricción)
Eliminar clics, teclas, navegación y diálogos que no aportan valor.

- **Edición en el lugar (inline):** Corregir cantidad, precio, lote o presentación se hace en la misma fila y pantalla. No abrir modales innecesarios ni mandar a otra pantalla para algo simple.
- **Sumadores y píldoras rápidas:** Usar `− / +` para cantidades frecuentes (**1 a 20**), permitiendo tocar el número para escribir directo si es mayor. Ofrecer píldoras directas (`Todo`, `Mitad`, `Aplicar a todos`) cuando una acción se repite en varias filas.
- **Borrar o reemplazar en 1 toque:** Todo campo con contenido ofrece `×` o selecciona todo el texto al tocarlo, para reemplazar sin borrar letra por letra.
- **Flujo continuo de teclado y escáner:**
  - Enfocar el campo correcto automáticamente al abrir.
  - Abrir el teclado adecuado (`numeric`/`decimal` en precios y cantidades).
  - `Enter` confirma o salta al siguiente campo sin cerrar y reabrir el teclado.
- **Deshacer en vez de preguntar:** Si la acción es reversible (quitar fila de un borrador, sumar unidad), ejecutar directo y ofrecer **Deshacer** por 4 segundos. No interrumpir con «¿Estás seguro?».

---

## 5. Límites de seguridad (qué NUNCA se ahorra)
- **Confirmación obligatoria** solo en acciones destructivas o irreversibles (anular comprobante, borrar definitivo, revertir dinero, descartar trabajo escrito).
- **Validaciones de dinero, stock y vencimiento:** Se mantienen siempre aunque cuesten un toque.
- **Errores críticos** (sesión, permisos, saldo, conflicto de stock): No se cierran solos; explican la causa y esperan decisión.
- **Operaciones fiscales, de caja o inventario ya asentadas:** Nunca se deshacen con un gesto casual; siguen su flujo canónico (R5.1, R25).

---

## 6. Ejemplos concretos de farmacia

### 1. Recepción de mercadería
- **Bien:** Al recepcionar una caja ya comprada al mismo proveedor, «Costo real S/» llega precargado con su origen (`F001-4444 · 09/11/2026`). Si llegó otra presentación, se cambia en la misma fila; al ser nueva, el costo queda vacío con pista `≈ S/ 45.00` y se exige confirmar el costo real. La cantidad se completa con `Todo (N)` o `− / +`.
- **Mal:** Multiplicar el costo del blíster × 10 y mostrarlo como costo real, mandar a crear otro pedido para cambiar la presentación o pedir escribir «12» tecla por tecla.

### 2. Punto de venta (POS)
- **Bien:** Escanear un producto que ya está en el carrito suma `+1` a la misma fila. El foco queda listo para el siguiente escaneo, las cantidades se ajustan con `− / +` y «Cobrar» muestra el anillo Apple (`Cobrando…`) sin diálogo de «¿Estás seguro?».
- **Mal:** Duplicar la fila en cada escaneo, pedir confirmación antes de cobrar o dejar el botón estático sin mostrar que está procesando.

### 3. Pedidos a proveedor (Reposición)
- **Bien:** Al tocar `+ Pedir` en un producto que ya tiene `1 por recibir`, suma directo al borrador local autoguardado, precarga la última presentación comprada y muestra un toast de 3 segundos con **Deshacer**.
- **Mal:** Abrir un diálogo «Este producto ya está en camino» en cada toque o perder el pedido si cae el Wi-Fi.

### 4. Lotes y vencimientos
- **Bien:** Al ingresar un lote nuevo, lote y vencimiento quedan vacíos (nunca se copian de una compra vieja), se abre directo el teclado numérico/fecha y `Enter` salta al siguiente campo sin cerrar el teclado. Si está en borrador, se corrige en la misma fila.
- **Mal:** Autocompletar el vencimiento con el de la factura anterior o permitir asentar sin validar la fecha.

---

## 7. Cierre obligatorio en cada entrega
Toda entrega que toque una pantalla, campo o flujo declara brevemente en **«Mejoras UX Aplicadas»**:
1. **Qué se predijo o previno** (dato recordado + origen, borrador, validación temprana).
2. **Ahorro medible** (clics, teclas, cálculos o pantallas eliminadas: antes vs. después).
3. **Comportamiento en borde** (sin historial, sin red o corrección manual).

### Comodidades para mouse Bluetooth en tablet
- **Sin gestos exclusivos de dedo:** Toda acción por deslizamiento (*swipe* para borrar o editar) debe tener también un botón visible o que aparezca al pasar el cursor (*hover*), para nunca obligar a soltar el mouse y tocar la pantalla.
- **Hover claro:** Resaltar suavemente filas, botones y campos editables al pasar el puntero para confirmar el objetivo antes de hacer clic.
- **Copiar y pegar limpio:** Permitir copiar datos frecuentes (RUC, código de barras, número de factura) en un clic o con `Ctrl+C` / `Ctrl+V`, limpiando automáticamente espacios sobrantes al pegar.
- **Clic derecho útil:** En filas de listas o tablas, el clic derecho abre un menú corto con las acciones directas de esa fila (Copiar, Editar, Quitar del borrador) sin navegar a otra pantalla.
- **Doble clic directo:** Doble clic en un texto numérico selecciona todo el valor para reemplazarlo al instante; doble clic en una fila editable activa la edición en el lugar.
- **Rueda del mouse segura:** La rueda desplaza siempre el contenedor donde está el cursor, pero **nunca** cambia por accidente precios o cantidades al pasar sobre un campo numérico.
