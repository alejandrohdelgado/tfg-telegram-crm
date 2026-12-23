# PLAN-011: Medios

- **Estado:** Implementado
- **Spec asociada:** `specs/features/011-medios/spec.md` (Aprobada)
- **Depende de:** SPEC-004, SPEC-006, SPEC-007 y la política de SPEC-009

## 1. Diseño Técnico

### Alcance de esta iteración

- Recibir documentos, fotos y voz por webhook en bot y Business.
- Descargarlos de Telegram con límite de 20 MB y guardarlos en disco local.
- Mostrarlos y descargarlos desde el panel con el MIME controlado.
- Subir y enviar medios desde el panel hasta 50 MB.
- Deduplicar, sanear nombres y reutilizar estados y reintentos de entrega.
- Sin vídeo, álbumes, transcripción, IA, nube ni antivirus.

### Arquitectura propuesta

```text
domain/
├── MediaFile.java                  metadatos y ruta relativa
├── MediaKind.java                  PHOTO | DOCUMENT | AUDIO
└── Message.java                    + relación con MediaFile

config/MediaProperties.java         raíz, 20 MB, 50 MB, MIME permitidos

service/media/
├── MediaStorageService.java        guardar temporal, mover, resolver, borrar
├── MediaDownloadService.java       getFile + descarga + hash + dedupe
├── MediaIngestionService.java      mensaje entrante + MediaFile + ack
├── MediaSendService.java           multipart del panel + Bot API
└── MediaContentService.java        descarga/visor desde el panel

telegram/TelegramBotApiClient.java   getFile, sendDocument, sendPhoto, sendVoice
telegram/TelegramFile.java           file_id, file_unique_id, size, file_path
repository/MediaFileRepository.java
web/media/MediaController.java       POST /clients/{id}/media, GET /media/{id}
db/migration/V5__media_files.sql
```

### Modelo de datos

`media_files`:

- `id UUID PK`
- `message_id UUID UNIQUE NOT NULL` → `messages(id)` `ON DELETE CASCADE`
- `client_id UUID NOT NULL` → `clients(id)` `ON DELETE CASCADE`
- `telegram_file_id VARCHAR(255)`
- `file_unique_id VARCHAR(255)`
- `file_name VARCHAR(255) NOT NULL` (saneado)
- `mime_type VARCHAR(128) NOT NULL`
- `size_bytes BIGINT NOT NULL CHECK (> 0)`
- `storage_path VARCHAR(512) UNIQUE NOT NULL` (relativa a la raíz)
- `sha256 CHAR(64)`
- `created_at TIMESTAMPTZ`

Índices:

- único parcial `(client_id, file_unique_id)` cuando no es nulo;
- índice `(client_id, created_at DESC)`;
- índice por `sha256`.

`Message` añade `@OneToOne(mappedBy = "message", fetch = LAZY)` a `MediaFile`.
La conversación carga los medios con `left join fetch` para evitar N+1.

### Almacenamiento

- Raíz configurable `app.media.root` (por defecto `media/`, fuera de git).
- Estructura `yyyy/MM/dd/<uuid>.<ext>`; nunca se usa el nombre del cliente.
- Se escribe en `<root>/tmp`, se calcula tamaño y SHA-256 en streaming y se
  mueve con `Files.move(..., ATOMIC_MOVE)` al completar.
- Si falla, se borra el temporal.
- La descarga resuelve la ruta relativa contra la raíz, la normaliza y verifica
  que sigue dentro de ella.

### Flujo entrante

1. El webhook recibe `document`, `photo` o `voice` (bot o Business).
2. Idempotencia por `update_id` (ya existente).
3. Se elige el mayor `PhotoSize` o el objeto del documento/voz.
4. Se valida MIME permitido y `file_size` ≤ 20 MB antes de descargar.
5. Si supera el límite: aviso fijo al cliente, `markProcessed(REJECTED)`.
6. `getFile` devuelve `file_path`; se descarga el contenido.
7. Se calcula SHA-256 y se comprueba duplicado por `file_unique_id` o hash.
8. Si es nuevo: se guarda el archivo, se crea el mensaje del cliente y su
   `MediaFile`, y se emite `message.created`.
9. Si es duplicado: no se guarda otro archivo ni otro mensaje.
10. Se confirma al cliente que el archivo se ha recibido.

### Flujo saliente del panel

1. `POST /api/v1/clients/{id}/media` multipart con archivo y caption opcional.
2. Validar tamaño ≤ 50 MB y MIME permitido.
3. En Business, aplicar `BusinessReplyPolicy` (`canReply` + 24 h).
4. Guardar el archivo y crear el mensaje `ADVISOR` en estado `PENDING`.
5. Tras el commit, enviar con `sendPhoto`, `sendVoice` o `sendDocument` según
   MIME, incluyendo `business_connection_id` si aplica.
6. Éxito → `SENT`; fallo → ciclo de reintentos; agotado → `FAILED`.
7. El reintento vuelve a leer el archivo desde `storage_path`; si falta, `FAILED`.

### Bot API

- `getFile(file_id)` → `TelegramFileResponse` con `file_path` y `file_size`.
- Descarga desde `<apiBaseUrl>/file/bot<token>/<file_path>` con timeout y límite
  de bytes.
- `sendDocument`, `sendPhoto` y `sendVoice` multipart, con variantes Business.
- El token forma parte de la URL de descarga: nunca se registra ni se expone.

### Contrato propuesto

- `MessageResponse.media`:
  ```json
  {
    "id": "uuid",
    "kind": "PHOTO",
    "fileName": "factura.jpg",
    "mimeType": "image/jpeg",
    "sizeBytes": 12345,
    "url": "/api/v1/media/<id>"
  }
  ```
- `POST /api/v1/clients/{clientId}/media`:
  - `201` con `MessageResponse`,
  - `400`, `404`, `409`, `413`, `415`.
- `GET /api/v1/media/{mediaId}`:
  - `200` con bytes y MIME,
  - `404` si no existe.
- OpenAPI sube de versión.

### Decisiones de diseño

1. **Disco local detrás de un servicio.** Cambiar a S3 sería otra implementación
   del mismo puerto.
2. **Ruta relativa en base de datos.** El disco nunca se navega con una ruta
   externa.
3. **Nombre generado.** El original solo se guarda como metadato saneado.
4. **Temporal + movimiento atómico.** No quedan archivos parciales.
5. **Deduplicación en dos niveles.** `file_unique_id` primero; hash después.
6. **Límite antes y durante la descarga.** `file_size` es una pista; el stream
   también corta.
7. **MIME declarado + lista permitida.** Sin antivirus, se reduce superficie.
8. **Reutilizar mensajes, SSE y reintentos.** El medio cuelga de un mensaje.
9. **Un `MediaKind` para voz y audio.** La voz se muestra con reproductor.
10. **Business con la misma política.** No se duplica la lógica de ventana.
11. **Raíz configurable.** Los tests usan un directorio temporal.
12. **Sin transcripción.** El panel muestra “voz, sin transcripción”.

### Estrategia de pruebas

- Almacenamiento: guardar, mover, deducir extensión, rechazar ruta fuera de raíz.
- Recepción: documento, mayor foto y voz; límite superado; dedupe por unique id
  y hash; fallo de descarga sin fichero parcial.
- Descarga: MIME, `Content-Disposition`, tamaño y 404.
- Subida: válida, tipo no permitido, 413, Business sin ventana y envío por cada
  método.
- Reintento de medio y archivo ausente.
- Aislamiento entre canales y conversaciones.
- Frontend: imagen, audio, PDF, borrado y subida.
- Suites backend y frontend; build.

### Protocolo de implementación

- Una tarea atómica por bloque, tests primero.
- Diff exacto y aprobación antes de aplicar.
- Suite completa al cerrar cada tarea.

## 2. Checklist de Tareas Atómicas

- [x] **T01 — Contrato y migración:** OpenAPI (media en mensaje, endpoints multipart/descarga y errores), Flyway V5 y esquema SQL sincronizado. *Hecho:* tabla `media_files` con deduplicación e índices, contrato 1.6.0 validado con 11 rutas y migración aplicada por Flyway; suite completa (210 tests) en verde.
- [x] **T02 — Dominio y almacenamiento:** `MediaFile`, `MediaKind`, `MediaProperties`, repositorio y `MediaStorageService` con pruebas de ruta segura. *Hecho:* entidad y relación con el mensaje, raíz y límites configurables, guardado temporal + movimiento atómico, rechazo de rutas fuera de la raíz y extensión normalizada; suite completa (214 tests) en verde.
- [x] **T03 — Recepción de medios:** DTOs, descarga desde Bot API, hash/dedupe, persistencia mensaje + medio, ack/rechazo y Business. *Hecho:* `getFile` y descarga por `Resource`, DTOs de documento/foto/voz, ingesta con límite antes y durante la descarga, dedupe por id único y hash, rechazo avisado, soporte Business y enrutado del webhook; suite completa (224 tests) en verde.
- [x] **T04 — Descarga y visor backend:** `GET /media/{id}` con MIME, disposición, tamaño y pruebas de 404/seguridad. *Hecho:* descarga desde ruta registrada y validada contra la raíz, inline para imagen/audio, adjunto para documentos, 404 si no existe el medio o el archivo, y seis pruebas nuevas; suite completa (230 tests) en verde.
- [x] **T05 — Envío desde el panel:** multipart, validaciones, guardado, envío por tipo, política Business y estados. *Hecho:* envío por tipo con variantes Business, subida multipart validada (tamaño, MIME, vacío y ventana), persistencia de `MediaFile` y `413/415/404/400` probados; suite completa (246 tests) en verde.
- [x] **T06 — Reintentos de medios:** envío de medios en el ciclo de reintentos y manejo de archivo ausente. *Hecho:* el reenvío usa el medio guardado; archivo ausente y fallo de Telegram dejan el mensaje `PENDING` con un intento registrado; probado en `TelegramSendServiceTest`.
- [x] **T07 — Frontend:** visor de imagen/audio/PDF, marca de borrado, adjunto y estados de subida; pruebas y build. *Hecho:* modelos y visor de medios, subida multipart desde el compositor, pruebas de API, store y componente; 63 tests de frontend y build en verde.
- [x] **T08 — Cierre:** documentación, suites completas, `MEMORY.md`, `ROADMAP.md` y commit. *Hecho:* backend (246 tests), frontend (63 tests) y build en verde; memoria y roadmap actualizados; prueba manual con archivos reales anotada como pendiente.

## 3. Archivos Afectados

| Archivo | Acción |
|---|---|
| `specs/contracts/openapi.yaml` | Ampliar contrato |
| `specs/contracts/database-schema.sql` | Tabla `media_files` |
| `backend/src/main/resources/db/migration/V5__media_files.sql` | Nueva |
| `backend/src/main/java/.../domain/MediaFile.java` | Nuevo |
| `backend/src/main/java/.../domain/MediaKind.java` | Nuevo |
| `backend/src/main/java/.../domain/Message.java` | Relación con medio |
| `backend/src/main/java/.../config/MediaProperties.java` | Nuevo |
| `backend/src/main/java/.../service/media/*.java` | Nuevos |
| `backend/src/main/java/.../repository/MediaFileRepository.java` | Nuevo |
| `backend/src/main/java/.../telegram/TelegramBotApiClient.java` | `getFile` y envíos |
| `backend/src/main/java/.../telegram/TelegramFile.java` | Nuevo |
| `backend/src/main/java/.../web/telegram/TelegramWebhookDtos.java` | Medios |
| `backend/src/main/java/.../web/media/MediaController.java` | Nuevo |
| `backend/src/main/java/.../service/TelegramSendService.java` | Envío de medios |
| `frontend/src/app/**` | Visor, adjunto y estados |
| `backend/src/test/java/...` | Pruebas nuevas |
| `MEMORY.md`, `specs/ROADMAP.md` | Cierre |

## 4. Criterio de "Hecho"

1. Documento, foto y voz entrantes se guardan, deduplican y muestran.
2. Un medio de más de 20 MB se rechaza con aviso y sin archivo.
3. El panel muestra imagen, audio y PDF, y descarga de forma segura.
4. Se puede subir y enviar un medio de hasta 50 MB por el método correcto.
5. Business respeta `canReply` y la ventana de 24 h.
6. Los estados de entrega y reintentos funcionan con medios.
7. No se sirve ninguna ruta no registrada ni fuera de la raíz.
8. Suites backend y frontend y build en verde.
9. `MEMORY.md` y `ROADMAP.md` actualizados.

## 5. Riesgos y Mitigaciones

| Riesgo | Mitigación |
|---|---|
| Path traversal | Ruta relativa en BD y verificación de raíz |
| Archivo parcial | Temporal + movimiento atómico |
| Disco lleno | Límites y error controlado |
| MIME falsificado | Lista permitida y extensión derivada |
| Duplicados | `file_unique_id` + SHA-256 |
| Descarga masiva | Límite previo y durante el stream |
| Token en la URL de descarga | Nunca registrar la URL |
| Business sin ventana | Política existente |
| Reintento sin archivo | Detectar y marcar `FAILED` |
| Memoria al subir 50 MB | `FileSystemResource` y streaming |
| Sin antivirus | Alcance declarado y datos sintéticos |
