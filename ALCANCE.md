# Encargo de investigación: API de Telegram para un CRM conversacional de asesorías

## 0. Naturaleza del encargo

Esto es un **pre-trabajo de investigación**, no la implementación final. El tutor ha pedido estudiar cómo usar la **Telegram Bot API** como canal del chatbot, qué funciones ofrece y qué limitaciones tiene para el proyecto descrito abajo.

**Qué se espera de ti:**
1. Leer y entender el contexto y el alcance de este documento.
2. Investigar la Telegram Bot API (documentación oficial: https://core.telegram.org/bots/api) y contrastar cada requisito de la sección 4 con lo que la API permite.
3. Entregar un informe breve de viabilidad (formato en la sección 7) y, si procede, un **prototipo mínimo** que demuestre las funciones clave.

**Qué NO se espera:** implementar el CRM completo, la parte de asesoría, paneles web ni integraciones con organismos públicos.

---

## 1. Contexto del proyecto

Trabajo de Fin de Grado: **CRM conversacional para asesorías fiscales, laborales y contables, asistido por inteligencia artificial**.

Una asesoría gestiona documentación y trámites obligatorios de empresas, autónomos y particulares (clientes). Necesita recibir de ellos facturas, justificantes, extractos bancarios, datos de trabajadores, etc., dentro de plazos legales periódicos (mensuales, trimestrales, anuales).

**Problema actual:** los documentos llegan dispersos (email, WhatsApp, en persona), se clasifican y archivan a mano, se reclama lo que falta cliente a cliente, el asesor repite las mismas respuestas, no hay trazabilidad (riesgo de responsabilidad civil) y los datos sensibles acaban en móviles y chats personales.

**Idea:** no cambiar cómo se comunica el cliente (por chat) y poner detrás un sistema que reciba, ordene y controle los documentos, recuerde lo pendiente y resuelva dudas sencillas, mientras el asesor lo ve todo organizado. El asesor mantiene siempre el control y la responsabilidad profesional.

---

## 2. Objetivo general

Prototipo que sustituya el trabajo manual de **pedir, recibir y ordenar documentos** de los clientes y responda a las dudas habituales con IA, **a través de los chats que ya usan** (Telegram en esta investigación; WhatsApp como alternativa).

---

## 3. Alcance: qué se hace y qué no

### Dentro del alcance (núcleo = el canal conversacional)
- Cliente y asesor se comunican por **Telegram** (WhatsApp como posible alternativa; correo y plataforma propia quedan solo como conexión preparada).
- **Reconocer** a cada cliente y a cada asesor; cada uno solo ve lo suyo.
- **Recibir y guardar documentos** (fotos, PDF, archivos) ordenados por cliente, fecha y tipo, **sin pérdidas ni duplicados**, incluso ante fallos y reintentos.
- **Seguimiento de solicitudes**: qué se pidió a cada cliente, estado y **recordatorios automáticos**, con un ejemplo en cada área (fiscal, laboral, contable).
- **Asistente de IA**: identifica el tipo de documento, detecta lo que falta, responde dudas sencillas y **dice "no lo sé" derivando al asesor** cuando no tiene respuesta.
- **Conversación organizada por cliente para el asesor**: avisos de lo que llega, consulta del estado de cada cliente y posibilidad de **intervenir escribiendo directamente** en lugar del asistente.
- **Historial trazable** de cada cliente: qué se le pidió, qué envió y cuándo.
- Despliegue en internet **automático y repetible** (AWS, Terraform).
- Pruebas: sin pérdidas/duplicados, aislamiento de accesos, calidad de respuestas del asistente y **coste mensual estimado**.

### Fuera del alcance
- Preparar o presentar declaraciones y trámites (Hacienda, Seguridad Social, Registro Mercantil).
- Cubrir el trabajo completo de cada área (solo ejemplos representativos) ni planificación fiscal predictiva.
- Integración con los programas que ya usan las asesorías u organismos públicos.
- Certificación del cumplimiento íntegro de protección de datos.
- Datos reales de clientes: **todas las pruebas con datos inventados**.
- Panel web de gestión: **pendiente de decidir**; el prototipo debe funcionar completo solo con el chat. Si hay tiempo y el tutor lo aprueba, será una mejora; si no, trabajo futuro.

---

## 4. Requisitos a contrastar con la API de Telegram

Para **cada punto**, indica: ¿es posible?, ¿con qué método/objeto de la API?, límites aplicables y workaround si hace falta.

| # | Requisito del proyecto | Qué investigar |
|---|---|---|
| R1 | Recibir mensajes de cliente y asesor | Webhook vs. long polling (`getUpdates`/`setWebhook`), requisitos de HTTPS/certificado, reintentos de Telegram ante fallo, orden y entrega de updates, `update_id` |
| R2 | Identificar al cliente | `chat.id` / `from.id` como identidad estable; vinculación cuenta de Telegram ↔ cliente de la asesoría (enlaces de inicio `/start` con parámetro/deep linking, compartir contacto con `request_contact`); riesgo de suplantación |
| R3 | Recibir documentos | Tipos de mensaje (`document`, `photo`, `video`, `voice`, etc.), `file_id`, `getFile` y descarga, **límite de tamaño de descarga (Bot API estándar) y de subida**, opción de servidor Bot API local y sus límites, caducidad de enlaces de descarga, compresión de fotos, álbumes (`media_group_id`) |
| R4 | No perder ni duplicar documentos | Idempotencia por `update_id` / `file_unique_id`, comportamiento ante reintentos y caídas, ventana de retención de updates pendientes |
| R5 | Recordatorios y mensajes proactivos | Si el bot puede escribir primero (solo tras `/start` del usuario), bloqueo del bot por el usuario (`403 Forbidden`), **límites de tasa** (mensajes por segundo a un chat, a un grupo y globales, y respuesta `429` con `retry_after`) |
| R6 | Interacción guiada (pedir documento, confirmar tipo) | `InlineKeyboardMarkup`, `ReplyKeyboardMarkup`, `callback_query`, edición de mensajes, comandos del bot (`setMyCommands`), formato de mensajes (MarkdownV2/HTML) y límite de longitud |
| R7 | Chat del asesor por cliente | Opciones: un **grupo/supergrupo con temas (topics/forum) y un tema por cliente**, un chat privado asesor↔bot con selector de cliente, o un canal por cliente. Evaluar permisos del bot, límites de temas, privacidad (modo privacidad del bot en grupos), cómo "intervenir" y que el mensaje del asesor llegue al cliente como si fuera del bot, y cómo silenciar al asistente en ese cliente |
| R8 | Avisos al asesor | Notificaciones por mensaje en su chat/tema, menciones, silenciado |
| R9 | Aislamiento de información | Qué ve cada usuario según el chat; riesgos de grupos compartidos; el bot como único punto con acceso total |
| R10 | Trazabilidad | Qué datos de cada update se pueden guardar (ids, fechas `date`, remitente); los mensajes **no son un registro fiable por sí solos**: el historial debe guardarse en nuestro backend |
| R11 | Privacidad y seguridad | Los chats de bot **no tienen cifrado de extremo a extremo** (cifrado cliente-servidor con Telegram); implicaciones para datos fiscales/personales; validación del webhook (`secret_token`); gestión del token del bot |
| R12 | Coste | Uso de la Bot API es gratuito; investigar si hay costes o límites de pago asociados (p. ej. difusión de pago) y cualquier otro coste relevante para la estimación mensual |
| R13 | Comparativa con WhatsApp (breve) | WhatsApp Business Platform: plantillas, ventana de 24 h, coste por conversación/mensaje, verificación de negocio; resumir cuándo Telegram es mejor o peor para este caso |

---

## 5. Arquitectura de referencia (orientativa, no vinculante)

- **Backend:** Java + Spring Boot (arquitectura hexagonal: el canal de mensajería detrás de un puerto/interfaz, para poder cambiar Telegram por WhatsApp o correo sin tocar el dominio).
- **Nube/despliegue:** AWS + Terraform.
- **IA:** modelo de lenguaje para clasificar documentos, detectar faltantes y responder dudas, con respuesta "no lo sé" y derivación.
- **Almacenamiento:** documentos ordenados por cliente/fecha/tipo; base de datos relacional o documental (PostgreSQL o MongoDB, sin decidir).
- **Metodología:** Scrum.

Si el prototipo se hace en otro lenguaje por rapidez, justifícalo, pero deja claro cómo se trasladaría a Java/Spring Boot.

---

## 6. Prototipo mínimo sugerido (si procede)

Un bot sencillo que demuestre:
1. Recepción por webhook y validación del `secret_token`.
2. Vinculación de un usuario de Telegram con un "cliente" de prueba.
3. Recepción de un documento (PDF y foto), descarga, guardado con nombre/ruta por cliente-fecha-tipo y **detección de duplicados** (mismo `file_unique_id` / hash).
4. Una solicitud de documentación con botones en línea y un recordatorio programado.
5. Reenvío de un mensaje del cliente al chat/tema del asesor y respuesta del asesor devuelta al cliente.

Todo con **datos inventados**.

---

## 7. Formato del informe de entrega

1. **Resumen** (máx. 10 líneas): ¿es Telegram viable como canal principal? Sí / Sí con reservas / No, y por qué.
2. **Tabla R1–R13**: requisito, ¿posible?, método/objeto de la API, límites, workaround.
3. **Limitaciones críticas** ordenadas por impacto en el proyecto (con cifras exactas de límites y enlace a la fuente oficial).
4. **Decisión recomendada** para el chat del asesor por cliente (R7), con pros y contras de las alternativas.
5. **Riesgos** de privacidad y seguridad.
6. **Estimación de coste mensual** del canal.
7. **Prototipo** (si se hace): cómo ejecutarlo y qué demuestra.
8. **Preguntas abiertas** para el tutor.

**Reglas:** cita siempre la fuente oficial; si una cifra o comportamiento no está confirmado en la documentación, márcalo como "no verificado" en lugar de suponerlo; no uses datos reales.