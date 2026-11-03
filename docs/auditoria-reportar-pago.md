# Auditoría — Reportar un pago a BRIXO

> Documento de hallazgos. Escrito a partir del código verificado el 10/11/2026.
> Cada afirmación cita el archivo y la línea de donde sale. Si el código cambia,
> este documento deja de ser verdad y debe revisarse.
>
> **Alcance:** el camino de "reportar/subsanar un pago" desde que la persona toca
> "ENVIAR CONSTANCIA A BRIXO" hasta lo que queda escrito en la base que BrixoPanel lee.
>
> **Estado:** auditoría de lectura de código. No se ejecutó la app ni se compiló.
> El comportamiento real de BrixoPanel (si rechaza duplicados, si exige ciertos campos,
> cómo trata un pago sin comprobante) **vive en otro repo y no está verificado aquí**.

---

## Resumen para decidir

| # | Problema | Impacto hacia BRIXO | Dónde se corrige |
|---|----------|---------------------|------------------|
| 1 | Pago "en revisión" sin foto, sin forma de corregir | Alto — pago fantasma | Farmadon (listo para trabajar) |
| 2 | Doble cobro por mismo número de operación entre sesiones paralelas | Alto si BRIXO no lo frena | Requiere coordinar con BRIXO |
| 3 | Sin cerrojo de aislamiento entre farmacias en las reglas | Alto — datos ajenos en silencio | Firestore rules + coordinar con BRIXO |
| 4 | Faltan RUC y plan en el pago que viaja | Medio — trabajo manual de BRIXO | Farmadon (simple) |
| 5 | Autor del reporte inventado ("Administrador") | Bajo — trazabilidad sucia | Farmadon (simple) |
| 6 | Monto reportado = precio del plan, no lo que se pagó | Medio si no cuadra | Decisión de negocio (consultar a BRIXO) |

Los tres que de verdad pueden generar un error o algo negativo del lado de BRIXO son
el **1, el 2 y el 3**. El 1 se corrige por completo dentro de Farmadon. El 2 y el 3
tocan la frontera con BrixoPanel y conviene decidirlos con BRIXO antes de tocar código.

---

## PROBLEMA 1 — Un pago queda "en revisión" sin el comprobante y la persona no puede corregirlo

**Mecanismo auditado:** `SolicitudPagoRepository.kt:113-219` (`reportarNuevoPago`),
`ValidadorReportePago.kt:61-67`, `ReportarPagoDialog.kt:111-124`,
`ReportarPagoAccionesInferior.kt:27-41`.

**Qué pasa:** el pago se crea **primero** (transacción en `:199-208`, con
`comprobanteUrl = ""` en `:169`) y la foto se sube **después**, fuera de la transacción
(`:211-218`). Si la subida de la foto falla por red o por Storage, el registro del pago
ya existe en estado `PENDIENTE` y sin imagen.

**Por qué queda trabado:** mientras el estado sea `PENDIENTE`, el validador bloquea
cualquier reenvío (`ValidadorReportePago.kt:61-63`) y la pantalla muestra la vista
"en revisión" con un único botón "ENTENDIDO" que solo cierra el cuadro
(`ReportarPagoAccionesInferior.kt:27-41`). No hay campo para volver a adjuntar la foto.
El reintento solo funciona si la persona **no cierra el cuadro** (mismo `intentoId`, la
transacción no duplica y re-sube la foto). Si cierra y vuelve, el estado quedó atascado
hasta que BRIXO lo observe.

**Solución propuesta (regla definida por BRIXO):** la foto es **opcional**. Si NO hay foto,
el pago se crea igual. Pero **si hay foto, se sube PRIMERO** y recién después se crea el
pago, ya con su comprobante dentro. Así, si la subida falla, aborta sin dejar ningún pago a
medias que BRIXO tendría que revisar sin comprobante. Es el mismo orden que ya usa el camino
de subsanar (`:227-274`), que sí es correcto.

**Cómo se comprueba:** forzar un corte de red justo después de la transacción y verificar
que NO queda un documento `PENDIENTE` con `comprobanteUrl` vacío.

---

## PROBLEMA 2 — Otro envío mientras hay un comprobante en proceso (regla definida por BRIXO)

**Mecanismo auditado:** `SolicitudPagoRepository.kt:199-200` (candado por `intentoId`),
`ValidadorReportePago.kt:73-77` (comparación contra el último pago),
`ReportarPagoViewModel.kt:104` (`intentoId` por apertura de cuadro).

**Regla de negocio (definida por BRIXO, ya no pendiente):** mientras exista un comprobante
**en proceso** (Pendiente, Subsanada u Observada), ninguna otra cuenta ni otro dispositivo
puede enviar otro pago, **aunque el número de operación sea distinto**. Solo cuando BRIXO lo
**aprueba** o lo **rechaza** se libera el envío (para corregir un rechazo y renovar al mes
siguiente).

**Qué pasa hoy:** el candado de la app compara solo contra el **último** pago y únicamente
bloquea si ese estaba **aprobado** y con el **mismo** número de operación. Dos dispositivos
de la misma farmacia reportando a la vez (con números distintos) generan **dos documentos**
en BRIXO. El candado real no existe hoy.

**Solución propuesta:** colocar el candado **en el servidor, dentro de la misma transacción
que crea el pago**: al crear, volver a consultar si ya existe un comprobante en proceso para
ese negocio y, si lo hay, **abortar**. Así gana un solo envío aunque dos dispositivos actúen
a la vez. Se resuelve dentro de Farmadon (no depende de BrixoPanel). Pendiente de
implementar (bloque posterior al Problema 1).

---

## PROBLEMA 3 — Sin cerrojo de aislamiento entre farmacias en las reglas (R1)

**Mecanismo auditado:** `firestore.rules:23-25`
(`match /compartido/ecosistema/solicitudes_pago/{doc} { allow read, write: if request.auth != null; }`).

**Qué pasa:** los pagos de todos los negocios comparten una sola colección y se distinguen
solo por el campo `clienteId`. La regla permite leer y escribir a **cualquier usuario con
sesión**, sin comprobar que el pago pertenezca a su negocio. La app filtra por `clienteId`
al leer, pero el servidor no lo impone: una cuenta manipulada podría leer o escribir pagos
de otra farmacia. Rompe la regla de oro de aislamiento (R1).

**Solución propuesta:** endurecer la regla para que cada usuario solo lea y escriba pagos
cuyo `clienteId` coincida con el de su sesión. Requiere definir de dónde saca el servidor
la identidad del negocio en esa ruta compartida con BrixoPanel, y coordinarlo con BrixoPanel
para no cortarle el acceso legítimo. **Decisión pendiente con BRIXO antes de tocar código.**

---

## PROBLEMA 4 — Al pago le faltan datos de identidad (RUC, plan)

**Mecanismo auditado:** `SolicitudPagoRepository.kt:163-181` (mapa que se escribe) vs
`SolicitudPago.kt:42-44` (campos que el modelo define: `ruc`, `planId`, `planNombre`).

**Qué pasa:** el mapa que se escribe al crear el pago no incluye `ruc`, `planId` ni
`planNombre`. No es un dato corrupto: es un dato que **no llega**. BRIXO tendría que
resolverlos por `clienteId` o ver campos vacíos en su bandeja.

**Solución propuesta:** agregar esos tres campos al escribir el pago, tomándolos de la
ficha del negocio que ya se lee en el mismo camino. Simple, dentro de Farmadon.

---

## PROBLEMA 5 — El autor del reporte puede aparecer inventado ("Administrador")

**Mecanismo auditado:** `SolicitudPagoRepository.kt:172`
(`reportadoPorNombre = SessionManager.nombreUsuario.ifBlank { "Administrador" }`).

**Qué pasa:** si no hay nombre en sesión, se escribe el texto fijo "Administrador" como
autor del reporte. Es un dato de relleno (viola R11). BRIXO no sabe realmente quién reportó.

**Solución propuesta:** no inventar el nombre. Si no se conoce, dejar el campo vacío o usar
el correo real de la sesión, que sí es un dato verdadero y único. Simple, dentro de Farmadon.

---

## PROBLEMA 6 — El monto reportado es el precio del plan, no lo que la persona pagó

**Mecanismo auditado:** `ReportarPagoViewModel.kt:79-82, 253`
(`monto = state.precioCalculado`).

**Qué pasa:** el monto que viaja a BRIXO es el precio del plan guardado en la ficha de
suscripción, no el número que figura en el comprobante ni uno que la persona escriba. Si no
coinciden, BRIXO ve un pago que no cuadra con la captura.

**Solución propuesta:** es una **decisión de negocio**. Consultar a BRIXO si el monto debe
ser el del plan o el que la persona pagó. Si es el segundo, hace falta un campo donde la
persona lo escriba. **Pendiente de decisión, no es un bug.**

---

## Observaciones de limpieza (no son fallas hacia BRIXO)

- **Mensaje de error muerto:** la app contempla el texto "El monto del voucher no es válido"
  (`ReportarPagoViewModel.kt:343-344`), pero nada en el código lo genera. Rama muerta;
  conviene borrarla (R6).
- **Asimetría de caminos:** "reportar" guarda el pago antes y sube la foto después;
  "subsanar" sube la foto antes y guarda todo junto. La solución del Problema 1 los deja
  iguales (ambos correctos).
