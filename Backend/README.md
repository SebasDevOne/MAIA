# MAIA · Backend

MAIA es una mesa de ayuda inteligente: clasifica, prioriza y asigna tickets de soporte y vigila que se cumplan los SLA. Esta carpeta es el backend en Java 21 y Spring Boot 3.4, con PostgreSQL 16 y Flyway. Lo construimos entre cuatro personas, y cada quien tiene su módulo; este documento describe cómo levantarlo, la base común y, con más detalle, el módulo del agente, que es el que yo implementé.

| Documento | Contenido |
|-----------|-----------|
| [API](../docs/api.md) | Rutas, roles, cuerpos, paginación y errores |
| [Arquitectura](../docs/diagramas/arquitectura.md) | Componentes, arquitectura hexagonal y recorrido de un ticket |
| [Modelo de datos](../docs/diagramas/modelo-datos.md) | Diagramas entidad-relación por módulo |
| [Demostración con Postman](../docs/postman/README.md) | Colección y orden de las peticiones |
| [Verificación de la base](../docs/db/README.md) | Integridad, restricciones y persistencia |
| [Servicio de IA](../IA/README.md) | Configuración y API del clasificador en Python |

## 1. Cómo levantarlo

Se necesita el JDK 21 y Docker. Primero se copia el `.env.example` de la raíz del repositorio a `.env` y se ajustan los valores; el `.env` no se versiona porque lleva el secreto del JWT y las claves de la base. `MAIA_JWT_SECRET` es obligatorio: con el valor vacío o de ejemplo la aplicación no arranca.

```bash
docker compose up -d postgres # desde la raíz: solo PostgreSQL 16
cd Backend
./mvnw spring-boot:run        # la aplicación lee el .env de la raíz del repositorio
./mvnw verify                 # pruebas unitarias + integración (Testcontainers, requiere Docker)
```

Así el agente trabaja con un clasificador simulado, salvo que se defina `MAIA_AGENT_LLM_BASE_URL`. Para levantar todo en contenedores (base, backend y servicio de IA) se usa `docker compose up -d --build`, desde la raíz, que además necesita `IA/.env` (ver su [README](../IA/README.md)).

Los puertos publicados por Docker Compose se pueden cambiar en el `.env` con `MAIA_BACKEND_PORT` (18080), `MAIA_DB_PORT` (15432) y `MAIA_IA_PORT` (18000). Solo cambia el puerto del equipo; dentro de los contenedores son fijos. Si cambias el de la base y ejecutas el backend fuera de Docker, ajusta también `MAIA_DB_URL`.

Las migraciones de Flyway están en `Backend/src/main/resources/db/migration` y Hibernate arranca en modo `validate`. Por lo cual, si alguien cambia una entidad sin su migración, la aplicación no levanta, y prefiero que falle al arrancar a que falle en producción con un dato a medias.

## 2. Seguridad

La seguridad base usa Spring Security con tokens JWT firmados con HS256 y sin sesión. Todo endpoint queda cerrado por defecto: si un compañero agrega un controlador y olvida declarar reglas, igual exige token. Son públicos `POST /api/auth/login`, `register`, `refresh`, `logout` y `/actuator/health`; `/api/agent/**` y `/api/administration/**` exigen el rol ADMIN, y `/api/reports/**`, ADMIN o SUPERVISOR. En los tickets, cada usuario ve solo los que le corresponden.

El frontend puede llamar desde los orígenes de `MAIA_CORS_ALLOWED_ORIGINS` (por defecto `http://localhost:4200,http://localhost:4300`). Todos los errores, incluidos 401 y 403, usan el mismo formato `ProblemDetail`, descrito en [docs/api.md](../docs/api.md).

El login valida contra `user_account` y `role`. Un usuario o un rol inactivo no puede entrar, y el mensaje de error es siempre el mismo ("Credenciales inválidas"), para no revelar si el correo existe. El primer administrador se puede crear desde el `.env` con `MAIA_BOOTSTRAP_ADMIN_*`; solo se inserta si ese correo no existe.

### Sesiones

El login entrega un token de acceso (15 minutos, `MAIA_JWT_TTL`) y un refresh token (7 días, `MAIA_JWT_REFRESH_TTL`). En la base solo se guarda el hash del refresh token.

| Petición | Cuerpo | Resultado |
|----------|--------|-----------|
| `POST /api/auth/refresh` | `{"refreshToken": "..."}` | Un par de tokens nuevo. El refresh token anterior deja de servir. |
| `POST /api/auth/logout` | `{"refreshToken": "..."}` | 204. Cierra esa sesión y sus tokens de acceso dejan de servir. |
| `POST /api/auth/logout-all` | Sin cuerpo, con el token de acceso | 204. Cierra todas las sesiones del usuario. |

`refresh` y `logout` se envían sin la cabecera `Authorization`. Si se reutiliza un refresh token ya usado, se cierra toda la sesión, porque significa que alguien más lo tiene. El cliente debe renovar de a una petición a la vez.

El login también tiene un freno contra fuerza bruta. Después de 5 intentos fallidos con el mismo correo desde la misma IP, o de 50 fallidos desde una misma IP con cualquier correo, responde 429 con la cabecera `Retry-After` durante 15 minutos, incluso si la clave es correcta. Los dos límites cubren ataques distintos: el primero frena a quien prueba claves contra una cuenta, y el segundo a quien prueba muchos correos desde un mismo equipo. Lo dejé en memoria porque por ahora hay una sola instancia; con varias, cada una llevaría su propio conteo, así que lo movería a Redis o al API gateway.

Las métricas de `/actuator/metrics` y `/actuator/prometheus` exigen el rol ADMIN, porque revelan volumen de trabajo y fallas internas.

Si el módulo de usuarios necesita otro esquema (por ejemplo, OAuth), basta con reemplazar el paquete `com.maia.shared.security`, ya que el resto del código no depende de cómo se emite el token.

### 2.1 Registro y creación de tickets

`POST /api/auth/register` recibe `fullName`, `email` y `password`. El correo es único sin distinguir mayúsculas; un duplicado responde 409. La contraseña debe tener entre 12 y 72 caracteres ASCII, con mayúscula, minúscula, número y un símbolo de `!@#$%&*._-`. La cuenta recibe el rol CUSTOMER y se crea junto con un cliente STANDARD independiente y su solicitante.

`POST /api/tickets` requiere un JWT de CUSTOMER y recibe `title` y `description`. Tras quitar espacios al principio y al final, el título debe tener entre 5 y 120 caracteres y la descripción entre 10 y 5000. Los errores de validación devuelven 400 con un mapa `errors` de campo a lista de mensajes. El ticket se guarda inicialmente en NEW; su historial y `TicketCreatedEvent` se registran en la misma transacción. El agente puede cambiar el estado después del commit, incluso antes de que el cliente consulte el ticket.

### 2.2 Consulta de tickets propios

`GET /api/tickets/mine` devuelve los tickets activos de quien hace la petición (HU-05). El usuario sale del token y no de un parámetro, por lo cual nadie puede pedir los de otra persona. Acepta `status`, `page` y `size` (20 por defecto, máximo 100).

El total de resultados llega en la cabecera `X-Total-Count`.

### Atención de tickets

`GET /api/tickets` da la lista a administradores y supervisores, y a cada técnico los suyos ordenados por prioridad y vencimiento (HU-08). El detalle, el historial y los comentarios están en `/api/tickets/{id}`. El técnico avanza el ticket con `PUT /api/tickets/{id}/status` (ASSIGNED → IN_PROGRESS → RESOLVED → CLOSED, HU-09), el administrador puede reabrir uno resuelto y el supervisor cambia la prioridad con `PUT /api/tickets/{id}/priority`, lo que recalcula el SLA. Las transiciones se leen de `ticket_status_transition`.

Las notificaciones (`/api/notifications`) las crea la base con disparadores (migración V7), de modo que salen igual venga el cambio del agente o de una persona. Los indicadores están en `/api/reports`.

### 2.3 Administración

Todo cuelga de `/api/administration` y exige el rol ADMIN. Aquí se configuran los datos con los que trabaja el agente (HU-06 y HU-23). El borrado es lógico (HU-07), es decir, el registro se marca inactivo y la historia se conserva.

| Recurso | Operaciones | Reglas principales |
|---------|-------------|--------------------|
| `categories` | Consultar, crear, editar, desactivar | Nombre único. No se desactiva si hay tickets abiertos que la usan. |
| `customer-types` | Consultar, crear, editar, desactivar | Factor de prioridad hasta 1.50. No se desactiva con clientes activos. |
| `customers` | Consultar, crear, editar, desactivar | Identificación única. No se desactiva con tickets abiertos. |
| `technicians` | Consultar, crear, editar, desactivar | Contraseña de 8 a 72 caracteres con letra y número. No se desactiva con tickets asignados. |
| `technicians/{id}/skills` | Consultar, asignar, quitar | Una especialidad por categoría, con nivel de 1 a 5. |
| `sla-rules` | Consultar, crear, editar | Una por prioridad. No se eliminan, porque sus tickets quedarían sin SLA. |
| `articles` | Consultar, crear, editar, desactivar | Base de conocimiento para las sugerencias (HU-13). |
| `users` | Consultar, crear, cambiar rol, cliente y estado | HU-03. Cambiar el rol cierra las sesiones del usuario. |
| `archived/{recurso}` | Consultar inactivos, reactivar | Deshace el borrado lógico. |

### 2.4 Monitor de SLA

El módulo `com.maia.sla` revisa cada minuto los tickets activos que no están resueltos ni cerrados (HU-14). Marca un ticket en riesgo cuando el tiempo de resolución consumido llega al umbral de alerta de su prioridad (70 % por defecto) y lo marca incumplido cuando se pasa el plazo de respuesta o el de resolución. La marca de riesgo la apaga el agente cuando actúa.

## 3. Módulo del agente (`com.maia.agent`)

El módulo sigue arquitectura hexagonal. El paquete `domain` contiene las reglas puras (cálculo del puntaje, elección de técnico, política de escalamiento), `application` contiene los casos de uso y los puertos, e `infrastructure` contiene los adaptadores (JPA, REST, listeners, schedulers) y el ensamblado. La capa de aplicación es Java puro, sin anotaciones de Spring, por lo cual se prueba con dobles sin levantar el contexto.

### 3.1 Historias de usuario cubiertas

| HU | Qué hace el agente |
|----|--------------------|
| HU-24 | Toma el `customer_type_priority_factor` del tipo de cliente del solicitante. Si el cliente no tiene tipo, usa 1.00, y el factor aplicado queda escrito en la justificación. |
| HU-10 | Clasifica el ticket nuevo con el LLM, calcula `urgencia × impacto × factor`, asigna la prioridad por rango `[min, max)` y crea el `ticket_sla`. Con baja confianza o una respuesta inválida, el ticket va a revisión humana; si el servicio de IA no responde, se reintenta (sección 3.3). |
| HU-13 | Sugiere artículos de la base de conocimiento y tickets resueltos parecidos, para el técnico que atiende. |
| HU-12 | Asigna al técnico elegible con menor carga; en empate gana el de mayor skill y luego el de menor id. Bloquea la fila del técnico para no pasarse de su capacidad. |
| HU-15 | Revisa los tickets en riesgo: escala de nivel si se consumió el umbral del SLA o reasigna a otro técnico, respetando un tiempo de enfriamiento. |
| HU-16 | Al llegar a `sla_policy_max_auto_reassignments`, o si no hay técnico elegible, se detiene y entrega el ticket a un humano (HANDOFF). |

### Asignación manual después de la revisión

Al confirmar o corregir una decisión, el ticket sigue en `IN_TRIAGE`. Un administrador lo asigna con `POST /api/agent/tickets/{ticketId}/assignment` y el cuerpo `{"technicianId": 5}`. Responde 204, el ticket pasa a `ASSIGNED` y el historial guarda quién lo hizo.

La misma ruta sirve para **reasignar** un ticket en ASSIGNED, ESCALATED, IN_PROGRESS o REOPENED, por ejemplo después de un HANDOFF: la asignación anterior se cierra y, si estaba en IN_PROGRESS, vuelve a ASSIGNED.

El ticket debe estar activo, sin revisiones pendientes y con categoría y prioridad; el técnico, activo, disponible y con cupo. No se exige la especialidad ni el nivel, porque es una decisión humana. Un ticket sin clasificar no se puede confirmar: hay que corregirlo enviando categoría y prioridad.

### 3.2 Por qué el triage se hace en dos fases

Llamar al LLM puede tardar varios segundos. Si esa llamada ocurriera dentro de la transacción, cada ticket nuevo tendría una conexión de la base ocupada mientras espera la respuesta, y con varios tickets a la vez el pool de conexiones se agota. Por esta razón el triage primero lee el ticket y llama al LLM sin transacción abierta. Después abre una transacción corta, verifica otra vez que el ticket siga en NEW y registra junto todo lo demás: la decisión, el cambio de estado, el SLA y la asignación.

La consecuencia que más me importaba es que el historial nunca queda sin autor. Cada fila que escribe el agente en `ticket_status_history` lleva el `decision_id` de la decisión que causó el cambio; de hecho, el adaptador rechaza una fila sin él. Si la segunda fase falla, no se confirma nada y el ticket sigue en NEW. Un barrido de recuperación retoma los tickets que llevan más de unos minutos en ese estado, lo cual también cubre eventos perdidos por un reinicio o por una cola llena.

### 3.3 Qué pasa cuando el servicio de IA falla

Al principio cualquier falla del LLM se trataba como confianza 0 y el ticket iba directo a revisión. Sin embargo, eso mezclaba dos situaciones muy distintas. Si el servicio de Tomás se cae quince minutos, no tiene sentido mandar a los supervisores todos los tickets de ese rato; basta con esperar a que vuelva. En cambio, si el servicio responde algo que no se puede usar, reintentar no lo arregla. Por esta razón el agente ahora las separa:

| Falla | Ejemplos | Qué hace el agente |
|-------|----------|--------------------|
| No disponible | Red caída, timeout, 5xx, 408, 429, circuito abierto | El ticket sigue en NEW y se reintenta con espera creciente: 5, 10, 20 minutos... (con tope). Al agotar `TRIAGE_MAX_ATTEMPTS` pasa a revisión. |
| Respuesta inválida | 4xx, cuerpo vacío, JSON ilegible, categoría que no existe, urgencia fuera de 1 a 5 | Pasa a revisión de inmediato, con confianza 0. |

Los intentos quedan en `ticket_triage_retry`, una tabla propia del agente, y la fila no se borra cuando el triage por fin funciona, para que quede constancia. Además, el cliente REST pasa por un circuit breaker (Resilience4j): si falla la mitad de las últimas 10 llamadas, el circuito se abre durante 30 segundos y las llamadas fallan de inmediato. Así, con el servicio caído, cada ticket no ocupa un hilo esperando 20 segundos de timeout.

Un ticket que llega a revisión sin clasificar recibe además un SLA provisional, el de la prioridad MEDIUM (`MAIA_AGENT_TRIAGE_PROVISIONAL_PRIORITY`), aunque su `priority_id` sigue en NULL. Me parecía un contrasentido que justo el ticket que necesita a un humano fuera el único sin vencimiento y, por lo tanto, invisible para HU-14. Cuando el humano fija la prioridad y se publica `TicketPriorityChangedEvent`, el SLA se recalcula con la prioridad real.

### 3.4 Contratos con los otros módulos

| Contrato | Quién lo cumple | Estado |
|----------|-----------------|--------|
| `TicketCreatedEvent(ticketId)` en `com.maia.shared.event` | Módulo de tickets (HU-04). Debe publicarlo dentro de la transacción que crea el ticket. | El agente lo escucha después del commit. |
| `TicketPriorityChangedEvent(ticketId)` | Quien cambie `ticket.priority_id` fuera del agente (por ejemplo, un supervisor). | El agente recalcula el SLA. |
| `ticket_sla.ticket_sla_at_risk` | Módulo de SLA (HU-14). | El agente solo lo lee y lo limpia después de actuar. |
| Servicio de IA (`LlmClientPort`) | Tomás, en Python, vía REST. | Cliente REST listo. Mientras no haya URL se usa un stub con resultado fijo. |

El servicio de IA debe exponer `POST {MAIA_AGENT_LLM_BASE_URL}/v1/triage`. Si se define `MAIA_AGENT_LLM_API_KEY`, el backend la envía en la cabecera `X-Api-Key`.

```json
// Solicitud
{ "ticketId": 15, "title": "VPN caída", "description": "No conecta desde ayer",
  "categories": [ { "id": 2, "name": "Redes" }, { "id": 3, "name": "Software" } ] }

// Respuesta 200
{ "categoryId": 2, "urgency": 4, "impact": 3, "confidence": 0.93,
  "justification": "Falla de conectividad que afecta a todo el equipo" }
```

Para el servicio de IA, el código HTTP importa: un 5xx, 408 o 429 le dice al agente "inténtalo más tarde", mientras que un 4xx le dice "esta solicitud no tiene arreglo" y el ticket va a revisión (sección 3.3). Si el servicio está sobrecargado, conviene que responda 429 o 503 y no 400. El stub se registra con `@ConditionalOnMissingBean`, así que cuando exista otra implementación del puerto, esa reemplaza al stub sin tocar el código del agente.

### 3.5 Configuración en caliente

Los parámetros del agente toman su valor inicial del `.env`. Al arrancar se copian a `agent_setting`, solo si la clave aún no existe, y desde ahí se cambian sin reiniciar:

```bash
GET /api/agent/settings
PUT /api/agent/settings/CONFIDENCE_THRESHOLD   { "value": "0.85" }
```

| Clave | Inicial (.env) | Uso |
|-------|----------------|-----|
| `CONFIDENCE_THRESHOLD` | `MAIA_AGENT_CONFIDENCE_THRESHOLD=0.90` | Una confianza menor a este valor manda la decisión a revisión. |
| `ESCALATION_COOLDOWN_MINUTES` | `MAIA_AGENT_ESCALATION_COOLDOWN_MINUTES=10` | Edad mínima de la asignación vigente antes de reasignar. |
| `ESCALATION_SCAN_INTERVAL_MS` | `MAIA_AGENT_ESCALATION_SCAN_INTERVAL_MS=60000` | Espera entre barridos de tickets en riesgo. |
| `TRIAGE_RECOVERY_AFTER_MINUTES` | `MAIA_AGENT_TRIAGE_RECOVERY_AFTER_MINUTES=5` | Minutos en NEW tras los cuales se reintenta el triage. También es la espera base entre reintentos con el servicio de IA caído. |
| `TRIAGE_MAX_ATTEMPTS` | `MAIA_AGENT_TRIAGE_MAX_ATTEMPTS=4` | Intentos con el servicio de IA caído antes de pasar el ticket a revisión (de 1 a 10). |
| `SIMILARITY_MIN_SCORE` | `MAIA_AGENT_SIMILARITY_MIN_SCORE=0.01` | Puntaje mínimo para sugerir un artículo (de 0 a 1). |
| `SUGGESTIONS_MAX` | `MAIA_AGENT_SUGGESTIONS_MAX=5` | Máximo de artículos que se sugieren por búsqueda (de 1 a 20). |

Guardarlos en la base y no en memoria tiene un costo pequeño, una lectura por ciclo, pero garantiza que todas las instancias usen el mismo valor. Cada clave valida su tipo y su rango, y el endpoint responde 400 si el valor no sirve.

### 3.6 Métricas

El agente publica sus métricas con Micrometer, y se consultan en `/actuator/metrics` o en formato Prometheus en `/actuator/prometheus` (solo ADMIN).

| Métrica | Qué mide |
|---------|----------|
| `maia.agent.triage{outcome}` | Resultado de cada triage: `assigned`, `unassigned`, `low_confidence`, `invalid_response`, `retry_scheduled`, `retries_exhausted`. |
| `maia.agent.escalation{result}` | Tickets del barrido de riesgo: `reassigned`, `escalated`, `handed_off`, `skipped`, `failed`. |
| `maia.agent.escalation.scans` | Barridos ejecutados. |
| `maia.agent.llm.calls{outcome}` | Latencia de las llamadas al servicio de IA por resultado: `success`, `unavailable`, `invalid`. |
| `maia.agent.llm.circuit.state` | Estado del circuito: 0 cerrado, 1 abierto, 2 semiabierto. |

Las métricas del triage se registran después de confirmar la transacción, de modo que un triage que se revirtió no se cuenta. Con esto, por ejemplo, un aumento de `retry_scheduled` junto con el circuito en 1 indica que el servicio de IA está caído sin necesidad de consultar la base.

## 4. Cambios al esquema

Revisé las migraciones propuestas contra las HU y ajusté lo siguiente. Todo está en V1 y V2, que todavía no se habían aplicado en ningún ambiente.

- `ticket_sla.sla_policy_id` se eliminó. La política ya se deriva de `ticket.priority_id → sla_policy.priority_id`, que es única, por lo cual guardarla otra vez era una dependencia transitiva (rompía la 3FN) y podía quedar desalineada si cambiaba la prioridad.
- `sla_policy.active` se eliminó. La política es 1:1 obligatoria con la prioridad, que no tiene borrado lógico; una política "inactiva" dejaba tickets sin SLA posible.
- `customer_type.priority_factor` quedó con tope de 1.50. Con ese tope el puntaje máximo es 5 × 5 × 1.50 = 37.50, que cae dentro del rango CRITICAL (hasta 38.00). Sin el tope, un factor de 2.00 producía puntajes que ninguna prioridad contenía.
- `agent_decision` exige que toda revisión tenga autor (`reviewed_at` y `reviewed_by` van juntos).
- Se agregaron las transiciones del agente que faltaban: `ESCALATED → ASSIGNED`, `REOPENED → ASSIGNED` y `REOPENED → ESCALATED`.
- `CONFIDENCE_THRESHOLD` ya no se siembra en V2, porque ahora sale del `.env` (sección 3.5).
- V3 agrega `ticket_triage_retry`, 1:1 con `ticket`, con los intentos fallidos contra el servicio de IA. Preferí una tabla propia del agente en lugar de columnas nuevas en `ticket`, porque esa tabla es del módulo de tickets y esos datos solo le interesan al agente.

Dejé tres columnas que podrían parecer redundantes, porque cada una tiene una razón. `ticket.priority_id` no siempre coincide con el rango de `priority_score`, ya que un supervisor puede cambiar la prioridad a mano. `auto_reassignment_count` cuenta solo las reasignaciones del agente, que no se distinguen de las manuales en `ticket_assignment`. `requires_review` es la marca que saca al ticket de los barridos y la usa también el módulo de revisión.

Los puntos anteriores usan los nombres que tenían las columnas en V1 a V5. V6 renombró la tabla `app_user` a `user_account` y puso a cada columna propia el nombre de su tabla (`user_id`, `ticket_title`, `sla_policy_response_minutes`), para que cada dato se identifique por sí solo. Las llaves foráneas que ya nombraban su destino (`role_id`, `ticket_id`) se conservan. V6 solo renombra, por lo cual no se pierden datos, y el JSON de la API no cambió.

## 5. Decisiones que conviene revisar en equipo

Un cambio de asignación que no cambia el estado (por ejemplo, de ASSIGNED a ASSIGNED) no escribe historial de estado, porque la tabla registra cambios de estado. La trazabilidad de ese movimiento queda en `agent_decision` y en `ticket_assignment`.

El barrido de riesgo solo toma tickets en un estado desde el cual el agente puede llegar a ASSIGNED o ESCALATED según `ticket_status_transition`. Un ticket RESOLVED no es final, pero tampoco tiene sentido reasignarlo, por lo cual queda por fuera. Si a pesar de eso el catálogo no permite una transición, el agente lo registra como error y hace HANDOFF, en lugar de reintentar en cada ciclo.

El escalamiento depende de HU-14: el agente solo actúa sobre los tickets que el monitor de SLA marca con `ticket_sla_at_risk` (sección 2.4). Como los plazos reales son de horas, para probar o hacer la demo sin esperar se puede usar `docs/demo/marcar-ticket-en-riesgo.sql`, que marca un ticket a mano y opcionalmente adelanta su vencimiento. Ese script es solo para ambientes locales.

Por último, con varias instancias de la aplicación cada una ejecutaría su propio barrido. El código ya es seguro ante eso, porque usa bloqueo optimista del ticket y bloqueo de fila del técnico, aunque se repetiría trabajo. Si llegamos a desplegar más de una instancia, yo agregaría ShedLock para que solo una ejecute cada barrido, y movería el freno del login a Redis por la misma razón.
