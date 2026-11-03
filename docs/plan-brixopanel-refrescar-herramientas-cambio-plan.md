# Plan: refrescar herramientas congeladas al cambiar de plan (BrixoPanel)

## 1. Bug (verificado)

Al cambiar de plan, `SuscripcionRepository` (cambio de plan, mapa `updates`
~líneas 289-295) actualiza `planId`, `planNombre`, `precioAlContratar`,
`maxSucursalesAlContratar` y `fechaFin`, pero NO `planHerramientasContratadas`.

Consecuencia: el cliente conserva las herramientas congeladas del plan ANTERIOR
y Farmadon le pinta el menú viejo (le faltan herramientas que ya paga, o ve las
que ya no paga). Misma familia que el menú vacío post-aprobación.

Evidencia:

- Alta sí congela: `SolicitudesFarmaciaRepository.kt:229`
  (`"planHerramientasContratadas" to herramientasContrato`).
- Cambio de plan no la toca: `SuscripcionRepository.kt:289-295`.
- El modelo `Plan` SÍ trae `features` (`PlanesRepository.kt:524` usa
  `planFinal.features`), y el cambio de plan ya tiene `planNue` en mano.

## 2. Arreglo (una línea + prueba)

En `SuscripcionRepository.kt`, mapa `updates` del cambio de plan (junto a
`maxSucursalesAlContratar`, ~línea 293), agregar:

```kotlin
"planHerramientasContratadas" to planNue.features,
```

Verificado: `Plan.features` es `List<String>` (`planes/modelo/Plan.kt:22`) y
`planNue` ya está en mano. El cambio de plan es el ÚNICO hueco: en todo el
panel, la única escritura de esa llave es el alta
(`SolicitudesFarmaciaRepository.kt:229`); aprobación y beneficios hacen
`update` y la conservan.

Notas:

- La renovación (aprobación de pago) NO se toca: mismo plan, lo congelado
  sigue válido por diseño.
- `diasGratisContratados` tampoco se toca: Farmadon no lo lee hoy.
- KDoc: una línea explicando que el cambio de plan re-congela herramientas.

## 3. Pruebas obligatorias (pin del contrato, espejo de Farmadon)

1. Cambio de plan: tras migrar, el contrato trae las `features` del plan
   NUEVO (no las viejas). Sin esta prueba, el bug vuelve en silencio.
2. Alta: clavar el SET EXACTO de llaves que escribe el alta en
   `suscripciones/{id}` (assert contra las ~25 llaves de
   `SolicitudesFarmaciaRepository.kt:206-245`). Si alguien renombra una llave
   acá, esta prueba grita ANTES de romper a Farmadon (incidencia grave del
   menú vacío: fue un renombre no espejado). Farmadon ya clavó su lado
   (`SuscripcionContratoMapperTest` + `PermisoSedeTest` + `IconosSidebarTest`
   + `AvisoMenuSinHerramientasTest`); con esta, el contrato queda vigilado
   desde AMBOS lados.

## 4. Cierre

Compilación limpia sin avisos nuevos + pruebas en verde + verificación viva:
cambiar de plan a un cliente y comprobar que su menú en Farmadon cambia.

## 5. Decisión BRIXO (14/10, aprobada)

Las herramientas deben actualizarse a las del plan que el cliente elija: el
congelado sigue al plan vigente, sin excepciones. Ejecutar sin más consultas.
