-- V22__insert_sample_data.sql
-- ============================================
-- КОМПОНЕНТЫ
-- ============================================

INSERT INTO component (class_id, name, designation, vendor_code, unit_id, description, weight_kg, material, created_at, created_by)
SELECT cl.id, 'Ступица болтовая', 'SM1210', 'SM1210', u.id, 'Ступица для вала 20 мм', 0.45, 'Чугун СЧ20', NOW(), 'system'
FROM component_class cl, unit_of_measure u
WHERE cl.name = 'Ступицы с цилиндрической посадкой' AND u.code = 'шт';

INSERT INTO component (class_id, name, designation, vendor_code, unit_id, description, weight_kg, material, created_at, created_by)
SELECT cl.id, 'Втулка коническая', '1210x24', 'BSH-1210-24', u.id, 'Коническая втулка диаметр 24 мм', 0.12, 'Сталь 45', NOW(), 'system'
FROM component_class cl, unit_of_measure u
WHERE cl.name = 'Втулки разрезные' AND u.code = 'шт';

INSERT INTO component (class_id, name, designation, vendor_code, unit_id, description, technical_specs, material, created_at, created_by)
SELECT cl.id, 'Клеммная коробка', 'FS-100x100x55', 'BOX-FS-100', u.id, 'Клеммная коробка IP65',
       '{"ip_rating": "IP65", "dimensions": "100x100x55", "material": "пластик"}'::jsonb, 'Пластик ABS', NOW(), 'system'
FROM component_class cl, unit_of_measure u
WHERE cl.name = 'Клеммные коробки универсальные' AND u.code = 'шт';

-- ============================================
-- МАТЕРИАЛЫ
-- ============================================

INSERT INTO material (class_id, name, designation, standard, specification, material_type, unit_id, description, created_at, created_by)
SELECT cl.id, 'Болт с шестигранной головкой', 'M6', 'ГОСТ 7798-70', '6gx12', 'крепёж', u.id, 'Болт с шестигранной головкой, класс точности B', NOW(), 'system'
FROM material_class cl, unit_of_measure u
WHERE cl.name = 'Болты с шестигранной головкой' AND u.code = 'шт';

INSERT INTO material (class_id, name, designation, standard, specification, material_type, unit_id, density, description, created_at, created_by)
SELECT cl.id, 'Лист оцинкованный', '08Пс', 'ГОСТ 14918-80', '1,0 мм', 'металл', u.id, 7850, 'Лист оцинкованный, толщина 1,0 мм', NOW(), 'system'
FROM material_class cl, unit_of_measure u
WHERE cl.name = 'Холоднокатаный лист' AND u.code = 'кг';
-- ============================================
-- US10.7.15: артикулы существующих компонентов и материалов
-- ============================================
UPDATE component SET article = 'CMP-000001' WHERE designation = 'SM1210';
UPDATE component SET article = 'CMP-000002' WHERE designation = '1210x24';
UPDATE component SET article = 'CMP-000003' WHERE designation = 'FS-100x100x55';
UPDATE material m
SET article = 'MAT-' || lpad(x.rn::text, 6, '0')
FROM (SELECT id, row_number() OVER (ORDER BY id) AS rn
      FROM material
      WHERE designation IS NOT NULL) x
WHERE m.id = x.id;

-- ============================================
-- Хабы осевых колёс
-- ============================================
INSERT INTO component (class_id, name, designation, vendor_code, article, unit_id, material, created_at, created_by)
SELECT cl.id, v.name, v.designation, NULL, v.article, u.id, v.material, NOW(), 'system'
FROM (VALUES
    ('Хаб осевого колеса 9Z',        '9Z',        'CMP-000004', 'Al'),
    ('Хаб осевого колеса 12Z',       '12Z',       'CMP-000005', 'Al'),
    ('Хаб осевого колеса 16Z',       '16Z',       'CMP-000006', 'Al'),
    ('Хаб осевого колеса 109_50/6',  '109_50/6',  'CMP-000007', '10HSND'),
    ('Хаб осевого колеса 109_50/8',  '109_50/8',  'CMP-000008', '10HSND'),
    ('Хаб осевого колеса 76/10',     '76/10',     'CMP-000009', '10HSND'),
    ('Хаб осевого колеса 76/14',     '76/14',     'CMP-000010', '10HSND')
) AS v(name, designation, article, material)
CROSS JOIN component_class cl, unit_of_measure u
WHERE cl.name = 'Хабы осевых колёс' AND u.code = 'шт';

-- ============================================
-- Лопасти осевых колёс
-- ============================================
INSERT INTO component (class_id, name, designation, vendor_code, article, unit_id, material, created_at, created_by)
SELECT cl.id, v.name, v.designation, NULL, v.article, u.id, v.material, NOW(), 'system'
FROM (VALUES
    ('Лопасть осевого колеса 4Z',     '4Z',      'CMP-000011', 'PAG'),
    ('Лопасть осевого колеса 4ZL',    '4ZL',     'CMP-000012', 'PAG'),
    ('Лопасть осевого колеса 109_50', '109_50',  'CMP-000013', '10HSND'),
    ('Лопасть осевого колеса 76',     '76',      'CMP-000014', '10HSND')
) AS v(name, designation, article, material)
CROSS JOIN component_class cl, unit_of_measure u
WHERE cl.name = 'Лопасти осевых колёс' AND u.code = 'шт';

-- ============================================
-- Ступицы и втулки
-- ============================================
INSERT INTO component (class_id, name, designation, vendor_code, article, unit_id, material, created_at, created_by)
SELECT cl.id, v.name, v.designation, v.designation, v.article, u.id, 'Чугун СЧ20', NOW(), 'system'
FROM (VALUES
    ('Ступица болтовая 1610', 'SM1610', 'CMP-000015'),
    ('Ступица болтовая 2012', 'SM2012', 'CMP-000016'),
    ('Ступица болтовая 2517', 'SM2517', 'CMP-000017')
) AS v(name, designation, article)
CROSS JOIN component_class cl, unit_of_measure u
WHERE cl.name = 'Ступицы с цилиндрической посадкой' AND u.code = 'шт';

INSERT INTO component (class_id, name, designation, vendor_code, article, unit_id, material, created_at, created_by)
SELECT cl.id, v.name, v.designation, v.designation, v.article, u.id, 'Сталь 45', NOW(), 'system'
FROM (VALUES
    ('Втулка коническая 1610x28', '1610x28', 'CMP-000018'),
    ('Втулка коническая 2012x48', '2012x48', 'CMP-000019'),
    ('Втулка коническая 2517x55', '2517x55', 'CMP-000020')
) AS v(name, designation, article)
CROSS JOIN component_class cl, unit_of_measure u
WHERE cl.name = 'Втулки разрезные' AND u.code = 'шт';
