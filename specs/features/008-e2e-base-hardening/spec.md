# SPEC-008: E2E base y hardening mínimo

- **Estado:** Implementada
- **Fecha:** 2026-12-17
- **Implementada:** 2026-12-17
- **Depende de:** SPEC-004, SPEC-005, SPEC-006 y SPEC-007
- **Cierra:** Fase 1 del MVP ampliado

## 1. Objetivo y Contexto (Por qué)

Cada pieza de la Fase 1 está probada por separado, pero todavía no se ha
ejercitado el recorrido completo con Telegram real: un cliente escribe, el
mensaje aparece en el panel, el asesor responde y la respuesta vuelve al chat.
Tampoco se ha hecho una pasada deliberada de endurecimiento sobre entradas,
límites, tiempos de espera, errores, CORS y secretos.

Esta iteración ejecuta una prueba de extremo a extremo guiada y documentada,
corrige lo que aparezca y deja la Fase 1 en un estado demostrable: con el canal
funcionando de punta a punta y un informe de cierre.

## 2. Alcance

### Incluye (In-Scope)

- Guion manual de E2E documentado, reproducible paso a paso.
- Ejecución con Telegram real, ngrok, PostgreSQL local, backend y panel Angular.
- Checklist funcional: `/start`, bienvenida, teclado, texto entrante, panel en
  vivo, lectura, respuesta del asesor, entrega al cliente y estado de envío.
- Prueba del camino de fallo: mensaje fallido tras cinco intentos y reintento
  manual desde el panel.
- Prueba de duplicados: la misma actualización no crea dos mensajes.
- Prueba de reconexión: cerrar y reabrir el panel reconstruye el estado.
- Pasada de hardening sobre entradas, límites, timeouts, errores, CORS y logs.
- Configuración de timeouts de las llamadas HTTP a Telegram.
- Corrección de los fallos encontrados, con sus pruebas.
- Informe breve de cierre de Fase 1 con resultados, incidencias y deuda.
- Actualización de `MEMORY.md` y `ROADMAP.md`.

### No Incluye (Out-of-Scope)

- Playwright ni automatización del navegador.
- Funcionalidades nuevas de producto.
- Business Bots, medios, botones inline, encuestas, checklists, ediciones,
  borrados o reacciones → Fase 2.
- Autenticación de asesores, multiasesor o permisos.
- Despliegue, alta disponibilidad, balanceo o broker de eventos.
- Pruebas de carga o de estrés.
- Datos reales de clientes; todo sigue siendo sintético.

## 3. Historias de Usuario y Flujos

### HU-01: Ejecutar el E2E de la Fase 1

- **Como** operador del prototipo
- **Quiero** recorrer el canal completo con un cliente y un asesor reales
- **Para** demostrar que la Fase 1 funciona de punta a punta.

**Criterios de aceptación:**

- **Dado** el entorno levantado (Docker, backend, ngrok y panel), **cuando** el
  cliente envía `/start`, **entonces** recibe la bienvenida con el teclado y el
  panel muestra la conversación.
- **Dado** el panel abierto, **cuando** el cliente envía un texto, **entonces**
  aparece sin recargar y su contador de no leídos aumenta.
- **Dado** el asesor abriendo la conversación, **cuando** la selecciona,
  **entonces** los mensajes del cliente se marcan como leídos y el contador
  baja.
- **Dado** el asesor escribiendo una respuesta, **cuando** la envía,
  **entonces** se guarda una sola vez y llega al Telegram del cliente.
- **Dado** un mensaje del asesor, **cuando** Telegram lo acepta, **entonces**
  el panel lo muestra como `SENT` (o `DELIVERED`/`READ` si aplica).
- **Dado** el panel cerrado y reabierto, **cuando** conecta, **entonces** el
  snapshot reconstruye la lista y la conversación.
- **Dado** la misma actualización entregada dos veces, **cuando** se procesa,
  **entonces** no duplica cliente ni mensaje.

### HU-02: Probar el camino de fallo y el reintento

- **Como** operador del prototipo
- **Quiero** comprobar qué ocurre cuando el envío a Telegram falla
- **Para** confiar en que el mensaje no se pierde.

**Criterios de aceptación:**

- **Dado** un envío que Telegram rechaza, **cuando** se agotan cinco intentos,
  **entonces** el mensaje queda `FAILED` sin duplicarse.
- **Dado** un mensaje `FAILED` del asesor, **cuando** el asesor pulsa
  “Reintentar”, **entonces** se inicia un ciclo nuevo de hasta cinco intentos.
- **Dado** un reintento con éxito, **cuando** Telegram responde bien,
  **entonces** el mensaje pasa a `SENT` y el panel lo refleja.

### HU-03: Endurecer el sistema

- **Como** responsable técnico
- **Quiero** revisar los puntos de entrada y los límites
- **Para** evitar errores, abusos y fugas de información.

**Criterios de aceptación:**

- **Dado** un webhook sin secreto o con secreto incorrecto, **cuando** llega,
  **entonces** responde `401` sin procesar nada.
- **Dado** un mensaje vacío o de más de 4096 caracteres, **cuando** llega,
  **entonces** no se persiste y el cliente recibe una respuesta controlada.
- **Dado** una petición REST con un UUID inválido, **cuando** se procesa,
  **entonces** responde `400` con `ProblemDetail`.
- **Dado** un error inesperado, **cuando** se responde, **entonces** no se
  exponen traza, SQL ni detalles internos.
- **Dado** un origen distinto del configurado, **cuando** intenta llamar,
  **entonces** CORS lo bloquea.
- **Dado** una llamada a Telegram que no responde, **cuando** supera el
  timeout, **entonces** se corta y se registra sin bloquear indefinidamente.
- **Dado** cualquier log, **cuando** se revisa, **entonces** no contiene token
  del bot, secreto del webhook ni contenido de mensajes.

### HU-04: Cerrar la Fase 1 con informe

- **Como** autor del proyecto
- **Quiero** un resumen del resultado de la fase
- **Para** saber qué está probado y qué queda como deuda.

**Criterios de aceptación:**

- **Dado** el E2E ejecutado, **cuando** se cierra, **entonces** existe un
  informe con pasos, resultado esperado, resultado obtenido e incidencias.
- **Dado** la Fase 1 terminada, **cuando** se consulta el roadmap,
  **entonces** las specs 004–008 aparecen como implementadas.

## 4. Reglas de Negocio y Casos Borde

- El entorno de prueba es local: Docker, backend en 8080, Angular en 4200,
  ngrok para el webhook HTTPS y el bot real.
- Si ngrok cambia de URL, hay que volver a registrar el webhook antes de probar.
- Se usan solo datos sintéticos: mensajes escritos para la prueba.
- El secreto del webhook y el token nunca se muestran en el informe.
- Un timeout de Telegram no debe dejar la transacción a medias ni perder el
  mensaje del asesor; queda pendiente para reintento.
- Un `429` respeta `retry_after` cuando Telegram lo informa.
- Los grupos y canales no se incorporan a conversaciones privadas.
- El informe distingue entre fallo de producto, fallo de entorno y deuda.
- Cualquier cambio de contrato descubierto durante el hardening se sincroniza
  en `openapi.yaml` o `database-schema.sql` antes de cerrar.

## 5. Impacto en Contratos y Datos

- **API (`specs/contracts/openapi.yaml`):** sin cambios previstos; si el
  hardening corrige un comportamiento, se actualiza el contrato.
- **Base de datos (`specs/contracts/database-schema.sql`):** sin cambios
  previstos.
- **Backend:** timeouts HTTP configurables hacia Telegram y correcciones de
  validación/límites si procede.
- **Frontend:** sin funcionalidades nuevas; solo correcciones encontradas en el
  E2E.
- **Documentación:** informe de cierre de Fase 1 en `MEMORY.md` y roadmap
  sincronizado.

## 6. Estrategia de Pruebas

- Suite backend completa con PostgreSQL: `.\mvnw.cmd test`.
- Suite frontend completa: `npm.cmd test -- --watch=false`.
- Build del frontend: `npm.cmd run build`.
- Guion E2E manual documentado y ejecutado una vez, con evidencias en el
  informe (sin secretos).
- Revisión explícita de los puntos de hardening con su estado
  (OK / corregido / deuda).

## 7. Riesgos

| Riesgo | Mitigación |
|---|---|
| ngrok cambia de URL y el webhook deja de llegar | Re-registrar antes de cada ejecución y comprobarlo con `getWebhookInfo` |
| La prueba depende del teléfono del usuario | Guion claro con mensajes concretos y pasos alternativos |
| Un fallo de entorno se confunde con un bug | El informe separa entorno, producto y deuda |
| Timeouts ausentes bloquean hilos | Configurar connect/read timeouts y probarlos |
| Datos de prueba mezclados con reales | Usar solo chats de prueba y datos sintéticos |
| La Fase 1 se da por cerrada sin demo | El criterio de hecho exige el checklist completo |
