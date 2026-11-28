-- Articulos de la base de conocimiento para demostrar las sugerencias (HU-13). Solo ambientes locales.
-- Ejecutar DESPUES de las carpetas 0 a 5 de la coleccion (necesita al menos una categoria y el administrador):
--   docker compose exec -T postgres psql -U maia -d maia < docs/postman/datos-demo.sql
INSERT INTO solution_article (category_id, created_by, solution_article_title, solution_article_content)
SELECT c.category_id, u.user_id, v.title, v.content
FROM (VALUES
    ('La VPN no conecta: error de conexion',
     'Si la VPN muestra error de conexion, verificar el internet, reiniciar el cliente VPN y renovar las credenciales antes de trabajar.'),
    ('Impresora sin conexion en la red',
     'Comprobar que la impresora este encendida y en la misma red, y volver a agregarla desde el equipo.')
) AS v(title, content)
CROSS JOIN (SELECT category_id FROM category WHERE category_active ORDER BY category_id LIMIT 1) c
CROSS JOIN (SELECT u.user_id FROM user_account u JOIN role r ON r.role_id = u.role_id WHERE r.role_name = 'ADMIN' ORDER BY u.user_id LIMIT 1) u
WHERE NOT EXISTS (SELECT 1 FROM solution_article a WHERE a.solution_article_title = v.title);
