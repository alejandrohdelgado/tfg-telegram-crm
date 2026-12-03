# PLAN-004: API REST de conversaciones y mensajes

- **Estado:** Implementada
- **Spec asociada:** `specs/features/004-api-rest-conversaciones/spec.md` (Aprobada)

## 1. Diseño Técnico

### Alcance de esta iteración
- Exponer la API REST mínima del panel sobre los servicios de SPEC-003.
- Controladores delgados: validan y delegan; la lógica vive en servicios.
- Solo texto. Sin SSE, sin Telegram, sin medios y sin cambios de esquema.
- Publicar el contrato antes de implementar.

### Diseño propuesto

```
web/
├── ClientController.java          GET /api/v1/clients
├── MessageController.java         GET/POST /clients/{id}/messages, PATCH /messages/{id}/read
├── HealthController.java          GET /api/v1/health
├── dto/
│   ├── ClientSummaryResponse.java
│   ├── MessageResponse.java
│   ├── CreateMessageRequest.java
│   └── HealthResponse.java
├── mapper/ConversationMapper.java
└── error/GlobalExceptionHandler.java
config/WebConfig.java              CORS por propiedad
service/HealthService.java         comprobación de base de datos
service/ClientSummary.java         proyección de dominio para la lista
```

**Contrato de los DTOs:**

```
ClientSummaryResponse:
  id: UUID
  name: string
  telegramChatId: long
  unreadCount: long
  lastMessageAt: OffsetDateTime | null

MessageResponse:
  id, clientId, sender (CLIENT|ADVISOR), content,
  deliveryStatus, readByAdvisor, readByClient,
  createdAt, sentAt, deliveredAt, readAt

CreateMessageRequest:
  content: string (obligatorio, 1..4096 tras trim)

HealthResponse:
  status: "UP" | "DOWN"
```

**Decisiones de diseño:**

1. **DTOs como `record` inmutables.** El mapper es una clase sin estado con métodos estáticos; nunca se serializa una entidad JPA.
2. **Lista de clientes sin N+1:** una sola consulta con `LEFT JOIN` y agregación en `ClientRepository`, proyectada a `ClientSummary` (`id`, `name`, `telegramChatId`, `unreadCount`, `lastMessageAt`). Orden `lastMessageAt DESC NULLS LAST`.
3. **`POST` devuelve `201`** con `Location: /api/v1/clients/{clientId}/messages` y el `MessageResponse` creado. El servicio ya recorta y valida; el controlador no duplica esa lógica.
4. **`PATCH .../read`:**
   - `ResourceNotFoundException` → `404`.
   - Mensaje `ADVISOR` → `IllegalStateException` → `409`.
   - Ya leído → devuelve la entidad sin tocar `readAt` ni el estado (idempotente).
   - Se corrige `MessageService.markReadByAdvisor` para no marcar `READ` mensajes de asesor.
5. **Errores RFC 7807** con `@RestControllerAdvice` y `ProblemDetail`:
   - `MethodArgumentNotValidException` → `400` + mapa `errors` por campo.
   - `HttpMessageNotReadableException` / `MethodArgumentTypeMismatchException` / UUID inválido → `400`.
   - `IllegalArgumentException` → `400`.
   - `ResourceNotFoundException` → `404`.
   - `DuplicateClientException` → `409`.
   - `IllegalStateException` → `409`.
   - `Exception` → `500` genérico; log interno sin contenido de mensajes.
   - `instance` = URI de la petición; sin stacktrace ni SQL.
6. **Health:** `HealthService` comprueba `DataSource.getConnection().isValid(1)`; `UP` → `200`, excepción → `503` con `status: "DOWN"`. No expone detalles del fallo. Actuator sigue en `/actuator/health`.
7. **CORS:** `WebConfig` lee `app.cors.allowed-origins` (lista separada por comas; por defecto `http://localhost:4200`); métodos `GET, POST, PATCH, OPTIONS`; cabecera `Content-Type`; sin credenciales; `maxAge` 3600.
8. **Serialización:** `OffsetDateTime` en ISO-8601 (Jackson JSR-310 ya incluido en Spring Boot).
9. **Sin cambios de esquema:** las columnas de tipos, canales y expedientes llegarán en sus specs (009, 011, 013) con migraciones aditivas.

### Estrategia de pruebas

- **TDD** en el mapper y en la regla de lectura (`ADVISOR` → `409`, idempotencia).
- `@WebMvcTest` + `@MockitoBean` por controlador: códigos, cabeceras `Location`, cuerpos y validación.
- `GlobalExceptionHandlerTest`: cada mapeo y ausencia de detalles internos.
- `HealthServiceTest`: conexión válida e inválida con `DataSource` simulado.
- Prueba de agregación contra PostgreSQL con datos conocidos (clientes con y sin mensajes, leídos y no leídos).
- Prueba de preflight CORS con origen permitido y denegado.
- `.\mvnw.cmd test` al cerrar cada tarea y al final de la spec.

### Protocolo de implementación

- Una tarea atómica por bloque.
- Bloques de ~50 líneas con diff y aprobación explícita antes de aplicar.
- TDD: test en rojo → implementación mínima → refactor.

## 2. Checklist de Tareas Atómicas

- [x] **T01 — Contrato OpenAPI:** actualizar `openapi.yaml` a 1.1.0 con los cinco endpoints, esquemas `ClientSummary`, `Message`, `CreateMessageRequest`, `HealthResponse` y respuestas `ProblemDetail` para 400/404/409/500/503. *Hecho:* el YAML valida y refleja exactamente lo que se implementará.
- [x] **T02 — DTOs y mapper:** crear los `record`, `ConversationMapper` y sus pruebas unitarias. *Hecho:* mapper probado para `CLIENT`/`ADVISOR`, fechas nulas y listas vacías.
- [x] **T03 — Errores:** `GlobalExceptionHandler` con `ProblemDetail` y pruebas de cada mapeo. *Hecho:* ningún error filtra stacktrace, SQL ni contenido.
- [x] **T04 — Health:** `HealthService`, `HealthController` y pruebas `UP`/`DOWN`. *Hecho:* `200` con base disponible y `503` simulando fallo.
- [x] **T05 — Lista de clientes:** consulta de agregación, `ClientSummary`, `GET /api/v1/clients` y pruebas. *Hecho:* `unreadCount` y `lastMessageAt` correctos, orden estable y sin N+1.
- [x] **T06 — Conversación:** `GET /api/v1/clients/{clientId}/messages` con `404` y `400`. *Hecho:* orden determinista y lista vacía cuando corresponde.
- [x] **T07 — Alta de mensaje del asesor:** `POST` con validación, `201`, `Location` y estado `PENDING`. *Hecho:* contenido recortado, límite 4096 y sin persistencia en errores.
- [x] **T08 — Marcado de lectura:** corregir `MessageService.markReadByAdvisor`, `PATCH .../read` idempotente y `409` para `ADVISOR`. *Hecho:* pruebas de los tres caminos.
- [x] **T09 — CORS y cierre:** `WebConfig`, preflight probado, contrato sincronizado y `.\mvnw.cmd test` en verde. *Hecho:* suite completa y `MEMORY.md`/`ROADMAP.md` actualizados.

## 3. Archivos Afectados

| Archivo | Acción |
|---|---|
| `specs/contracts/openapi.yaml` | Actualizar |
| `backend/pom.xml` | Añadir `spring-boot-starter-validation` |
| `backend/src/main/resources/application.properties` | Añadir CORS |
| `backend/src/main/java/.../web/ClientController.java` | Nuevo |
| `backend/src/main/java/.../web/MessageController.java` | Nuevo |
| `backend/src/main/java/.../web/HealthController.java` | Nuevo |
| `backend/src/main/java/.../web/dto/*.java` | Nuevos |
| `backend/src/main/java/.../web/mapper/ConversationMapper.java` | Nuevo |
| `backend/src/main/java/.../web/error/GlobalExceptionHandler.java` | Nuevo |
| `backend/src/main/java/.../config/WebConfig.java` | Nuevo |
| `backend/src/main/java/.../service/HealthService.java` | Nuevo |
| `backend/src/main/java/.../service/ClientSummary.java` | Nuevo |
| `backend/src/main/java/.../service/ClientService.java` | Añadir listado con resumen |
| `backend/src/main/java/.../service/MessageService.java` | Corregir `markReadByAdvisor` |
| `backend/src/main/java/.../repository/ClientRepository.java` | Consulta de agregación |
| `backend/src/test/java/.../web/*Test.java` | Nuevos |
| `backend/src/test/java/.../service/HealthServiceTest.java` | Nuevo |

## 4. Criterio de "Hecho"

1. Los cinco endpoints responden según el contrato actualizado.
2. `.\mvnw.cmd test` en verde con PostgreSQL activo.
3. Errores en `application/problem+json` sin detalles internos.
4. CORS probado con origen permitido y denegado.
5. `MEMORY.md` y `ROADMAP.md` marcan SPEC-004 como implementada.

## 5. Riesgos y Mitigaciones

| Riesgo | Mitigación |
|---|---|
| Consulta de agregación incorrecta | Prueba contra PostgreSQL con datos conocidos (con/sin mensajes, leídos/no leídos) |
| `@WebMvcTest` arrastra contexto JPA | `@WebMvcTest` + `@MockitoBean`, sin `@SpringBootTest` en slices |
| Cambiar el contrato a mitad de implementación | T01 lo congela; cualquier cambio se anota y se refleja |
| Romper pruebas de SPEC-003 al tocar `MessageService` | Mantener firmas y añadir pruebas del nuevo comportamiento |
| CORS mal configurado bloquea el frontend | Preflight automatizado + origen por propiedad |
| `lastMessageAt` nulo rompe el orden | `NULLS LAST` explícito y prueba dedicada |
