# Guion E2E de la Fase 1

- **Fecha de ejecución:** 2026-12-17
- **Ejecutor:** Alejandro + agente
- **Entorno:** local (Docker + backend 8080 + Angular 4200 + ngrok + bot real)
- **Datos:** solo sintéticos

## Preparación

1. `docker compose up -d`
2. `cd backend; .\mvnw.cmd spring-boot:run`
3. `ngrok http 8080`
4. Registrar el webhook y los comandos con la URL vigente
   (comandos en `MEMORY.md`, sección "Registro del Bot de Telegram").
5. `cd frontend; fnm exec --using=24.15.0 npm.cmd start`
6. Abrir `http://localhost:4200`.

Comprobar el túnel antes de empezar:

```powershell
curl.exe "https://api.telegram.org/bot<BOT_TOKEN>/getWebhookInfo"
```

## Checklist

| ID | Paso | Resultado esperado | Obtenido | Estado |
|---|---|---|---|---|
| E1 | Cliente envía `/start` | Bienvenida + teclado; cliente visible en el panel | Bienvenida y teclado recibidos; 1 cliente creado | ✅ |
| E2 | Cliente envía un texto | Aparece en el panel sin recargar; contador de no leídos sube | Mensaje `CLIENT` persistido y visible en el panel | ✅ |
| E3 | Asesor abre la conversación | Mensajes cargados; los del cliente se marcan leídos; contador baja | `CLIENT → READ`; contador de no leídos a 0 | ✅ |
| E4 | Asesor responde desde el panel | Mensaje guardado una vez y recibido en Telegram | Mensaje `ADVISOR` persistido y recibido en Telegram | ✅ |
| E5 | Observar el mensaje del asesor | Estado `PENDING` → `SENT` (o `DELIVERED`/`READ`) | `PENDING → SENT` | ✅ |
| E6 | Repetir E2 con otro texto | Sin duplicados en el panel ni en la conversación | 2 mensajes totales (1 cliente + 1 asesor); sin duplicados | ✅ |
| E7 | Cerrar y reabrir el panel | Snapshot reconstruye lista y conversación | Confirmado por el usuario tras recargar: cliente y chat visibles | ✅ |
| E8 | Forzar fallo de envío (sin red o token inválido temporal) | Cinco intentos → `FAILED`; aparece "Reintentar" | URL de Telegram inaccesible; 5 intentos; `FAILED` a los 42 s | ✅ |
| E9 | Pulsar "Reintentar" con Telegram disponible | Nuevo ciclo y estado `SENT` | Reintento manual: `PENDING → SENT` en 2 s | ✅ |
| E10 | Revisar logs del backend | Sin token, sin secreto y sin contenido de mensajes | Token, secreto y patrón de URL del bot ausentes del log | ✅ |

## Procedimiento de los casos de fallo

- **E8:** detener la red del equipo o poner temporalmente un token inválido en
  `.env` y reiniciar el backend. No pegar el token en ningún informe.
- **E9:** restaurar la red o el token correcto, reiniciar si hizo falta y pulsar
  "Reintentar" en el mensaje fallido.
- Al terminar, comprobar que `.env` vuelve a tener el token correcto.

## Incidencias

| ID | Descripción | Categoría (producto/entorno/deuda) | Acción |
|---|---|---|---|
| I1 | La fábrica HTTP fijada en `TelegramBotApiClient` anulaba los dobles de `MockRestServiceServer` | producto | Corregido con `RestClientCustomizer` (T02 de SPEC-008) |

Sin incidencias durante la propia ejecución E2E.

## Cierre

- Todos los casos en ✅: Fase 1 demostrada.
- Cualquier caso en ❌: se documenta la incidencia y se decide si se corrige
  antes de cerrar la fase.
