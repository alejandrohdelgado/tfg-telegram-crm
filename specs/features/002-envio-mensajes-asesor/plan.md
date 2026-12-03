# PLAN-002: Envío local de mensajes del asesor

- **Estado:** En curso
- **Spec asociada:** `specs/features/002-envio-mensajes-asesor/spec.md`

## 1. Diseño Técnico

### Alcance de esta iteración
- Construir únicamente el flujo de composición y envío local en Angular.
- Reutilizar conversaciones y datos sintéticos existentes.
- No conectar backend, Telegram, webhook, SSE ni persistencia real.
- No cambiar `specs/contracts/openapi.yaml` ni `specs/contracts/database-schema.sql`.

### Diseño propuesto
- Añadir una operación al estado/almacén local para agregar un mensaje del asesor a la conversación seleccionada.
- Mantener las reglas de actualización del estado en funciones de dominio testeables; el componente se encarga de capturar el texto y coordinar la vista.
- Incorporar un campo multilínea y un botón «Enviar» debajo del historial. El botón permanece deshabilitado cuando el texto no contiene caracteres distintos de espacios.
- Enviar con `Enter`; interceptar `Shift+Enter` para conservar el comportamiento de nueva línea del campo.
- Tras enviar texto válido, añadirlo al estado local con remitente `advisor`, limpiar el campo y desplazar el historial al final.
- Mantener la conversación seleccionada y el estado de mensajes no leídos sin cambios al enviar.
- Añadir estilos para que el compositor encaje con el panel existente y se adapte a pantallas estrechas.

### Estrategia de pruebas
- Aplicar TDD a la lógica de estado para añadir mensajes y rechazar texto vacío.
- Probar el servicio de estado y las interacciones del componente (botón, teclado, limpieza del campo y ausencia del compositor sin selección).
- Verificar el auto-scroll tras un envío y las etiquetas accesibles del compositor.
- Ejecutar la suite Angular al completar cada tarea y build y suite completa al final.

### Protocolo didáctico de implementación
- Ejecutar una tarea atómica cada vez.
- Dividir los cambios manuales en bloques de alrededor de 50 líneas.
- Antes de cada bloque, explicar su objetivo y funcionamiento, mostrar el diff y esperar aprobación explícita.
- Aplicar TDD a la lógica: test primero (Red), cambio mínimo (Green) y refactorización en un bloque separado.

## 2. Checklist de Tareas Atómicas

- [x] **T01 — Lógica de envío local:** escribir primero pruebas para añadir mensajes del asesor a la conversación seleccionada, validar contenido vacío y preservar el estado de no leído; implementar la lógica mínima.
- [x] **T02 — Operación del almacén:** exponer el envío local desde `ConversationStore`, generar un identificador único y cubrir el comportamiento con pruebas unitarias.
- [x] **T03 — Compositor de mensajes:** añadir el campo multilínea y el botón «Enviar» bajo el historial; enviar desde el botón, validar texto vacío y limpiar el campo tras el envío.
- [x] **T04 — Atajos y accesibilidad:** enviar con `Enter`, conservar nuevas líneas con `Shift+Enter`, ocultar el compositor sin conversación seleccionada y probar nombres accesibles y estados del botón.
- [x] **T05 — Auto-scroll y adaptación visual:** desplazar el historial hasta el último mensaje tras enviar y ajustar el compositor a pantallas estrechas; cubrir el comportamiento relevante con pruebas.
- [x] **T06 — Verificación final:** ejecutar build y suite completa, corregir regresiones y actualizar este checklist con el resultado.
