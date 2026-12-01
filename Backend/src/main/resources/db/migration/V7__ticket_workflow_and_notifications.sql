-- V7: reasignacion manual de un ticket en progreso y notificaciones.

-- El administrador puede reasignar un ticket en progreso (por ejemplo, tras un HANDOFF): vuelve a ASSIGNED
INSERT INTO ticket_status_transition (from_status_id, to_status_id, ticket_status_transition_actor)
SELECT f.ticket_status_id, t.ticket_status_id, 'ADMIN'
FROM ticket_status f, ticket_status t
WHERE f.ticket_status_name = 'IN_PROGRESS' AND t.ticket_status_name = 'ASSIGNED';

CREATE INDEX ix_notification_user ON notification (user_id, notification_created_at DESC);

-- Las notificaciones se crean en la base para que salgan igual sin importar que modulo hizo el cambio
-- (agente, asignacion manual o reapertura) y en la misma transaccion.

-- 1) Al tecnico que recibe un ticket
CREATE FUNCTION notify_assignment() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO notification (user_id, ticket_id, notification_type, notification_message)
    SELECT NEW.technician_id, t.ticket_id,
           CASE WHEN d.agent_decision_type = 'ESCALATION' THEN 'ESCALATION' ELSE 'ASSIGNMENT' END,
           left(CASE WHEN d.agent_decision_type = 'ESCALATION' THEN 'Se te escalo el ticket '
                     ELSE 'Se te asigno el ticket ' END || t.ticket_code || ': ' || t.ticket_title, 250)
    FROM ticket t
    LEFT JOIN agent_decision d ON d.agent_decision_id = NEW.decision_id
    WHERE t.ticket_id = NEW.ticket_id AND NEW.ticket_assignment_ended_at IS NULL;
    RETURN NEW;
END $$;

CREATE TRIGGER tr_notify_assignment AFTER INSERT ON ticket_assignment
    FOR EACH ROW EXECUTE FUNCTION notify_assignment();

-- 2) Ticket en riesgo: al tecnico vigente, a los administradores y a los supervisores
CREATE FUNCTION notify_sla_risk() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO notification (user_id, ticket_id, notification_type, notification_message)
    SELECT u.user_id, t.ticket_id, 'SLA_ALERT',
           left('El ticket ' || t.ticket_code || ' esta en riesgo de incumplir su SLA', 250)
    FROM ticket t
    JOIN user_account u ON u.user_active
    JOIN role r ON r.role_id = u.role_id
    WHERE t.ticket_id = NEW.ticket_id
      AND (r.role_name IN ('ADMIN', 'SUPERVISOR')
           OR u.user_id IN (SELECT a.technician_id FROM ticket_assignment a
                            WHERE a.ticket_id = t.ticket_id AND a.ticket_assignment_ended_at IS NULL));
    RETURN NEW;
END $$;

CREATE TRIGGER tr_notify_sla_risk AFTER UPDATE OF ticket_sla_at_risk ON ticket_sla
    FOR EACH ROW WHEN (NEW.ticket_sla_at_risk AND NOT OLD.ticket_sla_at_risk)
    EXECUTE FUNCTION notify_sla_risk();

-- 3) El agente entrega el ticket a un humano (HU-16): a los administradores y supervisores
CREATE FUNCTION notify_handoff() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO notification (user_id, ticket_id, notification_type, notification_message)
    SELECT u.user_id, t.ticket_id, 'ESCALATION',
           left('El agente entrego el ticket ' || t.ticket_code || ' para intervencion humana', 250)
    FROM ticket t
    JOIN user_account u ON u.user_active
    JOIN role r ON r.role_id = u.role_id
    WHERE t.ticket_id = NEW.ticket_id AND r.role_name IN ('ADMIN', 'SUPERVISOR');
    RETURN NEW;
END $$;

CREATE TRIGGER tr_notify_handoff AFTER INSERT ON agent_decision
    FOR EACH ROW WHEN (NEW.agent_decision_type = 'HANDOFF')
    EXECUTE FUNCTION notify_handoff();
