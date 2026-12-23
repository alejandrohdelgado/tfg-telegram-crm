# ROADMAP — MVP Ampliado (Panel Telegram de Asesoría)

> Última actualización: 2026-12-23
> Planificación incremental: solo se documenta la spec en curso.

## 1. Objetivo

Prototipo de canal completo para una asesoría:

1. El cliente habla con el bot dedicado **o** con la cuenta Business del asesor.
2. El backend recibe texto, medios, botones, encuestas y checklists.
3. El panel muestra todo, organizado por expedientes internos.
4. El asesor responde, reacciona, edita, borra y ve el estado de entrega.
5. El cliente recibe respuestas y acciones sin escribir comandos.

## 2. Fases

### Fase 1 — Núcleo operativo

```mermaid
graph LR
  S3[003 Persistencia ✅] --> S4[004 API REST]
  S4 --> S5[005 SSE]
  S3 --> S6[006 Webhook + bienvenida]
  S5 --> S7[007 Frontend]
  S6 --> S7
  S7 --> S8[008 E2E base]
```

| # | Spec | Contenido | Depende | Esfuerzo | Estado |
|---|---|---|---|---|---|
| 004 | API REST | Endpoints de clientes, mensajes, lectura, health | 003 | S–M | ✅ Implementada |
| 005 | SSE | Eventos en vivo | 004 | M | ✅ Implementada |
| 006 | Webhook + onboarding | Texto, `/start`, teclado, comandos, envío saliente y reintentos | 003/004 | M | ✅ Implementada |
| 007 | Frontend | HttpClient + EventSource, sin mocks | 004–006 | M–L | ✅ Implementada |
| 008 | E2E base | Prueba real y hardening mínimo | todas | S–M | ✅ Implementada |

> Fase 1 cerrada el 2026-12-17 tras el E2E manual E1–E10.

### Fase 2 — Canal avanzado

```mermaid
graph LR
  S6[006 Webhook] --> S9[009 Business Bots]
  S6 --> S10[010 UX conversacional]
  S6 --> S11[011 Medios]
  S9 --> S12[012 Estructurados]
  S11 --> S12
  S4[004 API REST] --> S13[013 Trazabilidad]
  S9 --> S13
  S7[007 Frontend] --> S14[014 Mini App opcional]
  S13 --> S14
  S8[008 E2E base] --> S15[015 E2E ampliado + informe]
  S9 --> S15
  S10 --> S15
  S11 --> S15
  S12 --> S15
  S13 --> S15
```

| # | Spec | Contenido | Depende | Esfuerzo | Estado |
|---|---|---|---|---|---|
| 009 | Business Bots | Conexiones, permisos, mensajes business, responder en nombre del asesor, recibos, ventana 24 h, borrados | 006 | L | ✅ Implementada |
| 010 | UX conversacional | Inline keyboards, callbacks, deep links, typing, contacto, menú | 006/007 | M | ✅ Implementada |
| 011 | Medios | Documentos, fotos y voz; almacenamiento y visor | 004/006/007 | L | ✅ Implementada |
| 012 | Estructurados | Checklists (requiere 009), encuestas/quizzes, rich messages | 009/011 | M–L | ⏳ |
| 013 | Trazabilidad y expedientes | Ediciones, borrados, reacciones, versiones y casos internos | 004/009 | M | ⏳ |
| 014 | Mini App (opcional) | "Mi expediente" de solo lectura; fuera del MVP | 007/013 | L | ⏳ |
| 015 | E2E ampliado + informe | Prueba completa, seguridad, límites y comparativa | todas | M | ⏳ |

## 3. Puertas de Aprobación

1. Spec aprobada (alcance, reglas, casos borde).
2. Plan aprobado (diseño y tareas).
3. Cada tarea con diff de ~50 líneas y aprobación.
4. Spec cerrada: tests y build en verde, contratos y memoria actualizados.

## 4. Convenciones

- UUID como string; fechas ISO-8601 con offset.
- Errores RFC 7807, sin trazas internas.
- Contenido: `trim`, no vacío; texto máximo 4096.
- Secretos solo por entorno.
- Sin autenticación en el MVP; solo localhost y CORS restringido.
- Sin datos reales: todo sintético.
- Contratos (`openapi.yaml`, `database-schema.sql`) se actualizan con el código.

## 5. Restricciones Clave

| Tema | Restricción |
|---|---|
| Topics | Visibles para el usuario; se sustituyen por expedientes internos |
| Checklists | Solo con Business Connection |
| Business | Requiere Telegram Business/Premium y Secretary Mode; respuesta en 24 h |
| Borrados | Sin aviso en chat directo; solo Business recibe `deleted_business_messages` |
| Medios | Descarga 20 MB, envío 50 MB |
| Voz | Sin transcripción oficial para bots |
| Typing | `sendChatAction`; los drafts son para IA |
| Ritmo | ~1 msg/s por chat, ~30/s global |

## 6. Criterio de "Hecho" Global

1. `cd backend; .\mvnw.cmd test` en verde con PostgreSQL.
2. `cd frontend; fnm exec --using=24.15.0 npm.cmd test -- --watch=false` en verde.
3. `npm.cmd run build` sin errores.
4. Contratos sincronizados.
5. `MEMORY.md` actualizado.
6. Demo funcional al cerrar cada fase.

## 7. Riesgos

| Riesgo | Mitigación |
|---|---|
| Alcance grande | Dos fases con demo al final de cada una |
| ngrok cambia de URL | Re-registrar webhook al inicio de cada prueba |
| Duplicados de Telegram | Idempotencia por `update_id` |
| Fuga del token | Entorno, `.env` ignorado, logs sin token |
| RGPD en medios y Business | Solo datos sintéticos; documentar retención y acceso |
| Complejidad de Business | Spec aislada (009) y pruebas con cuenta propia |
| Rich messages muy nuevos | Uso limitado a informes; fallback a HTML |
| Mini App | Fuera del MVP; solo línea futura |
