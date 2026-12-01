-- Consultas de solo lectura para mostrar cómo va la operación (sirven mejor después de 05-datos-demo.sql).

-- 1. Cumplimiento del SLA por prioridad (solo tickets activos ya clasificados)
SELECT p.priority_name AS prioridad, count(*) AS tickets,
       count(*) FILTER (WHERE NOT l.ticket_sla_breached) AS cumplidos,
       round(100.0 * count(*) FILTER (WHERE NOT l.ticket_sla_breached) / count(*), 1) AS pct_cumplimiento,
       round(avg(extract(epoch FROM l.ticket_sla_first_response_at - t.ticket_created_at) / 60)) AS min_primera_respuesta,
       round(avg(extract(epoch FROM t.ticket_resolved_at - t.ticket_created_at) / 3600)
             FILTER (WHERE t.ticket_resolved_at IS NOT NULL), 1) AS horas_resolucion
FROM ticket t
JOIN priority p ON p.priority_id = t.priority_id
JOIN ticket_sla l ON l.ticket_id = t.ticket_id
WHERE t.ticket_active
GROUP BY p.priority_level, p.priority_name
ORDER BY p.priority_level DESC;

-- 2. Tickets por cliente y tipo de cliente (el factor sube la prioridad)
SELECT c.customer_name AS cliente, coalesce(ct.customer_type_name, 'SIN TIPO') AS tipo,
       coalesce(ct.customer_type_priority_factor, 1.00) AS factor, count(t.ticket_id) AS tickets,
       count(t.ticket_id) FILTER (WHERE s.ticket_status_name NOT IN ('RESOLVED', 'CLOSED')) AS abiertos,
       round(avg(t.ticket_priority_score), 2) AS puntaje_promedio
FROM customer c
LEFT JOIN customer_type ct ON ct.customer_type_id = c.customer_type_id
LEFT JOIN requester q ON q.customer_id = c.customer_id
LEFT JOIN ticket t ON t.requester_id = q.user_id AND t.ticket_active
LEFT JOIN ticket_status s ON s.ticket_status_id = t.status_id
GROUP BY c.customer_id, c.customer_name, ct.customer_type_name, ct.customer_type_priority_factor
ORDER BY tickets DESC;

-- 3. Qué tan solo trabaja el agente: decisiones por tipo y cuántas necesitaron a una persona
SELECT agent_decision_type AS tipo, count(*) AS decisiones,
       count(*) FILTER (WHERE agent_decision_review_status = 'NOT_REQUIRED') AS automaticas,
       count(*) FILTER (WHERE agent_decision_review_status = 'PENDING') AS pendientes,
       count(*) FILTER (WHERE agent_decision_review_status = 'CONFIRMED') AS confirmadas,
       count(*) FILTER (WHERE agent_decision_review_status = 'CORRECTED') AS corregidas,
       round(avg(agent_decision_confidence), 3) AS confianza_promedio
FROM agent_decision
GROUP BY agent_decision_type
ORDER BY decisiones DESC;

-- 4. Bandeja del administrador: decisiones esperando revisión, de la más urgente a la menos
SELECT d.agent_decision_id, t.ticket_code, d.agent_decision_type, d.agent_decision_confidence,
       coalesce(p.priority_name, 'SIN PRIORIDAD') AS prioridad, t.ticket_title,
       round(extract(epoch FROM now() - d.agent_decision_created_at) / 60) AS minutos_esperando
FROM agent_decision d
JOIN ticket t ON t.ticket_id = d.ticket_id
LEFT JOIN priority p ON p.priority_id = t.priority_id
WHERE d.agent_decision_review_status = 'PENDING'
ORDER BY p.priority_level DESC NULLS FIRST, d.agent_decision_created_at;

-- 5. Categoría que sugirió el cliente frente a la que confirmó el agente
SELECT tc.category_name AS elegida_por_el_cliente, c.category_name AS confirmada, count(*) AS tickets
FROM ticket t
LEFT JOIN category tc ON tc.category_id = t.tentative_category_id
JOIN category c ON c.category_id = t.category_id
WHERE t.tentative_category_id IS DISTINCT FROM t.category_id
GROUP BY tc.category_name, c.category_name
ORDER BY tickets DESC;

-- 6. Recorrido completo de un ticket escalado: estados, asignaciones y decisiones en orden
WITH objetivo AS (
    SELECT ticket_id FROM agent_decision WHERE agent_decision_type = 'ESCALATION' ORDER BY ticket_id LIMIT 1
)
SELECT momento, evento, detalle
FROM (
    SELECT h.ticket_status_history_created_at AS momento, 'Estado' AS evento,
           coalesce(o.ticket_status_name, '-') || ' -> ' || n.ticket_status_name || ' (' || coalesce(u.user_full_name, 'agente') || ')' AS detalle
    FROM ticket_status_history h
    JOIN ticket_status n ON n.ticket_status_id = h.new_status_id
    LEFT JOIN ticket_status o ON o.ticket_status_id = h.old_status_id
    LEFT JOIN user_account u ON u.user_id = h.changed_by
    WHERE h.ticket_id = (SELECT ticket_id FROM objetivo)
    UNION ALL
    SELECT d.agent_decision_created_at, 'Decisión ' || d.agent_decision_type, left(d.agent_decision_justification, 140)
    FROM agent_decision d WHERE d.ticket_id = (SELECT ticket_id FROM objetivo)
    UNION ALL
    SELECT c.ticket_comment_created_at, CASE WHEN c.ticket_comment_is_internal THEN 'Nota interna' ELSE 'Comentario' END,
           u.user_full_name || ': ' || left(c.ticket_comment_content, 120)
    FROM ticket_comment c JOIN user_account u ON u.user_id = c.author_id
    WHERE c.ticket_id = (SELECT ticket_id FROM objetivo)
) x
ORDER BY momento, evento;

-- 7. Técnicos: tickets atendidos, carga actual y cumplimiento de SLA de lo que resolvieron
SELECT u.user_full_name AS tecnico, tc.technician_support_level AS nivel, u.user_active AS activo,
       tc.technician_available AS disponible,
       count(DISTINCT a.ticket_id) AS tickets_atendidos,
       count(DISTINCT a.ticket_id) FILTER (WHERE a.ticket_assignment_ended_at IS NULL) AS carga_actual,
       tc.technician_max_capacity AS capacidad,
       count(DISTINCT a.ticket_id) FILTER (WHERE a.ticket_assignment_end_reason = 'RESOLVED' AND l.ticket_sla_breached) AS cerrados_fuera_de_sla
FROM technician tc
JOIN user_account u ON u.user_id = tc.user_id
LEFT JOIN ticket_assignment a ON a.technician_id = tc.user_id
LEFT JOIN ticket_sla l ON l.ticket_id = a.ticket_id
GROUP BY u.user_full_name, tc.technician_support_level, u.user_active, tc.technician_available, tc.technician_max_capacity
ORDER BY tickets_atendidos DESC;

-- 8. Base de conocimiento: artículos más sugeridos y cuántas veces sirvieron
SELECT a.solution_article_title AS articulo, c.category_name AS categoria, count(s.solution_suggestion_id) AS sugerido,
       count(*) FILTER (WHERE s.solution_suggestion_accepted) AS sirvio,
       round(avg(s.solution_suggestion_similarity_score), 4) AS similitud_promedio
FROM solution_article a
JOIN category c ON c.category_id = a.category_id
LEFT JOIN solution_suggestion s ON s.article_id = a.solution_article_id
WHERE a.solution_article_active
GROUP BY a.solution_article_id, a.solution_article_title, c.category_name
ORDER BY sugerido DESC;

-- 9. Tickets abiertos por semáforo de SLA (% del tiempo de resolución consumido)
SELECT t.ticket_code, s.ticket_status_name AS estado, p.priority_name AS prioridad, t.ticket_title,
       round(100 * extract(epoch FROM now() - t.ticket_created_at)
             / extract(epoch FROM l.ticket_sla_resolution_due_at - t.ticket_created_at), 1) AS pct_consumido,
       CASE WHEN l.ticket_sla_breached THEN 'ROJO (incumplido)'
            WHEN l.ticket_sla_at_risk THEN 'AMARILLO (en riesgo)'
            ELSE 'VERDE' END AS semaforo
FROM ticket t
JOIN ticket_status s ON s.ticket_status_id = t.status_id
JOIN ticket_sla l ON l.ticket_id = t.ticket_id
LEFT JOIN priority p ON p.priority_id = t.priority_id
WHERE t.ticket_active AND NOT s.ticket_status_is_final AND s.ticket_status_name <> 'RESOLVED'
ORDER BY pct_consumido DESC;
