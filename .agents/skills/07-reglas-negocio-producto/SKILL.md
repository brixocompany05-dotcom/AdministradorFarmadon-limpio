---
name: 07-reglas-negocio-producto
description: Reglas de negocio y de producto que no dependen de Android: propiedad de los datos, multi-cliente, alcance aprobado, ausencia de defensas especulativas, alta y edición de productos, y límites que no deben ofrecerse en pantalla. Úsala cuando una decisión toque dinero, planes, catálogo o contexto de farmacia.
---

# Reglas de negocio y producto

## Propósito

Estas reglas no hablan de código: hablan de qué está permitido hacer en Farmadon y qué debe
consultarse al dueño (BRIXO). Se aplican a cualquier cambio, incluso a uno que parece
puramente técnico. El detalle técnico de cada punto vive en su skill; aquí vive la decisión
de negocio.

## 1. Propiedad de los datos (R7)

- Cada farmacia es dueña de sus datos operativos: ventas, inventario, stock y clientes.
- BRIXO administra la plataforma, los planes, las suscripciones y los cobros. No consulta
  datos operativos ni clientes de una farmacia por defecto.
- Un acceso excepcional para soporte existe solo con aprobación, se limita a lo necesario y
  no se convierte en una vía general de consulta.
- No se crean permisos, roles ni reglas nuevas sin aprobación expresa del dueño.

## 2. Multi-cliente (R12)

- Moneda, zona horaria, límites, condiciones, precios, alertas y formatos salen de la
  configuración de la farmacia, de la sucursal o del producto, o quedan congelados en el
  documento que representa la verdad del negocio.
- No se inventan países, monedas, impuestos ni reglas fiscales. La regla fiscal de un país
  vive en su módulo correspondiente; no se disfraza de regla universal.

## 3. Alcance aprobado (R16)

- Las restricciones de un plan aprobado se aplican a ese plan: textos, ubicación, orden,
  pantallas y límites.
- No se amplía el alcance. No se cambian reglas del servidor, permisos, planes ni otros
  módulos por iniciativa propia.
- Si un monto, un caso límite, una firma o una decisión de negocio no está definida, se
  detiene el trabajo y se consulta. No se completa por analogía.

## 4. Sin defensas especulativas (R2)

- No se agregan candados, límites de intentos ni verificaciones de intrusos para anticipar
  ataques que no forman parte del objetivo.
- Sí son obligatorios: la separación entre farmacias, la validación del contexto y las
  reglas existentes que impiden acceder a datos ajenos.
- Un problema nuevo de seguridad o de negocio se propone al dueño antes de implementarse.

## 5. Crear y editar productos (R13)

- Crear y editar aplican las mismas reglas. Si un cambio no es válido, no se ofrece como
  opción disponible.
- Los cambios descriptivos siguen editables mientras no reescriban la historia; el nombre
  comercial sigue editable.
- Los campos de identidad física se protegen mientras exista actividad.
- Toda operación que agregue, reduzca, mueva o ajuste stock o lotes marca la actividad del
  producto mediante `ActividadProductoHelper` dentro del flujo común de escritura y de forma
  atómica. Ningún flujo de inventario omite esa marca.

> **Pendiente del dueño:** la lista concreta de campos protegidos no está documentada. No se
> completa por analogía ni por costumbre de otro módulo.

## 6. Sin estados imposibles en pantalla (R16)

- Una pantalla no ofrece lo que no puede ocurrir. El límite se aplica donde nace la elección
  (selector, formulario, filtro) y se muestra como límite, no como advertencia ni como
  estado extraño.
- Correcto: el selector de mes del historial no incluye meses futuros.
- Incorrecto: ofrecer el mes futuro y avisar después de elegirlo.
- Si un límite no está definido, se pregunta al dueño. No se inventa ni se disimula.

## 7. Lista antes de terminar

- [ ] El cambio respeta la propiedad de los datos (R7) y no cruza farmacias ni sucursales.
- [ ] Moneda, formatos y límites salen de la configuración real, no de una suposición (R12).
- [ ] No se amplió el alcance ni se agregó un permiso, rol o regla nueva (R16, R2).
- [ ] Crear y editar productos se comportan igual (R13).
- [ ] Ninguna pantalla ofrece una opción que el sistema va a rechazar (R16).
- [ ] Los datos que faltan se consultaron al dueño en lugar de suponerse.
