# MAIA backend

MAIA es una mesa de ayuda inteligente: clasifica, prioriza y asigna tickets de soporte y vigila que se cumplan los SLA. Este repositorio es el backend en Java 21 y Spring Boot 3.4, con PostgreSQL 16 y Flyway. Lo construimos entre cuatro personas, y cada quien tiene su módulo; este documento describe la base común y el módulo del agente, que es el que yo implementé.

## 1. Cómo levantarlo

Se necesita el JDK 21 y Docker. Primero se copia `.env.example` a `.env` y se ajustan los valores; el `.env` no se versiona porque lleva el secreto del JWT y las claves de la base.

```bash
docker compose up -d          # Postgres 16 local
./mvnw spring-boot:run        # la aplicación lee el .env de la raíz
./mvnw verify                 # pruebas unitarias + integración (Testcontainers, requiere Docker)
```

Las migraciones de Flyway están en `src/main/resources/db/migration` y Hibernate arranca en modo `validate`. Por lo cual, si alguien cambia una entidad sin su migración, la aplicación no levanta, y prefiero que falle al arrancar a que falle en producción con un dato a medias.

## 2. Seguridad

La seguridad base usa Spring Security con tokens JWT firmados con HS256 y sin sesión. Todo endpoint queda cerrado por defecto: si un compañero agrega un controlador y olvida declarar reglas, igual exige token. Solo están abiertos `POST /api/auth/login` y `/actuator/health`, y `/api/agent/**` exige el rol ADMIN.

El login valida contra `app_user` y `role`. Un usuario o un rol inactivo no puede entrar, y el mensaje de error es siempre el mismo ("Credenciales inválidas"), para no revelar si el correo existe. El primer administrador se puede crear desde el `.env` con `MAIA_BOOTSTRAP_ADMIN_*`; solo se inserta si ese correo no existe.

Si el módulo de usuarios necesita otro esquema (refresh tokens, OAuth), basta con reemplazar el paquete `com.maia.shared.security`, ya que el resto del código no depende de cómo se emite el token.

## 3. Módulo del agente (`com.maia.agent`)

El módulo sigue arquitectura hexagonal. El paquete `domain` contiene las reglas puras (cálculo del puntaje, elección de técnico, política de escalamiento), `application` contiene los casos de uso y los puertos, e `infrastructure` contiene los adaptadores (JPA, REST, listeners, schedulers) y el ensamblado. La capa de aplicación es Java puro, sin anotaciones de Spring, por lo cual se prueba con dobles sin levantar el contexto.

### 3.1 Historias de usuario cubiertas

| HU | Qué hace el agente |
|----|--------------------|
| HU-24 | Toma el `priority_factor` del tipo de cliente del solicitante. Si el cliente no tiene tipo, usa 1.00, y el factor aplicado queda escrito en la justificación. |
| HU-10 | Clasifica el ticket nuevo con el LLM, calcula `urgencia × impacto × factor`, asigna la prioridad por rango `[min, max)` y crea el `ticket_sla`. Con baja confianza o si el LLM falla, el ticket va a revisión humana. |
| HU-12 | Asigna al técnico elegible con menor carga; en empate gana el de mayor skill y luego el de menor id. Bloquea la fila del técnico para no pasarse de su capacidad. |
| HU-15 | Revisa los tickets en riesgo: escala de nivel si se consumió el umbral del SLA o reasigna a otro técnico, respetando un tiempo de enfriamiento. |
| HU-16 | Al llegar a `max_auto_reassignments`, o si no hay técnico elegible, se detiene y entrega el ticket a un humano (HANDOFF). |

### 3.2 Por qué el triage se hace en dos fases

Llamar al LLM puede tardar varios segundos. Si esa llamada ocurriera dentro de la transacción, cada ticket nuevo tendría una conexión de la base ocupada mientras espera la respuesta, y con varios tickets a la vez el pool de conexiones se agota. Por esta razón el triage primero lee el ticket y llama al LLM sin transacción abierta. Después abre una transacción corta, verifica otra vez que el ticket siga en NEW y registra junto todo lo demás: la decisión, el cambio de estado, el SLA y la asignación.

La consecuencia que más me importaba es que el historial nunca queda sin autor. Cada fila que escribe el agente en `ticket_status_history` lleva el `decision_id` de la decisión que causó el cambio; de hecho, el adaptador rechaza una fila sin él. Si la segunda fase falla, no se confirma nada y el ticket sigue en NEW. Un barrido de recuperación retoma los tickets que llevan más de unos minutos en ese estado, lo cual también cubre eventos perdidos por un reinicio o por una cola llena.

### 3.3 Contratos con los otros módulos

| Contrato | Quién lo cumple | Estado |
|----------|-----------------|--------|
| `TicketCreatedEvent(ticketId)` en `com.maia.shared.event` | Módulo de tickets (HU-04). Debe publicarlo dentro de la transacción que crea el ticket. | El agente lo escucha después del commit. |
| `TicketPriorityChangedEvent(ticketId)` | Quien cambie `ticket.priority_id` fuera del agente (por ejemplo, un supervisor). | El agente recalcula el SLA. |
| `ticket_sla.at_risk` | Módulo de SLA (HU-14). | El agente solo lo lee y lo limpia después de actuar. |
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

Cualquier error, timeout (20 s por defecto), respuesta vacía o valor fuera de rango (una categoría que no esté en la lista, urgencia fuera de 1 a 5, confianza fuera de 0 a 1) se trata como confianza 0 y el ticket va a revisión humana. El stub se registra con `@ConditionalOnMissingBean`, así que cuando exista otra implementación del puerto, esa reemplaza al stub sin tocar el código del agente.

### 3.4 Configuración en caliente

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
| `TRIAGE_RECOVERY_AFTER_MINUTES` | `MAIA_AGENT_TRIAGE_RECOVERY_AFTER_MINUTES=5` | Minutos en NEW tras los cuales se reintenta el triage. |

Guardarlos en la base y no en memoria tiene un costo pequeño, una lectura por ciclo, pero garantiza que todas las instancias usen el mismo valor. Cada clave valida su tipo y su rango, y el endpoint responde 400 si el valor no sirve.

## 4. Cambios al esquema

Revisé las migraciones propuestas contra las HU y ajusté lo siguiente. Todo está en V1 y V2, que todavía no se habían aplicado en ningún ambiente.

- `ticket_sla.sla_policy_id` se eliminó. La política ya se deriva de `ticket.priority_id → sla_policy.priority_id`, que es única, por lo cual guardarla otra vez era una dependencia transitiva (rompía la 3FN) y podía quedar desalineada si cambiaba la prioridad.
- `sla_policy.active` se eliminó. La política es 1:1 obligatoria con la prioridad, que no tiene borrado lógico; una política "inactiva" dejaba tickets sin SLA posible.
- `customer_type.priority_factor` quedó con tope de 1.50. Con ese tope el puntaje máximo es 5 × 5 × 1.50 = 37.50, que cae dentro del rango CRITICAL (hasta 38.00). Sin el tope, un factor de 2.00 producía puntajes que ninguna prioridad contenía.
- `agent_decision` exige que toda revisión tenga autor (`reviewed_at` y `reviewed_by` van juntos).
- Se agregaron las transiciones del agente que faltaban: `ESCALATED → ASSIGNED`, `REOPENED → ASSIGNED` y `REOPENED → ESCALATED`.
- `CONFIDENCE_THRESHOLD` ya no se siembra en V2, porque ahora sale del `.env` (sección 3.4).

Dejé tres columnas que podrían parecer redundantes, porque cada una tiene una razón. `ticket.priority_id` no siempre coincide con el rango de `priority_score`, ya que un supervisor puede cambiar la prioridad a mano. `auto_reassignment_count` cuenta solo las reasignaciones del agente, que no se distinguen de las manuales en `ticket_assignment`. `requires_review` es la marca que saca al ticket de los barridos y la usa también el módulo de revisión.

## 5. Decisiones que conviene revisar en equipo

Un cambio de asignación que no cambia el estado (por ejemplo, de ASSIGNED a ASSIGNED) no escribe historial de estado, porque la tabla registra cambios de estado. La trazabilidad de ese movimiento queda en `agent_decision` y en `ticket_assignment`.

El barrido de riesgo solo toma tickets en un estado desde el cual el agente puede llegar a ASSIGNED o ESCALATED según `ticket_status_transition`. Un ticket RESOLVED no es final, pero tampoco tiene sentido reasignarlo, por lo cual queda por fuera. Si a pesar de eso el catálogo no permite una transición, el agente lo registra como error y hace HANDOFF, en lugar de reintentar en cada ciclo.

Por último, con varias instancias de la aplicación cada una ejecutaría su propio barrido. El código ya es seguro ante eso, porque usa bloqueo optimista del ticket y bloqueo de fila del técnico, aunque se repetiría trabajo. Si llegamos a desplegar más de una instancia, yo agregaría ShedLock para que solo una ejecute cada barrido.
