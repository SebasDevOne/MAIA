-- Consultas de solo lectura para mostrar en clase qué quedó guardado después de usar Postman.

-- 1. Cuántos registros hay en las tablas principales
SELECT 'usuarios' AS tabla, count(*) FROM user_account
UNION ALL SELECT 'clientes', count(*) FROM customer
UNION ALL SELECT 'técnicos', count(*) FROM technician
UNION ALL SELECT 'categorías', count(*) FROM category
UNION ALL SELECT 'tickets', count(*) FROM ticket
UNION ALL SELECT 'decisiones del agente', count(*) FROM agent_decision
UNION ALL SELECT 'asignaciones', count(*) FROM ticket_assignment
UNION ALL SELECT 'cambios de estado', count(*) FROM ticket_status_history;

-- 2. Usuarios y su rol (la contraseña solo existe como hash)
SELECT u.user_id, u.user_full_name, u.user_email, r.role_name AS rol, left(u.user_password_hash, 15) || '...' AS hash, u.user_active
FROM user_account u JOIN role r ON r.role_id = u.role_id
ORDER BY u.user_id DESC LIMIT 10;

-- 3. Tickets con categoría, prioridad, estado, técnico y vencimiento
SELECT t.ticket_code, t.ticket_title, s.ticket_status_name AS estado, c.category_name AS categoria, p.priority_name AS prioridad,
       t.ticket_priority_score AS puntaje, tec.user_full_name AS tecnico, l.ticket_sla_resolution_due_at AS vence, t.ticket_requires_review
FROM ticket t
JOIN ticket_status s ON s.ticket_status_id = t.status_id
LEFT JOIN category c ON c.category_id = t.category_id
LEFT JOIN priority p ON p.priority_id = t.priority_id
LEFT JOIN ticket_assignment a ON a.ticket_id = t.ticket_id AND a.ticket_assignment_ended_at IS NULL
LEFT JOIN user_account tec ON tec.user_id = a.technician_id
LEFT JOIN ticket_sla l ON l.ticket_id = t.ticket_id
ORDER BY t.ticket_id DESC LIMIT 10;

-- 4. Historia completa del último ticket: quién cambió qué y por qué
SELECT t.ticket_code, h.ticket_status_history_created_at, coalesce(o.ticket_status_name, '-') AS de, n.ticket_status_name AS a,
       coalesce(u.user_full_name, 'Agente (decisión ' || h.decision_id || ')') AS autor, h.ticket_status_history_reason
FROM ticket_status_history h
JOIN ticket t ON t.ticket_id = h.ticket_id
JOIN ticket_status n ON n.ticket_status_id = h.new_status_id
LEFT JOIN ticket_status o ON o.ticket_status_id = h.old_status_id
LEFT JOIN user_account u ON u.user_id = h.changed_by
WHERE h.ticket_id = (SELECT max(ticket_id) FROM ticket)
ORDER BY h.ticket_status_history_id;

-- 5. Decisiones del agente y revisión humana
SELECT d.agent_decision_id, t.ticket_code, d.agent_decision_type, d.agent_decision_confidence, d.agent_decision_review_status, u.user_full_name AS revisor,
       d.agent_decision_review_correction, d.agent_decision_justification
FROM agent_decision d
JOIN ticket t ON t.ticket_id = d.ticket_id
LEFT JOIN user_account u ON u.user_id = d.reviewed_by
ORDER BY d.agent_decision_id DESC LIMIT 10;

-- 6. Carga de trabajo por técnico
SELECT u.user_full_name, t.technician_support_level, count(a.ticket_assignment_id) AS tickets_activos, t.technician_max_capacity
FROM technician t
JOIN user_account u ON u.user_id = t.user_id
LEFT JOIN ticket_assignment a ON a.technician_id = t.user_id AND a.ticket_assignment_ended_at IS NULL
GROUP BY u.user_full_name, t.technician_support_level, t.technician_max_capacity
ORDER BY tickets_activos DESC;
