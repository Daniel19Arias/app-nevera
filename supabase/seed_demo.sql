-- =====================================================================
-- Datos de ejemplo (los mismos del prototipo). OPCIONAL.
-- Ejecuta antes supabase/schema.sql. Las fechas son relativas a HOY.
-- Desde el SQL Editor no hay sesión: estas filas quedan sin user_id (ocultas por RLS)
-- hasta que las asignes con el UPDATE comentado en schema.sql (sección Seguridad).
-- Si lo ejecutas dos veces tendrás los productos duplicados.
-- =====================================================================

insert into public.alimentos (nombre, categoria, cantidad, fecha_caducidad) values
    ('Leche entera 1 L',       'LACTEOS',  '2 uds',     current_date + 3),
    ('Yogur natural ×4',       'LACTEOS',  '4 uds',     current_date + 6),
    ('Queso fresco 250 g',     'LACTEOS',  '1 ud',      current_date + 1),
    ('Mantequilla 250 g',      'LACTEOS',  '1 ud',      current_date + 30),
    ('Espinacas baby 200 g',   'VERDURA',  '1 bolsa',   current_date),
    ('Tomates en rama',        'VERDURA',  '6 uds',     current_date + 5),
    ('Zanahorias 1 kg',        'VERDURA',  '1 bolsa',   current_date + 12),
    ('Pimientos rojos',        'VERDURA',  '3 uds',     current_date + 4),
    ('Fresas 500 g',           'FRUTA',    '1 bandeja', current_date + 2),
    ('Manzanas Fuji',          'FRUTA',    '5 uds',     current_date + 9),
    ('Pechuga de pollo 600 g', 'CARNE',    '1 bandeja', current_date + 1),
    ('Jamón cocido 150 g',     'CARNE',    '1 sobre',   current_date + 5),
    ('Salchichas frescas',     'CARNE',    '6 uds',     current_date - 1),
    ('Salmón fresco',          'PESCADO',  '2 filetes', current_date + 1),
    ('Hummus 250 g',           'OTROS',    '1 ud',      current_date + 8),
    ('Zumo de naranja 1 L',    'OTROS',    '1 ud',      current_date + 15);

insert into public.lista_compra (nombre, nota) values
    ('Huevos camperos',      'Se acabaron ayer'),
    ('Pan de molde',         'Quedan 0'),
    ('Aceite de oliva 1 L',  'Se acabó hace 3 días');
