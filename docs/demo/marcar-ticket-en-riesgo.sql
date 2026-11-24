-- Simula lo que hara HU-14 (modulo de SLA) mientras no este lista: marca un ticket como "en riesgo"
-- para que el barrido del agente (HU-15 / HU-16) lo tome en su siguiente ciclo.
-- Solo para pruebas y demos en un ambiente local. NO usar en produccion.
--
-- Uso (con el Postgres de compose.yaml):
--   docker compose exec -T postgres psql -U maia -d maia -v ticket_id=15 < docs/demo/marcar-ticket-en-riesgo.sql

\set ON_ERROR_STOP on

-- 1) Estado actual del ticket y de su SLA
SELECT t.id, t.code, s.name AS status, t.requires_review, t.auto_reassignment_count,
       sla.resolution_due_at, sla.at_risk, sla.last_evaluated_at
FROM ticket t
JOIN ticket_status s ON s.id = t.status_id
LEFT JOIN ticket_sla sla ON sla.ticket_id = t.id
WHERE t.id = :ticket_id;

-- 2) Marca el riesgo (requiere que el ticket ya tenga SLA, es decir, que el agente lo haya triado)
UPDATE ticket_sla SET at_risk = TRUE WHERE ticket_id = :ticket_id;

-- 3) Para probar el escalamiento de nivel, adelanta el vencimiento: deja consumido el 95 % del tiempo.
--    Descomenta si lo necesitas.
-- UPDATE ticket_sla sla
-- SET resolution_due_at = now() + (now() - t.created_at) * 0.05 / 0.95
-- FROM ticket t
-- WHERE t.id = sla.ticket_id AND sla.ticket_id = :ticket_id;

SELECT ticket_id, at_risk, resolution_due_at FROM ticket_sla WHERE ticket_id = :ticket_id;
