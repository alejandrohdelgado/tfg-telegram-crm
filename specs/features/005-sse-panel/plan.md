# PLAN-005: Actualización en vivo del panel mediante SSE

- **Estado:** Implementado
- **Spec asociada:** `specs/features/005-sse-panel/spec.md` (Implementada)

## 1. Diseño Técnico

### Alcance de esta iteración

- Exponer `GET /api/v1/events` como stream SSE global.
- Enviar un `snapshot` inicial y después `message.created` / `message.read`.
- Publicar eventos solo después del commit de la transacción.
- Aislar suscriptores lentos con colas acotadas y un ejecutor por conexión.
- Mantener la conexión con latidos y reconexión automática del navegador.
- Reutilizar los DTOs y el mapper de SPEC-004; sin cambios de esquema.

### Diseño propuesto

```
service/event/
├── MessageCreatedEvent.java            evento de dominio (id del mensaje)
├── MessageReadEvent.java               evento de dominio (id del mensaje)
├── MessageEventData.java               mensaje + resumen de cliente (dominio)
├── ConversationEventPayloadService.java  carga los datos en transacción de lectura
├── ConversationEventBroadcaster.java   registro de suscriptores y difusión
├── SseSubscriber.java                  cola acotada + ejecutor por conexión
└── SubscriberExecutorFactory.java      creación/cierre del ejecutor

web/sse/
├── SseController.java                  GET /api/v1/events
├── ConversationStreamService.java      snapshot inicial y alta del suscriptor
└── ConversationEventListener.java      after-commit → payload → difusión

web/dto/MessageEventResponse.java       { message, client }
config/SseProperties.java               latido, reintento, cola y timeout
exception/SnapshotUnavailableException.java
```

**Flujo de una conexión:**

1. El controlador crea un `SseEmitter` sin timeout y fija `Cache-Control: no-cache` y `X-Accel-Buffering: no`.
2. `ConversationStreamService` registra al suscriptor **antes** de consultar el estado, para no perder cambios.
3. Mientras se construye el snapshot, los eventos que lleguen se encolan.
4. Se envía primero el `snapshot` y después se drena la cola, siempre en orden.
5. Cada suscriptor tiene su propio hilo y su propia cola; un panel lento no bloquea a los demás.
6. Al desconectar, completar o fallar, se cierra el suscriptor y se libera su ejecutor.

**Flujo de un cambio:**

1. `MessageService` guarda el mensaje o marca la lectura y publica un evento de dominio dentro de la transacción.
2. `@TransactionalEventListener(phase = AFTER_COMMIT)` recibe el evento solo si la transacción se confirma.
3. Una consulta de lectura carga el mensaje y el resumen actualizado del cliente.
4. Se construye `MessageEventResponse` y se difunde a todos los suscriptores.
5. Si el payload no se puede construir, se registra solo el tipo de excepción y no se difunde nada.

### Contrato SSE

| Evento | Cuándo | `data` |
|---|---|---|
| `snapshot` | Al abrir o reconectar | Array de `ClientSummaryResponse`, mismo orden que `GET /api/v1/clients` |
| `message.created` | Tras confirmar un mensaje `CLIENT` o `ADVISOR` | `{ "message": MessageResponse, "client": ClientSummaryResponse }` |
| `message.read` | Solo cuando un mensaje `CLIENT` pasa a leído por primera vez | `{ "message": MessageResponse, "client": ClientSummaryResponse }` |

- El `snapshot` incluye `retry: 5000`; el resto de eventos no repiten el `retry`.
- No se envía `id` de evento ni se reproduce historial; cada conexión se resuelve con un `snapshot`.
- El latido es un comentario SSE (`: keep-alive`) cada 15 s por defecto.

### Decisiones de diseño

1. **Spring MVC + `SseEmitter`.** No se añade WebFlux: el proyecto ya usa Spring MVC y el volumen del prototipo no justifica otra pila reactiva.
2. **Un stream global.** `GET /api/v1/events` emite todas las conversaciones; el filtrado por cliente se hará, si hace falta, en el frontend.
3. **Suscriptor antes del snapshot.** Se registra primero y se encolan los eventos mientras se consulta el estado. Así no se pierde ningún cambio entre la foto y la suscripción.
4. **Payloads idempotentes.** Cada evento de mensaje lleva el resumen completo del cliente. Si un cambio aparece a la vez en el snapshot y en un evento, el panel reemplaza el resumen (mismos valores) y deduplica el mensaje por `id`; no hay contadores duplicados.
5. **Después del commit.** `MessageService` publica eventos de dominio; el listener con `AFTER_COMMIT` evita difundir cambios de transacciones revertidas. La consulta del payload se hace en una transacción de lectura nueva, porque el contexto original ya se cerró.
6. **Un hilo por suscriptor.** Cada conexión tiene una cola acotada y un ejecutor de un solo hilo. Si la cola se llena, se cierra solo esa conexión; las demás siguen recibiendo.
7. **Sin persistencia de eventos.** No hay tabla, broker ni replay. La convergencia se consigue con el snapshot de cada reconexión.
8. **Latido programado.** `@Scheduled` recorre los suscriptores y envía un comentario. Si el envío falla, se cierra esa conexión. El intervalo es configurable para poder probarlo.
9. **Errores antes del stream.** Si falla la consulta del snapshot, se desregistra el suscriptor y se responde `503` con `ProblemDetail` genérico, sin detalles internos.
10. **Propiedades externalizadas.** `app.sse.heartbeat-interval-ms`, `app.sse.retry-ms`, `app.sse.queue-capacity` y `app.sse.emitter-timeout-ms`, con valores por defecto seguros.

### Estrategia de pruebas

- **TDD en la publicación de eventos:** crear un mensaje de cliente o de asesor publica un evento; marcar leído publica uno; repetir la lectura no publica otro.
- **TDD en el listener after-commit:** una transacción confirmada difunde; una revertida no difunde.
- **Pruebas del suscriptor y del broadcaster:** snapshot primero, orden de eventos, varios suscriptores, cierre de uno lento y liberación del ejecutor.
- **Prueba del endpoint y del snapshot:** cabeceras SSE, contenido inicial y `503` cuando la consulta falla.
- **Prueba de latido:** se invoca el método programado con un intervalo corto y se comprueba que llega el comentario sin generar evento.
- **Prueba de integración real:** servidor en puerto aleatorio y cliente HTTP del JDK leyendo el stream; snapshot, `POST`, `PATCH`, lectura idempotente y dos pestañas.
- **Suite completa** al cerrar cada tarea y al final: `.\mvnw.cmd test` con PostgreSQL activo.
- No se añaden dependencias de test nuevas; el cliente HTTP del JDK cubre la lectura del stream.

### Protocolo de implementación

- Una tarea atómica por bloque, con tests en rojo antes de la implementación.
- Bloques de ~50 líneas con diff y aprobación explícita.
- Al cerrar cada tarea: suite completa en verde y actualización de este checklist.

## 2. Checklist de Tareas Atómicas

- [x] **T01 — Contrato OpenAPI 1.2.0:** añadir `GET /api/v1/events`, la respuesta `text/event-stream`, los esquemas `MessageEvent` y `SnapshotEvent`, la respuesta `503` y la nota de ausencia de replay. *Hecho:* YAML validado a 1.2.0 con cinco paths y los tres eventos documentados.
- [x] **T02 — Eventos de dominio:** crear `MessageCreatedEvent` y `MessageReadEvent`; publicarlos desde `MessageService` en alta (cliente y asesor) y solo en la lectura que cambia estado. *Hecho:* pruebas con `@RecordApplicationEvents`; sin evento en `409`, `404` ni lectura idempotente.
- [x] **T03 — Payload y resumen:** añadir `findClientSummaryById` a `ClientRepository`, `MessageEventData`, `ConversationEventPayloadService` y `MessageEventResponse`. *Hecho:* el payload contiene el mensaje y el resumen correcto, también para clientes sin mensajes.
- [x] **T04 — Suscriptor con cola acotada:** implementar `SseSubscriber`, la fábrica de ejecutores y el drenaje seguro (snapshot primero, sin pérdida de eventos, cierre al llenar la cola). *Hecho:* pruebas con emisor de prueba y ejecutor manual.
- [x] **T05 — Broadcaster:** implementar `ConversationEventBroadcaster` con registro, `start`, `broadcast`, `unregister` y limpieza de suscriptores. *Hecho:* dos suscriptores reciben lo mismo; uno lento no bloquea al otro; cerrar uno no afecta al resto.
- [x] **T06 — Endpoint y snapshot:** crear `SseController`, `ConversationStreamService`, cabeceras SSE y `SnapshotUnavailableException` con `503`. *Hecho:* el primer evento es `snapshot`; un fallo de base de datos responde `503` sin detalles internos.
- [x] **T07 — Listener after-commit:** crear `ConversationEventListener` que cargue el payload y difunda después del commit. *Hecho:* commit difunde; rollback no; lectura idempotente difunde una sola vez; error de payload solo se registra.
- [x] **T08 — Latido y ciclo de vida:** añadir `@EnableScheduling`, latido configurable y callbacks de finalización, timeout y error. *Hecho:* el latido no genera evento y la desconexión libera recursos.
- [x] **T09 — Integración SSE real:** servidor en puerto aleatorio y cliente HTTP del JDK; snapshot, alta de mensaje, lectura, lectura repetida y dos pestañas. *Hecho:* el stream devuelve los eventos esperados y no emite `message.read` en la segunda lectura.
- [x] **T10 — Cierre:** revisar contrato, ejecutar la suite completa, actualizar `MEMORY.md`, `ROADMAP.md` y marcar la spec como implementada. *Hecho:* `.\mvnw.cmd test` en verde y documentos sincronizados.

## 3. Archivos Afectados

| Archivo | Acción |
|---|---|
| `specs/contracts/openapi.yaml` | Actualizar a 1.2.0 |
| `backend/src/main/java/.../service/MessageService.java` | Publicar eventos de dominio |
| `backend/src/main/java/.../repository/ClientRepository.java` | Añadir `findClientSummaryById` |
| `backend/src/main/java/.../service/event/*.java` | Nuevos |
| `backend/src/main/java/.../web/sse/*.java` | Nuevos |
| `backend/src/main/java/.../web/dto/MessageEventResponse.java` | Nuevo |
| `backend/src/main/java/.../config/SseProperties.java` | Nuevo |
| `backend/src/main/java/.../exception/SnapshotUnavailableException.java` | Nuevo |
| `backend/src/main/java/.../web/error/GlobalExceptionHandler.java` | Añadir `503` |
| `backend/src/main/java/.../BackendApplication.java` | Añadir `@EnableScheduling` y propiedades |
| `backend/src/main/resources/application.properties` | Añadir propiedades SSE |
| `backend/src/test/java/.../service/event/*.java` | Nuevos |
| `backend/src/test/java/.../web/sse/*.java` | Nuevos |
| `backend/src/test/java/.../repository/ClientRepositoryTest.java` | Ampliar |
| `specs/features/005-sse-panel/plan.md` | Este archivo |

## 4. Criterio de "Hecho"

1. `GET /api/v1/events` abre un stream `text/event-stream` y envía `snapshot` como primer evento.
2. `message.created` se emite para mensajes de cliente y de asesor; `message.read` solo en la primera lectura.
3. Un rollback o un error de validación no difunde eventos.
4. Un suscriptor lento se cierra sin afectar a los demás y se libera su ejecutor.
5. El latido mantiene la conexión y la reconexión se resuelve con un nuevo `snapshot`.
6. Un fallo al construir el snapshot responde `503` con `ProblemDetail` sin detalles internos.
7. `.\mvnw.cmd test` en verde con PostgreSQL activo.
8. `openapi.yaml` en 1.2.0, `MEMORY.md` y `ROADMAP.md` actualizados.

## 5. Riesgos y Mitigaciones

| Riesgo | Mitigación |
|---|---|
| Pérdida de cambios entre el snapshot y la suscripción | Registrar antes de consultar, encolar durante la consulta y drenar después del snapshot |
| Duplicado de un mensaje entre snapshot y evento | Resumen completo idempotente y deduplicación del mensaje por `id` en el panel |
| Un panel lento bloquea a los demás | Cola acotada y ejecutor de un hilo por suscriptor; cierre del que se llena |
| Evento difundido antes del commit | `@TransactionalEventListener(AFTER_COMMIT)` y prueba con rollback |
| Contexto de persistencia cerrado al mapear | Consulta de payload en una transacción de lectura nueva |
| Fuga de hilos o emisores | Cierre en `onCompletion`, `onTimeout` y `onError`; apagado del ejecutor |
| Latido o proxy con buffering | `Cache-Control: no-cache`, `X-Accel-Buffering: no` y comentario periódico |
| Deriva entre REST y SSE | Reutilizar `MessageResponse`, `ClientSummaryResponse` y `ConversationMapper` |
| Varias instancias no comparten suscriptores | Fuera de alcance: una sola instancia en el MVP |
