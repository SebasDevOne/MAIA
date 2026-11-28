-- Articulos de la base de conocimiento para demostrar las sugerencias (HU-13). Solo ambientes locales.
-- Ejecutar DESPUES de las carpetas 0 a 5 de la coleccion (necesita al menos una categoria y el administrador):
--   docker compose exec -T postgres psql -U maia -d maia < docs/postman/datos-demo.sql
INSERT INTO solution_article (category_id, created_by, title, content)
SELECT c.id, u.id, v.title, v.content
FROM (VALUES
    ('La VPN no conecta: error de conexion',
     'Si la VPN muestra error de conexion, verificar el internet, reiniciar el cliente VPN y renovar las credenciales antes de trabajar.'),
    ('Impresora sin conexion en la red',
     'Comprobar que la impresora este encendida y en la misma red, y volver a agregarla desde el equipo.')
) AS v(title, content)
CROSS JOIN (SELECT id FROM category WHERE active ORDER BY id LIMIT 1) c
CROSS JOIN (SELECT u.id FROM app_user u JOIN role r ON r.id = u.role_id WHERE r.name = 'ADMIN' ORDER BY u.id LIMIT 1) u
WHERE NOT EXISTS (SELECT 1 FROM solution_article a WHERE a.title = v.title);
