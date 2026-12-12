# API de MAIA

Todas las rutas cuelgan de `/api` y, salvo las de `auth` indicadas, exigen `Authorization: Bearer <accessToken>`. Los cuerpos son JSON, los instantes van en ISO-8601 (UTC) y no hay versionado en la URL.

Roles: **A** ADMIN, **S** SUPERVISOR, **T** TECHNICIAN, **C** CUSTOMER.

## Convenciones

**Paginación.** `page` empieza en 0 y `size` va de 1 a 100 (20 por defecto). El cuerpo es un arreglo y el total viaja en la cabecera `X-Total-Count`.

**Errores.** Todos usan `application/problem+json`:

```json
{ "type": "about:blank", "title": "Bad Request", "status": 400,
  "detail": "Hay campos con datos invalidos", "instance": "/api/tickets",
  "errors": { "title": ["El titulo es obligatorio"] } }
```

`errors` solo aparece cuando el problema se puede señalar en un campo, y cada valor es siempre un arreglo.

| Código | Significado |
|--------|-------------|
| 400 | Dato o formato inválido |
| 401 | Sin token, token vencido o sesión cerrada |
| 403 | El rol no permite la acción |
| 404 | No existe, o el usuario no puede verlo |
| 405 | Método no admitido |
| 409 | Choca con el estado actual (duplicado, transición no permitida) |
| 429 | Demasiados intentos de login; respeta `Retry-After` |
| 500 | Error inesperado |

**CORS.** Se permiten los orígenes de `MAIA_CORS_ALLOWED_ORIGINS` (por defecto `http://localhost:4200,http://localhost:4300`), sin cookies. El navegador puede leer `Retry-After` y `X-Total-Count`.

## Sesión

| Petición | Quién | Cuerpo | Respuesta |
|----------|-------|--------|-----------|
| `POST /api/auth/register` | público | `fullName`, `email`, `password` | 201 `{id, email}` |
| `POST /api/auth/login` | público | `email`, `password` | tokens |
| `POST /api/auth/refresh` | público | `refreshToken` | tokens nuevos |
| `POST /api/auth/logout` | público | `refreshToken` | 204 |
| `POST /api/auth/logout-all` | autenticado | | 204 |
| `GET /api/me` | autenticado | | `{id, fullName, email, phone, role, customerId, customerName}` |

## Catálogos

| Petición | Quién | Respuesta |
|----------|-------|-----------|
| `GET /api/catalog/categories` | autenticado | `[{id, name, description}]` activas |
| `GET /api/catalog/priorities` | autenticado | `[{id, name, level}]` de menor a mayor |

## Tickets

Cada quien ve solo lo suyo: A y S todos los tickets; C los que creó; T los que tiene asignados y los que resolvió (mientras sigan en RESOLVED o CLOSED). Un ticket ajeno responde 404.

| Petición | Quién | Entrada | Respuesta |
|----------|-------|---------|-----------|
| `POST /api/tickets` | C | `title` (5 a 120), `description` (10 a 5000) | 201 `{id, code, status, title, description}` |
| `GET /api/tickets/mine` | autenticado | `status`, `page`, `size` | resumen de los tickets creados por el usuario, paginado |
| `GET /api/tickets` | A S T | `status`, `priority`, `categoryId`, `technicianId`, `unassigned`, `requiresReview`, `atRisk`, `breached`, `q` (título o código), `sort`, `page`, `size` | lista paginada |
| `GET /api/tickets/{id}` | con acceso | | detalle |
| `GET /api/tickets/{id}/history` | con acceso | | cambios de estado en orden |
| `GET /api/tickets/{id}/comments` | con acceso | | comentarios; C no recibe los internos |
| `POST /api/tickets/{id}/comments` | con acceso | `content` (hasta 5000), `internal` | 201 comentario |
| `PUT /api/tickets/{id}/status` | A T | `status`, `solution`, `reason` | detalle |
| `PUT /api/tickets/{id}/priority` | A S | `priorityId`, `reason` | detalle |
| `GET /api/tickets/{id}/suggestions` | A S T | | sugerencias |
| `POST /api/tickets/{id}/suggestions` | A S T | | genera (sin duplicar) y devuelve todas |
| `PUT /api/tickets/{id}/suggestions/{suggestionId}` | A S T | `accepted` | 200 sin cuerpo |

`sort` admite `recent` (por defecto para A y S), `priority` (por defecto para T: prioridad y luego vencimiento) y `due`.

Fila de la lista:

```json
{ "id": 1, "code": "TCK-000001", "title": "Sin wifi", "status": "ASSIGNED", "priority": "HIGH",
  "categoryId": 2, "categoryName": "Redes", "requesterName": "Ana", "technicianId": 5,
  "technicianName": "Luis", "requiresReview": false, "resolutionDueAt": "2026-11-29T20:00:00Z",
  "atRisk": false, "breached": false, "createdAt": "...", "updatedAt": "..." }
```

Detalle:

```json
{ "id": 1, "code": "TCK-000001", "title": "...", "description": "...", "status": "ASSIGNED",
  "priorityId": 3, "priority": "HIGH", "categoryId": 2, "categoryName": "Redes",
  "requester": { "id": 4, "fullName": "Ana", "email": "ana@acme.com", "customerId": 1, "customerName": "Acme" },
  "technician": { "id": 5, "fullName": "Luis" },
  "solution": null, "requiresReview": false,
  "sla": { "responseDueAt": "...", "resolutionDueAt": "...", "firstResponseAt": null, "atRisk": false, "breached": false },
  "createdAt": "...", "updatedAt": "...", "resolvedAt": null, "closedAt": null,
  "actions": { "statuses": ["IN_PROGRESS"], "canChangePriority": false, "canAssign": false,
               "canComment": true, "canCommentInternally": true, "canUseSuggestions": true } }
```

`technician` y `sla` pueden ser `null`. `actions` dice qué puede hacer el usuario actual.

Historial: `{id, fromStatus, toStatus, changedByName, byAgent, decisionId, reason, createdAt}`. Comentario: `{id, authorId, authorName, authorRole, content, internal, createdAt}`. Sugerencia: `{id, ticketId, articleId, similarTicketId, title, snippet, score, accepted, createdAt}`; solo uno de `articleId` y `similarTicketId` tiene valor.

### Cambios de estado

| Quién | Transición | Exige | Efecto |
|-------|------------|-------|--------|
| T | ASSIGNED, ESCALATED o REOPENED → IN_PROGRESS | | registra la primera respuesta |
| T | IN_PROGRESS → RESOLVED | `solution` (10 o más) | libera la capacidad y fija el resultado del SLA |
| T | RESOLVED → CLOSED | | estado final |
| A | RESOLVED → REOPENED | `reason` | vuelve al mismo técnico si está activo, disponible y con cupo |

## Notificaciones

El cliente las consulta por sondeo; no hay WebSocket ni SSE.

| Petición | Respuesta |
|----------|-----------|
| `GET /api/notifications?unread=&page=&size=` | `[{id, ticketId, type, message, read, createdAt}]`, paginado |
| `GET /api/notifications/unread-count` | `{unread}` |
| `PUT /api/notifications/{id}/read` | 204 |
| `PUT /api/notifications/read-all` | 204 |

`type`: `ASSIGNMENT` (al técnico), `ESCALATION` (al técnico que recibe el escalamiento; a A y S cuando el agente entrega el ticket) y `SLA_ALERT` (al técnico, A y S).

## Indicadores (A S)

| Petición | Respuesta |
|----------|-----------|
| `GET /api/reports/summary` | `{totalTickets, openTickets, atRisk, breached, unassignedOpen, pendingReviews, suggestionsAccepted, suggestionsRejected, byStatus, byPriority}` |
| `GET /api/reports/technicians` | `[{userId, fullName, supportLevel, maxCapacity, currentLoad, available}]` |

## Agente (A)

| Petición | Entrada | Respuesta |
|----------|---------|-----------|
| `GET /api/agent/decisions/pending` | `page`, `size` | bandeja de revisión, de la más antigua a la más reciente |
| `GET /api/agent/decisions?ticketId=` | | decisiones del ticket |
| `PUT /api/agent/decisions/{id}/review` | `action` (`CONFIRMED` o `CORRECTED`), `categoryId`, `priorityId` | 200 sin cuerpo |
| `POST /api/agent/tickets/{ticketId}/assignment` | `technicianId` | 204; asigna o reasigna |
| `GET /api/agent/suggestions?ticketId=`, `POST .../generate?ticketId=`, `PUT .../{id}/respond` | `accepted` | sugerencias |
| `GET /api/agent/settings`, `PUT /api/agent/settings/{key}` | `value` | configuración en caliente |

La asignación manual admite un ticket en IN_TRIAGE (recién revisado) o en ASSIGNED, ESCALATED, IN_PROGRESS o REOPENED (reasignación). Exige que no haya revisiones pendientes y que el ticket tenga categoría y prioridad. Un ticket en IN_PROGRESS o IN_TRIAGE queda en ASSIGNED.

## Administración (A), bajo `/api/administration`

| Recurso | Operaciones |
|---------|-------------|
| `categories`, `customer-types`, `customers`, `technicians` | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` |
| `technicians/{id}/skills` | `GET`, `PUT /{categoryId}` (`skillLevel`), `DELETE /{categoryId}` |
| `sla-rules` | `GET`, `GET /{id}`, `POST`, `PUT /{id}` |
| `articles` | `GET ?categoryId=`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}`; cuerpo `categoryId`, `title` (150), `content` (10 a 20000) |
| `archived/{recurso}` | `GET` lista los inactivos `[{id, name}]`; `PUT /{id}/activate` reactiva. Recursos: `categories`, `customer-types`, `customers`, `technicians`, `articles` |
| `users` | `GET ?role=&active=&q=&page=&size=`, `GET /{id}`, `POST`, `PUT /{id}/role`, `PUT /{id}/customer`, `PUT /{id}/active` |

Usuarios (`{id, fullName, email, role, active, customerId, customerName, createdAt}`):

- `POST`: `fullName`, `email`, `password` (misma política del registro), `role` (`ADMIN`, `SUPERVISOR` o `CUSTOMER`) y `customerId` si es CUSTOMER. Los técnicos se crean en `technicians`.
- `PUT /{id}/role`: `role`; `customerId` si pasa a CUSTOMER sin tener cliente; `supportLevel` y `maxCapacity` si pasa a TECHNICIAN. Cambiar el rol cierra las sesiones del usuario.
- `PUT /{id}/customer`: `customerId`. `PUT /{id}/active`: `active`.
- Nadie puede cambiar su propio rol ni desactivarse, y un técnico con tickets asignados no puede dejar de serlo.
