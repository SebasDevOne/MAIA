-- Verifica que los datos guardados sean coherentes. Solo lectura: una sola consulta SELECT.
-- Cada fila es una regla; "problemas" cuenta los registros que la incumplen (0 = OK).
WITH
vigente AS (          -- asignaciones activas
    SELECT * FROM ticket_assignment WHERE ticket_assignment_ended_at IS NULL
),
historial AS (        -- cada cambio de estado junto al anterior
    SELECT h.*, lag(h.new_status_id) OVER (PARTITION BY h.ticket_id ORDER BY h.ticket_status_history_id) AS anterior,
           row_number() OVER (PARTITION BY h.ticket_id ORDER BY h.ticket_status_history_id DESC) AS desde_el_final
    FROM ticket_status_history h
),
verificaciones (n, area, regla, problemas) AS (

    -- ===== Estructura =====
    SELECT 1, 'Estructura', 'Las 7 migraciones de Flyway se aplicaron sin errores',
           abs(7 - count(*) FILTER (WHERE success AND version IS NOT NULL))
           + count(*) FILTER (WHERE NOT success)
    FROM flyway_schema_history
    UNION ALL
    SELECT 2, 'Estructura', 'Existen las 25 tablas del modelo',
           count(*) FILTER (WHERE to_regclass('public.' || t) IS NULL)
    FROM unnest(ARRAY['role','user_account','customer_type','customer','requester','technician','category',
        'technician_skill','priority','sla_policy','ticket_status','ticket_status_transition','ticket',
        'ticket_sla','ticket_comment','agent_decision','agent_setting','ticket_status_history',
        'ticket_assignment','solution_article','solution_suggestion','notification','device',
        'ticket_triage_retry','refresh_token']) AS t
    UNION ALL
    SELECT 3, 'Estructura', 'Todas las restricciones (PK, FK, CHECK, UNIQUE) están validadas',
           count(*)
    FROM pg_constraint c JOIN pg_namespace s ON s.oid = c.connamespace
    WHERE s.nspname = 'public' AND NOT c.convalidated
    UNION ALL
    SELECT 4, 'Estructura', 'Todos los índices están sanos',
           count(*)
    FROM pg_index i JOIN pg_class c ON c.oid = i.indrelid JOIN pg_namespace s ON s.oid = c.relnamespace
    WHERE s.nspname = 'public' AND (NOT i.indisvalid OR NOT i.indisready)

    -- ===== Catálogos =====
    UNION ALL
    SELECT 5, 'Catálogos', 'Están los 4 roles y los 8 estados de ticket',
           abs(4 - (SELECT count(*) FROM role WHERE role_name IN ('ADMIN','SUPERVISOR','TECHNICIAN','CUSTOMER')))
           + abs(8 - (SELECT count(*) FROM ticket_status))
    UNION ALL
    SELECT 6, 'Catálogos', 'Los rangos de prioridad no tienen huecos ni cruces y cubren de 0 a 37.50',
           (SELECT count(*) FROM (SELECT priority_min_score, lag(priority_max_score) OVER (ORDER BY priority_level) AS previo FROM priority) r
             WHERE previo IS NOT NULL AND priority_min_score <> previo)
           + (SELECT CASE WHEN min(priority_min_score) = 0 AND max(priority_max_score) > 37.50 THEN 0 ELSE 1 END FROM priority)
    UNION ALL
    SELECT 7, 'Catálogos', 'Cada prioridad tiene su regla de SLA',
           count(*)
    FROM priority p LEFT JOIN sla_policy s ON s.priority_id = p.priority_id WHERE s.sla_policy_id IS NULL

    -- ===== Usuarios =====
    UNION ALL
    SELECT 8, 'Usuarios', 'Ninguna contraseña está en texto plano (solo hashes BCrypt)',
           count(*)
    FROM user_account WHERE user_password_hash !~ '^(\{bcrypt\})?\$2[aby]\$[0-9]{2}\$.{53}$'
    UNION ALL
    SELECT 9, 'Usuarios', 'No hay correos repetidos (sin distinguir mayúsculas)',
           count(*)
    FROM (SELECT lower(user_email) FROM user_account GROUP BY lower(user_email) HAVING count(*) > 1) d
    UNION ALL
    SELECT 10, 'Usuarios', 'Todo usuario CUSTOMER tiene su registro de solicitante (registro completo)',
           count(*)
    FROM user_account u JOIN role r ON r.role_id = u.role_id LEFT JOIN requester q ON q.user_id = u.user_id
    WHERE r.role_name = 'CUSTOMER' AND q.user_id IS NULL
    UNION ALL
    SELECT 11, 'Usuarios', 'Todo usuario TECHNICIAN tiene su ficha de técnico, y viceversa',
           count(*)
    FROM user_account u JOIN role r ON r.role_id = u.role_id LEFT JOIN technician t ON t.user_id = u.user_id
    WHERE (r.role_name = 'TECHNICIAN') <> (t.user_id IS NOT NULL)

    -- ===== Trazabilidad: que no se pierda información =====
    UNION ALL
    SELECT 12, 'Trazabilidad', 'Todo ticket conserva exactamente un registro de creación en el historial',
           count(*)
    FROM (SELECT t.ticket_id FROM ticket t
          LEFT JOIN ticket_status_history h ON h.ticket_id = t.ticket_id AND h.old_status_id IS NULL
          GROUP BY t.ticket_id HAVING count(h.ticket_status_history_id) <> 1) x
    UNION ALL
    SELECT 13, 'Trazabilidad', 'El historial es una cadena sin saltos (cada cambio parte del estado anterior)',
           count(*)
    FROM historial WHERE old_status_id IS DISTINCT FROM anterior
    UNION ALL
    SELECT 14, 'Trazabilidad', 'El estado actual del ticket coincide con el último del historial',
           count(*)
    FROM ticket t LEFT JOIN historial h ON h.ticket_id = t.ticket_id AND h.desde_el_final = 1
    WHERE t.status_id IS DISTINCT FROM h.new_status_id
    UNION ALL
    SELECT 15, 'Trazabilidad', 'Los cambios hechos por el agente respetan las transiciones permitidas',
           count(*)
    FROM ticket_status_history h
    WHERE h.decision_id IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM ticket_status_transition x
        WHERE x.from_status_id = h.old_status_id AND x.to_status_id = h.new_status_id AND x.ticket_status_transition_actor = 'AGENT')
    UNION ALL
    SELECT 16, 'Trazabilidad', 'Historial y asignaciones citan decisiones del mismo ticket',
           (SELECT count(*) FROM ticket_status_history h JOIN agent_decision d ON d.agent_decision_id = h.decision_id
             WHERE d.ticket_id <> h.ticket_id)
           + (SELECT count(*) FROM ticket_assignment a JOIN agent_decision d ON d.agent_decision_id = a.decision_id
             WHERE d.ticket_id <> a.ticket_id)
    UNION ALL
    SELECT 17, 'Trazabilidad', 'Todo ticket que salió de NEW tiene una decisión del agente',
           count(*)
    FROM ticket t JOIN ticket_status s ON s.ticket_status_id = t.status_id
    WHERE s.ticket_status_name <> 'NEW' AND NOT EXISTS (SELECT 1 FROM agent_decision d WHERE d.ticket_id = t.ticket_id)

    -- ===== Reglas del negocio =====
    UNION ALL
    SELECT 18, 'Negocio', 'Todo ticket que salió de NEW tiene SLA',
           count(*)
    FROM ticket t JOIN ticket_status s ON s.ticket_status_id = t.status_id
    LEFT JOIN ticket_sla l ON l.ticket_id = t.ticket_id
    WHERE s.ticket_status_name <> 'NEW' AND l.ticket_id IS NULL
    UNION ALL
    SELECT 19, 'Negocio', 'El puntaje de cada triage es urgencia x impacto x factor',
           count(*)
    FROM agent_decision
    WHERE agent_decision_type = 'TRIAGE' AND agent_decision_payload ->> 'source' = 'LLM'
      AND round((agent_decision_payload ->> 'urgency')::numeric * (agent_decision_payload ->> 'impact')::numeric
                * (agent_decision_payload ->> 'factor')::numeric, 2) IS DISTINCT FROM round((agent_decision_payload ->> 'score')::numeric, 2)
    UNION ALL
    SELECT 20, 'Negocio', 'La prioridad corresponde al puntaje (salvo corrección humana)',
           count(*)
    FROM ticket t JOIN priority p ON p.priority_id = t.priority_id
    WHERE t.ticket_priority_score IS NOT NULL
      AND NOT (t.ticket_priority_score >= p.priority_min_score AND t.ticket_priority_score < p.priority_max_score)
      AND NOT EXISTS (SELECT 1 FROM agent_decision d WHERE d.ticket_id = t.ticket_id AND d.agent_decision_review_status = 'CORRECTED')
    UNION ALL
    SELECT 21, 'Negocio', 'La marca "requiere revisión" coincide con las decisiones pendientes',
           count(*)
    FROM ticket t
    WHERE t.ticket_requires_review <> EXISTS (
        SELECT 1 FROM agent_decision d WHERE d.ticket_id = t.ticket_id AND d.agent_decision_review_status = 'PENDING')
      -- Un HANDOFF deja la marca activa para que lo atienda una persona
      AND NOT EXISTS (SELECT 1 FROM agent_decision d WHERE d.ticket_id = t.ticket_id AND d.agent_decision_type = 'HANDOFF')
    UNION ALL
    SELECT 22, 'Negocio', 'Todo ticket ASSIGNED o IN_PROGRESS tiene un técnico vigente',
           count(*)
    FROM ticket t JOIN ticket_status s ON s.ticket_status_id = t.status_id
    LEFT JOIN vigente a ON a.ticket_id = t.ticket_id
    WHERE s.ticket_status_name IN ('ASSIGNED','IN_PROGRESS') AND a.ticket_assignment_id IS NULL
    UNION ALL
    SELECT 23, 'Negocio', 'Ningún técnico supera su capacidad máxima',
           count(*)
    FROM (SELECT t.user_id FROM technician t JOIN vigente a ON a.technician_id = t.user_id
          GROUP BY t.user_id, t.technician_max_capacity HAVING count(*) > t.technician_max_capacity) x
    UNION ALL
    SELECT 24, 'Negocio', 'Solo administradores han revisado decisiones del agente',
           count(*)
    FROM agent_decision d JOIN user_account u ON u.user_id = d.reviewed_by JOIN role r ON r.role_id = u.role_id
    WHERE r.role_name <> 'ADMIN'
)
SELECT n, area, regla, problemas, CASE WHEN problemas = 0 THEN 'OK' ELSE 'FALLA' END AS resultado
FROM verificaciones
ORDER BY n;
