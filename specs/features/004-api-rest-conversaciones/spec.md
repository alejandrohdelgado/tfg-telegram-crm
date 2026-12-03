# SPEC-004: API REST de conversaciones y mensajes

- **Estado:** Implementada
- **Fecha:** 2026-11-30
- **Depende de:** SPEC-003 (persistencia PostgreSQL)
- **Habilita:** las specs posteriores de SSE, webhook y frontend

## 1. Objetivo y Contexto (Por qué)

El backend ya persiste clientes y mensajes (SPEC-003), pero no expone ninguna interfaz HTTP: el panel Angular sigue trabajando con datos sintéticos en memoria y no existe un contrato estable que SSE y el webhook puedan reutilizar.

Esta iteración publica la **API REST mínima** que necesita el panel para listar conversaciones, consultar mensajes, responder como asesor y marcar mensajes como leídos. Es también la base sobre la que SPEC-005 emitirá eventos y SPEC-006 registrará mensajes reales, por lo que sus DTOs y errores deben quedar bien definidos desde el principio.

## 2. Alcance

### Incluye (In-Scope)

- `GET /api/v1/clients`: lista de conversaciones con datos de resumen.
- `GET /api/v1/clients/{clientId}/messages`: conversación completa en orden cronológico.
- `POST /api/v1/clients/{clientId}/messages`: alta de un mensaje del asesor.
- `PATCH /api/v1/messages/{messageId}/read`: marcado de lectura por parte del asesor.
- `GET /api/v1/health`: healthcheck funcional propio (además de Actuator).
- DTOs de entrada y salida desacoplados de las entidades JPA.
- Validación de entrada en la frontera con Bean Validation.
- Errores estructurados RFC 7807 (`application/problem+json`).
- CORS configurable para el frontend Angular local.
- Actualización de `specs/contracts/openapi.yaml`.
- Pruebas de controlador con MockMvc y pruebas del mapeador.

### No Incluye (Out-of-Scope)

- SSE (`/api/v1/events`) → SPEC-005.
- Webhook de Telegram y envío real de mensajes → SPEC-006.
- Autenticación o autorización de usuarios.
- Paginación, búsqueda, filtros o historial infinito.
- Edición, borrado o adjuntos.
- Business Bots, botones inline, comandos, deep links, medios (documentos, fotos, voz), checklists, encuestas, rich messages y reacciones → Fase 2.
- Expedientes o casos internos → Fase 2.
- Varios asesores o asignación de conversaciones.
- Cambios en el esquema de base de datos.

## 3. Historias de Usuario y Flujos

### HU-01: Listar conversaciones
- **Como** asesor
- **Quiero** ver la lista de clientes con su último mensaje y sus no leídos
- **Para** priorizar a quién responder.

**Criterios de aceptación:**
- **Dado** que existen clientes con mensajes, **cuando** se llama a `GET /api/v1/clients`, **entonces** devuelve `200` con una lista de resúmenes ordenada por `lastMessageAt` descendente (los clientes sin mensajes al final).
- **Dado** un cliente con mensajes `CLIENT` sin leer, **cuando** se consulta la lista, **entonces** su `unreadCount` refleja exactamente esos mensajes.
- **Dado** que no hay clientes, **cuando** se consulta la lista, **entonces** devuelve `200` con una lista vacía.
- **Dado** un cliente sin mensajes, **cuando** se consulta la lista, **entonces** `lastMessageAt` es `null` y `unreadCount` es `0`.

### HU-02: Consultar una conversación
- **Como** asesor
- **Quiero** abrir la conversación de un cliente
- **Para** leer el historial completo en orden.

**Criterios de aceptación:**
- **Dado** un cliente existente con mensajes, **cuando** se llama a `GET /api/v1/clients/{clientId}/messages`, **entonces** devuelve `200` con los mensajes ordenados por `createdAt` ascendente y, a igualdad de fecha, por `id` ascendente.
- **Dado** un cliente existente sin mensajes, **cuando** se consulta su conversación, **entonces** devuelve `200` con una lista vacía.
- **Dado** un `clientId` inexistente, **cuando** se consulta, **entonces** devuelve `404` con un `ProblemDetail`.
- **Dado** un `clientId` con formato UUID inválido, **cuando** se consulta, **entonces** devuelve `400` con un `ProblemDetail`.

### HU-03: Responder como asesor
- **Como** asesor
- **Quiero** enviar un mensaje a la conversación seleccionada
- **Para** responder al cliente desde el panel.

**Criterios de aceptación:**
- **Dado** un cliente existente y un contenido válido, **cuando** se envía `POST /api/v1/clients/{clientId}/messages`, **entonces** devuelve `201` con el mensaje creado, cabecera `Location` y estado `PENDING`.
- **Dado** un contenido vacío o solo con espacios, **cuando** se envía, **entonces** devuelve `400` y no se persiste nada.
- **Dado** un contenido de más de 4096 caracteres, **cuando** se envía, **entonces** devuelve `400` y no se persiste nada.
- **Dado** un contenido con espacios alrededor, **cuando** se envía, **entonces** se persiste recortado.
- **Dado** un cliente inexistente, **cuando** se envía, **entonces** devuelve `404` y no se persiste nada.
- **Dado** que el envío se completa, **entonces** el mensaje aparece como `ADVISOR` en la conversación.

### HU-04: Marcar un mensaje como leído
- **Como** asesor
- **Quiero** marcar como leídos los mensajes del cliente que he abierto
- **Para** que el contador de no leídos refleje la realidad.

**Criterios de aceptación:**
- **Dado** un mensaje `CLIENT` no leído, **cuando** se llama a `PATCH /api/v1/messages/{messageId}/read`, **entonces** devuelve `200` con `readByAdvisor = true`, estado `READ` y `readAt` informado.
- **Dado** un mensaje ya leído, **cuando** se repite la llamada, **entonces** devuelve `200` sin modificar `readAt` ni el estado (idempotente).
- **Dado** un mensaje de tipo `ADVISOR`, **cuando** se intenta marcar como leído por el asesor, **entonces** devuelve `409` y no se modifica.
- **Dado** un `messageId` inexistente, **cuando** se llama, **entonces** devuelve `404`.
- **Dado** un `messageId` con formato inválido, **cuando** se llama, **entonces** devuelve `400`.

### HU-05: Healthcheck
- **Como** operador
- **Quiero** comprobar que el servicio responde
- **Para** validar el despliegue local y el túnel.

**Criterios de aceptación:**
- **Dado** el backend arrancado, **cuando** se llama a `GET /api/v1/health`, **entonces** devuelve `200` con `{"status":"UP"}`.
- **Dado** que la base de datos no está disponible, **cuando** se llama, **entonces** devuelve `503` con `{"status":"DOWN"}`.

## 4. Reglas de Negocio y Casos Borde

- `clientId` y `messageId` son UUID; un valor malformado produce `400`, no `500`.
- `content` es obligatorio, se recorta y debe quedar entre 1 y 4096 caracteres.
- El orden de la conversación es determinista: `createdAt ASC, id ASC`.
- `unreadCount` cuenta solo mensajes `CLIENT` con `readByAdvisor = false`.
- `lastMessageAt` es la fecha del último mensaje del cliente o `null`.
- `POST` crea el mensaje como `ADVISOR` con estado `PENDING`: el envío real a Telegram queda **fuera** de esta spec.
- `PATCH .../read` solo aplica a mensajes `CLIENT`; un mensaje `ADVISOR` devuelve `409`.
- El marcado de lectura es idempotente y no reescribe `readAt`.
- Los DTOs nunca exponen la entidad `Client` completa ni relaciones lazy.
- Ningún error incluye stacktrace, SQL ni detalles internos.
- CORS: solo los orígenes configurados, métodos `GET`, `POST` y `PATCH`, cabecera `Content-Type`; sin credenciales.
- Actuator sigue disponible en `/actuator/health` para diagnóstico; `/api/v1/health` es el contrato público.

## 5. Impacto en Contratos y Datos

### `specs/contracts/openapi.yaml`
- Subir `version` a `1.1.0`.
- Añadir los cinco endpoints con `operationId` estables.
- Nuevos esquemas: `ClientSummary`, `Message`, `CreateMessageRequest`, `HealthResponse`.
- Reutilizar `ProblemDetail` para `400`, `404`, `409` y `500`; el health usa `HealthResponse` también en `503`.
- Documentar CORS en la descripción del servidor local.

### `specs/contracts/database-schema.sql`
- Sin cambios: el esquema actual cubre todos los campos necesarios.

### Backend
- `pom.xml`: añadir `spring-boot-starter-validation`.
- Nuevo paquete `web/` con controladores, DTOs, mapper, manejo de errores y configuración CORS.
- `application.properties`: propiedad `app.cors.allowed-origins` con valor por defecto `http://localhost:4200`.

## 6. Estrategia de Pruebas

- **TDD en el mapeador y en las reglas de lectura** (mensaje `ADVISOR` → `409`, idempotencia).
- **`@WebMvcTest` + `@MockitoBean`** para cada controlador: códigos, cabeceras, cuerpos y validación.
- **Pruebas de `GlobalExceptionHandler`**: mapeo de excepciones a `ProblemDetail` y ausencia de detalles internos.
- **Prueba de preflight CORS** (`OPTIONS`) con origen permitido y denegado.
- **Prueba de health** con servicio simulado en estado `UP` y `DOWN`.
- **Suite completa** al cerrar la spec: `.\mvnw.cmd test`.
- No se añaden pruebas de integración nuevas contra PostgreSQL salvo las necesarias para la consulta de agregación.

## 7. Riesgos

| Riesgo | Mitigación |
|---|---|
| N+1 al calcular `unreadCount` por cliente | Consulta de agregación única en `ClientRepository` |
| Exposición accidental de entidades JPA | DTOs explícitos + mapper; pruebas de forma del JSON |
| Divergencia entre contrato y código | `openapi.yaml` se actualiza en T01 y se revisa en T09 |
| `markReadByAdvisor` actual marca `READ` mensajes `ADVISOR` | Guarda explícita + `409` + prueba |
| CORS demasiado abierto | Origen configurable por propiedad, sin `*` por defecto |
