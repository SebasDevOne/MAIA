-- =====================================================================
-- MAIA - V2: datos base (catalogos que el sistema necesita para arrancar)
-- =====================================================================

INSERT INTO role (name, description) VALUES
    ('ADMIN',      'Administra usuarios, catalogos, SLA y revisa decisiones del agente'),
    ('SUPERVISOR', 'Supervisa tickets y puede cambiar la prioridad'),
    ('TECHNICIAN', 'Atiende los tickets asignados'),
    ('CUSTOMER',   'Crea tickets y consulta su estado');

INSERT INTO customer_type (name, priority_factor) VALUES
    ('STANDARD', 1.00),
    ('PREMIUM',  1.25),
    ('CRITICAL', 1.50);

-- Rangos [min, max) sobre urgencia x impacto x factor (maximo 37.50)
INSERT INTO priority (name, level, min_score, max_score) VALUES
    ('LOW',      1,  0.00,  6.00),
    ('MEDIUM',   2,  6.00, 12.00),
    ('HIGH',     3, 12.00, 20.00),
    ('CRITICAL', 4, 20.00, 38.00);

INSERT INTO sla_policy (priority_id, response_minutes, resolution_minutes)
SELECT id, 15, 240 FROM priority WHERE name = 'CRITICAL';
INSERT INTO sla_policy (priority_id, response_minutes, resolution_minutes)
SELECT id, 60, 480 FROM priority WHERE name = 'HIGH';
INSERT INTO sla_policy (priority_id, response_minutes, resolution_minutes)
SELECT id, 240, 1440 FROM priority WHERE name = 'MEDIUM';
INSERT INTO sla_policy (priority_id, response_minutes, resolution_minutes)
SELECT id, 480, 4320 FROM priority WHERE name = 'LOW';

INSERT INTO ticket_status (name, is_final) VALUES
    ('NEW',         FALSE),
    ('IN_TRIAGE',   FALSE),
    ('ASSIGNED',    FALSE),   -- "abierto" en la HU-09
    ('IN_PROGRESS', FALSE),
    ('ESCALATED',   FALSE),
    ('RESOLVED',    FALSE),
    ('CLOSED',      TRUE),
    ('REOPENED',    FALSE);

INSERT INTO ticket_status_transition (from_status_id, to_status_id, actor)
SELECT f.id, t.id, v.actor
FROM (VALUES
    -- Tecnico: flujo de la HU-09 (abierto -> en progreso -> resuelto -> cerrado)
    ('ASSIGNED',    'IN_PROGRESS', 'TECHNICIAN'),
    ('ESCALATED',   'IN_PROGRESS', 'TECHNICIAN'),
    ('REOPENED',    'IN_PROGRESS', 'TECHNICIAN'),
    ('IN_PROGRESS', 'RESOLVED',    'TECHNICIAN'),
    ('RESOLVED',    'CLOSED',      'TECHNICIAN'),
    -- Agente: triage, asignacion, reasignacion y escalamiento
    ('NEW',         'IN_TRIAGE',   'AGENT'),
    ('IN_TRIAGE',   'ASSIGNED',    'AGENT'),
    ('IN_PROGRESS', 'ASSIGNED',    'AGENT'),
    ('ASSIGNED',    'ESCALATED',   'AGENT'),
    ('IN_PROGRESS', 'ESCALATED',   'AGENT'),
    ('ESCALATED',   'ASSIGNED',    'AGENT'),   -- reasignar un ticket ya escalado (HU-15)
    ('REOPENED',    'ASSIGNED',    'AGENT'),   -- reasignar un ticket reabierto en riesgo (HU-15)
    ('REOPENED',    'ESCALATED',   'AGENT'),   -- escalar un ticket reabierto en riesgo (HU-15)
    -- Admin: asignacion manual tras revision y reapertura
    ('IN_TRIAGE',   'ASSIGNED',    'ADMIN'),
    ('RESOLVED',    'REOPENED',    'ADMIN')
) AS v(from_name, to_name, actor)
JOIN ticket_status f ON f.name = v.from_name
JOIN ticket_status t ON t.name = v.to_name;

-- La configuracion del agente (CONFIDENCE_THRESHOLD, ESCALATION_*, TRIAGE_*) la siembra la
-- aplicacion al arrancar con los valores del .env, solo si la clave no existe.
INSERT INTO agent_setting (setting_key, setting_value, description) VALUES
    ('SIMILARITY_MIN_SCORE',   '0.10', 'Puntaje minimo de similitud para sugerir una solucion (HU-13)'),
    ('SUGGESTIONS_MAX',        '5',    'Maximo de sugerencias por ticket (HU-13)');
