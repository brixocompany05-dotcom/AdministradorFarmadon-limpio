# Módulo de Suscripción — Farmadon

Este módulo gobierna el ciclo de vida comercial, cálculo de vigencia, bloqueo de operación, reporte de pagos y avisos flotantes de Farmadon, respetando **Clean Architecture Modular**, **R5** (tres capas) y **R5.1** (un solo camino de escritura).

---

## Estructura de Submódulos

```
suscripcion/
├── nucleo/              # Cálculo en JVM, se prueba sin Firebase ni Android (ver nota 1)
│   ├── CalculadorSuscripcion.kt
│   ├── CalculadorCompensacionPausa.kt
│   └── ValidadorEstadoBloqueo.kt
│
├── vigencia/            # Guardián de la operación (Lectura de suscripciones y bloqueo de pantallas)
│   ├── modelo/SuscripcionModelos.kt
│   ├── datos/SuscripcionRepository.kt
│   ├── logica/SuscripcionViewModel.kt
│   └── ui/PantallasBloqueoSuscripcion.kt
│
├── reportepago/         # Reporte y subsanación de vouchers de pago a BRIXO
│   ├── modelo/
│   │   ├── SolicitudPago.kt
│   │   └── BrixoCanalesPagoInfo.kt
│   ├── datos/
│   │   ├── ComprobanteStorageDataSource.kt
│   │   └── SolicitudPagoRepository.kt
│   ├── logica/
│   │   ├── ValidadorReportePago.kt
│   │   ├── ReportarPagoManager.kt
│   │   └── ReportarPagoViewModel.kt
│   └── ui/
│       ├── ReportarPagoDialog.kt
│       └── componentes/ (7 componentes desacoplados)
│
└── alertas/             # Banners flotantes y avisos preventivos de vigencia / pagos
    ├── datos/
    │   ├── AlertaSuscripcionModelos.kt
    │   └── AlertaSuscripcionRepository.kt   # Cartero: solo trae Firebase y guarda acuses
    ├── logica/
    │   ├── AlertaSuscripcionViewModel.kt
    │   └── SelectorAlertas.kt               # Supervisor puro: decide qué alerta y en qué orden
    └── ui/
        └── AlertaFlotanteBanner.kt
```

---

## Reglas de Dependencia y Aislamiento

1. **`nucleo/` (El Motor de Cálculo)**
   - Es lógica de negocio en JVM estándar: fechas, estados (`activa`, `por_vencer`, `vencida`), pausas, compensaciones y ventanas de pago. Se prueba sin conectarse a Firebase ni usar Android.
   - `CalculadorCompensacionPausa` y `ValidadorEstadoBloqueo` no dependen de nada externo.
   - Excepción única y verificable: `CalculadorSuscripcion` reconoce el tipo `Timestamp` de Firebase y toma la zona horaria comercial compartida (`CalculadorSuscripcion.kt:3-4`, uso en `:136`). Por eso arrastra esas dos dependencias y no es 100% puro.
   - Pendiente del dueño (BRIXO): mover ese reconocimiento de `Timestamp` y de la zona horaria a la capa de datos para que el motor quede 100% puro, tal como lo describía la versión anterior de este manual.
   - Todos los demás submódulos pueden consumir `nucleo/`.

2. **`vigencia/` (El Guardián)**
   - Consume `nucleo/`.
   - Único receptor de `farmacias/{id}/suscripciones` y del estado comercial inyectado desde sesión.
   - Decide si la app se bloquea o permite operar.
   - No depende de `reportepago/` ni de `alertas/`.

3. **`reportepago/` (El Gestor de Vouchers)**
   - Consume `nucleo/` (para ventanas de pago y fechas).
   - Gestiona `solicitudes_pago`, canales de pago bancarios de BRIXO (`observarCanalesPagoBrixo`), resumen del plan y Storage de comprobantes.
   - Es 100% autónomo: no depende de `vigencia/`, no depende de `alertas/`, y **no depende de `configuracion/plan`**.
   - La pantalla de configuración de plan (`configuracion/plan`) consume a `reportepago/`, manteniendo una dirección de dependencia unidireccional estricta sin ciclos.

4. **`alertas/` (Los Avisos Flotantes)**
   - Consume `nucleo/` (para evaluar ventanas preventivas de 7 días).
   - Gestiona acuses de lectura por usuario (`notificaciones_leidas/{uid}`).
   - No depende de `vigencia/` ni de `reportepago/`.
   - Responsabilidades separadas (R5): `datos/AlertaSuscripcionRepository` es el **cartero**
     (solo trae Firebase y guarda los "ya lo vi"); `logica/SelectorAlertas` es el **supervisor
     puro** (decide QUÉ alerta toca, EN QUÉ orden y con QUÉ texto, sin Firebase ni Android);
     `ui/AlertaFlotanteBanner` solo dibuja.

---

## ⭐ REGLA MÁS IMPORTANTE — Experiencia de la persona (no negociable)

El aviso de "por vencer" **NO es una alarma ni una obligación: es un recordatorio amable.**
Está pensado para que la persona se sienta **informada y tranquila**, nunca presionada.

Lo que significa en la práctica:

- **Lo ve cualquiera**, no solo el dueño: el personal de caja también debe estar al tanto.
- **Informa, no regaña.** Dice "tu plan vence el día X, coordina tu renovación". No dice
  "¡paga ya!", no usa colores de peligro ni palabras que asusten.
- **No persigue.** Aparece **una sola vez** en el mes. Cuando la persona toca **"Entendido"**,
  queda marcado como visto de ESE mes y desaparece. No vuelve a aparecer hasta el **próximo**
  ciclo de suscripción (el aviso lleva la fecha de vencimiento en su identidad, así que al
  renovar la fecha cambia y recién entonces avisa de nuevo).
- **Nunca "otra vez esto".** Si la persona ya lo vio y entendió, no se le repite. Agobiar con
  el mismo aviso es el peor resultado posible y está prohibido por esta regla.
- **No bloquea ni estorba.** Es un mensaje que se va con un toque; no interrumpe la venta ni
  tapa lo que la persona está haciendo.

Cualquier cambio futuro a este aviso debe respetar esta experiencia. Si un cambio hace que la
persona se sienta presionada, incómoda o cansada, el cambio está mal, aunque "funcione".

5. **Cero Dependencias Circulares y Cero Puentes Legados**
   - Ningún submódulo se referencia entre sí de forma lateral ni circular.
   - Todo cruce o coordinación (ej: abrir diálogo de reporte de pago al tocar un banner) se realiza a través de la capa de orquestación en `navegacion/ui/ContenedorAplicacion.kt`.
   - Se eliminaron todos los archivos puente y redirecciones temporales: la estructura es directa y definitiva.
