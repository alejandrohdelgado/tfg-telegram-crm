# PLAN-001: Navegación entre conversaciones y mensajes no leídos

- **Estado:** Aprobado
- **Spec asociada:** `specs/features/001-panel-conversaciones-no-leidas/spec.md`

## 1. Diseño Técnico

### Alcance de esta iteración
- Construir únicamente la interfaz Angular de esta spec.
- Usar clientes, conversaciones y mensajes sintéticos, con eventos entrantes simulados.
- No conectar backend, Telegram, webhook, SSE ni persistencia real.
- No cambiar `specs/contracts/openapi.yaml` ni `specs/contracts/database-schema.sql`.

### Diseño propuesto
- Una vista de panel con cabecera, botón hamburguesa, lista de clientes y conversación activa.
- La selección del cliente determina el historial mostrado.
- Un servicio de estado del frontend mantiene cliente activo, conversaciones, mensajes y estado de lectura; el indicador global se deriva de si existe alguna conversación no leída.
- Un evento simulado añade un mensaje a la conversación correspondiente. Si no está activa, queda como no leída; si está activa, se añade al historial sin marcarla como no leída.
- Los indicadores usan punto rojo y una etiqueta accesible; el color no será la única señal.
- La simulación se expondrá mediante pruebas y una acción temporal de desarrollo si hace falta para la demostración; no será una función de producto.
- El proyecto usará el runner de pruebas generado por la versión de Angular CLI elegida; la decisión concreta se confirma al inicializar el workspace.

### Estrategia de pruebas
- Aplicar TDD a la lógica de selección, entrada de mensajes y lectura/no lectura.
- Probar la apertura/cierre del menú, cambio de cliente, historial visible, indicadores globales y por cliente, y mensajes recibidos en conversaciones activas e inactivas.
- Ejecutar la suite Angular al completar cada tarea y la suite completa al final.

### Protocolo didáctico de implementación
- Ejecutar una tarea atómica cada vez.
- Dividir los cambios manuales en bloques de alrededor de 50 líneas.
- Antes de cada bloque, explicar su objetivo y funcionamiento, mostrar el diff y esperar aprobación explícita.
- Aplicar TDD a la lógica: test primero (Red), cambio mínimo (Green) y refactorización en un bloque separado.
- Antes de generar el workspace Angular, presentar el comando y los archivos que creará; esperar aprobación porque el scaffold puede superar 50 líneas.

## 2. Checklist de Tareas Atómicas

- [x] **T01 — Inicializar Angular:** crear el workspace mínimo y confirmar que build y runner de pruebas funcionan.
- [x] **T02 — Estado y datos sintéticos:** definir clientes/conversaciones de prueba y estado de selección y lectura; escribir primero tests unitarios.
- [x] **T03 — Cabecera y menú:** mostrar/ocultar la lista de clientes y el indicador global; añadir tests de interacción y accesibilidad.
- [x] **T04 — Cambio de conversación:** seleccionar un cliente y mostrar su historial sintético; verificar que la selección actualiza la vista.
- [x] **T05 — Indicadores no leídos:** mostrar puntos global y por cliente; al seleccionar un chat, limpiarlo sin afectar otros chats; cubrir con tests.
- [x] **T06 — Mensajes entrantes simulados:** añadir un mensaje a una conversación activa o inactiva y verificar los estados definidos en la spec.
