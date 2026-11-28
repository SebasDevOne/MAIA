-- El minimo sembrado en V2 (0.10) descartaba articulos relacionados: ts_rank con varias palabras da valores
-- cercanos a 0.05. Solo se cambia si nadie lo ha ajustado.
UPDATE agent_setting SET setting_value = '0.01', updated_at = now()
WHERE setting_key = 'SIMILARITY_MIN_SCORE' AND setting_value = '0.10';
