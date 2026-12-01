-- =====================================================================================================
-- MAIA - Recorrido guiado por la base de datos. Solo lectura.
-- Cada consulta responde una pregunta sobre el diseño. Se leen en orden: primero el mapa, después los
-- catálogos, las personas, el ticket y su vida, el agente y, al final, las reglas que protegen los datos.
-- Sirven con cualquier dato; con 05-datos-demo.sql se ven completas.
-- =====================================================================================================


-- =========================== PARTE 1. EL MAPA ===========================

-- 1.1 ¿Qué tablas hay, para qué sirve cada una y cuántos registros tiene?
SELECT grupo, tabla, para_que, registros FROM (VALUES
    (1, 'Personas',     'role',                     'Roles del sistema: ADMIN, SUPERVISOR, TECHNICIAN, CUSTOMER',            (SELECT count(*) FROM role)),
    (1, 'Personas',     'user_account',             'Toda persona que inicia sesión (supertipo)',                           (SELECT count(*) FROM user_account)),
    (1, 'Personas',     'requester',                'Subtipo: usuario que pide ayuda en nombre de un cliente',              (SELECT count(*) FROM requester)),
    (1, 'Personas',     'technician',               'Subtipo: usuario que atiende tickets (nivel y capacidad)',             (SELECT count(*) FROM technician)),
    (1, 'Personas',     'refresh_token',            'Sesiones abiertas (solo el hash del token)',                           (SELECT count(*) FROM refresh_token)),
    (1, 'Personas',     'device',                   'Dispositivos para notificaciones push',                                (SELECT count(*) FROM device)),
    (2, 'Clientes',     'customer_type',            'Tipo de cliente y su factor de prioridad',                             (SELECT count(*) FROM customer_type)),
    (2, 'Clientes',     'customer',                 'Empresas o personas a las que se presta el servicio',                  (SELECT count(*) FROM customer)),
    (3, 'Catálogos',    'category',                 'Tipos de problema y nivel mínimo para atenderlos',                     (SELECT count(*) FROM category)),
    (3, 'Catálogos',    'technician_skill',         'Qué sabe hacer cada técnico (N:M técnico-categoría)',                  (SELECT count(*) FROM technician_skill)),
    (3, 'Catálogos',    'priority',                 'Prioridades y su rango de puntaje',                                    (SELECT count(*) FROM priority)),
    (3, 'Catálogos',    'sla_policy',               'Tiempos de respuesta y resolución por prioridad',                      (SELECT count(*) FROM sla_policy)),
    (3, 'Catálogos',    'ticket_status',            'Estados posibles del ticket',                                          (SELECT count(*) FROM ticket_status)),
    (3, 'Catálogos',    'ticket_status_transition', 'Qué cambio de estado puede hacer cada actor',                          (SELECT count(*) FROM ticket_status_transition)),
    (4, 'Tickets',      'ticket',                   'La solicitud de ayuda (tabla central)',                                (SELECT count(*) FROM ticket)),
    (4, 'Tickets',      'ticket_sla',               'Vencimientos y estado del SLA de cada ticket (1:1)',                   (SELECT count(*) FROM ticket_sla)),
    (4, 'Tickets',      'ticket_status_history',    'Cada cambio de estado, con su autor',                                  (SELECT count(*) FROM ticket_status_history)),
    (4, 'Tickets',      'ticket_assignment',        'Qué técnico tuvo el ticket y durante cuánto tiempo',                   (SELECT count(*) FROM ticket_assignment)),
    (4, 'Tickets',      'ticket_comment',           'Conversación del ticket y notas internas',                             (SELECT count(*) FROM ticket_comment)),
    (4, 'Tickets',      'notification',             'Avisos a las personas (asignación, alerta de SLA, escalamiento)',      (SELECT count(*) FROM notification)),
    (5, 'Agente',       'agent_decision',           'Auditoría: cada decisión del agente, su porqué y su revisión',         (SELECT count(*) FROM agent_decision)),
    (5, 'Agente',       'agent_setting',            'Configuración del agente que se cambia en caliente',                   (SELECT count(*) FROM agent_setting)),
    (5, 'Agente',       'ticket_triage_retry',      'Intentos fallidos contra el servicio de IA',                           (SELECT count(*) FROM ticket_triage_retry)),
    (5, 'Agente',       'solution_article',         'Base de conocimiento',                                                 (SELECT count(*) FROM solution_article)),
    (5, 'Agente',       'solution_suggestion',      'Artículos sugeridos para un ticket y si sirvieron',                    (SELECT count(*) FROM solution_suggestion))
) AS m(orden, grupo, tabla, para_que, registros)
ORDER BY orden, tabla;

-- 1.2 ¿Cómo se conectan las tablas? Cada llave foránea: quién apunta a quién y por qué columna
SELECT tc.table_name AS tabla_hija, kcu.column_name AS columna,
       ccu.table_name AS tabla_padre, ccu.column_name AS columna_padre
FROM information_schema.table_constraints tc
JOIN information_schema.key_column_usage kcu
  ON kcu.constraint_name = tc.constraint_name AND kcu.table_schema = tc.table_schema
JOIN information_schema.constraint_column_usage ccu
  ON ccu.constraint_name = tc.constraint_name AND ccu.table_schema = tc.table_schema
WHERE tc.constraint_type = 'FOREIGN KEY' AND tc.table_schema = 'public'
ORDER BY tabla_padre, tabla_hija, columna;

-- 1.3 ¿Qué tablas son más "centrales"? Las que más tablas referencian
SELECT ccu.table_name AS tabla, count(DISTINCT tc.table_name) AS tablas_que_la_usan,
       string_agg(DISTINCT tc.table_name, ', ') AS cuales
FROM information_schema.table_constraints tc
JOIN information_schema.constraint_column_usage ccu
  ON ccu.constraint_name = tc.constraint_name AND ccu.table_schema = tc.table_schema
WHERE tc.constraint_type = 'FOREIGN KEY' AND tc.table_schema = 'public'
GROUP BY ccu.table_name
ORDER BY tablas_que_la_usan DESC;


-- =========================== PARTE 2. LOS CATÁLOGOS: LAS REGLAS VIVEN EN DATOS ===========================

-- 2.1 Prioridad y SLA: el puntaje (urgencia x impacto x factor) cae en un rango [mín, máx) y cada
--     prioridad tiene sus tiempos. Cambiar un plazo es un UPDATE, no un cambio de código.
SELECT p.priority_level AS nivel, p.priority_name AS prioridad,
       '[' || p.priority_min_score || ', ' || p.priority_max_score || ')' AS rango_puntaje,
       s.sla_policy_response_minutes AS min_respuesta,
       round(s.sla_policy_resolution_minutes / 60.0, 1) AS horas_resolucion,
       s.sla_policy_alert_threshold_pct || ' %' AS alerta_en_riesgo,
       s.sla_policy_escalation_threshold_pct || ' %' AS escalar_desde,
       s.sla_policy_max_auto_reassignments AS max_reasignaciones
FROM priority p JOIN sla_policy s ON s.priority_id = p.priority_id
ORDER BY p.priority_level DESC;

-- 2.2 El factor del tipo de cliente: el mismo problema pesa más en una clínica que en una tienda
SELECT ct.customer_type_name AS tipo, ct.customer_type_priority_factor AS factor,
       3 * 3 * ct.customer_type_priority_factor AS puntaje_urgencia3_impacto3,
       (SELECT priority_name FROM priority
         WHERE 3 * 3 * ct.customer_type_priority_factor >= priority_min_score
           AND 3 * 3 * ct.customer_type_priority_factor <  priority_max_score) AS queda_en
FROM customer_type ct
ORDER BY factor;

-- 2.3 La máquina de estados: qué cambios puede hacer cada actor (el código no tiene if/else para esto)
SELECT t.ticket_status_transition_actor AS actor, f.ticket_status_name AS desde, n.ticket_status_name AS hacia
FROM ticket_status_transition t
JOIN ticket_status f ON f.ticket_status_id = t.from_status_id
JOIN ticket_status n ON n.ticket_status_id = t.to_status_id
ORDER BY actor, f.ticket_status_id, n.ticket_status_id;

-- 2.4 Configuración del agente: umbral de confianza, reintentos, sugerencias... editable sin reiniciar
SELECT agent_setting_key AS clave, agent_setting_value AS valor, agent_setting_description AS para_que
FROM agent_setting ORDER BY agent_setting_key;


-- =========================== PARTE 3. LAS PERSONAS: SUPERTIPO Y SUBTIPOS ===========================

-- 3.1 Una sola tabla de usuarios; los datos propios de cada tipo van en su subtipo.
--     requester y technician usan como llave primaria el mismo user_id (llave primaria compartida).
SELECT r.role_name AS rol, count(*) AS usuarios,
       count(q.user_id) AS con_ficha_requester, count(t.user_id) AS con_ficha_technician,
       count(*) FILTER (WHERE NOT u.user_active) AS inactivos
FROM user_account u
JOIN role r ON r.role_id = u.role_id
LEFT JOIN requester q ON q.user_id = u.user_id
LEFT JOIN technician t ON t.user_id = u.user_id
GROUP BY r.role_id, r.role_name
ORDER BY r.role_id;

-- 3.2 Relación N:M técnico-categoría: la matriz de especialidades (skill de 1 a 5; * = inactiva)
SELECT u.user_full_name AS tecnico, t.technician_support_level AS nivel,
       string_agg(c.category_name || ' ' || s.technician_skill_level || CASE WHEN s.technician_skill_active THEN '' ELSE '*' END,
                  ', ' ORDER BY s.technician_skill_level DESC) AS especialidades
FROM technician t
JOIN user_account u ON u.user_id = t.user_id
JOIN technician_skill s ON s.technician_id = t.user_id
JOIN category c ON c.category_id = s.category_id
GROUP BY u.user_full_name, t.technician_support_level
ORDER BY nivel, tecnico;

-- 3.3 ¿Quién puede atender cada categoría? (lo que mira el agente para asignar)
WITH elegible AS (
    SELECT s.category_id, t.technician_support_level, u.user_full_name
    FROM technician_skill s
    JOIN technician t ON t.user_id = s.technician_id
    JOIN user_account u ON u.user_id = t.user_id
    WHERE s.technician_skill_active AND t.technician_available AND u.user_active
)
SELECT c.category_name AS categoria, c.category_min_support_level AS nivel_minimo,
       count(e.user_full_name) AS tecnicos_elegibles_hoy,
       coalesce(string_agg(e.user_full_name, ', '), '-- NADIE: el ticket irá a revisión humana --') AS quienes
FROM category c
LEFT JOIN elegible e ON e.category_id = c.category_id AND e.technician_support_level >= c.category_min_support_level
WHERE c.category_active
GROUP BY c.category_id, c.category_name, c.category_min_support_level
ORDER BY tecnicos_elegibles_hoy, categoria;


-- =========================== PARTE 4. EL TICKET Y SU VIDA ===========================

-- 4.1 Un ticket completo en una sola fila: une 9 tablas
SELECT t.ticket_code, t.ticket_title, uc.user_full_name AS solicitante, cu.customer_name AS cliente,
       coalesce(ct.customer_type_name, 'SIN TIPO') AS tipo_cliente, tc.category_name AS categoria_del_cliente,
       c.category_name AS categoria_del_agente, t.ticket_urgency AS urgencia, t.ticket_impact AS impacto,
       t.ticket_priority_score AS puntaje, p.priority_name AS prioridad, s.ticket_status_name AS estado,
       ut.user_full_name AS tecnico_actual, l.ticket_sla_resolution_due_at AS vence
FROM ticket t
JOIN user_account uc ON uc.user_id = t.requester_id
JOIN requester q ON q.user_id = t.requester_id
JOIN customer cu ON cu.customer_id = q.customer_id
LEFT JOIN customer_type ct ON ct.customer_type_id = cu.customer_type_id
LEFT JOIN category tc ON tc.category_id = t.tentative_category_id
LEFT JOIN category c ON c.category_id = t.category_id
LEFT JOIN priority p ON p.priority_id = t.priority_id
JOIN ticket_status s ON s.ticket_status_id = t.status_id
LEFT JOIN ticket_assignment a ON a.ticket_id = t.ticket_id AND a.ticket_assignment_ended_at IS NULL
LEFT JOIN user_account ut ON ut.user_id = a.technician_id
LEFT JOIN ticket_sla l ON l.ticket_id = t.ticket_id
WHERE t.ticket_active
ORDER BY t.ticket_created_at DESC
LIMIT 15;

-- 4.2 El puntaje se puede recalcular desde los datos: urgencia x impacto x factor = puntaje guardado
SELECT t.ticket_code, t.ticket_urgency AS u, t.ticket_impact AS i,
       coalesce(ct.customer_type_priority_factor, 1.00) AS factor,
       t.ticket_urgency * t.ticket_impact * coalesce(ct.customer_type_priority_factor, 1.00) AS recalculado,
       t.ticket_priority_score AS guardado, p.priority_name AS prioridad,
       CASE WHEN EXISTS (SELECT 1 FROM agent_decision d WHERE d.ticket_id = t.ticket_id
                           AND d.agent_decision_review_status = 'CORRECTED')
            THEN 'corregida por un humano' ELSE 'la del rango' END AS origen_prioridad
FROM ticket t
JOIN requester q ON q.user_id = t.requester_id
JOIN customer c ON c.customer_id = q.customer_id
LEFT JOIN customer_type ct ON ct.customer_type_id = c.customer_type_id
JOIN priority p ON p.priority_id = t.priority_id
ORDER BY t.ticket_priority_score DESC
LIMIT 12;

-- 4.3 La vida de un ticket cerrado, paso a paso: quién hizo cada cambio (persona o agente) y cuánto tardó
WITH objetivo AS (
    SELECT t.ticket_id FROM ticket t JOIN ticket_status s ON s.ticket_status_id = t.status_id
    WHERE s.ticket_status_name = 'CLOSED' ORDER BY t.ticket_id LIMIT 1
)
SELECT t.ticket_code, h.ticket_status_history_created_at AS momento,
       coalesce(o.ticket_status_name, '(creación)') AS desde, n.ticket_status_name AS hacia,
       CASE WHEN h.decision_id IS NOT NULL THEN 'Agente (decisión ' || h.decision_id || ')'
            ELSE u.user_full_name || ' [' || r.role_name || ']' END AS autor,
       h.ticket_status_history_reason AS motivo,
       h.ticket_status_history_created_at
           - lag(h.ticket_status_history_created_at) OVER (ORDER BY h.ticket_status_history_id) AS tiempo_desde_el_paso_anterior
FROM ticket_status_history h
JOIN ticket t ON t.ticket_id = h.ticket_id
JOIN ticket_status n ON n.ticket_status_id = h.new_status_id
LEFT JOIN ticket_status o ON o.ticket_status_id = h.old_status_id
LEFT JOIN user_account u ON u.user_id = h.changed_by
LEFT JOIN role r ON r.role_id = u.role_id
WHERE h.ticket_id = (SELECT ticket_id FROM objetivo)
ORDER BY h.ticket_status_history_id;

-- 4.4 Asignaciones: un ticket puede pasar por varios técnicos, pero solo una asignación está vigente
--     (índice único parcial ux_assignment_current). Aquí los tickets que cambiaron de técnico.
SELECT t.ticket_code, u.user_full_name AS tecnico, a.ticket_assignment_assigned_at AS desde,
       a.ticket_assignment_ended_at AS hasta, coalesce(a.ticket_assignment_end_reason, 'VIGENTE') AS como_termino,
       CASE WHEN a.decision_id IS NOT NULL THEN 'agente' ELSE 'manual: ' || ua.user_full_name END AS quien_asigno
FROM ticket_assignment a
JOIN ticket t ON t.ticket_id = a.ticket_id
JOIN user_account u ON u.user_id = a.technician_id
LEFT JOIN user_account ua ON ua.user_id = a.assigned_by
WHERE a.ticket_id IN (SELECT ticket_id FROM ticket_assignment GROUP BY ticket_id HAVING count(*) > 1)
ORDER BY t.ticket_code, a.ticket_assignment_assigned_at;

-- 4.5 SLA: lo prometido frente a lo que pasó
SELECT t.ticket_code, p.priority_name AS prioridad,
       l.ticket_sla_response_due_at - t.ticket_created_at AS plazo_respuesta,
       l.ticket_sla_first_response_at - t.ticket_created_at AS respondio_en,
       l.ticket_sla_resolution_due_at - t.ticket_created_at AS plazo_resolucion,
       t.ticket_resolved_at - t.ticket_created_at AS resolvio_en,
       CASE WHEN l.ticket_sla_breached THEN 'INCUMPLIDO' WHEN l.ticket_sla_at_risk THEN 'ESTUVO EN RIESGO' ELSE 'CUMPLIDO' END AS resultado
FROM ticket t
JOIN ticket_sla l ON l.ticket_id = t.ticket_id
JOIN priority p ON p.priority_id = t.priority_id
WHERE t.ticket_resolved_at IS NOT NULL
ORDER BY l.ticket_sla_breached DESC, l.ticket_sla_at_risk DESC, t.ticket_code
LIMIT 15;

-- 4.6 Conversación de un ticket: comentarios públicos y notas internas (el cliente no ve las internas)
WITH objetivo AS (
    SELECT ticket_id FROM ticket_comment WHERE ticket_comment_is_internal GROUP BY ticket_id ORDER BY count(*) DESC, ticket_id LIMIT 1
)
SELECT c.ticket_comment_created_at AS momento, u.user_full_name AS autor, r.role_name AS rol,
       CASE WHEN c.ticket_comment_is_internal THEN 'INTERNA' ELSE 'pública' END AS visibilidad,
       c.ticket_comment_content AS texto
FROM ticket_comment c
JOIN user_account u ON u.user_id = c.author_id
JOIN role r ON r.role_id = u.role_id
WHERE c.ticket_id = (SELECT ticket_id FROM objetivo)
ORDER BY c.ticket_comment_created_at;


-- =========================== PARTE 5. EL AGENTE: CADA DECISIÓN QUEDA AUDITADA ===========================

-- 5.1 Qué decidió y por qué: el JSONB guarda los datos de la decisión y se consulta como columnas
SELECT t.ticket_code, d.agent_decision_type AS tipo, d.agent_decision_confidence AS confianza,
       d.agent_decision_payload ->> 'categoryName' AS categoria,
       d.agent_decision_payload ->> 'customerType' AS tipo_cliente,
       (d.agent_decision_payload ->> 'factor')::numeric AS factor,
       (d.agent_decision_payload ->> 'score')::numeric AS puntaje,
       d.agent_decision_payload ->> 'priorityName' AS prioridad,
       d.agent_decision_review_status AS revision
FROM agent_decision d JOIN ticket t ON t.ticket_id = d.ticket_id
WHERE d.agent_decision_type = 'TRIAGE' AND d.agent_decision_payload ->> 'source' = 'LLM'
ORDER BY d.agent_decision_created_at DESC
LIMIT 10;

-- 5.2 Persona en el circuito: decisiones que una persona confirmó o corrigió, y qué cambió
SELECT t.ticket_code, d.agent_decision_type AS tipo, d.agent_decision_confidence AS confianza,
       d.agent_decision_review_status AS revision, u.user_full_name AS revisor, r.role_name AS rol,
       d.agent_decision_payload ->> 'categoryName' AS el_agente_dijo,
       (SELECT category_name FROM category
         WHERE category_id = (d.agent_decision_review_correction ->> 'categoryId')::bigint) AS la_persona_corrigio_a,
       d.agent_decision_reviewed_at - d.agent_decision_created_at AS tardo_la_revision
FROM agent_decision d
JOIN ticket t ON t.ticket_id = d.ticket_id
JOIN user_account u ON u.user_id = d.reviewed_by
JOIN role r ON r.role_id = u.role_id
ORDER BY d.agent_decision_reviewed_at;

-- 5.3 Escalamientos y reasignaciones por SLA: cuánto tiempo se había consumido y a quién pasó
SELECT t.ticket_code, d.agent_decision_type AS tipo,
       (d.agent_decision_payload ->> 'consumedPct')::numeric AS pct_consumido,
       ua.user_full_name AS tecnico_anterior, ub.user_full_name AS tecnico_nuevo,
       d.agent_decision_payload ->> 'requiredSupportLevel' AS nivel_requerido,
       d.agent_decision_payload ->> 'autoReassignmentCount' AS reasignaciones
FROM agent_decision d
JOIN ticket t ON t.ticket_id = d.ticket_id
LEFT JOIN user_account ua ON ua.user_id = (d.agent_decision_payload ->> 'previousTechnicianId')::bigint
LEFT JOIN user_account ub ON ub.user_id = (d.agent_decision_payload ->> 'technicianId')::bigint
WHERE d.agent_decision_type IN ('ESCALATION', 'REASSIGNMENT', 'HANDOFF')
ORDER BY t.ticket_code, d.agent_decision_created_at;

-- 5.4 Búsqueda de texto completo (la misma de HU-13): qué artículos sugeriría para un texto libre
SELECT a.solution_article_title AS articulo, c.category_name AS categoria,
       round(ts_rank(to_tsvector('spanish', a.solution_article_title || ' ' || a.solution_article_content),
                     to_tsquery('spanish', 'impresora | papel | atasca'))::numeric, 4) AS similitud
FROM solution_article a JOIN category c ON c.category_id = a.category_id
WHERE a.solution_article_active
  AND to_tsvector('spanish', a.solution_article_title || ' ' || a.solution_article_content)
      @@ to_tsquery('spanish', 'impresora | papel | atasca')
ORDER BY similitud DESC;


-- =========================== PARTE 6. LAS REGLAS QUE PROTEGEN LOS DATOS ===========================

-- 6.1 Restricciones por tipo: la base valida sola (PK, FK, UNIQUE, CHECK), sin depender del código
SELECT CASE c.contype WHEN 'p' THEN 'PRIMARY KEY' WHEN 'f' THEN 'FOREIGN KEY'
                      WHEN 'u' THEN 'UNIQUE' WHEN 'c' THEN 'CHECK' END AS tipo,
       count(*) AS cantidad
FROM pg_constraint c JOIN pg_namespace n ON n.oid = c.connamespace
WHERE n.nspname = 'public' AND c.contype IN ('p', 'f', 'u', 'c')
GROUP BY c.contype
ORDER BY cantidad DESC;

-- 6.2 Las reglas de negocio escritas como CHECK (por ejemplo: toda asignación o cambio de estado
--     tiene exactamente un autor, persona o agente)
SELECT cl.relname AS tabla, c.conname AS restriccion, pg_get_constraintdef(c.oid) AS regla
FROM pg_constraint c
JOIN pg_class cl ON cl.oid = c.conrelid
JOIN pg_namespace n ON n.oid = c.connamespace
WHERE n.nspname = 'public' AND c.contype = 'c'
ORDER BY tabla, restriccion;

-- 6.3 Índices especiales: únicos parciales (una asignación vigente), de texto completo (GIN) y sin
--     distinguir mayúsculas en el correo
SELECT tablename AS tabla, indexname AS indice, indexdef AS definicion
FROM pg_indexes
WHERE schemaname = 'public'
  AND (indexdef ILIKE '%WHERE%' OR indexdef ILIKE '%gin%' OR indexdef ILIKE '%lower(%')
ORDER BY tabla, indice;

-- 6.4 Borrado lógico: nada se elimina, se desactiva, y la historia se conserva
SELECT 'usuarios' AS que, count(*) FILTER (WHERE user_active) AS activos, count(*) FILTER (WHERE NOT user_active) AS desactivados FROM user_account
UNION ALL SELECT 'clientes', count(*) FILTER (WHERE customer_active), count(*) FILTER (WHERE NOT customer_active) FROM customer
UNION ALL SELECT 'categorías', count(*) FILTER (WHERE category_active), count(*) FILTER (WHERE NOT category_active) FROM category
UNION ALL SELECT 'tickets', count(*) FILTER (WHERE ticket_active), count(*) FILTER (WHERE NOT ticket_active) FROM ticket
UNION ALL SELECT 'artículos', count(*) FILTER (WHERE solution_article_active), count(*) FILTER (WHERE NOT solution_article_active) FROM solution_article
UNION ALL SELECT 'especialidades', count(*) FILTER (WHERE technician_skill_active), count(*) FILTER (WHERE NOT technician_skill_active) FROM technician_skill;

-- 6.5 Los usuarios desactivados siguen en la historia: sus tickets y su trabajo no se pierden
SELECT u.user_full_name, r.role_name AS rol,
       (SELECT count(*) FROM ticket t WHERE t.requester_id = u.user_id) AS tickets_creados,
       (SELECT count(*) FROM ticket_assignment a WHERE a.technician_id = u.user_id) AS tickets_atendidos,
       (SELECT count(*) FROM ticket_comment c WHERE c.author_id = u.user_id) AS comentarios
FROM user_account u JOIN role r ON r.role_id = u.role_id
WHERE NOT u.user_active;

-- 6.6 Las contraseñas nunca están en texto plano: solo el hash BCrypt (costo 10)
SELECT u.user_email, left(u.user_password_hash, 7) AS algoritmo_y_costo, length(u.user_password_hash) AS largo_hash
FROM user_account u ORDER BY u.user_id LIMIT 5;
