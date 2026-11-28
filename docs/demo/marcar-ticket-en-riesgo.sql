-- Simula lo que hara HU-14 (modulo de SLA) mientras no este lista: marca un ticket como "en riesgo"
-- para que el barrido del agente (HU-15 / HU-16) lo tome en su siguiente ciclo.
-- Solo para pruebas y demos en un ambiente local. NO usar en produccion.
--
-- Uso (con el Postgres de compose.yaml):
--   docker compose exec -T postgres psql -U maia -d maia -v ticket_id=15 < docs/demo/marcar-ticket-en-riesgo.sql

\set ON_ERROR_STOP on

-- 1) Estado actual del ticket y de su SLA
SELECT t.ticket_id, t.ticket_code, s.ticket_status_name AS status, t.ticket_requires_review, t.ticket_auto_reassignment_count,
       sla.ticket_sla_resolution_due_at, sla.ticket_sla_at_risk, sla.ticket_sla_last_evaluated_at
FROM ticket t
JOIN ticket_status s ON s.ticket_status_id = t.status_id
LEFT JOIN ticket_sla sla ON sla.ticket_id = t.ticket_id
WHERE t.ticket_id = :ticket_id;

-- 2) Marca el riesgo (requiere que el ticket ya tenga SLA, es decir, que el agente lo haya triado)
UPDATE ticket_sla SET ticket_sla_at_risk = TRUE WHERE ticket_id = :ticket_id;

-- 3) Para probar el escalamiento de nivel, adelanta el vencimiento: deja consumido el 95 % del tiempo.
--    Descomenta si lo necesitas.
-- UPDATE ticket_sla sla
-- SET ticket_sla_resolution_due_at = now() + (now() - t.ticket_created_at) * 0.05 / 0.95
-- FROM ticket t
-- WHERE t.ticket_id = sla.ticket_id AND sla.ticket_id = :ticket_id;

SELECT ticket_id, ticket_sla_at_risk, ticket_sla_resolution_due_at FROM ticket_sla WHERE ticket_id = :ticket_id;
