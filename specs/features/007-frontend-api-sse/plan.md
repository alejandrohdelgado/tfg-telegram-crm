# PLAN-007: Panel Angular conectado a API y SSE

- **Estado:** Implementado
- **Spec asociada:** `specs/features/007-frontend-api-sse/spec.md` (Aprobada)
- **Depende de:** SPEC-004, SPEC-005 y SPEC-006

## 1. Diseño Técnico

### Alcance de esta iteración

- Sustituir `MOCK_CONVERSATIONS` por datos reales de la API REST.
- Recibir cambios en vivo por SSE con una única conexión por pestaña.
- Enviar respuestas, marcar leídos y reintentar envíos fallidos.
- Rediseñar la interfaz con jerarquía clara, diseño adaptable y estados
  completos.
- Sin cambios en backend, contratos ni base de datos.

### Arquitectura propuesta

```text
frontend/src/app/
├── conversation.ts                 modelos del panel (cliente, mensaje, estado)
├── conversation-state.ts           reducers puros del estado
├── conversation-store.ts           store con señales y casos de uso
├── api/
│   ├── panel-api.service.ts        HttpClient contra /api/v1
│   ├── api.config.ts               API_BASE_URL inyectable
│   └── api-error.ts                normalización de errores
├── realtime/
│   ├── panel-events.service.ts     EventSource + reconexión + cierre
│   ├── event-source.factory.ts     fábrica inyectable para tests
│   └── event-payloads.ts           tipos de snapshot/message/read/delivery
├── app.ts / app.html / app.css      vista, estados y acciones
├── app.config.ts                   provideHttpClient()
└── styles.css                      tokens visuales globales
```

### Modelo de datos

```text
ClientSummaryResponse:
  id: string; name: string; telegramChatId: number;
  unreadCount: number; lastMessageAt: string | null

MessageResponse:
  id, clientId, sender (CLIENT|ADVISOR), content,
  deliveryStatus (PENDING|SENT|DELIVERED|FAILED|READ),
  readByAdvisor, readByClient, createdAt, sentAt, deliveredAt, readAt

PanelClient:
  id, name, unreadCount, lastMessageAt

PanelMessage:
  id, clientId, text, sender ('client'|'advisor'),
  deliveryStatus, readByAdvisor, createdAt
```

Se mapea en el límite (T01); los componentes no conocen los DTOs del backend.

### Flujo de datos

1. Al arrancar: `GET /api/v1/clients` → lista.
2. Al seleccionar: `GET /api/v1/clients/{id}/messages` → conversación.
3. Tras cargar: `PATCH /api/v1/messages/{id}/read` por cada `CLIENT` no leído.
4. El `EventSource` de `/api/v1/events` aplica `snapshot`, `message.created`,
   `message.read` y `message.delivery_changed`.
5. Al enviar: `POST`; la respuesta `201` y el SSE del mismo `id` se deduplican.
6. Al reintentar: `POST /api/v1/messages/{id}/retry`.
7. Un error guarda la operación fallida para el botón “Reintentar”.

### Decisiones de diseño

1. **Signals + reducers puros.** Se mantiene el patrón actual: estado inmutable
   en `conversation-state.ts` y store delgado en `conversation-store.ts`.
2. **HttpClient de Angular.** Se añade `provideHttpClient()`; no se usan mocks
   en la ruta de producción.
3. **URL base inyectable.** Token `API_BASE_URL` con valor por defecto
   `http://localhost:8080`; los tests lo sustituyen.
4. **EventSource encapsulado.** Un servicio crea y cierra el `EventSource`; una
   fábrica inyectable permite sustituirlo en Vitest (jsdom no implementa SSE).
5. **Una conexión por pestaña.** El servicio expone un observable de eventos y
   se cierra en `ngOnDestroy`.
6. **Snapshot autoritativo.** Reemplaza la lista; los eventos puntuales
   actualizan un cliente o mensaje concreto.
7. **Deduplicación por `id`.** Una función pura evita duplicados entre REST y
   SSE.
8. **Contadores del servidor.** `unreadCount` viene en cada resumen; el panel no
   los recalcula por su cuenta.
9. **Lectura al abrir.** Solo mensajes `CLIENT` con `readByAdvisor = false`;
   errores no bloquean la conversación.
10. **Envío no optimista.** Se espera al `201`; si falla, se conserva el
    borrador.
11. **Errores normalizados.** `ApiError` con mensaje controlado del
    `ProblemDetail` y código HTTP; nunca se muestra el token.
12. **Rediseño con tokens CSS.** Variables para color, espaciado, tipografía y
    radios; sin librería de UI nueva salvo que el primer bloque lo justifique.
13. **Diseño adaptable.** Dos columnas en escritorio; lista o conversación con
    botón “volver” en móvil.

### Contrato Frontend ↔ Backend

| Acción | Endpoint | Uso |
|---|---|---|
| Lista | `GET /api/v1/clients` | Carga inicial y tras error |
| Conversación | `GET /api/v1/clients/{id}/messages` | Al seleccionar |
| Responder | `POST /api/v1/clients/{id}/messages` | Envío del asesor |
| Leer | `PATCH /api/v1/messages/{id}/read` | Al abrir conversación |
| Reintentar | `POST /api/v1/messages/{id}/retry` | Mensaje `FAILED` |
| En vivo | `GET /api/v1/events` | SSE: snapshot y cambios |

### Estrategia de pruebas

- Reducers: snapshot, creado, leído, entrega, deduplicación y no leídos.
- `PanelApiService` con `HttpTestingController`: url, método, cuerpo y errores.
- `PanelEventsService` con `EventSource` falso: cada evento, reconexión y cierre.
- Store con API/SSE simulados: carga, selección, lectura, envío, fallo y
  reintento.
- Componente: estados de carga, vacío, error, conversación y acción reintentar.
- Accesibilidad básica: `aria-label`, foco y botones con nombre accesible.
- `fnm exec --using=24.15.0 npm.cmd test -- --watch=false`.
- `fnm exec --using=24.15.0 npm.cmd run build`.

### Protocolo de implementación

- Una tarea atómica por bloque, con tests primero.
- Bloques de ~50 líneas con diff y aprobación explícita.
- Al cerrar cada tarea: suite de frontend en verde.

## 2. Checklist de Tareas Atómicas

- [x] **T01 — Modelos y mapeo:** actualizar `conversation.ts` y crear funciones de mapeo API → panel con tests. *Hecho:* DTOs de API, modelos del panel y mapeadores probados (remitente, estado de entrega y fecha nula); 26 tests de frontend en verde.
- [x] **T02 — Cliente HTTP:** crear `PanelApiService`, `API_BASE_URL` y normalización de errores; probar los cinco endpoints y sus errores. *Hecho:* siete pruebas con `HttpTestingController` (URL, método, cuerpo y errores) y 33 tests de frontend en verde.
- [x] **T03 — Reducers del estado:** snapshot, mensaje creado, leído, cambio de entrega, deduplicación y no leídos con tests. *Hecho:* ocho pruebas de reducers puros (snapshot, deduplicación, orden, filtrado por conversación y contadores del servidor) y 41 tests de frontend en verde.
- [x] **T04 — Store de casos de uso:** carga inicial, selección, lectura al abrir, envío y reintento; probar errores y borrador conservado. *Hecho:* store nuevo en `panel-store.ts` con ocho pruebas de integración HTTP (carga, error, lectura selectiva, envío, fallo y reintento); el borrador se conserva en el componente de T07; 49 tests de frontend en verde.
- [x] **T05 — Servicio SSE:** `EventSource` inyectable, parseo de los cuatro eventos, reconexión y cierre; tests con doble. *Hecho:* siete pruebas con `EventSource` falso (conexión única, snapshot, mensaje, entrega, payload inválido, error sin cierre y desconexión); 56 tests de frontend en verde.
- [x] **T06 — Integración store/SSE:** conectar eventos al estado y probar snapshot, duplicado, leído y entrega. *Hecho:* `connectEvents`/`disconnectEvents` conectan el stream al store; cinco pruebas nuevas (snapshot, duplicado, lectura, entrega y cierre) y 61 tests de frontend en verde.
- [x] **T07 — Rediseño visual:** layout, tokens CSS, adaptabilidad y estados de carga/vacío/error con pruebas de componente. *Hecho:* dirección editorial clara con tokens semánticos (marca, estados y tipografía), dos paneles adaptables, estados de carga/vacío/error, pruebas de componente y build sin avisos; 59 tests de frontend en verde.
- [x] **T08 — Accesibilidad y pulido:** foco visible, etiquetas, contraste y acción reintentar para `FAILED`; pruebas básicas. *Hecho:* nombres accesibles para cliente con no leídos y botón de reintento, estados de carga anunciados, foco visible por tokens y build sin avisos; 62 tests de frontend en verde. El contraste AA queda para revisión visual.
- [x] **T09 — Cierre:** retirar mocks de producción, actualizar `MEMORY.md` y `ROADMAP.md`, ejecutar suite y build completos. *Hecho:* eliminados store y mocks antiguos, documentación sincronizada, 47 tests y build en verde.

## 3. Archivos Afectados

| Archivo | Acción |
|---|---|
| `frontend/src/app/conversation.ts` | Actualizar modelos del panel |
| `frontend/src/app/conversation-state.ts` | Reducers nuevos |
| `frontend/src/app/conversation-store.ts` | Conectar API/SSE y casos de uso |
| `frontend/src/app/mock-conversations.ts` | Retirar de producción |
| `frontend/src/app/api/panel-api.service.ts` | Nuevo |
| `frontend/src/app/api/api.config.ts` | Nuevo |
| `frontend/src/app/api/api-error.ts` | Nuevo |
| `frontend/src/app/realtime/panel-events.service.ts` | Nuevo |
| `frontend/src/app/realtime/event-source.factory.ts` | Nuevo |
| `frontend/src/app/realtime/event-payloads.ts` | Nuevo |
| `frontend/src/app/app.config.ts` | Añadir `provideHttpClient()` |
| `frontend/src/app/app.ts` / `app.html` / `app.css` | Rediseño y acciones |
| `frontend/src/styles.css` | Tokens visuales |
| `frontend/src/app/**/*.spec.ts` | Pruebas nuevas o ampliadas |

## 4. Criterio de "Hecho"

1. El panel lista y abre conversaciones reales del backend.
2. Un evento SSE actualiza la vista sin recargar y sin duplicar mensajes.
3. El asesor envía, marca leído y reintenta desde el panel.
4. Los estados de carga, vacío y error son visibles y recuperables.
5. La interfaz funciona en escritorio y en pantalla estrecha, con foco visible.
6. No quedan mocks en la ruta de datos de producción.
7. `npm.cmd test -- --watch=false` y `npm.cmd run build` en verde.
8. `MEMORY.md` y `ROADMAP.md` actualizados al cerrar.

## 5. Riesgos y Mitigaciones

| Riesgo | Mitigación |
|---|---|
| `EventSource` no existe en jsdom | Fábrica inyectable con doble en tests |
| Duplicados REST + SSE | Deduplicación por `id` en reducer probado |
| Varias conexiones SSE | Servicio único por pestaña, cierre en destrucción |
| Contadores desincronizados | Usar el resumen del servidor en cada evento |
| Marcar leídos en exceso | Solo `CLIENT` no leídos y operación idempotente |
| CORS bloquea las llamadas | Origen `http://localhost:4200` ya permitido |
| Rediseño sin criterio | Tokens, estados probados y revisión visual |
| Errores silenciosos | `ApiError` visible con acción de reintento |
| Romper tests existentes | Mantener reducers y adaptar los tests con diffs aprobados |
