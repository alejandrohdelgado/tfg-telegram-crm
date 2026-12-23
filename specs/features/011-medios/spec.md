# SPEC-011: Medios

- **Estado:** Implementada
- **Fecha:** 2026-12-23
- **Implementada:** 2026-12-23
- **Depende de:** SPEC-004 (API REST), SPEC-006 (webhook) y SPEC-007 (panel); usa la política de SPEC-009 en Business
- **Habilita:** SPEC-012 (estructurados)

## 1. Objetivo y Contexto (Por qué)

Hasta ahora el canal solo intercambia texto. Una asesoría real recibe facturas,
justificantes, fotos de documentos y notas de voz, y hoy esos mensajes se
descartan con una respuesta fija. El asesor tampoco puede enviar un documento
al cliente desde el panel.

Esta iteración incorpora documentos, fotos y voz: los descarga de Telegram, los
guarda de forma segura con sus metadatos y los muestra en el panel. También
permite al asesor subir y enviar un archivo al cliente. Todo con datos
sintéticos y sin transcripción de voz, que Telegram no ofrece a los bots.

## 2. Alcance

### Incluye (In-Scope)

- Recibir `document`, `photo` y `voice` por webhook, tanto del bot dedicado como
  de Business.
- Descargar el archivo con `getFile` respetando el límite de 20 MB.
- Guardar archivos en disco local y metadatos en PostgreSQL.
- Estructura de almacenamiento por cliente, fecha y tipo.
- Deduplicación por `file_unique_id` y hash del contenido.
- Respuesta fija al cliente cuando el medio se guarda o se rechaza.
- Aviso al cliente y descarte si supera el límite de descarga.
- Panel: lista de medios por conversación con tipo, nombre, tamaño y fecha.
- Visor: imagen inline, PDF descargable y reproductor de audio para voz.
- Endpoint de descarga con `Content-Type` y `Content-Disposition` controlados.
- Subida y envío de medios desde el panel por multipart.
- Límite de 50 MB para archivos enviados desde el panel.
- Envío al cliente por `sendDocument`, `sendPhoto` o `sendVoice` según el tipo.
- Estado de entrega y reintento reutilizando el flujo existente.
- Validación de MIME, nombre y tamaño; sin rutas controladas por el usuario.
- Actualización de contratos y esquema de datos.
- Pruebas de recepción, descarga, subida, límites, deduplicación y visor.

### No Incluye (Out-of-Scope)

- Vídeo, animaciones, stickers, GIF o álbumes múltiples.
- Transcripción de voz o IA sobre documentos → líneas futuras.
- Clasificación automática de documentos → líneas futuras.
- Almacenamiento en la nube (S3/MinIO) o AWS.
- Antivirus o análisis de malware de los archivos.
- Retención, borrado programado o certificación RGPD.
- Grupos, canales o comunidades.
- Envío de medios desde Telegram Business por parte del asesor: solo desde el panel.
- Edición o borrado de medios → SPEC-013.
- Datos reales de clientes.

## 3. Historias de Usuario y Flujos

### HU-01: Recibir y guardar un medio

- **Como** asesor
- **Quiero** que los documentos, fotos y voz que envían los clientes se guarden
- **Para** consultarlos después en el panel.

**Criterios de aceptación:**

- **Dado** un documento de PDF, **cuando** llega, **entonces** se descarga, se guarda y aparece en la conversación con su nombre y tamaño.
- **Dado** una foto, **cuando** llega, **entonces** se usa la variante de mayor resolución disponible y se guarda como imagen.
- **Dado** una nota de voz, **cuando** llega, **entonces** se guarda como audio y se indica que no hay transcripción.
- **Dado** un medio de Business, **cuando** llega, **entonces** se asocia a la conexión y al chat correctos.
- **Dado** un medio guardado, **cuando** se confirma, **entonces** el panel lo recibe por SSE sin recargar.

### HU-02: Consultar un medio en el panel

- **Como** asesor
- **Quiero** abrir un medio desde la conversación
- **Para** revisar su contenido.

**Criterios de aceptación:**

- **Dado** una imagen, **cuando** se abre, **entonces** se muestra inline en el panel.
- **Dado** un PDF, **cuando** se abre, **entonces** se puede descargar con su nombre original saneado.
- **Dado** una voz, **cuando** se abre, **entonces** se reproduce con un control de audio.
- **Dado** un medio de otra conversación, **cuando** se consulta, **entonces** no se mezcla con la seleccionada.
- **Dado** un medio borrado en Telegram, **cuando** se consulta, **entonces** se muestra como borrado o no disponible.

### HU-03: Enviar un medio desde el panel

- **Como** asesor
- **Quiero** adjuntar y enviar un archivo al cliente
- **Para** responder con documentos.

**Criterios de aceptación:**

- **Dado** un archivo válido de hasta 50 MB, **cuando** se sube, **entonces** se guarda y se envía al chat del cliente.
- **Dado** una imagen, un PDF o un audio, **cuando** se envía, **entonces** se usa el método de Telegram adecuado.
- **Dado** un archivo de más de 50 MB, **cuando** se intenta, **entonces** se rechaza sin enviarlo.
- **Dado** una conversación Business sin ventana de respuesta, **cuando** se intenta, **entonces** se bloquea con `409` y un motivo.
- **Dado** un envío aceptado, **cuando** Telegram lo confirma, **entonces** el estado de entrega se refleja y se puede reintentar.
- **Dado** un tipo no permitido, **cuando** se sube, **entonces** se rechaza con `415` o `400` controlado.

### HU-04: Límites y errores

- **Como** operador del sistema
- **Quiero** que los medios no saturen ni bloqueen el sistema
- **Para** mantener el servicio fiable.

**Criterios de aceptación:**

- **Dado** un medio entrante de más de 20 MB, **cuando** llega, **entonces** no se descarga, se avisa al cliente y se registra el rechazo.
- **Dado** un fallo de descarga de Telegram, **cuando** ocurre, **entonces** no se guarda un archivo parcial y se registra el error sin trazas al cliente.
- **Dado** un nombre de archivo con separadores de ruta, **cuando** se guarda, **entonces** el sistema genera un nombre propio y no usa la ruta del cliente.
- **Dado** el mismo archivo enviado dos veces, **cuando** se procesa, **entonces** no se guarda dos veces.
- **Dado** un error inesperado, **cuando** se responde, **entonces** no se exponen rutas internas, SQL ni secretos.

## 4. Reglas de Negocio y Casos Borde

- **Límites:** descarga entrante 20 MB; subida y envío desde el panel 50 MB.
- **Tipos admitidos:** imágenes JPEG/PNG/WebP, PDF, audio OGG/MP3/MP4 y texto plano; el resto se rechaza con un mensaje controlado.
- **Nombre seguro:** el nombre original se sanea; en disco se usa un UUID con extensión derivada del MIME.
- **Ruta no controlable:** nunca se concatena el nombre del cliente a la ruta.
- **Deduplicación:** `file_unique_id` por cliente y hash SHA-256 del contenido; el duplicado no crea otro archivo ni otro mensaje.
- **Archivo parcial:** se escribe en temporal y se mueve al destino solo al completar la descarga.
- **Foto:** se elige la mayor resolución del array de tamaños.
- **Voz:** se guarda como audio; no hay transcripción.
- **Business:** la recepción se asocia a conexión + chat; el envío exige `canReply` y ventana de 24 h.
- **Estados:** un medio enviado desde el panel pasa por `PENDING → SENT/FAILED` y admite los reintentos existentes.
- **Descarga:** solo se sirven medios registrados en la base de datos, con su MIME y tamaño; nunca una ruta arbitraria del disco.
- **Privacidad:** no se registran nombres, teléfonos ni contenido en logs.
- **Datos sintéticos:** todas las pruebas usan archivos inventados o pequeños.
- **Disco:** raíz de almacenamiento configurable por entorno.

## 5. Impacto en Contratos y Datos

- **API (`specs/contracts/openapi.yaml`):**
  - `POST /api/v1/clients/{clientId}/media` (multipart: archivo y caption opcional) → mensaje del asesor.
  - `GET /api/v1/media/{mediaId}` → descarga/visor con MIME y nombre saneado.
  - `MessageResponse` con metadatos del medio (tipo, nombre, MIME, tamaño, id de medio, fecha de borrado si aplica).
  - Errores `400`, `409`, `413`, `415`, `404`.
- **Base de datos (`specs/contracts/database-schema.sql`):**
  - Tabla `media_files`: id, message_id, client_id, telegram_file_id, file_unique_id, file_name, mime_type, size_bytes, storage_path, sha256, created_at.
  - Restricciones de tamaño positivo y unicidad de deduplicación.
  - Migración Flyway aditiva.
- **Backend:** descarga desde Bot API, almacenamiento local, servicio de medios, subida multipart y envío.
- **Frontend:** visor en la conversación, adjunto y estados de subida.
- **Configuración:** raíz de almacenamiento y límites por entorno.

## 6. Estrategia de Pruebas

- Recepción de documento, foto y voz con Bot API simulado.
- Elección de la mayor foto y mapeo de voz.
- Rechazo por tamaño sin descargar.
- Deduplicación por `file_unique_id` y hash.
- Nombre malicioso (`../../etc/passwd`) guardado con nombre propio.
- Descarga con MIME y `Content-Disposition` correctos.
- Subida desde el panel: válida, tipo no permitido, tamaño excedido y Business sin ventana.
- Envío por `sendDocument`, `sendPhoto` y `sendVoice`.
- Estados de entrega y reintento.
- Aislamiento entre conversaciones y canales.
- Suite backend, suite frontend y build.

## 7. Riesgos

| Riesgo | Mitigación |
|---|---|
| Path traversal | Nombre generado y ruta solo desde la base de datos |
| Fichero parcial corrupto | Temporal + movimiento al completar |
| Disco lleno | Límite de tamaño y error controlado |
| MIME falsificado | Validar MIME declarado y extensión permitida |
| Duplicados | `file_unique_id` + hash |
| Descarga > 20 MB | Rechazo previo y aviso al cliente |
| Envío > 50 MB | Rechazo en la frontera |
| Business sin ventana | Política `canReply` existente |
| Voz sin transcripción | Documentarlo en el panel |
| Datos en logs | No registrar nombres ni contenido |
| Sin antivirus | Datos sintéticos y alcance declarado |
